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
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Mixes the supplied effects on one audio thread. Only this thread opens or writes to the device. */
final class GameSfx {
    enum Bed {
        DAY_BIRDS, NIGHT_INSECTS, FOREST_WIND, RIVER_FLOW, WATERFALL, TORCH_CRACKLE,
        BUGTA_ARENA, BAYLAN_ARENA, BAGANI_ARENA, PORTAL_HUM;

        final String id = name().toLowerCase(Locale.ROOT);
    }

    private static final String EFFECTS_ROOT = "res/audio/sfx/";
    static final String INDEX = EFFECTS_ROOT + "index.csv";
    static final int SAMPLE_RATE = 32_000;
    private static final AudioFormat EFFECT_FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
    private static final int MAX_EFFECT_BYTES = SAMPLE_RATE * 2 * 30;
    private static final int FRAMES = 512;
    private static final int MAX_VOICES = 24;
    private static final Bed[] BEDS = Bed.values();
    private static final float[] SILENCE = new float[BEDS.length];
    private static final boolean HEADLESS = GraphicsEnvironment.isHeadless();
    private static final ArrayBlockingQueue<Trigger> TRIGGERS = new ArrayBlockingQueue<>(64);
    private static final String[] VARIANT_SUFFIX = {"_01", "_02", "_03", "_04"};
    private static volatile float[] ambience = SILENCE;
    private static volatile boolean enabled = true;
    private static volatile float masterGain = 1;
    private static volatile boolean running;
    private static volatile int reset;
    private static volatile double listenerX, listenerY;
    private static Thread worker;

    private record Trigger(String id, float gain, long expires) {}

    private static final class Voice {
        short[] pcm;
        int position;
        float gain;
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
        TRIGGERS.clear();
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
        TRIGGERS.clear();
        reset++;
    }

    static boolean active() { return running && enabled; }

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

    static void play(String id) { offer(id, .68f); }

    static void playBoss(String id) {
        if (active()) offer("legacy_" + id, .80f);
    }

    static void nearby(String id, double x, double y) {
        if (!active()) return;
        float gain = (float) (1 - distance(x, y) / 280);
        if (gain > 0) offer(id, gain * gain * .65f);
    }

    static void nearbyVariant(String stem, int variants, double x, double y) {
        if (active() && distance(x, y) < 280) nearby(variant(stem, variants), x, y);
    }

    private static void offer(String id, float gain) {
        if (!active()) return;
        long lifetime = id.equals("startup_intro") ? 2_000_000_000L : 250_000_000L;
        TRIGGERS.offer(new Trigger(id, gain, System.nanoTime() + lifetime));
    }

    static Map<String, short[]> loadBank() throws IOException {
        Map<String, short[]> bank = new HashMap<>();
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
                if (bank.putIfAbsent(id, readEffect(EFFECTS_ROOT + path)) != null)
                    throw new IOException("Duplicate sound " + id);
            }
        }
        return bank;
    }

    private static short[] readEffect(String path) throws IOException {
        try (var raw = new BufferedInputStream(Assets.openResource(path));
             var wav = AudioSystem.getAudioInputStream(raw)) {
            if (!EFFECT_FORMAT.matches(wav.getFormat())) throw new IOException("Unexpected sound format: " + path);
            byte[] bytes = wav.readNBytes(MAX_EFFECT_BYTES + 2);
            if (bytes.length == 0 || bytes.length % 2 != 0 || bytes.length > MAX_EFFECT_BYTES)
                throw new IOException("Invalid PCM clip " + path);
            short[] samples = new short[bytes.length / 2];
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
            return samples;
        } catch (UnsupportedAudioFileException unsupported) {
            throw new IOException("Unreadable sound " + path, unsupported);
        }
    }

    private static void run() {
        try {
            Map<String, short[]> bank = loadBank();
            if (!running) return;
            try (SourceDataLine line = AudioSystem.getSourceDataLine(EFFECT_FORMAT)) {
                line.open(EFFECT_FORMAT, FRAMES * 2 * 3);
                line.start();
                mix(line, bank);
                line.stop();
                line.flush();
            }
        } catch (IOException | LineUnavailableException | IllegalArgumentException | SecurityException unavailable) {
            System.err.println("Agyu sound effects unavailable: " + unavailable.getMessage());
        } finally {
            synchronized (GameSfx.class) {
                running = false;
                TRIGGERS.clear();
                worker = null;
            }
        }
    }

    private static void mix(SourceDataLine line, Map<String, short[]> bank) {
        Voice[] voices = new Voice[MAX_VOICES];
        for (int i = 0; i < voices.length; i++) voices[i] = new Voice();
        short[][] beds = new short[BEDS.length][];
        for (Bed bed : BEDS) beds[bed.ordinal()] = bank.get(bed.id);
        int[] offsets = new int[beds.length];
        float[] gains = new float[beds.length], buffer = new float[FRAMES];
        byte[] output = new byte[FRAMES * 2];
        int appliedReset = reset;
        float outputGain = masterGain;
        while (running) {
            if (!enabled || appliedReset != reset) {
                for (Voice voice : voices) voice.pcm = null;
                appliedReset = reset;
            }
            Trigger trigger;
            long now = System.nanoTime();
            for (int i = 0; i < MAX_VOICES && (trigger = TRIGGERS.poll()) != null; i++) {
                short[] pcm = bank.get(trigger.id);
                if (enabled && pcm != null && now <= trigger.expires) startVoice(voices, pcm, trigger.gain);
            }
            java.util.Arrays.fill(buffer, 0);
            for (Voice voice : voices) mixVoice(buffer, voice);
            float[] targets = enabled ? ambience : SILENCE;
            for (int i = 0; i < beds.length; i++) {
                if (beds[i] == null || (targets[i] == 0 && gains[i] < .0001f)) continue;
                float delta = (targets[i] - gains[i]) * .052f / FRAMES;
                for (int frame = 0; frame < FRAMES; frame++) {
                    gains[i] += delta;
                    buffer[frame] += beds[i][offsets[i]++] * gains[i];
                    if (offsets[i] == beds[i].length) offsets[i] = 0;
                }
            }
            float targetGain = masterGain;
            float step = (targetGain - outputGain) / FRAMES;
            for (int i = 0; i < FRAMES; i++) {
                outputGain += step;
                int sample = (int) Math.max(-32768, Math.min(32767, buffer[i] * outputGain));
                output[2 * i] = (byte) sample;
                output[2 * i + 1] = (byte) (sample >> 8);
            }
            outputGain = targetGain;
            if (line.write(output, 0, output.length) <= 0) return;
        }
    }

    private static void startVoice(Voice[] voices, short[] pcm, float gain) {
        Voice quietest = voices[0];
        for (Voice voice : voices) {
            if (voice.pcm == pcm && voice.position < SAMPLE_RATE / 15) return;
            if (voice.pcm == null || (quietest.pcm != null && voice.gain < quietest.gain)) quietest = voice;
        }
        if (quietest.pcm != null && quietest.gain > gain) return;
        quietest.pcm = pcm;
        quietest.position = 0;
        quietest.gain = gain;
    }

    private static void mixVoice(float[] buffer, Voice voice) {
        if (voice.pcm == null) return;
        int count = Math.min(buffer.length, voice.pcm.length - voice.position);
        for (int i = 0; i < count; i++) buffer[i] += voice.pcm[voice.position++] * voice.gain;
        if (voice.position == voice.pcm.length) voice.pcm = null;
    }
}
