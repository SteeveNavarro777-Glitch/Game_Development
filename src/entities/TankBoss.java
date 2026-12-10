import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
/** Bugta: five telegraphed earth attacks. */
final class TankBoss extends ArenaBoss {
 private enum Attack { HAMMER, STONEBREAKER, RUSH, BOULDERS, CATACLYSM }
 private Attack attack;
 @Override protected int skillIndex(){return attack==null?-1:attack.ordinal();}

 private final ArrayList<Effect> effects=new ArrayList<>();
 private static final class Effect {double x,y,age,delay,duration,radius,angle;int kind,size;boolean hit,damage,sounded;}
 private int emitted,cycle; private boolean stopped,ultimateUsed; private double elapsed,nextUltimate;
 TankBoss(ForestRegion.Arena arena){super(arena,BossArt.Sheet.TANK,BossIdentity.BUGTA,72);}
 @Override protected double pursueSpeed(){return belowHalf()?42:35;}
 @Override protected double attackRange(){return 145;}
 @Override protected int accent(){return 0xFFD34F;}
 @Override protected double knockbackFactor(){return .12;}
 @Override protected int damageTaken(int amount,double fx,double fy){return (state()==State.CHASE||state()==State.DORMANT)&&ShieldGuard.faces(facing(),fx-x,fy-y,.55)?Math.max(1,amount/2):amount;}
 @Override protected void planAttack(Player p){emitted=0;stopped=false; if(health()<=maxHealth()*.3&&(!ultimateUsed||elapsed>=nextUltimate)){attack=Attack.CATACLYSM;ultimateUsed=true;nextUltimate=elapsed+18;}else{int count=health()<=maxHealth()*.6?4:2;attack=Attack.values()[cycle++%count];}switch(attack){case HAMMER->configure(.9,.8,1.8,BossArt.Anim.ATTACK);case STONEBREAKER->configure(1,1.1,1.8,BossArt.Anim.SKILL);case RUSH->configure(1.2,.85,2,BossArt.Anim.WALK);case BOULDERS->configure(1.2,1.5,1.8,BossArt.Anim.POWER);case CATACLYSM->configure(1.5,2.2,2,BossArt.Anim.POWER);}}
 private void add(int kind,double px,double py,int size,double delay,double duration,double radius,double angle,World w){if(effects.size()>=100||!inside(px,py,1.0)||w.blocked(new Rectangle2D.Double(px-2,py-2,4,4)))return;Effect e=new Effect();e.kind=kind;e.x=px;e.y=py;e.size=size;e.delay=delay;e.duration=duration;e.radius=radius;e.damage=radius>0;e.angle=angle;effects.add(e);}
 private double angle(){return Math.atan2(aimDy,aimDx);}
 private double bx(int i){return aimX+Math.cos(i*Math.PI*2/5)*65;}
 private double by(int i){return aimY+Math.sin(i*Math.PI*2/5)*65;}
 @Override protected void strike(Player p,World w,double dt){double time=phaseTime(),a=angle();switch(attack){
 case HAMMER->{if(window(1,.05)){BossAudio.play("tank-hammer");add(TankEffects.HAMMER,x,y,130,0,1,0,0,w);add(TankEffects.CRACK,x,y,210,0,1,0,0,w);add(TankEffects.WAVE,x,y,210,0,1,105,0,w);Fx.shake(2,.18);}}
 case STONEBREAKER->{if(window(1,.03))for(int k=-1;k<=1;k++)for(int i=0;i<4;i++){double b=a+k*.42,d=48+i*44,px=x+Math.cos(b)*d,py=y+Math.sin(b)*d;add(TankEffects.CRACK,px,py,80,i*.16,1,0,0,w);add(TankEffects.SPIKE,px,py,62,i*.16,1,23,0,w);add(TankEffects.DUST,px,py,75,i*.16,1,0,0,w);}}
 case RUSH->{if(!stopped){if(window(4,0))BossAudio.play("tank-rush");stopped=!chargeStraight(205*dt,w);if(time>=emitted*.12){add(TankEffects.RUSH,x,y,145,0,.65,0,a,w);add(TankEffects.DUST,x-aimDx*25,y-aimDy*25,90,0,.7,0,0,w);emitted++;}if(Math.hypot(p.x-x,p.y-y)<35&&clearLine(x,y,p.x,p.y,w)&&window(2,0)){p.damage(attackDamage(1),x,y);add(TankEffects.IMPACT,x,y,105,0,1,0,0,w);}}}
 case BOULDERS->{if(window(1,0))for(int i=0;i<5;i++){add(TankEffects.BOULDER,bx(i),by(i),145,i*.12,1,0,0,w);add(TankEffects.IMPACT,bx(i),by(i),82,.55+i*.12,1,34,0,w);}}
 case CATACLYSM->{while(emitted<3&&time>=emitted*.65){BossAudio.play("tank-ultimate");int wave=emitted++;double r=65+wave*48;add(TankEffects.ULT,x,y,(int)(r*2),0,1,0,0,w);add(TankEffects.WAVE,x,y,(int)(r*2),0,1,0,0,w);add(TankEffects.CRACK,x,y,(int)(r*2),0,1,0,0,w);for(int i=0;i<10;i++){double b=i*Math.PI/5+wave*.19;add(TankEffects.SPIKE,x+Math.cos(b)*r,y+Math.sin(b)*r,62,.15,.85,23,0,w);}Fx.shake(2,.15);}}
 }}
 void updateEffects(double dt,Player p,World w){elapsed+=dt;for(int i=effects.size()-1;i>=0;i--){Effect e=effects.get(i);e.age+=dt;double t=e.age-e.delay;if(t>=e.duration){effects.remove(i);continue;}if(t>=0&&!e.sounded){e.sounded=true;if(e.kind==TankEffects.IMPACT)BossAudio.play("tank-boulder");if(e.kind==TankEffects.SPIKE&&attack==Attack.STONEBREAKER)BossAudio.play("tank-spike");}if(t<0||!e.damage||e.hit||p.airborne())continue;double d=Math.hypot(p.x-e.x,p.y-e.y);boolean contact=e.kind==TankEffects.WAVE?Math.abs(d-e.radius*Math.min(1,t/.7))<18:t>=.12&&t<=.55&&d<=e.radius;if(contact&&clearLine(e.x,e.y,p.x,p.y,w)){p.damage(attackDamage(1),e.x,e.y);e.hit=true;}}}
 void clearEffects(){effects.clear();}
 @Override protected void warning(Graphics2D g,int cx,int cy){switch(attack){case HAMMER->circleWarning(g,cx,cy,105);case STONEBREAKER->{for(int k=-1;k<=1;k++)for(int i=0;i<4;i++){double a=angle()+k*.42,d=48+i*44;targetWarning(g,cx,cy,x+Math.cos(a)*d,y+Math.sin(a)*d,23,0);}}case RUSH->coneWarning(g,cx,cy,175,30);case BOULDERS->{for(int i=0;i<5;i++)targetWarning(g,cx,cy,bx(i),by(i),34,0);}case CATACLYSM->circleWarning(g,cx,cy,165);}}
 void drawEffectWarnings(Graphics2D g,int cx,int cy){for(Effect e:effects)if(e.kind==TankEffects.IMPACT&&e.damage&&e.age<e.delay)targetWarning(g,cx,cy,e.x,e.y,e.radius,e.age/e.delay);}
 void drawNewEffects(Graphics2D g,int cx,int cy){for(Effect e:effects)if(e.age>=e.delay)TankEffects.draw(g,e.kind,(e.age-e.delay)/e.duration,e.x-cx,e.y-cy,e.size,e.angle);}
}
