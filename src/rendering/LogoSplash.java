import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Animates the supplied Agyu mark once before the loading screen. */
final class LogoSplash {
    static final double DURATION = 2.16;
    private static final double REVEAL_BEAT = .43;
    private static final BufferedImage GLOW = makeGlow();
    private final BufferedImage logo, highlights;

    LogoSplash(BufferedImage logo) {
        this.logo = logo;
        highlights = new BufferedImage(logo.getWidth(), logo.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        int[] row = new int[logo.getWidth()];
        for (int y = 0; y < logo.getHeight(); y++) {
            logo.getRGB(0, y, row.length, 1, row, 0, row.length);
            for (int x = 0; x < row.length; x++) {
                int pixel = row[x];
                int alpha = (pixel >>> 24) * ((pixel >>> 8) & 255) / 255;
                row[x] = (alpha << 24) | 0xFFF1B7;
            }
            highlights.setRGB(0, y, row.length, 1, row, 0, row.length);
        }
    }

    void draw(Graphics2D g, int width, int height, double elapsed) {
        double reveal = ease((elapsed - .12) / .48);
        double visible = reveal * (1 - ease((elapsed - 1.56) / .52));
        if (visible <= 0) return;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double aspect = logo.getWidth() / (double) logo.getHeight();
        int logoWidth = (int) Math.round(Math.min(width * .83, height * .68 * aspect) * (.92 + .08 * reveal));
        int logoHeight = (int) Math.round(logoWidth / aspect);
        int x = (width - logoWidth) / 2, y = (height - logoHeight) / 2;
        double flash = Math.exp(-Math.pow((elapsed - REVEAL_BEAT) / .096, 2));
        g.setComposite(AlphaComposite.SrcOver.derive((float) (visible * (.44 + .48 * flash))));
        g.drawImage(GLOW, x - logoWidth / 8, y - logoHeight / 2, logoWidth * 5 / 4, logoHeight * 2, null);
        drawEmbers(g, width / 2, height / 2, logoWidth, elapsed, visible);
        g.setComposite(AlphaComposite.SrcOver.derive((float) visible));
        g.drawImage(logo, x, y, logoWidth, logoHeight, null);
        drawShine(g, x, y, logoWidth, logoHeight, elapsed, visible);
    }

    private void drawShine(Graphics2D g, int x, int y, int width, int height, double elapsed, double visible) {
        double sweep = (elapsed - .54) / .72;
        if (sweep <= 0 || sweep >= 1) return;
        double leading = x + width * (-.26 + 1.54 * sweep);
        double slant = width * .18;
        Graphics2D shine = (Graphics2D) g.create();
        try {
            Path2D band = new Path2D.Double();
            band.moveTo(leading, y);
            band.lineTo(leading + width * .11, y);
            band.lineTo(leading - slant + width * .11, y + height);
            band.lineTo(leading - slant, y + height);
            band.closePath();
            shine.clip(band);
            shine.setComposite(AlphaComposite.SrcOver.derive((float) (.62 * Math.sin(Math.PI * sweep) * visible)));
            shine.drawImage(highlights, x, y, width, height, null);
        } finally {
            shine.dispose();
        }
    }

    private static void drawEmbers(Graphics2D g, int cx, int cy, int width, double elapsed, double visible) {
        double age = elapsed - REVEAL_BEAT;
        if (age <= 0 || age >= 1.24) return;
        g.setComposite(AlphaComposite.SrcOver);
        for (int i = 0; i < 28; i++) {
            double angle = i * 2.399963;
            double speed = .36 + (i % 7) * .048;
            double distance = width * (.14 + speed * age);
            double dx = Math.cos(angle), dy = Math.sin(angle) * .62;
            int x = cx + (int) (dx * distance), y = cy + (int) (dy * distance - width * .045 * age);
            int length = Math.max(2, (int) (width * (.008 + .003 * (i % 3)) * (1 - age / 1.24)));
            int alpha = (int) (228 * visible * Math.min(1, age * 15) * (1 - age / 1.24));
            g.setColor(i % 3 == 0 ? new Color(255, 110, 47, alpha) : new Color(255, 196, 96, alpha));
            g.drawLine(x, y, x - (int) (dx * length), y - (int) (dy * length));
            g.fillRect(x, y, length > 8 ? 3 : 2, 2);
        }
    }

    static double ease(double progress) {
        double p = Math.max(0, Math.min(1, progress));
        return p * p * (3 - 2 * p);
    }

    private static BufferedImage makeGlow() {
        BufferedImage glow = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = glow.createGraphics();
        try {
            g.setPaint(new RadialGradientPaint(128, 128, 128, new float[]{0f, .35f, .70f, 1f},
                    new Color[]{new Color(255, 152, 60, 155), new Color(208, 72, 20, 95),
                            new Color(133, 33, 11, 27), new Color(70, 8, 2, 0)}));
            g.fillRect(0, 0, glow.getWidth(), glow.getHeight());
        } finally {
            g.dispose();
        }
        return glow;
    }
}
