/* FILE PURPOSE: ASSET ARRAYS | Current Agyu animation arrays and shared character asset startup.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Everything is stored at ART resolution (1 image pixel = 1 art pixel).
 * The game draws into a small 480x360 buffer and scales it x2, so every pixel on screen is the same size.
 */
public class Assets {
    public static final int TILE = 32;                 // tile size in art pixels

    public static BufferedImage[][] idle, walk, run, hurt;   // [DOWN, UP, LEFT, RIGHT][frame]
    public static BufferedImage[] die;
    public static BufferedImage front;

    public static BufferedImage[] grass = new BufferedImage[8];
    private static boolean loaded;

    // [BLOCK: ASSET STARTUP] Assets.load - Load current animation frames, combat bodies, shield poses and village images.
    public static synchronized void load() throws IOException {
        if(loaded)return;
        ImageIO.setUseCache(false);
        // Direction indices match Player.Dir: DOWN, UP, LEFT, RIGHT.
        idle = directional(frames("idle", 8), frames("front", 8), frames("back", 8));
        walk = directional(frames("walk", 8), idle[0], idle[1]);
        run = directional(frames("run", 8), idle[0], idle[1]);
        SpearAttack.loadWeapon(idle[3][0]);
        // Current combat bodies and spear are separate and share authored grip anchors.
        CombatBody.load();
        ShieldGuard.load(new BufferedImage[]{
                load("guard_down"), load("guard_up"), load("guard_left"), load("guard_right")});
        hurt = directional(
                new BufferedImage[]{load("reaction_6"), load("reaction_7")},
                new BufferedImage[]{load("reaction_4"), load("reaction_5")},
                new BufferedImage[]{load("back_reaction_0"), load("back_reaction_1")});
        BufferedImage death = load("die");
        die = new BufferedImage[]{death, death, flip(death), death};
        front = idle[0][0];
        WildlifeArt.load();
        WaterfallArt.load();
        VillageArt.load();
        VillageGuardArt.load();
        BossArt.load();
        TankEffects.load();
        MageEffects.load();
        FighterEffects.load();
        BossMinionArt.load();
        PotionArt.load();
        HeldItemArt.load();
        front=HeldItemArt.ghost(Inventory.Item.SPEAR,Player.Dir.DOWN,0);
        loaded=true;
    }

    // [BLOCK: FUNCTION] Assets.frames - Handle frames for Assets.
    private static BufferedImage[] frames(String name, int count) throws IOException {
        BufferedImage[] result = new BufferedImage[count];
        for (int i = 0; i < count; i++) result[i] = load(name + "_" + i);
        return result;
    }

    // [BLOCK: DSA: 2D ARRAY / MIRRORING] Assets.directional - Assemble DOWN, UP, LEFT and RIGHT animation arrays.
    private static BufferedImage[][] directional(BufferedImage[] right, BufferedImage[] down, BufferedImage[] up) {
        BufferedImage[] left = new BufferedImage[right.length];
        for (int i = 0; i < right.length; i++) left[i] = flip(right[i]);
        return new BufferedImage[][]{down, up, left, right};
    }

    // [BLOCK: ASSET STARTUP] Assets.load - Load current animation frames, combat bodies, shield poses and village images.
    private static BufferedImage load(String name) throws IOException {
        return readImage("res/player/" + name + ".png");
    }

    static BufferedImage readImage(String path) throws IOException {
        BufferedImage image;
        try (InputStream stream = openResource(path)) {
            image = ImageIO.read(stream);
        }
        if (image == null) throw new IOException("Unreadable game image: " + path);
        return image;
    }

    // IDEs can launch with only the compiled classes on the classpath.
    static InputStream openResource(String path) throws IOException {
        InputStream resource = Assets.class.getResourceAsStream("/" + path);
        if (resource != null) return resource;
        Path file = projectFile(path);
        try {
            return Files.newInputStream(file);
        } catch (NoSuchFileException missing) {
            throw new IOException("Missing game asset: " + file
                    + ". Make sure the complete res folder is included with the game.", missing);
        }
    }

    static Path projectFile(String path) {
        return ProjectRoot.PATH.resolve(path);
    }

    private static final class ProjectRoot {
        private static final Path PATH = locate();

        private static Path locate() {
            Path working = Path.of("").toAbsolutePath().normalize();
            var source = Assets.class.getProtectionDomain().getCodeSource();
            if (source != null && "file".equals(source.getLocation().getProtocol())) {
                try {
                    Path project = enclosingProject(Path.of(source.getLocation().toURI()));
                    if (project != null) return project;
                } catch (URISyntaxException | IllegalArgumentException ignored) {
                    // An IDE can supply a non-standard code location. Check its working folder next.
                }
            }

            Path project = enclosingProject(working);
            if (project != null) return project;

            // ZIP downloads are sometimes extracted into a second folder with the project inside.
            try (var children = Files.list(working)) {
                var projects = children.filter(ProjectRoot::isProject).limit(2).toList();
                if (projects.size() == 1) return projects.get(0);
            } catch (IOException | java.io.UncheckedIOException ignored) {
                // Report the asset path if the working folder cannot be scanned.
            }
            return working;
        }

        private static Path enclosingProject(Path location) {
            for (Path candidate = location; candidate != null; candidate = candidate.getParent()) {
                if (isProject(candidate)) return candidate;
            }
            return null;
        }

        private static boolean isProject(Path folder) {
            return Files.isRegularFile(folder.resolve("src/app/Main.java")) && Files.isDirectory(folder.resolve("res"));
        }
    }

    // [BLOCK: ASSET PREPARATION] Assets.flip - Mirror exact RGBA pixels without changing semi-transparent edge colors.
    public static BufferedImage flip(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        // Copy RGBA directly so mirroring cannot round semi-transparent edge colors.
        for (int y = 0; y < src.getHeight(); y++)
            for (int x = 0; x < src.getWidth(); x++)
                out.setRGB(src.getWidth() - 1 - x, y, src.getRGB(x, y));
        return out;
    }

}
