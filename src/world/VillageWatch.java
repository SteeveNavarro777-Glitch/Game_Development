import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;

/** Coordinates opposite-gate rotations and one village raid each night. */
final class VillageWatch {
    static final int FIRST_ALARM=28, LAST_ALARM=(int)DayNightCycle.PHASE_SECONDS-65;
    private static final double WARNING = 4, BREACH_TIME = 2.4;
    private static final long NIGHT_SEED_STEP = 0x9E3779B97F4A7C15L;
    private static final double[] LANES = {-24, 0, 24};
    private final List<Post> posts = new ArrayList<>();
    private final List<Rotation> rotations;
    private final List<VillageGuard> guards;
    private final List<Npc> residents;
    private final List<VillageRaider> wave = new ArrayList<>(LANES.length);
    private final List<Palisade.Gate> gatesToSecure = new ArrayList<>(4);
    private final long raidSeed;
    private RaidPlan plan;
    private Raid raid;
    private long nextRaidNight = 1;
    private double clearNotice;

    private static final class Post {
        final Palisade.Gate gate;
        final VillageGuard[] guards;
        final List<VillageRoute.Spot> patrol;
        int patroller;
        double watchTime;
        boolean changingWatch;

        Post(Palisade.Gate gate) {
            this.gate = gate;
            patrol = List.of(gate.spot(109,0),gate.spot(231,0));
            guards = new VillageGuard[]{
                new VillageGuard(gate,station(0),patrol,VillageGuardArt.Uniform.BEARDED),
                new VillageGuard(gate,station(1),patrol,VillageGuardArt.Uniform.TOPKNOT)
            };
        }

        private VillageRoute.Spot station(int slot) { return gate.spot(52,slot==0?-31:31); }
        boolean coveredForExchange() { return guards[1-patroller].posted()&&!guards[patroller].transferring(); }
        void receivePatroller(VillageGuard incoming) {
            guards[patroller]=incoming;
            incoming.transfer(gate,station(patroller),patrol);
            watchTime=0;
            changingWatch=false;
        }
    }

    private static final class Rotation {
        final Post first, second;
        final double start;
        long completedNight;

        Rotation(Post first, Post second, double start) {
            this.first=first;this.second=second;this.start=start;
        }

        void exchange(long night) {
            VillageGuard departing=first.guards[first.patroller];
            first.receivePatroller(second.guards[second.patroller]);
            second.receivePatroller(departing);
            completedNight=night;
        }
    }

    private record RaidPlan(long night, int warningAt, Post post) {}

    private static final class Raid {
        final Post post;
        final long night;
        double warning = WARNING, pressure;
        boolean launched, forcedGate;
        Raid(RaidPlan plan) { post=plan.post();night=plan.night(); }
    }

    VillageWatch(World world, List<Npc> residents, long seed) {
        this.residents = residents;
        raidSeed = seed;
        List<VillageGuard> placed = new ArrayList<>(8);
        for (Palisade.Gate gate : world.palisade.gates()) {
            Post post = new Post(gate);
            posts.add(post);
            placed.addAll(List.of(post.guards));
        }
        guards = List.copyOf(placed);
        rotations = List.of(new Rotation(post(Palisade.Side.WEST),post(Palisade.Side.EAST),8),
                new Rotation(post(Palisade.Side.NORTH),post(Palisade.Side.SOUTH),14));
    }

    private Post post(Palisade.Side side) {
        for(Post post:posts)if(post.gate.side==side)return post;
        throw new IllegalStateException("Village gate missing: "+side);
    }

    List<VillageGuard> guards() { return guards; }
    long nextRaidNight(){return nextRaidNight;}
    void restoreRaidSchedule(long nextNight){nextRaidNight=nextNight;}
    void savePrev() { for (VillageGuard guard : guards) guard.savePrev(); }

    void update(double dt, World world, Player player, List<Enemy> enemies) {
        DayNightCycle clock = world.dayNight;
        clearNotice = Math.max(0, clearNotice-dt);
        if (raid != null) updateRaid(dt,world,player,enemies);
        if (raid == null) schedule(world,enemies);
        if (!gatesToSecure.isEmpty()) secureGates(world,player,enemies);
        if (clock.night()) rotateWatches(clock);

        for (Post post : posts) {
            boolean night = clock.night();
            boolean underAttack = night && underAttack(post);
            if (!night) {
                post.watchTime = 0;
                post.changingWatch = false;
                post.patroller = (int)(clock.number() & 1);
            } else if (!underAttack && !post.guards[post.patroller].transferring()) {
                post.watchTime += dt;
                if (post.watchTime >= 30) post.changingWatch = true;
                if (post.changingWatch && post.guards[post.patroller].posted()) {
                    post.patroller = 1-post.patroller;
                    post.watchTime = 0;
                    post.changingWatch = false;
                }
            }
            for (int i=0; i<post.guards.length; i++) {
                VillageGuard guard = post.guards[i];
                boolean patrol = night && !post.changingWatch && !underAttack && i==post.patroller
                        &&post.guards[1-i].posted();
                guard.update(dt,world,patrol,underAttack?nearestThreat(guard):null);
            }
        }
    }

    private void rotateWatches(DayNightCycle clock) {
        for (Rotation rotation : rotations) {
            if (rotation.completedNight == clock.number() || clock.phaseSeconds() < rotation.start
                    || underAttack(rotation.first) || underAttack(rotation.second)
                    || !rotation.first.coveredForExchange() || !rotation.second.coveredForExchange()) continue;
            rotation.exchange(clock.number());
        }
    }

    private boolean underAttack(Post post) { return raid != null && raid.post == post; }

    private void schedule(World world, List<Enemy> enemies) {
        DayNightCycle clock = world.dayNight;
        if (clock.number() < nextRaidNight || !clock.night()) return;
        if (plan == null || plan.night() != clock.number()) {
            SplittableRandom random = new SplittableRandom(raidSeed ^ (clock.number() * NIGHT_SEED_STEP));
            plan = new RaidPlan(clock.number(), random.nextInt(FIRST_ALARM,LAST_ALARM+1),
                    posts.get(random.nextInt(posts.size())));
        }
        if (clock.phaseSeconds() < plan.warningAt()) return;
        raid = new Raid(plan);
        GameSfx.play("raid_warning");
        if (clock.remainingSeconds() <= WARNING+1) launch(world,enemies);
    }

    private void updateRaid(double dt, World world, Player player, List<Enemy> enemies) {
        boolean night = world.dayNight.night();
        Palisade.Gate gate = raid.post.gate;
        if (!raid.launched) {
            if (!night || world.dayNight.number()!=raid.night) { raid=null; return; }
            raid.warning -= dt;
            if (raid.warning <= 0) launch(world,enemies);
            return;
        }
        if (wave.stream().noneMatch(enemy -> enemy.alive() && !enemy.removable())) {
            clearNotice = night && !wave.isEmpty() ? 5 : 0;
            if(clearNotice>0)GameSfx.play("raid_all_clear");
            if (raid.forcedGate && gate.open() && !gatesToSecure.contains(gate)) gatesToSecure.add(gate);
            raid = null;
            wave.clear();
            return;
        }
        if (night && !gate.open() && wave.stream().anyMatch(VillageRaider::atGate)) {
            raid.pressure += dt;
            if (raid.pressure >= BREACH_TIME) {
                world.toggleGate(gate);
                raid.forcedGate = true;
                GameSfx.nearby("raid_gate_splinter",gate.closed.getCenterX(),gate.closed.getCenterY());
                Fx.burst(gate.closed.getCenterX(),gate.closed.getCenterY()-10,0xBA9167,22,78,.55,46,3);
            }
        } else raid.pressure = 0;
    }

    private void secureGates(World world, Player player, List<Enemy> enemies) {
        gatesToSecure.removeIf(gate->{
            if (!gate.open()) return true;
            if ((raid!=null && raid.post.gate==gate) || gate.occupied(player,enemies,residents) || guardsAtLeaf(gate))
                return false;
            world.toggleGate(gate);
            GameSfx.nearby("gate_close",gate.closed.getCenterX(),gate.closed.getCenterY());
            GameSfx.nearby("gate_latch",gate.closed.getCenterX(),gate.closed.getCenterY());
            return true;
        });
    }

    private void launch(World world, List<Enemy> enemies) {
        raid.launched = true;
        nextRaidNight = raid.night+1;
        Palisade.Gate gate = raid.post.gate;
        List<Npc> targets = new ArrayList<>(residents);
        for (double lane : LANES) {
            VillageRoute.Spot start = gate.spot(-130,lane);
            VillageRoute.Spot approach = gate.spot(-15,lane);
            if (!VillageRoute.clear(world,start.x(),start.y(),approach,18,8)) start=gate.spot(-66,lane);
            if (!VillageRoute.clear(world,start.x(),start.y(),approach,18,8)) start=approach;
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
        if (raid == null) return clearNotice>0 ? "The guards have secured the village" : null;
        if (!world.dayNight.night()) return null;
        String gate = raid.post.gate.side.name().toLowerCase(Locale.ROOT);
        String name = Character.toUpperCase(gate.charAt(0))+gate.substring(1)+" gate";
        if (!raid.launched) return name+" watch has spotted movement";
        return raid.post.gate.open()? "Raiders through the "+gate+" gate" : name+" under attack";
    }

    Palisade.Gate alarmGate(World world) {
        return raid!=null&&world.dayNight.night()?raid.post.gate:null;
    }
}
