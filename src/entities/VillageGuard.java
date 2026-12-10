import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.util.List;

/** Spear-and-shield warrior who can walk to an opposite gate assignment. */
final class VillageGuard implements Drawable {
    private static final Color SHADOW = new Color(0, 0, 0, 75);
    private static final Color STRIKE = new Color(255,229,166,180);
    private static final double REACH=38, ACCELERATION=210, BRAKING=240;
    private static final int DRAW_SIZE=(int)Math.round(VillageGuardArt.CELL*GameScale.VILLAGE_GUARD);
    private static final int DRAW_FOOT_X=(int)Math.round(VillageGuardArt.FOOT_X*GameScale.VILLAGE_GUARD);
    private static final int DRAW_FOOT_Y=(int)Math.round(VillageGuardArt.FOOT_Y*GameScale.VILLAGE_GUARD);
    private static final int[] GAIT={1,0,2,0};
    Palisade.Gate gate;
    VillageRoute.Spot post;
    private List<VillageRoute.Spot> patrol;
    private final VillageGuardArt.Uniform uniform;
    private final VillageRoute route = new VillageRoute(10, 6);
    private final Rectangle2D.Double feet = new Rectangle2D.Double(0,0,10,6);
    private VillageRaider threat;
    private VillageRaider chased;
    private VillageRoute.Spot chaseGoal;
    private double chaseRefresh;
    private double x, y, px, py, windup, recovery, patrolWait;
    private double speed, gait, previousGait;
    private final FootstepSound footsteps=new FootstepSound();
    private boolean moving, torch, struck, transferring;
    private int nextStop;
    private Player.Dir facing;

    VillageGuard(Palisade.Gate gate,VillageRoute.Spot post,List<VillageRoute.Spot> patrol,VillageGuardArt.Uniform uniform) {
        this.gate = gate;
        this.post = post;
        this.patrol = patrol;
        this.uniform = uniform;
        x = px = post.x();
        y = py = post.y();
        face(x - gate.inwardX, y - gate.inwardY);
    }

    double x() { return x; }
    double y() { return y; }
    boolean posted() { return post.distance(x, y) < 3; }
    boolean transferring() { return transferring; }
    void transfer(Palisade.Gate destination, VillageRoute.Spot station, List<VillageRoute.Spot> rounds) {
        gate=destination;
        post=station;
        patrol=rounds;
        transferring=true;
        nextStop=0;
        patrolWait=0;
    }
    void savePrev() { px=x;py=y;previousGait=gait; }
    double renderX(double alpha) { return px + (x - px) * alpha; }
    double renderY(double alpha) { return py + (y - py) * alpha; }
    boolean hasTorch() { return torch; }
    double torchX(double alpha) { return renderX(alpha)+pose(alpha).flameX()*GameScale.VILLAGE_GUARD; }
    double torchY(double alpha) { return renderY(alpha)+pose(alpha).flameY()*GameScale.VILLAGE_GUARD; }
    void blockRaidBite() { Fx.spark(x,y-15*GameScale.VILLAGE_GUARD);GameSfx.nearby("guard_block",x,y); }

    void update(double dt, World world, boolean roaming, VillageRaider target) {
        moving = false;
        torch=world.dayNight.night()&&target==null&&windup<=0&&recovery<=0&&(roaming||!posted());
        recovery = Math.max(0, recovery - dt);
        if (windup > 0) {
            speed=0;
            windup -= dt;
            if (windup <= 0) {
                struck=threat.alive()&&canStrike(world,threat);
                if(struck){threat.hitByGuard(x,y);GameSfx.nearby("guard_strike",x,y);}
                threat = null;
                recovery = .45;
            }
            return;
        }
        if (target != null) {
            if (canStrike(world, target)) {
                speed=0;
                face(target.x,target.y);
                if (recovery <= 0) { threat = target; windup = .27; }
                return;
            }
            chaseRefresh-=dt;
            if(chased!=target||chaseRefresh<=0){
                chased=target;
                chaseGoal=target.position();
                chaseRefresh=.28;
            }
            walk(dt, world, chaseGoal, 105);
            return;
        }
        chased=null;
        if (transferring) {
            if (!arrived(post)) { walk(dt, world, post, 90); return; }
            transferring=false;
        }
        if (!roaming) {
            nextStop = 0;
            patrolWait = 0;
            if (arrived(post)){speed=0;face(x-gate.inwardX,y-gate.inwardY);}
            else walk(dt, world, post, 55);
            return;
        }
        if (patrolWait > 0) { patrolWait-=dt;speed=0;return; }
        VillageRoute.Spot stop = patrol.get(nextStop);
        if (arrived(stop)) {
            speed=0;
            nextStop = (nextStop + 1) % patrol.size();
            patrolWait = .62;
        } else walk(dt, world, stop, 54);
    }

    private boolean arrived(VillageRoute.Spot stop){return stop.distance(x,y)<=.1;}

    private boolean canStrike(World world, VillageRaider enemy) {
        return enemy.position().distance(x, y) <= REACH
                && VillageRoute.clear(world, x, y, enemy.position(), 6, 4);
    }

    private void walk(double dt, World world, VillageRoute.Spot goal, double pace) {
        VillageRoute.Spot next = route.next(world, x, y, goal, dt);
        if(next==null||arrived(next)){speed=0;return;}
        double distance = next.distance(x, y);
        double limit=goal.equals(next)?Math.min(pace,Math.sqrt(2*BRAKING*distance)):pace;
        speed=Math.max(speed-BRAKING*dt,Math.min(limit,speed+ACCELERATION*dt));
        double travel=Math.min(distance,speed*dt);
        double mx=(next.x()-x)*travel/distance,my=(next.y()-y)*travel/distance;
        int samples=Math.max(1,(int)Math.ceil(travel/3));
        for(int i=1;i<=samples;i++){
            feet.x=x+mx*i/samples-feet.width/2;
            feet.y=y+my*i/samples-feet.height;
            if(!world.blocked(feet))continue;
            route.obstructed();
            speed=0;
            return;
        }
        face(next.x(),next.y());
        x+=mx;
        y+=my;
        gait+=travel;
        footsteps.actor("guard_step_armor",travel,23,x,y);
        moving=travel>.05;
    }

    private void face(double tx, double ty) {
        double dx = tx - x, dy = ty - y;
        double ax=Math.abs(dx),ay=Math.abs(dy);
        boolean horizontal=facing==Player.Dir.LEFT||facing==Player.Dir.RIGHT;
        if (horizontal?ax*1.2>ay:ax>ay*1.2) facing = dx < 0 ? Player.Dir.LEFT : Player.Dir.RIGHT;
        else facing = dy < 0 ? Player.Dir.UP : Player.Dir.DOWN;
    }

    private VillageGuardArt.Pose pose(double alpha){
        int phase=(int)((previousGait+(gait-previousGait)*alpha)/5.5);
        return VillageGuardArt.pose(uniform,facing,torch,moving?GAIT[phase%GAIT.length]:0);
    }

    @Override public double sortY() { return y; }

    @Override public void draw(Graphics2D target, int camX, int camY, double alpha) {
        Graphics2D g = (Graphics2D)target.create();
        try {
            int sx = (int)Math.round(renderX(alpha)) - camX;
            int sy = (int)Math.round(renderY(alpha)) - camY;
            g.translate(sx, sy);
            g.setColor(SHADOW);
            g.fillOval(-12,-3,24,6);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(pose(alpha).image(),-DRAW_FOOT_X,-DRAW_FOOT_Y,DRAW_SIZE,DRAW_SIZE,null);
            if (struck&&recovery>.34) {
                int dx = facing == Player.Dir.LEFT ? -1 : facing == Player.Dir.RIGHT ? 1 : 0;
                int dy = facing == Player.Dir.UP ? -1 : facing == Player.Dir.DOWN ? 1 : 0;
                g.setColor(STRIKE);
                g.drawLine(dx*22,-21+dy*12,dx*37,-21+dy*23);
            }
        } finally { g.dispose(); }
    }
}
