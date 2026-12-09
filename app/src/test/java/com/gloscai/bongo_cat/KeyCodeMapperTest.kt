package com.gloscai.bongo_cat

import android.view.KeyEvent
import com.gloscai.bongo_cat.data.KeyCodeMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyCodeMapperTest {
    @Test
    fun mapsLettersAndNumbers() {
        assertEquals("KeyA", KeyCodeMapper.mapKeyCodeToBongoName(KeyEvent.KEYCODE_A))
        assertEquals("KeyZ", KeyCodeMapper.mapKeyCodeToBongoName(KeyEvent.KEYCODE_Z))
        assertEquals("Num0", KeyCodeMapper.mapKeyCodeToBongoName(KeyEvent.KEYCODE_0))
        assertEquals("Num9", KeyCodeMapper.mapKeyCodeToBongoName(KeyEvent.KEYCODE_9))
        assertEquals("Space", KeyCodeMapper.mapKeyCodeToBongoName(KeyEvent.KEYCODE_SPACE))
        assertEquals("Return", KeyCodeMapper.mapKeyCodeToBongoName(KeyEvent.KEYCODE_ENTER))
    }

    @Test
    fun mapsGamepadButtons() {
        assertEquals("South", KeyCodeMapper.mapGamepadKeyCode(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals("East", KeyCodeMapper.mapGamepadKeyCode(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals("West", KeyCodeMapper.mapGamepadKeyCode(KeyEvent.KEYCODE_BUTTON_X))
        assertEquals("North", KeyCodeMapper.mapGamepadKeyCode(KeyEvent.KEYCODE_BUTTON_Y))
        assertEquals("LeftTrigger2", KeyCodeMapper.mapGamepadKeyCode(KeyEvent.KEYCODE_BUTTON_L2))
        assertEquals("DPadUp", KeyCodeMapper.mapGamepadKeyCode(KeyEvent.KEYCODE_DPAD_UP))
        assertNull(KeyCodeMapper.mapGamepadKeyCode(KeyEvent.KEYCODE_A))
    }
}
