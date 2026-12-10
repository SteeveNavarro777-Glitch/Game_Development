/* FILE PURPOSE: SPEAR COMBAT | Per-tier combos, authored grip poses, shared weapon paths and swept hits. */
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SpearAttack {
    static final int STAGES = 6; // Number of authored combat poses and Basic moves.
    static final double RADIUS = 4;
    private static final BasicStroke LIGHT_STROKE = new BasicStroke(1);
    private static final BasicStroke THRUST_GLOW = stroke(4), SWEEP_GLOW = stroke(8), FINISH_GLOW = stroke(12);
    private static final BasicStroke THRUST_CORE = stroke(2), SWEEP_CORE = stroke(4), FINISH_CORE = stroke(6);
    private static BufferedImage weapon;

    private enum Shape {
        CUT(0, -115, 40, 0, 0, 34, .10, .80),
        REVERSE(1, 65, -100, 1, 0, 18, 0, 1),
        THRUST(2, 0, 0, 4, 0, 150, 0, .73),
        RISE(3, 100, -110, 1, 3, 35, 0, 1),
        SPIN(4, -110, 250, 1, 0, 12, 0, 1),
        SLAM(5, -115, 65, 2, 4, 85, 0, .50),
        FLASH(2, -5, 5, 5, 0, 155, 0, .58),
        HOOK(1, 97, -88, 2, 1, 42, 0, 1),
        DOUBLE_THRUST(2, -14, 14, 3, 0, 62, 0, .90),
        STORM(4, -86, 274, 1, 0, 45, 0, .70),
        CLEAVE(0, -128, 91, 3, 1, 48, 0, .77),
        PHOENIX(3, 108, -121, 2, 6, 45, 0, 1),
        COMET(2, 0, 0, 7, 0, 162, 0, .76),
        SOLAR(5, -142, 108, 4, 6, 105, 0, .62);

        final int body, startAngle, endAngle, lean, lift, speed;
        final double driveStart, driveEnd;

        Shape(int body, int startAngle, int endAngle, int lean, int lift, int speed,
                double driveStart, double driveEnd) {
            this.body = body;
            this.startAngle = startAngle;
            this.endAngle = endAngle;
            this.lean = lean;
            this.lift = lift;
            this.speed = speed;
            this.driveStart = driveStart;
            this.driveEnd = driveEnd;
        }

        boolean spins() { return body == 4; }
        boolean thrusts() { return body == 2; }
        boolean slams() { return body == 5; }
    }

    private record Move(String name, Shape shape, double duration, double start, double end, double chain,
            int damage, double reach, double knockback, int color) {
        double progress(double time) { return clamp((time - start) / (end - start)); }
    }

    // [SECTION: DSA - ARRAY] Equipped tier and combo index select one immutable move and its timing.
    private static final Move[][] CHAINS = {
        {
            new Move("CRESCENT CUT", Shape.CUT, .40, .08, .28, .30, 1, 42, .42, 0x55CBEA),
            new Move("REVERSE FANG", Shape.REVERSE, .34, .06, .22, .24, 1, 45, .40, 0xC49BFF),
            new Move("PIERCING LUNGE", Shape.THRUST, .36, .08, .23, .25, 1, 58, .55, 0x80EFFF),
            new Move("RISING TALON", Shape.RISE, .42, .10, .28, .31, 1, 47, .40, 0xB6A3FF),
            new Move("WHIRLWIND", Shape.SPIN, .50, .12, .36, .40, 1, 46, .48, 0x73E8EE),
            new Move("SUNBREAKER", Shape.SLAM, .60, .16, .34, .60, 2, 54, 1.35, 0xFFD16E)
        },
        {
            new Move("FLASH THRUST", Shape.FLASH, .28, .05, .16, .19, 1, 50, .34, 0x7FEDFF),
            new Move("GALE HOOK", Shape.HOOK, .32, .055, .21, .23, 1, 47, .42, 0x52B7FF),
            new Move("TWIN CURRENT", Shape.DOUBLE_THRUST, .44, .07, .32, .34, 1, 54, .26, 0xA1EEFF),
            new Move("STORM SPIRAL", Shape.STORM, .46, .085, .35, .46, 2, 51, .75, 0x59D4FF)
        },
        {
            new Move("EMBER CLEAVE", Shape.CLEAVE, .49, .12, .33, .36, 1, 52, .68, 0xFF933D),
            new Move("RISING PHOENIX", Shape.PHOENIX, .46, .10, .31, .34, 1, 49, .65, 0xFFBA5A),
            new Move("COMET DRIVE", Shape.COMET, .45, .10, .30, .34, 2, 62, .85, 0xFFBE57),
            new Move("SOLAR BREAK", Shape.SOLAR, .69, .19, .42, .69, 2, 58, 1.7, 0xFFAE46)
        }
    };

    // [SECTION: DSA - HASH SET] One hit per target per strike, including each half of Twin Current.
    private final Set<Enemy> hit = new HashSet<>();
    private final Set<Enemy> secondHit = new HashSet<>();
    private EquipmentLoadout.Level level = EquipmentLoadout.Level.BASIC;
    private int stage;
    private Move move = basic(0);
    private final int[] trailX = new int[WeaponEffects.TRAIL_POINTS], trailY = new int[WeaponEffects.TRAIL_POINTS];

    record Pose(double handX, double handY, double angle, double reach) {
        double tipX() { return handX + Math.cos(angle) * reach; }
        double tipY() { return handY + Math.sin(angle) * reach; }
    }

    void begin(int next) { begin(next, EquipmentLoadout.Level.BASIC); }

    void begin(int next, EquipmentLoadout.Level tier) {
        Move[] moves = CHAINS[tier.ordinal()];
        if (next < 0 || next >= moves.length) throw new IllegalArgumentException("Invalid combo stage");
        level = tier;
        stage = next;
        move = moves[next];
        cancel();
    }

    void cancel() { hit.clear(); secondHit.clear(); }
    int stage() { return stage; }
    int nextStage() { return (stage + 1) % CHAINS[level.ordinal()].length; }
    String name() { return move.name; }
    double duration() { return move.duration; }
    double activeStart() { return move.start; }
    double activeEnd() { return move.end; }
    double chainAt() { return move.chain; }

    private static Move basic(int stage) {
        if (stage < 0 || stage >= STAGES) throw new IllegalArgumentException("Invalid combo stage");
        return CHAINS[0][stage];
    }

    // [BLOCK: BASIC COMBO DATA] Shared by the original pose tooling and tests.
    static String name(int stage) { return basic(stage).name; }
    static double duration(int stage) { return basic(stage).duration; }
    static double activeStart(int stage) { return basic(stage).start; }
    static double activeEnd(int stage) { return basic(stage).end; }
    static double chainAt(int stage) { return basic(stage).chain; }
    static int color(int stage) { return basic(stage).color; }
    static BufferedImage icon() { return weapon; }

    double lungeSpeed(double time) {
        if (time < move.start || time > move.end) return 0;
        double progress = move.progress(time);
        Shape shape = move.shape;
        return progress >= shape.driveStart && progress < shape.driveEnd ? shape.speed : 0;
    }

    // [BLOCK: FUNCTION] SpearAttack.blue - Handle blue for SpearAttack.
    private static boolean blue(int pixel){
        int r=(pixel>>16)&255,g=(pixel>>8)&255,b=pixel&255;
        return (pixel>>>24)>64 && b>90 && g>85 && b>r*1.05;
    }
    /** Cache a pole using the supplied blue spearhead; no images are made during play. */
    // [BLOCK: ASSET PREPARATION] SpearAttack.loadWeapon - Cache the supplied spearhead and matching shaft before gameplay.
    static void loadWeapon(BufferedImage source){
        int tipX=-1,minY=source.getHeight(),maxY=-1;
        for(int y=0;y<32;y++)for(int x=0;x<source.getWidth();x++)if(blue(source.getRGB(x,y))){
            if(y<minY){tipX=x;minY=y;}
            maxY=y;
        }
        if(tipX<0)throw new IllegalArgumentException("Spearhead missing from supplied sprite");
        weapon=new BufferedImage(9,51,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=weapon.createGraphics();
        try{
            g.setColor(new Color(0x281C17));g.fillRect(3,10,3,48);
            g.setColor(new Color(0x9A602F));g.fillRect(4,10,1,47);
            g.setColor(new Color(0xDDA451));g.fillRect(4,14,1,35);
            g.setColor(new Color(0x455E66));g.fillRect(2,10,5,4);
            g.setColor(new Color(0xB7DCE1));g.fillRect(3,10,3,2);
        }finally{g.dispose();}
        int cx=tipX;
        for(int y=Math.max(0,minY-1);y<=Math.min(31,maxY+1);y++)
            for(int x=cx-4;x<=cx+4;x++){
                int dx=x-cx+4,dy=y-minY+1;
                if(x>=0&&x<source.getWidth()&&dy>=0&&dy<14){
                    int rgb=source.getRGB(x,y);
                    if((rgb>>>24)<128)continue;
                    int red=rgb>>16&255,green=rgb>>8&255,blue=rgb&255;
                    boolean outline=red<80&&green<90&&blue<100;
                    boolean metal=blue>red*1.1&&blue>=green*.8;
                    boolean glint=red>150&&blue>=green*.95&&green>=red*.95;
                    if(outline||metal||glint)weapon.setRGB(dx,dy,0xFF000000|(rgb&0xFFFFFF));
                }
            }
        for(int x=3;x<=5;x++)weapon.setRGB(x,13,0xFF455E66);
        weapon.setRGB(4,13,0xFF95B8BC);
    }

    private static BasicStroke stroke(int width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    private static double clamp(double value) { return Math.max(0, Math.min(1, value)); }

    private static double smooth(double value) {
        double p = clamp(value);
        return p * p * (3 - 2 * p);
    }

    private static double forward(Player.Dir dir) {
        return switch (dir) { case RIGHT -> 0; case DOWN -> 90; case LEFT -> 180; case UP -> -90; };
    }

    private static double shortestTurn(double degrees) { return Math.IEEEremainder(degrees, 360); }

    private static double pulse(double time, Move move) { return Math.sin(move.progress(time) * Math.PI); }

    static Player.Dir bodyDirection(Player.Dir dir, double time, int stage) {
        return bodyDirection(dir, time, basic(stage));
    }

    private static Player.Dir bodyDirection(Player.Dir dir, double time, Move move) {
        if (!move.shape.spins() || time < move.start || time > move.end) return dir;
        double turns = (dir == Player.Dir.LEFT && move.shape == Shape.STORM ? -360 : 360)
                * smooth(move.progress(time));
        int quarter = Math.floorMod((int) Math.round((forward(dir) + turns) / 90), 4);
        return switch (quarter) {
            case 0 -> Player.Dir.RIGHT;
            case 1 -> Player.Dir.DOWN;
            case 2 -> Player.Dir.LEFT;
            default -> Player.Dir.UP;
        };
    }

    static int bodyOffsetX(Player.Dir dir, double time, int stage) { return offsetX(dir, time, basic(stage)); }
    static int bodyOffsetY(Player.Dir dir, double time, int stage) { return offsetY(dir, time, basic(stage)); }
    int bodyOffsetX(Player.Dir dir, double time) { return offsetX(dir, time, move); }
    int bodyOffsetY(Player.Dir dir, double time) { return offsetY(dir, time, move); }

    private static int offsetX(Player.Dir dir, double time, Move move) {
        return (int) Math.round(Math.cos(Math.toRadians(forward(dir))) * pulse(time, move) * move.shape.lean);
    }

    private static int offsetY(Player.Dir dir, double time, Move move) {
        double pulse = pulse(time, move), lift = pulse * move.shape.lift;
        if (move.shape.slams() && time < move.end) lift = Math.sin(clamp(time / move.end) * Math.PI) * move.shape.lift;
        return (int) Math.round(Math.sin(Math.toRadians(forward(dir))) * pulse * move.shape.lean - lift);
    }

    Player.Dir poseDirection(Player.Dir dir, double time) { return bodyDirection(dir, time, move); }

    CombatBody.Frame body(Player.Dir dir, double time) { return body(dir, time, move); }

    private static CombatBody.Frame body(Player.Dir dir, double time, Move move) {
        int phase = time < move.start ? 0 : time >= move.end ? 3 : time < (move.start + move.end) / 2 ? 1 : 2;
        return CombatBody.at(bodyDirection(dir, time, move), move.shape.body, phase);
    }

    static Pose pose(Player.Dir dir, double time, int stage) { return pose(dir, time, basic(stage)); }
    Pose pose(Player.Dir dir, double time) { return pose(dir, time, move); }

    // [BLOCK: SWEPT GEOMETRY] Compute one continuous blade path. The mounted shaft always starts in the selected frame's fist.
    private static Pose pose(Player.Dir dir, double time, Move move) {
        Shape shape = move.shape;
        double facing = forward(dir);
        boolean upgraded = shape.ordinal() >= STAGES;
        double turn = dir == Player.Dir.LEFT && upgraded ? -1 : 1;
        double start = facing + turn * shape.startAngle, end = facing + turn * shape.endAngle;
        if (shape == Shape.CUT) {
            start = switch (dir) { case LEFT -> -65; case DOWN -> -15; case UP -> -170; default -> -115; };
            end = switch (dir) { case LEFT -> -220; case DOWN -> 150; case UP -> -10; default -> 40; };
        }
        double u = move.progress(time), angle;
        if (time < move.start) {
            double travel = upgraded ? shortestTurn(start + 90) : start + 90;
            angle = -90 + travel * smooth(time / move.start);
        } else if (time <= move.end) {
            angle = start + (end - start) * smooth(u);
            if (shape.body == 3) angle += turn * Math.sin(u * Math.PI * 2) * 24;
        } else {
            double back = -90 - end;
            if (shape != Shape.CUT) back = shortestTurn(back);
            angle = end + back * smooth((time - move.end) / (move.duration - move.end));
        }

        double p = pulse(time, move), radians = Math.toRadians(angle);
        double hx = dir == Player.Dir.LEFT ? -9 : 9, hy = dir == Player.Dir.UP ? -22 : -20;
        if (shape.spins()) {
            hx = Math.cos(radians) * 8;
            hy = -21 + Math.sin(radians) * 3;
        } else {
            hx += Math.cos(Math.toRadians(facing)) * p * 2;
            hy += Math.sin(Math.toRadians(facing)) * p * 2;
        }

        double reach = 27 + p * (move.reach - 27);
        if (shape == Shape.DOUBLE_THRUST) {
            double strike = u < .5 ? u / .5 : (u - .5) / .5;
            reach = 24 + (move.reach - 24) * Math.sin(strike * Math.PI);
        } else if (shape.thrusts()) {
            reach = time <= move.end
                    ? 24 + (move.reach - 24) * smooth(u / .45)
                    : move.reach + (24 - move.reach) * smooth((time - move.end) / (move.duration - move.end));
        }
        int ox = offsetX(dir, time, move), oy = offsetY(dir, time, move);
        double tipX = hx + ox + Math.cos(radians) * reach, tipY = hy + oy + Math.sin(radians) * reach;
        CombatBody.Frame body = body(dir, time, move);
        hx = body.handX() + ox;
        hy = body.handY() + oy;
        return new Pose(hx, hy, Math.atan2(tipY - hy, tipX - hx), Math.hypot(tipX - hx, tipY - hy));
    }

    // [BLOCK: COMBAT COLLISION] Sample the actual pole in the active window and enforce the per-strike hit limit.
    void update(Player owner, double previous, double current, List<Enemy> enemies) {
        if (GameSfx.active() && previous < move.start && current >= move.start) {
            String tier = GameSfx.tier(level);
            String sound;
            if (java.util.concurrent.ThreadLocalRandom.current().nextBoolean()) sound = tier + "_combo_0" + (stage + 1);
            else if (stage == CHAINS[level.ordinal()].length - 1) sound = tier + "_finisher_01";
            else sound = GameSfx.variant(tier + (move.shape.thrusts() ? "_thrust" : "_swing"), 2);
            GameSfx.play(sound);
        }
        double from = Math.max(move.start, previous), to = Math.min(move.end, current);
        if (to >= from && !enemies.isEmpty()) {
            int samples = Math.max(1, (int) Math.ceil((to - from) / .003));
            for (int sample = 0; sample <= samples; sample++) {
                double time = from + (to - from) * sample / samples;
                double progress = move.progress(time);
                Set<Enemy> struck = hit;
                if (move.shape == Shape.DOUBLE_THRUST) {
                    if (progress > .40 && progress < .56) continue;
                    if (progress >= .56) struck = secondHit;
                }
                strike(owner, pose(owner.dir, time), struck, enemies);
            }
        }
        Pose tip = pose(owner.dir, current);
        Player.Dir facing = poseDirection(owner.dir, current);
        BufferedImage body = GearPoseArt.attackBody(body(owner.dir, current).image(), facing,
                owner.equipment().level(EquipmentLoadout.Gear.SHIELD));
        int bodyIndex = move.shape.body;
        Move template = basic(bodyIndex);
        double cueScale = (template.end - template.start) / (move.end - move.start);
        ComboEffects.step(bodyIndex, owner.dir,
                template.start + (previous - move.start) * cueScale, template.start + (current - move.start) * cueScale,
                owner.x, owner.y, owner.x + tip.tipX() * GameScale.AGYU, owner.y + tip.tipY() * GameScale.AGYU,
                body, bodyOffsetX(owner.dir, current) * GameScale.AGYU, bodyOffsetY(owner.dir, current) * GameScale.AGYU,
                move.color, level);
    }

    private void strike(Player owner, Pose pose, Set<Enemy> struck, List<Enemy> enemies) {
        double scale = GameScale.AGYU;
        double ax = owner.x + (pose.handX + Math.cos(pose.angle) * 8) * scale;
        double ay = owner.y + (pose.handY + Math.sin(pose.angle) * 8) * scale;
        double bx = owner.x + pose.tipX() * scale, by = owner.y + pose.tipY() * scale;
        double padding = RADIUS * scale;
        for (Enemy enemy : enemies) {
            if (!enemy.alive() || struck.contains(enemy) || (!move.shape.spins() && behind(owner, enemy))) continue;
            Rectangle2D box = enemy.hurtBox();
            box.setRect(box.getX() - padding, box.getY() - padding,
                    box.getWidth() + padding * 2, box.getHeight() + padding * 2);
            if (!box.intersectsLine(ax, ay, bx, by)) continue;
            struck.add(enemy);
            int health = enemy.health();
            enemy.damage(owner.spearDamage(move.damage), owner.x, owner.y);
            if (GameSfx.active() && enemy.health() < health)
                GameSfx.nearbyVariant(GameSfx.tier(level) + "_hit", 2, enemy.x, enemy.y);
            enemy.kbx *= move.knockback;
            enemy.kby *= move.knockback;
            ComboEffects.hit(move.shape.body, enemy.x, enemy.y - 8, move.color, level);
            if (move.shape.slams()) {
                Fx.shake(level == EquipmentLoadout.Level.LEGENDARY ? 4.1 : 3.2, .18);
                Fx.hitStop(.075);
            }
        }
    }

    private static boolean behind(Player owner, Enemy target) {
        return switch (owner.dir) {
            case LEFT -> target.x > owner.x + 4;
            case RIGHT -> target.x < owner.x - 4;
            case UP -> target.y > owner.y + 4;
            case DOWN -> target.y < owner.y - 4;
        };
    }

    // [BLOCK: BRUSHED EFFECTS] Render the sampled blade path with a slender thrust or a broad sweep.
    void drawTrail(Graphics2D target, int sx, int sy, Player.Dir dir, double time) {
        if (weapon == null) return;
        if (level != EquipmentLoadout.Level.BASIC) {
            drawElementalTrail(target, sx, sy, dir, time);
            return;
        }
        if (time < move.start || time >= move.end + .08) return;
        double end = Math.min(time, move.end);
        double begin = Math.max(move.start, end - (move.shape.spins() ? .18 : .10));
        double fade = 1 - Math.max(0, time - move.end) / .08;
        Path2D path = new Path2D.Double();
        for (int i = 0; i <= 16; i++) {
            Pose pose = pose(dir, begin + (end - begin) * i / 16);
            if (i == 0) path.moveTo(sx + pose.tipX(), sy + pose.tipY());
            else path.lineTo(sx + pose.tipX(), sy + pose.tipY());
        }
        Graphics2D g = (Graphics2D) target.create();
        try {
            boolean thrust = move.shape.thrusts();
            g.setStroke(thrust ? THRUST_GLOW : move.shape.slams() ? FINISH_GLOW : SWEEP_GLOW);
            g.setColor(new Color((int) (60 * fade) << 24 | move.color, true));
            g.draw(path);
            g.setStroke(thrust ? THRUST_CORE : move.shape.slams() ? FINISH_CORE : SWEEP_CORE);
            g.setColor(new Color((int) (217 * fade) << 24 | move.color, true));
            g.draw(path);
            g.setStroke(LIGHT_STROKE);
            g.setColor(new Color(244, 255, 255, (int) (240 * fade)));
            g.draw(path);
            if (thrust) drawThrustLines(g, sx, sy, pose(dir, end));
        } finally {
            g.dispose();
        }
    }

    // [BLOCK: ELEMENTAL SPEAR FX] Sample the blade poses to follow the spear's motion.
    private void drawElementalTrail(Graphics2D g, int sx, int sy, Player.Dir dir, double time) {
        double linger = level == EquipmentLoadout.Level.RARE ? .10 : .16;
        if (time >= move.end + linger) return;
        if (time < move.start) {
            Pose tip = pose(dir, time);
            WeaponEffects.charge(g, level, sx + (int) Math.round(tip.tipX()), sy + (int) Math.round(tip.tipY()),
                    tip.angle(), time, clamp(time / move.start));
            return;
        }
        double end = Math.min(time, move.end);
        double span = move.shape.spins() ? .19 : level == EquipmentLoadout.Level.RARE ? .11 : .15;
        double begin = Math.max(move.start, end - span);
        for (int i = 0; i < trailX.length; i++) {
            Pose tip = pose(dir, begin + (end - begin) * i / (trailX.length - 1));
            trailX[i] = sx + (int) Math.round(tip.tipX());
            trailY[i] = sy + (int) Math.round(tip.tipY());
        }
        if (!move.shape.thrusts() && time <= move.end) drawCrescent(g, sx, sy, dir, time);
        double fade = 1 - Math.max(0, time - move.end) / linger;
        WeaponEffects.trail(g, level, trailX, trailY, pose(dir, end).angle(), time, fade,
                move.shape.thrusts(), move.shape.spins() || move.shape.slams() || move.shape == Shape.COMET);
    }

    private void drawThrustLines(Graphics2D g, int sx, int sy, Pose pose) {
        double dx = Math.cos(pose.angle), dy = Math.sin(pose.angle);
        double x = sx + pose.tipX(), y = sy + pose.tipY();
        for (int side = -1; side <= 1; side += 2) {
            g.drawLine((int) Math.round(x - dx * 23 - dy * side * 6),
                    (int) Math.round(y - dy * 23 + dx * side * 6),
                    (int) Math.round(x - dx * 4 - dy * side * 2),
                    (int) Math.round(y - dy * 4 + dx * side * 2));
        }
    }

    private void drawCrescent(Graphics2D target, int sx, int sy, Player.Dir dir, double time) {
        double progress = move.progress(time);
        BufferedImage effect = EquipmentArt.spearEffect(level, Math.min(7, (int) (progress * 8)));
        if (effect == null) return;
        Pose pose = pose(dir, time);
        Graphics2D g = (Graphics2D) target.create();
        try {
            // The supplied crescent is offset toward the blade and sized at native character scale.
            g.translate(sx + pose.handX + (pose.tipX() - pose.handX) * .67,
                    sy + pose.handY + (pose.tipY() - pose.handY) * .67);
            g.rotate(pose.angle);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            float alpha = .10f + (float) Math.sin(progress * Math.PI) * .13f;
            if (g.getComposite() instanceof AlphaComposite incoming) alpha *= incoming.getAlpha();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            double scale = move.shape.slams() ? .63 : .47;
            int w = Math.max(1, (int) Math.round(effect.getWidth() * scale));
            int h = Math.max(1, (int) Math.round(effect.getHeight() * scale));
            g.drawImage(effect, -w / 2, -h / 2, w, h, null);
        } finally {
            g.dispose();
        }
    }

    // [BLOCK: WEAPON LAYER] Render about the same closed fist that the collision geometry uses.
    boolean drawWeapon(Graphics2D g, int sx, int sy, Player.Dir dir, Pose pose) {
        if (weapon == null) return false;
        EquipmentArt.drawSpear(g, level, sx + pose.handX, sy + pose.handY,
                pose.angle, pose.reach, 14, dir == Player.Dir.LEFT);
        return true;
    }
}
