/* FILE PURPOSE: TITLE AUDIO | Menu and pause confirmation clicks. */
import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.IOException;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

final class TitleAudio {
    private Clip click;
    private boolean started, closed;

    synchronized void start() {
        if (started || closed || GraphicsEnvironment.isHeadless()) return;
        started = true;
        Thread worker = new Thread(this::load, "Agyu title audio");
        worker.setDaemon(true);
        worker.start();
    }

    private void load() {
        Clip feedback = open("click.wav", -9);
        synchronized (this) {
            if (closed) {
                if (feedback != null) feedback.close();
                return;
            }
            click = feedback;
        }
    }

    synchronized void click(boolean enabled, float master) {
        if (!enabled || master <= 0 || click == null) return;
        GameMusic.setGain(click, -9 + AudioSettings.decibels(master));
        click.stop();
        click.setFramePosition(0);
        click.start();
    }

    synchronized void close() {
        closed = true;
        if (click != null) click.close();
        click = null;
    }

    private static Clip open(String name, float gain) {
        Clip clip = null;
        try (BufferedInputStream raw = new BufferedInputStream(Assets.openResource("res/title/" + name));
             AudioInputStream wav = AudioSystem.getAudioInputStream(raw)) {
            clip = AudioSystem.getClip();
            clip.open(wav);
            GameMusic.setGain(clip, gain);
            return clip;
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                | IllegalArgumentException | SecurityException unavailable) {
            if (clip != null) clip.close();
            return null;
        }
    }
}
