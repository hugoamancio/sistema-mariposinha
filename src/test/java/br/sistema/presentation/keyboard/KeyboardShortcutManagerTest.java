package br.sistema.presentation.keyboard;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyboardShortcutManagerTest {

    @Test
    void controlShiftComboDetected() {
        KeyCombination combo = new KeyCodeCombination(
                KeyCode.S, KeyCombination.CONTROL_DOWN, KeyCombination.SHIFT_DOWN);
        assertTrue(KeyboardShortcutManager.isControlShift(combo));
    }

    @Test
    void controlOnlyIsNotControlShift() {
        KeyCombination combo = new KeyCodeCombination(KeyCode.L, KeyCombination.CONTROL_DOWN);
        assertFalse(KeyboardShortcutManager.isControlShift(combo));
    }

    @Test
    void altComboIsNotControlShift() {
        KeyCombination combo = new KeyCodeCombination(KeyCode.F4, KeyCombination.ALT_DOWN);
        assertFalse(KeyboardShortcutManager.isControlShift(combo));
    }
}
