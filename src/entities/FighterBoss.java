import java.awt.Color;
import java.awt.Graphics2D;

/** Ashen Blade chains close sword attacks into charges and ignites at half health. */
final class FighterBoss extends ArenaBoss {
    private enum Attack { COMBO, CHARGE, EMBER_FAN }

    private static final double CHARGE_TIME = .5, CHARGE_RADIUS = 46;
    private Attack attack;
    private double chargeSpeed;
    private double emberX,emberY;
    private boolean chargeStopped;

    FighterBoss(ForestRegion.Arena arena) {
        super(arena, BossArt.Sheet.FIGHTER, BossIdentity.BAGANI, 60);
    }

    boolean burning() { return belowHalf(); }
    @Override protected BossArt.Sheet spriteSheet() {
        return burning() ? BossArt.Sheet.BURNING : BossArt.Sheet.FIGHTER;
    }
    @Override protected double pursueSpeed() { return burning() ? 86 : 69; }
    @Override protected double attackRange() { return 145; }
    @Override protected int accent() { return burning() ? 0xFF7144 : 0xFFBB52; }

    @Override protected void planAttack(Player player) {
        attack = attackNumber() % 3 == 0 ? Attack.EMBER_FAN
                : attackNumber() % 2 == 0 ? Attack.CHARGE : Attack.COMBO;
        switch (attack) {
            case COMBO -> configure(.6, .62, burning() ? .6 : .74, BossArt.Anim.ATTACK);
            case CHARGE -> {
                chargeSpeed = burning() ? 370 : 330;
                chargeStopped = false;
                emberX=Double.NaN;
                configure(.85, CHARGE_TIME, .92, BossArt.Anim.SKILL);
            }
            case EMBER_FAN -> configure(.84, .52, .82, BossArt.Anim.POWER);
        }
    }

    @Override protected void strike(Player player, World world, double dt) {
        switch (attack) {
            case COMBO -> {
                if (window(1, .10)) slash(player, world);
                if (window(2, .36)) slash(player, world);
            }
            case CHARGE -> {
                if (!chargeStopped) chargeStopped = !chargeStraight(chargeSpeed * dt, world);
                if (Math.hypot(player.x - x, player.y - y) <= CHARGE_RADIUS
                        && clearLine(x, y, player.x, player.y, world) && window(2, 0)) {
                    player.damage(attackDamage(2), x, y);
                }
                if (window(1, .08)) chargeEmber(world);
                if (burning() && window(4, .31)) chargeEmber(world);
            }
            case EMBER_FAN -> {
                if (window(1, .18)) {
                    double angle = Math.atan2(aimDy, aimDx);
                    int spread = burning() ? 2 : 1;
                    for (int i = -spread; i <= spread; i++) bolt(angle + i * .22, 159);
                    impact(BossArt.SLASH, x + aimDx * 42, y + aimDy * 42, .38);
                }
            }
        }
    }

    private void slash(Player player, World world) {
        coneHit(player, world, 94, .087, 1);
        double sx = x + aimDx * 46, sy = y + aimDy * 46;
        impact(BossArt.SLASH, sx, sy, .28);
        Fx.burst(sx, sy - 10, accent(), 9, 70, .2, 0, 1);
    }

    private void chargeEmber(World world) {
        if (burning() && (Double.isNaN(emberX) || Math.hypot(x-emberX,y-emberY)>38)) {
            groundHazard(x, y, .5, 29, 1, BossArt.SLASH, false, world);
            emberX=x;emberY=y;
        }
        Fx.burst(x, y - 10, accent(), 12, 75, .35, -15, 2);
    }

    @Override protected int strikeFrame(int length) {
        if (attack != Attack.COMBO) return super.strikeFrame(length);
        double elapsed = phaseTime();
        if (elapsed < .10) return 1;
        if (elapsed < .23) return 2;
        if (elapsed < .36) return 1;
        if (elapsed < .49) return 3;
        return length - 1;
    }

    @Override protected void warning(Graphics2D g, int cx, int cy) {
        switch (attack) {
            case COMBO -> coneWarning(g, cx, cy, 94, 170);
            case EMBER_FAN -> coneWarning(g, cx, cy, 220, 54);
            case CHARGE -> {
                Graphics2D lane = (Graphics2D)g.create();
                try {
                    int radius = (int)CHARGE_RADIUS, width = (int)(chargeSpeed * CHARGE_TIME + 2 * radius);
                    lane.translate(x - cx, y - cy);
                    lane.rotate(Math.atan2(aimDy, aimDx));
                    lane.setColor(new Color(accent() | 0x41000000, true));
                    lane.fillRoundRect(-radius, -radius, width, 2 * radius, 2 * radius, 2 * radius);
                    lane.setColor(new Color(accent()));
                    lane.drawRoundRect(-radius, -radius, width, 2 * radius, 2 * radius, 2 * radius);
                } finally {
                    lane.dispose();
                }
            }
        }
    }
}
