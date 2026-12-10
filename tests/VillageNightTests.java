import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/** Regression coverage for residence access, rotating watches and autonomous defense. */
public final class VillageNightTests {
    private static final double STEP = 1.0/30;
    private static int checks;

    private VillageNightTests() {}

    public static void main(String[] args) throws Exception {
        Assets.load();
        System.out.println("Village night checks passed: "+run());
    }

    static int run() throws IOException {
        checks=0;
        checkGuardArt();
        checkHomes();
        checkCrossGateRotations();
        for(int gate=0;gate<4;gate++)checkRaid(gate);
        checkLegacyRaidSchedule();
        checkThreat();
        return checks;
    }

    private static void checkGuardArt() {
        Set<Integer> silhouettes=new HashSet<>();
        for(VillageGuardArt.Uniform uniform:VillageGuardArt.Uniform.values()) {
            var pose=VillageGuardArt.pose(uniform,Player.Dir.DOWN,false,0);
            silhouettes.add(java.util.Arrays.hashCode(pose.image().getRGB(0,0,64,64,null,0,64)));
            for(Player.Dir dir:Player.Dir.values())for(int frame=0;frame<3;frame++) {
                var torch=VillageGuardArt.pose(uniform,dir,true,frame);
                var spear=VillageGuardArt.pose(uniform,dir,false,frame);
                check(torch.image()!=spear.image(),"Torch and spear stances share a frame");
                check(torch.flameY()<-16&&torch.flameY()>=-39&&Math.abs(torch.flameX())>=7,
                        "Torchlight is detached from the raised hand");
                var image=spear.image();
                int first=image.getHeight(),last=-1;
                for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)
                    if((image.getRGB(x,y)>>>24)>=140){first=Math.min(first,y);last=Math.max(last,y);}
                check(last==VillageGuardArt.FOOT_Y&&last-first+1<=39,"Guard body is oversized or off its foot anchor");
            }
        }
        check(silhouettes.size()==2,"The two watch designs use identical sprites");
    }

    private static void checkHomes() {
        World world=new World(7);
        List<Npc> villagers=NpcPopulation.create(world);
        Set<World.Building> homes=new HashSet<>();
        for(Npc npc:villagers)check(npc.home()!=null&&homes.add(npc.home()),"Duplicate or missing civilian home");
        double smithX=villagers.get(1).x(),smithY=villagers.get(1).y();
        Set<World.Building> opened=new HashSet<>();
        world.dayNight.update(165);
        for(int tick=0;tick<900;tick++){
            world.dayNight.update(STEP);
            for(Npc npc:villagers){
                npc.update(STEP,world);
                World.Building home=npc.home();
                if(home.doorProgress()>0){
                    opened.add(home);
                    check(world.blocked(new Rectangle2D.Double(home.doorX()-3,home.y-8,6,5)),
                            "Open house allowed general passage through its footprint");
                }
                if(npc.outdoors())check(!world.blocked(npc.feetBox()),npc.id()+" walked through a solid object");
                if(world.dayNight.night())check(!npc.visible(),npc.id()+" was still outdoors once night fell");
            }
        }
        check(opened.size()==villagers.size(),"A house never opened during the evening");
        for(Npc npc:villagers){
            check(!npc.visible()&&npc.home().sheltered()&&npc.home().doorProgress()==0,npc.id()+" did not settle in for the night");
            check(!npc.canTalk(new Player(npc.x(),npc.y())),"Sheltered villager still offered dialogue");
        }
        world.dayNight.update(180-world.dayNight.phaseSeconds());
        for(int tick=0;tick<900;tick++)for(Npc npc:villagers)npc.update(STEP,world);
        for(Npc npc:villagers)check(npc.outdoors()&&!npc.home().sheltered()&&npc.home().doorProgress()==0,npc.id()+" stayed inside at dawn");
        check(Math.hypot(villagers.get(1).x()-smithX,villagers.get(1).y()-smithY)<1,"The smith did not return to the forge");
    }

    private static void checkCrossGateRotations() {
        World world=new World(7);
        Player player=new Player(World.SPAWN_X,World.SPAWN_Y);
        List<Enemy> enemies=new ArrayList<>();
        VillageWatch watch=new VillageWatch(world,List.of(),7);
        check(watch.guards().size()==8,"Expected two guards per gate");
        watch.update(STEP,world,player,enemies);
        Map<VillageGuard,Palisade.Side> origins=new IdentityHashMap<>();
        for(VillageGuard guard:watch.guards()){
            check(guard.posted()&&world.inVillage(guard.x(),guard.y()),"Guard started away from the post");
            check(!guard.hasTorch(),"Daytime guard is holding a torch");
            check(!world.blocked(new Rectangle2D.Double(guard.x()-5,guard.y()-6,10,6)),"Blocked guard post");
            origins.put(guard,guard.gate.side);
        }
        world.dayNight.update(180);
        EnumSet<Palisade.Side> arrived=EnumSet.noneOf(Palisade.Side.class);
        for(int tick=0;tick<70*30&&arrived.size()<4;tick++){
            step(world,watch,player,List.of(),enemies);
            for(Palisade.Gate gate:world.palisade.gates()){
                if(watch.alarmGate(world)==gate)continue;
                check(watch.guards().stream().anyMatch(guard->guard.gate==gate&&guard.posted()),
                        "Night rotation left "+gate.side+" without a guard");
            }
            for(VillageGuard guard:watch.guards()){
                Palisade.Side origin=origins.get(guard);
                if(guard.gate.side==origin)continue;
                Palisade.Side opposite=switch(origin){
                    case NORTH->Palisade.Side.SOUTH;
                    case SOUTH->Palisade.Side.NORTH;
                    case EAST->Palisade.Side.WEST;
                    case WEST->Palisade.Side.EAST;
                };
                check(guard.gate.side==opposite,"Night patrol did not switch to the opposite gate");
                check(world.inVillage(guard.x(),guard.y()),"Night patrol left the village");
                if(guard.transferring()&&watch.alarmGate(world)!=guard.gate){
                    check(guard.hasTorch(),"A night patrol crossed the village without a torch");
                }
                if(!guard.transferring())arrived.add(origin);
            }
        }
        check(arrived.size()==4,"Patrol guards did not reach all four opposite gates: "+arrived);
        world.dayNight.update(180-world.dayNight.phaseSeconds());
        for(int tick=0;tick<10*30;tick++)step(world,watch,player,List.of(),enemies);
        check(watch.guards().stream().allMatch(VillageGuard::posted),"Patrol did not return to daytime posts");
    }

    private static void checkRaid(int gateIndex) {
        World world=new World(7);
        List<Npc> villagers=NpcPopulation.create(world);
        Player player=new Player(World.SPAWN_X,World.SPAWN_Y);
        List<Enemy> enemies=new ArrayList<>();
        long seed=0;
        for(;;seed++){
            SplittableRandom random=new SplittableRandom(seed^0x9E3779B97F4A7C15L);
            random.nextInt(35,91);
            if(random.nextInt(4)==gateIndex)break;
        }
        VillageWatch watch=new VillageWatch(world,villagers,seed);
        Palisade.Gate gate=world.palisade.gates().get(gateIndex);
        Set<VillageRaider> wave=new HashSet<>();
        boolean alarm=false,breached=false,crossed=false;
        world.dayNight.update(180);
        for(int tick=0;tick<155*30;tick++){
            step(world,watch,player,villagers,enemies);
            Palisade.Gate threatened=watch.alarmGate(world);
            if(threatened!=null){
                check(threatened==gate,"First-night raid reached the wrong seeded gate");
                alarm|=watch.notice(player,world)!=null;
            }
            breached|=gate.open();
            for(Enemy enemy:enemies)if(enemy instanceof VillageRaider raider){
                wave.add(raider);
                crossed|=world.inVillage(raider.x,raider.y)&&raider.insideGate();
            }
        }
        check(alarm&&wave.size()==3,"Missing first-night warning or incomplete wave at "+gate.side);
        check(breached&&crossed,"Raid never breached "+gate.side);
        check(wave.stream().noneMatch(Enemy::alive)&&enemies.isEmpty(),"Guards did not defeat the wave at "+gate.side);
        check(!gate.open(),"Guards did not secure "+gate.side);
        check(watch.nextRaidNight()==2,"One completed raid did not consume night one");
        world.dayNight.update(360-world.dayNight.phaseSeconds());
        player.x=World.T*2;
        player.y=World.T*2;
        check(!world.inVillage(player.x,player.y),"Second-night test player must be away from the village");
        boolean secondWave=false;
        for(int tick=0;tick<105*30&&!secondWave;tick++){
            step(world,watch,player,villagers,enemies);
            secondWave=enemies.stream().anyMatch(VillageRaider.class::isInstance);
        }
        check(secondWave&&watch.nextRaidNight()==3,"The next night did not launch a raid while Agyu was away");
    }

    private static void checkThreat() {
        World world=new World(7);
        List<Npc> villagers=NpcPopulation.create(world);
        Palisade.Gate gate=world.palisade.gates().get(0);
        Npc resident=villagers.stream().min(java.util.Comparator.comparingDouble(
                npc->npc.doorstep().distance(gate.closed.getCenterX(),gate.closed.getCenterY()))).orElseThrow();
        Player player=new Player(World.SPAWN_X,World.SPAWN_Y);
        world.dayNight.update(168);
        for(int i=0;i<15*30;i++){
            world.dayNight.update(STEP);
            for(Npc npc:villagers)npc.update(STEP,world);
        }
        check(resident.home().sheltered(),"Raid threat must target a sheltered resident");
        world.toggleGate(gate);
        VillageRaider raider=new VillageRaider(gate.spot(62,0),gate,0,resident,new VillageGuard[0]);
        for(int i=0;i<30*30&&resident.canBeRaided();i++)raider.update(STEP,player,world,null);
        check(!resident.canBeRaided(),"An unchecked raider never reached and injured a resident");
        world.dayNight.update(180-world.dayNight.phaseSeconds());
        resident.update(STEP,world);
        check(resident.canBeRaided(),"Raid injuries did not recover at dawn");
        Fx.clear();
    }

    private static void checkLegacyRaidSchedule() throws IOException {
        Path file=Files.createTempFile(Path.of("build"),"night-save-",".save");
        try {
            Player player=new Player(World.SPAWN_X,World.SPAWN_Y);
            var boss=new TerritoryEncounter.Checkpoint(10,0);
            JourneySave.write(file,new JourneySave.Snapshot(player.checkpoint(),17,230,230,0,0,
                    List.of(),new int[SideQuests.TASKS.size()],0,0,0,5,List.of(boss,boss,boss),List.of()));
            check(JourneySave.read(file).nextRaidNight()==5,"The current save lost its raid schedule");
            try(RandomAccessFile older=new RandomAccessFile(file.toFile(),"rw")){
                older.seek(Integer.BYTES);
                older.writeInt(1);
            }
            JourneySave.Snapshot migrated=JourneySave.read(file);
            check(migrated.nextRaidNight()==1&&migrated.worldClock()==230,
                    "An older save still delayed nightly raids for several nights");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void step(World world,VillageWatch watch,Player player,List<Npc> villagers,List<Enemy> enemies) {
        world.dayNight.update(STEP);
        for(Npc npc:villagers)npc.update(STEP,world);
        watch.update(STEP,world,player,enemies);
        for(Enemy enemy:enemies)enemy.update(STEP,player,world,null);
        enemies.removeIf(Enemy::removable);
        Fx.update(STEP);
    }

    private static void check(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
        checks++;
    }
}
