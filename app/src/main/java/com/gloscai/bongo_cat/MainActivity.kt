package com.gloscai.bongo_cat

import android.content.res.Configuration
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.gloscai.bongo_cat.data.KeyCodeMapper
import com.gloscai.bongo_cat.nativebridge.ModelMode
import com.gloscai.bongo_cat.ui.BongoCatUiState
import com.gloscai.bongo_cat.ui.BongoCatViewModel
import com.gloscai.bongo_cat.ui.canvas.BongoCatGLSurfaceView
import com.gloscai.bongo_cat.ui.components.InteractiveDeck
import com.gloscai.bongo_cat.ui.components.ModelManagerSheet
import com.gloscai.bongo_cat.ui.components.QuickBehaviorBar
import com.gloscai.bongo_cat.ui.components.SettingsSheet
import com.gloscai.bongo_cat.ui.components.TopBar
import com.gloscai.bongo_cat.ui.theme.BongoCatTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BongoCatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsState()
            val importPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    viewModel.importModelFromUri(uri)
                }
            }

            BongoCatTheme(themeMode = state.engineState.config.theme) {
                BongoCatAppScreen(
                    state = state,
                    viewModel = viewModel,
                    onPickModelZip = {
                        importPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                    },
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onPause()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        ) {
            KeyCodeMapper.mapGamepadKeyCode(keyCode)?.let { btn ->
                if (event.repeatCount == 0) viewModel.onGamepadButton(btn, true)
                return true
            }
        }
        if ((event.source and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD) {
            KeyCodeMapper.mapKeyCodeToBongoName(keyCode)?.let { key ->
                if (event.repeatCount == 0) viewModel.onKeyEvent(key, true)
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        ) {
            KeyCodeMapper.mapGamepadKeyCode(keyCode)?.let { btn ->
                viewModel.onGamepadButton(btn, false)
                return true
            }
        }
        if ((event.source and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD) {
            KeyCodeMapper.mapKeyCodeToBongoName(keyCode)?.let { key ->
                viewModel.onKeyEvent(key, false)
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            viewModel.onGamepadAxis("LeftStickX", event.getAxisValue(MotionEvent.AXIS_X))
            viewModel.onGamepadAxis("LeftStickY", event.getAxisValue(MotionEvent.AXIS_Y))
            viewModel.onGamepadAxis("RightStickX", event.getAxisValue(MotionEvent.AXIS_Z))
            viewModel.onGamepadAxis("RightStickY", event.getAxisValue(MotionEvent.AXIS_RZ))
            viewModel.onGamepadAxis("LeftTrigger2", event.getAxisValue(MotionEvent.AXIS_LTRIGGER))
            viewModel.onGamepadAxis("RightTrigger2", event.getAxisValue(MotionEvent.AXIS_RTRIGGER))
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}

@Composable
private fun BongoCatAppScreen(
    state: BongoCatUiState,
    viewModel: BongoCatViewModel,
    onPickModelZip: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val currentModel = state.engineState.models.firstOrNull {
        it.id == state.engineState.currentModelId
    }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopBar(
                currentModel = currentModel,
                currentMode = state.engineState.currentMode,
                themeMode = state.engineState.config.theme,
                onCycleTheme = viewModel::cycleTheme,
                onOpenModels = { viewModel.setShowModelsSheet(true) },
                onOpenSettings = { viewModel.setShowSettingsSheet(true) },
            )
        },
    ) { innerPadding ->
        if (!state.ready) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CanvasStageCard(
                        state = state,
                        viewModel = viewModel,
                        modifier = Modifier.weight(1f),
                    )
                    QuickBehaviorBar(
                        behaviors = state.engineState.behaviors,
                        activeExpression = state.engineState.activeExpression,
                        strings = state.strings,
                        onTrigger = { viewModel.triggerBehavior(it.id) },
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    InteractiveDeck(
                        mode = state.engineState.currentMode,
                        pressedKeys = state.pressedKeys,
                        hapticsEnabled = state.hapticsEnabled,
                        strings = state.strings,
                        onKeyEvent = viewModel::onKeyEvent,
                        onGamepadButton = viewModel::onGamepadButton,
                        onGamepadAxis = viewModel::onGamepadAxis,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CanvasStageCard(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                )

                QuickBehaviorBar(
                    behaviors = state.engineState.behaviors,
                    activeExpression = state.engineState.activeExpression,
                    strings = state.strings,
                    onTrigger = { viewModel.triggerBehavior(it.id) },
                )

                InteractiveDeck(
                    mode = state.engineState.currentMode,
                    pressedKeys = state.pressedKeys,
                    hapticsEnabled = state.hapticsEnabled,
                    strings = state.strings,
                    onKeyEvent = viewModel::onKeyEvent,
                    onGamepadButton = viewModel::onGamepadButton,
                    onGamepadAxis = viewModel::onGamepadAxis,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }

    if (state.showModelsSheet) {
        ModelManagerSheet(
            models = state.engineState.models,
            currentModelId = state.engineState.currentModelId,
            isImporting = state.isImporting,
            strings = state.strings,
            onSelectModel = viewModel::selectModel,
            onDeleteModel = viewModel::removeModel,
            onImportClick = onPickModelZip,
            onDismiss = { viewModel.setShowModelsSheet(false) },
        )
    }

    if (state.showSettingsSheet) {
        SettingsSheet(
            config = state.engineState.config,
            hasCubism = state.engineState.hasCubism,
            hapticsEnabled = state.hapticsEnabled,
            strings = state.strings,
            onUpdateConfig = viewModel::updateConfig,
            onToggleHaptics = viewModel::setHapticsEnabled,
            onDismiss = { viewModel.setShowSettingsSheet(false) },
        )
    }
}

@Composable
private fun CanvasStageCard(
    state: BongoCatUiState,
    viewModel: BongoCatViewModel,
    modifier: Modifier = Modifier,
) {
    val stageColor = MaterialTheme.colorScheme.surface
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = stageColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BongoCatGLSurfaceView(
                engineHandle = state.engineHandle,
                currentMode = state.engineState.currentMode,
                maxFps = state.engineState.config.maxFps,
                backgroundColor = stageColor,
                onPawKey = { key, down ->
                    if (state.engineState.currentMode == ModelMode.GAMEPAD) {
                        viewModel.onGamepadButton(key, down)
                    } else {
                        viewModel.onKeyEvent(key, down)
                    }
                },
                onPointer = viewModel::onPointerEvent,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp)),
            )

            Text(
                text = state.strings.tapCanvasHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
            )
        }
    }
}
