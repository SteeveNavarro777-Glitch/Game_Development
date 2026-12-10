import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.util.ArrayList;

/** Baylan repositions between lantern volleys and keeps pressure on distant targets. */
final class MageBoss extends ArenaBoss {
    private enum Attack { BARRAGE, VORTEX, RAY, CATASTROPHE }
    private static final double RAY_LENGTH=405,RAY_SWEEP=Math.PI/3,RAY_TIME=1.13;
    private static final Color BOLT_TRAIL=new Color(0x907DEFFF,true),ORB_TRAIL=new Color(0x909DB8FF,true);
    private final ArrayList<Shot> shots=new ArrayList<>(72);
    private final ArrayList<Spark> sparks=new ArrayList<>(24);
    private final double[] ready=new double[Attack.values().length];
    private Attack attack;
    private double elapsed,beamAngle,beamLength,beamX,beamY;
    private boolean beamHit;
    private int emitted;

    private static final class Spark {
        final double x,y,life;
        final int kind;
        double age;
        Spark(double x,double y,int kind,double life){this.x=x;this.y=y;this.kind=kind;this.life=life;}
    }
    private static final class Shot {
        final double angle,vx,vy;
        final int kind;
        double x,y,px,py,age;
        Shot(double x,double y,double angle,double speed,int kind){
            this.x=px=x;this.y=py=y;this.angle=angle;this.kind=kind;
            vx=Math.cos(angle)*speed;vy=Math.sin(angle)*speed;
        }
    }

    MageBoss(ForestRegion.Arena arena){super(arena,BossArt.Sheet.MAGE,BossIdentity.BAYLAN);}
    @Override protected int skillIndex(){return attack==null?-1:attack.ordinal();}
    @Override protected int hazardCount(){return shots.size()+sparks.size();}
    @Override protected double pursueSpeed(){return belowHalf()?133:112;}
    @Override protected double attackRange(){return 302;}
    @Override protected double preferredDistance(){return 146;}
    @Override protected boolean retreats(){return true;}
    @Override protected double repositionTime(){return .34;}
    @Override protected int accent(){return 0x64F5FF;}
    @Override protected int hoverHeight(double time){return 10+(int)Math.round(3*Math.sin(time*4.3));}

    @Override protected void planAttack(Player player){
        emitted=0;beamHit=false;beamLength=0;
        if(health()*10<=maxHealth()*3&&available(Attack.CATASTROPHE))attack=Attack.CATASTROPHE;
        else if(health()*10<=maxHealth()*6&&available(Attack.RAY)&&attackNumber()%3!=2)attack=Attack.RAY;
        else if(available(Attack.VORTEX)&&attackNumber()%2==0)attack=Attack.VORTEX;
        else attack=Attack.BARRAGE;
        double recovery=belowHalf()?.47:.60;
        switch(attack){
            case BARRAGE -> configure(.57,.83,recovery,BossArt.Anim.ATTACK);
            case VORTEX -> configure(.68,1.51,recovery+.07,BossArt.Anim.POWER);
            case RAY -> configure(.85,RAY_TIME+.08,recovery+.09,BossArt.Anim.SKILL);
            case CATASTROPHE -> configure(.97,1.63,recovery+.16,BossArt.Anim.POWER);
        }
        ready[attack.ordinal()]=elapsed+switch(attack){
            case BARRAGE -> 0;
            case VORTEX -> 4.5;
            case RAY -> 5.5;
            case CATASTROPHE -> 11;
        };
    }
    private boolean available(Attack kind){return elapsed>=ready[kind.ordinal()];}
    @Override protected void trackWindup(Player player){lockAim(player);}
    @Override protected double skillProgress(double progress){
        return attack==Attack.BARRAGE?(progress*.83/.27)%1:progress;
    }

    private double originX(){return x+aimDx*22;}
    private double originY(){return y+aimDy*22;}
    private void shot(double angle,double speed,int kind){
        if(shots.size()<72)shots.add(new Shot(originX(),originY(),angle,speed,kind));
    }
    private void pulse(double x,double y,int kind,double life){
        if(sparks.size()<24)sparks.add(new Spark(x,y,kind,life));
    }

    @Override protected void strike(Player player,World world,double dt){
        double time=phaseTime(),yaw=Math.atan2(aimDy,aimDx);
        switch(attack){
            case BARRAGE -> {
                while(emitted<3&&time>=.09+emitted*.26){
                    BossAudio.play("mage-barrage");
                    double angle=yaw+(emitted-1)*.095;
                    for(int i=-2;i<=2;i++)shot(angle+i*.185,196+(2-Math.abs(i))*10,MageEffects.BOLT);
                    emitted++;
                }
            }
            case VORTEX -> {
                while(emitted<8&&time>=.07+emitted*.175){
                    if(emitted%2==0)BossAudio.play("mage-vortex");
                    for(int i=0;i<4;i++)shot(yaw+emitted*.29+i*Math.PI/2,belowHalf()?166:142,MageEffects.ORB);
                    emitted++;
                }
            }
            case RAY -> ray(player,world,yaw,time);
            case CATASTROPHE -> {
                while(emitted<4&&time>=.10+emitted*.40){
                    BossAudio.play("mage-ultimate");pulse(x,y,MageEffects.WAVE,.75);
                    for(int i=0;i<12;i++)
                        shot(yaw+i*Math.PI/6+emitted*.20,i%2==0?206:171,i%2==0?MageEffects.BOLT:MageEffects.ORB);
                    if(emitted==0)Fx.shake(2,.16);
                    emitted++;
                }
            }
        }
    }
    private void ray(Player player,World world,double yaw,double time){
        if(window(1,.06))BossAudio.play("mage-ray");
        if(time<.06)return;
        beamAngle=yaw+RAY_SWEEP*(clamp((time-.06)/RAY_TIME)-.5);
        beamX=originX();beamY=originY();
        double dx=Math.cos(beamAngle)*RAY_LENGTH,dy=Math.sin(beamAngle)*RAY_LENGTH;
        beamLength=RAY_LENGTH*clearFraction(beamX,beamY,beamX+dx,beamY+dy,4,world);
        if(!beamHit&&beamLength>5
                &&Line2D.ptSegDist(beamX,beamY,beamX+dx*beamLength/RAY_LENGTH,beamY+dy*beamLength/RAY_LENGTH,player.x,player.y-4)<11){
            player.damage(attackDamage(2),beamX,beamY);beamHit=true;
        }
    }

    @Override protected void saveEffectPositions(){for(Shot s:shots){s.px=s.x;s.py=s.y;}}
    @Override protected void updateEffects(double dt,Player player,World world){
        elapsed+=dt;
        var feet=player.feetBox();
        feet.setRect(feet.x-5,feet.y-5,feet.width+10,feet.height+10);
        for(int i=shots.size()-1;i>=0;i--){
            Shot shot=shots.get(i);
            shot.age+=dt;
            double nx=shot.x+shot.vx*dt,ny=shot.y+shot.vy*dt;
            if(shot.age>3.15||!withinArena(nx,ny,1.12)||clearFraction(shot.x,shot.y,nx,ny,6,world)<1){
                shots.remove(i);continue;
            }
            if(feet.intersectsLine(shot.x,shot.y,nx,ny)){
                int damage=shot.kind==MageEffects.ORB&&belowHalf()?2:1;
                player.damage(attackDamage(damage),shot.x-shot.vx*.08,shot.y-shot.vy*.08);
                BossAudio.play("mage-impact");pulse(nx,ny,MageEffects.IMPACT,.51);
                shots.remove(i);
            }else{shot.x=nx;shot.y=ny;}
        }
        for(int i=sparks.size()-1;i>=0;i--){
            Spark spark=sparks.get(i);spark.age+=dt;
            if(spark.age>=spark.life)sparks.remove(i);
        }
    }
    @Override protected void clearEffects(){shots.clear();sparks.clear();beamLength=0;}

    @Override protected void warning(Graphics2D g,int cx,int cy){
        switch(attack){
            case RAY -> {
                coneWarning(g,cx,cy,RAY_LENGTH,Math.toDegrees(RAY_SWEEP));
                double start=Math.atan2(aimDy,aimDx)-RAY_SWEEP*.5;
                warningOutline(g,new Line2D.Double(originX()-cx,originY()-cy,
                        originX()-cx+Math.cos(start)*RAY_LENGTH,originY()-cy+Math.sin(start)*RAY_LENGTH));
            }
            case BARRAGE -> coneWarning(g,cx,cy,Math.min(265,Math.hypot(aimX-x,aimY-y)+56),55);
            case VORTEX -> circleWarning(g,cx,cy,78);
            case CATASTROPHE -> circleWarning(g,cx,cy,116);
        }
    }
    @Override protected void drawEffects(Graphics2D g,int cx,int cy,double blend){
        if(state()==State.WINDUP){
            int size=(int)(42+warningProgress()*37);
            MageEffects.draw(g,MageEffects.CHARGE,phaseTime(),originX()-cx,originY()-cy-23,0,size,size,false);
        }
        for(Shot shot:shots){
            double sx=lerp(shot.px,shot.x,blend)-cx,sy=lerp(shot.py,shot.y,blend)-cy;
            boolean bolt=shot.kind==MageEffects.BOLT;
            g.setColor(bolt?BOLT_TRAIL:ORB_TRAIL);
            g.drawLine((int)sx,(int)sy-9,(int)(sx-shot.vx*.08),(int)(sy-9-shot.vy*.08));
            int size=bolt?30:32;
            MageEffects.draw(g,shot.kind,shot.age,sx,sy-9,shot.angle,size,size,true);
        }
        for(Spark spark:sparks){
            int size=spark.kind==MageEffects.WAVE?206:39;
            MageEffects.draw(g,spark.kind,spark.age,spark.x-cx,spark.y-cy,0,size,size,false);
        }
        if(state()==State.STRIKE&&attack==Attack.RAY&&beamLength>0)
            MageEffects.draw(g,MageEffects.RAY,phaseTime(),beamX-cx,beamY-cy,beamAngle,(int)beamLength,24,true);
    }
}
