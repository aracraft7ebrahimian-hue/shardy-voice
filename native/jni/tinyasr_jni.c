#define _GNU_SOURCE
#include <jni.h>
#include <sched.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "tinyasr.h"

static double monotonic_clock_seconds(void) {
    struct timespec ts;
    if (clock_gettime(CLOCK_MONOTONIC, &ts) != 0) {
        return 0.0;
    }
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

static void throw_illegal_state(JNIEnv *env, const char *msg) {
    jclass cls = (*env)->FindClass(env, "java/lang/IllegalStateException");
    if (cls != NULL) {
        (*env)->ThrowNew(env, cls, (msg != NULL && msg[0] != '\0') ? msg : "TinyASR native error");
        (*env)->DeleteLocalRef(env, cls);
    }
}

static jbyteArray cstr_to_byte_array(JNIEnv *env, const char *s) {
    if (s == NULL) {
        return NULL;
    }
    size_t len = strlen(s);
    jbyteArray arr = (*env)->NewByteArray(env, (jsize)len);
    if (arr != NULL && len > 0) {
        (*env)->SetByteArrayRegion(env, arr, 0, (jsize)len, (const jbyte *)s);
    }
    return arr;
}

static int pin_current_thread_to_big_cores(void) {
    int cap[CPU_SETSIZE];
    int n = 0;
    int max_cap = 0;
    int big_count = 0;

    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof(path), "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == NULL) {
            break;
        }
        if (fscanf(f, "%d", &cap[n]) != 1) {
            cap[n] = 0;
        }
        fclose(f);
        if (cap[n] > max_cap) {
            max_cap = cap[n];
        }
    }

    if (max_cap <= 0 || n <= 0) {
        return 0;
    }

    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) {
        if (cap[i] * 10 >= max_cap * 9) {
            CPU_SET(i, &set);
            big_count++;
        }
    }

    if (big_count > 0) {
        if (sched_setaffinity(0, sizeof(set), &set) != 0) {
            return 0;
        }
    }
    return big_count;
}

JNIEXPORT jint JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeVersion(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)tinyasr_version();
}

JNIEXPORT jint JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativePinToBigCores(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    return (jint)pin_current_thread_to_big_cores();
}

JNIEXPORT jlong JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeLoadFile(
    JNIEnv *env,
    jclass clazz,
    jstring asrPath,
    jstring vadPath
) {
    (void)clazz;
    if (asrPath == NULL || vadPath == NULL) {
        throw_illegal_state(env, "مسیر فایل مدل نامعتبر است");
        return 0;
    }

    const char *asr_c = (*env)->GetStringUTFChars(env, asrPath, NULL);
    const char *vad_c = (*env)->GetStringUTFChars(env, vadPath, NULL);
    if (asr_c == NULL || vad_c == NULL) {
        if (asr_c != NULL) (*env)->ReleaseStringUTFChars(env, asrPath, asr_c);
        if (vad_c != NULL) (*env)->ReleaseStringUTFChars(env, vadPath, vad_c);
        throw_illegal_state(env, "خطا در خواندن مسیر فایل مدل");
        return 0;
    }

    char err[512];
    err[0] = '\0';
    tinyasr_models *models = tinyasr_load_file(asr_c, vad_c, err, sizeof(err));

    (*env)->ReleaseStringUTFChars(env, asrPath, asr_c);
    (*env)->ReleaseStringUTFChars(env, vadPath, vad_c);

    if (models == NULL) {
        throw_illegal_state(env, err[0] != '\0' ? err : "بارگذاری مدل TinyASR ناموفق بود");
        return 0;
    }
    return (jlong)(uintptr_t)models;
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeSetThreads(
    JNIEnv *env,
    jclass clazz,
    jlong modelsHandle,
    jint threads
) {
    (void)env;
    (void)clazz;
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)modelsHandle;
    if (m != NULL) {
        tinyasr_set_threads(m, threads > 0 ? (uint32_t)threads : 1u);
    }
}

JNIEXPORT jint JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeChunkMs(
    JNIEnv *env,
    jclass clazz,
    jlong modelsHandle
) {
    (void)env;
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(uintptr_t)modelsHandle;
    return (jint)tinyasr_chunk_ms(m);
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFreeModels(
    JNIEnv *env,
    jclass clazz,
    jlong modelsHandle
) {
    (void)env;
    (void)clazz;
    tinyasr_models *m = (tinyasr_models *)(uintptr_t)modelsHandle;
    if (m != NULL) {
        tinyasr_free(m);
    }
}

JNIEXPORT jlong JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeSessionNew(
    JNIEnv *env,
    jclass clazz,
    jlong modelsHandle,
    jstring lang,
    jint beam,
    jboolean lowCpu
) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(uintptr_t)modelsHandle;
    if (m == NULL || lang == NULL) {
        throw_illegal_state(env, "مدل بارگذاری نشده است");
        return 0;
    }

    const char *lang_c = (*env)->GetStringUTFChars(env, lang, NULL);
    if (lang_c == NULL) {
        throw_illegal_state(env, "خطا در خواندن کد زبان");
        return 0;
    }

    char err[512];
    err[0] = '\0';
    tinyasr_session *session = tinyasr_session_new(
        m,
        lang_c,
        monotonic_clock_seconds,
        beam > 0 ? (uint32_t)beam : 0u,
        lowCpu ? 1 : 0,
        err,
        sizeof(err)
    );
    (*env)->ReleaseStringUTFChars(env, lang, lang_c);

    if (session == NULL) {
        throw_illegal_state(env, err[0] != '\0' ? err : "ایجاد نشست زنده ناموفق بود");
        return 0;
    }
    return (jlong)(uintptr_t)session;
}

JNIEXPORT jbyteArray JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeSessionPush(
    JNIEnv *env,
    jclass clazz,
    jlong sessionHandle,
    jfloatArray pcm,
    jint length
) {
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(uintptr_t)sessionHandle;
    if (s == NULL || pcm == NULL || length <= 0) {
        return NULL;
    }

    jsize arr_len = (*env)->GetArrayLength(env, pcm);
    size_t count = (size_t)(length < arr_len ? length : arr_len);
    jfloat *samples = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (samples == NULL) {
        return NULL;
    }

    const char *json = tinyasr_session_push(s, (const float *)samples, count);
    (*env)->ReleaseFloatArrayElements(env, pcm, samples, JNI_ABORT);

    return cstr_to_byte_array(env, json);
}

JNIEXPORT jbyteArray JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeSessionFinish(
    JNIEnv *env,
    jclass clazz,
    jlong sessionHandle
) {
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(uintptr_t)sessionHandle;
    if (s == NULL) {
        return NULL;
    }
    const char *json = tinyasr_session_finish(s);
    return cstr_to_byte_array(env, json);
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeSessionFree(
    JNIEnv *env,
    jclass clazz,
    jlong sessionHandle
) {
    (void)env;
    (void)clazz;
    tinyasr_session *s = (tinyasr_session *)(uintptr_t)sessionHandle;
    if (s != NULL) {
        tinyasr_session_free(s);
    }
}

JNIEXPORT jlong JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFileNew(
    JNIEnv *env,
    jclass clazz,
    jlong modelsHandle,
    jstring lang,
    jint beam
) {
    (void)clazz;
    const tinyasr_models *m = (const tinyasr_models *)(uintptr_t)modelsHandle;
    if (m == NULL || lang == NULL) {
        throw_illegal_state(env, "مدل بارگذاری نشده است");
        return 0;
    }

    const char *lang_c = (*env)->GetStringUTFChars(env, lang, NULL);
    if (lang_c == NULL) {
        throw_illegal_state(env, "خطا در خواندن کد زبان");
        return 0;
    }

    char err[512];
    err[0] = '\0';
    tinyasr_file *file = tinyasr_file_new(
        m,
        lang_c,
        beam > 0 ? (uint32_t)beam : 0u,
        err,
        sizeof(err)
    );
    (*env)->ReleaseStringUTFChars(env, lang, lang_c);

    if (file == NULL) {
        throw_illegal_state(env, err[0] != '\0' ? err : "ایجاد پردازشگر فایل ناموفق بود");
        return 0;
    }
    return (jlong)(uintptr_t)file;
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFilePush(
    JNIEnv *env,
    jclass clazz,
    jlong fileHandle,
    jfloatArray pcm,
    jint length
) {
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)fileHandle;
    if (f == NULL || pcm == NULL || length <= 0) {
        return;
    }

    jsize arr_len = (*env)->GetArrayLength(env, pcm);
    size_t count = (size_t)(length < arr_len ? length : arr_len);
    jfloat *samples = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (samples == NULL) {
        return;
    }

    tinyasr_file_push(f, (const float *)samples, count);
    (*env)->ReleaseFloatArrayElements(env, pcm, samples, JNI_ABORT);
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFileFinish(
    JNIEnv *env,
    jclass clazz,
    jlong fileHandle
) {
    (void)env;
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)fileHandle;
    if (f != NULL) {
        tinyasr_file_finish(f);
    }
}

JNIEXPORT jbyteArray JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFileNext(
    JNIEnv *env,
    jclass clazz,
    jlong fileHandle
) {
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)fileHandle;
    if (f == NULL) {
        return NULL;
    }
    const char *json = tinyasr_file_next(f);
    return cstr_to_byte_array(env, json);
}

JNIEXPORT jfloat JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFileProgress(
    JNIEnv *env,
    jclass clazz,
    jlong fileHandle
) {
    (void)env;
    (void)clazz;
    const tinyasr_file *f = (const tinyasr_file *)(uintptr_t)fileHandle;
    return (jfloat)tinyasr_file_progress(f);
}

JNIEXPORT jfloat JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFilePosition(
    JNIEnv *env,
    jclass clazz,
    jlong fileHandle
) {
    (void)env;
    (void)clazz;
    const tinyasr_file *f = (const tinyasr_file *)(uintptr_t)fileHandle;
    return (jfloat)tinyasr_file_position(f);
}

JNIEXPORT void JNICALL
Java_com_offlineai_app_engine_asr_TinyAsrNative_nativeFileFree(
    JNIEnv *env,
    jclass clazz,
    jlong fileHandle
) {
    (void)env;
    (void)clazz;
    tinyasr_file *f = (tinyasr_file *)(uintptr_t)fileHandle;
    if (f != NULL) {
        tinyasr_file_free(f);
    }
}
