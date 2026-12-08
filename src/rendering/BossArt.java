import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Cached poses and effects cut from the encounter sprite sheets. */
final class BossArt {
    enum Anim { IDLE, WALK, HURT, DEATH, ATTACK, POWER, SKILL }

    enum Sheet {
        TANK("tank", 5, 5, 5, 5),
        MAGE("mage", 6, 6, 6, 6),
        FIGHTER("fighter", 5, 7, 6, 5, 6),
        BURNING("burning", 4, 4, 5, 4),
        KNIGHT("knight", 5, 6, 7, 4, 5),
        QUAKE("quake", 4),
        SPIKES("spikes", 4),
        BOULDER("boulder", 1, 1, 1, 1),
        SLASH("slash", 4);

        final String file;
        final int[] rowLengths;

        Sheet(String file, int... rowLengths) {
            this.file = file;
            this.rowLengths = rowLengths;
        }
    }

    record Sequence(Sheet sheet, int row, int first, int length) {
        BufferedImage frame(int index) {
            return frames.get(sheet)[row][first + Math.floorMod(index, length)];
        }
    }

    static final int WIDTH = 192, HEIGHT = 144, ANCHOR_X = 96, ANCHOR_Y = 132;
    static final Sequence QUAKE = new Sequence(Sheet.QUAKE, 0, 0, 4);
    static final Sequence SPIKES = new Sequence(Sheet.SPIKES, 0, 0, 4);
    static final Sequence SLASH = new Sequence(Sheet.SLASH, 0, 0, 4);
    private static final Sequence[][] POSES = characterPoses();
    private static volatile Map<Sheet, BufferedImage[][]> frames;

    private BossArt() {}

    static Sequence sequence(Sheet sheet, Anim anim) {
        return POSES[sheet.ordinal()][anim.ordinal()];
    }

    private static Sequence[][] characterPoses() {
        Sequence[][] poses = new Sequence[Sheet.values().length][Anim.values().length];
        for (Sheet sheet : new Sheet[]{Sheet.TANK, Sheet.MAGE, Sheet.FIGHTER, Sheet.BURNING, Sheet.KNIGHT}) {
            for (Anim anim : Anim.values()) poses[sheet.ordinal()][anim.ordinal()] = definePose(sheet, anim);
        }
        return poses;
    }

    private static Sequence definePose(Sheet sheet, Anim anim) {
        return switch (sheet) {
            case TANK -> switch (anim) {
                case IDLE -> new Sequence(sheet, 0, 0, 1);
                case WALK -> new Sequence(sheet, 0, 0, 5);
                case HURT -> new Sequence(sheet, 2, 4, 1);
                case DEATH -> new Sequence(sheet, 3, 0, 5);
                case ATTACK -> new Sequence(sheet, 1, 0, 5);
                case POWER -> new Sequence(sheet, 2, 0, 4);
                case SKILL -> new Sequence(sheet, 1, 0, 5);
            };
            case MAGE -> switch (anim) {
                case IDLE -> new Sequence(sheet, 0, 0, 6);
                case WALK -> new Sequence(sheet, 1, 0, 6);
                case HURT -> new Sequence(sheet, 3, 0, 3);
                case DEATH -> new Sequence(sheet, 3, 2, 4);
                case ATTACK, POWER, SKILL -> new Sequence(sheet, 2, 0, 6);
            };
            case FIGHTER -> switch (anim) {
                case IDLE -> new Sequence(sheet, 0, 0, 5);
                case WALK -> new Sequence(sheet, 1, 0, 7);
                case HURT -> new Sequence(sheet, 4, 0, 2);
                case DEATH -> new Sequence(sheet, 4, 0, 6);
                case ATTACK -> new Sequence(sheet, 2, 0, 6);
                case POWER -> new Sequence(sheet, 3, 0, 5);
                case SKILL -> new Sequence(sheet, 1, 0, 7);
            };
            case BURNING -> switch (anim) {
                case IDLE -> new Sequence(sheet, 0, 0, 4);
                case WALK, SKILL -> new Sequence(sheet, 1, 0, 4);
                case HURT, DEATH -> definePose(Sheet.FIGHTER, anim);
                case ATTACK -> new Sequence(sheet, 2, 0, 5);
                case POWER -> new Sequence(sheet, 3, 0, 4);
            };
            case KNIGHT -> switch (anim) {
                case IDLE -> new Sequence(sheet, 0, 0, 5);
                case WALK -> new Sequence(sheet, 1, 0, 6);
                case HURT -> new Sequence(sheet, 4, 0, 1);
                case DEATH -> new Sequence(sheet, 4, 0, 5);
                case ATTACK -> new Sequence(sheet, 2, 0, 7);
                case POWER, SKILL -> new Sequence(sheet, 3, 0, 4);
            };
            default -> throw new IllegalArgumentException("No character poses for " + sheet);
        };
    }

    static synchronized void load() throws IOException {
        if (frames != null) return;
        var prepared = new EnumMap<Sheet, BufferedImage[][]>(Sheet.class);
        for (Sheet sheet : Sheet.values()) {
            BufferedImage atlas = read("encounter-" + sheet.file + ".png");
            int columns = 0;
            for (int length : sheet.rowLengths) columns = Math.max(columns, length);
            if (atlas.getWidth() != columns * WIDTH || atlas.getHeight() != sheet.rowLengths.length * HEIGHT
                    || !atlas.getColorModel().hasAlpha()) {
                throw new IOException("Invalid encounter sprite sheet " + sheet.file);
            }
            BufferedImage[][] rows = new BufferedImage[sheet.rowLengths.length][];
            for (int row = 0; row < rows.length; row++) {
                rows[row] = new BufferedImage[sheet.rowLengths[row]];
                for (int col = 0; col < rows[row].length; col++) {
                    rows[row][col] = atlas.getSubimage(col * WIDTH, row * HEIGHT, WIDTH, HEIGHT);
                }
            }
            prepared.put(sheet, rows);
        }
        frames = prepared;
    }

    private static BufferedImage read(String name) throws IOException {
        String path = "res/bosses/" + name;
        try (InputStream stream = BossArt.class.getResourceAsStream("/" + path)) {
            BufferedImage image = stream != null ? ImageIO.read(stream) : ImageIO.read(new File(path));
            if (image == null) throw new IOException("Unreadable boss artwork " + path);
            return image;
        }
    }

    static BufferedImage boulderFrame(int index) {
        return frames.get(Sheet.BOULDER)[index][0];
    }

    static void draw(Graphics2D g, BufferedImage image, int x, int y, boolean mirrored) {
        if (mirrored) {
            g.drawImage(image, x + ANCHOR_X, y - ANCHOR_Y, x - ANCHOR_X, y - ANCHOR_Y + HEIGHT,
                    0, 0, WIDTH, HEIGHT, null);
        } else {
            g.drawImage(image, x - ANCHOR_X, y - ANCHOR_Y, null);
        }
    }
}
