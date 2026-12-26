package com.wasimaster.wmkeyboard.ime

import android.view.KeyEvent
import com.wasimaster.wmkeyboard.core.layout.ClipboardKeyAction
import com.wasimaster.wmkeyboard.core.settings.HapticSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.TextEditAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClipboardSelectionServiceTest {
    private class Editor : RecordingEditor(initial = "hello") {
        var selectedAll = false
        override fun performContextMenuAction(id: Int): Boolean {
            selectedAll = id == android.R.id.selectAll
            return selectedAll
        }
    }

    private fun verifyMove(shortcut: Boolean, panel: Boolean, sticky: Boolean) {
        val editor = Editor()
        val service = GlideKeyboard(editor)
        val settings = KeyboardSettings(learnFromTyping = false, haptics = HapticSettings(enabled = false))
        seedState(service, glideReadyState(settings = settings).copy(
            textEditSelecting = panel, selectionMode = sticky,
        ))
        if (shortcut) service.onClipboardKey(ClipboardKeyAction.SELECT_ALL)
        else service.onTextEdit(TextEditAction.SELECT_ALL, haptic = false)
        assertTrue(editor.selectedAll)
        assertFalse(service.uiState.value.textEditSelecting)
        service.onCursorMove(-1)
        val arrows = editor.keyEvents.filter { it.keyCode == KeyEvent.KEYCODE_DPAD_LEFT }
        assertTrue(arrows.isNotEmpty())
        assertEquals(sticky, arrows.first().isShiftPressed)
    }

    @Test fun shortcutSelectAllLeavesTheNextArrowPlain() =
        verifyMove(shortcut = true, panel = false, sticky = false)

    @Test fun toolbarSelectAllEndsPanelSelection() =
        verifyMove(shortcut = false, panel = true, sticky = false)

    @Test fun shortcutRespectsTheExplicitToolbarToggle() =
        verifyMove(shortcut = true, panel = true, sticky = true)
}
