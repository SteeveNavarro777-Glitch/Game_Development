import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Plays nearby wildlife cues with a single cached voice per sound. */
final class ForestAudio {
    enum Cue {
        BOAR_ATTACK("boar-attack.wav"),
        BOAR_WALK("boar-walk.wav"),
        SIGBIN_ATTACK("sigbin-attack.wav"),
        WOLF_ATTACK("wolf-attack.wav"),
        WOLF_HOWL("wolf-howling.wav"),
        WOLF_JUMP("wolf-jump.wav"),
        SCARE(null);

        final String file;

        Cue(String file) { this.file = file; }
    }

    private static final boolean HEADLESS = GraphicsEnvironment.isHeadless();
    private static final int RATE = 16000;
    private static final int SILENT = Integer.MIN_VALUE;
    private static final int WALK_RANGE = 240;
    private static final int HOWL_RANGE = 400;
    private static final Executor WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Agyu wildlife audio");
        thread.setDaemon(true);
        return thread;
    });
    private static final Map<Cue, Clip> CLIPS = new EnumMap<>(Cue.class);
    private static final Map<Cue, Integer> CACHED_GAINS = new EnumMap<>(Cue.class);
    private static final Map<Cue, Integer> PENDING = new EnumMap<>(Cue.class);
    private static volatile boolean enabled = true;
    private static volatile float masterGain = 1;
    private static boolean scheduled, silenceRequested, closeRequested, gainChanged;
    private static int walkGain = SILENT;

    private ForestAudio() {}

    static synchronized void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (!value) silence(false);
    }

    static synchronized void setMasterGain(float gain) {
        if (masterGain == gain) return;
        masterGain = gain;
        if (HEADLESS) return;
        gainChanged = true;
        schedule();
    }

    static synchronized void stop() { silence(true); }

    private static void silence(boolean close) {
        if (HEADLESS) return;
        walkGain = SILENT;
        PENDING.clear();
        silenceRequested = true;
        closeRequested |= close;
        schedule();
    }

    static void play(Cue cue, double x, double y, Player player) {
        if (!enabled || HEADLESS) return;
        int range = cue == Cue.WOLF_HOWL ? HOWL_RANGE : 280;
        double distance = Math.hypot(x - player.x, y - player.y);
        if (distance < range) queue(cue, -5 - (int) (18 * distance / range));
    }

    static boolean canHearHowl(double x, double y, Player player) {
        return Math.hypot(x - player.x, y - player.y) < HOWL_RANGE;
    }

    static void scare() { queue(Cue.SCARE, -5); }

    private static synchronized void queue(Cue cue, int gain) {
        if (!enabled || HEADLESS) return;
        PENDING.merge(cue, gain, Math::max);
        schedule();
    }

    static void updateWalking(Player player, List<Enemy> enemies, boolean active) {
        if (!enabled || HEADLESS) return;
        double nearest = WALK_RANGE * WALK_RANGE;
        if (active) {
            for (Enemy enemy : enemies) {
                if (enemy instanceof WildBoar boar && boar.walking()) {
                    double dx = boar.x - player.x, dy = boar.y - player.y;
                    nearest = Math.min(nearest, dx * dx + dy * dy);
                }
            }
        }
        int gain = nearest < WALK_RANGE * WALK_RANGE
                ? -8 - 3 * (int) (6 * Math.sqrt(nearest) / WALK_RANGE) : SILENT;
        updateWalkGain(gain);
    }

    private static synchronized void updateWalkGain(int gain) {
        if (!enabled || walkGain == gain) return;
        walkGain = gain;
        PENDING.put(Cue.BOAR_WALK, gain);
        schedule();
    }

    private static void schedule() {
        if (scheduled) return;
        scheduled = true;
        WORKER.execute(ForestAudio::drain);
    }

    private static void drain() {
        while (true) {
            Map<Cue, Integer> cues;
            boolean stop, close, refreshGain;
            synchronized (ForestAudio.class) {
                if (PENDING.isEmpty() && !silenceRequested && !gainChanged) {
                    scheduled = false;
                    return;
                }
                cues = new EnumMap<>(PENDING);
                PENDING.clear();
                stop = silenceRequested;
                close = closeRequested;
                refreshGain = gainChanged;
                silenceRequested = closeRequested = gainChanged = false;
            }
            if (stop) {
                for (Clip clip : CLIPS.values()) {
                    if (clip == null) continue;
                    if (close) clip.close();
                    else clip.stop();
                }
                if (close) {
                    CLIPS.clear();
                    CACHED_GAINS.clear();
                }
            }
            if (refreshGain) CACHED_GAINS.forEach((cue, gain) ->
                    GameMusic.setGain(CLIPS.get(cue), gain + AudioSettings.decibels(masterGain)));
            if (enabled) cues.forEach(ForestAudio::playCached);
        }
    }

    private static void playCached(Cue cue, int gain) {
        if (gain == SILENT) {
            Clip clip = CLIPS.get(cue);
            if (clip != null) clip.stop();
            return;
        }
        if (!CLIPS.containsKey(cue)) CLIPS.put(cue, open(cue));
        Clip clip = CLIPS.get(cue);
        if (clip == null || !enabled) return;
        CACHED_GAINS.put(cue, gain);
        GameMusic.setGain(clip, gain + AudioSettings.decibels(masterGain));
        if (clip.isRunning()) return;
        clip.setFramePosition(0);
        if (cue == Cue.BOAR_WALK) clip.loop(Clip.LOOP_CONTINUOUSLY);
        else clip.start();
    }

    private static Clip open(Cue cue) {
        Clip clip = null;
        try {
            clip = AudioSystem.getClip();
            if (cue == Cue.SCARE) {
                byte[] pcm = sting();
                clip.open(new AudioFormat(RATE, 8, 1, true, false), pcm, 0, pcm.length);
            } else {
                try (BufferedInputStream raw = new BufferedInputStream(Assets.openResource("res/audio/wildlife/" + cue.file));
                     AudioInputStream wav = AudioSystem.getAudioInputStream(raw)) {
                    clip.open(wav);
                }
            }
            return clip;
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                 | IllegalArgumentException | SecurityException unavailable) {
            if (clip != null) clip.close();
            return null;
        }
    }

    private static byte[] sting() {
        byte[] result = new byte[RATE * 3 / 10];
        for (int i = 0; i < result.length; i++) {
            double u = i / (double) result.length;
            double envelope = Math.min(1, u * 25) * Math.pow(1 - u, 2);
            double phase = 2 * Math.PI * (220 * i / (double) RATE - 100 * i * i / (2d * RATE * result.length));
            double value = Math.sin(phase) + .32 * Math.sin(phase * 2.71) + .18 * Math.sin(i * 1.61);
            result[i] = (byte) Math.round(value * 27 * envelope);
        }
        return result;
    }
}
