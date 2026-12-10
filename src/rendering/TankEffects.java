import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
final class TankEffects {
 static final int HAMMER=0,WAVE=1,SPIKE=2,CRACK=3,RUSH=4,BOULDER=5,IMPACT=6,ULT=7,DUST=8;
 private static final String[] NAMES={"hammer_impact","earth_shockwave","stone_spikes","ground_cracks","shield_rush","boulder_fall","rock_impact","mountain_cataclysm","dust_particles"};
 private static final BufferedImage[][] frames=new BufferedImage[9][24];
 static void load() throws IOException {for(int k=0;k<9;k++)for(int i=0;i<24;i++)try(var in=Assets.openResource(String.format("res/bosses/tank-smooth/%s/%03d.png",NAMES[k],i))){BufferedImage im=ImageIO.read(in);if(im==null||!im.getColorModel().hasAlpha())throw new IOException("Invalid tank effect"); BufferedImage scaled=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);Graphics2D g=scaled.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(im,0,0,256,256,null);g.dispose();frames[k][i]=scaled;}}
 static void draw(Graphics2D g,int kind,double progress,int x,int y,int width,boolean mirror){draw(g,kind,progress,x,y,width,mirror?Math.PI:0);}
 static void draw(Graphics2D g,int kind,double progress,double x,double y,int width,double angle){BufferedImage im=frames[kind][Math.max(0,Math.min(23,(int)(progress*24)))];if(im==null)return;Graphics2D q=(Graphics2D)g.create();q.translate(x,y);q.rotate(angle);q.drawImage(im,-width/2,-width/2,width,width,null);q.dispose();}
}
