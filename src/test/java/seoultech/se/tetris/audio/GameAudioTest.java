package seoultech.se.tetris.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GameAudioTest {
    @Test
    void generatedEffectsDoNotRequireAnAudioDevice() {
        for (GameAudio.Effect effect : GameAudio.Effect.values()) {
            byte[] bytes = GameAudio.effectBytes(effect);
            assertTrue(bytes.length > 100, effect.name());
            assertEquals(0, bytes.length % 2, effect.name());
        }
    }

    @Test
    void toneLengthMatchesTheRequestedDuration() {
        assertEquals(22_050 * 2, GameAudio.tone(440, 1_000, 0.1).length);
    }

    @Test
    void musicIsAnEightBarPhraseWithSafeHeadroomAndSilence() {
        byte[] bytes = GameAudio.musicBytes();
        assertEquals(Math.round(22_050 * 0.25f) * 64 * 2, bytes.length);
        int peak = 0;
        boolean hasSilence = false;
        for (int offset = 0; offset < bytes.length; offset += 2) {
            short sample = (short) ((bytes[offset] & 0xff) | (bytes[offset + 1] << 8));
            peak = Math.max(peak, Math.abs((int) sample));
            hasSilence |= sample == 0;
        }
        assertTrue(peak > 1_000, "music should be audible");
        assertTrue(peak < 4_000, "music mix should keep substantial clipping headroom");
        assertTrue(hasSilence, "phrases should contain rests");
    }

    @Test
    void audioStartsMutedUntilSavedSettingsAreApplied() {
        try (GameAudio audio = new GameAudio(false)) {
            assertFalse(audio.isEnabled());
            audio.play(GameAudio.Effect.START);
            audio.setEnabled(true);
            assertTrue(audio.isEnabled());
            audio.stopEffects();
            assertTrue(audio.isEnabled(), "stopping effects must leave music and the sound preference enabled");
            assertFalse(audio.areEffectsActive());
            audio.startEffects();
            assertTrue(audio.areEffectsActive());
            audio.play(GameAudio.Effect.CLEAR);
            audio.setEnabled(false);
            assertFalse(audio.isEnabled());
        }
    }
}
