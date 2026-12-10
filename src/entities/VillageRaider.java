import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;

/** A wolf from the raid wave. Its targets and village access are confined to that encounter. */
final class VillageRaider extends Enemy {
    private static final Color SHADOW = new Color(0, 0, 0, 65);
    private static final double BITE_RANGE = 24;
    private final Palisade.Gate gate;
    private final VillageRoute.Spot outside, rally;
    private final VillageRoute route = new VillageRoute(18, 8);
    private final Npc resident;
    private final VillageGuard[] guards;
    private Player.Dir facing = Player.Dir.DOWN;
    private double windup, recovery, fade, aimRefresh, gateAttack;
    private VillageRoute.Spot destination;
    private boolean crossed, moving;
    private final FootstepSound footsteps=new FootstepSound();

    VillageRaider(VillageRoute.Spot start, Palisade.Gate gate, double lane, Npc resident, VillageGuard[] guards) {
        super(start.x(), start.y(), 8, -5);
        this.gate = gate;
        outside = gate.spot(-15, lane);
        rally = gate.spot(62, lane);
        this.resident = resident;
        this.guards = guards;
    }

    VillageRoute.Spot position() { return new VillageRoute.Spot(x, y); }
    boolean atGate() { return alive() && outside.distance(x, y) < 6; }
    boolean insideGate() { return gate.inwardDistance(x, y) >= 45; }
    @Override public void damage(int amount,double fromX,double fromY){
        int previous=health();
        super.damage(amount,fromX,fromY);
        soundDamage(previous);
    }
    private void soundDamage(int previous){
        if(health()<previous)GameSfx.nearbyVariant(alive()?"wolf_hurt":"wolf_defeat",2,x,y);
    }
    void hitByGuard(double fromX, double fromY) {
        int previous=health();
        applyDamage(4, fromX, fromY, false);
        soundDamage(previous);
        windup = 0;
        recovery = .35;
    }

    @Override protected double speed() { return 70; }
    @Override protected int contactDamage() { return 1; }
    @Override boolean claimDefeat() { return false; }
    @Override boolean removable() { return fade >= 1.2 || deathTime >= .8; }
    @Override java.awt.geom.Rectangle2D.Double hurtBox() {
        return new java.awt.geom.Rectangle2D.Double(x-18,y-36,36,36);
    }

    @Override void update(double dt, Player player, World world, int[][] flow) {
        t += dt;
        flash = Math.max(0, flash - dt);
        if (!alive()) { deathTime += dt; return; }
        if (!world.dayNight.night() || fade > 0) { fade += dt; return; }
        recovery = Math.max(0, recovery - dt);
        gateAttack = Math.max(0, gateAttack-dt);
        moving = false;
        if (flash > 0) {
            moveThroughWorld(kbx*dt, kby*dt, world);
            return;
        }
        if (!crossed) {
            if (gate.open() && rally.distance(x, y) < 2) crossed = true;
            else if (!gate.open() && atGate()) {
                face(gate.closed.getCenterX(),gate.closed.getCenterY());
                if (gateAttack<=0) {
                    gateAttack=.64;
                    GameSfx.nearby("raid_gate_pound",x,y);
                    ForestAudio.play(ForestAudio.Cue.WOLF_ATTACK, x, y, player);
                    Fx.burst(x+gate.inwardX*12,y+gate.inwardY*12-8,0xAD8055,4,28,.34,35,2);
                }
                return;
            }
            else {
                moveTo(dt, world, gate.open() ? rally : outside);
                return;
            }
        }

        VillageGuard guard = null;
        for (VillageGuard candidate : guards)
            if (canBite(world, candidate.x(), candidate.y())) { guard = candidate; break; }
        boolean bitePlayer = player.alive() && !player.airborne() && canBite(world, player.x, player.y);
        boolean available = resident != null && resident.canBeRaided();
        boolean exposed = available && resident.outdoors();
        double targetX = exposed ? resident.x() : available ? resident.doorstep().x() : rally.x();
        double targetY = exposed ? resident.y() : available ? resident.doorstep().y() : rally.y();
        boolean biteResident = available && canBite(world, targetX, targetY);
        if (windup > 0) {
            windup -= dt;
            if (windup <= 0) {
                ForestAudio.play(ForestAudio.Cue.WOLF_ATTACK, x, y, player);
                if (guard != null) guard.blockRaidBite();
                else if (bitePlayer) player.damage(contactDamage(), x, y);
                else if (biteResident) {
                    Fx.spark(targetX, targetY-12);
                    resident.hitByRaid();
                }
                recovery = .65;
            }
            return;
        }
        if (guard != null || bitePlayer || biteResident) {
            if (guard != null) face(guard.x(), guard.y());
            else if (bitePlayer) face(player.x, player.y);
            else face(targetX, targetY);
            if (recovery <= 0) windup = .38;
            return;
        }
        aimRefresh -= dt;
        if (destination == null || aimRefresh <= 0) {
            destination = new VillageRoute.Spot(targetX, targetY);
            aimRefresh = .4;
        }
        moveTo(dt, world, destination);
    }

    private boolean canBite(World world, double tx, double ty) {
        return Math.hypot(tx - x, ty - y) <= BITE_RANGE
                && VillageRoute.clear(world, x, y, new VillageRoute.Spot(tx, ty), 6, 4);
    }

    private void moveTo(double dt, World world, VillageRoute.Spot goal) {
        VillageRoute.Spot next = route.next(world, x, y, goal, dt);
        if (next == null) return;
        double distance = next.distance(x, y);
        if (distance < .1) return;
        double travel = Math.min(distance, speed()*dt);
        face(next.x(), next.y());
        double beforeX = x, beforeY = y;
        moveThroughWorld((next.x()-x)*travel/distance, (next.y()-y)*travel/distance, world);
        double traveled = Math.hypot(x-beforeX, y-beforeY);
        moving = traveled > .01;
        if(moving)footsteps.actor("wolf_step",traveled,27,x,y);
        if (!moving) route.obstructed();
    }

    private void face(double tx, double ty) {
        double dx = tx - x, dy = ty - y;
        if (Math.abs(dx) > Math.abs(dy)) facing = dx < 0 ? Player.Dir.LEFT : Player.Dir.RIGHT;
        else facing = dy < 0 ? Player.Dir.UP : Player.Dir.DOWN;
    }

    @Override public void draw(Graphics2D target, int camX, int camY, double alpha) {
        Graphics2D g = (Graphics2D)target.create();
        try {
            int sx = (int)Math.round(px + (x-px)*alpha) - camX;
            int sy = (int)Math.round(py + (y-py)*alpha) - camY;
            if (fade > 0) g.setComposite(AlphaComposite.SrcOver.derive((float)Math.max(0,1-fade/1.2)));
            g.setColor(SHADOW);
            g.fillOval(sx-16, sy-4, 32, 8);
            WildlifeArt.Anim pose = WildlifeArt.Anim.WALK;
            int frame = moving ? (int)(t*9) : 0;
            if (!alive()) {
                pose = WildlifeArt.Anim.DEATH;
                frame = Math.min(4, (int)(deathTime/.16));
            } else if (!crossed && !gate.open() && gateAttack>.22) {
                pose = WildlifeArt.Anim.ATTACK;
                frame = Math.min(3,(int)((.64-gateAttack)/.10));
            } else if (windup > 0 || recovery > .40) {
                pose = WildlifeArt.Anim.ATTACK;
                frame = windup > 0 ? (windup > .19 ? 0 : 1) : 3;
            }
            g.drawImage(WildlifeArt.frame(WildlifeArt.Kind.WOLF,pose,facing,frame,flash>0&&alive()),
                    sx-WildlifeArt.ANCHOR_X,sy-WildlifeArt.ANCHOR_Y,null);
        } finally { g.dispose(); }
    }
}
