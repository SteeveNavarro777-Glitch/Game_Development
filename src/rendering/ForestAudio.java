import java.util.List;
import java.util.Locale;

/** Routes the original wildlife recordings through the world sound mixer. */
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
        final String id = "wildlife_" + name().toLowerCase(Locale.ROOT);

        Cue(String file) { this.file = file; }
    }

    private static final int HOWL_RANGE = 400;
    private static final int WALK_RANGE = 240;

    private ForestAudio() {}

    static void play(Cue cue, double x, double y, Player player) {
        double range = cue == Cue.WOLF_HOWL ? HOWL_RANGE : 280;
        double distance = Math.hypot(x - player.x, y - player.y);
        float gain = (float) Math.max(0, 1 - distance / range);
        GameSfx.play(cue.id, .12f * gain + .63f * gain * gain);
    }

    static boolean canHearHowl(double x, double y, Player player) {
        return Math.hypot(x - player.x, y - player.y) < HOWL_RANGE;
    }

    static void scare() { GameSfx.play(Cue.SCARE.id, .7f); }

    static float walkingLevel(Player player, List<Enemy> enemies) {
        double nearest = WALK_RANGE * WALK_RANGE;
        for (Enemy enemy : enemies) {
            if (enemy instanceof WildBoar boar && boar.walking()) {
                double dx = boar.x - player.x, dy = boar.y - player.y;
                nearest = Math.min(nearest, dx * dx + dy * dy);
            }
        }
        float proximity = (float) (1 - Math.sqrt(nearest) / WALK_RANGE);
        return .29f * proximity * proximity;
    }

    static short[] sting(int sampleRate) {
        short[] result = new short[sampleRate * 3 / 10];
        for (int i = 0; i < result.length; i++) {
            double u = i / (double) result.length;
            double envelope = Math.min(1, u * 25) * (1 - u) * (1 - u);
            double time = i / (double) sampleRate;
            double phase = 2 * Math.PI * (220 - 50 * u) * time;
            double value = Math.sin(phase) + .32 * Math.sin(phase * 2.71)
                    + .18 * Math.sin(time * 16000 * 1.61);
            result[i] = (short) Math.round(value * 6912 * envelope);
        }
        return result;
    }
}
