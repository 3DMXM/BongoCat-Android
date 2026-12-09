package com.gloscai.bongo_cat.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gloscai.bongo_cat.data.AppStrings
import com.gloscai.bongo_cat.data.AssetExtractor
import com.gloscai.bongo_cat.data.LocaleStrings
import com.gloscai.bongo_cat.nativebridge.BongoCatNativeBridge
import com.gloscai.bongo_cat.nativebridge.EngineConfig
import com.gloscai.bongo_cat.nativebridge.EngineState
import com.gloscai.bongo_cat.nativebridge.ImportResult
import com.gloscai.bongo_cat.nativebridge.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class BongoCatUiState(
    val ready: Boolean = false,
    val engineHandle: Long = 0L,
    val engineState: EngineState = EngineState(),
    val strings: AppStrings = LocaleStrings.load(File(""), 0),
    val pressedKeys: Set<String> = emptySet(),
    val hapticsEnabled: Boolean = true,
    val showModelsSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val isImporting: Boolean = false,
    val snackbarMessage: String? = null,
)

class BongoCatViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(BongoCatUiState())
    val uiState: StateFlow<BongoCatUiState> = _uiState.asStateFlow()

    private var assetRoot: File? = null
    private var engineHandle: Long = 0L

    init {
        initializeEngine()
    }

    private fun initializeEngine() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val extracted = withContext(Dispatchers.IO) {
                AssetExtractor.ensureExtracted(ctx)
            }
            assetRoot = extracted
            val dataDir = File(ctx.filesDir, "data").apply { mkdirs() }
            val handle = withContext(Dispatchers.IO) {
                BongoCatNativeBridge.nativeCreate(extracted.absolutePath, dataDir.absolutePath)
            }
            engineHandle = handle
            if (handle != 0L) {
                val stateJson = withContext(Dispatchers.IO) {
                    BongoCatNativeBridge.nativeGetStateJson(handle)
                }
                val parsed = EngineState.fromJson(stateJson)
                // Default to device locale on first launch if preferences didn't exist
                val prefsFile = File(dataDir, "preferences.json")
                val initialLang = if (!prefsFile.exists()) {
                    detectDefaultLanguageIndex()
                } else {
                    parsed.config.languageIndex
                }
                if (initialLang != parsed.config.languageIndex) {
                    applyConfigInternal(handle, parsed.config.copy(languageIndex = initialLang))
                } else {
                    refreshState(handle, extracted)
                }
            }
        }
    }

    private fun detectDefaultLanguageIndex(): Int {
        val locale = Locale.getDefault()
        return when {
            locale.language == "zh" && (locale.country == "TW" || locale.country == "HK") -> 2
            locale.language == "zh" -> 1
            locale.language == "fr" -> 3
            locale.language == "de" -> 4
            locale.language == "ja" -> 5
            locale.language == "ko" -> 6
            locale.language == "pt" -> 7
            locale.language == "ru" -> 8
            locale.language == "es" -> 9
            else -> 0
        }
    }

    private fun refreshState(handle: Long, assets: File) {
        val json = BongoCatNativeBridge.nativeGetStateJson(handle)
        val parsed = EngineState.fromJson(json)
        val strings = LocaleStrings.load(assets, parsed.config.languageIndex)
        _uiState.update {
            it.copy(
                ready = true,
                engineHandle = handle,
                engineState = parsed,
                strings = strings,
            )
        }
    }

    fun selectModel(modelId: String) {
        val handle = engineHandle
        val assets = assetRoot ?: return
        if (handle == 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            if (BongoCatNativeBridge.nativeSelectModel(handle, modelId)) {
                refreshState(handle, assets)
            }
        }
    }

    fun removeModel(modelId: String) {
        val handle = engineHandle
        val assets = assetRoot ?: return
        if (handle == 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            if (BongoCatNativeBridge.nativeRemoveModel(handle, modelId)) {
                refreshState(handle, assets)
            }
        }
    }

    fun importModelFromUri(uri: Uri) {
        val handle = engineHandle
        val assets = assetRoot ?: return
        if (handle == 0L) return
        _uiState.update { it.copy(isImporting = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val stagingDir = File(ctx.cacheDir, "import_stage_${System.currentTimeMillis()}")
            try {
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    AssetExtractor.extractZipSafely(stream, stagingDir)
                } ?: error("Cannot open selected archive")

                val resultJson = BongoCatNativeBridge.nativeImportModel(handle, stagingDir.absolutePath)
                val result = ImportResult.fromJson(resultJson)
                if (result.ok) {
                    refreshState(handle, assets)
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            snackbarMessage = it.strings.importSuccess,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            snackbarMessage = result.error.ifBlank { "Import failed" },
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        snackbarMessage = e.message ?: "Import failed",
                    )
                }
            } finally {
                stagingDir.deleteRecursively()
            }
        }
    }

    fun onKeyEvent(keyName: String, down: Boolean) {
        val handle = engineHandle
        if (handle == 0L) return
        BongoCatNativeBridge.nativeKeyEvent(handle, keyName, down)
        _uiState.update { state ->
            val next = if (down) state.pressedKeys + keyName else state.pressedKeys - keyName
            if (next == state.pressedKeys) state else state.copy(pressedKeys = next)
        }
    }

    fun onPointerEvent(normX: Float, normY: Float, leftDown: Boolean, rightDown: Boolean) {
        val handle = engineHandle
        if (handle == 0L) return
        BongoCatNativeBridge.nativePointerEvent(handle, normX, normY, leftDown, rightDown)
    }

    fun onGamepadButton(buttonName: String, down: Boolean) {
        val handle = engineHandle
        if (handle == 0L) return
        BongoCatNativeBridge.nativeGamepadButton(handle, buttonName, down)
        _uiState.update { state ->
            val next = if (down) state.pressedKeys + buttonName else state.pressedKeys - buttonName
            if (next == state.pressedKeys) state else state.copy(pressedKeys = next)
        }
    }

    fun onGamepadAxis(axisName: String, value: Float) {
        val handle = engineHandle
        if (handle == 0L) return
        BongoCatNativeBridge.nativeGamepadAxis(handle, axisName, value)
    }

    fun triggerBehavior(behaviorId: String) {
        val handle = engineHandle
        val assets = assetRoot ?: return
        if (handle == 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            if (BongoCatNativeBridge.nativeTriggerBehavior(handle, behaviorId)) {
                refreshState(handle, assets)
            }
        }
    }

    fun updateConfig(transform: (EngineConfig) -> EngineConfig) {
        val handle = engineHandle
        if (handle == 0L) return
        val nextConfig = transform(_uiState.value.engineState.config)
        viewModelScope.launch(Dispatchers.IO) {
            applyConfigInternal(handle, nextConfig)
        }
    }

    fun cycleTheme() {
        val current = _uiState.value.engineState.config.theme
        val next = when (current) {
            ThemeMode.AUTO -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.AUTO
        }
        updateConfig { it.copy(theme = next) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setShowModelsSheet(show: Boolean) {
        _uiState.update { it.copy(showModelsSheet = show) }
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun onPause() {
        if (engineHandle != 0L) {
            BongoCatNativeBridge.nativeOnPause(engineHandle)
        }
    }

    fun onResume() {
        if (engineHandle != 0L) {
            BongoCatNativeBridge.nativeOnResume(engineHandle)
        }
    }

    private fun applyConfigInternal(handle: Long, config: EngineConfig) {
        val assets = assetRoot ?: return
        BongoCatNativeBridge.nativeUpdateConfig(
            handle = handle,
            mirror = config.mirror,
            mouseMirror = config.mouseMirror,
            ignoreMouse = config.ignoreMouse,
            audioEnabled = config.audioEnabled,
            autoReleaseSeconds = config.autoReleaseSeconds,
            maxFps = config.maxFps,
            theme = config.theme.nativeValue,
            language = config.languageIndex,
        )
        refreshState(handle, assets)
    }

    override fun onCleared() {
        super.onCleared()
        if (engineHandle != 0L) {
            BongoCatNativeBridge.nativeDestroy(engineHandle)
            engineHandle = 0L
        }
    }
}
