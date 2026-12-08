import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;

final class TitleAnimation {
    static final String INTRO_ARCHIVE = "res/title/intro_frames.zip";
    static final String MENU_ARCHIVE = "res/title/menu_frames.zip";
    private static final int FRAMES_PER_SECOND = 15;

    // [BLOCK: ARRAY] Keep the ordered frames for constant-time playback lookup.
    private final BufferedImage[] frames;

    private TitleAnimation(BufferedImage[] frames) {
        this.frames = frames;
    }

    // [BLOCK: FUNCTION] Decode the bundled clip off the Swing event thread.
    static TitleAnimation load(String path) {
        var orderedFrames = new TreeMap<String, BufferedImage>();
        try (InputStream resource = Assets.openResource(path)) {
            if (resource == null) return null;
            try (ZipInputStream archive = new ZipInputStream(resource)) {
                ZipEntry entry;
                while (!Thread.currentThread().isInterrupted() && (entry = archive.getNextEntry()) != null) {
                    if (!entry.isDirectory() && entry.getName().endsWith(".jpg")) {
                        BufferedImage frame = ImageIO.read(new ByteArrayInputStream(archive.readAllBytes()));
                        if (frame == null) return null;
                        orderedFrames.put(entry.getName(), frame);
                    }
                }
            }
        } catch (IOException exception) {
            System.err.println("Could not load title animation " + path + " (" + exception.getMessage() + ")");
            return null;
        }
        if (orderedFrames.isEmpty() || Thread.currentThread().isInterrupted()) return null;
        return new TitleAnimation(orderedFrames.values().toArray(BufferedImage[]::new));
    }

    double durationSeconds() {
        return (double) frames.length / FRAMES_PER_SECOND;
    }

    BufferedImage frameAt(double elapsedSeconds, boolean loop) {
        int index = (int) (Math.max(0, elapsedSeconds) * FRAMES_PER_SECOND);
        return frames[loop ? index % frames.length : Math.min(index, frames.length - 1)];
    }

    // [BLOCK: FUNCTION] Fill a viewport without distorting the pixel art.
    static void drawBackground(Graphics2D g, BufferedImage image, int width, int height) {
        double scale = Math.max((double) width / image.getWidth(), (double) height / image.getHeight());
        int drawWidth = (int) Math.ceil(image.getWidth() * scale);
        int drawHeight = (int) Math.ceil(image.getHeight() * scale);
        g.drawImage(image, (width - drawWidth) / 2, (height - drawHeight) / 2, drawWidth, drawHeight, null);
    }
}
