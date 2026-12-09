package com.gloscai.bongo_cat.nativebridge

object BongoCatNativeBridge {
    init {
        System.loadLibrary("bongocat_android")
    }

    external fun nativeCreate(assetRoot: String, dataRoot: String): Long
    external fun nativeDestroy(handle: Long)

    external fun nativeOnSurfaceCreated(handle: Long)
    external fun nativeOnSurfaceChanged(handle: Long, width: Int, height: Int)
    external fun nativeOnDrawFrame(handle: Long)
    external fun nativeOnPause(handle: Long)
    external fun nativeOnResume(handle: Long)

    external fun nativeSetClearColor(handle: Long, r: Float, g: Float, b: Float)
    external fun nativeGetStateJson(handle: Long): String

    external fun nativeSelectModel(handle: Long, modelId: String): Boolean
    external fun nativeImportModel(handle: Long, sourceDir: String): String
    external fun nativeRemoveModel(handle: Long, modelId: String): Boolean

    external fun nativeKeyEvent(handle: Long, keyName: String, down: Boolean)
    external fun nativePointerEvent(
        handle: Long,
        normX: Float,
        normY: Float,
        leftDown: Boolean,
        rightDown: Boolean,
    )
    external fun nativeGamepadButton(handle: Long, buttonName: String, down: Boolean)
    external fun nativeGamepadAxis(handle: Long, axisName: String, value: Float)
    external fun nativeTriggerBehavior(handle: Long, behaviorId: String): Boolean

    external fun nativeUpdateConfig(
        handle: Long,
        mirror: Boolean,
        mouseMirror: Boolean,
        ignoreMouse: Boolean,
        audioEnabled: Boolean,
        autoReleaseSeconds: Float,
        maxFps: Int,
        theme: Int,
        language: Int,
    )
}
