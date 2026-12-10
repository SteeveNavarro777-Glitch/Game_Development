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
    private static final Color BACKGROUND = UiTheme.INK, LABEL = UiTheme.GOLD;
    private static final double FALLBACK_HOLD_SECONDS = 0.75;
    private static final double LOADING_FADE_SECONDS = .22;

    private enum Stage { BLACK, LOGO, LOADING }

    // [BLOCK: ARRAY] Cycle the three supplied loading labels by elapsed time.
    private final BufferedImage[] labels;
    private final BufferedImage still;
    private Stage stage = Stage.BLACK;
    private LogoSplash logo;
    private GameSfx.StartupCue logoCue;
    private TitleAnimation intro;
    private long frameTime, stageStartedAt, introStartedAt;
    private boolean logoPrepared, introPrepared, introStarted;

    StartupScreen(Dimension size) {
        setPreferredSize(size);
        setBackground(Color.BLACK);
        still = readArtwork("loading.jpg");
        labels = new BufferedImage[]{
            readArtwork("loading_label_0.png"),
            readArtwork("loading_label_1.png"),
            readArtwork("loading_label_2.png")
        };
    }

    static LogoSplash loadLogo() {
        BufferedImage artwork = readArtwork("logo.png");
        return artwork == null ? null : new LogoSplash(artwork);
    }

    private static BufferedImage readArtwork(String name) {
        try (InputStream resource = Assets.openResource("res/title/" + name)) {
            return resource == null ? null : ImageIO.read(resource);
        } catch (IOException exception) {
            return null;
        }
    }

    void prepareLogo(LogoSplash splash, GameSfx.StartupCue cue) {
        logo = splash;
        logoCue = cue;
        logoPrepared = true;
    }

    void prepareIntro(TitleAnimation clip) {
        intro = clip;
        introPrepared = true;
    }

    // Stages advance on the Swing thread while the worker decodes the remaining assets.
    void advance(long now) {
        frameTime = now;
        if (stage == Stage.BLACK && logoPrepared) {
            // Start the animation from the first audio write, with a deadline for unavailable devices.
            long audioStart = logoCue == null ? 0 : logoCue.startedAt;
            if (logoCue != null && audioStart == 0 && now - logoCue.deadline < 0) return;
            stage = logo == null ? Stage.LOADING : Stage.LOGO;
            stageStartedAt = audioStart == 0 ? now : audioStart;
        } else if (stage == Stage.LOGO && secondsSince(stageStartedAt, now) >= LogoSplash.DURATION) {
            stage = Stage.LOADING;
            stageStartedAt = now;
            logo = null;
            logoCue = null;
        }
        if (stage == Stage.LOADING && introPrepared && !introStarted) {
            introStarted = true;
            introStartedAt = now;
            if (intro != null) GameSfx.play("startup_intro");
        }
    }

    boolean hasFinishedIntro(long now) {
        double duration = intro == null ? FALLBACK_HOLD_SECONDS : intro.durationSeconds();
        return introStarted && secondsSince(introStartedAt, now) >= duration;
    }

    private static double secondsSince(long start, long now) {
        return (now - start) / 1_000_000_000.0;
    }

    // [BLOCK: FUNCTION] Draw the intro and its loading label while the game prepares.
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0 || stage == Stage.BLACK) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            double elapsed = secondsSince(stageStartedAt, frameTime);
            if (stage == Stage.LOGO) logo.draw(g, width, height, elapsed);
            else drawLoading(g, width, height, elapsed);
        } finally {
            g.dispose();
        }
    }

    private void drawLoading(Graphics2D g, int width, int height, double elapsed) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setColor(BACKGROUND);
        g.fillRect(0, 0, width, height);
        BufferedImage background = intro == null || !introStarted ? still
                : intro.frameAt(secondsSince(introStartedAt, frameTime), false);
        if (background != null) TitleAnimation.drawBackground(g, background, width, height);

        int shadeTop = height * 2 / 3;
        g.setPaint(new GradientPaint(0,shadeTop,UiTheme.shade(0),0,height,BACKGROUND));
        g.fillRect(0, shadeTop, width, height - shadeTop);
        int phase = (int) (elapsed * 3) % labels.length;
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
        if (elapsed < LOADING_FADE_SECONDS) {
            int opacity = (int) Math.round(255 * (1 - LogoSplash.ease(elapsed / LOADING_FADE_SECONDS)));
            g.setColor(new Color(0, 0, 0, opacity));
            g.fillRect(0, 0, width, height);
        }
    }
}
