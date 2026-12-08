import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Regression coverage for residence access, rotating watches and autonomous defense. */
public final class VillageNightTests {
    private static final double STEP = 1.0/30;
    private static int checks;

    private VillageNightTests() {}

    public static void main(String[] args) throws Exception {
        Assets.load();
        System.out.println("Village night checks passed: "+run());
    }

    static int run() {
        checks=0;
        checkGuardArt();
        checkHomes();
        for(int gate=0;gate<4;gate++)checkRaid(gate);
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

    private static void checkRaid(int gateIndex) {
        World world=new World(7);
        List<Npc> villagers=NpcPopulation.create(world);
        Player player=new Player(World.SPAWN_X,World.SPAWN_Y);
        List<Enemy> enemies=new ArrayList<>();
        long seed=0;
        for(;;seed++){
            Random random=new Random(seed);
            random.nextInt(3);
            random.nextInt(4);
            if(random.nextInt(4)==gateIndex)break;
        }
        VillageWatch watch=new VillageWatch(world,villagers,seed);
        check(watch.guards().size()==8,"Expected two guards per gate");
        watch.update(STEP,world,player,enemies);
        for(VillageGuard guard:watch.guards()){
            check(guard.posted()&&world.inVillage(guard.x(),guard.y()),"Guard started away from the post");
            check(!guard.hasTorch(),"Daytime guard is holding a torch");
            check(!world.blocked(new Rectangle2D.Double(guard.x()-5,guard.y()-6,10,6)),"Blocked guard post");
        }
        world.dayNight.update(180);
        Set<VillageGuard> patrolled=new HashSet<>();
        for(int tick=0;tick<80*30;tick++){
            step(world,watch,player,villagers,enemies);
            for(int i=0;i<8;i+=2){
                VillageGuard first=watch.guards().get(i),second=watch.guards().get(i+1);
                check(first.posted()||second.posted(),"Night patrol abandoned a gate");
            }
            for(VillageGuard guard:watch.guards())
                if(guard.post.distance(guard.x(),guard.y())>72){
                    check(guard.hasTorch(),"A night patrol walked without a torch");
                    patrolled.add(guard);
                }
        }
        check(patrolled.size()==8,"Both guards at each gate should take a night patrol");
        check(enemies.isEmpty()&&watch.notice(player,world)==null,"Raid triggered on the first night");
        world.dayNight.update(180-world.dayNight.phaseSeconds());
        for(int tick=0;tick<10*30;tick++)step(world,watch,player,villagers,enemies);
        check(watch.guards().stream().allMatch(VillageGuard::posted),"Patrol did not return to daytime posts");

        long raidNight=2+new Random(seed).nextInt(3);
        world.dayNight.update((2*(raidNight-2)+1)*180-world.dayNight.phaseSeconds()+33);
        Palisade.Gate gate=world.palisade.gates().get(gateIndex);
        Set<VillageRaider> wave=new HashSet<>();
        boolean alarm=false,breached=false,crossed=false;
        for(int tick=0;tick<50*30;tick++){
            step(world,watch,player,villagers,enemies);
            alarm|=watch.notice(player,world)!=null;
            breached|=gate.open();
            for(Enemy enemy:enemies)if(enemy instanceof VillageRaider raider){
                wave.add(raider);
                crossed|=world.inVillage(raider.x,raider.y)&&raider.insideGate();
            }
        }
        check(alarm&&wave.size()==3,"Missing raid warning or incomplete wave at "+gate.side);
        check(breached&&crossed,"Raid never breached "+gate.side);
        check(wave.stream().noneMatch(Enemy::alive)&&enemies.isEmpty(),"Guards did not defeat the wave at "+gate.side);
        check(!gate.open(),"Guards did not secure "+gate.side);
        world.dayNight.update(360-world.dayNight.phaseSeconds()+34);
        for(int tick=0;tick<65*30;tick++)step(world,watch,player,villagers,enemies);
        check(enemies.isEmpty()&&watch.notice(player,world)==null,"Raid repeated on consecutive nights");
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
