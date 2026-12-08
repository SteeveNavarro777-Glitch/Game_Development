/* FILE PURPOSE: GEAR POSES | Align equipped gear with Agyu's original hands and silhouettes. */
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.IdentityHashMap;
import java.util.Map;

final class GearPoseArt {
    enum Animation { IDLE, WALK, RUN, HURT, GUARD }

    // [SECTION: DSA - ARRAYS] Grip, spear tip, spear butt and shield center, in original 64px coordinates.
    // Side movement art is authored facing right. The two guard poses have their own coordinates.
    private static final int[][] FRONT = {
        {48,44,49,15,47,63,23,44}, {46,44,46,15,44,63,23,44},
        {47,44,47,15,46,63,23,44}, {46,43,46,14,45,63,22,44},
        {46,43,46,14,44,63,22,44}, {47,43,47,14,45,63,22,44},
        {48,43,48,14,47,63,22,44}, {45,43,45,14,44,63,22,44}
    };
    private static final int[][] BACK = {
        {48,43,48,15,46,62,23,43}, {46,43,47,15,44,63,23,43},
        {46,43,47,15,45,63,23,43}, {46,43,46,15,44,63,23,43},
        {46,43,47,15,45,63,23,43}, {45,43,47,16,43,63,22,43},
        {47,43,48,15,46,62,22,43}, {44,43,45,15,43,62,23,43}
    };
    private static final int[][] PROFILE_IDLE = {
        {45,42,46,12,44,62,23,43}, {47,43,48,13,45,62,22,43},
        {46,43,47,15,44,63,23,44}, {46,44,48,16,45,62,23,45},
        {46,44,47,15,44,62,22,44}, {45,44,47,16,43,63,23,45},
        {46,44,48,16,44,63,23,45}, {45,44,47,16,43,62,22,46}
    };
    private static final int[][] PROFILE_WALK = {
        {47,42,49,14,46,62,24,44}, {48,43,50,15,45,63,23,44},
        {46,43,48,15,45,62,23,44}, {45,43,48,15,44,63,22,45},
        {46,43,47,15,43,62,23,44}, {45,43,47,16,43,63,22,45},
        {48,43,50,16,46,63,23,45}, {46,43,47,15,43,62,24,44}
    };
    private static final int[][] PROFILE_RUN = {
        {47,43,48,16,45,62,24,44}, {48,45,49,18,46,63,23,45},
        {47,44,49,18,45,63,22,44}, {48,44,50,17,47,63,23,44},
        {47,43,49,17,44,63,22,44}, {46,43,49,17,44,62,23,44},
        {48,44,50,17,46,63,25,45}, {46,44,48,17,44,62,23,44}
    };
    private static final int[][] HURT = {
        {47,45,48,20,46,63,24,47}, {45,46,47,21,45,63,23,47},
        {48,42,48,13,47,62,23,42}, {47,43,48,16,45,62,23,42},
        {48,46,49,20,47,63,24,47}, {45,46,47,22,44,63,24,47}
    };
    private static final int[][] GUARD = {
        {46,41,46,13,46,61,26,44},
        {47,42,47,13,47,62,22,42},
        {36,41,1,39,45,43,19,41},
        {28,41,63,39,19,43,47,41}
    };

    private static final int GEAR_TIERS = EquipmentLoadout.Level.values().length;
    private static final int SOURCE_X = HeldItemArt.FOOT_X - 32, SOURCE_Y = HeldItemArt.FOOT_Y - 63;
    private static final Map<BufferedImage, CarriedPose> CARRY_POSES = new IdentityHashMap<>();
    private static final Map<BufferedImage, BufferedImage[]> ATTACK_POSES = new IdentityHashMap<>();
    private static final BufferedImage[] SHIELD_EDGES = {null, shieldEdge(false), shieldEdge(true)};

    private record Mount(double gripX, double gripY, double angle, double reach, double tail,
            int shieldX, int shieldY, double shieldRadiusX, double shieldRadiusY,
            boolean mirrored, boolean forwardGuard, boolean edgeOn) {}
    private record CarriedPose(Mount mount, BufferedImage[][] variants) {}

    private GearPoseArt() {}

    static void clear() {
        CARRY_POSES.clear();
        ATTACK_POSES.clear();
    }

    // [BLOCK: GRIP REGISTRATION] Register each wrapped source frame once, including frames with a potion overlay.
    static BufferedImage register(BufferedImage sprite, Animation animation, Player.Dir dir, int phase) {
        boolean profile = dir == Player.Dir.LEFT || dir == Player.Dir.RIGHT;
        boolean guard = animation == Animation.GUARD;
        boolean mirror = dir == Player.Dir.LEFT && !guard;
        int[] points = switch (animation) {
            case GUARD -> GUARD[dir.ordinal()];
            case HURT -> HURT[(profile ? 4 : dir.ordinal() * 2) + phase];
            case IDLE, WALK, RUN -> switch (dir) {
                case DOWN -> FRONT[phase];
                case UP -> BACK[phase];
                case LEFT, RIGHT -> switch (animation) {
                    case WALK -> PROFILE_WALK[phase];
                    case RUN -> PROFILE_RUN[phase];
                    default -> PROFILE_IDLE[phase];
                };
            };
        };

        int handX = column(points[0], mirror), handY = points[1];
        int dx = column(points[2], mirror) - handX, dy = points[3] - handY;
        double reach = Math.hypot(dx, dy);
        double tail = ((handX - column(points[4], mirror)) * dx + (handY - points[5]) * dy) / reach;
        Mount mount = new Mount(handX + .5, handY + .5, Math.atan2(dy, dx), reach, tail,
                column(points[6], mirror), points[7], guard ? (profile ? 6.5 : 8) : 7.5, guard ? 10 : 9,
                dir == Player.Dir.LEFT, guard && profile, dir != Player.Dir.UP && !guard);
        CARRY_POSES.put(sprite, new CarriedPose(mount, new BufferedImage[GEAR_TIERS][GEAR_TIERS]));
        return sprite;
    }

    // [BLOCK: GEAR CACHE] Cache each combined tier image the first time its source pose is used.
    static BufferedImage carried(BufferedImage original, EquipmentLoadout.Level spear, EquipmentLoadout.Level shield) {
        if (spear == EquipmentLoadout.Level.BASIC && shield == EquipmentLoadout.Level.BASIC) return original;
        CarriedPose pose = CARRY_POSES.get(original);
        BufferedImage[] shields = pose.variants[spear.ordinal()];
        if (shields[shield.ordinal()] == null) shields[shield.ordinal()] = compose(original, pose.mount, spear, shield);
        return shields[shield.ordinal()];
    }

    // [BLOCK: WRIST OCCLUSION] Put the pole through the actual fist and restore its authored pixels over the shaft.
    private static BufferedImage compose(BufferedImage original, Mount mount,
            EquipmentLoadout.Level spear, EquipmentLoadout.Level shield) {
        BufferedImage image = copy(original);
        if (shield != EquipmentLoadout.Level.BASIC) {
            int x = SOURCE_X + mount.shieldX, y = SOURCE_Y + mount.shieldY;
            paintShield(image, x, y, mount.shieldRadiusX, mount.shieldRadiusY, shield, mount.forwardGuard);
            if (mount.edgeOn) drawShieldEdge(image, x, y, shield, mount.mirrored);
        }
        if (spear == EquipmentLoadout.Level.BASIC) return image;

        double ux = Math.cos(mount.angle), uy = Math.sin(mount.angle);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                double dx = x + .5 - mount.gripX, dy = y + .5 - mount.gripY;
                double along = dx * ux + dy * uy, across = Math.abs(dy * ux - dx * uy);
                double distanceToTip = mount.reach - along;
                if (distanceToTip < -3 || along < -mount.tail - 3 || Math.abs(along) < 3.5) continue;
                // The authored horizontal pose crosses the shield and torso. Keep their shared dark edges.
                if (mount.forwardGuard && along > 0 && (mount.mirrored ? x >= 12 : x <= 51)) continue;
                double width = distanceToTip < (mount.forwardGuard ? 12 : 19) ? 5.1 : 3.3;
                int pixel = image.getRGB(SOURCE_X + x, SOURCE_Y + y);
                if ((pixel >>> 24) < 100) width += 1.25;
                int red = (pixel >> 16) & 255, green = (pixel >> 8) & 255;
                boolean cloth = red >= 120 && green * 2 < red;
                if (across <= width && !cloth) image.setRGB(SOURCE_X + x, SOURCE_Y + y, 0);
            }
        }

        Graphics2D g = image.createGraphics();
        try {
            EquipmentArt.drawSpear(g, spear, SOURCE_X + mount.gripX, SOURCE_Y + mount.gripY,
                    mount.angle, mount.reach + 1, mount.tail + 1, mount.mirrored);
        } finally {
            g.dispose();
        }

        int gripX = (int) mount.gripX, gripY = (int) mount.gripY;
        for (int y = gripY - 4; y <= gripY + 4; y++) {
            for (int x = gripX - 4; x <= gripX + 4; x++) {
                double dx = x - gripX, dy = y - gripY;
                if (Math.abs(dx * ux + dy * uy) > 3.5 || Math.abs(dy * ux - dx * uy) > 4) continue;
                int pixel = original.getRGB(SOURCE_X + x, SOURCE_Y + y);
                if ((pixel >>> 24) >= 128) image.setRGB(SOURCE_X + x, SOURCE_Y + y, pixel);
            }
        }
        return image;
    }

    // [BLOCK: ATTACK ART] Keep the equipped shield on the authored combat body through every swing.
    static BufferedImage attackBody(BufferedImage original, Player.Dir dir, EquipmentLoadout.Level shield) {
        if (shield == EquipmentLoadout.Level.BASIC) return original;
        BufferedImage[] levels = ATTACK_POSES.computeIfAbsent(original, image -> new BufferedImage[GEAR_TIERS]);
        if (levels[shield.ordinal()] == null) {
            BufferedImage image = copy(original);
            int centerX = dir == Player.Dir.LEFT ? 43 : 20;
            // Deep lunges shift Agyu's back. The exposed wooden boss provides the center within that small region.
            int centerY = 42;
            double score = 0;
            for (int y = 35; y <= 48; y++) {
                for (int x = centerX - 7; x <= centerX + 7; x++) {
                    int pixel = original.getRGB(x, y), r = (pixel >> 16) & 255, green = (pixel >> 8) & 255, b = pixel & 255;
                    if ((pixel >>> 24) < 210 || r < 100 || r > 165 || r - green > 32 || green - b > 24) continue;
                    if (!shieldMaterial(original.getRGB(x - 2, y)) || !shieldMaterial(original.getRGB(x + 2, y))) continue;
                    double candidate = green - Math.abs(x - centerX) * 2 - Math.abs(y - 42) * 2;
                    if (candidate > score) {
                        score = candidate;
                        centerY = y;
                    }
                }
            }
            paintShield(image, centerX, centerY, 8, 9, shield, false);
            levels[shield.ordinal()] = image;
        }
        return levels[shield.ordinal()];
    }

    static int guardShieldX(Player.Dir dir) { return GUARD[dir.ordinal()][6] - 32; }
    static int guardShieldY(Player.Dir dir) { return GUARD[dir.ordinal()][7] - 63; }

    // [BLOCK: SHIELD FACE] Retain the silhouette, grip, rim shadows and exposed forearm from the source pose.
    private static void paintShield(BufferedImage image, int cx, int cy, double rx, double ry,
            EquipmentLoadout.Level level, boolean forwardGuard) {
        boolean gold = level == EquipmentLoadout.Level.LEGENDARY;
        for (int y = cy - (int) ry; y <= cy + (int) ry; y++) {
            for (int x = cx - (int) rx; x <= cx + (int) rx; x++) {
                if (forwardGuard && y >= 39 && y <= 41) continue;
                double nx = (x - cx) / rx, ny = (y - cy) / ry, distance = nx * nx + ny * ny;
                if (distance > 1.13) continue;
                int pixel = image.getRGB(x, y);
                if (!shieldMaterial(pixel)) continue;

                int luminance = (pixel >> 8) & 255;
                int color;
                if (distance > .68 || luminance < 43) {
                    color = luminance < 43 ? (gold ? 0x542E23 : 0x263849) : (gold ? 0xC99043 : 0x8399AE);
                } else if (Math.abs(Math.abs(nx) + Math.abs(ny) - .48) < .135) {
                    color = gold ? 0xF3C76A : 0xA7DBF0;
                } else if (Math.abs(nx) < .17 && Math.abs(ny) < .18) {
                    color = gold ? 0xFFDF86 : 0xD2F2F5;
                } else {
                    color = gold ? (luminance > 71 ? 0xA13B2B : 0x762924) : (luminance > 71 ? 0x38679D : 0x294C78);
                }
                image.setRGB(x, y, (pixel & 0xFF000000) | color);
            }
        }
    }

    // [BLOCK: FORESHORTENED SHIELD] Show the rim behind the arm where the supplied pose exposes only a sliver.
    private static void drawShieldEdge(BufferedImage image, int x, int y, EquipmentLoadout.Level level, boolean mirror) {
        BufferedImage edge = SHIELD_EDGES[level.ordinal()];
        for (int py = 0; py < edge.getHeight(); py++) {
            for (int px = 0; px < edge.getWidth(); px++) {
                int ix = x + (mirror ? 8 - px : px - 8), iy = y + py - 9;
                int pixel = edge.getRGB(px, py);
                if ((pixel >>> 24) != 0 && (image.getRGB(ix, iy) >>> 24) < 100) image.setRGB(ix, iy, pixel);
            }
        }
    }

    private static BufferedImage shieldEdge(boolean gold) {
        BufferedImage edge = new BufferedImage(12, 19, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = edge.createGraphics();
        try {
            g.setColor(new Color(0x241D1A));
            g.fillOval(0, 0, 12, 19);
            g.setColor(new Color(gold ? 0xA4492E : 0x375D86));
            g.fillOval(1, 1, 10, 17);
            g.setColor(new Color(gold ? 0xE7AE55 : 0xB4D7E5));
            g.drawLine(2, 5, 2, 13);
            g.drawLine(3, 3, 3, 5);
        } finally {
            g.dispose();
        }
        return edge;
    }

    private static boolean shieldMaterial(int pixel) {
        int r = (pixel >> 16) & 255, g = (pixel >> 8) & 255, b = pixel & 255;
        return (pixel >>> 24) > 0 && r >= 30 && r < 153 && r >= g && g * 2 >= r && b * 2 >= g;
    }

    private static int column(int x, boolean mirrored) { return mirrored ? 63 - x : x; }

    private static BufferedImage copy(BufferedImage source) {
        return new BufferedImage(source.getColorModel(), source.copyData(null), source.isAlphaPremultiplied(), null);
    }
}
