package com.gloscai.bongo_cat

import com.gloscai.bongo_cat.nativebridge.BehaviorKind
import com.gloscai.bongo_cat.nativebridge.EngineState
import com.gloscai.bongo_cat.nativebridge.ImportResult
import com.gloscai.bongo_cat.nativebridge.ModelMode
import com.gloscai.bongo_cat.nativebridge.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeModelsParsingTest {
    @Test
    fun parsesEngineStateJson() {
        val json = """
            {
              "hasCubism": false,
              "currentModelId": "keyboard",
              "currentMode": "keyboard",
              "activeExpression": 1,
              "config": {
                "mirror": true,
                "mouseMirror": false,
                "ignoreMouse": false,
                "audioEnabled": true,
                "autoReleaseSeconds": 2.5,
                "maxFps": 120,
                "theme": 2,
                "language": 1
              },
              "models": [
                {"id": "standard", "displayName": "Standard", "mode": "standard", "preset": true, "coverPath": "/a/cover.png"},
                {"id": "keyboard", "displayName": "Keyboard", "mode": "keyboard", "preset": true, "coverPath": ""}
              ],
              "behaviors": [
                {"id": "keyboard:motion:CAT_motion:0", "label": "CAT_motion 1", "kind": "motion", "group": "CAT_motion", "index": 0, "hasSound": true}
              ]
            }
        """.trimIndent()

        val state = EngineState.fromJson(json)
        assertFalse(state.hasCubism)
        assertEquals("keyboard", state.currentModelId)
        assertEquals(ModelMode.KEYBOARD, state.currentMode)
        assertEquals(1, state.activeExpression)
        assertTrue(state.config.mirror)
        assertEquals(2.5f, state.config.autoReleaseSeconds, 0.01f)
        assertEquals(120, state.config.maxFps)
        assertEquals(ThemeMode.DARK, state.config.theme)
        assertEquals(1, state.config.languageIndex)
        assertEquals(2, state.models.size)
        assertEquals(1, state.behaviors.size)
        assertEquals(BehaviorKind.MOTION, state.behaviors[0].kind)
        assertTrue(state.behaviors[0].hasSound)
    }

    @Test
    fun parsesImportResultJson() {
        val ok = ImportResult.fromJson("""{"ok":true,"modelId":"model-123","error":""}""")
        assertTrue(ok.ok)
        assertEquals("model-123", ok.modelId)
    }
}
