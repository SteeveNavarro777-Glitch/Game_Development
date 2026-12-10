import java.awt.Graphics2D;
import java.util.ArrayList;

/** Bagani chains short advances, heavy fire attacks and a two-pass charge. */
final class FighterBoss extends ArenaBoss {
    private enum Attack { COMBO,DASH,CRESCENT,SPIN,ULT }
    private static final Attack[] ATTACKS=Attack.values();
    private static final double DASH_REACH=205,SLASH_REACH=100,HEAVY_REACH=119,SPIN_REACH=115,ULT_REACH=146;
    private final ArrayList<Effect> effects=new ArrayList<>(42);
    private Attack attack;
    private int cycle;
    private double elapsed,nextUltimate,nextTrail;
    private boolean stopped,wasBurning;

    private static final class Effect {
        final int kind,size;
        final double life,angle,vx,vy;
        double x,y,px,py,age;
        Effect(int kind,double x,double y,int size,double life,double angle,double speed){
            this.kind=kind;this.x=px=x;this.y=py=y;this.size=size;this.life=life;this.angle=angle;
            vx=Math.cos(angle)*speed;vy=Math.sin(angle)*speed;
        }
    }

    FighterBoss(ForestRegion.Arena arena){super(arena,BossArt.Sheet.FIGHTER,BossIdentity.BAGANI);}
    boolean burning(){return health()*10<=maxHealth()*6;}
    @Override protected int skillIndex(){return attack==null?-1:attack.ordinal();}
    @Override protected int hazardCount(){return effects.size();}
    @Override protected BossArt.Sheet spriteSheet(){return isBurningBody()?BossArt.Sheet.BURNING:BossArt.Sheet.FIGHTER;}
    private boolean isBurningBody(){return alive()&&burning();}
    @Override protected double pursueSpeed(){return burning()?170:139;}
    @Override protected double attackRange(){return 167;}
    @Override protected int accent(){return 0xFF9045;}
    @Override protected double knockbackFactor(){return .19;}

    @Override protected void planAttack(Player player){
        stopped=false;nextTrail=0;
        if(health()*10<=maxHealth()*3&&elapsed>=nextUltimate){
            attack=Attack.ULT;nextUltimate=elapsed+11;
        }else{
            attack=ATTACKS[cycle++%(burning()?4:2)];
            if(attack==Attack.COMBO&&Math.hypot(player.x-x,player.y-y)>SLASH_REACH+10)attack=Attack.DASH;
        }
        double recovery=burning()?.36:.48;
        switch(attack){
            case COMBO -> configure(burning()?.43:.52,.89,recovery,BossArt.Anim.ATTACK);
            case DASH -> configure(burning()?.43:.54,.55,recovery+.05,BossArt.Anim.SKILL);
            case CRESCENT -> configure(.51,.53,recovery+.05,BossArt.Anim.POWER);
            case SPIN -> configure(.57,.72,recovery+.12,BossArt.Anim.ATTACK);
            case ULT -> configure(.89,1.88,.67,BossArt.Anim.ATTACK);
        }
    }
    @Override protected double skillProgress(double progress){
        if(attack==Attack.COMBO)return (progress*.89/.29)%1;
        if(attack==Attack.ULT)return clamp((progress*1.88-1.30)/.55);
        return progress;
    }

    private double angle(){return Math.atan2(aimDy,aimDx);}
    private void add(int kind,double x,double y,int size,double life,double angle,double speed){
        if(effects.size()>=48)return;
        if(kind==FighterEffects.IMPACT)BossAudio.play("fighter-impact");
        effects.add(new Effect(kind,x,y,size,life,angle,speed));
    }
    private void slash(Player player,World world,boolean heavy){
        BossAudio.play(heavy?"fighter-heavy":"fighter-slash");
        add(heavy?FighterEffects.HEAVY:FighterEffects.SLASH,x+aimDx*42,y+aimDy*42-14,heavy?155:111,.34,angle(),0);
        int damage=heavy||burning()?2:1;
        if(!player.airborne()&&coneHit(player,world,heavy?HEAVY_REACH:SLASH_REACH,.24,damage))
            add(FighterEffects.IMPACT,player.x,player.y-11,54,.42,0,0);
    }
    private void dash(Player player,World world,double dt,int bit,double start,double end,double reach){
        if(stopped||phaseTime()<start||phaseTime()-dt>=end)return;
        if(window(bit<<4,start))BossAudio.play("fighter-dash");
        double oldX=x,oldY=y;
        stopped=!chargeStraight(chargeTravel(reach,dt,start,end),world);
        if(phaseTime()>=nextTrail){
            nextTrail=phaseTime()+.073;
            add(FighterEffects.DASH,x,y-16,156,.21,angle(),0);
            add(FighterEffects.AFTER,oldX-aimDx*15,oldY-aimDy*15-21,105,.28,angle(),0);
        }
        if(!player.airborne()&&java.awt.geom.Line2D.ptSegDist(oldX,oldY,x,y,player.x,player.y)<38
                &&clearLine(x,y,player.x,player.y,world)&&window(bit,start)){
            player.damage(attackDamage(2),x,y);
            add(FighterEffects.IMPACT,player.x,player.y-11,54,.38,0,0);
        }
    }
    private void combo(Player player,World world,double dt){
        if(window(8,.24)||window(16,.54))lockAim(player);
        double time=phaseTime();
        if(time<.12)chargeStraight(chargeTravel(18,dt,0,.12),world);
        else if(time>=.31&&time<.41)chargeStraight(chargeTravel(21,dt,.31,.41),world);
        else if(time>=.59&&time<.71)chargeStraight(chargeTravel(27,dt,.59,.71),world);
        if(window(1,.12))slash(player,world,false);
        if(window(2,.41))slash(player,world,false);
        if(window(4,.71))slash(player,world,true);
    }
    @Override protected void strike(Player player,World world,double dt){
        switch(attack){
            case COMBO -> combo(player,world,dt);
            case DASH -> dash(player,world,dt,1,0,.51,DASH_REACH);
            case CRESCENT -> {
                if(!window(1,.105))return;
                BossAudio.play("fighter-crescent");
                for(int i=-2;i<=2;i++){
                    double heading=angle()+i*.23;
                    add(FighterEffects.CRESCENT,x+Math.cos(heading)*32,y+Math.sin(heading)*32,56,1.4,heading,235);
                }
                add(FighterEffects.EMBER,x,y,126,.58,0,0);
            }
            case SPIN -> {
                if(!window(1,.14))return;
                BossAudio.play("fighter-spin");
                add(FighterEffects.SPIN,x,y,232,.64,0,0);
                add(FighterEffects.EMBER,x,y,226,.68,0,0);
                slamHit(player,world,SPIN_REACH,2);
            }
            case ULT -> {
                dash(player,world,dt,1,.04,.43,187);
                if(window(2,.49)){lockAim(player);stopped=false;nextTrail=0;}
                dash(player,world,dt,4,.88,1.28,192);
                if(!window(8,1.59))return;
                BossAudio.play("fighter-ultimate");
                add(FighterEffects.ULT,x,y,296,.82,0,0);
                add(FighterEffects.EMBER,x,y,284,.77,0,0);
                slamHit(player,world,ULT_REACH,3);Fx.shake(3,.2);
            }
        }
    }

    @Override protected void saveEffectPositions(){for(Effect e:effects){e.px=e.x;e.py=e.y;}}
    @Override protected void updateEffects(double dt,Player player,World world){
        elapsed+=dt;
        if(burning()&&!wasBurning){
            wasBurning=true;BossAudio.play("fighter-transform");
            add(FighterEffects.AURA,x,y,171,.8,0,0);add(FighterEffects.EMBER,x,y,174,.83,0,0);
        }
        for(int i=effects.size()-1;i>=0;i--){
            Effect effect=effects.get(i);
            effect.age+=dt;
            if(effect.age>=effect.life){effects.remove(i);continue;}
            if(effect.kind!=FighterEffects.CRESCENT)continue;
            double nx=effect.x+effect.vx*dt,ny=effect.y+effect.vy*dt;
            if(!withinArena(nx,ny,1.12)||clearFraction(effect.x,effect.y,nx,ny,6,world)<1){effects.remove(i);continue;}
            boolean contact=java.awt.geom.Line2D.ptSegDist(effect.x,effect.y,nx,ny,player.x,player.y)<20;
            if(contact&&!player.airborne()&&clearLine(nx,ny,player.x,player.y,world)){
                player.damage(attackDamage(2),effect.x-effect.vx*.08,effect.y-effect.vy*.08);
                effects.remove(i);add(FighterEffects.IMPACT,nx,ny,54,.43,0,0);
            }else{effect.x=nx;effect.y=ny;}
        }
    }
    @Override protected void clearEffects(){effects.clear();wasBurning=false;}

    @Override protected void drawEffects(Graphics2D g,int cx,int cy,double blend){
        for(Effect effect:effects){
            double progress=effect.kind==FighterEffects.CRESCENT?(effect.age*2.4)%1:effect.age/effect.life;
            FighterEffects.draw(g,effect.kind,progress,lerp(effect.px,effect.x,blend)-cx,
                    lerp(effect.py,effect.y,blend)-cy-(effect.kind==FighterEffects.CRESCENT?9:0),effect.size,effect.angle);
        }
    }
    @Override protected void drawEffectWarnings(Graphics2D g,int cx,int cy,double blend){
        if(burning())FighterEffects.draw(g,FighterEffects.AURA,elapsed%1,
                lerp(px,x,blend)-cx,lerp(py,y,blend)-cy,142,0.0);
        if(state()!=State.STRIKE)return;
        double time=phaseTime();
        if(attack==Attack.ULT){
            if(time>=.49&&time<.88)coneWarning(g,cx,cy,224,24);
            if(time>=1.28&&time<1.59)targetWarning(g,cx,cy,x,y,ULT_REACH,(time-1.28)/.31);
        }else if(attack==Attack.COMBO){
            if(time>=.24&&time<.41)coneWarning(g,cx,cy,SLASH_REACH+21,152);
            if(time>=.54&&time<.71)coneWarning(g,cx,cy,HEAVY_REACH+27,152);
        }
    }
    @Override protected void warning(Graphics2D g,int cx,int cy){
        switch(attack){
            case COMBO -> coneWarning(g,cx,cy,SLASH_REACH+18,152);
            case DASH,ULT -> coneWarning(g,cx,cy,DASH_REACH+28,24);
            case CRESCENT -> coneWarning(g,cx,cy,230,58);
            case SPIN -> circleWarning(g,cx,cy,SPIN_REACH);
        }
    }
}
