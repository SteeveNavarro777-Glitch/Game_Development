import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

/** Smoke check for IDE launches that put only compiled classes on the classpath. */
public final class StartupAssetTests {
    private StartupAssetTests() {}

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            Path expected = Path.of(args[0]).toAbsolutePath().normalize();
            Path actual = Assets.projectFile("res").getParent().toAbsolutePath().normalize();
            if (!actual.equals(expected)) throw new AssertionError("Resolved the wrong Agyu project: " + actual);
            if (Assets.class.getResource("/res/title/grove.jpg") != null) {
                throw new AssertionError("Use a classes-only classpath to exercise filesystem asset discovery");
            }
        }
        TitleAnimation intro = TitleAnimation.load(TitleAnimation.INTRO_ARCHIVE);
        TitleAnimation menu = TitleAnimation.load(TitleAnimation.MENU_ARCHIVE);
        if (intro == null || menu == null) throw new AssertionError("Title animation assets did not load");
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
}
