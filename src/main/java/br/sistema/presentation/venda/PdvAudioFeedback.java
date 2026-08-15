package br.sistema.presentation.venda;

import javafx.application.Platform;
import javafx.scene.media.AudioClip;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PdvAudioFeedback {

    private static final Logger log = LoggerFactory.getLogger(PdvAudioFeedback.class);

    private static final PdvAudioFeedback INSTANCE = new PdvAudioFeedback();

    private final AudioClip okClip;
    private final AudioClip errorClip;

    private PdvAudioFeedback() {
        okClip = loadClip("/sounds/pdv-ok.wav");
        errorClip = loadClip("/sounds/pdv-error.wav");
    }

    public static void playOk() {
        INSTANCE.play(INSTANCE.okClip);
    }

    public static void playError() {
        INSTANCE.play(INSTANCE.errorClip);
    }

    private void play(AudioClip clip) {
        if (clip == null) {
            return;
        }
        Platform.runLater(clip::play);
    }

    private static AudioClip loadClip(String resource) {
        try {
            var url = PdvAudioFeedback.class.getResource(resource);
            if (url == null) {
                log.warn("PDV sound resource missing: {}", resource);
                return null;
            }
            return new AudioClip(url.toExternalForm());
        } catch (RuntimeException e) {
            log.warn("Failed to load PDV sound {}: {}", resource, e.getMessage());
            return null;
        }
    }
}
