import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;

/** Bagani's five sword attacks, with authored sprite effects. */
final class FighterBoss extends ArenaBoss {
 private enum Attack { COMBO,DASH,CRESCENT,SPIN,ULT }
 private Attack attack;
 @Override protected int skillIndex(){return attack==null?-1:attack.ordinal();}

 private final ArrayList<Effect> effects=new ArrayList<>();
 private static final class Effect {int kind,size;double x,y,age,life,angle,speed;}
 private int cycle; private double elapsed,nextUltimate,nextTrail; private boolean stopped,wasBurning;
 FighterBoss(ForestRegion.Arena arena){super(arena,BossArt.Sheet.FIGHTER,BossIdentity.BAGANI,60);}
 boolean burning(){return health()<=maxHealth()*.6;}
 @Override protected BossArt.Sheet spriteSheet(){return burning()?BossArt.Sheet.BURNING:BossArt.Sheet.FIGHTER;}
 @Override protected double pursueSpeed(){return burning()?86:69;}
 @Override protected double attackRange(){return 145;}
 @Override protected int accent(){return 0xFF9045;}
 @Override protected double skillProgress(double progress){if(attack==Attack.COMBO)return (phaseTime()/.30)%1;if(attack==Attack.ULT)return (phaseTime()<1.63?(phaseTime()%1.15)/1.15:Math.min(1,(phaseTime()-1.63)/.72));return progress;}
 private double angle(){return Math.atan2(aimDy,aimDx);}
 @Override protected void planAttack(Player p){stopped=false;nextTrail=0;if(health()<=maxHealth()*.3&&elapsed>=nextUltimate){attack=Attack.ULT;nextUltimate=elapsed+18;}else attack=Attack.values()[cycle++%(burning()?4:2)];switch(attack){case COMBO->configure(.7,.95,1.7,BossArt.Anim.ATTACK);case DASH->configure(1,.55,1.8,BossArt.Anim.SKILL);case CRESCENT->configure(.8,.55,1.7,BossArt.Anim.POWER);case SPIN->configure(1,.85,1.8,BossArt.Anim.ATTACK);case ULT->configure(1.5,2.35,2,BossArt.Anim.SKILL);}}
 private void add(int kind,double px,double py,int size,double life,double a,double speed){if(effects.size()>=80)return;if(kind==FighterEffects.IMPACT)BossAudio.play("fighter-impact");Effect e=new Effect();e.kind=kind;e.x=px;e.y=py;e.size=size;e.life=life;e.angle=a;e.speed=speed;effects.add(e);}
 private void slash(Player p,World w,boolean heavy){BossAudio.play(heavy?"fighter-heavy":"fighter-slash");double r=heavy?115:94;add(heavy?FighterEffects.HEAVY:FighterEffects.SLASH,x+aimDx*42,y+aimDy*42-15,heavy?146:104,.45,angle(),0);if(!p.airborne()&&coneHit(p,w,r,.15,1))add(FighterEffects.IMPACT,p.x,p.y-12,54,.55,0,0);}
 private void dash(Player p,World w,double dt,int bit){if(stopped)return;if(window(bit<<4,0))BossAudio.play("fighter-dash");stopped=!chargeStraight(310*dt,w);if(phaseTime()>=nextTrail){nextTrail=phaseTime()+.10;add(FighterEffects.DASH,x,y-18,160,.35,angle(),0);add(FighterEffects.AFTER,x-aimDx*24,y-aimDy*24-22,120,.45,angle(),0);}if(!p.airborne()&&Math.hypot(p.x-x,p.y-y)<43&&clearLine(x,y,p.x,p.y,w)&&window(bit,0)){p.damage(attackDamage(1),x,y);add(FighterEffects.IMPACT,p.x,p.y-12,54,.5,0,0);}}
 @Override protected void strike(Player p,World w,double dt){double t=phaseTime();switch(attack){case COMBO->{if(window(1,.08))slash(p,w,false);if(window(2,.36))slash(p,w,false);if(window(4,.66))slash(p,w,true);}case DASH->dash(p,w,dt,1);case CRESCENT->{if(window(1,.12)){BossAudio.play("fighter-crescent");for(int i=-1;i<=1;i++){double a=angle()+i*.40;add(FighterEffects.CRESCENT,x+Math.cos(a)*32,y+Math.sin(a)*32,58,1.6,a,190);}add(FighterEffects.EMBER,x,y,130,.7,0,0);}}case SPIN->{if(window(1,.12)){BossAudio.play("fighter-spin");add(FighterEffects.SPIN,x,y,210,.8,0,0);add(FighterEffects.EMBER,x,y,220,.8,0,0);slamHit(p,w,105,1);}}case ULT->{if(t<.48)dash(p,w,dt,1);if(window(2,.55)){double dx=p.x-x,dy=p.y-y,d=Math.hypot(dx,dy);if(d>1){aimDx=dx/d;aimDy=dy/d;face(dx,dy);}stopped=false;}if(t>=1.15&&t<1.63)dash(p,w,dt,4);if(window(8,1.9)){BossAudio.play("fighter-ultimate");add(FighterEffects.ULT,x,y,290,.9,0,0);add(FighterEffects.HEAVY,x,y,160,.65,angle(),0);add(FighterEffects.EMBER,x,y,280,.9,0,0);slamHit(p,w,145,1);Fx.shake(3,.2);}}}}
 void updateEffects(double dt,Player p,World w){elapsed+=dt;if(burning()&&!wasBurning){wasBurning=true;BossAudio.play("fighter-transform");add(FighterEffects.AURA,x,y,170,1,0,0);add(FighterEffects.EMBER,x,y,180,1,0,0);}for(int i=effects.size()-1;i>=0;i--){Effect e=effects.get(i);e.age+=dt;if(e.age>=e.life){effects.remove(i);continue;}if(e.speed>0){double nx=e.x+Math.cos(e.angle)*e.speed*dt,ny=e.y+Math.sin(e.angle)*e.speed*dt;if(!inside(nx,ny,1.05)||!clearLine(e.x,e.y,nx,ny,w)){effects.remove(i);continue;}e.x=nx;e.y=ny;if(!p.airborne()&&Math.hypot(p.x-nx,p.y-ny)<25&&clearLine(nx,ny,p.x,p.y,w)){p.damage(attackDamage(1),nx,ny);effects.remove(i);add(FighterEffects.IMPACT,nx,ny,54,.5,0,0);}}}}
 void clearEffects(){effects.clear();wasBurning=false;}
 void drawEffects(Graphics2D g,int cx,int cy){for(Effect e:effects)FighterEffects.draw(g,e.kind,e.speed>0?(e.age*2)%1:e.age/e.life,e.x-cx,e.y-cy,e.size,e.angle);}
 void drawAura(Graphics2D g,int cx,int cy){if(alive()&&burning())FighterEffects.draw(g,FighterEffects.AURA,elapsed%1,x-cx,y-cy,145,0.0);}
 void drawExtraWarning(Graphics2D g,int cx,int cy){if(state()==State.STRIKE&&attack==Attack.ULT&&phaseTime()>=.55&&phaseTime()<1.15)coneWarning(g,cx,cy,170,35);if(state()==State.STRIKE&&attack==Attack.ULT&&phaseTime()>=1.63&&phaseTime()<1.9)circleWarning(g,cx,cy,145);}
 @Override protected void warning(Graphics2D g,int cx,int cy){switch(attack){case COMBO->coneWarning(g,cx,cy,115,162);case DASH,ULT->coneWarning(g,cx,cy,175,35);case CRESCENT->coneWarning(g,cx,cy,240,60);case SPIN->circleWarning(g,cx,cy,105);}}
}
