package com.offlineai.app.engine.asr

/**
 * JNI declarations binding to `libtinyasr_jni.so` (compiled from Rust TinyASR + C JNI wrapper).
 * Keep class and method names intact in ProGuard/R8 rules.
 */
object TinyAsrNative {
    @Volatile
    private var loadError: Throwable? = null

    val isAvailable: Boolean
        get() = loadError == null

    init {
        try {
            System.loadLibrary("tinyasr_jni")
        } catch (t: Throwable) {
            loadError = t
        }
    }

    fun requireAvailable() {
        loadError?.let { err ->
            throw IllegalStateException(
                "کتابخانه بومی پردازش گفتار روی این دستگاه قابل بارگذاری نیست (نیاز به پردازنده ۶۴ بیتی ARM).",
                err
            )
        }
    }

    @JvmStatic external fun nativeVersion(): Int
    @JvmStatic external fun nativePinToBigCores(): Int
    @JvmStatic external fun nativeLoadFile(asrPath: String, vadPath: String): Long
    @JvmStatic external fun nativeSetThreads(modelsHandle: Long, threads: Int)
    @JvmStatic external fun nativeChunkMs(modelsHandle: Long): Int
    @JvmStatic external fun nativeFreeModels(modelsHandle: Long)

    @JvmStatic external fun nativeSessionNew(
        modelsHandle: Long,
        lang: String,
        beam: Int,
        lowCpu: Boolean
    ): Long

    @JvmStatic external fun nativeSessionPush(
        sessionHandle: Long,
        pcm: FloatArray,
        length: Int
    ): ByteArray?

    @JvmStatic external fun nativeSessionFinish(sessionHandle: Long): ByteArray?
    @JvmStatic external fun nativeSessionFree(sessionHandle: Long)

    @JvmStatic external fun nativeFileNew(modelsHandle: Long, lang: String, beam: Int): Long
    @JvmStatic external fun nativeFilePush(fileHandle: Long, pcm: FloatArray, length: Int)
    @JvmStatic external fun nativeFileFinish(fileHandle: Long)
    @JvmStatic external fun nativeFileNext(fileHandle: Long): ByteArray?
    @JvmStatic external fun nativeFileProgress(fileHandle: Long): Float
    @JvmStatic external fun nativeFilePosition(fileHandle: Long): Float
    @JvmStatic external fun nativeFileFree(fileHandle: Long)
}
