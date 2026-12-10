/* FILE PURPOSE: ARENA BOSS ABSTRACTION | Leashed encounters, explicit attack phases, bounded hazards and cached authored animation.
 * Course examples: inheritance, polymorphism, enums, lists and encapsulation; docs/CODE_GUIDE.md.
 */
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Bosses share safe lifecycle and collision, while concrete subclasses choose their attacks. */
abstract class ArenaBoss extends Enemy {
    enum State { DORMANT, CHASE, WINDUP, STRIKE, SUMMON, RECOVER, RETURN, DEAD }
    private static final double SUMMON_WINDUP=.9;
    private static final BasicStroke WARNING_DARK=new BasicStroke(4),WARNING_EDGE=new BasicStroke(2),WARNING_CORE=new BasicStroke(1);
    private static final Color WARNING_SHADOW=new Color(20,12,25,210),WARNING_LIGHT=new Color(255,250,220);
    private static final int[][] SUMMON_OFFSETS={{0,-96},{96,0},{0,96},{-96,0},
            {-116,-82},{116,-82},{116,82},{-116,82}};
    protected final ForestRegion.Arena arena;
    protected final double homeX,homeY;
    private final int hall;
    private final BossArt.Sheet sheet;
    final BossIdentity identity;
    private Enemy ally,pendingAlly;
    private int minionVariant=-1;
    private boolean calledMinion;
    private double summonX,summonY;
    private State phase=State.DORMANT;
    private Player.Dir direction=Player.Dir.DOWN;
    private double walkDistance,velocityX,velocityY,gait;
    protected int skillIndex(){return -1;}
    protected double skillProgress(double progress){return progress;}
    protected abstract int hazardCount();
    protected abstract void updateEffects(double dt,Player player,World world);
    protected abstract void clearEffects();
    protected abstract void drawEffects(Graphics2D g,int cx,int cy,double blend);
    protected void drawEffectWarnings(Graphics2D g,int cx,int cy,double blend){}
    protected void saveEffectPositions(){}
    private boolean active,introSoundPlayed,summonRecovery;
    private int attacks,hitMask;
    private double clock,cooldown=.8,warnDuration,strikeDuration,recoveryDuration;
    protected double aimX,aimY,aimDx,aimDy;
    private BossArt.Anim attackAnimation=BossArt.Anim.ATTACK;
    // [BLOCK: BOSS COMPOSITION] ArenaBoss.ArenaBoss - Bind one immutable clearing, authored art kind and quest identity.
    protected ArenaBoss(ForestRegion.Arena arena,BossArt.Sheet sheet,BossIdentity identity){
        super((arena.c()+.5)*World.T,(arena.r()+.5)*World.T,identity.health,-2);
        this.arena=arena;this.sheet=sheet;this.identity=identity;homeX=x;homeY=y;hall=TankPortal.roomIndex(x,y);
    }
    // [BLOCK: ENCAPSULATION] ArenaBoss.arenaId - Read the assigned clearing number.
    final int arenaId(){return arena.id();}
    // [BLOCK: ENCAPSULATION] ArenaBoss.questId - Read the one-time defeat quest key.
    final String questId(){return identity.questId;}
    // [BLOCK: ENCAPSULATION] ArenaBoss.bossName - Read the display name used by the boss HUD.
    final String bossName(){return identity.name();}
    private String sound(String event){return identity.name().toLowerCase(java.util.Locale.ROOT)+event;}
    final void playRematch(){
        introSoundPlayed=true;
        GameSfx.play(sound("_rematch"));
    }
    // [BLOCK: OOP OVERRIDING] ArenaBoss.coinReward - Give each authored villain a deterministic premium reward.
    @Override final int coinReward(){return 20+arena.id()*5;}
    // [BLOCK: ENCAPSULATION] ArenaBoss.engaged - Report a living encounter with Agyu inside its arena.
    final boolean engaged(){return active&&alive();}
    final boolean playerInRange(Player player){
        if(!player.alive())return false;
        return withinArena(player.x,player.y,1.24);
    }
    final void enableRematchMinion(int variant){minionVariant=variant;}
    final boolean belowHalf(){return health()<=maxHealth()/2;}
    final boolean hasAlly(){return ally!=null&&ally.alive()&&!ally.removable();}
    final String allyName(){
        if(!hasAlly())return null;
        return ally instanceof BossMinion minion?minion.kind.title:null;
    }
    final boolean summonAlly(Enemy minion){
        if(!engaged()||hasAlly())return false;
        ally=pendingAlly=minion;return true;
    }
    final Enemy takeSummon(){
        Enemy summon=pendingAlly;pendingAlly=null;
        return engaged()?summon:null;
    }
    // [BLOCK: ENCAPSULATION] ArenaBoss.state - Expose the current attack phase without allowing mutation.
    final State state(){return phase;}
    // [BLOCK: ENCAPSULATION] ArenaBoss.phaseTime - Read elapsed simulation time in the current phase.
    final double phaseTime(){return clock;}
    // [BLOCK: ENCAPSULATION] ArenaBoss.attackNumber - Read the deterministic attack-cycle index.
    final int attackNumber(){return attacks;}
    // [BLOCK: ENCAPSULATION] ArenaBoss.facing - Read the authored facing selected for the current move.
    final Player.Dir facing(){return direction;}
    protected BossArt.Sheet spriteSheet(){return sheet;}
    protected int hoverHeight(double time){return 0;}
    protected int damageTaken(int amount,double fromX,double fromY){return amount;}
    // [BLOCK: OOP CONTRACT] ArenaBoss.speed - Supply the concrete boss pursuit speed through Enemy's abstraction.
    @Override protected final double speed(){return pursueSpeed();}
    // [BLOCK: OOP CONTRACT] ArenaBoss.contactDamage - Boss contact alone causes no damage; attack windows own every hit.
    @Override protected final int contactDamage(){return 0;}
    // [BLOCK: OOP ABSTRACTION] ArenaBoss.pursueSpeed - Require a concrete pursuit pace.
    protected abstract double pursueSpeed();
    // [BLOCK: OOP ABSTRACTION] ArenaBoss.attackRange - Require a concrete attack-selection range.
    protected abstract double attackRange();
    // [BLOCK: OOP ABSTRACTION] ArenaBoss.accent - Require the concrete attack-warning palette.
    protected abstract int accent();
    // [BLOCK: OOP ABSTRACTION] ArenaBoss.planAttack - Choose the next telegraphed attack and timing.
    protected abstract void planAttack(Player player);
    // [BLOCK: OOP ABSTRACTION] ArenaBoss.strike - Resolve concrete attack windows during the active phase.
    protected abstract void strike(Player player,World world,double dt);
    // [BLOCK: OOP ABSTRACTION] ArenaBoss.warning - Draw the concrete locked attack footprint.
    protected abstract void warning(Graphics2D g,int cx,int cy);
    // [BLOCK: OOP DEFAULT] ArenaBoss.preferredDistance - Choose the pursuit stopping distance.
    protected double preferredDistance(){return 48;}
    // [BLOCK: OOP DEFAULT] ArenaBoss.retreats - Select whether this archetype backs away while recovering its spacing.
    protected boolean retreats(){return false;}
    protected double repositionTime(){return .19;}
    // [BLOCK: OOP DEFAULT] ArenaBoss.knockbackFactor - Keep spear impacts visible without throwing a boss outside its arena.
    protected double knockbackFactor(){return .28;}
    // [BLOCK: COLLISION SHAPE] ArenaBoss.feetBox - Keep boss feet compatible with the arena's collision-safe routes.
    @Override Rectangle2D.Double feetBox(){return new Rectangle2D.Double(x-13,y-12,26,12);}
    // [BLOCK: AUTHORED BODY HITBOX] ArenaBoss.hurtBox - Match the substantial authored boss torso.
    @Override Rectangle2D.Double hurtBox(){return new Rectangle2D.Double(x-24,y-73,48,73);}
    // [BLOCK: DEATH LIFECYCLE] ArenaBoss.removable - Let every authored death frame finish before removal.
    @Override boolean removable(){return !alive()&&deathTime>=1.2;}
    @Override void savePrev(){super.savePrev();saveEffectPositions();}
    // [BLOCK: CONTROLLED DAMAGE] ArenaBoss.damage - Reuse validated Enemy health and one-time reward handling with restrained knockback.
    @Override public void damage(int amount,double fromX,double fromY){
        if(amount<=0||!alive())return;
        int previous=health();
        super.damage(damageTaken(amount,fromX,fromY),fromX,fromY);kbx*=knockbackFactor();kby*=knockbackFactor();
        if(GameSfx.active()){
            if(!alive())GameSfx.play(sound("_defeat"));
            else if(previous*10>maxHealth()*3&&health()*10<=maxHealth()*3)GameSfx.play(sound("_phase_30"));
            else if(previous*10>maxHealth()*6&&health()*10<=maxHealth()*6)GameSfx.play(sound("_phase_60"));
        }
        if(!alive()){phase=State.DEAD;clock=deathTime=0;disengage();}
    }
    // [BLOCK: TIMED STATE MACHINE] ArenaBoss.update - Subdivide coarse simulation, leash the encounter and preserve explicit warning/strike/recovery phases.
    @Override final void update(double dt,Player player,World world,int[][] flow){
        refreshNightPower(world);
        if(dt<=0||!Double.isFinite(dt))return;
        if(!alive()){t+=dt;deathTime+=dt;clock+=dt;return;}
        double elapsed=Math.min(dt,2);
        boolean present=playerInRange(player);
        if(!present&&phase==State.DORMANT){
            t+=elapsed;flash=Math.max(0,flash-elapsed);kbx=kby=0;return;
        }
        int ticks=Math.max(1,(int)Math.ceil(elapsed*60));
        double step=elapsed/ticks;
        for(int i=0;i<ticks&&alive();i++)tick(step,present,player,world);
    }
    // [BLOCK: ENCOUNTER SIMULATION] ArenaBoss.tick - Advance one bounded gameplay slice and resolve attack windows exactly once.
    private void tick(double dt,boolean present,Player player,World world){
        t+=dt;flash=Math.max(0,flash-dt);
        if(!present||!player.alive()){
            if(active){disengage();phase=State.RETURN;clock=0;hitMask=0;cooldown=.8;}
            kbx=kby=0;
            if(Math.hypot(homeX-x,homeY-y)>1){
                phase=State.RETURN;face(homeX-x,homeY-y);
                steer(homeX-x,homeY-y,Math.min(108,Math.hypot(homeX-x,homeY-y)*9),dt,world);
            }else{phase=State.DORMANT;clock=0;velocityX=velocityY=gait=0;}
            return;
        }
        if(!active){
            active=true;phase=State.CHASE;clock=0;cooldown=.8;
            if(!introSoundPlayed){introSoundPlayed=true;GameSfx.play(sound("_intro"));}
        }
        if(kbx!=0||kby!=0){
            double knockX=kbx*dt,knockY=kby*dt,decay=Math.exp(-10*dt);
            kbx*=decay;kby*=decay;move(knockX,knockY,world);
            if(Math.abs(kbx)+Math.abs(kby)<.05)kbx=kby=0;
        }
        updateEffects(dt,player,world);
        clock+=dt;cooldown=Math.max(0,cooldown-dt);
        if(phase==State.CHASE){
            double dx=player.x-x,dy=player.y-y,distance=Math.hypot(dx,dy);
            if(minionVariant>=0&&cooldown<=0&&belowHalf()&&!calledMinion&&!hasAlly()&&prepareSummon(player,world)){
                phase=State.SUMMON;clock=0;velocityX=velocityY=gait=0;return;
            }
            if(cooldown<=0&&distance<=attackRange()){
                attacks++;hitMask=0;summonRecovery=false;lockAim(player);
                planAttack(player);BossAudio.play(identity.questId+"-charge");
                phase=State.WINDUP;clock=0;velocityX=velocityY=gait=0;
            }else pursue(dx,dy,distance,dt,world);
        }else if(phase==State.SUMMON){
            if(clock>=SUMMON_WINDUP)finishSummon(world);
        }else if(phase==State.WINDUP){
            if(clock<warnDuration*.55)trackWindup(player);
            if(clock>=warnDuration){clock-=warnDuration;phase=State.STRIKE;}
        }else if(phase==State.STRIKE){
            strike(player,world,dt);
            if(clock>=strikeDuration){clock-=strikeDuration;phase=State.RECOVER;}
        }else if(phase==State.RECOVER&&clock>=recoveryDuration){phase=State.CHASE;clock=0;cooldown=repositionTime();}
    }
    private void disengage(){
        active=false;velocityX=velocityY=gait=0;clearEffects();ally=pendingAlly=null;
    }
    protected void trackWindup(Player player){}

    protected final void lockAim(Player player){
        aimX=player.x;aimY=player.y;
        double dx=aimX-x,dy=aimY-y,distance=Math.hypot(dx,dy);
        aimDx=distance>.1?dx/distance:0;aimDy=distance>.1?dy/distance:1;
        face(aimDx,aimDy);
    }

    private void pursue(double dx,double dy,double distance,double dt,World world){
        double speed=pursueSpeed()*pursuitMultiplier(),preferred=preferredDistance();
        if(retreats()&&distance>1&&distance<preferred+30){
            double separation=Math.max(-1,Math.min(1,(distance-preferred)/38));
            double flank=(attacks%2==0)?.56:-.56;
            steer(dx*separation-dy*flank,dy*separation+dx*flank,speed,dt,world);
            face(dx,dy);
        }else{
            double pace=Math.max(0,Math.min(speed,(distance-preferred)*9));
            steer(dx,dy,pace,dt,world);
            face(pace>0?velocityX:dx,pace>0?velocityY:dy);
        }
    }
    private boolean prepareSummon(Player player,World world){
        double best=Double.POSITIVE_INFINITY;
        for(int[] offset:SUMMON_OFFSETS){
            double sx=homeX+offset[0],sy=homeY+offset[1];
            double distance=Math.hypot(sx-player.x,sy-player.y),score=Math.abs(distance-114);
            if(score>=best||distance<66||Math.hypot(sx-x,sy-y)<54
                    ||world.blocked(new Rectangle2D.Double(sx-9,sy-8,18,8)))continue;
            best=score;summonX=sx;summonY=sy;
        }
        return Double.isFinite(best);
    }
    private void finishSummon(World world){
        if(!world.blocked(new Rectangle2D.Double(summonX-9,summonY-8,18,8))){
            BossMinion minion=new BossMinion(this,BossMinion.forBoss(identity,minionVariant),summonX,summonY);
            if(summonAlly(minion))calledMinion=true;
        }
        attackAnimation=BossArt.Anim.POWER;
        summonRecovery=true;
        phase=State.RECOVER;clock=0;recoveryDuration=.86;
    }
    // [BLOCK: LOCKED ATTACK PLAN] ArenaBoss.configure - Store attack durations and the authored body animation before warning begins.
    protected final void configure(double warning,double active,double recovery,BossArt.Anim animation){
        warnDuration=warning;strikeDuration=active;recoveryDuration=recovery;attackAnimation=animation;
    }
    // [BLOCK: ONCE PER WINDOW] ArenaBoss.window - Claim one named active hit window once, even during coarse updates.
    protected final boolean window(int bit,double threshold){
        if(clock<threshold||(hitMask&bit)!=0)return false;hitMask|=bit;return true;
    }
    // [BLOCK: ELLIPTICAL LEASH] ArenaBoss.inside - Test an arena-relative point with a configurable activation margin.
    final boolean inside(double px,double py,double factor){
        double dx=(px-homeX)/((arena.rx()-.8)*World.T*factor),dy=(py-homeY)/((arena.ry()-.8)*World.T*factor);
        return dx*dx+dy*dy<=1;
    }
    protected final boolean withinArena(double x,double y,double margin){
        return hall>=0?TankPortal.roomIndex(x,y)==hall:inside(x,y,margin);
    }
    protected final void face(double dx,double dy){
        if(Math.abs(dx)+Math.abs(dy)<.1)return;
        boolean horizontal=direction==Player.Dir.LEFT||direction==Player.Dir.RIGHT;
        direction=Math.abs(dx)>Math.abs(dy)*(horizontal?.83:1.18)
                ?(dx<0?Player.Dir.LEFT:Player.Dir.RIGHT):(dy<0?Player.Dir.UP:Player.Dir.DOWN);
    }
    private void steer(double dx,double dy,double speed,double dt,World world){
        double scale=speed/Math.max(1,Math.hypot(dx,dy)),response=1-Math.exp(-18*dt);
        velocityX+=(dx*scale-velocityX)*response;
        velocityY+=(dy*scale-velocityY)*response;
        double oldX=x,oldY=y;
        move(velocityX*dt,velocityY*dt,world);
        double distance=Math.hypot(x-oldX,y-oldY);
        walkDistance+=distance;
        gait+=(distance/dt-gait)*response;
    }
    // [BLOCK: SWEPT BOSS COLLISION] ArenaBoss.move - Subdivide travel into at most three-pixel axis steps and retain the arena leash.
    protected final void move(double mx,double my,World world){
        int steps=Math.max(1,(int)Math.ceil(Math.max(Math.abs(mx),Math.abs(my))/3));double dx=mx/steps,dy=my/steps;
        for(int i=0;i<steps;i++){
            if(dx!=0){double old=x;x+=dx;if(!withinArena(x,y,.96)||world.blocked(feetBox())){x=old;dx=0;}}
            if(dy!=0){double old=y;y+=dy;if(!withinArena(x,y,.96)||world.blocked(feetBox())){y=old;dy=0;}}
            if(dx==0&&dy==0)break;
        }
    }
    protected final double chargeTravel(double total,double dt,double start,double end){
        double before=clamp((clock-dt-start)/(end-start)),after=clamp((clock-start)/(end-start));
        return total*(easeCharge(after)-easeCharge(before));
    }
    private static double easeCharge(double p){return .35*p+.65*p*p*(3-2*p);}
    protected static double clamp(double progress){return Math.max(0,Math.min(1,progress));}
    protected final boolean chargeStraight(double travel,World world){
        int steps=Math.max(1,(int)Math.ceil(travel/3));
        double dx=aimDx*travel/steps,dy=aimDy*travel/steps;
        for(int i=0;i<steps;i++){
            double previousX=x,previousY=y;x+=dx;y+=dy;
            if(!withinArena(x,y,.96)||world.blocked(feetBox())){
                x=previousX;y=previousY;return false;
            }
        }
        return true;
    }
    static boolean clearLine(double ax,double ay,double bx,double by,World world){
        return clearFraction(ax,ay,bx,by,2,world)==1;
    }
    protected static double clearFraction(double ax,double ay,double bx,double by,int width,World world){
        int steps=Math.max(1,(int)Math.ceil(Math.hypot(bx-ax,by-ay)/3));
        Rectangle2D.Double box=new Rectangle2D.Double(0,0,width,width);
        for(int i=1;i<=steps;i++){
            double q=i/(double)steps;
            box.x=ax+(bx-ax)*q-width*.5;box.y=ay+(by-ay)*q-width*.5;
            if(world.blocked(box))return (i-1)/(double)steps;
        }
        return 1;
    }
    protected final boolean coneHit(Player player,World world,double radius,double cosine,int damage){
        double dx=player.x-x,dy=player.y-y,length=Math.hypot(dx,dy);
        if(length>radius||(length>=1&&(dx*aimDx+dy*aimDy)/length<cosine)||!clearLine(x,y,player.x,player.y,world))return false;
        player.damage(attackDamage(damage),x,y);return true;
    }
    protected final void slamHit(Player player,World world,double radius,int damage){
        if(!player.airborne()&&Math.hypot(player.x-x,player.y-y)<=radius&&clearLine(x,y,player.x,player.y,world))
            player.damage(attackDamage(damage),x,y);
    }
    protected final void coneWarning(Graphics2D g,int cx,int cy,double radius,double sweep){
        double center=Math.toDegrees(Math.atan2(-aimDy,aimDx));
        var shape=new Arc2D.Double(x-cx-radius,y-cy-radius,radius*2,radius*2,center-sweep/2,sweep,Arc2D.PIE);
        g.setColor(new Color(accent()|0x33000000,true));g.fill(shape);warningOutline(g,shape);
    }
    protected final void circleWarning(Graphics2D g,int cx,int cy,double radius){
        targetWarning(g,cx,cy,x,y,radius,warningProgress());
    }
    protected final double warningProgress(){return clamp(clock/warnDuration);}
    protected final void warningOutline(Graphics2D g,java.awt.Shape shape){
        g.setStroke(WARNING_DARK);g.setColor(WARNING_SHADOW);g.draw(shape);
        g.setStroke(WARNING_EDGE);g.setColor(new Color(accent()));g.draw(shape);
        g.setStroke(WARNING_CORE);g.setColor(WARNING_LIGHT);g.draw(shape);
    }
    protected final void targetWarning(Graphics2D g,int cx,int cy,double tx,double ty,double radius,double progress){
        int sx=(int)Math.round(tx)-cx,sy=(int)Math.round(ty)-cy,r=(int)radius;
        g.setColor(new Color(accent()|0x26000000,true));g.fillOval(sx-r,sy-r,r*2,r*2);
        warningOutline(g,new java.awt.geom.Ellipse2D.Double(sx-r,sy-r,r*2,r*2));
        int inner=(int)(radius*clamp(progress));
        if(inner>0)g.drawOval(sx-inner,sy-inner,inner*2,inner*2);
    }
    private BufferedImage body(double blend){
        boolean attackPose=phase==State.WINDUP||phase==State.STRIKE||phase==State.RECOVER&&clock<recoveryDuration*.63;
        BossArt.Anim animation=switch(phase){
            case DEAD -> BossArt.Anim.DEATH;
            case WINDUP,STRIKE -> attackAnimation;
            case RECOVER -> attackPose?attackAnimation:BossArt.Anim.IDLE;
            case SUMMON -> BossArt.Anim.POWER;
            case CHASE,RETURN -> gait>4?BossArt.Anim.WALK:BossArt.Anim.IDLE;
            default -> BossArt.Anim.IDLE;
        };
        if(flash>0&&gait<=4&&(phase==State.CHASE||phase==State.RECOVER)){animation=BossArt.Anim.HURT;attackPose=false;}
        double renderedClock=Math.max(0,clock-(1-blend)/60);
        int attackFrame=switch(phase){
            case WINDUP -> (int)(clamp(renderedClock/warnDuration)*2.99);
            case STRIKE -> 2+(int)(clamp(skillProgress(renderedClock/strikeDuration))*5.99);
            case SUMMON -> Math.min(7,(int)(8*renderedClock/SUMMON_WINDUP));
            default -> 7;
        };
        BossArt.Sheet sheet=spriteSheet();
        if(attackPose&&!summonRecovery){
            BufferedImage action=BossArt.skillFrame(sheet,direction,skillIndex(),attackFrame);
            if(action!=null)return action;
        }
        int pose=switch(animation){
            case DEATH -> Math.min(7,(int)(deathTime/.95*8));
            case HURT -> Math.min(7,(int)((.12-flash)*60));
            case WALK -> attackPose?attackFrame:(int)((walkDistance-gait*(1-blend)/60)/6);
            case IDLE -> (int)(t*6);
            default -> attackFrame;
        };
        BufferedImage directional=BossArt.directionalFrame(sheet,animation,direction,pose,8);
        BossArt.Sequence sequence=BossArt.sequence(sheet,animation);
        return directional!=null?directional:sequence.frame(Math.floorMod(pose,8)*sequence.length()/8);
    }
    final void drawGround(Graphics2D target,int cx,int cy,double alpha){
        if(!active)return;
        Graphics2D g=(Graphics2D)target.create();
        try{
            if(phase==State.WINDUP)warning(g,cx,cy);
            if(phase==State.SUMMON)targetWarning(g,cx,cy,summonX,summonY,30,clock/SUMMON_WINDUP);
            drawEffectWarnings(g,cx,cy,clamp(alpha));
        }finally{g.dispose();}
    }
    @Override public final void draw(Graphics2D target,int cx,int cy,double alpha){
        Graphics2D g=(Graphics2D)target.create();
        try{
            double blend=clamp(alpha);
            int sx=(int)Math.round(lerp(px,x,blend))-cx,sy=(int)Math.round(lerp(py,y,blend))-cy;
            g.setColor(new Color(0,0,0,75));g.fillOval(sx-25,sy-7,50,12);
            if(!alive()&&deathTime>1){
                float incoming=g.getComposite() instanceof AlphaComposite?((AlphaComposite)g.getComposite()).getAlpha():1;
                g.setComposite(AlphaComposite.SrcOver.derive(incoming*(float)clamp((1.2-deathTime)/.2)));
            }
            boolean mirror=spriteSheet()==BossArt.Sheet.BURNING&&direction==Player.Dir.LEFT;
            BossArt.draw(g,body(blend),sx,sy-hoverHeight(t-(1-blend)/60),mirror);
            if(active)drawEffects(g,cx,cy,blend);
        }finally{g.dispose();}
    }
    protected static double lerp(double previous,double current,double blend){return previous+(current-previous)*blend;}
}
