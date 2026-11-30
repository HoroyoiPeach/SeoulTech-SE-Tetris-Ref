package seoultech.se.tetris.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import javax.sound.sampled.SourceDataLine;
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

    @Test
    void menuSelectionHonorsMuteAndStillPlaysAfterTheMatchStops() {
        var played = new CountDownLatch(1);
        var lengths = new CopyOnWriteArrayList<Integer>();
        try (GameAudio audio = new GameAudio(false, () -> recordingLine(bytes -> {
            lengths.add(bytes);
            played.countDown();
        }))) {
            audio.stopEffects();
            audio.play(GameAudio.Effect.MENU_SELECT);
            audio.setEnabled(true);
            audio.play(GameAudio.Effect.DROP);
            audio.play(GameAudio.Effect.MENU_SELECT);
            await(played);
            assertEquals(List.of(GameAudio.effectBytes(GameAudio.Effect.MENU_SELECT).length), lengths);
            assertFalse(audio.areEffectsActive());
        }
    }

    @Test
    void buttonConfirmationSurvivesImmediateGameStartAndDiffersFromSelection() {
        var opened = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var played = new CountDownLatch(2);
        var lengths = new CopyOnWriteArrayList<Integer>();
        try (GameAudio audio = new GameAudio(false, () -> {
            opened.countDown();
            await(resume);
            return recordingLine(bytes -> { lengths.add(bytes); played.countDown(); });
        })) {
            audio.setEnabled(true);
            audio.play(GameAudio.Effect.MENU_SELECT);
            try {
                await(opened);
                audio.play(GameAudio.Effect.MENU_CONFIRM);
                audio.startEffects();
                audio.play(GameAudio.Effect.START);
            } finally {
                resume.countDown();
            }
            await(played);
            assertEquals(List.of(GameAudio.effectBytes(GameAudio.Effect.MENU_CONFIRM).length,
                GameAudio.effectBytes(GameAudio.Effect.START).length), lengths);
        }
    }

    @Test
    void reopeningSoundDiscardsAnEffectStillOpeningItsDevice() {
        var opening = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var played = new CountDownLatch(1);
        var opens = new AtomicInteger();
        var staleWrites = new AtomicInteger();
        var lengths = new CopyOnWriteArrayList<Integer>();
        try (GameAudio audio = new GameAudio(false, () -> {
            if (opens.incrementAndGet() == 1) {
                opening.countDown();
                await(resume);
                return recordingLine(bytes -> staleWrites.incrementAndGet());
            }
            return recordingLine(bytes -> {
                lengths.add(bytes);
                played.countDown();
            });
        })) {
            audio.setEnabled(true);
            audio.startEffects();
            audio.play(GameAudio.Effect.DROP);
            try {
                await(opening);
                audio.setEnabled(false);
                audio.setEnabled(true);
                audio.play(GameAudio.Effect.CLEAR);
            } finally {
                resume.countDown();
            }
            await(played);
            assertEquals(0, staleWrites.get());
            assertEquals(List.of(GameAudio.effectBytes(GameAudio.Effect.CLEAR).length), lengths);
        }
    }

    @Test
    void nextRoundPlaysEvenWhenThePreviousResultOutputIsInterrupted() {
        var finishing = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        var opens = new AtomicInteger();
        var lengths = new CopyOnWriteArrayList<Integer>();
        try (GameAudio audio = new GameAudio(false, () -> {
            boolean resultLine = opens.incrementAndGet() == 1;
            return recordingLine(bytes -> {
                lengths.add(bytes);
                if (resultLine) {
                    finishing.countDown();
                    await(resume);
                    throw new IllegalStateException("previous round output closed");
                }
                started.countDown();
            });
        })) {
            audio.setEnabled(true);
            audio.startEffects();
            audio.finishEffects();
            try {
                await(finishing);
                assertFalse(audio.areEffectsActive());
                audio.play(GameAudio.Effect.MOVE);
                audio.startEffects();
                audio.play(GameAudio.Effect.START);
            } finally {
                resume.countDown();
            }
            await(started);
            assertTrue(audio.areEffectsActive());
            assertEquals(List.of(GameAudio.effectBytes(GameAudio.Effect.GAME_OVER).length,
                GameAudio.effectBytes(GameAudio.Effect.START).length), lengths);
        }
    }

    private static SourceDataLine recordingLine(IntConsumer onWrite) {
        var open = new AtomicBoolean(true);
        return (SourceDataLine) Proxy.newProxyInstance(GameAudioTest.class.getClassLoader(),
            new Class<?>[] {SourceDataLine.class}, (proxy, method, args) -> switch (method.getName()) {
                case "isOpen" -> open.get();
                case "start" -> null;
                case "close" -> { open.set(false); yield null; }
                case "write" -> {
                    int bytes = (int) args[2];
                    onWrite.accept(bytes);
                    yield bytes;
                }
                default -> throw new AssertionError(method);
            });
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(5, TimeUnit.SECONDS), "timed out waiting for audio worker");
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError(failure);
        }
    }
}
