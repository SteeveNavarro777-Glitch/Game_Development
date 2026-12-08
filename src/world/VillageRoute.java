import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.util.List;

/** A cached route between precise positions and the village's navigation grid. */
final class VillageRoute {
    record Spot(double x, double y) {
        static Spot center(Point point) {
            return new Spot((point.x + .5) * World.T, (point.y + .5) * World.T);
        }
        double distance(double fromX, double fromY) { return Math.hypot(x - fromX, y - fromY); }
    }

    private final int width, height;
    private Spot goal;
    private Spot direct, start;
    private List<Spot> path = List.of();
    private long version = -1;
    private int step;
    private double retry;

    VillageRoute(int width, int height) {
        this.width = width;
        this.height = height;
    }

    Spot next(World world, double x, double y, Spot destination, double dt) {
        retry -= dt;
        boolean changed = !destination.equals(goal) || version != world.navigationVersion();
        if (changed || (retry <= 0 && direct == null && path.isEmpty())) {
            goal = destination;
            version = world.navigationVersion();
            start = direct = null;
            path = List.of();
            step = 0;
            retry = .75;
            if (clear(world, x, y, goal, width, height)) {
                direct = goal;
            } else {
                Point from = access(world, x, y, width, height, null);
                Point to = access(world, goal.x, goal.y, width, height, null);
                if (from == null || to == null) return null;
                List<Point> route = Pathfinder.find(world, from.x, from.y, to.x, to.y);
                if (route.isEmpty() && !from.equals(to)) return null;
                start = Spot.center(from);
                path = route.stream().map(Spot::center).toList();
                direct = goal;
            }
        }
        if (start != null) {
            if (start.distance(x, y) > .1) return start;
            start = null;
        }
        while (step < path.size() && path.get(step).distance(x, y) <= .1) step++;
        return step < path.size() ? path.get(step) : direct;
    }

    void obstructed() {
        start = direct = null;
        path = List.of();
        retry = .45;
    }

    static Point access(World world, double x, double y, int width, int height, int[][] reachable) {
        Point best = null;
        double closest = Double.POSITIVE_INFINITY;
        int col = World.col(x), row = World.row(y);
        for (int r = row - 2; r <= row + 2; r++) {
            for (int c = col - 2; c <= col + 2; c++) {
                if (!world.walkable(c, r) || (reachable != null && reachable[r][c] < 0)) continue;
                Spot center = new Spot((c + .5) * World.T, (r + .5) * World.T);
                double distance = center.distance(x, y);
                if (distance < closest && clear(world, x, y, center, width, height)) {
                    closest = distance;
                    best = new Point(c, r);
                    if (closest < .1) return best;
                }
            }
        }
        return best;
    }

    static boolean clear(World world, double x, double y, Spot end, int width, int height) {
        int checks = Math.max(1, (int)Math.ceil(end.distance(x, y) / 4));
        Rectangle2D.Double feet = new Rectangle2D.Double(0, 0, width, height);
        for (int i = 0; i <= checks; i++) {
            double fraction = (double)i / checks;
            feet.x = x + (end.x - x) * fraction - width / 2.0;
            feet.y = y + (end.y - y) * fraction - height;
            if (world.blocked(feet)) return false;
        }
        return true;
    }
}
