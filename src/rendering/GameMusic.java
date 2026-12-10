import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.IOException;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Streams one looping track at a time on a dedicated audio thread. */
final class GameMusic implements AutoCloseable {
    enum Track {
        MENU("res/audio/music/main-menu.wav", -10),
        DAY("res/audio/music/day-time.wav", -13),
        NIGHT("res/audio/music/night-time.wav", -11),
        BUGTA("res/bosses/tank-music.wav", -9),
        BAYLAN("res/bosses/mage-music.wav", -9),
        BAGANI("res/bosses/fighter-music.wav", -9);

        final String path;
        final float gain;

        Track(String path, float gain) {
            this.path = path;
            this.gain = gain;
        }
    }

    private record Selection(Track track) {}

    private volatile Selection requested = new Selection(null);
    private volatile boolean closed;
    private final AudioSettings settings;
    private boolean started;

    GameMusic(AudioSettings settings) { this.settings = settings; }

    synchronized void start() {
        if (started || closed || GraphicsEnvironment.isHeadless()) return;
        started = true;
        Thread worker = new Thread(this::play, "Agyu music");
        worker.setDaemon(true);
        worker.start();
    }

    synchronized void select(Track track) {
        if (closed || track == requested.track()) return;
        requested = new Selection(track);
        notifyAll();
    }

    Track selected() { return requested.track(); }

    @Override public synchronized void close() {
        closed = true;
        requested = new Selection(null);
        notifyAll();
    }

    private void play() {
        Selection last = null;
        byte[] buffer = new byte[4096];
        try {
            while (!closed) {
                synchronized (this) {
                    while (!closed && (requested.track() == null || requested == last)) wait();
                    if (closed) return;
                    last = requested;
                }
                stream(last, buffer);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void stream(Selection selection, byte[] buffer) {
        Track track = selection.track();
        SourceDataLine output = null;
        float trackGain = (float) Math.pow(10, track.gain / 20.0);
        float gain = trackGain * settings.musicGain();
        try {
            while (requested == selection) {
                try (BufferedInputStream raw = new BufferedInputStream(Assets.openResource(track.path));
                     AudioInputStream wav = AudioSystem.getAudioInputStream(raw)) {
                    AudioFormat format = wav.getFormat();
                    if (!format.getEncoding().equals(AudioFormat.Encoding.PCM_SIGNED)
                            || format.getSampleSizeInBits() != 16 || format.isBigEndian()) return;
                    if (output == null) {
                        output = (SourceDataLine) AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, format));
                        int capacity = (int) (format.getFrameRate() / 12) * format.getFrameSize();
                        output.open(format, capacity);
                        output.start();
                    }
                    int length = buffer.length - buffer.length % format.getFrameSize();
                    int count;
                    boolean played = false;
                    while (requested == selection && (count = wav.read(buffer, 0, length)) > 0) {
                        if (requested != selection) break;
                        float target = trackGain * settings.musicGain();
                        scalePcm(buffer, count, format.getFrameSize(), gain, target);
                        gain = target;
                        output.write(buffer, 0, count);
                        played = true;
                    }
                    if (!played) break;
                }
            }
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                 | IllegalArgumentException | SecurityException unavailable) {
            // Audio is optional on computers without a matching playback device.
        } finally {
            if (output != null && output.isOpen()) {
                output.stop();
                output.flush();
                output.close();
            }
        }
    }

    static void scalePcm(byte[] buffer, int count, int frameSize, float startGain, float endGain) {
        int frames = count / frameSize;
        for (int frame = 0; frame < frames; frame++) {
            float gain = startGain + (endGain - startGain) * (frame + 1) / frames;
            int start = frame * frameSize;
            for (int i = start; i < start + frameSize; i += 2) {
                int sample = Math.round(((buffer[i] & 255) | buffer[i + 1] << 8) * gain);
                buffer[i] = (byte) sample;
                buffer[i + 1] = (byte) (sample >> 8);
            }
        }
    }

    static void setGain(DataLine line, float gain) {
        if (!line.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
        FloatControl volume = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
        volume.setValue(Math.max(volume.getMinimum(), Math.min(gain, volume.getMaximum())));
    }
}
