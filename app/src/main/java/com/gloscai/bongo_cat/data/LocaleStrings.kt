package com.gloscai.bongo_cat.data

import org.json.JSONObject
import java.io.File

data class AppLocaleOption(
    val index: Int,
    val code: String,
    val displayName: String,
)

data class AppStrings(
    val appTitle: String,
    val settingsTitle: String,
    val modelsTitle: String,
    val themeMode: String,
    val themeAuto: String,
    val themeLight: String,
    val themeDark: String,
    val language: String,
    val mirrorMode: String,
    val mouseMirror: String,
    val ignoreTouch: String,
    val audioEnabled: String,
    val hapticsEnabled: String,
    val autoReleaseDelay: String,
    val maxFps: String,
    val importModelZip: String,
    val deleteModel: String,
    val deleteModelConfirm: String,
    val cancel: String,
    val confirm: String,
    val motions: String,
    val expressions: String,
    val effects: String,
    val sounds: String,
    val leftPaw: String,
    val rightPaw: String,
    val tapCanvasHint: String,
    val runtimeEngine: String,
    val runtimeBuiltin: String,
    val runtimeCubism: String,
    val runtimeCubismHint: String,
    val presetTag: String,
    val customTag: String,
    val noBehaviors: String,
    val importSuccess: String,
)

object LocaleStrings {
    val supportedLocales = listOf(
        AppLocaleOption(0, "en-US", "English"),
        AppLocaleOption(1, "zh-CN", "简体中文"),
        AppLocaleOption(2, "zh-TW", "繁體中文"),
        AppLocaleOption(3, "fr-FR", "Français"),
        AppLocaleOption(4, "de-DE", "Deutsch"),
        AppLocaleOption(5, "ja-JP", "日本語"),
        AppLocaleOption(6, "ko-KR", "한국어"),
        AppLocaleOption(7, "pt-BR", "Português"),
        AppLocaleOption(8, "ru-RU", "Русский"),
        AppLocaleOption(9, "es-ES", "Español"),
    )

    fun load(assetRoot: File, languageIndex: Int): AppStrings {
        val option = supportedLocales.getOrElse(languageIndex) { supportedLocales[0] }
        val isZh = option.code.startsWith("zh")
        val json = runCatching {
            val file = File(assetRoot, "locales/${option.code}.json")
            if (file.isFile) JSONObject(file.readText()) else null
        }.getOrNull()

        val pref = json?.optJSONObject("pages")?.optJSONObject("preference")
        val catLabels = pref?.optJSONObject("cat")?.optJSONObject("labels")
        val genLabels = pref?.optJSONObject("general")?.optJSONObject("labels")
        val genOpts = pref?.optJSONObject("general")?.optJSONObject("options")
        val modelObj = pref?.optJSONObject("model")
        val modelLabels = modelObj?.optJSONObject("labels")
        val modelHints = modelObj?.optJSONObject("hints")
        val behLabels = modelObj?.optJSONObject("behaviorModal")?.optJSONObject("labels")

        return AppStrings(
            appTitle = "BongoCat",
            settingsTitle = pref?.optString("title")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "偏好设置" else "Preferences",
            modelsTitle = modelObj?.optString("title")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "模型管理" else "Models",
            themeMode = genLabels?.optString("themeMode")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "主题" else "Theme",
            themeAuto = genOpts?.optString("auto")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "跟随系统" else "System",
            themeLight = genOpts?.optString("lightMode")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "亮色模式" else "Light",
            themeDark = genOpts?.optString("darkMode")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "暗色模式" else "Dark",
            language = genLabels?.optString("language")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "语言" else "Language",
            mirrorMode = catLabels?.optString("mirrorMode")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "镜像模式" else "Mirror Mode",
            mouseMirror = catLabels?.optString("mouseMirror")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "指针镜像" else "Pointer Mirror",
            ignoreTouch = if (isZh) "忽略画布跟随" else "Ignore Pointer Follow",
            audioEnabled = if (isZh) "动作音效" else "Motion Sound",
            hapticsEnabled = if (isZh) "触控震动反馈" else "Touch Haptics",
            autoReleaseDelay = catLabels?.optString("autoReleaseDelay")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "按键自动释放延迟" else "Auto Release Delay",
            maxFps = catLabels?.optString("maxFPS")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "最大帧率" else "Max FPS",
            importModelZip = if (isZh) "导入模型包 (ZIP)" else "Import Model (ZIP)",
            deleteModel = modelLabels?.optString("deleteModel")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "删除模型" else "Delete Model",
            deleteModelConfirm = modelHints?.optString("deleteModel")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "你确定要删除此模型吗？" else "Delete this imported model?",
            cancel = if (isZh) "取消" else "Cancel",
            confirm = if (isZh) "确认" else "Confirm",
            motions = behLabels?.optString("motion")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "动作" else "Motion",
            expressions = behLabels?.optString("expression")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "表情" else "Expression",
            effects = if (isZh) "特效" else "Effect",
            sounds = if (isZh) "音效" else "Sound",
            leftPaw = if (isZh) "左爪拍打" else "Left Paw",
            rightPaw = if (isZh) "右爪拍打" else "Right Paw",
            tapCanvasHint = if (isZh) "轻点或滑动猫咪互动" else "Tap or drag on BongoCat",
            runtimeEngine = if (isZh) "渲染后端" else "Render Backend",
            runtimeBuiltin = if (isZh) "内置 OpenGL ES 3.0 拍爪合成引擎" else "Built-in GLES 3.0 Paw Compositor",
            runtimeCubism = if (isZh) "Live2D Cubism Native SDK (完整骨骼)" else "Live2D Cubism Native SDK",
            runtimeCubismHint = if (isZh)
                "当前 APK 使用开源 GPU 拍爪合成引擎运行。如需完整 Live2D 骨骼动画，请将 Live2D Cubism SDK for Native 放入项目 vendor/CubismSdkForNative 后重新编译。"
            else
                "Running with the built-in GPU paw compositor. Place Live2D Cubism SDK for Native under vendor/CubismSdkForNative and rebuild for full skeletal animation.",
            presetTag = if (isZh) "内置" else "Built-in",
            customTag = if (isZh) "导入" else "Imported",
            noBehaviors = if (isZh) "当前模型暂无快捷动作或表情" else "No behaviors for this model",
            importSuccess = modelHints?.optString("importSuccess")?.takeIf { it.isNotBlank() }
                ?: if (isZh) "导入成功" else "Imported successfully",
        )
    }
}
