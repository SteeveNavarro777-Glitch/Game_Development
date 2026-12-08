import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/** One temporary, targetable summon shares its Mage's arena and never grants a kill reward. */
final class SpectralKnight extends Enemy {
    private enum Phase { ARRIVE, PURSUE, WINDUP, SWING, RECOVER }
    private static final double LIFETIME = 13;

    private final MageBoss owner;
    private Phase phase = Phase.ARRIVE;
    private boolean mirrored;
    private double clock, aimX, aimY;

    SpectralKnight(MageBoss owner, double x, double y, double facingX) {
        super(x, y, 12, -2);
        this.owner = owner;
        mirrored = facingX < 0;
    }

    @Override protected double speed() { return 73; }
    @Override protected int contactDamage() { return 0; }
    @Override boolean claimDefeat() { return false; }
    @Override boolean removable() { return !owner.engaged() || t >= LIFETIME || !alive() && deathTime >= .72; }
    @Override protected boolean positionAllowed(World world) { return owner.inside(x, y, .96); }
    @Override Rectangle2D.Double hurtBox() { return new Rectangle2D.Double(x - 16, y - 55, 32, 55); }

    @Override void update(double dt, Player player, World world, int[][] flow) {
        if (removable() || !player.alive() || dt <= 0 || !Double.isFinite(dt)) return;
        refreshNightPower(world);
        if (!alive()) {
            deathTime += dt;
            return;
        }
        t += dt;
        clock += dt;
        flash = Math.max(0, flash - dt);
        if (t >= LIFETIME) {
            Fx.poof(x,y-6);
            return;
        }
        switch (phase) {
            case ARRIVE -> {
                if (clock >= .72) enter(Phase.PURSUE);
            }
            case PURSUE -> {
                double dx = player.x - x, dy = player.y - y;
                double distance = Math.hypot(dx, dy);
                if (Math.abs(dx) > 3) mirrored = dx < 0;
                if (distance <= 55 && ArenaBoss.clearLine(x, y, player.x, player.y, world)) {
                    aimX = distance > .01 ? dx / distance : 0;
                    aimY = distance > .01 ? dy / distance : 1;
                    enter(Phase.WINDUP);
                } else if (distance > .01) {
                    double travel = Math.min(distance, speed() * pursuitMultiplier() * dt);
                    moveThroughWorld(dx / distance * travel, dy / distance * travel, world);
                }
            }
            case WINDUP -> {
                if (clock >= .58) {
                    double dx = player.x - x, dy = player.y - y;
                    double distance = Math.hypot(dx, dy);
                    if (distance <= 64 && dx * aimX + dy * aimY >= .25 * distance
                            && ArenaBoss.clearLine(x, y, player.x, player.y, world)) {
                        player.damage(attackDamage(1), x, y);
                    }
                    Fx.burst(x + aimX * 36, y + aimY * 36 - 12, 0x64CDFF, 10, 65, .24, -8, 1);
                    enter(Phase.SWING);
                }
            }
            case SWING -> {
                if (clock >= .35) enter(Phase.RECOVER);
            }
            case RECOVER -> {
                if (clock >= .82) enter(Phase.PURSUE);
            }
        }
    }

    private void enter(Phase next) {
        phase = next;
        clock = 0;
    }

    void drawGround(Graphics2D target, int cx, int cy) {
        if (phase != Phase.WINDUP || !alive() || !owner.engaged()) return;
        int sx = (int)Math.round(x) - cx, sy = (int)Math.round(y) - cy;
        double heading = Math.toDegrees(Math.atan2(-aimY, aimX)), half = Math.toDegrees(Math.acos(.25));
        Graphics2D g = (Graphics2D)target.create();
        try {
            g.setColor(new Color(0x5064CDFF, true));
            g.fillArc(sx - 64, sy - 64, 128, 128, (int)(heading - half), (int)(2 * half));
            g.setColor(new Color(0x64CDFF));
            g.drawArc(sx - 64, sy - 64, 128, 128, (int)(heading - half), (int)(2 * half));
        } finally {
            g.dispose();
        }
    }

    @Override public void draw(Graphics2D g, int cx, int cy, double alpha) {
        if (!owner.engaged()) return;
        BossArt.Anim animation = !alive() ? BossArt.Anim.DEATH : switch (phase) {
            case ARRIVE -> BossArt.Anim.POWER;
            case PURSUE -> flash > 0 ? BossArt.Anim.HURT : BossArt.Anim.WALK;
            case WINDUP, SWING -> BossArt.Anim.ATTACK;
            case RECOVER -> BossArt.Anim.IDLE;
        };
        BossArt.Sequence pose = BossArt.sequence(BossArt.Sheet.KNIGHT, animation);
        int frame = switch (animation) {
            case DEATH -> Math.min(pose.length() - 1, (int)(deathTime / .72 * pose.length()));
            case POWER -> Math.min(pose.length() - 1, (int)(clock / .72 * pose.length()));
            case ATTACK -> phase == Phase.WINDUP ? 0 : 1 + (int)(clock / .35 * (pose.length() - 1));
            default -> (int)(t * 8);
        };
        int sx = (int)Math.round(px + (x - px) * alpha) - cx;
        int sy = (int)Math.round(py + (y - py) * alpha) - cy;
        BossArt.draw(g, pose.frame(frame), sx, sy, mirrored);
    }
}
