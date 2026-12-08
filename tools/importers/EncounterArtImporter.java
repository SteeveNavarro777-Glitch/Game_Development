import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Packs the supplied boss sheets into aligned, transparent runtime frames. */
class EncounterArtImporter {
    private static final int WIDTH = 192, HEIGHT = 144, ANCHOR_Y = 132;
    private final Path input, output;

    EncounterArtImporter(Path input, Path output) {
        this.input = input;
        this.output = output;
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: EncounterArtImporter <source directory> <output directory>");
        }
        var importer = new EncounterArtImporter(Path.of(args[0]), Path.of(args[1]));
        Files.createDirectories(importer.output);
        importer.pack("tank (1).png", "tank", 2752, 1536, .245, 70, 175,
                new int[][]{row(0,383,0,550,1100,1650,2200,2752),
                        row(383,773,0,550,1100,1650,2200,2752),
                        row(773,1160,0,550,1100,1650,2200,2752),
                        row(1160,1536,0,550,1100,1650,2200,2752)});
        importer.pack("mage.jpg", "mage", 2400, 1792, .235, 175, 255,
                new int[][]{row(55,445,0,400,800,1200,1600,2000,2400),
                        row(520,875,0,400,800,1200,1600,2000,2400),
                        row(951,1340,0,400,800,1200,1600,2000,2400),
                        row(1403,1792,0,400,800,1200,1600,2000,2400)});
        importer.pack("fighter (1).png", "fighter", 2400, 1792, .267, 65, 180,
                new int[][]{row(0,375,0,385,717,1046,1367,1680),
                        row(375,732,0,391,718,1058,1397,1745,2048,2400),
                        row(732,1087,0,408,802,1208,1648,2040,2400),
                        row(1087,1434,0,454,880,1255,1629,2200),
                        row(1434,1792,0,386,699,1002,1314,1647,2010)});
        importer.pack("fighter burning.png", "burning", 2400, 1792, .224, 115, 255,
                new int[][]{row(0,475,0,600,1200,1800,2400),
                        row(475,895,0,600,1200,1800,2400),
                        row(895,1345,0,520,950,1448,1850,2400),
                        row(1345,1792,0,600,1200,1800,2400)});
        importer.pack("summon.png", "knight", 2752, 1536, .245, 175, 255,
                new int[][]{row(0,345,0,350,725,1115,1505,1900),
                        row(345,649,0,380,770,1210,1645,2055,2490),
                        row(649,960,0,390,880,1300,1615,1980,2320,2752),
                        row(960,1265,0,480,950,1410,1970),
                        row(1265,1536,0,440,805,1280,1800,2220)});
        importer.pack("tank vfx.jpg", "quake", 2752, 1536, .16, 65, 175,
                new int[][]{row(280,1165,0,540,1160,2015,2752)});
        importer.pack("tank vfx.2jpg.jpg", "spikes", 2752, 1536, .125, 65, 175,
                new int[][]{row(280,1150,0,540,1210,2010,2752)});
        importer.pack("tank vfx.3.jpg", "boulder", 2752, 1536, .115, 30, 175,
                new int[][]{row(25,655,150,580), row(95,990,760,1240),
                        row(470,1110,1270,1975), row(395,1120,1980,2752)});
        importer.pack("fighter vfx.png", "slash", 2400, 1792, .19, 25, 110,
                new int[][]{row(530,1220,0,510,1070,1770,2400)});
    }

    private static int[] row(int top, int bottom, int... edges) {
        int[] row = new int[edges.length + 2];
        row[0] = top;
        row[1] = bottom;
        System.arraycopy(edges, 0, row, 2, edges.length);
        return row;
    }

    private void pack(String file, String name, int refW, int refH, double scale,
                      int minGray, int maxGray, int[][] rows) throws Exception {
        BufferedImage source = ImageIO.read(input.resolve(file).toFile());
        if (source == null) throw new IllegalArgumentException("Unreadable image " + file);
        int columns = 0;
        for (int[] row : rows) columns = Math.max(columns, row.length - 3);
        BufferedImage atlas = new BufferedImage(columns * WIDTH, rows.length * HEIGHT,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D canvas = atlas.createGraphics();
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double sx = (double) source.getWidth() / refW, sy = (double) source.getHeight() / refH;
        boolean hasTransparency = (source.getRGB(0, 0) >>> 24) < 128;
        for (int r = 0; r < rows.length; r++) {
            int[] row = rows[r];
            for (int c = 0; c < row.length - 3; c++) {
                int left = (int) Math.round(row[c + 2] * sx);
                int right = (int) Math.round(row[c + 3] * sx);
                int top = (int) Math.round(row[0] * sy);
                int bottom = (int) Math.round(row[1] * sy);
                BufferedImage cell = cutout(source, left, top, right, bottom, hasTransparency, minGray, maxGray);
                int height = (int) Math.round(cell.getHeight() * scale / sy);
                int width = (int) Math.round(cell.getWidth() * scale / sx);
                if (width > WIDTH || height > HEIGHT - 10) {
                    throw new IllegalArgumentException(name + " frame exceeds cell " + r + "/" + c);
                }
                canvas.drawImage(cell, c * WIDTH + (WIDTH - width) / 2,
                        r * HEIGHT + ANCHOR_Y - height, width, height, null);
            }
        }
        canvas.dispose();
        ImageIO.write(atlas, "png", output.resolve("encounter-" + name + ".png").toFile());
    }

    private static BufferedImage cutout(BufferedImage source, int left, int top, int right, int bottom,
                                        boolean alpha, int minGray, int maxGray) {
        int width = right - left, height = bottom - top;
        int[] pixels = source.getRGB(left, top, width, height, null, 0, width);
        int x0 = width, y0 = height, x1 = -1, y1 = -1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int index = y * width + x, rgb = pixels[index];
                int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                int light = (r + g + b) / 3;
                int chroma = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
                if ((rgb >>> 24) < 24 || (!alpha && chroma <= 12 && light >= minGray && light <= maxGray)) {
                    pixels[index] = 0;
                } else {
                    x0 = Math.min(x0, x);
                    y0 = Math.min(y0, y);
                    x1 = Math.max(x1, x);
                    y1 = Math.max(y1, y);
                }
            }
        }
        if (x1 < x0) throw new IllegalArgumentException("Empty frame at " + left + "," + top);
        BufferedImage crop = new BufferedImage(x1 - x0 + 1, y1 - y0 + 1, BufferedImage.TYPE_INT_ARGB);
        crop.setRGB(0, 0, crop.getWidth(), crop.getHeight(), pixels, y0 * width + x0, width);
        return crop;
    }
}
