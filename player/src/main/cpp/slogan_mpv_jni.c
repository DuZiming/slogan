/* Slogan 自有 mpv JNI 封装（LGPL 合规：动态链接 libmpv，自有代码）。
 * 渲染架构（A55 实证多轮后裁定）：wid = android.view.Surface 全局引用 +
 * vo=gpu + mpv 自带 android EGL 上下文（context_android.c）。mpv 自建
 * EGL 配置/上下文与自身 shader 匹配；外部自管 EGL + mpv_render_context
 * 的路线在本构建（mpv v0.40 + libplacebo master）上 shader 生成损坏
 * （texture0 等 uniform 未声明 → 黑屏），已废弃。
 * 事件通过专职事件线程（mpv_wait_event）→ JNI 回调 Kotlin。 */
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include <android/log.h>
#include <mpv/client.h>

#define TAG "SloganMpv"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

/* libavutil（Android 构建才有）：注册 JavaVM。mpv 的 vo/gpu/android 与
 * ffmpeg 的 mediacodec 都从这里取 VM（libmpv 作为 dlopen 依赖，其自身
 * JNI_OnLoad 不会被 JVM 调用，必须显式注册——A55 实证
 * "No Java virtual machine has been registered"）。 */
extern int av_jni_set_java_vm(void *vm, void *log_ctx);

/* ---- 实例状态 ---- */
typedef struct {
    mpv_handle *mpv;
    pthread_mutex_t lock;
    pthread_t event_thread;
    volatile int event_running;
    jobject wid_surface_ref; /* 交给 mpv 的 android.view.Surface 全局引用 */
    JavaVM *jvm;
    jobject global_ref; /* Kotlin MpvCore 实例，事件回调用 */
} SloganMpv;

/* ---- mpv 事件 → Kotlin 回调 ----
 * 局部引用纪律（评审 F1，长片崩溃根因）：AttachCurrentThread 的线程没有
 * 返回间隙的自动清理，事件路径创建的局部引用会一直累积到 DetachCurrentThread
 * ——日志洪泛下数分钟打爆 8192 槽 local ref table（abort）。
 * 对策：event_loop 里每个事件 PushLocalFrame(24)/PopLocalFrame 批量回收
 * （覆盖 call_kotlin_event 与 dispatch 内的所有直接 JNI 调用）。 */
static void call_kotlin_event(SloganMpv *s, const char *method, const char *sig, ...) {
    JNIEnv *env;
    int attached = 0;
    if ((*s->jvm)->GetEnv(s->jvm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) {
        (*s->jvm)->AttachCurrentThread(s->jvm, &env, NULL);
        attached = 1;
    }
    if (env && s->global_ref) {
        jclass cls = (*env)->GetObjectClass(env, s->global_ref);
        jmethodID mid = (*env)->GetMethodID(env, cls, method, sig);
        if (mid) {
            va_list args;
            va_start(args, sig);
            /* 调用方保证参数匹配——仅支持常见签名组合 */
            if (strcmp(sig, "(Ljava/lang/String;D)V") == 0) {
                jstring name = (*env)->NewStringUTF(env, va_arg(args, const char*));
                double val = va_arg(args, double);
                (*env)->CallVoidMethod(env, s->global_ref, mid, name, val);
            } else if (strcmp(sig, "(Ljava/lang/String;Z)V") == 0) {
                jstring name = (*env)->NewStringUTF(env, va_arg(args, const char*));
                int val = va_arg(args, int);
                (*env)->CallVoidMethod(env, s->global_ref, mid, name, (jboolean)val);
            } else if (strcmp(sig, "(Ljava/lang/String;J)V") == 0) {
                jstring name = (*env)->NewStringUTF(env, va_arg(args, const char*));
                long val = va_arg(args, long);
                (*env)->CallVoidMethod(env, s->global_ref, mid, name, (jlong)val);
            } else if (strcmp(sig, "(Ljava/lang/String;)V") == 0) {
                jstring name = (*env)->NewStringUTF(env, va_arg(args, const char*));
                (*env)->CallVoidMethod(env, s->global_ref, mid, name);
            } else if (strcmp(sig, "(I)V") == 0) {
                int val = va_arg(args, int);
                (*env)->CallVoidMethod(env, s->global_ref, mid, (jint)val);
            }
            va_end(args);
        }
    }
    if (attached) (*s->jvm)->DetachCurrentThread(s->jvm);
}

/* mpv wakeup 回调已移除：mpv 客户端 API 禁止在 wakeup 回调里重入（曾与
 * mpv_request_log_messages 互锁死锁）。事件改为专职线程阻塞在 mpv_wait_event。 */

/* ---- JNI 导出 ---- */

JNIEXPORT jlong JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeCreate(JNIEnv *env, jobject thiz) {
    SloganMpv *s = calloc(1, sizeof(SloganMpv));
    if (!s) return 0;

    (*env)->GetJavaVM(env, &s->jvm);
    s->global_ref = (*env)->NewGlobalRef(env, thiz);
    pthread_mutex_init(&s->lock, NULL);

    /* 注册 JVM 给 ffmpeg/mpv 的 Android 后端（mediacodec、vo android 上下文） */
    av_jni_set_java_vm((void *)s->jvm, NULL);

    s->mpv = mpv_create();
    if (!s->mpv) { free(s); return 0; }

    LOGD("nativeCreate: mpv=%p", s->mpv);
    return (jlong)(intptr_t)s;
}

/* 事件分发（只能在事件线程调用）：属性/日志/播放事件 → Kotlin 回调 */
static void dispatch_mpv_event(SloganMpv *s, JNIEnv *env, mpv_event *event) {
    switch (event->event_id) {
    case MPV_EVENT_PROPERTY_CHANGE: {
        mpv_event_property *prop = event->data;
        if (!prop) break;
        if (prop->format == MPV_FORMAT_DOUBLE) {
            call_kotlin_event(s, "eventProperty", "(Ljava/lang/String;D)V",
                               prop->name, *(double *)prop->data);
        } else if (prop->format == MPV_FORMAT_FLAG) {
            call_kotlin_event(s, "eventProperty", "(Ljava/lang/String;Z)V",
                               prop->name, (int)(*(int *)prop->data));
        } else if (prop->format == MPV_FORMAT_STRING) {
            jstring jname = (*env)->NewStringUTF(env, prop->name);
            jstring jval = (*env)->NewStringUTF(env, *(char **)prop->data);
            jclass cls = (*env)->GetObjectClass(env, s->global_ref);
            jmethodID mid = (*env)->GetMethodID(env, cls, "eventProperty", "(Ljava/lang/String;Ljava/lang/String;)V");
            if (mid) (*env)->CallVoidMethod(env, s->global_ref, mid, jname, jval);
        } else if (prop->format == MPV_FORMAT_INT64) {
            call_kotlin_event(s, "eventProperty", "(Ljava/lang/String;J)V",
                               prop->name, (long)(*(int64_t *)prop->data));
        } else if (prop->format == MPV_FORMAT_NODE) {
            /* observeProperty 用 NODE 注册；常见数值/布尔在此归一化投递 */
            mpv_node *node = prop->data;
            switch (node ? node->format : MPV_FORMAT_NONE) {
            case MPV_FORMAT_DOUBLE:
                call_kotlin_event(s, "eventProperty", "(Ljava/lang/String;D)V",
                                   prop->name, node->u.double_);
                break;
            case MPV_FORMAT_FLAG:
                call_kotlin_event(s, "eventProperty", "(Ljava/lang/String;Z)V",
                                   prop->name, (int)node->u.flag);
                break;
            case MPV_FORMAT_INT64:
                call_kotlin_event(s, "eventProperty", "(Ljava/lang/String;J)V",
                                   prop->name, (long)node->u.int64);
                break;
            case MPV_FORMAT_STRING: {
                jstring jname = (*env)->NewStringUTF(env, prop->name);
                jstring jval = (*env)->NewStringUTF(env, node->u.string);
                jclass cls = (*env)->GetObjectClass(env, s->global_ref);
                jmethodID mid = (*env)->GetMethodID(env, cls, "eventProperty", "(Ljava/lang/String;Ljava/lang/String;)V");
                if (mid) (*env)->CallVoidMethod(env, s->global_ref, mid, jname, jval);
                break;
            }
            default:
                break;
            }
        } else if (prop->format == MPV_FORMAT_NONE) {
            /* 属性不可用 */
            jstring jname = (*env)->NewStringUTF(env, prop->name);
            jclass cls = (*env)->GetObjectClass(env, s->global_ref);
            jmethodID mid = (*env)->GetMethodID(env, cls, "eventProperty", "(Ljava/lang/String;)V");
            if (mid) (*env)->CallVoidMethod(env, s->global_ref, mid, jname);
        }
        break;
    }
    case MPV_EVENT_LOG_MESSAGE: {
        mpv_event_log_message *msg = event->data;
        jstring jprefix = (*env)->NewStringUTF(env, msg->prefix);
        jstring jtext = (*env)->NewStringUTF(env, msg->text);
        jclass cls = (*env)->GetObjectClass(env, s->global_ref);
        jmethodID mid = (*env)->GetMethodID(env, cls, "logMessage", "(Ljava/lang/String;ILjava/lang/String;)V");
        if (mid) (*env)->CallVoidMethod(env, s->global_ref, mid, jprefix, (jint)msg->log_level, jtext);
        break;
    }
    case MPV_EVENT_FILE_LOADED:
    case MPV_EVENT_START_FILE:
    case MPV_EVENT_END_FILE:
    case MPV_EVENT_IDLE:
    case MPV_EVENT_SEEK:
    case MPV_EVENT_PLAYBACK_RESTART: {
        jclass cls = (*env)->GetObjectClass(env, s->global_ref);
        jmethodID mid = (*env)->GetMethodID(env, cls, "mpvEvent", "(I)V");
        if (mid) (*env)->CallVoidMethod(env, s->global_ref, mid, (jint)event->event_id);
        break;
    }
    default: break;
    }
}

/* 专职事件线程：阻塞在 mpv_wait_event，串行分发到 Kotlin。
 * 取代 wakeup→Kotlin→重入 wait_event 的旧路径（mpv API 禁止回调重入）。 */
static void *event_loop(void *arg) {
    SloganMpv *s = (SloganMpv *)arg;
    JNIEnv *env = NULL;
    if ((*s->jvm)->AttachCurrentThread(s->jvm, &env, NULL) != JNI_OK) return NULL;
    while (s->event_running) {
        mpv_event *event = mpv_wait_event(s->mpv, 0.5);
        if (event->event_id == MPV_EVENT_NONE) continue;
        /* 每事件一帧（F1）：dispatch 期间创建的全部局部引用统一回收 */
        if ((*env)->PushLocalFrame(env, 24) == 0) {
            dispatch_mpv_event(s, env, event);
            (*env)->PopLocalFrame(env, NULL);
        } else {
            dispatch_mpv_event(s, env, event); /* 帧失败兜底：照常分发 */
        }
        if (event->event_id == MPV_EVENT_SHUTDOWN) break;
    }
    (*s->jvm)->DetachCurrentThread(s->jvm);
    return NULL;
}

JNIEXPORT jboolean JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeInit(JNIEnv *env, jobject thiz, jlong ptr) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s || !s->mpv) return JNI_FALSE;
    int r = mpv_initialize(s->mpv);
    LOGD("nativeInit: r=%d", r);
    if (r != 0) return JNI_FALSE;
    s->event_running = 1;
    pthread_create(&s->event_thread, NULL, event_loop, s);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeRequestLogMessages(JNIEnv *env, jobject thiz, jlong ptr, jstring level) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s || !s->mpv || !level) return;
    const char *lvl = (*env)->GetStringUTFChars(env, level, NULL);
    mpv_request_log_messages(s->mpv, lvl);
    (*env)->ReleaseStringUTFChars(env, level, lvl);
}

JNIEXPORT void JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeDestroy(JNIEnv *env, jobject thiz, jlong ptr) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return;
    /* 停事件线程（0.5s 超时自退，join 后才能动 s->mpv） */
    s->event_running = 0;
    if (s->event_thread) pthread_join(s->event_thread, NULL);
    if (s->wid_surface_ref) {
        int64_t none = -1;
        mpv_set_option(s->mpv, "wid", MPV_FORMAT_INT64, &none);
        (*env)->DeleteGlobalRef(env, s->wid_surface_ref);
        s->wid_surface_ref = NULL;
    }
    if (s->mpv) mpv_destroy(s->mpv);
    if (s->global_ref) (*env)->DeleteGlobalRef(env, s->global_ref);
    pthread_mutex_destroy(&s->lock);
    free(s);
}

JNIEXPORT jboolean JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeAttachSurface(
        JNIEnv *env, jobject thiz, jlong ptr, jobject surface) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s || !s->mpv || !surface) return JNI_FALSE;

    pthread_mutex_lock(&s->lock);
    /* 旧引用清理（Surface 重建再 attach 的场景） */
    if (s->wid_surface_ref) {
        (*env)->DeleteGlobalRef(env, s->wid_surface_ref);
        s->wid_surface_ref = NULL;
    }
    jobject ref = (*env)->NewGlobalRef(env, surface);
    pthread_mutex_unlock(&s->lock);
    if (!ref) { LOGE("attachSurface: NewGlobalRef failed"); return JNI_FALSE; }

    /* wid = Surface 全局引用（mpv-android 同款约定）：
     * vo=gpu + context_android 自建 EGL；vo_mediacodec_embed 也用同一 wid。 */
    int64_t wid = (int64_t)(intptr_t)ref;
    int r = mpv_set_option(s->mpv, "wid", MPV_FORMAT_INT64, &wid);
    if (r < 0) {
        LOGE("attachSurface: set wid failed: %d", r);
        (*env)->DeleteGlobalRef(env, ref);
        return JNI_FALSE;
    }
    s->wid_surface_ref = ref;
    LOGD("attachSurface: wid=%lld OK", (long long)wid);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeDetachSurface(JNIEnv *env, jobject thiz, jlong ptr) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return;
    pthread_mutex_lock(&s->lock);
    if (s->wid_surface_ref) {
        int64_t none = -1;
        mpv_set_option(s->mpv, "wid", MPV_FORMAT_INT64, &none);
        (*env)->DeleteGlobalRef(env, s->wid_surface_ref);
        s->wid_surface_ref = NULL;
    }
    pthread_mutex_unlock(&s->lock);
    LOGD("detachSurface: wid cleared");
}

/* ---- mpv 核心 API 直通 ---- */

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeCommand(
        JNIEnv *env, jobject thiz, jlong ptr, jobjectArray args) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s || !s->mpv) return -1;
    int argc = (*env)->GetArrayLength(env, args);
    const char **c_args = calloc(argc + 1, sizeof(char *));
    for (int i = 0; i < argc; i++) {
        jstring str = (jstring)(*env)->GetObjectArrayElement(env, args, i);
        c_args[i] = (*env)->GetStringUTFChars(env, str, NULL);
    }
    c_args[argc] = NULL;
    int r = mpv_command(s->mpv, c_args);
    for (int i = 0; i < argc; i++) {
        jstring str = (jstring)(*env)->GetObjectArrayElement(env, args, i);
        (*env)->ReleaseStringUTFChars(env, str, c_args[i]);
    }
    free(c_args);
    return r;
}

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeSetOptionString(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name, jstring value) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return -1;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    const char *c_val = (*env)->GetStringUTFChars(env, value, NULL);
    int r = mpv_set_option_string(s->mpv, c_name, c_val);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    (*env)->ReleaseStringUTFChars(env, value, c_val);
    return r;
}

/* ---- 属性读写 ---- */

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeGetPropertyInt(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return 0;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    double val;
    int r = mpv_get_property(s->mpv, c_name, MPV_FORMAT_DOUBLE, &val);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    return r == 0 ? (jint)(long)val : 0;
}

JNIEXPORT jdouble JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeGetPropertyDouble(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return 0;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    double val = 0;
    int r = mpv_get_property(s->mpv, c_name, MPV_FORMAT_DOUBLE, &val);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    return r == 0 ? val : 0;
}

JNIEXPORT jstring JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeGetPropertyString(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return NULL;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    char *val = mpv_get_property_string(s->mpv, c_name);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    if (!val) return NULL;
    jstring result = (*env)->NewStringUTF(env, val);
    mpv_free(val);
    return result;
}

JNIEXPORT jboolean JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeGetPropertyBoolean(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return JNI_FALSE;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    int val = 0;
    int r = mpv_get_property(s->mpv, c_name, MPV_FORMAT_FLAG, &val);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    return r == 0 ? (val != 0) : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeSetPropertyInt(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name, jint value) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return -1;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    double val = (double)value;
    int r = mpv_set_property(s->mpv, c_name, MPV_FORMAT_DOUBLE, &val);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    return r;
}

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeSetPropertyDouble(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name, jdouble value) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return -1;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    int r = mpv_set_property(s->mpv, c_name, MPV_FORMAT_DOUBLE, &value);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    return r;
}

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeSetPropertyString(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name, jstring value) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return -1;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    const char *c_val = (*env)->GetStringUTFChars(env, value, NULL);
    int r = mpv_set_property_string(s->mpv, c_name, c_val);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    (*env)->ReleaseStringUTFChars(env, value, c_val);
    return r;
}

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeSetPropertyBoolean(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name, jboolean value) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return -1;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    int val = value ? 1 : 0;
    int r = mpv_set_property(s->mpv, c_name, MPV_FORMAT_FLAG, &val);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    return r;
}

JNIEXPORT jint JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeObserveProperty(
        JNIEnv *env, jobject thiz, jlong ptr, jstring name, jint id) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    if (!s) return -1;
    const char *c_name = (*env)->GetStringUTFChars(env, name, NULL);
    int r = mpv_observe_property(s->mpv, id, c_name, MPV_FORMAT_NODE);
    (*env)->ReleaseStringUTFChars(env, name, c_name);
    return r;
}

JNIEXPORT jlong JNICALL
Java_com_slogan_tv_player_core_MpvCore_nativeGetMpvHandle(JNIEnv *env, jobject thiz, jlong ptr) {
    SloganMpv *s = (SloganMpv *)(intptr_t)ptr;
    return s ? (jlong)(intptr_t)s->mpv : 0;
}
