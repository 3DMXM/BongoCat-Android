package com.gloscai.bongo_cat.nativebridge

import org.json.JSONObject

enum class ModelMode(val id: String) {
    STANDARD("standard"),
    KEYBOARD("keyboard"),
    GAMEPAD("gamepad");

    companion object {
        fun fromId(value: String?): ModelMode =
            entries.firstOrNull { it.id == value } ?: STANDARD
    }
}

enum class BehaviorKind(val id: String) {
    MOTION("motion"),
    EXPRESSION("expression"),
    SOUND("sound"),
    EFFECT("effect");

    companion object {
        fun fromId(value: String?): BehaviorKind =
            entries.firstOrNull { it.id == value } ?: MOTION
    }
}

enum class ThemeMode(val nativeValue: Int) {
    AUTO(0),
    LIGHT(1),
    DARK(2);

    companion object {
        fun fromNative(value: Int): ThemeMode =
            entries.firstOrNull { it.nativeValue == value } ?: AUTO
    }
}

data class ModelInfo(
    val id: String,
    val displayName: String,
    val mode: ModelMode,
    val preset: Boolean,
    val coverPath: String,
)

data class BehaviorInfo(
    val id: String,
    val label: String,
    val kind: BehaviorKind,
    val group: String,
    val index: Int,
    val hasSound: Boolean,
)

data class EngineConfig(
    val mirror: Boolean = false,
    val mouseMirror: Boolean = false,
    val ignoreMouse: Boolean = false,
    val audioEnabled: Boolean = true,
    val autoReleaseSeconds: Float = 3.0f,
    val maxFps: Int = 60,
    val theme: ThemeMode = ThemeMode.AUTO,
    val languageIndex: Int = 0,
)

data class EngineState(
    val hasCubism: Boolean = false,
    val currentModelId: String = "standard",
    val currentMode: ModelMode = ModelMode.STANDARD,
    val activeExpression: Int = -1,
    val config: EngineConfig = EngineConfig(),
    val models: List<ModelInfo> = emptyList(),
    val behaviors: List<BehaviorInfo> = emptyList(),
) {
    companion object {
        fun fromJson(json: String): EngineState {
            val root = JSONObject(json)
            val cfgObj = root.optJSONObject("config") ?: JSONObject()
            val config = EngineConfig(
                mirror = cfgObj.optBoolean("mirror", false),
                mouseMirror = cfgObj.optBoolean("mouseMirror", false),
                ignoreMouse = cfgObj.optBoolean("ignoreMouse", false),
                audioEnabled = cfgObj.optBoolean("audioEnabled", true),
                autoReleaseSeconds = cfgObj.optDouble("autoReleaseSeconds", 3.0).toFloat(),
                maxFps = cfgObj.optInt("maxFps", 60),
                theme = ThemeMode.fromNative(cfgObj.optInt("theme", 0)),
                languageIndex = cfgObj.optInt("language", 0),
            )
            val modelsJson = root.optJSONArray("models")
            val models = buildList {
                if (modelsJson != null) {
                    for (i in 0 until modelsJson.length()) {
                        val item = modelsJson.getJSONObject(i)
                        add(
                            ModelInfo(
                                id = item.optString("id"),
                                displayName = item.optString("displayName"),
                                mode = ModelMode.fromId(item.optString("mode")),
                                preset = item.optBoolean("preset", false),
                                coverPath = item.optString("coverPath"),
                            )
                        )
                    }
                }
            }
            val behJson = root.optJSONArray("behaviors")
            val behaviors = buildList {
                if (behJson != null) {
                    for (i in 0 until behJson.length()) {
                        val item = behJson.getJSONObject(i)
                        add(
                            BehaviorInfo(
                                id = item.optString("id"),
                                label = item.optString("label"),
                                kind = BehaviorKind.fromId(item.optString("kind")),
                                group = item.optString("group"),
                                index = item.optInt("index", 0),
                                hasSound = item.optBoolean("hasSound", false),
                            )
                        )
                    }
                }
            }
            return EngineState(
                hasCubism = root.optBoolean("hasCubism", false),
                currentModelId = root.optString("currentModelId", "standard"),
                currentMode = ModelMode.fromId(root.optString("currentMode")),
                activeExpression = root.optInt("activeExpression", -1),
                config = config,
                models = models,
                behaviors = behaviors,
            )
        }
    }
}

data class ImportResult(
    val ok: Boolean,
    val modelId: String,
    val error: String,
) {
    companion object {
        fun fromJson(json: String): ImportResult {
            val root = JSONObject(json)
            return ImportResult(
                ok = root.optBoolean("ok", false),
                modelId = root.optString("modelId"),
                error = root.optString("error"),
            )
        }
    }
}
