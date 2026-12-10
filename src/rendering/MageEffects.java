import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

final class MageEffects {
    static final int BOLT=0,ORB=1,CHARGE=2,RAY=3,WAVE=4,IMPACT=5;
    private static final String[] NAMES={"arcane_bolt","vortex_orb","ray_charge","death_ray","catastrophe_wave","impact"};
    private static final int[] COUNTS={16,16,24,16,24,16};
    private static final BufferedImage[][] FRAMES=new BufferedImage[NAMES.length][];

    static void load()throws IOException{
        for(int i=0;i<NAMES.length;i++)FRAMES[i]=BossEffectFrames.load("mage-arcane",NAMES[i],COUNTS[i]);
    }

    static void draw(Graphics2D g,int kind,double age,double x,double y,double angle,int width,int height,boolean loop){
        int index=Math.max(0,(int)(age*24));
        index=loop?index%COUNTS[kind]:Math.min(index,COUNTS[kind]-1);
        BossEffectFrames.draw(g,FRAMES[kind][index],x,y,angle,width,height,kind==RAY);
    }
}
