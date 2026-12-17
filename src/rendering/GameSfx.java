import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Mixes the supplied effects on one audio thread. Only this thread opens or writes to the device. */
final class GameSfx {
    enum Bed {
        DAY_BIRDS, NIGHT_INSECTS, FOREST_WIND, RIVER_FLOW, WATERFALL, TORCH_CRACKLE,
        BUGTA_ARENA, BAYLAN_ARENA, BAGANI_ARENA, PORTAL_HUM, WILDLIFE_BOAR_WALK;

        final String id = name().toLowerCase(Locale.ROOT);
    }

    private static final String EFFECTS_ROOT = "res/audio/sfx/";
    static final String INDEX = EFFECTS_ROOT + "index.csv";
    static final int SAMPLE_RATE = 32_000;
    private static final AudioFormat EFFECT_FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
    private static final int MAX_EFFECT_BYTES = SAMPLE_RATE * 2 * 30;
    private static final int FRAMES = 512;
    private static final int MAX_VOICES = 24;
    private static final int RELEASE = SAMPLE_RATE / 125;
    private static final Bed[] BEDS = Bed.values();
    private static final float[] SILENCE = new float[BEDS.length];
    private static final boolean HEADLESS = GraphicsEnvironment.isHeadless();
    private static final ArrayBlockingQueue<Trigger> ACTIONS = new ArrayBlockingQueue<>(48);
    private static final ArrayBlockingQueue<Trigger> BACKGROUND = new ArrayBlockingQueue<>(16);
    private static final String[] VARIANT_SUFFIX = {"_01", "_02", "_03", "_04"};
    private static volatile float[] ambience = SILENCE;
    private static volatile boolean enabled = true;
    private static volatile float masterGain = 1;
    private static volatile boolean running;
    private static volatile int reset;
    private static volatile double listenerX, listenerY;
    private static Thread worker;

    private record Trigger(String id, float gain, long expires, StartupCue startup) {}

    static final class StartupCue {
        final long deadline;
        volatile long startedAt;

        StartupCue(long deadline) { this.deadline = deadline; }
    }

    private static final class Voice {
        short[] pcm;
        int position;
        float gain;
        boolean action;
        short[] tail;
        int tailPosition, tailFrames;
        float tailGain;

        void release() {
            if (pcm == null) return;
            tail = pcm;
            tailPosition = position;
            tailFrames = Math.min(RELEASE, pcm.length - position);
            tailGain = gain;
            pcm = null;
        }
    }

    private GameSfx() {}

    static synchronized void start() {
        if (HEADLESS || worker != null) return;
        running = true;
        worker = new Thread(GameSfx::run, "Agyu sound effects");
        worker.setDaemon(true);
        worker.start();
    }

    static synchronized void stop() {
        running = false;
        ACTIONS.clear();
        BACKGROUND.clear();
        ambience = SILENCE;
        if (worker != null) worker.interrupt();
    }

    static void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (!value) clearWorld();
    }

    static void setMasterGain(float gain) { masterGain = gain; }

    static void clearWorld() {
        ACTIONS.clear();
        BACKGROUND.clear();
        ambience = SILENCE;
        reset++;
    }

    static boolean active() { return running && enabled; }

    static StartupCue startupLogo(long now) {
        if (!active()) return null;
        var cue = new StartupCue(now + 1_650_000_000L);
        return ACTIONS.offer(new Trigger("startup_logo", .74f, cue.deadline, cue)) ? cue : null;
    }

    static void listener(double x, double y) {
        listenerX = x;
        listenerY = y;
    }

    static double distance(double x, double y) {
        return Math.hypot(listenerX - x, listenerY - y);
    }

    static void ambience(float[] levels) { ambience = levels; }

    static String tier(EquipmentLoadout.Level level) {
        return switch (level) {
            case BASIC -> "basic";
            case RARE -> "rare";
            case LEGENDARY -> "legendary";
        };
    }

    static String variant(String stem, int variants) {
        return stem + VARIANT_SUFFIX[ThreadLocalRandom.current().nextInt(variants)];
    }

    static void play(String id) { play(id, 1f); }

    static void play(String id, float relativeGain) { offer(ACTIONS, id, .68f * relativeGain); }

    static void playBoss(String id) {
        if (active()) offer(ACTIONS, "legacy_" + id, .80f);
    }

    static void footstep(String id, float gain) {
        offer(BACKGROUND, id, gain);
    }

    static void backgroundNear(String stem, int variants, double x, double y) {
        if (!active()) return;
        float gain = (float) (1 - distance(x, y) / 220);
        if (gain > 0) footstep(variant(stem, variants), .55f * gain * gain);
    }

    static void nearby(String id, double x, double y) {
        if (!active()) return;
        float gain = (float) (1 - distance(x, y) / 280);
        if (gain > 0) offer(ACTIONS, id, gain * gain * .65f);
    }

    static void nearbyVariant(String stem, int variants, double x, double y) {
        if (active() && distance(x, y) < 280) nearby(variant(stem, variants), x, y);
    }

    private static void offer(ArrayBlockingQueue<Trigger> queue, String id, float gain) {
        if (!active() || gain <= 0) return;
        long lifetime = id.equals("startup_intro") ? 2_000_000_000L : 125_000_000L;
        queue.offer(new Trigger(id, gain, System.nanoTime() + lifetime, null));
    }

    private static Map<String, String> loadIndex() throws IOException {
        Map<String, String> paths = new HashMap<>();
        try (var raw = Assets.openResource(INDEX);
             var index = new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8))) {
            if (!"cue,relative_path".equals(index.readLine())) throw new IOException("Invalid sound index " + INDEX);
            String row;
            while ((row = index.readLine()) != null) {
                if (row.isBlank()) continue;
                int comma = row.indexOf(',');
                if (comma < 1) throw new IOException("Invalid sound index row " + row);
                String id = row.substring(0, comma);
                String path = row.substring(comma + 1);
                if (!path.matches("[a-z0-9-]+/[a-z0-9_-]+\\.wav"))
                    throw new IOException("Invalid sound path " + path);
                if (paths.putIfAbsent(id, EFFECTS_ROOT + path) != null)
                    throw new IOException("Duplicate sound " + id);
            }
        }
        return paths;
    }

    static Map<String, short[]> loadBank() throws IOException {
        return loadBank(loadIndex(), Map.of());
    }

    private static Map<String, short[]> loadBank(Map<String, String> paths, Map<String, short[]> startup)
            throws IOException {
        Map<String, short[]> bank = new HashMap<>(startup);
        for (var entry : paths.entrySet()) {
            if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
            if (!bank.containsKey(entry.getKey())) bank.put(entry.getKey(), readEffect(entry.getValue(), false));
        }
        for (ForestAudio.Cue cue : ForestAudio.Cue.values()) {
            short[] samples = cue.file == null ? ForestAudio.sting(SAMPLE_RATE)
                    : readEffect("res/audio/wildlife/" + cue.file, true);
            bank.put(cue.id, samples);
        }
        bank.put("title_click", readEffect("res/title/click.wav", true));
        return bank;
    }

    private static short[] readEffect(String path, boolean convert) throws IOException {
        if (path == null) throw new IOException("The sound index is missing a required startup cue");
        try (var raw = new BufferedInputStream(Assets.openResource(path));
             var wav = AudioSystem.getAudioInputStream(raw)) {
            if (EFFECT_FORMAT.matches(wav.getFormat())) return samples(path, wav);
            if (!convert) throw new IOException("Unexpected sound format: " + path);
            try (var pcm = AudioSystem.getAudioInputStream(EFFECT_FORMAT, wav)) {
                return samples(path, pcm);
            }
        } catch (UnsupportedAudioFileException | IllegalArgumentException unsupported) {
            throw new IOException("Unreadable sound " + path, unsupported);
        }
    }

    private static short[] samples(String path, javax.sound.sampled.AudioInputStream pcm) throws IOException {
        byte[] bytes = pcm.readNBytes(MAX_EFFECT_BYTES + 2);
        if (bytes.length == 0 || bytes.length % 2 != 0 || bytes.length > MAX_EFFECT_BYTES)
            throw new IOException("Invalid PCM clip " + path);
        short[] samples = new short[bytes.length / 2];
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
        return samples;
    }

    private static void run() {
        Thread preload = null;
        try {
            Map<String, String> paths = loadIndex();
            Map<String, short[]> startup = Map.of(
                    "startup_logo", readEffect(paths.get("startup_logo"), false),
                    "startup_intro", readEffect(paths.get("startup_intro"), false));
            if (!running) return;
            try (SourceDataLine line = AudioSystem.getSourceDataLine(EFFECT_FORMAT)) {
                line.open(EFFECT_FORMAT, FRAMES * 2 * 3);
                line.start();
                // The reveal can play while footsteps, combat and ambience load on a separate thread.
                var prepared = new AtomicReference<Map<String, short[]>>();
                preload = new Thread(() -> {
                    try {
                        prepared.set(loadBank(paths, startup));
                    } catch (IOException unavailable) {
                        if (running) System.err.println("Agyu gameplay sound effects unavailable: " + unavailable.getMessage());
                    }
                }, "Agyu effects preload");
                preload.setDaemon(true);
                preload.start();
                mix(line, startup, prepared);
                line.stop();
                line.flush();
            }
        } catch (IOException | LineUnavailableException | IllegalArgumentException | SecurityException unavailable) {
            System.err.println("Agyu sound effects unavailable: " + unavailable.getMessage());
        } finally {
            if (preload != null) preload.interrupt();
            synchronized (GameSfx.class) {
                running = false;
                ACTIONS.clear();
                BACKGROUND.clear();
                worker = null;
            }
        }
    }

    private static void mix(SourceDataLine line, Map<String, short[]> bank,
                            AtomicReference<Map<String, short[]>> prepared) {
        Voice[] voices = new Voice[MAX_VOICES];
        for (int i = 0; i < voices.length; i++) voices[i] = new Voice();
        short[][] beds = new short[BEDS.length][];
        int[] offsets = new int[beds.length];
        int[] loopStarts = new int[beds.length];
        float[] gains = new float[beds.length], buffer = new float[FRAMES];
        byte[] output = new byte[FRAMES * 2];
        int appliedReset = reset;
        float outputGain = masterGain;
        while (running) {
            var complete = prepared.getAndSet(null);
            if (complete != null) {
                bank = complete;
                for (Bed bed : BEDS) {
                    int i = bed.ordinal();
                    beds[i] = bank.get(bed.id);
                    if (beds[i] != null) loopStarts[i] = smoothLoop(beds[i]);
                }
            }
            int nextReset = reset;
            if (appliedReset != nextReset) {
                for (Voice voice : voices) voice.release();
                appliedReset = nextReset;
            }
            long now = System.nanoTime();
            StartupCue startup = drain(ACTIONS, bank, voices, now, true);
            drain(BACKGROUND, bank, voices, now, false);
            java.util.Arrays.fill(buffer, 0);
            for (Voice voice : voices) mixVoice(buffer, voice);
            float[] targets = enabled ? ambience : SILENCE;
            for (int i = 0; i < beds.length; i++) {
                if (beds[i] == null || (targets[i] == 0 && gains[i] < .0001f)) continue;
                float delta = (targets[i] - gains[i]) * .052f / FRAMES;
                for (int frame = 0; frame < FRAMES; frame++) {
                    gains[i] += delta;
                    buffer[frame] += beds[i][offsets[i]++] * gains[i];
                    if (offsets[i] == beds[i].length) offsets[i] = loopStarts[i];
                }
            }
            float targetGain = masterGain;
            float step = (targetGain - outputGain) / FRAMES;
            for (int i = 0; i < FRAMES; i++) {
                outputGain += step;
                int sample = limit(buffer[i] * outputGain);
                output[2 * i] = (byte) sample;
                output[2 * i + 1] = (byte) (sample >> 8);
            }
            outputGain = targetGain;
            if (line.write(output, 0, output.length) <= 0) return;
            if (startup != null) startup.startedAt = System.nanoTime();
        }
    }

    private static StartupCue drain(ArrayBlockingQueue<Trigger> queue, Map<String, short[]> bank,
                                    Voice[] voices, long now, boolean action) {
        StartupCue startup = null;
        Trigger trigger;
        for (int i = queue.size(); i > 0 && (trigger = queue.poll()) != null; i--) {
            short[] pcm = bank.get(trigger.id);
            if (enabled && pcm != null && now - trigger.expires <= 0
                    && startVoice(voices, pcm, trigger.gain, action) && trigger.startup != null) startup = trigger.startup;
        }
        return startup;
    }

    private static boolean startVoice(Voice[] voices, short[] pcm, float gain, boolean action) {
        Voice free = null, quietest = null;
        for (Voice voice : voices) {
            if (voice.pcm == pcm && voice.position < SAMPLE_RATE / 15) return false;
            if (voice.pcm == null) {
                if (free == null) free = voice;
            } else if (!voice.action && (quietest == null || voice.gain < quietest.gain)) {
                quietest = voice;
            }
        }
        Voice slot = free;
        if (slot == null && quietest != null && (action || gain >= quietest.gain)) slot = quietest;
        if (slot == null) return false;
        slot.release();
        slot.pcm = pcm;
        slot.position = 0;
        slot.gain = gain;
        slot.action = action;
        return true;
    }

    private static void mixVoice(float[] buffer, Voice voice) {
        if (voice.tail != null) {
            int count = Math.min(buffer.length, voice.tailFrames);
            for (int i = 0; i < count; i++) {
                float fade = edgeGain(voice.tailPosition, voice.tail.length);
                buffer[i] += voice.tail[voice.tailPosition++] * voice.tailGain * fade * (--voice.tailFrames / (float) RELEASE);
            }
            if (voice.tailFrames == 0) voice.tail = null;
        }
        if (voice.pcm == null) return;
        int count = Math.min(buffer.length, voice.pcm.length - voice.position);
        for (int i = 0; i < count; i++) {
            float fade = edgeGain(voice.position, voice.pcm.length);
            buffer[i] += voice.pcm[voice.position++] * voice.gain * fade;
        }
        if (voice.position == voice.pcm.length) voice.pcm = null;
    }

    static float edgeGain(int frame, int length) {
        return Math.min(1f, Math.min(frame / (float) (SAMPLE_RATE / 500),
                (length - 1 - frame) / (float) RELEASE));
    }

    static int smoothLoop(short[] pcm) {
        int blend = Math.min(SAMPLE_RATE / 40, pcm.length / 3);
        int end = pcm.length - blend;
        for (int i = 0; i < blend; i++) {
            float weight = (i + 1f) / blend;
            pcm[end + i] = (short) Math.round(pcm[end + i] * (1 - weight) + pcm[i] * weight);
        }
        return blend;
    }

    static int limit(float sample) {
        float threshold = 25000, headroom = Short.MAX_VALUE - threshold;
        float excess = Math.abs(sample) - threshold;
        if (excess <= 0) return (int) sample;
        return (int) Math.copySign(threshold + headroom * excess / (headroom + excess), sample);
    }
}
