package id.lokallm.studio

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.Locale
import kotlin.math.max

data class ModelInfo(
    val id: String,
    val name: String,
    val repo: String,
    val fileName: String,
    val sizeBytes: Long,
    val minRamGb: Int,
    val params: String,
    val quantization: String,
    val contextTokens: Int,
    val capabilities: Set<String>,
    val description: String,
    val license: String,
    val isDefault: Boolean = false,
    val gated: Boolean = false,
) {
    val downloadUrl: String
        get() = "https://huggingface.co/$repo/resolve/main/$fileName?download=true"

    val format: String
        get() = when {
            fileName.endsWith(".gguf", ignoreCase = true) -> "GGUF"
            fileName.endsWith(".litertlm", ignoreCase = true) -> "LiteRT-LM"
            else -> "Unknown"
        }

    val isMmproj: Boolean
        get() = fileName.contains("mmproj", ignoreCase = true)

    fun localFile(context: Context): File = File(modelsDir(context), fileName)
    fun partFile(context: Context): File = File(modelsDir(context), "$fileName.part")
}

fun modelsDir(context: Context): File {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    return File(base, "models").apply { mkdirs() }
}

object ModelCatalog {
    val models: List<ModelInfo> = listOf(
        ModelInfo(
            id = "qwen3-0.6b-int4",
            name = "Qwen3 0.6B INT4",
            repo = "litert-community/Qwen3-0.6B",
            fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
            sizeBytes = 343_490_560L,
            minRamGb = 4,
            params = "0.6B",
            quantization = "INT4 dynamic",
            contextTokens = 4096,
            capabilities = setOf("chat", "thinking", "tools", "coding"),
            description = "Model default paling ringan. Cocok untuk mulai chat offline, thinking ringan, dan agent sederhana.",
            license = "Apache-2.0",
            isDefault = true,
        ),
        ModelInfo(
            id = "qwen3-0.6b-int8",
            name = "Qwen3 0.6B INT8",
            repo = "litert-community/Qwen3-0.6B",
            fileName = "Qwen3-0.6B.litertlm",
            sizeBytes = 613_722_264L,
            minRamGb = 4,
            params = "0.6B",
            quantization = "INT8 dynamic",
            contextTokens = 4096,
            capabilities = setOf("chat", "thinking", "tools", "coding"),
            description = "Versi INT8 dari model default. Lebih besar, biasanya kualitas sedikit lebih stabil.",
            license = "Apache-2.0",
        ),
        ModelInfo(
            id = "qwen25-coder-1.5b",
            name = "Qwen2.5 Coder 1.5B INT4",
            repo = "litert-community/Qwen2.5-Coder-1.5B-Instruct",
            fileName = "Qwen2.5-Coder-1.5B-Instruct_int4.litertlm",
            sizeBytes = 1_118_076_928L,
            minRamGb = 6,
            params = "1.5B",
            quantization = "INT4",
            contextTokens = 4096,
            capabilities = setOf("chat", "coding", "tools"),
            description = "Fokus coding dan script. Pilihan bagus untuk HP RAM 6-8 GB.",
            license = "Apache-2.0",
        ),
        ModelInfo(
            id = "qwen25-1.5b",
            name = "Qwen2.5 1.5B Instruct Q8",
            repo = "litert-community/Qwen2.5-1.5B-Instruct",
            fileName = "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
            sizeBytes = 1_597_931_520L,
            minRamGb = 6,
            params = "1.5B",
            quantization = "Q8",
            contextTokens = 4096,
            capabilities = setOf("chat", "coding", "tools"),
            description = "Model umum 1.5B yang lebih pintar dari 0.6B, masih masuk akal untuk HP menengah.",
            license = "Apache-2.0",
        ),
        ModelInfo(
            id = "deepseek-r1-1.5b",
            name = "DeepSeek R1 Distill Qwen 1.5B Q8",
            repo = "litert-community/DeepSeek-R1-Distill-Qwen-1.5B",
            fileName = "DeepSeek-R1-Distill-Qwen-1.5B_multi-prefill-seq_q8_ekv4096.litertlm",
            sizeBytes = 1_833_451_520L,
            minRamGb = 6,
            params = "1.5B",
            quantization = "Q8",
            contextTokens = 4096,
            capabilities = setOf("chat", "thinking", "coding"),
            description = "Model reasoning kecil. Thinking-nya panjang, jadi jawaban bisa lebih lambat.",
            license = "MIT",
        ),
        ModelInfo(
            id = "gemma3-1b",
            name = "Gemma3 1B IT INT4",
            repo = "litert-community/Gemma3-1B-IT",
            fileName = "gemma3-1b-it-int4.litertlm",
            sizeBytes = 584_417_280L,
            minRamGb = 6,
            params = "1B",
            quantization = "INT4",
            contextTokens = 4096,
            capabilities = setOf("chat"),
            description = "Model teks ringan dari Google. Repo dapat meminta persetujuan lisensi/token Hugging Face.",
            license = "Gemma Terms",
            gated = true,
        ),
        ModelInfo(
            id = "gemma4-e2b",
            name = "Gemma 4 E2B IT",
            repo = "litert-community/gemma-4-E2B-it-litert-lm",
            fileName = "gemma-4-E2B-it.litertlm",
            sizeBytes = 2_481_831_936L,
            minRamGb = 8,
            params = "E2B",
            quantization = "Mixed INT4",
            contextTokens = 32768,
            capabilities = setOf("chat", "thinking", "tools", "vision", "audio", "coding"),
            description = "Pilihan multimodal utama: teks, gambar, audio, thinking, dan agent. Butuh HP yang lebih kuat.",
            license = "Apache-2.0",
        ),
        ModelInfo(
            id = "gemma4-e4b",
            name = "Gemma 4 E4B IT",
            repo = "litert-community/gemma-4-E4B-it-litert-lm",
            fileName = "gemma-4-E4B-it.litertlm",
            sizeBytes = 3_486_040_064L,
            minRamGb = 12,
            params = "E4B",
            quantization = "Mixed INT4",
            contextTokens = 32768,
            capabilities = setOf("chat", "thinking", "tools", "vision", "audio", "coding"),
            description = "Versi multimodal lebih pintar untuk flagship RAM 12 GB ke atas.",
            license = "Apache-2.0",
        ),
        ModelInfo(
            id = "gemma3n-e2b",
            name = "Gemma 3n E2B IT INT4",
            repo = "google/gemma-3n-E2B-it-litert-lm",
            fileName = "gemma-3n-E2B-it-int4.litertlm",
            sizeBytes = 3_655_827_456L,
            minRamGb = 8,
            params = "E2B",
            quantization = "INT4",
            contextTokens = 4096,
            capabilities = setOf("chat", "vision", "audio"),
            description = "Multimodal generasi sebelumnya. Dapat membutuhkan token Hugging Face.",
            license = "Gemma Terms",
            gated = true,
        ),
        ModelInfo(
            id = "gemma3n-e4b",
            name = "Gemma 3n E4B IT INT4",
            repo = "google/gemma-3n-E4B-it-litert-lm",
            fileName = "gemma-3n-E4B-it-int4.litertlm",
            sizeBytes = 4_919_541_760L,
            minRamGb = 12,
            params = "E4B",
            quantization = "INT4",
            contextTokens = 4096,
            capabilities = setOf("chat", "vision", "audio"),
            description = "Multimodal besar untuk flagship. Dapat membutuhkan token Hugging Face.",
            license = "Gemma Terms",
            gated = true,
        ),
    )

    fun byId(id: String?): ModelInfo = models.firstOrNull { it.id == id } ?: models.first()
}

data class DeviceProfile(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdk: Int,
    val soc: String,
    val abi: String,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val freeStorageBytes: Long,
    val cpuCores: Int,
) {
    val totalRamGb: Double get() = totalRamBytes / 1_000_000_000.0
    val availableRamGb: Double get() = availableRamBytes / 1_000_000_000.0

    fun recommendation(model: ModelInfo): Recommendation {
        val storageOk = freeStorageBytes > model.sizeBytes + 700_000_000L
        val ramRatio = totalRamGb / max(1, model.minRamGb)
        return when {
            !storageOk -> Recommendation("Storage kurang", "Storage bebas tidak cukup untuk model + ruang kerja.", 0)
            ramRatio >= 1.75 -> Recommendation("Sangat lancar", "RAM jauh di atas minimum model.", 4)
            ramRatio >= 1.25 -> Recommendation("Direkomendasikan", "Seimbang untuk HP ini.", 3)
            ramRatio >= 1.0 -> Recommendation("Bisa jalan", "Tutup aplikasi berat sebelum load model.", 2)
            ramRatio >= 0.75 -> Recommendation("Berat", "Mungkin jalan, tetapi risiko lambat/tertutup sistem.", 1)
            else -> Recommendation("Tidak disarankan", "RAM di bawah kebutuhan aman model.", 0)
        }
    }

    fun summary(): String = buildString {
        appendLine("$manufacturer $model")
        appendLine("Android $androidVersion (SDK $sdk)")
        appendLine("Chipset/SoC: $soc")
        appendLine("CPU cores: $cpuCores • ABI: $abi")
        appendLine("RAM: ${formatBytes(totalRamBytes)} total • ${formatBytes(availableRamBytes)} bebas")
        appendLine("Storage bebas: ${formatBytes(freeStorageBytes)}")
    }
}

data class Recommendation(val label: String, val detail: String, val score: Int)

fun readDeviceProfile(context: Context): DeviceProfile {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    val stat = StatFs(Environment.getDataDirectory().path)
    val soc = if (Build.VERSION.SDK_INT >= 31) {
        listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
            .filter { !it.isNullOrBlank() && it != Build.UNKNOWN }
            .joinToString(" ")
            .ifBlank { Build.HARDWARE }
    } else {
        Build.HARDWARE
    }
    return DeviceProfile(
        manufacturer = Build.MANUFACTURER ?: "Android",
        model = Build.MODEL ?: "Unknown",
        androidVersion = Build.VERSION.RELEASE ?: "?",
        sdk = Build.VERSION.SDK_INT,
        soc = soc,
        abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
        totalRamBytes = info.totalMem,
        availableRamBytes = info.availMem,
        freeStorageBytes = stat.availableBytes,
        cpuCores = Runtime.getRuntime().availableProcessors(),
    )
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format(Locale.US, "%.2f %s", value, units[unit])
}
