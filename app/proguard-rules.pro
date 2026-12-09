# Keep JNI native bridge class name (looked up via FindClass in JNI_OnLoad) and native methods
-keep class com.gloscai.bongo_cat.nativebridge.BongoCatNativeBridge {
    *;
}
