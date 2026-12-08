import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import javax.swing.JPanel;

final class StartupScreen extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color BACKGROUND = new Color(9, 17, 31);
    private static final Color LABEL = new Color(247, 218, 156);
    private static final double FALLBACK_HOLD_SECONDS = 0.75;

    // [BLOCK: ARRAY] Cycle the three supplied loading labels by elapsed time.
    private final BufferedImage[] labels;
    private final BufferedImage still;
    private final long openedAt = System.nanoTime();
    private TitleAnimation intro;
    private long startedAt;

    StartupScreen(Dimension size) {
        setPreferredSize(size);
        setBackground(BACKGROUND);
        still = readArtwork("loading.jpg");
        labels = new BufferedImage[]{
            readArtwork("loading_label_0.png"),
            readArtwork("loading_label_1.png"),
            readArtwork("loading_label_2.png")
        };
    }

    private static BufferedImage readArtwork(String name) {
        try (InputStream resource = Assets.openResource("res/title/" + name)) {
            return resource == null ? null : ImageIO.read(resource);
        } catch (IOException exception) {
            return null;
        }
    }

    void play(TitleAnimation clip) {
        intro = clip;
        startedAt = System.nanoTime();
        repaint();
    }

    boolean hasFinishedIntro() {
        double duration = intro == null ? FALLBACK_HOLD_SECONDS : intro.durationSeconds();
        return startedAt != 0 && elapsedSeconds() >= duration;
    }

    private double elapsedSeconds() {
        return startedAt == 0 ? 0 : (System.nanoTime() - startedAt) / 1_000_000_000.0;
    }

    // [BLOCK: FUNCTION] Draw the intro and its loading label while the game prepares.
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            g.dispose();
            return;
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        double elapsed = elapsedSeconds();
        BufferedImage background = intro == null ? still : intro.frameAt(elapsed, false);
        if (background != null) TitleAnimation.drawBackground(g, background, width, height);

        int shadeTop = height * 2 / 3;
        g.setPaint(new GradientPaint(0, shadeTop, new Color(9, 17, 31, 0), 0, height, BACKGROUND));
        g.fillRect(0, shadeTop, width, height - shadeTop);
        double loadingSeconds = (System.nanoTime() - openedAt) / 1_000_000_000.0;
        int phase = (int) (loadingSeconds * 3) % labels.length;
        BufferedImage label = labels[phase];
        if (label != null) {
            int labelWidth = width * 3 / 5;
            int labelHeight = Math.max(1, labelWidth * label.getHeight() / label.getWidth());
            g.drawImage(label, (width - labelWidth) / 2, height * 9 / 10 - labelHeight, labelWidth, labelHeight, null);
        } else {
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, Math.max(12, width / 38)));
            String text = "Loading Adventure" + ".".repeat(phase + 1);
            g.setColor(LABEL);
            g.drawString(text, (width - g.getFontMetrics().stringWidth(text)) / 2, height * 9 / 10);
        }
        g.dispose();
    }
}
