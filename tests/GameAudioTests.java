import java.io.BufferedInputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

final class GameAudioTests {
    static int run() throws Exception {
        int checks = 0;
        for (GameMusic.Track track : new GameMusic.Track[] {
                GameMusic.Track.MENU, GameMusic.Track.DAY, GameMusic.Track.NIGHT }) {
            checkAudio(track.path, 2);
            checks++;
        }
        for (ForestAudio.Cue cue : ForestAudio.Cue.values()) {
            if (cue.file == null) continue;
            checkAudio("res/audio/wildlife/" + cue.file, 1);
            checks++;
        }

        GamePanel panel = new GamePanel(null, null);
        GameMusic music = (GameMusic) read(panel, "music");
        TitleMenu title = (TitleMenu) read(panel, "titleMenu");
        panel.update(0);
        check(music.selected() == GameMusic.Track.MENU, "Lobby did not select its theme");
        TitleMenuTests.startGame(panel);
        check(music.selected() == GameMusic.Track.DAY, "New journey did not select the day theme");
        World world = (World) read(panel, "world");
        world.dayNight.update(DayNightCycle.PHASE_SECONDS);
        panel.update(1.0 / 60);
        check(music.selected() == GameMusic.Track.NIGHT, "Dusk did not select the night theme");
        AudioSettings settings = title.settings();
        settings.setMusic(0);
        panel.update(1.0 / 60);
        check(music.selected() == GameMusic.Track.NIGHT && settings.musicGain() == 0 && settings.effects(),
                "Music mute restarted the track or changed the effects preference");
        settings.setMusic(60);
        settings.setMaster(50);
        check(settings.masterGain() == .5f && Math.abs(settings.musicGain() - .3f) < .0001,
                "Master and music levels did not combine");
        settings.toggleEffects();
        panel.update(1.0 / 60);
        check(music.selected() == GameMusic.Track.NIGHT && !settings.effects(), "Sound mute stopped the music");
        settings.toggleEffects();
        settings.setMaster(100);
        world.dayNight.update(DayNightCycle.PHASE_SECONDS);
        panel.update(1.0 / 60);
        check(music.selected() == GameMusic.Track.DAY, "Dawn did not return to the day theme");
        panel.stop();
        check(music.selected() == null, "Stopping the game did not release the theme");
        byte[] stereo = {(byte) 0xe8, 3, (byte) 0x18, (byte) 0xfc,
                (byte) 0xe8, 3, (byte) 0x18, (byte) 0xfc};
        GameMusic.scalePcm(stereo, stereo.length, 4, 1, 0);
        check(((stereo[0] & 255) | stereo[1] << 8) == 500
                && ((stereo[2] & 255) | stereo[3] << 8) == -500
                && stereo[4] == 0 && stereo[5] == 0 && stereo[6] == 0 && stereo[7] == 0,
                "Music volume did not ramp both channels to exact silence");
        Path file = Files.createTempFile(Path.of("build"), "options-test-", ".properties");
        try {
            AudioSettings saved = AudioSettings.load(file);
            saved.setMaster(77);
            saved.setMusic(28);
            saved.toggleEffects();
            saved.save();
            AudioSettings restored = AudioSettings.load(file);
            check(restored.master() == 77 && restored.music() == 28 && !restored.effects(),
                    "Audio preferences did not survive reopening");
        } finally {
            Files.deleteIfExists(file);
            new AudioSettings().applyEffects();
        }
        return checks + 10;
    }

    private static void checkAudio(String path, int channels) throws Exception {
        try (BufferedInputStream raw = new BufferedInputStream(Assets.openResource(path));
             AudioInputStream audio = AudioSystem.getAudioInputStream(raw)) {
            AudioFormat format = audio.getFormat();
            check(format.getEncoding() == AudioFormat.Encoding.PCM_SIGNED && format.getChannels() == channels
                    && format.getSampleSizeInBits() == 16 && audio.getFrameLength() > 0,
                    "Unreadable or empty audio: " + path);
        }
    }

    private static Object read(GamePanel panel, String name) throws Exception {
        Field field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(panel);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
