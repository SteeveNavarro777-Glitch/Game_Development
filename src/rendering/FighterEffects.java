import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
final class FighterEffects {
 static final int SLASH=0,HEAVY=1,DASH=2,AFTER=3,CRESCENT=4,SPIN=5,AURA=6,ULT=7,IMPACT=8,EMBER=9;
 private static final String[] NAMES={"crimson_slash","heavy_slash","infernal_dash","dash_afterimage","blazing_crescent","fire_whirlwind","burning_aura","hellfire_rampage","blade_impact","ember_particles"};
 private static final BufferedImage[][] frames=new BufferedImage[10][24];
 static void load() throws IOException {ImageIO.setUseCache(false);for(int k=0;k<10;k++)for(int i=0;i<24;i++)try(var in=Assets.openResource(String.format("res/bosses/fighter-smooth/%s/%03d.png",NAMES[k],i))){BufferedImage im=ImageIO.read(in);if(im==null||!im.getColorModel().hasAlpha())throw new IOException("Invalid fighter effect"); BufferedImage scaled=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);Graphics2D g=scaled.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(im,0,0,256,256,null);g.dispose();frames[k][i]=scaled;}}
 static void draw(Graphics2D g,int kind,double progress,int x,int y,int width,boolean mirror){draw(g,kind,progress,x,y,width,mirror?Math.PI:0);}
 static void draw(Graphics2D g,int kind,double progress,double x,double y,int width,double angle){BufferedImage im=frames[kind][Math.max(0,Math.min(23,(int)(progress*24)))];if(im==null)return;Graphics2D q=(Graphics2D)g.create();q.translate(x,y);q.rotate(angle);q.drawImage(im,-width/2,-width/2,width,width,null);q.dispose();}
}
