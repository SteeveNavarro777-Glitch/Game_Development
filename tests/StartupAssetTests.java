import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Smoke check for IDE launches that put only compiled classes on the classpath. */
public final class StartupAssetTests {
    private StartupAssetTests() {}

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            Path expected = Path.of(args[0]).toAbsolutePath().normalize();
            Path actual = Assets.projectFile("res").getParent().toAbsolutePath().normalize();
            if (!actual.equals(expected)) throw new AssertionError("Resolved the wrong Agyu project: " + actual);
            if (Assets.class.getResource("/res/title/village.jpg") != null) {
                throw new AssertionError("Use a classes-only classpath to exercise filesystem asset discovery");
            }
        }
        TitleAnimation intro = TitleAnimation.load(TitleAnimation.INTRO_ARCHIVE);
        TitleAnimation menu = TitleAnimation.load(TitleAnimation.MENU_ARCHIVE);
        if (intro == null || menu == null) throw new AssertionError("Title animation assets did not load");
        if (StartupScreen.loadLogo() == null) throw new AssertionError("Startup logo could not be loaded");
        GamePanel panel = new GamePanel(menu, null);
        panel.setSize(GamePanel.W, GamePanel.H);
        BufferedImage frame = new BufferedImage(GamePanel.W, GamePanel.H, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = frame.createGraphics();
        try {
            panel.paint(graphics);
        } finally {
            graphics.dispose();
        }
        System.out.println("Startup assets loaded and title menu rendered.");
    }

    static int run() throws Exception {
        var size = new Dimension(960, 540);
        StartupScreen startup = new StartupScreen(size);
        startup.setSize(size);
        LogoSplash logo = StartupScreen.loadLogo();
        check(logo != null, "Startup logo could not be loaded");
        BufferedImage frame = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
        long start = 10_000_000_000L;
        var cue = new GameSfx.StartupCue(start + 1_650_000_000L);
        startup.prepareLogo(logo, cue);
        startup.prepareIntro(null);
        startup.advance(start + 400_000_000L);
        check(brightSamples(startup, frame) == 0, "Logo or loading art appeared before the cue was ready");
        long ready = start + 1_230_000_000L;
        cue.startedAt = ready;
        startup.advance(ready);
        check(brightSamples(startup, frame) == 0, "Logo did not begin from black");
        startup.advance(ready + 920_000_000L);
        check(brightSamples(startup, frame) > 800 && !startup.hasFinishedIntro(ready + 920_000_000L),
                "Loading finished before the logo reveal");
        check(ImageIO.write(frame, "png", Assets.projectFile("build/preview-startup-logo.png").toFile()),
                "Startup logo preview could not be saved");
        startup.advance(ready + 2_100_000_000L);
        check(brightSamples(startup, frame) == 0, "Logo did not fade back to black");
        long loading = ready + Math.round(LogoSplash.DURATION * 1_000_000_000L);
        startup.advance(loading);
        check(brightSamples(startup, frame) == 0, "Loading did not fade in from black");
        startup.advance(loading + 300_000_000L);
        check(brightSamples(startup, frame) > 800 && !startup.hasFinishedIntro(loading + 300_000_000L),
                "Loading screen did not appear after the logo");
        check(startup.hasFinishedIntro(loading + 750_000_000L), "Loading did not hand off to the menu");

        startup = new StartupScreen(size);
        startup.setSize(size);
        startup.prepareLogo(logo, new GameSfx.StartupCue(start + 1_650_000_000L));
        startup.advance(start + 1_650_000_000L);
        startup.advance(start + 2_350_000_000L);
        check(brightSamples(startup, frame) > 800, "An unavailable audio device delayed the logo indefinitely");
        return 10;
    }

    private static int brightSamples(StartupScreen screen, BufferedImage frame) {
        Graphics2D graphics = frame.createGraphics();
        try {
            screen.paint(graphics);
        } finally {
            graphics.dispose();
        }
        int count = 0;
        for (int y = 0; y < frame.getHeight(); y += 6) {
            for (int x = 0; x < frame.getWidth(); x += 6) {
                if ((frame.getRGB(x, y) & 0xff0000) > 0x400000) count++;
            }
        }
        return count;
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
