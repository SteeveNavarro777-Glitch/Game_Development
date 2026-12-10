import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;

/** Bugta guards the front and controls the floor with staggered earth attacks. */
final class TankBoss extends ArenaBoss {
    private enum Attack { HAMMER, STONEBREAKER, RUSH, BOULDERS, CATACLYSM }
    private static final Attack[] ATTACKS=Attack.values();
    private static final double HAMMER_RADIUS=106, RUSH_LENGTH=194, SPIKE_RADIUS=23,
            BOULDER_RADIUS=34, WAVE_TIME=.52;
    private final ArrayList<Effect> effects=new ArrayList<>(64);
    private Attack attack;
    private int cycle,emitted;
    private double elapsed,nextUltimate,nextTrail;
    private boolean stopped;

    private static final class Effect {
        final double x,y,delay,duration,radius,angle;
        final int kind,size,damage;
        double age;
        boolean hit,sounded;
        Effect(int kind,double x,double y,int size,double delay,double duration,double radius,double angle,int damage){
            this.kind=kind;this.x=x;this.y=y;this.size=size;this.delay=delay;this.duration=duration;
            this.radius=radius;this.angle=angle;this.damage=damage;
        }
        double localTime(){return age-delay;}
    }

    TankBoss(ForestRegion.Arena arena){super(arena,BossArt.Sheet.TANK,BossIdentity.BUGTA);}
    @Override protected int skillIndex(){return attack==null?-1:attack.ordinal();}
    @Override protected int hazardCount(){return effects.size();}
    @Override protected double pursueSpeed(){return belowHalf()?101:82;}
    @Override protected double attackRange(){return 158;}
    @Override protected int accent(){return 0xFFD34F;}
    @Override protected double knockbackFactor(){return .12;}
    @Override protected int damageTaken(int amount,double fx,double fy){
        boolean canBrace=state()==State.DORMANT||state()==State.CHASE||state()==State.WINDUP&&attack==Attack.RUSH;
        return canBrace&&ShieldGuard.faces(facing(),fx-x,fy-y,.55)?Math.max(1,amount/2):amount;
    }

    @Override protected void planAttack(Player p){
        emitted=0;stopped=false;nextTrail=0;
        if(health()*10<=maxHealth()*3&&elapsed>=nextUltimate){
            attack=Attack.CATACLYSM;nextUltimate=elapsed+12;
        }else{
            attack=ATTACKS[cycle++%(health()*10<=maxHealth()*6?4:2)];
            if(attack==Attack.HAMMER&&Math.hypot(p.x-x,p.y-y)>HAMMER_RADIUS-1)attack=Attack.RUSH;
        }
        switch(attack){
            case HAMMER -> configure(.64,.61,.60,BossArt.Anim.ATTACK);
            case STONEBREAKER -> configure(.72,.71,.58,BossArt.Anim.SKILL);
            case RUSH -> configure(.72,.64,.65,BossArt.Anim.WALK);
            case BOULDERS -> configure(.78,1.02,.63,BossArt.Anim.POWER);
            case CATACLYSM -> configure(1.02,1.68,.81,BossArt.Anim.POWER);
        }
    }

    @Override protected double skillProgress(double progress){
        if(attack==Attack.HAMMER)return clamp(progress*1.3+.21);
        return progress;
    }

    @Override protected void strike(Player p,World world,double dt){
        switch(attack){
            case HAMMER -> {
                if(!window(1,.09))return;
                BossAudio.play("tank-hammer");
                add(TankEffects.HAMMER,x,y,144,0,.60,0,0,0,world);
                add(TankEffects.CRACK,x,y,216,0,.82,0,0,0,world);
                addWave(HAMMER_RADIUS,1,world);Fx.shake(2,.16);
            }
            case STONEBREAKER -> {
                if(!window(1,.08))return;
                double angle=aimAngle();
                for(int lane=-1;lane<=1;lane++)for(int step=0;step<4;step++){
                    double a=angle+lane*.40,distance=46+step*39;
                    double sx=x+Math.cos(a)*distance,sy=y+Math.sin(a)*distance,delay=.09+step*.115;
                    add(TankEffects.CRACK,sx,sy,76,delay,.63,0,0,0,world);
                    add(TankEffects.SPIKE,sx,sy,67,delay,.64,SPIKE_RADIUS,0,1,world);
                    add(TankEffects.DUST,sx,sy,74,delay,.53,0,0,0,world);
                }
            }
            case RUSH -> rush(p,world,dt);
            case BOULDERS -> {
                if(!window(1,.035))return;
                for(int i=0;i<5;i++){
                    double sx=boulderX(i),sy=boulderY(i),delay=i*.105;
                    add(TankEffects.BOULDER,sx,sy,139,delay,.43,0,0,0,world);
                    add(TankEffects.IMPACT,sx,sy,90,delay+.43,.67,BOULDER_RADIUS,0,2,world);
                }
            }
            case CATACLYSM -> {
                while(emitted<3&&phaseTime()>=.12+emitted*.47){
                    BossAudio.play("tank-ultimate");
                    double radius=84+emitted*38;
                    emitted++;
                    add(TankEffects.ULT,x,y,(int)(radius*2),0,.75,0,0,0,world);
                    addWave(radius,2,world);
                    Fx.shake(2.5,.16);
                }
            }
        }
    }

    private void rush(Player player,World world,double dt){
        if(stopped)return;
        if(window(4,0))BossAudio.play("tank-rush");
        stopped=!chargeStraight(chargeTravel(RUSH_LENGTH,dt,0,.62),world);
        if(phaseTime()>=nextTrail){
            nextTrail=phaseTime()+.10;
            add(TankEffects.RUSH,x,y,134,0,.39,0,aimAngle(),0,world);
            add(TankEffects.DUST,x-aimDx*22,y-aimDy*22,82,0,.55,0,0,0,world);
        }
        if(!player.airborne()&&Math.hypot(player.x-x,player.y-y)<33
                &&clearLine(x,y,player.x,player.y,world)&&window(2,0)){
            player.damage(attackDamage(2),x,y);
            add(TankEffects.IMPACT,x,y,94,0,.58,0,0,0,world);
        }
    }

    private double aimAngle(){return Math.atan2(aimDy,aimDx);}
    private double boulderX(int i){return aimX+(i==0?0:Math.cos(i*Math.PI/2)*62);}
    private double boulderY(int i){return aimY+(i==0?0:Math.sin(i*Math.PI/2)*62);}
    private void addWave(double radius,int damage,World world){
        add(TankEffects.WAVE,x,y,(int)(radius*2+22),0,WAVE_TIME,radius,0,damage,world);
    }
    private void add(int kind,double sx,double sy,int size,double delay,double duration,double radius,double angle,int damage,World world){
        if(effects.size()<72&&withinArena(sx,sy,1.03)&&!world.blocked(new Rectangle2D.Double(sx-2,sy-2,4,4)))
            effects.add(new Effect(kind,sx,sy,size,delay,duration,radius,angle,damage));
    }

    @Override protected void updateEffects(double dt,Player player,World world){
        elapsed+=dt;
        for(int i=effects.size()-1;i>=0;i--){
            Effect effect=effects.get(i);
            effect.age+=dt;
            double local=effect.localTime();
            if(local>=effect.duration){effects.remove(i);continue;}
            if(local<0)continue;
            if(!effect.sounded){
                effect.sounded=true;
                if(effect.kind==TankEffects.IMPACT&&effect.damage>0)BossAudio.play("tank-boulder");
                if(effect.kind==TankEffects.SPIKE&&i%3==0)BossAudio.play("tank-spike");
            }
            if(effect.damage==0||effect.hit||player.airborne())continue;
            double distance=Math.hypot(player.x-effect.x,player.y-effect.y);
            boolean contact=effect.kind==TankEffects.WAVE
                    ?Math.abs(distance-effect.radius*(local/WAVE_TIME))<12
                    :local>=.055&&local<.32&&distance<=effect.radius;
            if(contact&&clearLine(effect.x,effect.y,player.x,player.y,world)){
                effect.hit=true;player.damage(attackDamage(effect.damage),effect.x,effect.y);
            }
        }
    }
    @Override protected void clearEffects(){effects.clear();}

    @Override protected void warning(Graphics2D g,int cx,int cy){
        switch(attack){
            case HAMMER -> circleWarning(g,cx,cy,HAMMER_RADIUS);
            case RUSH -> coneWarning(g,cx,cy,RUSH_LENGTH+30,28);
            case BOULDERS -> {
                for(int i=0;i<5;i++)targetWarning(g,cx,cy,boulderX(i),boulderY(i),BOULDER_RADIUS,warningProgress());
            }
            case STONEBREAKER -> coneWarning(g,cx,cy,174,67);
            case CATACLYSM -> circleWarning(g,cx,cy,160);
        }
    }
    @Override protected void drawEffectWarnings(Graphics2D g,int cx,int cy,double blend){
        for(Effect effect:effects){
            if(effect.delay>0&&effect.localTime()<0&&effect.damage>0)
                targetWarning(g,cx,cy,effect.x,effect.y,effect.radius,effect.age/effect.delay);
            if(effect.kind==TankEffects.CRACK||effect.kind==TankEffects.WAVE)drawEffect(g,cx,cy,effect);
        }
    }
    @Override protected void drawEffects(Graphics2D g,int cx,int cy,double blend){
        for(Effect effect:effects)if(effect.kind!=TankEffects.CRACK&&effect.kind!=TankEffects.WAVE)drawEffect(g,cx,cy,effect);
    }
    private static void drawEffect(Graphics2D g,int cx,int cy,Effect effect){
        double local=effect.localTime();
        if(local<0)return;
        int y=(int)Math.round(effect.y)-cy;
        if(effect.kind==TankEffects.BOULDER)y-=(int)Math.round(56*(1-clamp(local/effect.duration)));
        TankEffects.draw(g,effect.kind,local/effect.duration,effect.x-cx,y,effect.size,effect.angle);
    }
}
