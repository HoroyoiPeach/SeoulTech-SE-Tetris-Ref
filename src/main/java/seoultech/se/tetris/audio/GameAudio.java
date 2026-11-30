package seoultech.se.tetris.audio;

import java.awt.GraphicsEnvironment;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;

/** Self-contained chiptune player. Missing audio devices never interrupt gameplay. */
public final class GameAudio implements AutoCloseable {
    public enum Effect { START, MOVE, DROP, CLEAR, GAME_OVER, MENU_SELECT, MENU_CONFIRM }

    private static final float SAMPLE_RATE = 22_050f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
    private static final int MUSIC_STEP_MILLIS = 250;
    // Eight bars: a four-bar introduction followed by a four-bar answer.
    // Zeroes deliberately leave breathing room between phrases.
    private static final int[] LEAD_NOTES = {
        64, 0, 67, 71, 0, 67, 66, 0,
        62, 0, 66, 69, 0, 66, 64, 0,
        60, 64, 67, 72, 0, 71, 67, 0,
        57, 60, 64, 69, 0, 67, 64, 0,
        67, 0, 71, 76, 0, 74, 71, 0,
        66, 0, 69, 74, 0, 72, 69, 0,
        64, 67, 72, 76, 0, 74, 71, 67,
        69, 67, 64, 62, 0, 64, 0, 0
    };
    private static final int[] BASS_NOTES = {
        40, 0, 40, 0, 43, 0, 43, 0,
        38, 0, 38, 0, 45, 0, 45, 0,
        36, 0, 36, 0, 43, 0, 43, 0,
        33, 0, 33, 0, 40, 0, 40, 0,
        40, 0, 40, 0, 43, 0, 43, 0,
        38, 0, 38, 0, 45, 0, 45, 0,
        36, 0, 36, 0, 43, 0, 43, 0,
        33, 0, 40, 0, 38, 0, 40, 0
    };
    private static final byte[] MUSIC = musicBytes();
    private static final GameAudio INSTANCE = new GameAudio();

    // Stay silent until Maincontainer has loaded and applied the saved setting.
    private final AtomicBoolean enabled = new AtomicBoolean(false);
    private final AtomicBoolean available = new AtomicBoolean(!GraphicsEnvironment.isHeadless());
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean effectsActive = new AtomicBoolean(true);
    // Board transitions cancel gameplay audio. Menu confirmations can finish across screens.
    private static final class Playback {
        private volatile SourceDataLine line;
        private volatile long generation;
        private boolean playing;
    }

    private final Playback game = new Playback();
    private final Playback menu = new Playback();
    private final AtomicLong musicGeneration = new AtomicLong();
    private final ExecutorService effects = Executors.newSingleThreadExecutor(runnable ->
        Thread.ofPlatform().daemon().name("tetris-effects").unstarted(runnable));
    private final Thread musicThread;
    private final Callable<SourceDataLine> openEffectLine;
    private volatile SourceDataLine musicLine;

    private GameAudio() {
        this(!GraphicsEnvironment.isHeadless());
    }

    GameAudio(boolean audioAvailable) {
        this(audioAvailable, audioAvailable ? GameAudio::openLine : null);
    }

    GameAudio(boolean startMusic, Callable<SourceDataLine> openEffectLine) {
        this.openEffectLine = openEffectLine;
        available.set(openEffectLine != null);
        musicThread = Thread.ofPlatform().daemon().name("tetris-music").unstarted(this::musicLoop);
        if (startMusic) musicThread.start();
    }

    public static GameAudio shared() { return INSTANCE; }
    public boolean isEnabled() { return enabled.get(); }
    boolean areEffectsActive() { return effectsActive.get(); }

    public synchronized void startEffects() {
        invalidate(game);
        effectsActive.set(true);
    }

    public synchronized void stopEffects() {
        effectsActive.set(false);
        invalidate(game);
    }

    /** End the round and play only its one-off result cue. */
    public synchronized void finishEffects() {
        stopEffects();
        enqueueEffect(game, Effect.GAME_OVER);
    }

    public synchronized void setEnabled(boolean value) {
        if (enabled.getAndSet(value) == value) return;
        if (value) {
            if (musicThread.isAlive()) musicThread.interrupt();
        } else {
            invalidate(game);
            invalidate(menu);
            musicGeneration.incrementAndGet();
            closeLine(musicLine);
            musicLine = null;
        }
    }

    public synchronized void play(Effect effect) {
        Objects.requireNonNull(effect, "effect");
        if (effect == Effect.MENU_SELECT || effect == Effect.MENU_CONFIRM) {
            if (effect == Effect.MENU_CONFIRM && menu.playing) invalidate(menu);
            enqueueEffect(menu, effect);
        } else if (effectsActive.get()) {
            enqueueEffect(game, effect);
        }
    }

    private void enqueueEffect(Playback channel, Effect effect) {
        if (!enabled.get() || !available.get() || closed.get() || channel.playing) return;
        channel.playing = true;
        long generation = channel.generation;
        effects.execute(() -> {
            try {
                playBytes(channel, effectBytes(effect), generation);
            } finally {
                synchronized (this) {
                    if (generation == channel.generation) channel.playing = false;
                }
            }
        });
    }

    static byte[] effectBytes(Effect effect) {
        return switch (effect) {
            case MENU_CONFIRM -> sequence(new int[] {660, 830, 1_050}, 42, 0.10);
            case MENU_SELECT -> sequence(new int[] {660, 990}, 30, 0.08);
            case START -> sequence(new int[] {440, 660, 880}, 55, 0.16);
            case MOVE -> tone(520, 18, 0.055);
            case DROP -> sequence(new int[] {260, 180, 110}, 28, 0.12);
            case CLEAR -> sequence(new int[] {660, 880, 1_100, 1_320}, 50, 0.18);
            case GAME_OVER -> sequence(new int[] {392, 330, 262, 196}, 105, 0.16);
        };
    }

    private void musicLoop() {
        while (!closed.get()) {
            if (!enabled.get() || !available.get()) { sleep(150); continue; }
            long generation = musicGeneration.get();
            try (SourceDataLine line = openLine()) {
                synchronized (this) {
                    if (!enabled.get() || closed.get() || generation != musicGeneration.get()) continue;
                    musicLine = line;
                    line.start();
                }
                for (int offset = 0; offset < MUSIC.length && enabled.get() && !closed.get();) {
                    int length = Math.min(4_096, MUSIC.length - offset);
                    line.write(MUSIC, offset, length);
                    offset += length;
                }
                if (enabled.get()) line.drain();
                else line.flush();
            } catch (Exception ignored) {
                synchronized (this) {
                    if (enabled.get() && !closed.get() && generation == musicGeneration.get()) {
                        available.set(false);
                    }
                }
            } finally {
                musicLine = null;
            }
        }
    }

    static byte[] musicBytes() {
        int stepBytes = Math.round(SAMPLE_RATE * MUSIC_STEP_MILLIS / 1_000f) * 2;
        byte[] result = new byte[LEAD_NOTES.length * stepBytes];
        for (int step = 0; step < LEAD_NOTES.length; step++) {
            byte[] mixed = mixedMusicStep(LEAD_NOTES[step], BASS_NOTES[step]);
            System.arraycopy(mixed, 0, result, step * stepBytes, mixed.length);
        }
        return result;
    }

    private static byte[] mixedMusicStep(int leadNote, int bassNote) {
        int samples = Math.round(SAMPLE_RATE * MUSIC_STEP_MILLIS / 1_000f);
        byte[] bytes = new byte[samples * 2];
        int soundingSamples = Math.round(SAMPLE_RATE * 0.205f);
        int fadeSamples = Math.round(SAMPLE_RATE * 0.012f);
        for (int sample = 0; sample < soundingSamples; sample++) {
            double envelope = Math.min(1.0, (double) sample / Math.max(1, fadeSamples));
            envelope = Math.min(envelope,
                (double) (soundingSamples - sample - 1) / Math.max(1, fadeSamples));
            double value = 0.0;
            if (leadNote > 0) {
                double phase = fractionalPhase(sample, midiToHertz(leadNote));
                double triangle = 1.0 - 4.0 * Math.abs(phase - 0.5);
                value += triangle * 0.055;
            }
            if (bassNote > 0) {
                double phase = fractionalPhase(sample, midiToHertz(bassNote));
                value += Math.sin(2.0 * Math.PI * phase) * 0.04;
            }
            // Peak is bounded below 10% full scale, leaving ample headroom and preventing clipping.
            short pcm = (short) Math.round(Short.MAX_VALUE * value * Math.max(0.0, envelope));
            bytes[sample * 2] = (byte) pcm;
            bytes[sample * 2 + 1] = (byte) (pcm >>> 8);
        }
        return bytes;
    }

    private static double fractionalPhase(int sample, double frequency) {
        double phase = sample * frequency / SAMPLE_RATE;
        return phase - Math.floor(phase);
    }

    private void playBytes(Playback channel, byte[] bytes, long generation) {
        if (!canOutput(channel, generation)) return;
        try {
            SourceDataLine line = channel.line;
            if (line == null || !line.isOpen()) {
                line = openEffectLine.call();
                synchronized (this) {
                    if (!canOutput(channel, generation)) {
                        closeLine(line);
                        return;
                    }
                    channel.line = line;
                    line.start();
                }
            }
            // A concurrent mute or exit closes this line, including any buffered audio.
            if (canOutput(channel, generation)) line.write(bytes, 0, bytes.length);
        } catch (Exception ignored) {
            synchronized (this) {
                if (canOutput(channel, generation)) {
                    available.set(false);
                    closeLine(channel.line);
                    channel.line = null;
                }
            }
        }
    }

    private boolean canOutput(Playback channel, long generation) {
        return enabled.get() && !closed.get() && generation == channel.generation;
    }

    private void invalidate(Playback channel) {
        channel.generation++;
        closeLine(channel.line);
        channel.line = null;
        channel.playing = false;
    }

    private static SourceDataLine openLine() throws Exception {
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
        SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
        line.open(FORMAT, 4_096);
        return line;
    }

    private static byte[] sequence(int[] frequencies, int millis, double volume) {
        byte[] result = new byte[frequencies.length * tone(frequencies[0], millis, volume).length];
        int offset = 0;
        for (int frequency : frequencies) {
            byte[] note = tone(frequency, millis, volume);
            System.arraycopy(note, 0, result, offset, note.length);
            offset += note.length;
        }
        return result;
    }

    static byte[] tone(double frequency, int millis, double volume) {
        int samples = Math.max(1, Math.round(SAMPLE_RATE * millis / 1_000f));
        byte[] bytes = new byte[samples * 2];
        int fadeSamples = Math.min(samples / 2, Math.round(SAMPLE_RATE * 0.006f));
        for (int sample = 0; sample < samples; sample++) {
            double phase = sample * frequency / SAMPLE_RATE;
            double envelope = 1.0;
            if (sample < fadeSamples) envelope = (double) sample / Math.max(1, fadeSamples);
            if (sample >= samples - fadeSamples) {
                envelope = Math.min(envelope, (double) (samples - sample - 1) / Math.max(1, fadeSamples));
            }
            short value = (short) (Math.copySign(Short.MAX_VALUE * volume * envelope,
                Math.sin(2.0 * Math.PI * phase)));
            bytes[sample * 2] = (byte) value;
            bytes[sample * 2 + 1] = (byte) (value >>> 8);
        }
        return bytes;
    }

    private static byte[] silence(int millis) {
        return new byte[Math.max(1, Math.round(SAMPLE_RATE * millis / 1_000f)) * 2];
    }

    private static double midiToHertz(int note) {
        return 440.0 * Math.pow(2.0, (note - 69) / 12.0);
    }

    private static void sleep(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException ignored) { /* re-check state */ }
    }

    @Override public synchronized void close() {
        closed.set(true);
        stopEffects();
        invalidate(menu);
        if (musicThread.isAlive()) musicThread.interrupt();
        effects.shutdownNow();
        closeLine(musicLine);
    }

    private static void closeLine(SourceDataLine line) {
        if (line == null) return;
        try { line.close(); }
        catch (RuntimeException ignored) { /* audio shutdown must not affect gameplay */ }
    }
}
