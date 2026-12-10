import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;

/** Baylan: four readable ranged attacks, no summons. */
final class MageBoss extends ArenaBoss {
    private enum Attack { BARRAGE, VORTEX, RAY, CATASTROPHE }
    private Attack attack;
 @Override protected int skillIndex(){return attack==null?-1:attack.ordinal();}

    private final ArrayList<Shot> shots=new ArrayList<>();
    private final ArrayList<Spark> sparks=new ArrayList<>();
    private record Spark(double x,double y,int kind,double age){}
    private static final class Shot {double x,y,a,s,age;int kind;}
    private final double[] ready=new double[4];
    private double elapsed, beamAngle,beamLength,beamX,beamY;
    private boolean beamHit,ultimateUsed;
    private int emitted;
    MageBoss(ForestRegion.Arena arena){super(arena,BossArt.Sheet.MAGE,BossIdentity.BAYLAN,48);}
    @Override protected double pursueSpeed(){return 45;}
    @Override protected double attackRange(){return 300;}
    @Override protected double preferredDistance(){return 155;}
    @Override protected boolean retreats(){return true;}
    @Override protected int accent(){return 0x64F5FF;}
    @Override protected int hoverHeight(){return 9+(int)Math.round(3*Math.sin(t*4));}
    @Override protected void planAttack(Player player){
        emitted=0;beamHit=false;beamLength=0;
        if(health()<=maxHealth()*.3&&!ultimateUsed){attack=Attack.CATASTROPHE;ultimateUsed=true;}
        else if(health()<=maxHealth()*.3&&elapsed>=ready[3])attack=Attack.CATASTROPHE;
        else if(health()<=maxHealth()*.6&&elapsed>=ready[2]&&attackNumber()%3==0)attack=Attack.RAY;
        else if(elapsed>=ready[1]&&attackNumber()%2==0)attack=Attack.VORTEX;
        else attack=Attack.BARRAGE;
        switch(attack){
            case BARRAGE -> configure(.8,1.05,2.0,BossArt.Anim.ATTACK);
            case VORTEX -> configure(1,2,1.8,BossArt.Anim.POWER);
            case RAY -> configure(1.2,1.5,1.8,BossArt.Anim.SKILL);
            case CATASTROPHE -> configure(1.5,1.55,2,BossArt.Anim.POWER);
        }
        ready[attack.ordinal()]=elapsed+switch(attack){case BARRAGE->4;case VORTEX->7;case RAY->10;case CATASTROPHE->18;};
    }
    @Override protected double skillProgress(double progress){return attack==Attack.BARRAGE?(phaseTime()/.45)%1:progress;}
    void trackCast(Player p){double a=Math.atan2(p.y-y,p.x-x);aimDx=Math.cos(a);aimDy=Math.sin(a);face(aimDx,aimDy);}
    private double originX(){return x+aimDx*22;}
    private double originY(){return y+aimDy*22;}
    private void shot(double a,double speed,int kind){if(shots.size()>=72)return;Shot s=new Shot();s.x=originX();s.y=originY();s.a=a;s.s=speed;s.kind=kind;shots.add(s);}
    @Override protected void strike(Player p,World world,double dt){
        double time=phaseTime(),a=Math.atan2(aimDy,aimDx);
        switch(attack){
            case BARRAGE -> {while(emitted<3&&time>=emitted*.45){BossAudio.play("mage-barrage");double target=Math.atan2(p.y-originY(),p.x-originX());face(Math.cos(target),Math.sin(target));for(int i=-2;i<=2;i++)shot(target+i*.23,135,MageEffects.BOLT);emitted++;}}
            case VORTEX -> {while(emitted<8&&time>=emitted*.25){BossAudio.play("mage-vortex");for(int i=0;i<4;i++)shot(a+emitted*.27+i*Math.PI/2,100,MageEffects.ORB);emitted++;}}
            case CATASTROPHE -> {while(emitted<3&&time>=emitted*.7){BossAudio.play("mage-ultimate");sparks.add(new Spark(x,y,MageEffects.WAVE,0));for(int i=0;i<12;i++)shot(a+i*Math.PI/6+emitted*.17,115,i%2==0?MageEffects.BOLT:MageEffects.ORB);if(emitted==0)Fx.shake(2,.18);emitted++;}}
            case RAY -> {if(window(1,0))BossAudio.play("mage-ray");beamAngle=a-Math.PI/8+Math.PI/4*Math.min(1,time/1.5);beamX=originX();beamY=originY();beamLength=0;for(int d=4;d<=420;d+=4){double bx=beamX+Math.cos(beamAngle)*d,by=beamY+Math.sin(beamAngle)*d;if(!inside(bx,by,1.12)||world.blocked(new Rectangle2D.Double(bx-2,by-2,4,4)))break;beamLength=d;}
                if(!beamHit&&Line2D.ptSegDist(beamX,beamY,beamX+Math.cos(beamAngle)*beamLength,beamY+Math.sin(beamAngle)*beamLength,p.x,p.y-5)<12){p.damage(attackDamage(1),x,y);beamHit=true;}}
        }
    }
    void updateEffects(double dt,Player p,World world){elapsed+=dt;
        for(int i=shots.size()-1;i>=0;i--){Shot s=shots.get(i);s.age+=dt;s.x+=Math.cos(s.a)*s.s*dt;s.y+=Math.sin(s.a)*s.s*dt;
            boolean hit=p.feetBox().intersects(s.x-6,s.y-6,12,12);
            if(s.age>3.4||!inside(s.x,s.y,1.12)||world.blocked(new Rectangle2D.Double(s.x-3,s.y-3,6,6))||hit){if(hit&&!world.blocked(new Rectangle2D.Double(s.x-3,s.y-3,6,6))){p.damage(attackDamage(1),x,y);BossAudio.play("mage-impact");if(sparks.size()<24)sparks.add(new Spark(s.x,s.y,MageEffects.IMPACT,0));}shots.remove(i);}}
        for(int i=sparks.size()-1;i>=0;i--){Spark s=sparks.get(i);double age=s.age()+dt;if(age> (s.kind()==MageEffects.WAVE?1:.65))sparks.remove(i);else sparks.set(i,new Spark(s.x(),s.y(),s.kind(),age));}
    }
    void clearEffects(){shots.clear();sparks.clear();beamLength=0;}
    @Override protected void warning(Graphics2D g,int cx,int cy){if(attack==Attack.RAY){g.setColor(new Color(100,230,255,180));g.draw(new Line2D.Double(originX()-cx,originY()-cy,originX()-cx+aimDx*420,originY()-cy+aimDy*420));}else if(attack==Attack.BARRAGE)coneWarning(g,cx,cy,220,56);else circleWarning(g,cx,cy,attack==Attack.VORTEX?65:95);}
    void drawEffects(Graphics2D g,int cx,int cy){
        if(state()==State.WINDUP)MageEffects.draw(g,MageEffects.CHARGE,phaseTime(),originX()-cx,originY()-cy,0,76,76,false);
        for(Shot s:shots)MageEffects.draw(g,s.kind,s.age,s.x-cx,s.y-cy,s.a,s.kind==MageEffects.BOLT?30:28,s.kind==MageEffects.BOLT?30:28,true);
        for(Spark s:sparks){int size=s.kind()==MageEffects.WAVE?190:38;MageEffects.draw(g,s.kind(),s.age(),s.x()-cx,s.y()-cy,0,size,size,false);}
        if(state()==State.STRIKE&&attack==Attack.RAY&&beamLength>0)MageEffects.draw(g,MageEffects.RAY,phaseTime(),beamX-cx,beamY-cy,beamAngle,(int)beamLength,30,true);
    }
}
