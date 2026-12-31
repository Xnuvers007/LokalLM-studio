package id.lokallm.studio

import android.content.Context
import android.webkit.MimeTypeMap
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val DEVELOPER_EMAIL = "xnuversh1kar4@gmail.com"

data class WorkspaceFile(
    val file: File,
    val relativePath: String,
    val source: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastReadByAiAt: Long,
    val chatId: String,
    val originalName: String,
    val mimeType: String,
) {
    val name: String get() = file.name
    val sizeBytes: Long get() = if (file.exists()) file.length() else 0L
    val sourceLabel: String
        get() = when (source) {
            "upload" -> "Upload pengguna"
            "ai-generated" -> "Dibuat AI"
            "saved-answer" -> "Jawaban AI disimpan"
            "imported" -> "Diimpor"
            else -> source.ifBlank { "Workspace" }
        }
}

object WorkspaceFiles {
    private val lock = Any()

    fun root(context: Context): File = File(context.filesDir, "workspace").apply { mkdirs() }
    fun uploadsDir(context: Context): File = File(root(context), "uploads").apply { mkdirs() }
    fun generatedDir(context: Context): File = File(root(context), "generated").apply { mkdirs() }

    fun sanitizeFileName(raw: String, fallback: String = "file.txt"): String {
        var name = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        name = name.replace(Regex("[\\u0000-\\u001F<>:\"/\\\\|?*]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim('.', ' ')
        if (name.isBlank()) name = fallback
        if (name.length > 120) {
            val ext = name.substringAfterLast('.', "")
            val base = name.substringBeforeLast('.', name).take(100)
            name = if (ext.isNotBlank() && ext.length <= 12) "$base.$ext" else base
        }
        return name
    }

    fun uniqueFile(dir: File, requestedName: String): File {
        dir.mkdirs()
        val safe = sanitizeFileName(requestedName)
        var candidate = File(dir, safe)
        if (!candidate.exists()) return candidate
        val ext = safe.substringAfterLast('.', "")
        val base = safe.substringBeforeLast('.', safe)
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, if (ext.isNotBlank()) "$base ($index).$ext" else "$base ($index)")
            index++
        }
        return candidate
    }

    fun importStream(
        context: Context,
        input: InputStream,
        originalName: String,
        source: String = "upload",
        chatId: String = "",
        mimeType: String = "",
        maxBytes: Long = 100_000_000L,
    ): File {
        val dir = if (source == "ai-generated" || source == "saved-answer") {
            generatedDir(context)
        } else {
            uploadsDir(context)
        }
        val target = uniqueFile(dir, originalName)
        try {
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= maxBytes) {
                        "File terlalu besar (maks ${formatBytes(maxBytes)})"
                    }
                    output.write(buffer, 0, read)
                }
            }
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
        record(context, target, source, chatId, originalName, mimeType)
        return target
    }

    fun saveBytes(
        context: Context,
        requestedName: String,
        bytes: ByteArray,
        source: String,
        chatId: String = "",
        mimeType: String = "",
    ): File {
        require(bytes.size <= 20_000_000) { "File hasil AI terlalu besar (maks 20 MB)" }
        val dir = if (source == "upload") uploadsDir(context) else generatedDir(context)
        val target = uniqueFile(dir, requestedName)
        target.writeBytes(bytes)
        record(context, target, source, chatId, requestedName, mimeType)
        return target
    }

    fun saveText(
        context: Context,
        requestedName: String,
        content: String,
        source: String = "ai-generated",
        chatId: String = "",
    ): File = saveBytes(
        context = context,
        requestedName = requestedName,
        bytes = content.toByteArray(Charsets.UTF_8),
        source = source,
        chatId = chatId,
        mimeType = mimeTypeForName(requestedName),
    )

    fun record(
        context: Context,
        file: File,
        source: String,
        chatId: String = "",
        originalName: String = file.name,
        mimeType: String = "",
    ) {
        synchronized(lock) {
            val metadata = loadMetadata(context)
            val relative = relativePath(context, file)
            val old = metadata.optJSONObject(relative)
            val now = System.currentTimeMillis()
            metadata.put(
                relative,
                JSONObject()
                    .put("source", source)
                    .put("createdAt", old?.optLong("createdAt", now) ?: now)
                    .put("updatedAt", now)
                    .put("lastReadByAiAt", old?.optLong("lastReadByAiAt", 0L) ?: 0L)
                    .put("chatId", chatId.ifBlank { old?.optString("chatId").orEmpty() })
                    .put("originalName", originalName)
                    .put("mimeType", mimeType.ifBlank { mimeTypeForName(file.name) }),
            )
            saveMetadata(context, metadata)
        }
    }

    fun list(context: Context): List<WorkspaceFile> {
        val metadata = synchronized(lock) { loadMetadata(context) }
        val files = mutableListOf<File>()
        listOf(uploadsDir(context), generatedDir(context)).forEach { dir ->
            dir.walkTopDown().filter { it.isFile }.forEach { files += it }
        }
        return files.map { file ->
            val relative = relativePath(context, file)
            val item = metadata.optJSONObject(relative)
            val inferredSource = when {
                relative.startsWith("generated/") -> "ai-generated"
                relative.startsWith("uploads/") -> "upload"
                else -> "workspace"
            }
            WorkspaceFile(
                file = file,
                relativePath = relative,
                source = item?.optString("source")?.ifBlank { inferredSource } ?: inferredSource,
                createdAt = item?.optLong("createdAt", file.lastModified()) ?: file.lastModified(),
                updatedAt = maxOf(item?.optLong("updatedAt", file.lastModified()) ?: 0L, file.lastModified()),
                lastReadByAiAt = item?.optLong("lastReadByAiAt", 0L) ?: 0L,
                chatId = item?.optString("chatId").orEmpty(),
                originalName = item?.optString("originalName")?.ifBlank { file.name } ?: file.name,
                mimeType = item?.optString("mimeType")?.ifBlank { mimeTypeForName(file.name) }
                    ?: mimeTypeForName(file.name),
            )
        }.sortedByDescending { it.updatedAt }
    }

    fun find(context: Context, nameOrRelativePath: String): WorkspaceFile? {
        val wanted = nameOrRelativePath.trim().replace('\\', '/')
        val all = list(context)
        return all.firstOrNull { it.relativePath.equals(wanted, true) }
            ?: all.firstOrNull { it.name.equals(wanted.substringAfterLast('/'), true) }
    }

    fun markReadByAi(context: Context, file: File) {
        synchronized(lock) {
            val metadata = loadMetadata(context)
            val relative = relativePath(context, file)
            val old = metadata.optJSONObject(relative) ?: JSONObject()
                .put("source", if (relative.startsWith("generated/")) "ai-generated" else "upload")
                .put("createdAt", file.lastModified())
                .put("originalName", file.name)
                .put("mimeType", mimeTypeForName(file.name))
            old.put("lastReadByAiAt", System.currentTimeMillis())
            old.put("updatedAt", maxOf(old.optLong("updatedAt", 0L), file.lastModified()))
            metadata.put(relative, old)
            saveMetadata(context, metadata)
        }
    }

    fun writeText(context: Context, workspaceFile: WorkspaceFile, content: String) {
        require(content.toByteArray(Charsets.UTF_8).size <= 2_000_000) {
            "File teks hasil edit terlalu besar (maks 2 MB)"
        }
        workspaceFile.file.writeText(content, Charsets.UTF_8)
        record(
            context,
            workspaceFile.file,
            workspaceFile.source,
            workspaceFile.chatId,
            workspaceFile.originalName,
            workspaceFile.mimeType,
        )
    }

    fun rename(context: Context, workspaceFile: WorkspaceFile, requestedName: String): File {
        val safe = sanitizeFileName(requestedName, workspaceFile.name)
        if (safe == workspaceFile.name) return workspaceFile.file
        val target = uniqueFile(workspaceFile.file.parentFile ?: root(context), safe)
        require(workspaceFile.file.renameTo(target)) { "Gagal mengganti nama file" }
        synchronized(lock) {
            val metadata = loadMetadata(context)
            val old = metadata.optJSONObject(workspaceFile.relativePath)
            metadata.remove(workspaceFile.relativePath)
            if (old != null) {
                old.put("updatedAt", System.currentTimeMillis())
                old.put("mimeType", mimeTypeForName(target.name))
                metadata.put(relativePath(context, target), old)
            }
            saveMetadata(context, metadata)
        }
        if (metadataMissing(context, target)) {
            record(context, target, workspaceFile.source, workspaceFile.chatId, workspaceFile.originalName)
        }
        return target
    }

    fun delete(context: Context, workspaceFile: WorkspaceFile): Boolean {
        val deleted = workspaceFile.file.delete()
        if (deleted) {
            synchronized(lock) {
                val metadata = loadMetadata(context)
                metadata.remove(workspaceFile.relativePath)
                saveMetadata(context, metadata)
            }
        }
        return deleted
    }

    fun readText(workspaceFile: WorkspaceFile, maxBytes: Int = 1_000_000): String {
        require(workspaceFile.sizeBytes <= maxBytes) {
            "File terlalu besar untuk dibaca sebagai teks (${formatBytes(workspaceFile.sizeBytes)})"
        }
        val bytes = workspaceFile.file.readBytes()
        require(bytes.none { it.toInt() == 0 }) { "File ini biner, bukan teks" }
        return bytes.toString(Charsets.UTF_8)
    }

    fun isTextLike(name: String, mimeType: String = ""): Boolean {
        if (mimeType.startsWith("text/")) return true
        if (mimeType in setOf(
                "application/json",
                "application/xml",
                "application/javascript",
                "application/x-yaml",
                "application/yaml",
            )
        ) return true
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in setOf(
            "txt", "md", "markdown", "json", "jsonl", "csv", "tsv", "xml", "html", "htm",
            "kt", "kts", "java", "py", "js", "mjs", "ts", "tsx", "jsx", "css", "scss",
            "sh", "bash", "zsh", "ps1", "bat", "cmd", "yaml", "yml", "toml", "ini",
            "cfg", "conf", "log", "sql", "c", "h", "cpp", "hpp", "cs", "rs", "go",
            "php", "rb", "swift", "dart", "lua", "r", "env", "gitignore", "properties",
        )
    }

    fun mimeTypeForName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (ext) {
                "md", "markdown" -> "text/markdown"
                "kt", "kts" -> "text/x-kotlin"
                "py" -> "text/x-python"
                "js", "mjs" -> "text/javascript"
                "ts" -> "text/typescript"
                "yaml", "yml" -> "application/yaml"
                "log" -> "text/plain"
                else -> "application/octet-stream"
            }
    }

    fun formatDate(timestamp: Long): String {
        if (timestamp <= 0L) return "-"
        return SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date(timestamp))
    }

    private fun relativePath(context: Context, file: File): String {
        val rootPath = root(context).canonicalPath
        val filePath = file.canonicalPath
        return if (filePath.startsWith(rootPath)) {
            filePath.removePrefix(rootPath).trimStart(File.separatorChar).replace(File.separatorChar, '/')
        } else {
            file.name
        }
    }

    private fun metadataFile(context: Context): File = File(root(context), "metadata.json")

    private fun metadataMissing(context: Context, file: File): Boolean {
        return synchronized(lock) {
            loadMetadata(context).optJSONObject(relativePath(context, file)) == null
        }
    }

    private fun loadMetadata(context: Context): JSONObject {
        val file = metadataFile(context)
        if (!file.exists()) return JSONObject()
        return runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrDefault(JSONObject())
    }

    private fun saveMetadata(context: Context, metadata: JSONObject) {
        val target = metadataFile(context)
        val temp = File(target.parentFile, "metadata.json.tmp")
        temp.writeText(metadata.toString(), Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            target.writeText(metadata.toString(), Charsets.UTF_8)
            temp.delete()
        }
    }
}
