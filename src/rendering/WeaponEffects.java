/* FILE PURPOSE: WEAPON EFFECTS | Pixel lightning and fire for the equipped spear and shield tiers. */
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

final class WeaponEffects {
    static final int TRAIL_POINTS = 14;
    static final Color LIGHTNING = new Color(0x73E7FF);
    static final Color FIRE = new Color(0xFF7B27);
    private static final Color COBALT = new Color(0x243E9F);
    private static final Color ELECTRIC = new Color(0x458CFF);
    private static final Color WHITE_BLUE = new Color(0xE2FBFF);
    private static final Color CRIMSON = new Color(0x9C1E22);
    private static final Color ORANGE = new Color(0xEF451C);
    private static final Color GOLD = new Color(0xFFD45B);
    private static final Color FIRE_CORE = new Color(0xFFF2BE);

    // [SECTION: DSA - ARRAYS] Cache the flame cycle and native-pixel stroke widths for all weapon effects.
    private static final BasicStroke[] STROKES = new BasicStroke[13];
    private static final BufferedImage[] FLAMES = new BufferedImage[8];
    static {
        for (int i = 1; i < STROKES.length; i++)
            STROKES[i] = new BasicStroke(i, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (int i = 0; i < FLAMES.length; i++) FLAMES[i] = flameFrame(i);
    }

    private WeaponEffects() {}

    // [BLOCK: CHARGE EFFECTS] Small sparks or flames follow the equipped gear.
    static void charge(Graphics2D target, EquipmentLoadout.Level level, int x, int y,
            double angle, double time, double strength) {
        Graphics2D g = layer(target, .20 + strength * .62);
        try {
            int beat = (int) (time * 27);
            int size = 4 + (int) (strength * 8);
            if (level == EquipmentLoadout.Level.RARE) {
                int dx = (int) Math.round(Math.cos(angle) * size);
                int dy = (int) Math.round(Math.sin(angle) * size);
                bolt(g, x - dx, y - dy, x, y, beat, 3, false);
                bolt(g, x, y, x - dy, y + dx, beat + 5, 3, false);
                glint(g, x, y, 2);
            } else {
                flame(g, x, y + 3, size + 4, beat);
                g.setColor(GOLD);
                g.fillRect(x + 3, y - size - 1, 1, 2);
            }
        } finally {
            g.dispose();
        }
    }

    // [BLOCK: WEAPON PATH] Reuse points sampled from the attack's actual blade trajectory.
    static void trail(Graphics2D target, EquipmentLoadout.Level level, int[] x, int[] y,
            double angle, double time, double fade, boolean thrust, boolean finisher) {
        if (fade <= 0) return;
        Graphics2D g = layer(target, fade);
        try {
            int beat = (int) (time * 30), tip = TRAIL_POINTS - 1;
            if (level == EquipmentLoadout.Level.RARE) {
                lightningTrail(g, x, y, beat, thrust, finisher);
            } else {
                fireTrail(g, x, y, beat, thrust, finisher);
            }
            Graphics2D head = (Graphics2D) g.create();
            try {
                head.translate(x[tip], y[tip]);
                head.rotate(angle);
                if (thrust) {
                    // Two short bolts converge at the spear point.
                    int length = finisher ? 31 : 24;
                    if (level == EquipmentLoadout.Level.RARE) {
                        bolt(head, -length, -5, 1, -2, beat + 2, 3, true);
                        bolt(head, -length + 5, 6, 1, 1, beat + 7, 3, false);
                    } else {
                        comet(head, length + 5, beat);
                    }
                }
                if (level == EquipmentLoadout.Level.RARE) glint(head, 0, 0, finisher ? 4 : 3);
            } finally {
                head.dispose();
            }
            if (level == EquipmentLoadout.Level.LEGENDARY && !thrust)
                flame(g, x[tip], y[tip] + 4, finisher ? 23 : 17, beat);
        } finally {
            g.dispose();
        }
    }

    private static void lightningTrail(Graphics2D g, int[] x, int[] y, int beat, boolean thrust, boolean finisher) {
        Path2D path = new Path2D.Double();
        path.moveTo(x[0], y[0]);
        int tip = TRAIL_POINTS - 1;
        for (int i = 1; i < tip; i++) {
            int dx = x[i + 1] - x[i - 1], dy = y[i + 1] - y[i - 1];
            double length = Math.max(1, Math.hypot(dx, dy));
            int bend = jitter(beat + 3, i, thrust ? 3 : 5);
            int jointX = x[i] - (int) Math.round(dy * bend / length);
            int jointY = y[i] + (int) Math.round(dx * bend / length);
            path.lineTo(jointX, jointY);
            if (length < 2 || i % 3 != 1 || i < 4) continue;
            int fork = (finisher ? 14 : 9) + jitter(beat, i, 3);
            if (i % 2 == 0) fork = -fork;
            int bx = jointX + (int) Math.round((dx * 4 - dy * fork) / length);
            int by = jointY + (int) Math.round((dy * 4 + dx * fork) / length);
            bolt(g, jointX, jointY, bx, by, beat + i, 2, false);
            g.setColor(LIGHTNING);
            g.fillRect(bx + jitter(beat, i + 3, 4), by - 2, 2, 1);
        }
        path.lineTo(x[tip], y[tip]);
        trace(g, path, finisher ? 6 : 4);
    }

    private static void fireTrail(Graphics2D g, int[] x, int[] y, int beat, boolean thrust, boolean finisher) {
        int width = finisher ? 12 : thrust ? 7 : 10;
        for (int layer = 0; layer < 3; layer++) {
            g.setColor(layer == 0 ? CRIMSON : layer == 1 ? ORANGE : GOLD);
            for (int i = 1; i < TRAIL_POINTS; i++) {
                int taper = (width - layer * 3) * (i + 3) / (TRAIL_POINTS + 2);
                if (layer == 0 && i < TRAIL_POINTS - 1) taper += jitter(beat / 2, i, 1);
                g.setStroke(STROKES[Math.max(1, taper)]);
                g.drawLine(x[i - 1], y[i - 1], x[i], y[i]);
            }
        }
        for (int i = 3; i < TRAIL_POINTS - 1; i += 3) {
            int size = (thrust ? 4 : 8) + i / 2 + (finisher ? 4 : 0);
            flame(g, x[i], y[i] + 2, size, beat + i);
            g.setColor(i % 2 == 0 ? GOLD : FIRE);
            g.fillRect(x[i] + jitter(beat / 2, i, 5), y[i] - size, 2, 2);
        }
    }

    private static void comet(Graphics2D g, int length, int beat) {
        int tail = -length + jitter(beat, 1, 3);
        g.setColor(CRIMSON);
        g.fillPolygon(new int[]{tail, -20, -12, -5, 4, 1, -8, -18},
                new int[]{2, -4, -5, -8, 0, 5, 7, 6}, 8);
        g.setColor(ORANGE);
        g.fillPolygon(new int[]{tail + 5, -14, -5, 2, -1, -9},
                new int[]{1, -3, -6, 0, 4, 5}, 6);
        g.setColor(GOLD);
        g.fillPolygon(new int[]{tail + 11, -9, -3, 2, -4, -9},
                new int[]{1, -2, -4, 0, 3, 3}, 6);
        g.setColor(FIRE_CORE);
        g.fillRect(-7, -1, 7, 2);
        g.setColor(FIRE);
        g.fillRect(tail - 5, -1, 3, 2);
        g.fillRect(tail + 6, 7, 2, 1);
    }

    // [BLOCK: HELD SHIELD FX] Keep a small flicker on the front rim while Agyu braces.
    static void heldShield(Graphics2D g, EquipmentLoadout.Level level, int x, int y, Player.Dir dir, double time) {
        double angle = facingAngle(dir);
        int rimX = x + (int) Math.round(Math.cos(angle) * 9);
        int rimY = y + (int) Math.round(Math.sin(angle) * 7);
        charge(g, level, rimX, rimY, angle, time, .24 + .10 * Math.sin(time * 15));
    }

    // [BLOCK: DIRECTIONAL SHIELD FX] Open an elemental arc toward the attack while keeping the shield face visible.
    static void shield(Graphics2D target, EquipmentLoadout.Level level, int x, int y, Player.Dir dir,
            double progress, double power) {
        double fade = Math.max(0, 1 - progress);
        if (fade == 0) return;
        Graphics2D g = layer(target, .88 * fade);
        try {
            double facing = facingAngle(dir);
            double radius = (12 + 11 * progress) * power;
            int beat = (int) (progress * 18);
            int lastX = x, lastY = y;
            for (int i = 0; i <= 7; i++) {
                double angle = facing - 1.38 + i * 2.76 / 7;
                int px = x + (int) Math.round(Math.cos(angle) * radius);
                int py = y + (int) Math.round(Math.sin(angle) * radius);
                if (i > 0 && level == EquipmentLoadout.Level.RARE) {
                    bolt(g, lastX, lastY, px, py, beat + i, 2, true);
                    if (i % 2 == 1) {
                        int bx = px + (int) Math.round(Math.cos(angle) * (6 + 4 * power));
                        int by = py + (int) Math.round(Math.sin(angle) * (6 + 4 * power));
                        bolt(g, px, py, bx, by, beat + i + 3, 2, false);
                    }
                } else if (i > 0) {
                    g.setStroke(STROKES[5]); g.setColor(CRIMSON);
                    g.drawLine(lastX, lastY, px, py);
                    g.setStroke(STROKES[2]); g.setColor(GOLD);
                    g.drawLine(lastX, lastY, px, py);
                    flame(g, px, py + 2, (int) Math.round(13 * power), beat + i * 2);
                }
                lastX = px; lastY = py;
            }
        } finally {
            g.dispose();
        }
    }

    private static double facingAngle(Player.Dir dir) {
        return switch (dir) {
            case RIGHT -> 0;
            case DOWN -> Math.PI / 2;
            case LEFT -> Math.PI;
            case UP -> -Math.PI / 2;
        };
    }

    // [BLOCK: CONTACT FX] World-space lightning forks or rising embers last briefly at a confirmed hit.
    static void impact(Graphics2D g, EquipmentLoadout.Level level, int x, int y, double progress, boolean heavy) {
        int beat = (int) (progress * 12);
        int spread = (heavy ? 19 : 12) + (int) Math.round(progress * 12);
        if (level == EquipmentLoadout.Level.RARE) {
            int branches = heavy ? 7 : 4;
            for (int i = 0; i < branches; i++) {
                double angle = i * Math.PI * 2 / branches + .27;
                int px = x + (int) Math.round(Math.cos(angle) * spread);
                int py = y + (int) Math.round(Math.sin(angle) * spread);
                bolt(g, x, y, px, py, beat + i, 4, true);
            }
            if (heavy && progress < .65) bolt(g, x + 9, y - 46, x, y, beat + 17, 7, true);
            if (progress < .42) glint(g, x, y, 4);
        } else {
            int tongues = heavy ? 5 : 3;
            for (int i = 0; i < tongues; i++) {
                double side = i / (double) (tongues - 1) * 2 - 1;
                int px = x + (int) Math.round(side * spread), py = y + (int) Math.round(Math.abs(side) * 5);
                int height = Math.max(3, (int) ((heavy ? 23 : 16) * (1 - progress * .65) - 5 * Math.abs(side)));
                flame(g, px, py + 3, height, beat + i * 3);
                g.setColor(i % 2 == 0 ? GOLD : FIRE);
                g.fillRect(px + jitter(beat, i, 4), py - height - (int) (progress * 20), 2, 2);
            }
        }
    }

    // [BLOCK: PARTICLE EMISSION] Use the shared particle cap for loose sparks and embers.
    static void sparks(EquipmentLoadout.Level level, double x, double y, boolean heavy) {
        if (level == EquipmentLoadout.Level.RARE) {
            Fx.burst(x, y, LIGHTNING.getRGB(), heavy ? 7 : 3, 58, .19, 14, 1);
            Fx.burst(x, y, WHITE_BLUE.getRGB(), 2, 81, .13, 8, 2);
        } else {
            Fx.burst(x, y, FIRE.getRGB(), heavy ? 9 : 4, 54, .46, -64, 2);
            Fx.burst(x, y, GOLD.getRGB(), heavy ? 4 : 2, 38, .32, -72, 1);
        }
    }

    private static void bolt(Graphics2D g, int x, int y, int tx, int ty, int beat, int bend, boolean bright) {
        double dx = tx - x, dy = ty - y, length = Math.hypot(dx, dy);
        if (length < 2) return;
        Path2D path = new Path2D.Double();
        path.moveTo(x, y);
        for (int i = 1; i <= 3; i++) {
            double fraction = i * .25;
            int wave = (i % 2 == 0 ? -bend : bend) + jitter(beat, i, 2);
            path.lineTo(Math.round(x + dx * fraction - dy / length * wave),
                    Math.round(y + dy * fraction + dx / length * wave));
        }
        path.lineTo(tx, ty);
        trace(g, path, bright ? 4 : 2);
    }

    private static void trace(Graphics2D g, Path2D path, int width) {
        g.setColor(COBALT); g.setStroke(STROKES[width]); g.draw(path);
        g.setColor(width < 4 ? LIGHTNING : ELECTRIC); g.setStroke(STROKES[Math.max(1, width - 2)]); g.draw(path);
        if (width < 4) return;
        g.setColor(WHITE_BLUE); g.setStroke(STROKES[1]); g.draw(path);
    }

    private static void glint(Graphics2D g, int x, int y, int r) {
        g.setColor(ELECTRIC);
        g.fillRect(x - r, y - 1, r * 2 + 1, 3);
        g.fillRect(x - 1, y - r, 3, r * 2 + 1);
        g.setColor(WHITE_BLUE);
        g.fillRect(x - 2, y, 5, 1);
        g.fillRect(x, y - 2, 1, 5);
    }

    private static Graphics2D layer(Graphics2D target, double alpha) {
        Graphics2D g = (Graphics2D) target.create();
        if (g.getComposite() instanceof AlphaComposite incoming) alpha *= incoming.getAlpha();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) alpha));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        return g;
    }

    private static int jitter(int beat, int branch, int amplitude) {
        return Math.floorMod((beat * 149 + branch * 251) ^ (branch * beat * 17), amplitude * 2 + 1) - amplitude;
    }

    private static void flame(Graphics2D g, int x, int y, int height, int beat) {
        BufferedImage frame = FLAMES[Math.floorMod(beat, FLAMES.length)];
        int width = Math.max(2, (height * frame.getWidth() + 7) / frame.getHeight());
        g.drawImage(frame, x - width / 2, y - height, width, height, null);
    }

    // [BLOCK: ORIGINAL PIXEL SPRITES] Animate stepped silhouettes with a hot center and dark red edges.
    private static BufferedImage flameFrame(int phase) {
        int sway = (int) Math.round(2 * Math.sin(phase * Math.PI / 4));
        int flicker = phase % 3;
        BufferedImage frame = new BufferedImage(15, 21, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = frame.createGraphics();
        try {
            g.setColor(CRIMSON);
            g.fillPolygon(new int[]{1, 0, 2, 4, 5, 5 + sway, 8 + sway, 7, 11, 11, 14, 14, 11, 4},
                    new int[]{17, 13, 15, 8, 10, 1 + flicker, 6, 11, 7 + flicker, 13, 11, 17, 20, 20}, 14);
            g.setColor(ORANGE);
            g.fillPolygon(new int[]{2, 3, 5, 6 + sway, 8, 10, 10, 12, 12, 10, 5},
                    new int[]{17, 14, 15, 5 + flicker, 12, 10 + flicker, 16, 14, 17, 19, 19}, 11);
            g.setColor(FIRE);
            g.fillPolygon(new int[]{4, 5, 7 + sway, 7, 9, 11, 10, 5},
                    new int[]{17, 14, 9 + flicker, 15, 13, 16, 18, 19}, 8);
            g.setColor(GOLD);
            g.fillPolygon(new int[]{5, 6, 7 + sway, 8, 9, 10, 8, 6},
                    new int[]{17, 15, 12 + flicker, 16, 14, 17, 19, 19}, 8);
            g.setColor(FIRE_CORE);
            g.fillRect(7, 16, 2, 2);
            g.setColor(FIRE);
            g.fillRect(11 + phase % 2, 3 + flicker, 1, 2);
        } finally {
            g.dispose();
        }
        return frame;
    }
}
