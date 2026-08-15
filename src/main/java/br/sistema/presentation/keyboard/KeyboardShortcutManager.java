package br.sistema.presentation.keyboard;

import javafx.scene.Scene;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Registers scene-level keyboard shortcuts (SDD §4.8.4 foundation).
 */
public final class KeyboardShortcutManager {

    private final List<Registration> registrations = new ArrayList<>();

    public void register(Scene scene, KeyCombination combo, Runnable action, String id) {
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(combo, "combo");
        Objects.requireNonNull(action, "action");

        javafx.event.EventHandler<KeyEvent> handler = event -> {
            if (!combo.match(event)) {
                return;
            }
            if (shouldIgnoreForFocus(event, combo)) {
                return;
            }
            event.consume();
            action.run();
        };

        scene.addEventFilter(KeyEvent.KEY_PRESSED, handler);
        registrations.add(new Registration(scene, handler, id));
    }

    static boolean shouldIgnoreForFocus(KeyEvent event, KeyCombination combo) {
        if (!(event.getTarget() instanceof TextInputControl)) {
            return false;
        }
        if (combo instanceof KeyCodeCombination keyCombo) {
            if (keyCombo.getAlt() == KeyCombination.ModifierValue.DOWN) {
                return false;
            }
            if (keyCombo.getControl() == KeyCombination.ModifierValue.DOWN
                    && keyCombo.getShift() == KeyCombination.ModifierValue.DOWN) {
                return false;
            }
        }
        return true;
    }

    static boolean isControlShift(KeyCombination combo) {
        if (combo instanceof KeyCodeCombination keyCombo) {
            return keyCombo.getControl() == KeyCombination.ModifierValue.DOWN
                    && keyCombo.getShift() == KeyCombination.ModifierValue.DOWN;
        }
        return false;
    }

    public void unregisterAll(Scene scene) {
        registrations.removeIf(reg -> {
            if (reg.scene == scene) {
                reg.scene.removeEventFilter(KeyEvent.KEY_PRESSED, reg.handler);
                return true;
            }
            return false;
        });
    }

    private record Registration(Scene scene, javafx.event.EventHandler<KeyEvent> handler, String id) {
    }
}
