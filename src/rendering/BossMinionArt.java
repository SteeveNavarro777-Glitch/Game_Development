import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Nine small cached poses from the boss minion atlas. */
final class BossMinionArt {
    static final int WIDTH=88, HEIGHT=72, BASELINE=68;
    private static BufferedImage[] sprites;

    private BossMinionArt() {}

    static synchronized void load() throws IOException {
        if(sprites!=null)return;
        try(InputStream stream=Assets.openResource("res/bosses/arena-minions.png")){
            BufferedImage atlas=ImageIO.read(stream);
            int count=BossMinion.Kind.values().length;
            if(atlas==null||atlas.getWidth()!=WIDTH*count||atlas.getHeight()!=HEIGHT||!atlas.getColorModel().hasAlpha())
                throw new IOException("Invalid boss minion atlas");
            BufferedImage[] frames=new BufferedImage[count];
            for(int i=0;i<count;i++)frames[i]=atlas.getSubimage(i*WIDTH,0,WIDTH,HEIGHT);
            sprites=frames;
        }
    }

    static BufferedImage sprite(BossMinion.Kind kind){return sprites[kind.ordinal()];}
}
