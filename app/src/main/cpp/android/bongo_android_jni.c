#include "bongo_android_engine.h"

#include <jni.h>
#include <stdint.h>
#include <stdlib.h>

static BongoAndroidEngine *from_handle(jlong handle) {
    return (BongoAndroidEngine *)(intptr_t)handle;
}

static jstring to_jstring_and_free(JNIEnv *env, char *str) {
    if (!str) return (*env)->NewStringUTF(env, "{}");
    jstring result = (*env)->NewStringUTF(env, str);
    free(str);
    return result;
}

static jlong JNICALL jni_create(JNIEnv *env, jclass clazz, jstring asset_root, jstring data_root) {
    (void)clazz;
    const char *assets = (*env)->GetStringUTFChars(env, asset_root, NULL);
    const char *data = (*env)->GetStringUTFChars(env, data_root, NULL);
    BongoAndroidEngine *engine = bongo_android_engine_create(assets, data);
    (*env)->ReleaseStringUTFChars(env, asset_root, assets);
    (*env)->ReleaseStringUTFChars(env, data_root, data);
    return (jlong)(intptr_t)engine;
}

static void JNICALL jni_destroy(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env; (void)clazz;
    bongo_android_engine_destroy(from_handle(handle));
}

static void JNICALL jni_on_surface_created(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env; (void)clazz;
    bongo_android_engine_on_surface_created(from_handle(handle));
}

static void JNICALL jni_on_surface_changed(JNIEnv *env, jclass clazz, jlong handle,
    jint width, jint height) {
    (void)env; (void)clazz;
    bongo_android_engine_on_surface_changed(from_handle(handle), width, height);
}

static void JNICALL jni_on_draw_frame(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env; (void)clazz;
    bongo_android_engine_on_draw_frame(from_handle(handle));
}

static void JNICALL jni_on_pause(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env; (void)clazz;
    bongo_android_engine_on_pause(from_handle(handle));
}

static void JNICALL jni_on_resume(JNIEnv *env, jclass clazz, jlong handle) {
    (void)env; (void)clazz;
    bongo_android_engine_on_resume(from_handle(handle));
}

static void JNICALL jni_set_clear_color(JNIEnv *env, jclass clazz, jlong handle,
    jfloat r, jfloat g, jfloat b) {
    (void)env; (void)clazz;
    bongo_android_engine_set_clear_color(from_handle(handle), r, g, b);
}

static jstring JNICALL jni_get_state_json(JNIEnv *env, jclass clazz, jlong handle) {
    (void)clazz;
    return to_jstring_and_free(env, bongo_android_engine_get_state_json(from_handle(handle)));
}

static jboolean JNICALL jni_select_model(JNIEnv *env, jclass clazz, jlong handle, jstring model_id) {
    (void)clazz;
    const char *id = (*env)->GetStringUTFChars(env, model_id, NULL);
    bool ok = bongo_android_engine_select_model(from_handle(handle), id);
    (*env)->ReleaseStringUTFChars(env, model_id, id);
    return ok ? JNI_TRUE : JNI_FALSE;
}

static jstring JNICALL jni_import_model(JNIEnv *env, jclass clazz, jlong handle, jstring source_dir) {
    (void)clazz;
    const char *src = (*env)->GetStringUTFChars(env, source_dir, NULL);
    char *json = bongo_android_engine_import_model(from_handle(handle), src);
    (*env)->ReleaseStringUTFChars(env, source_dir, src);
    return to_jstring_and_free(env, json);
}

static jboolean JNICALL jni_remove_model(JNIEnv *env, jclass clazz, jlong handle, jstring model_id) {
    (void)clazz;
    const char *id = (*env)->GetStringUTFChars(env, model_id, NULL);
    bool ok = bongo_android_engine_remove_model(from_handle(handle), id);
    (*env)->ReleaseStringUTFChars(env, model_id, id);
    return ok ? JNI_TRUE : JNI_FALSE;
}

static void JNICALL jni_key_event(JNIEnv *env, jclass clazz, jlong handle,
    jstring key_name, jboolean down) {
    (void)clazz;
    const char *key = (*env)->GetStringUTFChars(env, key_name, NULL);
    bongo_android_engine_key_event(from_handle(handle), key, down == JNI_TRUE);
    (*env)->ReleaseStringUTFChars(env, key_name, key);
}

static void JNICALL jni_pointer_event(JNIEnv *env, jclass clazz, jlong handle,
    jfloat norm_x, jfloat norm_y, jboolean left_down, jboolean right_down) {
    (void)env; (void)clazz;
    bongo_android_engine_pointer_event(from_handle(handle), norm_x, norm_y,
        left_down == JNI_TRUE, right_down == JNI_TRUE);
}

static void JNICALL jni_gamepad_button(JNIEnv *env, jclass clazz, jlong handle,
    jstring button_name, jboolean down) {
    (void)clazz;
    const char *btn = (*env)->GetStringUTFChars(env, button_name, NULL);
    bongo_android_engine_gamepad_button(from_handle(handle), btn, down == JNI_TRUE);
    (*env)->ReleaseStringUTFChars(env, button_name, btn);
}

static void JNICALL jni_gamepad_axis(JNIEnv *env, jclass clazz, jlong handle,
    jstring axis_name, jfloat value) {
    (void)clazz;
    const char *axis = (*env)->GetStringUTFChars(env, axis_name, NULL);
    bongo_android_engine_gamepad_axis(from_handle(handle), axis, value);
    (*env)->ReleaseStringUTFChars(env, axis_name, axis);
}

static jboolean JNICALL jni_trigger_behavior(JNIEnv *env, jclass clazz, jlong handle,
    jstring behavior_id) {
    (void)clazz;
    const char *id = (*env)->GetStringUTFChars(env, behavior_id, NULL);
    bool ok = bongo_android_engine_trigger_behavior(from_handle(handle), id);
    (*env)->ReleaseStringUTFChars(env, behavior_id, id);
    return ok ? JNI_TRUE : JNI_FALSE;
}

static void JNICALL jni_update_config(JNIEnv *env, jclass clazz, jlong handle,
    jboolean mirror, jboolean mouse_mirror, jboolean ignore_mouse, jboolean audio_enabled,
    jfloat auto_release_seconds, jint max_fps, jint theme, jint language) {
    (void)env; (void)clazz;
    bongo_android_engine_update_config(from_handle(handle),
        mirror == JNI_TRUE, mouse_mirror == JNI_TRUE,
        ignore_mouse == JNI_TRUE, audio_enabled == JNI_TRUE,
        auto_release_seconds, max_fps, theme, language);
}

static const JNINativeMethod g_methods[] = {
    {"nativeCreate", "(Ljava/lang/String;Ljava/lang/String;)J", (void *)jni_create},
    {"nativeDestroy", "(J)V", (void *)jni_destroy},
    {"nativeOnSurfaceCreated", "(J)V", (void *)jni_on_surface_created},
    {"nativeOnSurfaceChanged", "(JII)V", (void *)jni_on_surface_changed},
    {"nativeOnDrawFrame", "(J)V", (void *)jni_on_draw_frame},
    {"nativeOnPause", "(J)V", (void *)jni_on_pause},
    {"nativeOnResume", "(J)V", (void *)jni_on_resume},
    {"nativeSetClearColor", "(JFFF)V", (void *)jni_set_clear_color},
    {"nativeGetStateJson", "(J)Ljava/lang/String;", (void *)jni_get_state_json},
    {"nativeSelectModel", "(JLjava/lang/String;)Z", (void *)jni_select_model},
    {"nativeImportModel", "(JLjava/lang/String;)Ljava/lang/String;", (void *)jni_import_model},
    {"nativeRemoveModel", "(JLjava/lang/String;)Z", (void *)jni_remove_model},
    {"nativeKeyEvent", "(JLjava/lang/String;Z)V", (void *)jni_key_event},
    {"nativePointerEvent", "(JFFZZ)V", (void *)jni_pointer_event},
    {"nativeGamepadButton", "(JLjava/lang/String;Z)V", (void *)jni_gamepad_button},
    {"nativeGamepadAxis", "(JLjava/lang/String;F)V", (void *)jni_gamepad_axis},
    {"nativeTriggerBehavior", "(JLjava/lang/String;)Z", (void *)jni_trigger_behavior},
    {"nativeUpdateConfig", "(JZZZZFIII)V", (void *)jni_update_config}
};

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)reserved;
    JNIEnv *env = NULL;
    if ((*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) {
        return JNI_ERR;
    }
    jclass bridge = (*env)->FindClass(env, "com/gloscai/bongo_cat/nativebridge/BongoCatNativeBridge");
    if (!bridge) return JNI_ERR;
    if ((*env)->RegisterNatives(env, bridge, g_methods,
            (jint)(sizeof(g_methods) / sizeof(g_methods[0]))) != JNI_OK) {
        return JNI_ERR;
    }
    return JNI_VERSION_1_6;
}
