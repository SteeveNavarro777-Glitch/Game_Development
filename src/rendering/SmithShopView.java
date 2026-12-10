import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Draws the storefront and keeps the pointer targets aligned with its controls. */
final class SmithShopView {
    private static final Color GOLD = new Color(0xF5C579);
    private static final Color IVORY = new Color(0xFFF0D5);
    private static final Color MUTED = new Color(0xC4ACA0);
    private static final Color RARE = new Color(0x9CD9FA);
    private static final Color LEGENDARY = new Color(0xFFB273);
    private static final Font TITLE = new Font(Font.SERIF, Font.BOLD, 23);
    private static final Font GEAR = new Font(Font.SERIF, Font.BOLD, 16);
    private static final Font LABEL = new Font(Font.SANS_SERIF, Font.BOLD, 10);
    private static final Font DETAIL = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
    private static final Font BALANCE = new Font(Font.MONOSPACED, Font.BOLD, 12);
    private static final Rectangle CLOSE = new Rectangle(438, 19, 22, 22);
    private static final Rectangle[] CARDS = {
        new Rectangle(51, 110, 183, 81), new Rectangle(246, 110, 183, 81),
        new Rectangle(51, 200, 183, 81), new Rectangle(246, 200, 183, 81)
    };
    private static final Rectangle[] BUTTONS = new Rectangle[CARDS.length];

    static {
        for (int i = 0; i < CARDS.length; i++) {
            Rectangle card = CARDS[i];
            BUTTONS[i] = new Rectangle(card.x + 77, card.y + 50, 95, 22);
        }
    }

    private static final BufferedImage STALL = storefront();

    private SmithShopView() {}

    static int cardAt(Point point) {
        for (int i = 0; i < CARDS.length; i++) if (CARDS[i].contains(point)) return i;
        return -1;
    }

    static boolean buttonAt(int index, Point point) { return BUTTONS[index].contains(point); }
    static boolean closeAt(Point point) { return CLOSE.contains(point); }

    static void draw(Graphics2D target, SmithShop shop, Player player, int hovered,
                     boolean hoveringBuy, boolean hoveringClose) {
        Graphics2D g = (Graphics2D) target.create();
        try {
            g.setColor(new Color(12, 10, 13, 181));
            g.fillRect(0, 0, GamePanel.VIEW_W, GamePanel.VIEW_H);
            g.drawImage(STALL, 0, 0, null);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            wallet(g, player.coins());
            closeButton(g, hoveringClose);
            for (int i = 0; i < CARDS.length; i++) {
                drawOffer(g, shop.offer(i), shop.state(player, i), i, shop.selected() == i,
                        hovered == i, hovered == i && hoveringBuy);
            }
            center(g, shop.detail(player), 240, 305, DETAIL, IVORY);
        } finally {
            g.dispose();
        }
    }

    private static BufferedImage storefront() {
        BufferedImage image = new BufferedImage(GamePanel.VIEW_W, GamePanel.VIEW_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            frame(g, 26, 76, 428, 255, 10, 0x4D3127, 0x1B1417, 0x211519);
            frame(g, 32, 80, 416, 246, 7, 0x5C3A2C, 0x38251F, 0x986341);
            for (int x = 47, plank = 0; x < 434; x += 24, plank++) {
                int width = Math.min(24, 434 - x);
                g.setPaint(new GradientPaint(x, 0, color(plank % 3 == 0 ? 0x543529 : 0x432B24),
                        x + width, 0, color(0x38251F)));
                g.fillRect(x, 91, width, 231);
                g.setColor(color(0x2C1C1C));
                g.drawLine(x, 93, x, 321);
                g.setColor(color(0x654534));
                int grain = 119 + plank * 31 % 164;
                g.drawLine(x + 6, grain, x + 6, grain + 18);
                g.drawLine(x + 9, grain + 11, x + 9, grain + 25);
            }
            frame(g, 32, 89, 14, 238, 3, 0xA26A48, 0x58362A, 0x412820);
            frame(g, 434, 89, 14, 238, 3, 0xA26A48, 0x58362A, 0x412820);
            frame(g, 24, 319, 432, 14, 5, 0x9E6D4C, 0x4A2C25, 0x27191C);
            g.setColor(color(0xC38D59));
            g.drawLine(32, 321, 448, 321);
            rivet(g, 39, 113);
            rivet(g, 441, 113);
            rivet(g, 39, 310);
            rivet(g, 441, 310);

            frame(g, 18, 91, 444, 13, 4, 0x67352A, 0x392427, 0x281B20);
            for (int i = 0; i < 12; i++) {
                int x = 22 + 36 * i;
                Polygon tile = new Polygon(new int[]{x+4,x+37,x+35,x+32,x+3,x},
                        new int[]{69,69,93,98,98,94}, 6);
                g.setPaint(new GradientPaint(0, 69, color(i % 2 == 0 ? 0xAC5133 : 0x99442F),
                        0, 98, color(0x69322C)));
                g.fillPolygon(tile);
                g.setColor(color(0x45262A));
                g.drawPolygon(tile);
                g.setColor(color(0xBD6944));
                g.drawLine(x + 5, 72, x + 3, 90);
                g.drawLine(x + 6, 94, x + 31, 94);
            }
            sign(g);

            frame(g, 51, 289, 378, 25, 5, 0x392A25, 0x251E1D, 0x986A49);
            center(g, "ARROWS / 1-4 SELECT     ENTER BUY     E / ESC CLOSE", 240, 348, LABEL, IVORY);
        } finally {
            g.dispose();
        }
        return image;
    }

    private static void sign(Graphics2D g) {
        Polygon plaque = new Polygon(new int[]{120,135,172,198,282,308,345,360,360,352,128,120},
                new int[]{36,34,24,17,17,24,34,36,70,79,79,70}, 12);
        g.setColor(color(0x2B1D21));
        Polygon shadow = new Polygon(plaque.xpoints, plaque.ypoints, plaque.npoints);
        shadow.translate(0, 4);
        g.fillPolygon(shadow);
        g.setPaint(new GradientPaint(0, 18, color(0xEDBE87), 0, 81, color(0x92603D)));
        g.fillPolygon(plaque);
        g.setColor(color(0x3F2823));
        g.drawPolygon(plaque);
        Polygon inlay = new Polygon(new int[]{126,170,200,280,310,354,354,347,133,126},
                new int[]{41,30,23,23,30,41,68,73,73,68}, 10);
        g.setPaint(new GradientPaint(0, 24, color(0x63412E), 0, 73, color(0x352521)));
        g.fillPolygon(inlay);
        g.setColor(color(0x9A6743));
        g.drawPolygon(inlay);
        center(g, "VILLAGE SMITH", 240, 59, TITLE, GOLD);
        rivet(g, 132, 56);
        rivet(g, 348, 56);
    }

    private static void wallet(Graphics2D g, int coins) {
        frame(g, 365, 39, 88, 30, 5, 0x493228, 0x251C1D, 0x976644);
        coin(g, 376, 54);
        text(g, "COINS", 386, 50, LABEL, MUTED);
        String balance = Integer.toString(coins);
        text(g, balance, 386, 63, balance.length() > 8 ? LABEL : BALANCE, GOLD);
    }

    private static void closeButton(Graphics2D g, boolean hovered) {
        frame(g, CLOSE.x, CLOSE.y, CLOSE.width, CLOSE.height, 5,
                hovered ? 0x874730 : 0x48302A, 0x291D20, hovered ? 0xFFD48E : 0xBB8452);
        int x = (int) CLOSE.getCenterX(), y = (int) CLOSE.getCenterY();
        g.setColor(IVORY);
        g.drawLine(x - 3, y - 3, x + 3, y + 3);
        g.drawLine(x - 3, y + 3, x + 3, y - 3);
    }

    private static void drawOffer(Graphics2D g, SmithShop.Offer offer, SmithShop.State state, int index,
                                  boolean selected, boolean hovered, boolean buyHovered) {
        Rectangle card = CARDS[index];
        int x = card.x, y = card.y;
        boolean legendary = offer.level == EquipmentLoadout.Level.LEGENDARY;
        Color rarity = legendary ? LEGENDARY : RARE;
        frame(g, x, y + 2, card.width, card.height, 8, 0x292123, 0x24191C, 0x2B1C1D);
        frame(g, x, y, card.width, card.height, 8, selected || hovered ? 0x4A3731 : 0x3A2D29,
                0x251E20, selected ? 0xFFCB73 : hovered ? 0xC99963 : 0xA67453);
        frame(g, x + 8, y + 8, 61, 65, 5, legendary ? 0x72432D : 0x374A52,
                legendary ? 0x2F2529 : 0x202931, legendary ? 0xA7734C : 0x74878A);
        g.setColor(new Color(255, 231, 186, 23));
        g.drawLine(x + 14, y + 10, x + 62, y + 10);
        if (state == SmithShop.State.LOCKED) g.setComposite(AlphaComposite.SrcOver.derive(.77f));
        g.drawImage(EquipmentArt.icon(offer.gear, offer.level), x + 10, y + 12, null);
        g.setComposite(AlphaComposite.SrcOver);

        text(g, offer.level.name(), x + 78, y + 21, LABEL, rarity);
        text(g, offer.gear.label, x + 77, y + 40, GEAR, IVORY);
        frame(g, x + 156, y + 8, 16, 16, 3, 0x50372C, 0x332523, 0x966846);
        center(g, Integer.toString(index + 1), x + 164, y + 20, LABEL, selected ? GOLD : MUTED);
        buyButton(g, BUTTONS[index], offer.price, state, buyHovered);
    }

    private static void buyButton(Graphics2D g, Rectangle button, int price, SmithShop.State state, boolean hovered) {
        int x = button.x, y = button.y;
        boolean available = state == SmithShop.State.AVAILABLE;
        frame(g, x, y, button.width, button.height, 5, available ? (hovered ? 0xC2753E : 0xA05B36) : 0x403430,
                available ? 0x673422 : 0x2D2626, available ? 0xE6AC6E : 0x876B59);
        if (available || state == SmithShop.State.SHORT_OF_COINS) {
            text(g, available ? "BUY" : "NEED", x + 8, y + 15, LABEL, available ? IVORY : MUTED);
            g.setColor(available ? color(0xC08052) : color(0x755C53));
            g.drawLine(x + 44, y + 5, x + 44, y + 16);
            coin(g, x + 54, y + 11);
            text(g, Integer.toString(price), x + 63, y + 15, LABEL, GOLD);
        } else {
            center(g, state.name(), x + button.width / 2, y + 15, LABEL,
                    state == SmithShop.State.LOCKED ? MUTED : new Color(0xBAE2A9));
        }
    }

    private static void coin(Graphics2D g, int x, int y) {
        g.setColor(color(0x482C23));
        g.fillOval(x - 5, y - 5, 11, 11);
        g.setColor(color(0xA36538));
        g.fillOval(x - 4, y - 4, 9, 9);
        g.setColor(GOLD);
        g.drawOval(x - 4, y - 4, 8, 8);
        g.drawLine(x, y - 2, x, y + 2);
    }

    private static void rivet(Graphics2D g, int x, int y) {
        g.setColor(color(0x342320));
        g.fillRect(x - 2, y - 2, 5, 5);
        g.setColor(color(0xBF8E57));
        g.fillRect(x - 1, y - 1, 3, 3);
        g.setColor(color(0xF1C788));
        g.fillRect(x - 1, y - 1, 1, 1);
    }

    private static void frame(Graphics2D g, int x, int y, int w, int h, int cut, int top, int bottom, int edge) {
        Polygon shape = new Polygon(new int[]{x+cut,x+w-cut,x+w,x+w,x+w-cut,x+cut,x,x},
                new int[]{y,y,y+cut,y+h-cut,y+h,y+h,y+h-cut,y+cut}, 8);
        g.setPaint(new GradientPaint(0, y, color(top), 0, y + h, color(bottom)));
        g.fillPolygon(shape);
        g.setColor(color(edge));
        g.drawPolygon(shape);
    }

    private static Color color(int rgb) { return new Color(rgb); }

    private static void center(Graphics2D g, String value, int x, int y, Font font, Color color) {
        g.setFont(font);
        text(g, value, x - g.getFontMetrics().stringWidth(value) / 2, y, font, color);
    }

    private static void text(Graphics2D g, String value, int x, int y, Font font, Color color) {
        g.setFont(font);
        g.setColor(new Color(0x211817));
        g.drawString(value, x + 1, y + 1);
        g.setColor(color);
        g.drawString(value, x, y);
    }
}
