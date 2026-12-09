# Keep JNI native bridge methods and callbacks
-keepclassmembers class com.gloscai.bongo_cat.nativebridge.BongoCatNativeBridge {
    native <methods>;
}
