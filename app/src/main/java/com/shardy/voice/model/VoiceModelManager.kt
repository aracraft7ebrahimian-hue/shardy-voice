package com.shardy.voice.model

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.shardy.voice.core.VoiceConfig
import com.shardy.voice.core.VoiceLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

data class VoiceModelPack(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    val url: String,
    val finalFileName: String,
    val expectedCompressedBytes: Long,
    val minUncompressedBytes: Long
)

sealed interface PackStatus {
    data object NotDownloaded : PackStatus
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long, val bytesPerSecond: Long) : PackStatus {
        val progress: Float get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }
    data object Extracting : PackStatus
    data class Paused(val downloadedBytes: Long, val totalBytes: Long) : PackStatus {
        val progress: Float get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }
    data class Ready(val diskBytes: Long) : PackStatus
    data class Error(val messageFa: String, val downloadedBytes: Long, val totalBytes: Long) : PackStatus
}

class VoiceModelManager(private val context: Context) {

    val rootDir: File = File(context.filesDir, "models").apply { mkdirs() }

    val faPack = VoiceModelPack(
        id = "fa_asr",
        titleFa = "مدل تبدیل صدای فارسی (TinyASR)",
        subtitleFa = "تبدیل آفلاین صدای فارسی با نقطه‌گذاری • حدود ۳۴٫۲ مگابایت",
        url = VoiceConfig.ASR_FA_URL,
        finalFileName = "fa.tzf",
        expectedCompressedBytes = VoiceConfig.ASR_FA_COMPRESSED_BYTES,
        minUncompressedBytes = 25_000_000L
    )

    val vadPack = VoiceModelPack(
        id = "silero_vad",
        titleFa = "تشخیص هوشمند گفتار (Silero VAD)",
        subtitleFa = "جداسازی صدای انسان از سکوت و نویز • حدود ۱٫۸ مگابایت",
        url = VoiceConfig.VAD_URL,
        finalFileName = "silero_vad.onnx",
        expectedCompressedBytes = VoiceConfig.VAD_COMPRESSED_BYTES,
        minUncompressedBytes = 1_200_000L
    )

    val enPack = VoiceModelPack(
        id = "en_asr",
        titleFa = "مدل تبدیل صدای انگلیسی (اختیاری)",
        subtitleFa = "تبدیل آفلاین صدای انگلیسی • حدود ۳۰٫۷ مگابایت",
        url = VoiceConfig.ASR_EN_URL,
        finalFileName = "en.tzf",
        expectedCompressedBytes = VoiceConfig.ASR_EN_COMPRESSED_BYTES,
        minUncompressedBytes = 20_000_000L
    )

    val allPacks = listOf(faPack, vadPack, enPack)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()

    private val _statuses = MutableStateFlow<Map<String, PackStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, PackStatus>> = _statuses.asStateFlow()

    init {
        refresh()
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun finalFile(pack: VoiceModelPack): File = File(rootDir, pack.finalFileName)
    private fun partFile(pack: VoiceModelPack): File = File(rootDir, "${pack.finalFileName}.gz.part")

    fun isReadyFor(language: VoiceLanguage): Boolean {
        val asrPack = if (language == VoiceLanguage.ENGLISH) enPack else faPack
        return isPackReady(asrPack) && isPackReady(vadPack)
    }

    fun isPersianReady(): Boolean = isPackReady(faPack) && isPackReady(vadPack)

    fun isPackReady(pack: VoiceModelPack): Boolean {
        val f = finalFile(pack)
        return f.exists() && f.length() >= pack.minUncompressedBytes
    }

    fun totalOccupiedBytes(): Long = allPacks.sumOf { p ->
        val f = finalFile(p)
        val part = partFile(p)
        (if (f.exists()) f.length() else 0L) + (if (part.exists()) part.length() else 0L)
    }

    fun refresh() {
        val map = LinkedHashMap<String, PackStatus>()
        for (p in allPacks) {
            val current = _statuses.value[p.id]
            if (jobs.containsKey(p.id) && (current is PackStatus.Downloading || current is PackStatus.Extracting)) {
                map[p.id] = current
                continue
            }
            map[p.id] = when {
                isPackReady(p) -> PackStatus.Ready(finalFile(p).length())
                partFile(p).exists() && partFile(p).length() > 0L ->
                    PackStatus.Paused(partFile(p).length(), p.expectedCompressedBytes)
                else -> PackStatus.NotDownloaded
            }
        }
        _statuses.value = map
    }

    fun downloadPersianBundle() {
        if (!isPackReady(faPack)) startDownload(faPack)
        if (!isPackReady(vadPack)) startDownload(vadPack)
    }

    fun downloadForLanguage(language: VoiceLanguage) {
        val asrPack = if (language == VoiceLanguage.ENGLISH) enPack else faPack
        if (!isPackReady(asrPack)) startDownload(asrPack)
        if (!isPackReady(vadPack)) startDownload(vadPack)
    }

    fun startDownload(pack: VoiceModelPack) {
        if (jobs[pack.id]?.isActive == true) return
        if (!isOnline()) {
            _statuses.update {
                it + (pack.id to PackStatus.Error(
                    "اتصال اینترنت برقرار نیست. فقط دانلود اولیه مدل به اینترنت نیاز دارد.",
                    partFile(pack).takeIf { f -> f.exists() }?.length() ?: 0L,
                    pack.expectedCompressedBytes
                ))
            }
            return
        }

        val job = scope.launch {
            val part = partFile(pack)
            val target = finalFile(pack)
            try {
                downloadResumable(pack, part)
                _statuses.update { it + (pack.id to PackStatus.Extracting) }
                extractGzip(part, target)
                part.delete()
                refresh()
            } catch (ce: CancellationException) {
                refresh()
                throw ce
            } catch (t: Throwable) {
                val msg = when (t) {
                    is UnknownHostException -> "اتصال به سرور دانلود برقرار نشد. اینترنت را بررسی کنید."
                    is SocketTimeoutException -> "زمان اتصال به پایان رسید. از همان نقطه می‌توانید ادامه دهید."
                    else -> t.message ?: "دانلود قطع شد. از همان نقطه می‌توانید ادامه دهید."
                }
                _statuses.update {
                    it + (pack.id to PackStatus.Error(
                        msg,
                        part.takeIf { f -> f.exists() }?.length() ?: 0L,
                        pack.expectedCompressedBytes
                    ))
                }
            } finally {
                jobs.remove(pack.id)
            }
        }
        jobs[pack.id] = job
    }

    fun pauseDownload(packId: String) {
        jobs.remove(packId)?.cancel()
        refresh()
    }

    fun deletePack(pack: VoiceModelPack) {
        jobs.remove(pack.id)?.cancel()
        finalFile(pack).delete()
        partFile(pack).delete()
        refresh()
    }

    private suspend fun downloadResumable(pack: VoiceModelPack, part: File) {
        part.parentFile?.mkdirs()
        var existingBytes = if (part.exists()) part.length() else 0L
        var currentUrl = pack.url
        var conn: HttpURLConnection? = null

        try {
            // Follow redirects manually so Range header is preserved across Hugging Face CDN redirects
            var redirects = 0
            while (redirects < 6) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "ShardyVoice/1.0")
                    if (existingBytes > 0L) {
                        setRequestProperty("Range", "bytes=$existingBytes-")
                    }
                }
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location") ?: throw IOException("آدرس انتقال سرور نامعتبر است.")
                    c.disconnect()
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects++
                    continue
                }
                conn = c
                break
            }

            val active = conn ?: throw IOException("پاسخی از سرور دریافت نشد.")
            val code = active.responseCode
            val append: Boolean
            val totalBytes: Long
            when (code) {
                HttpURLConnection.HTTP_PARTIAL -> {
                    append = true
                    val len = active.contentLengthLong
                    totalBytes = if (len > 0L) existingBytes + len else pack.expectedCompressedBytes
                }
                HttpURLConnection.HTTP_OK -> {
                    append = false
                    existingBytes = 0L
                    val len = active.contentLengthLong
                    totalBytes = if (len > 0L) len else pack.expectedCompressedBytes
                }
                416 -> {
                    // Already downloaded completely
                    return
                }
                else -> throw IOException("خطای سرور دانلود (کد $code)")
            }

            var downloaded = existingBytes
            var lastTickMs = System.currentTimeMillis()
            var lastTickBytes = downloaded
            var speedBps = 0L
            val buf = ByteArray(64 * 1024)

            BufferedInputStream(active.inputStream, 64 * 1024).use { input ->
                FileOutputStream(part, append).use { fos ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buf)
                        if (read < 0) break
                        fos.write(buf, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastTickMs
                        if (elapsed >= 350L) {
                            speedBps = ((downloaded - lastTickBytes) * 1000L) / elapsed.coerceAtLeast(1L)
                            lastTickMs = now
                            lastTickBytes = downloaded
                            _statuses.update {
                                it + (pack.id to PackStatus.Downloading(downloaded, totalBytes, speedBps))
                            }
                        }
                    }
                    fos.flush()
                }
            }
            _statuses.update {
                it + (pack.id to PackStatus.Downloading(downloaded, totalBytes, speedBps))
            }
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun extractGzip(gzFile: File, targetFile: File) {
        val tempOut = File(targetFile.parentFile, "${targetFile.name}.tmp")
        val buf = ByteArray(64 * 1024)
        try {
            GZIPInputStream(BufferedInputStream(FileInputStream(gzFile), 64 * 1024)).use { gis ->
                BufferedOutputStream(FileOutputStream(tempOut), 64 * 1024).use { bos ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = gis.read(buf)
                        if (read < 0) break
                        bos.write(buf, 0, read)
                    }
                    bos.flush()
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempOut.renameTo(targetFile)) {
                throw IOException("ذخیره فایل استخراج‌شده ناموفق بود.")
            }
        } catch (t: Throwable) {
            tempOut.delete()
            throw t
        }
    }
}
