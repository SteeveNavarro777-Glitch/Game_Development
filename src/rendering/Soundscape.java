import java.util.List;

/** Samples nearby scenery on a low-frequency timer and lets the mixer fade between levels. */
final class Soundscape {
    private static final GameSfx.Bed[] ARENAS = {
        GameSfx.Bed.BUGTA_ARENA, GameSfx.Bed.BAYLAN_ARENA, GameSfx.Bed.BAGANI_ARENA
    };
    private double timeUntilSample;
    private int previousRoom = Integer.MIN_VALUE;
    private boolean previousWorldAudible;

    void update(double dt, World world, Player player, List<VillageGuard> guards, List<Enemy> enemies,
                int room, double portalDistance, boolean worldAudible) {
        if (!GameSfx.active()) return;
        timeUntilSample -= dt;
        if (timeUntilSample > 0 && room == previousRoom && worldAudible == previousWorldAudible) return;
        timeUntilSample = .12;
        previousRoom = room;
        previousWorldAudible = worldAudible;
        float[] levels = new float[GameSfx.Bed.values().length];
        if (worldAudible) {
            if (room >= 0 && room < ARENAS.length) {
                levels[ARENAS[room].ordinal()] = .22f;
                levels[GameSfx.Bed.TORCH_CRACKLE.ordinal()] = room == 1 ? .06f : .10f;
            } else {
                float dark = (float) world.dayNight.darkness();
                levels[GameSfx.Bed.DAY_BIRDS.ordinal()] = .22f * (1 - dark);
                levels[GameSfx.Bed.NIGHT_INSECTS.ordinal()] = .20f * dark;
                if (world.forest.contains(player.x, player.y)) levels[GameSfx.Bed.FOREST_WIND.ordinal()] = .13f;
                levels[GameSfx.Bed.WILDLIFE_BOAR_WALK.ordinal()] = ForestAudio.walkingLevel(player, enemies);
                levels[GameSfx.Bed.RIVER_FLOW.ordinal()] = riverGain(world, player) * .28f;
                var cove = world.mountain.coveBounds();
                levels[GameSfx.Bed.WATERFALL.ordinal()] = fade(Math.hypot(player.x - cove.getCenterX(),
                        player.y - cove.getCenterY()), 420) * .36f;
                float torch = 0;
                for (VillageGuard guard : guards) {
                    if (guard.hasTorch()) torch = Math.max(torch, fade(Math.hypot(player.x - guard.x(), player.y - guard.y()), 130));
                }
                levels[GameSfx.Bed.TORCH_CRACKLE.ordinal()] = torch * .26f;
            }
            levels[GameSfx.Bed.PORTAL_HUM.ordinal()] = fade(portalDistance, 152) * .32f;
        }
        GameSfx.ambience(levels);
    }

    private static float riverGain(World world, Player player) {
        int col = World.col(player.x), row = World.row(player.y);
        double nearestSquared = 210 * 210;
        int radius = 1 + 210 / World.T;
        for (int r = Math.max(0, row - radius); r <= Math.min(world.rows - 1, row + radius); r++) {
            for (int c = Math.max(0, col - radius); c <= Math.min(world.cols - 1, col + radius); c++) {
                int tile = world.tile[r][c];
                if (tile != World.WATER && tile != World.BRIDGE && tile != World.CULVERT) continue;
                double dx = (c + .5) * World.T - player.x, dy = (r + .5) * World.T - player.y;
                nearestSquared = Math.min(nearestSquared, dx * dx + dy * dy);
            }
        }
        return fade(Math.sqrt(nearestSquared), 210);
    }

    private static float fade(double distance, double radius) {
        return (float) Math.max(0, 1 - distance / radius);
    }
}
