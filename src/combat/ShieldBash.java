/* FILE PURPOSE: SHIELD COMBAT | Two-hit chains using the equipped shield and authored guard pose. */
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class ShieldBash {
    private record Move(double duration, double impact, double speed, double range,
            double spread, int damage, double knockback, int color) {}

    // [SECTION: DSA - ARRAY] Each shield tier changes the speed, range and knockback of its two strikes.
    private static final Move[][] MOVES = {
        { new Move(.30, .11, 64, 24, .38, 1, .7, 0xE4C493),
          new Move(.43, .18, 38, 29, .57, 1, 1.0, 0xF4D394) },
        { new Move(.24, .08, 92, 28, .46, 1, .65, 0x90E7FF),
          new Move(.38, .14, 55, 38, .76, 2, 1.0, 0x5FCBFF) },
        { new Move(.39, .15, 111, 34, .45, 2, 1.1, 0xFFBB55),
          new Move(.57, .24, 58, 42, .95, 3, 1.6, 0xFFD77D) }
    };

    // [SECTION: OOP - ENCAPSULATION] One buffered strike and a short follow-up window.
    private int stage;
    private EquipmentLoadout.Level level = EquipmentLoadout.Level.BASIC;
    private Move move = MOVES[0][0];
    private Player.Dir queued;
    private double followUp;
    private final Set<Enemy> struck = new HashSet<>();

    void tick(double dt) { followUp = Math.max(0, followUp - dt); }
    void queue(Player.Dir dir) { queued = dir; }
    Player.Dir queued() { return queued; }

    void begin(EquipmentLoadout.Level equipped, boolean chaining) {
        stage = equipped == level && (chaining || followUp > 0) ? 1 - stage : 0;
        level = equipped;
        move = MOVES[level.ordinal()][stage];
        cancel();
    }

    void cancel() {
        queued = null;
        followUp = 0;
        struck.clear();
    }

    void finish() { followUp = .30; }
    double duration() { return move.duration; }

    // [BLOCK: TERRAIN-CHECKED LUNGE] Player.move applies the same world collision used by walking and dash.
    double travel(double previous, double time) {
        double start = move.impact * .58, end = move.impact + .075;
        return move.speed * Math.max(0, Math.min(end, time) - Math.max(start, previous));
    }

    // [BLOCK: FORWARD SHIELD HIT] The shield contacts a short wedge ahead of Agyu once per strike.
    void update(Player owner, double previous, double time, double dx, double dy, List<Enemy> enemies) {
        if (!(previous < move.impact && time >= move.impact)) return;
        double radius = move.range * GameScale.AGYU;
        double x = owner.x + dx * radius * .50, y = owner.y + dy * radius * .50;
        GameSfx.play(GameSfx.tier(level)+"_shield_bash_01");
        if (level == EquipmentLoadout.Level.BASIC)
            Fx.burst(x, y - 13 * GameScale.AGYU, move.color, stage == 0 ? 6 : 12, 67, .23, 0, 1);
        else
            WeaponEffects.sparks(level, x, y - 13 * GameScale.AGYU, stage == 1);
        if (stage == 1) ComboEffects.ring(x, y, radius * .8, .32, move.color);
        for (Enemy enemy : enemies) {
            if (!enemy.alive() || struck.contains(enemy)) continue;
            double tx = enemy.x - owner.x, ty = enemy.y - owner.y;
            double forward = tx * dx + ty * dy, side = Math.abs(ty * dx - tx * dy);
            if (forward < -1 || forward > radius || side > 7 + forward * move.spread) continue;
            struck.add(enemy);
            enemy.damage(move.damage, owner.x, owner.y);
            enemy.kbx *= move.knockback;
            enemy.kby *= move.knockback;
            ComboEffects.hit(stage == 1 ? 5 : 0, enemy.x, enemy.y - 7, move.color, level);
        }
    }

    int lean(double time) {
        double u = Math.max(0, Math.min(1, (time - move.impact * .55) / (move.duration - move.impact * .55)));
        return (int) Math.round(Math.sin(u * Math.PI) * (stage == 1 ? 5 : 3));
    }

    void draw(Graphics2D target, int x, int y, Player.Dir dir, double time) {
        double elapsed = time - move.impact;
        double duration = level == EquipmentLoadout.Level.LEGENDARY ? .25 : .185;
        double phase = (elapsed + .025) / duration;
        if (phase < 0 || phase >= 1) return;
        int cx = x + GearPoseArt.guardShieldX(dir);
        int cy = y + GearPoseArt.guardShieldY(dir);
        if (level != EquipmentLoadout.Level.BASIC) {
            WeaponEffects.shield(target, level, cx, cy, dir, phase, stage == 1 ? 1.35 : 1.04);
            return;
        }
        Graphics2D g = (Graphics2D) target.create();
        try {
            float alpha = (float) ((1 - phase) * .8);
            if (g.getComposite() instanceof AlphaComposite incoming) alpha *= incoming.getAlpha();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            g.setColor(new Color(move.color));
            int radius = 5 + (int) Math.round(phase * 12);
            g.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
        } finally {
            g.dispose();
        }
    }
}
