/* FILE PURPOSE: COMBAT | Directional shield cone and block feedback.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Directional defense, shield poses and block effects. */
public final class ShieldGuard {
    static BufferedImage[][] bodies;
    private static final Color GLINT=new Color(0xF8E4A2);
    private static final double FLASH_TIME=.13;
    private double flash,cooldown,raisedFor;
    // [BLOCK: FUNCTION] ShieldGuard.update - Advance update state with elapsed time.
    void update(double dt){flash=Math.max(0,flash-dt);cooldown=Math.max(0,cooldown-dt);raisedFor+=dt;}
    void raise(){raisedFor=0;}
    // [BLOCK: FUNCTION] ShieldGuard.load - Load or validate load data.
    static void load(BufferedImage[] completePoses){
        if(completePoses.length!=4)throw new IllegalArgumentException("Four guard directions required");
        bodies=new BufferedImage[4][1];
        for(int dir=0;dir<4;dir++){
            BufferedImage pose=completePoses[dir];
            if(pose==null||pose.getWidth()!=64||pose.getHeight()!=64)
                throw new IllegalArgumentException("Guard sprite must be a complete 64px frame");
            // Do not mask or recolor any part of Agyu's torso, limbs, gear or face.
            bodies[dir][0]=pose;
        }
    }
    // [BLOCK: FUNCTION] ShieldGuard.faces - Handle faces for ShieldGuard.
    static boolean faces(Player.Dir dir,double dx,double dy){
        return faces(dir,dx,dy,0.5);
    }
    // [BLOCK: EQUIPMENT PROGRESSION] Wider shield tiers lower the directional dot threshold.
    static boolean faces(Player.Dir dir,double dx,double dy,double threshold){
        double distance=Math.hypot(dx,dy);
        if(distance<0.001)return true;
        double forward;
        switch(dir){
            case LEFT:forward=-dx;break;
            case RIGHT:forward=dx;break;
            case UP:forward=-dy;break;
            default:forward=dy;break;
        }
        return forward>=distance*Math.max(-1,Math.min(1,threshold));
    }
    // [BLOCK: FUNCTION] ShieldGuard.block - Handle block for ShieldGuard.
    void block(Player owner){
        flash=FLASH_TIME;
        if(cooldown>0)return;
        cooldown=0.14;
        double x=owner.x+GearPoseArt.guardShieldX(owner.dir)*GameScale.AGYU;
        double y=owner.y+GearPoseArt.guardShieldY(owner.dir)*GameScale.AGYU;
        EquipmentLoadout.Level level=owner.equipment().level(EquipmentLoadout.Gear.SHIELD);
        if(GameSfx.active())GameSfx.play(GameSfx.variant(GameSfx.tier(level)+"_shield_block",2));
        if(level==EquipmentLoadout.Level.BASIC)Fx.spark(x,y);
        else ComboEffects.hit(0,x,y,glint(level).getRGB(),level);
        Fx.hitStop(0.025);
    }
    // [BLOCK: FUNCTION] ShieldGuard.drawImpact - Render draw impact using the current graphics state.
    void drawImpact(Graphics2D g,int sx,int sy,Player.Dir dir){
        drawImpact(g,sx,sy,dir,EquipmentLoadout.Level.BASIC);
    }
    // [BLOCK: SHIELD FX] Anchor the elemental arc and its glint on the shield's mounted position.
    void drawImpact(Graphics2D g,int sx,int sy,Player.Dir dir,EquipmentLoadout.Level level){
        int x=sx+GearPoseArt.guardShieldX(dir),y=sy+GearPoseArt.guardShieldY(dir);
        if(level!=EquipmentLoadout.Level.BASIC){
            WeaponEffects.heldShield(g,level,x,y,dir,raisedFor);
            double progress=flash>0?1-flash/FLASH_TIME:raisedFor/.29;
            WeaponEffects.shield(g,level,x,y,dir,progress,flash>0?1.05:.82);
        }
        if(flash<=0)return;
        g.setColor(glint(level));
        g.drawLine(x-2,y,x+2,y);g.drawLine(x,y-2,x,y+2);
    }

    private static Color glint(EquipmentLoadout.Level level){
        return switch(level){
            case BASIC->GLINT;
            case RARE->WeaponEffects.LIGHTNING;
            case LEGENDARY->WeaponEffects.FIRE;
        };
    }
}
