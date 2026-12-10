import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class GameSfxTests {
    static int run() throws Exception {
        Map<String, short[]> bank = GameSfx.loadBank();
        require(bank.size() >= 197, "Incomplete effects bank");
        int checks = 1;
        for (Map.Entry<String, short[]> clip : bank.entrySet()) {
            short[] pcm = clip.getValue();
            boolean audible = false;
            for (short sample : pcm) {
                if (Math.abs((int) sample) > 48) {
                    audible = true;
                    break;
                }
            }
            require(audible && pcm.length >= GameSfx.SAMPLE_RATE / 20, "Empty clip " + clip.getKey());
            checks++;
        }
        for (GameSfx.Bed bed : GameSfx.Bed.values()) {
            short[] loop = bank.get(bed.id);
            require(loop != null && loop.length >= GameSfx.SAMPLE_RATE * 8, "Missing ambience " + bed.id);
            int restart = GameSfx.smoothLoop(loop);
            require(restart > 0 && loop[loop.length - 1] == loop[restart - 1],
                    "Crossfade does not rejoin its original waveform " + bed.id);
            checks += 2;
        }
        require(GameSfx.edgeGain(0, 2048) == 0 && GameSfx.edgeGain(2047, 2048) == 0
                && GameSfx.edgeGain(1024, 2048) == 1, "Sound edges did not taper to silence");
        require(GameSfx.limit(14000) == 14000 && GameSfx.limit(70000) > 25000
                && GameSfx.limit(70000) < Short.MAX_VALUE && GameSfx.limit(-70000) == -GameSfx.limit(70000),
                "Overlapping sounds clipped or changed ordinary levels");
        require(bank.containsKey("title_click") && bank.get(ForestAudio.Cue.WOLF_JUMP.id).length > 25000,
                "Menu and wildlife did not preload in the action mixer");
        short[] entrance = bank.get("startup_logo");
        require(entrance != null && entrance.length > GameSfx.SAMPLE_RATE
                && entrance.length < GameSfx.SAMPLE_RATE * LogoSplash.DURATION,
                "The logo sting did not finish before the loading screen");
        checks += 4;
        Set<Integer> footsteps = new HashSet<>();
        for (String terrain : new String[]{"grass", "dirt", "stone", "wood"}) {
            checks += requireVariants(bank, footsteps, "agyu_walk_" + terrain, 4);
            checks += requireVariants(bank, footsteps, "agyu_run_" + terrain, 4);
        }
        checks += requireVariants(bank, footsteps, "guard_step_armor", 4);
        Set<Integer> combat = new HashSet<>();
        for (EquipmentLoadout.Level level : EquipmentLoadout.Level.values()) {
            String tier = GameSfx.tier(level);
            for (String action : new String[]{"swing", "thrust", "hit", "shield_block"})
                checks += requireVariants(bank, combat, tier + "_" + action, 2);
            for (String action : new String[]{"finisher", "shield_raise", "shield_bash"})
                checks += requireVariants(bank, combat, tier + "_" + action, 1);
            checks += requireVariants(bank, combat, tier + "_combo", level == EquipmentLoadout.Level.BASIC ? 6 : 4);
        }
        return checks;
    }

    private static int requireVariants(Map<String, short[]> bank, Set<Integer> used, String stem, int count) {
        for (int i = 1; i <= count; i++) {
            String key = stem + "_0" + i;
            short[] clip = bank.get(key);
            require(clip != null, "Missing sound " + key);
            require(used.add(Arrays.hashCode(clip)), "Repeated audio for " + key);
        }
        return count * 2;
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
