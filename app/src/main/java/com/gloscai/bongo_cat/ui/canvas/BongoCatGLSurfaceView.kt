package com.gloscai.bongo_cat.ui.canvas

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gloscai.bongo_cat.nativebridge.BongoCatNativeBridge
import com.gloscai.bongo_cat.nativebridge.ModelMode
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

@SuppressLint("ClickableViewAccessibility")
@Composable
fun BongoCatGLSurfaceView(
    engineHandle: Long,
    currentMode: ModelMode,
    maxFps: Int,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    onPawKey: (String, Boolean) -> Unit,
    onPointer: (Float, Float, Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestMode by rememberUpdatedState(currentMode)
    val latestOnPawKey by rememberUpdatedState(onPawKey)
    val latestOnPointer by rememberUpdatedState(onPointer)

    val renderer = remember(engineHandle) {
        BongoCatRenderer(engineHandle).apply {
            setMaxFps(maxFps)
        }
    }

    LaunchedEffect(maxFps) {
        renderer.setMaxFps(maxFps)
    }

    LaunchedEffect(engineHandle, backgroundColor) {
        if (engineHandle != 0L) {
            BongoCatNativeBridge.nativeSetClearColor(
                engineHandle,
                backgroundColor.red,
                backgroundColor.green,
                backgroundColor.blue,
            )
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val glViewHolder = remember { arrayOfNulls<GLSurfaceView>(1) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val view = glViewHolder[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context: Context ->
            val pointerKeys = HashMap<Int, String>()
            val pointerSides = HashMap<Int, Boolean>() // true = right, false = left

            GLSurfaceView(context).apply {
                glViewHolder[0] = this
                setEGLContextClientVersion(3)
                setEGLConfigChooser(8, 8, 8, 8, 0, 0)
                preserveEGLContextOnPause = true
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

                setOnTouchListener { v, event ->
                    val w = v.width.coerceAtLeast(1).toFloat()
                    val h = v.height.coerceAtLeast(1).toFloat()
                    val action = event.actionMasked
                    val idx = event.actionIndex

                    when (action) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                            val pid = event.getPointerId(idx)
                            val x = event.getX(idx)
                            val y = event.getY(idx)
                            val isRight = x >= w * 0.5f
                            val keyName = when (latestMode) {
                                ModelMode.GAMEPAD -> if (isRight) "South" else "DPadLeft"
                                ModelMode.STANDARD, ModelMode.KEYBOARD -> if (isRight) "KeyD" else "KeyA"
                            }
                            pointerKeys[pid] = keyName
                            pointerSides[pid] = isRight
                            latestOnPawKey(keyName, true)
                            val anyLeft = pointerSides.values.any { !it }
                            val anyRight = pointerSides.values.any { it }
                            latestOnPointer((x / w).coerceIn(0f, 1f), (y / h).coerceIn(0f, 1f), anyLeft, anyRight)
                        }

                        MotionEvent.ACTION_MOVE -> {
                            if (event.pointerCount > 0) {
                                val x = event.getX(0)
                                val y = event.getY(0)
                                val anyLeft = pointerSides.values.any { !it }
                                val anyRight = pointerSides.values.any { it }
                                latestOnPointer((x / w).coerceIn(0f, 1f), (y / h).coerceIn(0f, 1f), anyLeft, anyRight)
                            }
                        }

                        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                            val pid = event.getPointerId(idx)
                            val keyName = pointerKeys.remove(pid)
                            pointerSides.remove(pid)
                            if (keyName != null && !pointerKeys.containsValue(keyName)) {
                                latestOnPawKey(keyName, false)
                            }
                            val x = event.getX(idx)
                            val y = event.getY(idx)
                            val anyLeft = pointerSides.values.any { !it }
                            val anyRight = pointerSides.values.any { it }
                            latestOnPointer((x / w).coerceIn(0f, 1f), (y / h).coerceIn(0f, 1f), anyLeft, anyRight)
                        }

                        MotionEvent.ACTION_CANCEL -> {
                            val keysToRelease = pointerKeys.values.toSet()
                            pointerKeys.clear()
                            pointerSides.clear()
                            keysToRelease.forEach { latestOnPawKey(it, false) }
                            latestOnPointer(0.5f, 0.5f, false, false)
                        }
                    }
                    true
                }
            }
        },
        update = { view ->
            glViewHolder[0] = view
        },
    )
}

private class BongoCatRenderer(
    private val engineHandle: Long,
) : GLSurfaceView.Renderer {
    @Volatile
    private var maxFps: Int = 60
    private var lastDrawMs: Long = 0L

    fun setMaxFps(fps: Int) {
        maxFps = fps.coerceIn(15, 240)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        if (engineHandle != 0L) {
            BongoCatNativeBridge.nativeOnSurfaceCreated(engineHandle)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        if (engineHandle != 0L) {
            BongoCatNativeBridge.nativeOnSurfaceChanged(engineHandle, width, height)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val targetIntervalMs = 1000L / maxFps.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val elapsed = now - lastDrawMs
        if (lastDrawMs != 0L && elapsed < targetIntervalMs && targetIntervalMs > 17L) {
            try {
                Thread.sleep(targetIntervalMs - elapsed)
            } catch (_: InterruptedException) {
            }
        }
        lastDrawMs = System.currentTimeMillis()
        if (engineHandle != 0L) {
            BongoCatNativeBridge.nativeOnDrawFrame(engineHandle)
        }
    }
}
