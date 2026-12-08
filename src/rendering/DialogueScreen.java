/* FILE PURPOSE: DIALOGUE UI | Portraits, typed dialogue, explicit choices and live quest rewards. */
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/** Read-only drawing and button geometry for the paused conversation. */
final class DialogueScreen {
    private static final Color INK = new Color(0x111C1B), SHADOW = new Color(0x0C1515);
    private static final Color EDGE = new Color(0xA07B4D), GOLD = new Color(0xECC589), CREAM = new Color(0xF7E9CE);
    private static final Color DIM = new Color(0xB6C6BB), READY = new Color(0xB6E99B);
    private static final Font BODY = new Font(Font.MONOSPACED, Font.BOLD, 12);
    private static final Font LABEL = new Font(Font.MONOSPACED, Font.BOLD, 10);
    private static final Font SMALL = new Font(Font.MONOSPACED, Font.PLAIN, 10);
    private static final int LEFT = 124, RIGHT = 467, BOTTOM = 345, TEXT_X = 136, BUTTON_Y = 315;
    private static final int QUEST_TOP = 198, TALK_TOP = 238;
    private static final int GAP = 6;
    private static final GradientPaint SHADE = new GradientPaint(0, 145, new Color(6, 16, 15, 0),
            0, GamePanel.VIEW_H, new Color(6, 14, 14, 214));

    private DialogueScreen() { }

    private static int panelTop(VillageDialogue dialogue) { return dialogue.quest() == null ? TALK_TOP : QUEST_TOP; }

    // [BLOCK: SHARED HIT GEOMETRY] Draw the same centered button row that the scaled mouse position selects.
    static Rectangle choiceBounds(int index, int count) {
        int rowWidth = RIGHT - TEXT_X - 11;
        int width = Math.min(152, (rowWidth - GAP * (count - 1)) / count);
        int start = TEXT_X + (rowWidth - width * count - GAP * (count - 1)) / 2;
        return new Rectangle(start + index * (width + GAP), BUTTON_Y, width, 21);
    }

    private static Rectangle closeBounds(VillageDialogue dialogue) {
        return new Rectangle(RIGHT - 43, panelTop(dialogue) - 15, 34, 18);
    }

    static VillageDialogue.Choice choiceAt(VillageDialogue dialogue, int x, int y) {
        if (closeBounds(dialogue).contains(x, y)) return VillageDialogue.Choice.LEAVE;
        int count = dialogue.choices().size();
        for (int i = 0; i < count; i++)
            if (choiceBounds(i, count).contains(x, y)) return dialogue.choices().get(i);
        return null;
    }

    static boolean textAt(VillageDialogue dialogue, int x, int y) {
        return x >= LEFT && x < RIGHT && y >= panelTop(dialogue) + 24 && y < BUTTON_Y;
    }

    static void draw(Graphics2D target, VillageDialogue dialogue, SideQuests tasks) {
        Graphics2D g = (Graphics2D) target.create();
        try {
            int top = panelTop(dialogue);
            g.setPaint(SHADE);
            g.fillRect(0, 145, GamePanel.VIEW_W, GamePanel.VIEW_H - 145);
            panel(g, LEFT, top, RIGHT - LEFT, BOTTOM - top, 7, INK, EDGE);
            g.setColor(GOLD);
            g.drawLine(LEFT + 12, top, RIGHT - 43, top);
            g.setColor(new Color(0x465248));
            g.drawLine(TEXT_X, BOTTOM - 4, RIGHT - 12, BOTTOM - 4);

            BufferedImage portrait = dialogue.speaker().portrait();
            if (portrait != null) g.drawImage(portrait, 68 - portrait.getWidth() / 2,
                    BOTTOM - portrait.getHeight(), null);
            nameplate(g, dialogue.speaker().name(), top);

            Rectangle close = closeBounds(dialogue);
            panel(g, close.x, close.y, close.width, close.height, 4, SHADOW, EDGE);
            centered(g, "Esc", close.x + close.width / 2, close.y + 12, SMALL, DIM);

            int remaining = dialogue.visibleCharacters(), textY = top + 27;
            g.setFont(BODY);
            g.setColor(CREAM);
            for (String line : dialogue.lines()) {
                int available = Math.min(remaining, line.length());
                if (available == 0) break;
                g.drawString(available == line.length() ? line : line.substring(0, available), TEXT_X, textY);
                textY += 14;
                remaining -= available;
            }
            if (dialogue.quest() != null) drawQuest(g, dialogue.quest(), tasks);
            for (int i = 0; i < dialogue.choices().size(); i++) {
                Rectangle r = choiceBounds(i, dialogue.choices().size());
                boolean selected = i == dialogue.selected();
                panel(g, r.x, r.y, r.width, r.height, 4, selected ? new Color(0x57452F) : SHADOW,
                        selected ? GOLD : EDGE);
                centered(g, dialogue.choices().get(i).label, r.x + r.width / 2, r.y + 14,
                        LABEL, selected ? CREAM : DIM);
            }
        } finally {
            g.dispose();
        }
    }

    private static void nameplate(Graphics2D g, String name, int top) {
        g.setFont(BODY);
        int width = Math.max(120, g.getFontMetrics().stringWidth(name) + 25);
        panel(g, LEFT + 4, top - 17, width, 23, 6, new Color(0x3B3124), GOLD);
        g.setColor(GOLD);
        g.drawString(name, LEFT + 16, top - 2);
    }

    private static void drawQuest(Graphics2D g, SideQuests.Task quest, SideQuests tasks) {
        SideQuests.Status status = tasks.status(quest);
        g.setColor(new Color(0x504A38));
        g.fillRect(TEXT_X, 257, RIGHT - TEXT_X - 11, 1);
        g.setFont(BODY);
        g.setColor(GOLD);
        g.drawString(quest.title, TEXT_X, 273);
        String badge = switch (status) {
            case OFFERED -> "OPTIONAL";
            case ACTIVE -> "ACCEPTED";
            case READY -> "READY TO TURN IN";
            case CLAIMED -> "COMPLETE";
        };
        g.setFont(LABEL);
        g.setColor(status == SideQuests.Status.READY || status == SideQuests.Status.CLAIMED ? READY : DIM);
        g.drawString(badge, RIGHT - 13 - g.getFontMetrics().stringWidth(badge), 273);
        g.setFont(SMALL);
        g.setColor(CREAM);
        g.drawString(tasks.summary(quest), TEXT_X, 287);
        g.setFont(LABEL);
        g.setColor(GOLD);
        g.drawString("REWARD", TEXT_X, 302);
        g.setColor(CREAM);
        g.drawString(quest.reward.label(), TEXT_X + 49, 302);
    }

    static void drawPrompt(Graphics2D g, Npc npc, int x, int y) {
        g.setFont(LABEL);
        String name = npc.name();
        int w = g.getFontMetrics().stringWidth(name) + 31;
        int left = Math.max(3, Math.min(GamePanel.VIEW_W - w - 3, x - w / 2));
        panel(g, left, y - 14, w, 16, 3, INK, EDGE);
        g.setColor(GOLD);
        g.drawString("[E]", left + 5, y - 3);
        g.setColor(CREAM);
        g.drawString(name, left + 26, y - 3);
    }

    static void drawQuestMark(Graphics2D g, int x, int y, boolean ready) {
        Polygon mark = new Polygon(new int[]{x, x + 7, x, x - 7}, new int[]{y - 8, y, y + 8, y}, 4);
        g.setColor(INK);
        g.fillPolygon(mark);
        g.setColor(ready ? READY : GOLD);
        g.drawPolygon(mark);
        centered(g, "!", x, y + 4, LABEL, ready ? READY : GOLD);
    }

    private static void panel(Graphics2D g, int x, int y, int w, int h, int cut, Color face, Color rim) {
        Polygon bounds = new Polygon(
                new int[]{x + cut, x + w - cut, x + w, x + w, x + w - cut, x + cut, x, x},
                new int[]{y, y, y + cut, y + h - cut, y + h, y + h, y + h - cut, y + cut}, 8);
        g.setColor(face);
        g.fillPolygon(bounds);
        g.setColor(rim);
        g.drawPolygon(bounds);
    }

    private static void centered(Graphics2D g, String text, int x, int y, Font font, Color color) {
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, x - g.getFontMetrics().stringWidth(text) / 2, y);
    }
}
