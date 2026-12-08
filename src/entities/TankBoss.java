import java.awt.Graphics2D;

/** Rootbreaker uses frontal armor, slow hammer attacks and volcanic ground hazards. */
final class TankBoss extends ArenaBoss {
    private enum Attack { CLEAVE, QUAKE, FISSURE, ROCKFALL }

    private static final int SLAM_RADIUS = 108, SPIKE_RADIUS = 26, BOULDER_RADIUS = 39;
    private Attack attack;

    TankBoss(ForestRegion.Arena arena) {
        super(arena, BossArt.Sheet.TANK, BossIdentity.BUGTA, 72);
    }

    @Override protected double pursueSpeed() { return belowHalf() ? 42 : 35; }
    @Override protected double attackRange() { return 105; }
    @Override protected int accent() { return 0xF5A34A; }
    @Override protected double knockbackFactor() { return .12; }

    @Override protected int damageTaken(int amount, double fromX, double fromY) {
        boolean shieldRaised = state() == State.CHASE || state() == State.DORMANT;
        if (shieldRaised && ShieldGuard.faces(facing(), fromX - x, fromY - y, .55)) {
            Fx.burst(x, y - 26, 0xF6D190, 5, 45, .22, -8, 1);
            return Math.max(1, amount / 2);
        }
        return amount;
    }

    @Override protected void planAttack(Player player) {
        attack = switch ((attackNumber() - 1) % 4) {
            case 0 -> Attack.CLEAVE;
            case 1 -> Attack.QUAKE;
            case 2 -> Attack.FISSURE;
            default -> Attack.ROCKFALL;
        };
        switch (attack) {
            case CLEAVE -> configure(.85, .4, .9, BossArt.Anim.ATTACK);
            case QUAKE -> configure(1.1, .5, 1.05, BossArt.Anim.SKILL);
            case FISSURE -> configure(.85, .38, .85, BossArt.Anim.ATTACK);
            case ROCKFALL -> configure(1, .45, 1.15, BossArt.Anim.POWER);
        }
    }

    @Override protected void strike(Player player, World world, double dt) {
        if (!window(1, .12)) return;
        switch (attack) {
            case CLEAVE -> {
                coneHit(player, world, 105, .28, 2);
                Fx.burst(x + aimDx * 55, y + aimDy * 55 - 4, accent(), 16, 95, .4, 15, 2);
                Fx.shake(1.7, .18);
            }
            case QUAKE -> {
                slamHit(player, world, SLAM_RADIUS, 2);
                impact(BossArt.QUAKE, x, y, .54);
                if (belowHalf()) {
                    groundHazard(x-aimDy*118,y+aimDx*118,.65,31,1,BossArt.SPIKES,false,world);
                    groundHazard(x+aimDy*118,y-aimDx*118,.86,31,1,BossArt.SPIKES,false,world);
                }
                Fx.shake(3, .18);
            }
            case FISSURE -> {
                for (int i = 0; i < 4; i++) {
                    int distance = spikeDistance(i);
                    groundHazard(x + aimDx * distance, y + aimDy * distance,
                            .24 + i * .15, SPIKE_RADIUS, 2, BossArt.SPIKES, false, world);
                }
                Fx.shake(2, .18);
            }
            case ROCKFALL -> {
                for (int i = -1; i <= 1; i++) {
                    groundHazard(aimX - aimDy * 65 * i, aimY + aimDx * 65 * i,
                            .58 + .2 * Math.abs(i), BOULDER_RADIUS, 2, null, true, world);
                }
            }
        }
    }

    @Override protected void warning(Graphics2D g, int cx, int cy) {
        switch (attack) {
            case CLEAVE -> coneWarning(g, cx, cy, 105, 148);
            case QUAKE -> circleWarning(g, cx, cy, SLAM_RADIUS);
            case FISSURE -> {
                for (int i = 0; i < 4; i++) {
                    int distance = spikeDistance(i);
                    targetWarning(g, cx, cy, x + aimDx * distance, y + aimDy * distance, SPIKE_RADIUS, 0);
                }
            }
            case ROCKFALL -> {
                for (int i = -1; i <= 1; i++) {
                    targetWarning(g, cx, cy, aimX - aimDy * 65 * i, aimY + aimDx * 65 * i, BOULDER_RADIUS, 0);
                }
            }
        }
    }

    private static int spikeDistance(int index) {
        return 42 + index * 42;
    }

    @Override protected int strikeFrame(int length) {
        if (attack == Attack.ROCKFALL) return super.strikeFrame(length);
        if (phaseTime() < .12) return 1;
        if (phaseTime() < .25) return 3;
        return length - 1;
    }
}
