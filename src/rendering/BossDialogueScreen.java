import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Draws the encounter conversation above a frozen view of the clearing. */
final class BossDialogueScreen {
    enum Action { ADVANCE, SKIP }

    private static final Color INK = new Color(0x11191E), CREAM = new Color(0xF8EBD3);
    private static final Font NAME = new Font(Font.MONOSPACED, Font.BOLD, 14);
    private static final Font BODY = new Font(Font.MONOSPACED, Font.PLAIN, 13);
    private static final Font KEY = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Rectangle SKIP = new Rectangle(151, 316, 82, 21);
    private static final Rectangle NEXT = new Rectangle(277, 316, 168, 21);

    private BossDialogueScreen() {}

    static Action actionAt(int x, int y) {
        if (NEXT.contains(x, y)) return Action.ADVANCE;
        if (SKIP.contains(x, y)) return Action.SKIP;
        return null;
    }

    static void draw(Graphics2D target, BossDialogue dialogue) {
        BossDialogue.Scene scene = dialogue.current();
        BossDialogue.Line line = dialogue.line();
        Color accent = new Color(scene.boss().accent());
        Graphics2D g = (Graphics2D) target.create();
        try {
            g.setPaint(new GradientPaint(0, 177, new Color(8, 15, 20, 0),
                    0, GamePanel.VIEW_H, new Color(8, 15, 20, 226)));
            g.fillRect(0, 177, GamePanel.VIEW_W, GamePanel.VIEW_H - 177);
            g.setColor(INK);
            g.fillRect(22, 230, 436, 117);
            g.setColor(accent);
            g.drawRect(22, 230, 436, 117);
            g.fillRect(144, 254, 301, 1);
            drawPortrait(g, scene, line.agyu(), accent);
            g.setFont(NAME);
            g.setColor(line.agyu() ? CREAM : accent);
            g.drawString(line.agyu() ? "AGYU" : scene.boss().bossName(), 151, 249);
            g.setFont(BODY);
            g.setColor(CREAM);
            drawText(g, line.text());
            g.setFont(KEY);
            button(g, SKIP, "Esc  Skip", new Color(0xA9B6B4));
            String prompt = !dialogue.lastLine() ? "Next" : switch (scene.moment()) {
                case BEFORE -> "Fight";
                case HALFWAY -> "Resume fight";
                case AFTER -> "Continue";
            };
            button(g, NEXT, "E / Enter  " + prompt, accent);
        } finally {
            g.dispose();
        }
    }

    private static void drawPortrait(Graphics2D g, BossDialogue.Scene scene, boolean agyu, Color accent) {
        int size = 96, x = 34, y = 240;
        g.setColor(new Color(0x293139));
        g.fillRect(x, y, size, size);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if (agyu) {
            BufferedImage image = Assets.idle[0][0];
            int center = image.getWidth() / 2, width = Math.min(30, image.getWidth());
            int top = Math.max(0, image.getHeight() - 54);
            int height = Math.min(width, image.getHeight() - top);
            g.drawImage(image, x, y, x + size, y + size, center - width / 2, top,
                    center - width / 2 + width, top + height, null);
        } else {
            BossArt.Sheet sheet = scene.boss().spriteSheet();
            if (sheet == BossArt.Sheet.BURNING && scene.moment() != BossDialogue.Moment.HALFWAY) {
                sheet = BossArt.Sheet.FIGHTER;
            }
            BufferedImage image = BossArt.sequence(sheet, BossArt.Anim.IDLE).frame(0);
            Rectangle crop = switch (sheet) {
                case TANK -> new Rectangle(81, 49, 52, 52);
                case MAGE -> new Rectangle(71, 36, 52, 52);
                default -> new Rectangle(69, 36, 58, 58);
            };
            g.drawImage(image, x, y, x + size, y + size, crop.x, crop.y,
                    crop.x + crop.width, crop.y + crop.height, null);
        }
        g.setColor(accent);
        g.drawRect(x, y, size, size);
    }

    private static void drawText(Graphics2D g, String text) {
        FontMetrics metrics = g.getFontMetrics();
        int baseline = 272;
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (metrics.stringWidth(next) > 294) {
                g.drawString(line, 151, baseline);
                baseline += 15;
                line = word;
            } else line = next;
        }
        g.drawString(line, 151, baseline);
    }

    private static void button(Graphics2D g, Rectangle bounds, String label, Color color) {
        g.setColor(new Color(0x23313B));
        g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        g.setColor(color);
        g.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
        g.drawString(label, bounds.x + (bounds.width - g.getFontMetrics().stringWidth(label)) / 2, bounds.y + 14);
    }
}
