package com.gloscai.bongo_cat.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gloscai.bongo_cat.data.AppStrings
import com.gloscai.bongo_cat.nativebridge.ModelMode
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class KeySpec(
    val display: String,
    val bongoName: String,
    val weight: Float = 1f,
)

@Composable
fun InteractiveDeck(
    mode: ModelMode,
    pressedKeys: Set<String>,
    hapticsEnabled: Boolean,
    strings: AppStrings,
    onKeyEvent: (String, Boolean) -> Unit,
    onGamepadButton: (String, Boolean) -> Unit,
    onGamepadAxis: (String, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        when (mode) {
            ModelMode.STANDARD -> StandardDeck(
                pressedKeys = pressedKeys,
                hapticsEnabled = hapticsEnabled,
                strings = strings,
                onKeyEvent = onKeyEvent,
                modifier = Modifier.padding(12.dp),
            )
            ModelMode.KEYBOARD -> KeyboardDeck(
                pressedKeys = pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onKeyEvent = onKeyEvent,
                modifier = Modifier.padding(10.dp),
            )
            ModelMode.GAMEPAD -> GamepadDeck(
                pressedKeys = pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onGamepadButton = onGamepadButton,
                onGamepadAxis = onGamepadAxis,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun StandardDeck(
    pressedKeys: Set<String>,
    hapticsEnabled: Boolean,
    strings: AppStrings,
    onKeyEvent: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val quickStrip = remember {
        listOf(
            KeySpec("Q", "KeyQ"),
            KeySpec("W", "KeyW"),
            KeySpec("E", "KeyE"),
            KeySpec("Space", "Space", 1.8f),
            KeySpec("Z", "KeyZ"),
            KeySpec("X", "KeyX"),
            KeySpec("Enter", "Return", 1.3f),
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MultiTouchPad(
                label = strings.leftPaw,
                subLabel = "A",
                pressed = "KeyA" in pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { onKeyEvent("KeyA", it) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            MultiTouchPad(
                label = strings.rightPaw,
                subLabel = "D",
                pressed = "KeyD" in pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { onKeyEvent("KeyD", it) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            quickStrip.forEach { spec ->
                MultiTouchKeyCap(
                    label = spec.display,
                    pressed = spec.bongoName in pressedKeys,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { onKeyEvent(spec.bongoName, it) },
                    modifier = Modifier
                        .weight(spec.weight)
                        .height(42.dp),
                )
            }
        }
    }
}

@Composable
private fun KeyboardDeck(
    pressedKeys: Set<String>,
    hapticsEnabled: Boolean,
    onKeyEvent: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember {
        listOf(
            listOf(
                KeySpec("1", "Num1"), KeySpec("2", "Num2"), KeySpec("3", "Num3"),
                KeySpec("4", "Num4"), KeySpec("5", "Num5"), KeySpec("6", "Num6"),
                KeySpec("7", "Num7"), KeySpec("8", "Num8"), KeySpec("9", "Num9"),
                KeySpec("0", "Num0"),
            ),
            listOf(
                KeySpec("Q", "KeyQ"), KeySpec("W", "KeyW"), KeySpec("E", "KeyE"),
                KeySpec("R", "KeyR"), KeySpec("T", "KeyT"), KeySpec("Y", "KeyY"),
                KeySpec("U", "KeyU"), KeySpec("I", "KeyI"), KeySpec("O", "KeyO"),
                KeySpec("P", "KeyP"),
            ),
            listOf(
                KeySpec("A", "KeyA"), KeySpec("S", "KeyS"), KeySpec("D", "KeyD"),
                KeySpec("F", "KeyF"), KeySpec("G", "KeyG"), KeySpec("H", "KeyH"),
                KeySpec("J", "KeyJ"), KeySpec("K", "KeyK"), KeySpec("L", "KeyL"),
            ),
            listOf(
                KeySpec("Shift", "ShiftLeft", 1.4f),
                KeySpec("Z", "KeyZ"), KeySpec("X", "KeyX"), KeySpec("C", "KeyC"),
                KeySpec("V", "KeyV"), KeySpec("B", "KeyB"), KeySpec("N", "KeyN"),
                KeySpec("M", "KeyM"),
                KeySpec("⌫", "Backspace", 1.4f),
            ),
            listOf(
                KeySpec("Ctrl", "ControlLeft", 1.3f),
                KeySpec("Esc", "Escape", 1.1f),
                KeySpec("Space", "Space", 4.4f),
                KeySpec("⏎", "Return", 1.6f),
            ),
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { spec ->
                    MultiTouchKeyCap(
                        label = spec.display,
                        pressed = spec.bongoName in pressedKeys,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { onKeyEvent(spec.bongoName, it) },
                        modifier = Modifier
                            .weight(spec.weight)
                            .height(38.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GamepadDeck(
    pressedKeys: Set<String>,
    hapticsEnabled: Boolean,
    onGamepadButton: (String, Boolean) -> Unit,
    onGamepadAxis: (String, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Shoulder & Trigger row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MultiTouchKeyCap(
                label = "L2",
                pressed = "LeftTrigger2" in pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { onGamepadButton("LeftTrigger2", it) },
                modifier = Modifier.weight(1f).height(34.dp),
            )
            MultiTouchKeyCap(
                label = "L1",
                pressed = "LeftTrigger" in pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { onGamepadButton("LeftTrigger", it) },
                modifier = Modifier.weight(1f).height(34.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            MultiTouchKeyCap(
                label = "R1",
                pressed = "RightTrigger" in pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { onGamepadButton("RightTrigger", it) },
                modifier = Modifier.weight(1f).height(34.dp),
            )
            MultiTouchKeyCap(
                label = "R2",
                pressed = "RightTrigger2" in pressedKeys,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { onGamepadButton("RightTrigger2", it) },
                modifier = Modifier.weight(1f).height(34.dp),
            )
        }

        // Main D-Pad, Thumbstick & ABXY
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left D-Pad
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GamepadIconCap(
                    icon = Icons.Rounded.KeyboardArrowUp,
                    pressed = "DPadUp" in pressedKeys,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { onGamepadButton("DPadUp", it) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    GamepadIconCap(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        pressed = "DPadLeft" in pressedKeys,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { onGamepadButton("DPadLeft", it) },
                    )
                    GamepadIconCap(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        pressed = "DPadRight" in pressedKeys,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { onGamepadButton("DPadRight", it) },
                    )
                }
                GamepadIconCap(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    pressed = "DPadDown" in pressedKeys,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { onGamepadButton("DPadDown", it) },
                )
            }

            // Center Virtual Left Stick
            VirtualThumbstick(
                onAxisChanged = { x, y ->
                    onGamepadAxis("LeftStickX", x)
                    onGamepadAxis("LeftStickY", y)
                },
                modifier = Modifier.size(84.dp),
            )

            // Right Face Buttons (Diamond: North/Y, West/X, East/B, South/A)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MultiTouchKeyCap(
                    label = "Y",
                    pressed = "North" in pressedKeys,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { onGamepadButton("North", it) },
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    MultiTouchKeyCap(
                        label = "X",
                        pressed = "West" in pressedKeys,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { onGamepadButton("West", it) },
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                    )
                    MultiTouchKeyCap(
                        label = "B",
                        pressed = "East" in pressedKeys,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { onGamepadButton("East", it) },
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                    )
                }
                MultiTouchKeyCap(
                    label = "A",
                    pressed = "South" in pressedKeys,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { onGamepadButton("South", it) },
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

@Composable
private fun VirtualThumbstick(
    onAxisChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnAxis by rememberUpdatedState(onAxisChanged)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var radiusPx by remember { mutableFloatStateOf(40f) }

    Surface(
        modifier = modifier
            .onSizeChanged { size ->
                radiusPx = (size.width.coerceAtMost(size.height) * 0.34f).coerceAtLeast(16f)
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        latestOnAxis(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        latestOnAxis(0f, 0f)
                    },
                ) { change, dragAmount ->
                    change.consume()
                    val candidate = knobOffset + dragAmount
                    val dist = hypot(candidate.x, candidate.y)
                    val clamped = if (dist > radiusPx && dist > 0.001f) {
                        Offset(candidate.x / dist * radiusPx, candidate.y / dist * radiusPx)
                    } else {
                        candidate
                    }
                    knobOffset = clamped
                    latestOnAxis(
                        (clamped.x / radiusPx).coerceIn(-1f, 1f),
                        (clamped.y / radiusPx).coerceIn(-1f, 1f),
                    )
                }
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
            )
        }
    }
}

@Composable
private fun MultiTouchPad(
    label: String,
    subLabel: String,
    pressed: Boolean,
    hapticsEnabled: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val latestCallback by rememberUpdatedState(onPressChanged)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)

    val containerColor by animateColorAsState(
        targetValue = if (pressed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(durationMillis = 70),
        label = "padBg",
    )

    Surface(
        modifier = modifier.pointerInput(label) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                if (latestHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                latestCallback(true)
                try {
                    waitForUpOrCancellation()
                } finally {
                    latestCallback(false)
                }
            }
        },
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (pressed) 1.5.dp else 1.dp,
            color = if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (pressed) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MultiTouchKeyCap(
    label: String,
    pressed: Boolean,
    hapticsEnabled: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(10.dp),
) {
    val haptics = LocalHapticFeedback.current
    val latestCallback by rememberUpdatedState(onPressChanged)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)

    val bg by animateColorAsState(
        targetValue = if (pressed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(durationMillis = 60),
        label = "keyBg",
    )

    Surface(
        modifier = modifier.pointerInput(label) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                if (latestHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                latestCallback(true)
                try {
                    waitForUpOrCancellation()
                } finally {
                    latestCallback(false)
                }
            }
        },
        shape = shape,
        color = bg,
        border = BorderStroke(
            1.dp,
            if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (pressed) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GamepadIconCap(
    icon: ImageVector,
    pressed: Boolean,
    hapticsEnabled: Boolean,
    onPressChanged: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val latestCallback by rememberUpdatedState(onPressChanged)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)

    Surface(
        modifier = Modifier
            .size(40.dp)
            .pointerInput(icon) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (latestHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestCallback(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        latestCallback(false)
                    }
                }
            },
        shape = RoundedCornerShape(10.dp),
        color = if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
