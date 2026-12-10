import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

final class FighterEffects {
    static final int SLASH=0,HEAVY=1,DASH=2,AFTER=3,CRESCENT=4,SPIN=5,AURA=6,ULT=7,IMPACT=8,EMBER=9;
    private static final String[] NAMES={"crimson_slash","heavy_slash","infernal_dash","dash_afterimage",
            "blazing_crescent","fire_whirlwind","burning_aura","hellfire_rampage","blade_impact","ember_particles"};
    private static final BufferedImage[][] FRAMES=new BufferedImage[NAMES.length][];

    static void load()throws IOException{
        for(int i=0;i<NAMES.length;i++)FRAMES[i]=BossEffectFrames.load("fighter-smooth",NAMES[i],24);
    }

    static void draw(Graphics2D g,int kind,double progress,double x,double y,int size,double angle){
        int index=Math.max(0,Math.min(23,(int)(progress*24)));
        BossEffectFrames.draw(g,FRAMES[kind][index],x,y,angle,size,size,false);
    }
}
