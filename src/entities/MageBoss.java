import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;

/** Duskweaver keeps her distance and combines lantern volleys, runes and a spectral ally. */
final class MageBoss extends ArenaBoss {
    private enum Attack { VOLLEY, RUNES, SUMMON }

    private Attack attack;
    private SpectralKnight knight;
    private boolean summonPending;

    MageBoss(ForestRegion.Arena arena) {
        super(arena, BossArt.Sheet.MAGE, "MAGE - DUSKWEAVER", "mage", 48);
    }

    @Override protected double pursueSpeed() { return 45; }
    @Override protected double attackRange() { return 300; }
    @Override protected double preferredDistance() { return 155; }
    @Override protected boolean retreats() { return true; }
    @Override protected int accent() { return 0x7EF2ED; }
    @Override protected int hoverHeight() { return 9 + (int)Math.round(3 * Math.sin(t * 4)); }
    @Override protected void onDisengage() {
        knight = null;
        summonPending = false;
    }

    @Override protected void planAttack(Player player) {
        attack = switch ((attackNumber() - 1) % 4) {
            case 0, 3 -> Attack.VOLLEY;
            case 1 -> Attack.RUNES;
            default -> knight != null && knight.alive() ? Attack.RUNES : Attack.SUMMON;
        };
        switch (attack) {
            case VOLLEY -> configure(.86, .58, .86, BossArt.Anim.ATTACK);
            case RUNES -> configure(.92, .56, .95, BossArt.Anim.POWER);
            case SUMMON -> configure(1.12, .55, .95, BossArt.Anim.SKILL);
        }
    }

    @Override protected void strike(Player player, World world, double dt) {
        if (window(1, .12)) {
            switch (attack) {
                case VOLLEY -> volley(5, 135, 0);
                case RUNES -> {
                    for (int i = -1; i <= 1; i++) {
                        rune(aimX - aimDy * 66 * i, aimY + aimDx * 66 * i, world);
                    }
                }
                case SUMMON -> summon(world);
            }
            Fx.burst(x, y - 50, accent(), 12, 55, .35, -10, 1);
        }
        if (window(2, .42) && health() <= maxHealth() / 2 && attack != Attack.SUMMON) {
            if (attack == Attack.VOLLEY) volley(4, 114, .08);
            else volley(3, 135, 0);
        }
    }

    @Override protected void warning(Graphics2D g, int cx, int cy) {
        switch (attack) {
            case VOLLEY -> coneWarning(g, cx, cy, 220, 56);
            case RUNES -> {
                for (int i = -1; i <= 1; i++) {
                    targetWarning(g, cx, cy, aimX - aimDy * 66 * i, aimY + aimDx * 66 * i, 36, 0);
                }
            }
            case SUMMON -> targetWarning(g, cx, cy, summonX(), summonY(), 30, 0);
        }
    }

    private void volley(int shots, double speed, double offset) {
        double angle = Math.atan2(aimDy, aimDx) + offset;
        for (int i = 0; i < shots; i++) bolt(angle + (i - (shots - 1) / 2.0) * .2, speed);
    }

    private double summonX() { return x + aimDx * 56; }
    private double summonY() { return y + aimDy * 56; }

    private void summon(World world) {
        double sx = summonX(), sy = summonY();
        if (!inside(sx, sy, .96) || world.blocked(new Rectangle2D.Double(sx - 9, sy - 8, 18, 8))
                || !clearLine(x, y, sx, sy, world)) {
            sx = x;
            sy = y;
        }
        knight = new SpectralKnight(this, sx, sy, aimDx);
        summonPending = true;
    }

    SpectralKnight takeSummon() {
        if (!summonPending) return null;
        summonPending = false;
        return engaged() ? knight : null;
    }
}
