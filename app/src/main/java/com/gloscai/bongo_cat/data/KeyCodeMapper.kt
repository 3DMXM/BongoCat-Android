package com.gloscai.bongo_cat.data

import android.view.KeyEvent

object KeyCodeMapper {
    fun mapKeyCodeToBongoName(keyCode: Int): String? {
        if (keyCode in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z) {
            val letter = ('A'.code + (keyCode - KeyEvent.KEYCODE_A)).toChar()
            return "Key$letter"
        }
        if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) {
            val digit = ('0'.code + (keyCode - KeyEvent.KEYCODE_0)).toChar()
            return "Num$digit"
        }
        if (keyCode in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12) {
            return "F${keyCode - KeyEvent.KEYCODE_F1 + 1}"
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> "Space"
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "Return"
            KeyEvent.KEYCODE_DEL -> "Backspace"
            KeyEvent.KEYCODE_TAB -> "Tab"
            KeyEvent.KEYCODE_ESCAPE -> "Escape"
            KeyEvent.KEYCODE_CAPS_LOCK -> "CapsLock"
            KeyEvent.KEYCODE_SHIFT_LEFT -> "ShiftLeft"
            KeyEvent.KEYCODE_SHIFT_RIGHT -> "ShiftRight"
            KeyEvent.KEYCODE_CTRL_LEFT -> "ControlLeft"
            KeyEvent.KEYCODE_CTRL_RIGHT -> "ControlRight"
            KeyEvent.KEYCODE_ALT_LEFT -> "Alt"
            KeyEvent.KEYCODE_ALT_RIGHT -> "AltGr"
            KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> "Meta"
            KeyEvent.KEYCODE_COMMA -> "Comma"
            KeyEvent.KEYCODE_PERIOD -> "Period"
            KeyEvent.KEYCODE_SLASH -> "Slash"
            KeyEvent.KEYCODE_SEMICOLON -> "Semicolon"
            KeyEvent.KEYCODE_APOSTROPHE -> "Quote"
            KeyEvent.KEYCODE_LEFT_BRACKET -> "BracketLeft"
            KeyEvent.KEYCODE_RIGHT_BRACKET -> "BracketRight"
            KeyEvent.KEYCODE_BACKSLASH -> "Backslash"
            KeyEvent.KEYCODE_MINUS -> "Minus"
            KeyEvent.KEYCODE_EQUALS -> "Equal"
            KeyEvent.KEYCODE_GRAVE -> "BackQuote"
            KeyEvent.KEYCODE_FORWARD_DEL -> "Delete"
            KeyEvent.KEYCODE_DPAD_UP -> "UpArrow"
            KeyEvent.KEYCODE_DPAD_DOWN -> "DownArrow"
            KeyEvent.KEYCODE_DPAD_LEFT -> "LeftArrow"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "RightArrow"
            else -> null
        }
    }

    fun mapGamepadKeyCode(keyCode: Int): String? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> "South"
        KeyEvent.KEYCODE_BUTTON_B -> "East"
        KeyEvent.KEYCODE_BUTTON_X -> "West"
        KeyEvent.KEYCODE_BUTTON_Y -> "North"
        KeyEvent.KEYCODE_BUTTON_L1 -> "LeftTrigger"
        KeyEvent.KEYCODE_BUTTON_R1 -> "RightTrigger"
        KeyEvent.KEYCODE_BUTTON_L2 -> "LeftTrigger2"
        KeyEvent.KEYCODE_BUTTON_R2 -> "RightTrigger2"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "LeftThumb"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "RightThumb"
        KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
        KeyEvent.KEYCODE_BUTTON_START -> "Start"
        KeyEvent.KEYCODE_BUTTON_MODE -> "Mode"
        KeyEvent.KEYCODE_DPAD_UP -> "DPadUp"
        KeyEvent.KEYCODE_DPAD_DOWN -> "DPadDown"
        KeyEvent.KEYCODE_DPAD_LEFT -> "DPadLeft"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "DPadRight"
        else -> null
    }
}
