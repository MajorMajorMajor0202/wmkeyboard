package com.wasimaster.wmkeyboard.ime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionSessionTest {
    @Test
    fun clipboardCommandsNeverArmTheNextCaretMove() {
        assertFalse(KeyboardUiState().finishClipboardSelection().caretExtendsSelection)
        val panel = KeyboardUiState(textEditSelecting = true)
        assertFalse(panel.finishClipboardSelection().caretExtendsSelection)
    }

    @Test
    fun clipboardCommandsRespectExplicitSelectionAndShift() {
        val state = KeyboardUiState(
            selectionMode = true, selectionHold = true, textEditSelecting = true,
            shiftState = ShiftState.ON, shiftPressedByUser = true,
        ).finishClipboardSelection()
        assertFalse(state.textEditSelecting)
        assertTrue(state.selectionMode)
        assertTrue(state.selectionHold)
        assertTrue(state.shiftSelectsText)
    }

    @Test
    fun closingTheViewEndsTransientSelectionButKeepsTheToolbarToggle() {
        val panel = KeyboardUiState(textEditSelecting = true, selectionHold = true)
        assertFalse(panel.endSelectionSession(newField = false).caretExtendsSelection)
        val sticky = panel.copy(selectionMode = true).endSelectionSession(newField = false)
        assertTrue(sticky.selectionMode)
        assertFalse(sticky.selectionHold)
        assertFalse(sticky.textEditSelecting)
    }

    @Test
    fun aNewFieldStartsWithPlainCaretMovementEvenWithoutAnInputView() {
        val previous = KeyboardUiState(
            selectionMode = true, selectionHold = true, textEditSelecting = true,
            shiftState = ShiftState.CAPS_LOCK, shiftPressedByUser = true,
        )
        assertFalse(previous.endSelectionSession(newField = true).caretExtendsSelection)
    }
}
