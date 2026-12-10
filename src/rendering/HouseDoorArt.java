import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Door apertures registered to the eight house sprites, with shared opening frames. */
final class HouseDoorArt {
    private static final int[][] BOUNDS = {
        {103, 134, 18, 31}, {104, 138, 15, 28}, {120, 137, 16, 27}, {103, 140, 24, 23},
        {87, 155, 17, 24}, {99, 146, 22, 23}, {96, 150, 29, 42}, {63, 156, 20, 36}
    };
    private static final int STEPS = 6;
    final int x, y, width, height;
    private final BufferedImage[] frames = new BufferedImage[STEPS];

    HouseDoorArt(BufferedImage house, int style, boolean alternate) {
        int[] bounds = BOUNDS[style >= 4 && !alternate ? style - 4 : style];
        double scale = style >= 4 && !alternate ? 1 / GameScale.TRADITIONAL_HOME : 1;
        x = 112 + (int)Math.round((bounds[0] - 112) * scale);
        y = 191 + (int)Math.round((bounds[1] - 191) * scale);
        width = (int)Math.round(bounds[2] * scale);
        height = Math.min(house.getHeight() - y, (int)Math.round(bounds[3] * scale));
        BufferedImage leaf = house.getSubimage(x, y, width, height);
        for (int i = 0; i < STEPS; i++) {
            BufferedImage frame = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = frame.createGraphics();
            g.setColor(new Color(0x231A1B));
            g.fillRect(0, 0, width, height);
            g.setColor(new Color(0x4E3324));
            g.fillRect(width - 2, 0, 2, height);
            g.setColor(new Color(0x725035));
            g.fillRect(0, height - 2, width, 2);
            g.drawImage(leaf, 0, 0, Math.max(2, width * (STEPS - i - 1) / STEPS), height, null);
            g.dispose();
            frames[i] = frame;
        }
    }

    void draw(Graphics2D g, int left, int top, double progress) {
        if (progress <= 0) return;
        int index = Math.min(STEPS - 1, (int)(progress * STEPS));
        g.drawImage(frames[index], left + x, top + y, null);
    }
}
