import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Shared options for the current window, stored separately from the journey. */
final class AudioSettings {
    private final Path file;
    private volatile int master = 100, music = 100;
    private boolean effects = true, dirty;

    AudioSettings() { this(null); }

    private AudioSettings(Path file) { this.file = file; }

    static AudioSettings load(Path file) {
        AudioSettings settings = new AudioSettings(file);
        try (var in = Files.newInputStream(file)) {
            Properties values = new Properties();
            values.load(in);
            settings.master = percent(values.getProperty("master"));
            settings.music = percent(values.getProperty("music"));
            settings.effects = !"false".equalsIgnoreCase(values.getProperty("effects"));
        } catch (IOException | IllegalArgumentException | SecurityException unavailable) {
            // First launch and inaccessible preferences both use the defaults.
        }
        return settings;
    }

    int master() { return master; }
    int music() { return music; }
    boolean effects() { return effects; }
    float masterGain() { return master / 100f; }
    float musicGain() { return masterGain() * (music / 100f); }

    void setMaster(int value) {
        value = clamp(value);
        if (value == master) return;
        master = value;
        dirty = true;
        applyEffects();
    }

    void setMusic(int value) {
        value = clamp(value);
        if (value == music) return;
        music = value;
        dirty = true;
    }

    void toggleEffects() {
        effects = !effects;
        dirty = true;
        applyEffects();
    }

    void applyEffects() {
        boolean audible = effects && master > 0;
        GameSfx.setMasterGain(masterGain());
        GameSfx.setEnabled(audible);
        ForestAudio.setMasterGain(masterGain());
        ForestAudio.setEnabled(audible);
    }

    void save() {
        if (!dirty || file == null) return;
        Path target = file.toAbsolutePath(), staging = null;
        try {
            Files.createDirectories(target.getParent());
            staging = Files.createTempFile(target.getParent(), "audio-", ".tmp");
            Properties values = new Properties();
            values.setProperty("master", Integer.toString(master));
            values.setProperty("music", Integer.toString(music));
            values.setProperty("effects", Boolean.toString(effects));
            try (var out = Files.newOutputStream(staging)) { values.store(out, "Agyu audio"); }
            try {
                Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(staging, target, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (IOException | SecurityException unavailable) {
            // In-memory settings still apply, and a later close can retry the save.
        } finally {
            if (staging != null) {
                try { Files.deleteIfExists(staging); }
                catch (IOException | SecurityException ignored) { }
            }
        }
    }

    static int clamp(int value) { return Math.max(0, Math.min(100, value)); }

    static float decibels(float gain) {
        return gain <= 0 ? -80 : (float) (20 * Math.log10(gain));
    }

    private static int percent(String value) {
        try { return clamp(Integer.parseInt(value)); }
        catch (NumberFormatException invalid) { return 100; }
    }
}
