package id.lokallm.studio

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LokalApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val dir = base.getExternalFilesDir(null) ?: base.filesDir
                File(dir, "crash-log.txt").writeText(
                    "LokalLM Studio crash\n" +
                        "Thread: ${thread.name}\n" +
                        android.util.Log.getStackTraceString(error)
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels(this)
    }
}

fun createNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL_DOWNLOAD, "Download model", NotificationManager.IMPORTANCE_LOW)
    )
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL_REMINDER, "Reminder agent", NotificationManager.IMPORTANCE_DEFAULT)
    )
}

const val CHANNEL_DOWNLOAD = "download_model"
const val CHANNEL_REMINDER = "reminder_agent"

object DownloadState {
    @Volatile var modelId: String? = null
    @Volatile var progress: Int = 0
    @Volatile var downloaded: Long = 0
    @Volatile var total: Long = 0
    @Volatile var message: String = ""
    val cancelRequested = AtomicBoolean(false)
    @Volatile var listener: (() -> Unit)? = null

    fun notifyChanged() {
        listener?.invoke()
    }
}

class DownloadService : Service() {
    private val executor = Executors.newSingleThreadExecutor()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val modelId = intent?.getStringExtra(EXTRA_MODEL_ID)
        val customName = intent?.getStringExtra(EXTRA_CUSTOM_NAME)
        val customUrl = intent?.getStringExtra(EXTRA_CUSTOM_URL)
        val customFile = intent?.getStringExtra(EXTRA_CUSTOM_FILE)
        val customSize = intent?.getLongExtra(EXTRA_CUSTOM_SIZE, 0L) ?: 0L

        val model = if (modelId != null) {
            ModelCatalog.byId(modelId)
        } else if (!customName.isNullOrBlank() && !customUrl.isNullOrBlank() && !customFile.isNullOrBlank()) {
            ModelInfo(
                id = "custom-${customFile.hashCode()}",
                name = customName,
                repo = "custom",
                fileName = customFile,
                sizeBytes = customSize,
                minRamGb = 6,
                params = "Custom",
                quantization = if (customFile.endsWith(".gguf", true)) "GGUF" else "LiteRT-LM",
                contextTokens = 4096,
                capabilities = if (customFile.contains("mmproj", true)) setOf("vision-projector") else setOf("chat", "thinking", "tools"),
                description = "Model dari pencarian Hugging Face (${if (customFile.endsWith(".gguf", true)) "GGUF/llama.cpp" else "LiteRT-LM"}).",
                license = "Lihat repo asal",
            ).let { it.copy(repo = customUrl) }
        } else {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        DownloadState.cancelRequested.set(false)
        DownloadState.modelId = model.id
        DownloadState.progress = 0
        DownloadState.message = "Menyiapkan download ${model.name}…"
        DownloadState.notifyChanged()
        startForeground(NOTIFICATION_ID, buildNotification(model.name, 0, "Menyiapkan download…"))

        executor.execute {
            try {
                downloadModel(model)
            } catch (e: Exception) {
                DownloadState.message = "Download gagal: ${e.message ?: e.javaClass.simpleName}"
                DownloadState.notifyChanged()
                showResultNotification("Download gagal", DownloadState.message)
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun downloadModel(model: ModelInfo) {
        val target = model.localFile(this)
        val part = model.partFile(this)
        if (target.exists() && target.length() > 1_000_000L) {
            DownloadState.progress = 100
            DownloadState.message = "${model.name} sudah terdownload."
            DownloadState.notifyChanged()
            return
        }

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val token = prefs.getString(KEY_HF_TOKEN, "")?.trim().orEmpty()
        var existing = if (part.exists()) part.length() else 0L
        val urlText = if (model.repo.startsWith("http")) model.repo else model.downloadUrl

        var connection = openConnection(urlText, existing, token)
        var code = connection.responseCode
        if (code == 416 && existing > 0) {
            part.delete()
            existing = 0
            connection.disconnect()
            connection = openConnection(urlText, 0, token)
            code = connection.responseCode
        }
        if (code !in 200..299) {
            val hint = if (code == 401 || code == 403) {
                " Model ini mungkin gated; isi token Hugging Face di Settings."
            } else ""
            throw IllegalStateException("HTTP $code.$hint")
        }

        val append = existing > 0 && code == 206
        if (!append) existing = 0
        val contentLength = connection.contentLengthLong
        val total = when {
            contentLength > 0 -> existing + contentLength
            model.sizeBytes > 0 -> model.sizeBytes
            else -> 0L
        }
        DownloadState.total = total
        DownloadState.downloaded = existing

        connection.inputStream.use { input ->
            FileOutputStream(part, append).use { output ->
                val buffer = ByteArray(256 * 1024)
                var downloaded = existing
                var lastUi = 0L
                while (true) {
                    if (DownloadState.cancelRequested.get()) {
                        DownloadState.message = "Download dibatalkan. File parsial disimpan untuk resume."
                        DownloadState.notifyChanged()
                        return
                    }
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    val now = System.currentTimeMillis()
                    if (now - lastUi > 500) {
                        lastUi = now
                        val pct = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else 0
                        DownloadState.progress = pct
                        DownloadState.downloaded = downloaded
                        DownloadState.message = "Download ${model.name}: $pct% (${formatBytes(downloaded)} / ${formatBytes(total)})"
                        DownloadState.notifyChanged()
                        val manager = getSystemService(NotificationManager::class.java)
                        manager.notify(NOTIFICATION_ID, buildNotification(model.name, pct, DownloadState.message))
                    }
                }
                output.flush()
            }
        }

        if (part.length() < 1_000_000L) {
            throw IllegalStateException("File hasil download terlalu kecil (${formatBytes(part.length())}).")
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
        DownloadState.progress = 100
        DownloadState.downloaded = target.length()
        DownloadState.total = target.length()
        DownloadState.message = "${model.name} selesai diunduh (${formatBytes(target.length())})."
        DownloadState.notifyChanged()
        showResultNotification("Model selesai diunduh", DownloadState.message)
    }

    private fun openConnection(urlText: String, existing: Long, token: String): HttpURLConnection {
        val connection = URL(urlText).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.setRequestProperty("User-Agent", "LokalLM-Studio/0.1.0 Android")
        if (existing > 0) connection.setRequestProperty("Range", "bytes=$existing-")
        if (token.isNotBlank()) connection.setRequestProperty("Authorization", "Bearer $token")
        return connection
    }

    private fun buildNotification(title: String, progress: Int, text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            10,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_DOWNLOAD)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, progress <= 0)
            .build()
    }

    private fun showResultNotification(title: String, text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(this, CHANNEL_DOWNLOAD)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID + 1, notification)
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MODEL_ID = "model_id"
        const val EXTRA_CUSTOM_NAME = "custom_name"
        const val EXTRA_CUSTOM_URL = "custom_url"
        const val EXTRA_CUSTOM_FILE = "custom_file"
        const val EXTRA_CUSTOM_SIZE = "custom_size"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context, model: ModelInfo) {
            val intent = Intent(context, DownloadService::class.java).putExtra(EXTRA_MODEL_ID, model.id)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun startCustom(context: Context, name: String, url: String, fileName: String, size: Long) {
            val intent = Intent(context, DownloadService::class.java)
                .putExtra(EXTRA_CUSTOM_NAME, name)
                .putExtra(EXTRA_CUSTOM_URL, url)
                .putExtra(EXTRA_CUSTOM_FILE, fileName)
                .putExtra(EXTRA_CUSTOM_SIZE, size)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        createNotificationChannels(context)
        val title = intent.getStringExtra("title") ?: "Reminder"
        val body = intent.getStringExtra("body") ?: ""
        val openIntent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            title.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }
}

const val PREFS = "lokallm_prefs"
const val KEY_HF_TOKEN = "hf_token"
