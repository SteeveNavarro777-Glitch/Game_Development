import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** A single settings panel shared by the title and pause menus. */
final class AudioOptions {
    enum Result { NONE, CLOSE, RETURN }

    private static final int MASTER = 0, MUSIC = 1, EFFECTS = 2, BACK = 3, CLOSE = 4;
    private static final int TRACK_X = 211, TRACK_W = 143;
    private static final int[] ROW_Y = {131, 179};
    private static final String[] LABELS = {"Master Volume", "Music Volume", "Sound Effects"};
    private static final Rectangle[] SLIDERS = {
        new Rectangle(TRACK_X - 9, ROW_Y[0] - 13, TRACK_W + 19, 28),
        new Rectangle(TRACK_X - 9, ROW_Y[1] - 13, TRACK_W + 19, 28)
    };
    private static final Rectangle TOGGLE = new Rectangle(263, 209, 90, 28);
    private static final Rectangle RETURN = new Rectangle(150, 275, 180, 33);
    private static final Rectangle EXIT = new Rectangle(386, 53, 25, 25);
    private static final Color GOLD = new Color(0xFFCF79), CREAM = new Color(0xFFF0D1);
    private static final Color FAINT = new Color(0xD1AE82);
    private static final Font HEADER = new Font(Font.SERIF, Font.BOLD, 29);
    private static final Font LABEL = new Font(Font.SERIF, Font.BOLD, 15);
    private static final Font VALUE = new Font(Font.MONOSPACED, Font.BOLD, 12);
    private static final Font SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 10);
    private static final BufferedImage BACKBOARD = board();
    private final AudioSettings settings;
    private final int[] previous = {100, 100};
    private int selected, hovered = -1, dragging = -1;

    AudioOptions(AudioSettings settings) { this.settings = settings; }

    void open() {
        selected = MASTER;
        hovered = dragging = -1;
    }

    void close() {
        dragging = -1;
        settings.save();
    }

    boolean hover(int x, int y) {
        hovered = target(x, y);
        return hovered >= 0;
    }

    boolean beginDrag(int x, int y) {
        int target = target(x, y);
        if (target != MASTER && target != MUSIC) return false;
        selected = dragging = target;
        dragTo(x);
        return true;
    }

    boolean dragTo(int x) {
        if (dragging < 0) return false;
        set(dragging, Math.round((x - TRACK_X) * 100f / TRACK_W));
        return true;
    }

    void endDrag() { dragging = -1; }

    Result click(int x, int y) {
        if (beginDrag(x, y)) {
            endDrag();
            return Result.NONE;
        }
        int target = target(x, y);
        if (target == CLOSE) return Result.CLOSE;
        if (target == BACK) return Result.RETURN;
        if (target == EFFECTS) {
            selected = EFFECTS;
            settings.toggleEffects();
        }
        return Result.NONE;
    }

    Result update(KeyHandler.Input input) {
        if (input.pressed(KeyHandler.PAUSE)) return Result.CLOSE;
        if (input.pressed(KeyHandler.MENU_UP | KeyHandler.MENU_DOWN)) {
            selected = Math.floorMod(selected + (input.pressed(KeyHandler.MENU_UP) ? -1 : 1), 4);
            hovered = -1;
        }
        if (selected == MASTER || selected == MUSIC) {
            if (input.pressed(KeyHandler.MENU_LEFT)) set(selected, value(selected) - 5);
            if (input.pressed(KeyHandler.MENU_RIGHT)) set(selected, value(selected) + 5);
        }
        if (!input.pressed(KeyHandler.START)) return Result.NONE;
        if (selected == BACK) return Result.RETURN;
        if (selected == EFFECTS) settings.toggleEffects();
        else set(selected, value(selected) == 0 ? previous[selected] : 0);
        return Result.NONE;
    }

    private int value(int index) { return index == MASTER ? settings.master() : settings.music(); }

    private void set(int index, int value) {
        int old = value(index);
        if (old > 0 && value <= 0) previous[index] = old;
        if (index == MASTER) settings.setMaster(value);
        else settings.setMusic(value);
    }

    private static int target(int x, int y) {
        for (int i = 0; i < SLIDERS.length; i++) if (SLIDERS[i].contains(x, y)) return i;
        if (TOGGLE.contains(x, y)) return EFFECTS;
        if (RETURN.contains(x, y)) return BACK;
        if (EXIT.contains(x, y)) return CLOSE;
        return -1;
    }

    void draw(Graphics2D target, boolean paused) {
        Graphics2D g = (Graphics2D) target.create();
        try {
            hints(g);
            g.drawImage(BACKBOARD, 0, 0, null);
            for (int i = 0; i < ROW_Y.length; i++) drawSlider(g, i);
            text(g, LABELS[EFFECTS], 87, 229, LABEL, CREAM);
            button(g, TOGGLE, settings.effects() ? "ON" : "OFF", selected == EFFECTS || hovered == EFFECTS);
            button(g, RETURN, paused ? "Back to Game" : "Back to Menu", selected == BACK || hovered == BACK);
            frame(g, EXIT, 5, hovered == CLOSE ? 0xB75239 : 0x7F382A, 0x51231E, 0xE6AE66);
            centered(g, "×", EXIT.x + EXIT.width / 2, EXIT.y + 18, LABEL, CREAM);
            centered(g, "↑ ↓ Select     ← → Adjust     Esc Back", 240, 330, SMALL, CREAM);
        } finally {
            g.dispose();
        }
    }

    private void drawSlider(Graphics2D g, int index) {
        int y = ROW_Y[index];
        boolean focus = selected == index || hovered == index || dragging == index;
        text(g, LABELS[index], 87, y + 5, LABEL, focus ? GOLD : CREAM);
        Rectangle groove = new Rectangle(TRACK_X - 2, y - 5, TRACK_W + 4, 10);
        frame(g, groove, 3, 0x211513, 0x39261F, focus ? 0xDFAA63 : 0x876045);
        int travel = Math.round(TRACK_W * value(index) / 100f);
        g.setPaint(new GradientPaint(0, y - 3, new Color(0xE8AC5A), 0, y + 4, new Color(0x9E562F)));
        g.fillRect(TRACK_X, y - 3, travel, 7);
        Rectangle thumb = new Rectangle(TRACK_X + travel - 6, y - 10, 12, 20);
        frame(g, thumb, 3, focus ? 0xFFD99A : 0xCD9960, 0x845034, 0x4D281C);
        g.setColor(new Color(0x774832));
        g.drawLine(thumb.x + 4, y - 4, thumb.x + 4, y + 4);
        g.drawLine(thumb.x + 7, y - 4, thumb.x + 7, y + 4);
        centered(g, value(index) + "%", 381, y + 4, VALUE, focus ? GOLD : CREAM);
        centered(g, "0", TRACK_X, y + 21, SMALL, FAINT);
        centered(g, "100", TRACK_X + TRACK_W, y + 21, SMALL, FAINT);
    }

    private static BufferedImage board() {
        BufferedImage image = new BufferedImage(GamePanel.VIEW_W, GamePanel.VIEW_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            hints(g);
            frame(g, new Rectangle(54, 69, 372, 192), 11, 0x281917, 0x1A1212, 0x241617);
            frame(g, new Rectangle(63, 62, 354, 191), 8, 0x946043, 0x62412D, 0xD09959);
            frame(g, new Rectangle(75, 87, 330, 153), 5, 0x4B3226, 0x302019, 0x50321F);
            for (int i = 0; i < 3; i++) {
                int y = 108 + 48 * i;
                g.setPaint(new GradientPaint(0, y, new Color(0x563929), 0, y + 44, new Color(0x3C2A23)));
                g.fillRect(78, y, 322, 43);
                g.setColor(new Color(0x301F19));
                g.drawLine(80, y + 43, 399, y + 43);
                g.setColor(new Color(0x694531));
                g.drawLine(80, y + 44, 399, y + 44);
            }
            frame(g, new Rectangle(52, 44, 376, 55), 9, 0xC28A54, 0x714328, 0xE4AF70);
            frame(g, new Rectangle(62, 50, 356, 42), 7, 0x845434, 0x563727, 0xD09655);
            frame(g, new Rectangle(59, 241, 362, 15), 6, 0xBF864D, 0x6C432F, 0xE0A668);
            g.setColor(new Color(0x99613C));
            g.drawPolygon(new int[]{70, 126, 164, 211}, new int[]{62, 66, 63, 65}, 4);
            g.drawPolygon(new int[]{267, 311, 350, 378}, new int[]{81, 78, 79, 77}, 4);
            g.setColor(new Color(0xE0AB68));
            g.drawLine(68, 47, 410, 47);
            g.drawLine(71, 244, 412, 244);
            peg(g, 69, 76); peg(g, 73, 249); peg(g, 407, 249);
            centered(g, "SETTINGS", 240, 82, HEADER, GOLD);
        } finally {
            g.dispose();
        }
        return image;
    }

    private static void peg(Graphics2D g, int x, int y) {
        g.setColor(new Color(0x39251D));
        g.fillOval(x - 3, y - 3, 7, 7);
        g.setColor(new Color(0xCA9963));
        g.fillRect(x - 1, y - 1, 3, 3);
    }

    private static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private static void button(Graphics2D g, Rectangle bounds, String label, boolean focus) {
        frame(g, bounds, 6, focus ? 0xAB7548 : 0x795032, 0x473021, focus ? 0xFFD88D : 0xBD8851);
        centered(g, label, (int) bounds.getCenterX(), bounds.y + bounds.height / 2 + 5, LABEL, focus ? GOLD : CREAM);
    }

    private static void frame(Graphics2D g, Rectangle r, int c, int top, int bottom, int edge) {
        int x = r.x, y = r.y, rgt = r.x + r.width, b = r.y + r.height;
        Polygon shape = new Polygon(new int[]{x+c,rgt-c,rgt,rgt,rgt-c,x+c,x,x},
                new int[]{y,y,y+c,b-c,b,b,b-c,y+c}, 8);
        g.setPaint(new GradientPaint(0, y, new Color(top), 0, b, new Color(bottom)));
        g.fillPolygon(shape);
        g.setColor(new Color(edge));
        g.drawPolygon(shape);
    }

    private static void centered(Graphics2D g, String value, int x, int y, Font font, Color color) {
        g.setFont(font);
        text(g, value, x - g.getFontMetrics().stringWidth(value) / 2, y, font, color);
    }

    private static void text(Graphics2D g, String value, int x, int y, Font font, Color color) {
        g.setFont(font);
        g.setColor(new Color(0x281818));
        g.drawString(value, x + 1, y + 1);
        g.setColor(color);
        g.drawString(value, x, y);
    }
}
