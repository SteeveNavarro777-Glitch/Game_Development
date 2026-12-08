/* FILE PURPOSE: PORTRAIT CACHE | Registered cuts from the original village dialogue atlas. */
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

final class DialoguePortraits {
    private static final int COLUMNS = 3, ROWS = 2;
    private static final int MAX_WIDTH = 135, MAX_HEIGHT = 154;
    private DialoguePortraits() { }

    // [BLOCK: DSA - ARRAY CACHE] Trim and size the six busts once, in the same order as the NPC sprite rows.
    static BufferedImage[] load(BufferedImage[][] sprites) {
        BufferedImage sheet = loadAtlas();
        BufferedImage[] portraits = new BufferedImage[sprites.length];
        for (int i = 0; i < sprites.length; i++) {
            BufferedImage bust = null;
            if (sheet != null) {
                int w = sheet.getWidth() / COLUMNS, h = sheet.getHeight() / ROWS;
                bust = fit(sheet.getSubimage(i % COLUMNS * w, i / COLUMNS * h, w, h), false);
            }
            portraits[i] = bust != null ? bust : fit(sprites[i][0], true);
        }
        return portraits;
    }

    private static BufferedImage loadAtlas() {
        try (InputStream stream = Assets.openResource("res/dialogue/villagers.png")) {
            BufferedImage sheet = ImageIO.read(stream);
            if (sheet != null && sheet.getColorModel().hasAlpha()
                    && sheet.getWidth() % COLUMNS == 0 && sheet.getHeight() % ROWS == 0) return sheet;
        } catch (IOException missing) {
            // The normal village sprites also provide usable portraits in source-only builds.
        }
        return null;
    }

    private static BufferedImage fit(BufferedImage image, boolean upperBody) {
        int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) < 45) continue;
                left = Math.min(left, x);
                top = Math.min(top, y);
                right = Math.max(right, x);
                bottom = Math.max(bottom, y);
            }
        }
        if (right < left) return null;
        if (upperBody) bottom = top + (bottom - top) * 3 / 5;
        int width = right - left + 1, height = bottom - top + 1;
        double scale = Math.min(MAX_WIDTH / (double) width, MAX_HEIGHT / (double) height);
        BufferedImage portrait = new BufferedImage((int)Math.round(width * scale), (int)Math.round(height * scale),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = portrait.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(image, 0, 0, portrait.getWidth(), portrait.getHeight(), left, top, right + 1, bottom + 1, null);
        } finally {
            g.dispose();
        }
        return portrait;
    }
}
