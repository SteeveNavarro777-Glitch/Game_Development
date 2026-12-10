/** Emits a footfall after actual ground travel, independent of frame rate or blocked input. */
final class FootstepSound {
    private double traveled;

    void actor(String stem, double distance, double stride, double x, double y) {
        if (!GameSfx.active() || !step(distance, stride)) return;
        GameSfx.nearbyVariant(stem, 4, x, y);
    }

    void player(World world, boolean running, double distance, double x, double y) {
        if (!GameSfx.active() || !step(distance, running ? 30 : 23)) return;
        int col = World.col(x), row = World.row(y);
        int tile = world.inside(col, row) ? world.tile[row][col] : World.PAVING;
        String surface = switch (tile) {
            case World.BRIDGE, World.GATE -> "wood";
            case World.PAVING, World.CULVERT, World.ROCK, World.MOUNTAIN -> "stone";
            case World.DIRT -> "dirt";
            default -> "grass";
        };
        GameSfx.play(GameSfx.variant((running ? "agyu_run_" : "agyu_walk_") + surface, 4));
    }

    private boolean step(double distance, double stride) {
        traveled += distance;
        if (traveled < stride) return false;
        traveled %= stride;
        return true;
    }
}
