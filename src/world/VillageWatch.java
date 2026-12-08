import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Coordinates permanent gate assignments and the occasional nighttime breach. */
final class VillageWatch {
    private static final double FIRST_ALARM = 34, LAST_ALARM = 108, WARNING = 4, BREACH_TIME = 2.4;
    private static final double[] LANES = {-24, 0, 24};
    private final List<Post> posts = new ArrayList<>();
    private final List<VillageGuard> guards;
    private final List<Npc> residents;
    private final List<VillageRaider> wave = new ArrayList<>(LANES.length);
    private final Random random;
    private Raid raid;
    private long nextRaidNight;
    private double clearNotice;

    private static final class Post {
        final Palisade.Gate gate;
        final VillageGuard[] guards;
        int patroller;
        double watchTime;
        boolean changingWatch;

        Post(Palisade.Gate gate) {
            this.gate = gate;
            List<VillageRoute.Spot> route = List.of(gate.spot(109,0),gate.spot(231,0));
            guards = new VillageGuard[]{
                new VillageGuard(gate,gate.spot(52,-31),route,VillageGuardArt.Uniform.BEARDED),
                new VillageGuard(gate,gate.spot(52,31),route,VillageGuardArt.Uniform.TOPKNOT)
            };
        }
    }

    private static final class Raid {
        final Post post;
        double warning = WARNING, pressure;
        boolean launched, forcedGate, resolved;
        Raid(Post post) { this.post = post; }
    }

    VillageWatch(World world, List<Npc> residents, long seed) {
        this.residents = residents;
        random = new Random(seed);
        nextRaidNight = 2 + random.nextInt(3);
        List<VillageGuard> placed = new ArrayList<>(8);
        for (Palisade.Gate gate : world.palisade.gates()) {
            Post post = new Post(gate);
            posts.add(post);
            placed.addAll(List.of(post.guards));
        }
        guards = List.copyOf(placed);
    }

    List<VillageGuard> guards() { return guards; }
    long nextRaidNight(){return nextRaidNight;}
    void restoreRaidSchedule(long nextNight){nextRaidNight=nextNight;}
    void savePrev() { for (VillageGuard guard : guards) guard.savePrev(); }

    void update(double dt, World world, Player player, List<Enemy> enemies) {
        DayNightCycle clock = world.dayNight;
        clearNotice = Math.max(0, clearNotice-dt);
        if (raid != null) updateRaid(dt,world,player,enemies);
        else schedule(clock,world,player);

        for (Post post : posts) {
            boolean night = clock.night();
            if (!night) {
                post.watchTime = 0;
                post.changingWatch = false;
                post.patroller = (int)(clock.number() & 1);
            } else if (clock.phaseSeconds() > 0) {
                post.watchTime += dt;
                if (post.watchTime >= 30) post.changingWatch = true;
                if (post.changingWatch && post.guards[post.patroller].posted()) {
                    post.patroller = 1-post.patroller;
                    post.watchTime = 0;
                    post.changingWatch = false;
                }
            }
            boolean underAttack = night && raid != null && !raid.resolved && raid.post == post;
            for (int i=0; i<post.guards.length; i++) {
                VillageGuard guard = post.guards[i];
                boolean patrol = night && !post.changingWatch && !underAttack && i==post.patroller
                        &&post.guards[1-i].posted();
                guard.update(dt,world,patrol,underAttack?nearestThreat(guard):null);
            }
        }
    }

    private void schedule(DayNightCycle clock, World world, Player player) {
        if (clock.number() < nextRaidNight || !clock.night()) return;
        double seconds = clock.phaseSeconds();
        if (seconds > LAST_ALARM || clock.number() > nextRaidNight) {
            nextRaidNight = clock.number()+3+random.nextInt(4);
        } else if (seconds >= FIRST_ALARM && world.inVillage(player.x,player.y)) {
            nextRaidNight = clock.number()+3+random.nextInt(4);
            raid = new Raid(posts.get(random.nextInt(posts.size())));
        }
    }

    private void updateRaid(double dt, World world, Player player, List<Enemy> enemies) {
        boolean night = world.dayNight.night();
        Palisade.Gate gate = raid.post.gate;
        if (!raid.launched) {
            if (!night) { raid=null; return; }
            raid.warning -= dt;
            if (raid.warning <= 0) launch(world,enemies);
            return;
        }
        if (wave.stream().noneMatch(enemy -> enemy.alive() && !enemy.removable())) {
            if (!raid.resolved) {
                raid.resolved = true;
                clearNotice = night && !wave.isEmpty() ? 5 : 0;
            }
            if (raid.forcedGate && gate.open()) {
                if (gate.occupied(player,enemies,residents) || guardsAtLeaf(gate)) return;
                world.toggleGate(gate);
            }
            raid = null;
            wave.clear();
            return;
        }
        if (night && !gate.open() && wave.stream().anyMatch(VillageRaider::atGate)) {
            raid.pressure += dt;
            if (raid.pressure >= BREACH_TIME) {
                world.toggleGate(gate);
                raid.forcedGate = true;
                Fx.burst(gate.closed.getCenterX(),gate.closed.getCenterY()-10,0xBA9167,22,78,.55,46,3);
            }
        } else raid.pressure = 0;
    }

    private void launch(World world, List<Enemy> enemies) {
        raid.launched = true;
        Palisade.Gate gate = raid.post.gate;
        List<Npc> targets = new ArrayList<>(residents);
        for (double lane : LANES) {
            VillageRoute.Spot start = gate.spot(-130,lane);
            VillageRoute.Spot approach = gate.spot(-15,lane);
            if (!VillageRoute.clear(world,start.x(),start.y(),approach,18,8)) start=gate.spot(-66,lane);
            if (!VillageRoute.clear(world,start.x(),start.y(),approach,18,8)) continue;
            Npc target = closestResident(targets,gate);
            targets.remove(target);
            VillageRaider raider = new VillageRaider(start,gate,lane,target,raid.post.guards);
            wave.add(raider);
            enemies.add(raider);
        }
    }

    private static Npc closestResident(List<Npc> targets, Palisade.Gate gate) {
        Npc best = null;
        double closest = Double.POSITIVE_INFINITY;
        for (Npc npc : targets) {
            if (!npc.canBeRaided()) continue;
            double distance = npc.doorstep().distance(gate.closed.getCenterX(),gate.closed.getCenterY());
            if (distance < closest) { closest=distance; best=npc; }
        }
        return best;
    }

    private VillageRaider nearestThreat(VillageGuard guard) {
        VillageRaider closest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (VillageRaider raider : wave) {
            if (!raider.alive() || raider.removable() || !raider.insideGate()) continue;
            double candidate = raider.position().distance(guard.x(),guard.y());
            if (candidate < distance) { closest=raider; distance=candidate; }
        }
        return closest;
    }

    boolean guardsAtLeaf(Palisade.Gate gate) {
        for (VillageGuard guard : guards) {
            double x=guard.x(),y=guard.y();
            if(gate.closed.intersects(x-6,y-7,12,8))return true;
        }
        return false;
    }

    String notice(Player player, World world) {
        if (!world.inVillage(player.x,player.y)) return null;
        if (raid == null || raid.resolved) return clearNotice>0 ? "The guards have secured the village" : null;
        if (!world.dayNight.night()) return null;
        String gate = raid.post.gate.side.name().toLowerCase(Locale.ROOT);
        String name = Character.toUpperCase(gate.charAt(0))+gate.substring(1)+" gate";
        if (!raid.launched) return name+" watch has spotted movement";
        return raid.post.gate.open()? "Raiders through the "+gate+" gate" : name+" under attack";
    }

    Palisade.Gate alarmGate(World world) {
        return raid!=null&&!raid.resolved&&world.dayNight.night()?raid.post.gate:null;
    }
}
