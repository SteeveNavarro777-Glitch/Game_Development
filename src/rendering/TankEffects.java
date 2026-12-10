import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

final class TankEffects {
    static final int HAMMER=0,WAVE=1,SPIKE=2,CRACK=3,RUSH=4,BOULDER=5,IMPACT=6,ULT=7,DUST=8;
    private static final String[] NAMES={"hammer_impact","earth_shockwave","stone_spikes","ground_cracks",
            "shield_rush","boulder_fall","rock_impact","mountain_cataclysm","dust_particles"};
    private static final BufferedImage[][] FRAMES=new BufferedImage[NAMES.length][];

    static void load()throws IOException{
        for(int i=0;i<NAMES.length;i++)FRAMES[i]=BossEffectFrames.load("tank-smooth",NAMES[i],24);
    }

    static void draw(Graphics2D g,int kind,double progress,double x,double y,int size,double angle){
        int index=Math.max(0,Math.min(23,(int)(progress*24)));
        BossEffectFrames.draw(g,FRAMES[kind][index],x,y,angle,size,size,false);
    }
}
