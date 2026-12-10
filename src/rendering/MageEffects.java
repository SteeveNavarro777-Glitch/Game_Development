import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
final class MageEffects {
    static final int BOLT=0, ORB=1, CHARGE=2, RAY=3, WAVE=4, IMPACT=5;
    private static final String[] NAMES={"arcane_bolt","vortex_orb","ray_charge","death_ray","catastrophe_wave","impact"};
    private static final int[] COUNTS={16,16,24,16,24,16};
    private static final BufferedImage[][] frames=new BufferedImage[6][];
    static void load() throws IOException {
        for(int k=0;k<6;k++){
            frames[k]=new BufferedImage[COUNTS[k]];
            for(int i=0;i<COUNTS[k];i++)try(var in=Assets.openResource(String.format("res/bosses/mage-arcane/%s/%03d.png",NAMES[k],i))){
                frames[k][i]=ImageIO.read(in);if(frames[k][i]==null)throw new IOException("Invalid mage effect");
            }
        }
    }
    static void draw(Graphics2D g,int kind,double age,double x,double y,double angle,int w,int h,boolean loop){
        if(frames[kind]==null)return;
        int i=Math.max(0,(int)(age*24)); i=loop?i%COUNTS[kind]:Math.min(i,COUNTS[kind]-1);
        Graphics2D q=(Graphics2D)g.create();try{q.translate(x,y);q.rotate(angle);
            q.drawImage(frames[kind][i],kind==RAY?0:-w/2,-h/2,w,h,null);
        }finally{q.dispose();}
    }
}
