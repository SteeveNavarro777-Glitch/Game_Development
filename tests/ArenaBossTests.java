/* FILE PURPOSE: REGRESSION TEST | Authored boss sprites, three assigned encounters, telegraphed combat, defenses and one-time progression.
 * Course examples: polymorphic arrays, state transitions and cached rendering; docs/CODE_GUIDE.md.
 */
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.imageio.ImageIO;

/** Exercises real boss updates and GamePanel events rather than replacing attack or reward logic. */
public final class ArenaBossTests {
    private static final double DT=1.0/60;
    private static int checks;
    private static World world;
    private static final KeyHandler.Input NONE=new KeyHandler.Input(false,false,false,false,false,false,0);
    // [BLOCK: TEST UTILITY] ArenaBossTests.ArenaBossTests - Prevent construction of this focused regression suite.
    private ArenaBossTests(){}
    // [BLOCK: TEST ENTRY] ArenaBossTests.main - Load the current runtime sprites and run the boss suite independently.
    public static void main(String[] args)throws Exception{Assets.load();System.out.println("Arena boss checks passed: "+run());}
    // [BLOCK: REGRESSION SUITE] ArenaBossTests.run - Verify assets, encounter assignment, attacks, defenses, lifecycle and actual camera rendering.
    static int run()throws Exception{
        checks=0;world=new World(7);assets();population();territories();spear();tank();mage();fighter();summon();lifecycle();session();conversations();previews();Fx.clear();return checks;
    }
    // [BLOCK: CACHED AUTHORED ART] ArenaBossTests.assets - Check supplied character and effect sequences.
    private static void assets(){
        BossArt.Sheet[] characters={BossArt.Sheet.TANK,BossArt.Sheet.MAGE,BossArt.Sheet.FIGHTER,BossArt.Sheet.BURNING,BossArt.Sheet.KNIGHT};
        for(BossArt.Sheet sheet:characters)for(BossArt.Anim animation:BossArt.Anim.values()){
            BossArt.Sequence pose=BossArt.sequence(sheet,animation);
            for(int i=0;i<pose.length();i++){
                BufferedImage frame=pose.frame(i);
                check(frame==pose.frame(i+pose.length()),"Boss frame lookup creates a new image");
                checkSprite(frame);
            }
        }
        for(BossArt.Sequence effect:List.of(BossArt.QUAKE,BossArt.SPIKES,BossArt.SLASH)){
            for(int i=0;i<effect.length();i++)checkSprite(effect.frame(i));
        }
        for(int i=0;i<4;i++)checkSprite(BossArt.boulderFrame(i));
    }
    private static void checkSprite(BufferedImage frame){
        check(frame.getWidth()==BossArt.WIDTH&&frame.getHeight()==BossArt.HEIGHT&&frame.getColorModel().hasAlpha(),"Boss canvas/alpha is invalid");
        int opaque=0,transparent=0;
        for(int y=0;y<frame.getHeight();y++)for(int x=0;x<frame.getWidth();x++)if((frame.getRGB(x,y)>>>24)>64)opaque++;else transparent++;
        check(opaque>25&&transparent>1000,"Packed pose is blank or has an opaque scene background");
    }
    // [BLOCK: POLYMORPHIC POPULATION] ArenaBossTests.population - Verify exact Tank/Mage/Fighter mapping and outdoor, collision-free placement.
    private static void population(){
        List<Enemy> enemies=new ArrayList<>();ForestEncounters population=new ForestEncounters(world,7);population.populate(enemies);
        check(enemies.size()==population.initialPopulation(),"The initial population omits wildlife or bosses");
        check(enemies.stream().filter(e->e instanceof ArenaBoss).count()==3,"Missing or duplicate arena boss");
        Class<?>[] expected={TankBoss.class,MageBoss.class,FighterBoss.class};String[] keys={"tank","mage","fighter"};
        for(int id=1;id<=3;id++){
            final int arenaId=id;ArenaBoss boss=(ArenaBoss)enemies.stream().filter(e->e instanceof ArenaBoss b&&b.arenaId()==arenaId).findFirst().orElseThrow();
            ForestRegion.Arena arena=world.forest.arenas().get(id-1);
            check(expected[id-1].isInstance(boss)&&boss.questId().equals(keys[id-1]),"Wrong villain in clearing "+id);
            check(boss.x==(arena.c()+.5)*World.T&&boss.y==(arena.r()+.5)*World.T,"Boss does not start at its clearing center");
            check(world.forest.contains(boss.x,boss.y)&&!world.blocked(boss.feetBox()),"Boss spawn is indoors or embedded in scenery");
            check(boss.spawnGroup==-2,"Boss is classified as a shrine guard or ambient respawn slot");
            Player far=new Player(World.SPAWN_X,World.SPAWN_Y);boss.update(2,far,world,null);
            check(!boss.engaged()&&boss.state()==ArenaBoss.State.DORMANT,"A distant boss attacks while Agyu is inside the village");
        }
    }
    @SuppressWarnings("unchecked")
    private static void territories()throws Exception{
        GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);
        World map=(World)get(panel,"world");
        ForestEncounters director=(ForestEncounters)get(panel,"forestEncounters");
        List<Enemy> enemies=(List<Enemy>)get(panel,"enemies");
        Player player=(Player)get(panel,"player");player.invincible=1000;
        QuestLog quests=(QuestLog)get(panel,"quests");
        check(enemies.stream().noneMatch(BossMinion.class::isInstance),"Roads contain standing minions");
        minionAttacks(map);
        BufferedImage gallery=new BufferedImage(1440,720,BufferedImage.TYPE_INT_RGB);
        Graphics2D out=gallery.createGraphics();
        try{
            for(TerritoryEncounter territory:director.territories()){
                int index=territory.arena.id()-1;
                final int clearing=index+1;
                ArenaBoss original=(ArenaBoss)enemies.stream().filter(e->e instanceof ArenaBoss boss&&boss.arenaId()==clearing).findFirst().orElseThrow();
                player.x=player.px=original.x+54;player.y=player.py=original.y;
                Fx.clear();panel.update(DT);
                dismissDialogue(panel);panel.update(DT);
                check(original.engaged()&&!original.hasAlly(),"The boss needs a road kill or starts with a minion");
                set(panel,"camX",original.x-240);set(panel,"camY",original.y-155);
                set(panel,"prevCamX",original.x-240);set(panel,"prevCamY",original.y-155);
                set(panel,"alpha",1);
                dialogueFrame(panel,out,index,0);
                original.damage(original.maxHealth()/2,original.x-60,original.y);
                Fx.clear();panel.update(DT);dismissDialogue(panel);
                for(int tick=0;tick<160&&original.state()!=ArenaBoss.State.SUMMON;tick++){Fx.clear();panel.update(DT);}
                check(original.state()==ArenaBoss.State.SUMMON&&!original.hasAlly(),"Half-health summon has no warning");
                for(int tick=0;tick<25;tick++){Fx.clear();panel.update(DT);}
                check(original.state()==ArenaBoss.State.SUMMON&&!original.hasAlly(),"Minion spawned before the warning closed");
                BossMinion minion=waitForMinion(panel,enemies);
                check(minion.kind==BossMinion.forBoss(original.identity,0)&&original.inside(minion.x,minion.y,.96)
                        &&!map.blocked(minion.feetBox()),"Wrong minion or unsafe summoning point");
                checkMinionSprite(BossMinionArt.sprite(minion.kind));
                for(int tick=0;tick<45;tick++){Fx.clear();panel.update(DT);}
                check(enemies.stream().filter(e->e instanceof BossMinion||e instanceof SpectralKnight).count()==1,"Boss exceeded its ally limit");
                dialogueFrame(panel,out,index,1);
                if(index==1){
                    minion.update(15,player,map,null);Fx.clear();panel.update(DT);
                    check(!original.hasAlly()&&!enemies.contains(minion),"Minion stayed past its lifetime");
                }
                original.damage(1000,player.x,player.y);Fx.clear();panel.update(DT);
                check(!enemies.contains(minion),"A minion remained after its boss fell");
                dismissDialogue(panel);panel.update(DT);
                check(quests.done(original.questId()),"The first defeat failed to complete the main objective");
                if(index==2){
                    check(get(panel,"mode")==GamePanel.Mode.VICTORY,"Victory disappeared with rematches enabled");
                    tap(panel,KeyEvent.VK_ENTER);
                    check(get(panel,"mode")==GamePanel.Mode.PLAYING&&quests.done("forest"),"Victory cannot continue into rematches");
                }
                int reward=player.inventory().count(Inventory.Item.HEALTH_POTION);
                for(int tick=0;tick<85;tick++){Fx.clear();panel.update(DT);}
                check(!enemies.contains(original)&&territory.shrinePrompt(player)!=null,"A defeated boss did not leave a recallable shrine");
                tap(panel,KeyEvent.VK_E);
                ArenaBoss recalled=(ArenaBoss)enemies.stream().filter(e->e instanceof ArenaBoss boss&&boss.arenaId()==clearing).findFirst().orElseThrow();
                check(recalled!=original&&recalled.alive()&&recalled.x==territory.arena.x()&&recalled.y==territory.arena.y(),"Shrine failed to spawn a fresh boss at its center");
                tap(panel,KeyEvent.VK_E);
                check(enemies.stream().filter(e->e instanceof ArenaBoss boss&&boss.arenaId()==clearing).count()==1,"Shrine duplicated a living boss");
                if(index==0){
                    recalled.damage(recalled.maxHealth()/2,recalled.x-60,recalled.y);
                    BossMinion next=waitForMinion(panel,enemies);
                    check(next.kind==BossMinion.Kind.BULWARK&&!next.claimDefeat(),"Rematch did not rotate the minion or made it rewardable");
                    player.x=player.px=World.SPAWN_X;player.y=player.py=World.SPAWN_Y;
                    Fx.clear();panel.update(DT);
                    check(!enemies.contains(next),"Minion followed Agyu outside the arena");
                }
                recalled.damage(1000,player.x,player.y);Fx.clear();panel.update(DT);
                check(player.inventory().count(Inventory.Item.HEALTH_POTION)==reward,"A rematch repeated the first-clear reward");
            }
        }finally{out.dispose();}
        check(ImageIO.write(gallery,"png",new File("build/preview-boss-minions.png")),"Minion preview export failed");
    }
    private static BossMinion waitForMinion(GamePanel panel,List<Enemy> enemies){
        for(int tick=0;tick<180;tick++){
            for(Enemy enemy:enemies)if(enemy instanceof BossMinion minion&&minion.alive())return minion;
            Fx.clear();panel.update(DT);
        }
        throw new AssertionError("The half-health minion was never summoned");
    }
    private static void minionAttacks(World world){
        ArenaBoss[] owners={new TankBoss(world.forest.arenas().get(0)),
                new MageBoss(world.forest.arenas().get(1)),new FighterBoss(world.forest.arenas().get(2))};
        for(BossMinion.Kind kind:BossMinion.Kind.values()){
            ArenaBoss owner=owners[kind.ordinal()/3];
            Player target=new Player(owner.x+38,owner.y);
            owner.update(DT,target,world,null);
            BossMinion minion=new BossMinion(owner,kind,owner.x,owner.y);
            int fullHealth=target.health();
            for(int i=0;i<40;i++)minion.update(DT,target,world,null);
            check(target.health()==fullHealth,"A minion attacked during its arrival");
            for(int i=0;i<140&&target.health()==fullHealth;i++)minion.update(DT,target,world,null);
            check(target.health()<fullHealth,"Minion cannot land its attack for "+kind);
            Fx.clear();
        }
    }
    private static void checkMinionSprite(BufferedImage image){
        int pixels=0;
        for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)if((image.getRGB(x,y)>>>24)>112)pixels++;
        check(pixels>1000&&pixels<image.getWidth()*image.getHeight()/2,"Minion atlas pose has unusable masking");
    }
    // [BLOCK: REAL WEAPON INTEGRATION] ArenaBossTests.spear - Drive mouse attacks through Player and the swept spear against every villain hurt box.
    private static void spear(){
        ArenaBoss[] bosses={new TankBoss(world.forest.arenas().get(0)),new MageBoss(world.forest.arenas().get(1)),new FighterBoss(world.forest.arenas().get(2))};
        java.awt.Canvas source=new java.awt.Canvas();
        for(ArenaBoss boss:bosses){
            Player player=new Player(boss.x-42,boss.y);player.dir=Player.Dir.RIGHT;KeyHandler keys=new KeyHandler();
            keys.mousePressed(new java.awt.event.MouseEvent(source,java.awt.event.MouseEvent.MOUSE_PRESSED,0,0,0,0,1,false,java.awt.event.MouseEvent.BUTTON1));
            int health=boss.health();for(int i=0;i<50;i++){player.savePrev();player.update(DT,keys.poll(),world,List.of(boss));Fx.clear();}
            check(boss.health()<health&&boss.alive(),"Left mouse spear does not damage "+boss.questId());
            check(player.comboStep()>0||player.state!=Player.State.ATTACK,"Boss spear hit leaves an invalid combo state");
        }
    }
    // [BLOCK: TANK COUNTERPLAY] ArenaBossTests.tank - Exercise a warned cleave, frontal shield/dash protection and a jumpable radial slam.
    private static void tank(){
        TankBoss boss=new TankBoss(world.forest.arenas().get(0));Player victim=near(boss,60);
        until(boss,victim,b->b.state()==ArenaBoss.State.WINDUP,300);int hp=victim.health();
        ticks(boss,victim,20);check(victim.health()==hp&&boss.state()==ArenaBoss.State.WINDUP,"Tank damages during its warning");
        until(boss,victim,b->victim.health()<hp,180);check(victim.health()==hp-2,"Tank cleave has no actual heavy impact");
        boss=new TankBoss(world.forest.arenas().get(0));Player guard=near(boss,60);guard.state=Player.State.GUARD;guard.dir=Player.Dir.LEFT;
        until(boss,guard,b->b.state()==ArenaBoss.State.RECOVER,300);check(guard.health()==guard.maxHealth(),"Frontal shield does not stop a tank cleave");
        until(boss,guard,b->b.attackNumber()==2&&b.state()==ArenaBoss.State.WINDUP,300);
        until(boss,guard,b->b.state()==ArenaBoss.State.STRIKE,180);
        guard.state=Player.State.IDLE;guard.update(DT,new KeyHandler.Input(false,false,false,false,false,false,KeyHandler.JUMP),world,List.of());
        check(guard.airborne(),"Slam counterplay fixture did not perform a real jump");
        until(boss,guard,b->b.state()==ArenaBoss.State.RECOVER,120);check(guard.health()==guard.maxHealth(),"Ground slam damages an airborne player");
        boss=new TankBoss(world.forest.arenas().get(0));Player dash=near(boss,60);
        until(boss,dash,b->b.state()==ArenaBoss.State.STRIKE,300);dash.state=Player.State.DASH;
        until(boss,dash,b->b.state()==ArenaBoss.State.RECOVER,120);check(dash.health()==dash.maxHealth(),"Tank attacks bypass dash defense");
        boss=new TankBoss(world.forest.arenas().get(0));Player safe=near(boss,80);safe.invincible=1000;
        step(boss,safe);
        int start=boss.health();boss.damage(4,boss.x+30,boss.y);check(boss.health()==start-2,"Tank shield does not absorb frontal damage");
        boss.damage(4,boss.x-30,boss.y);check(boss.health()==start-6,"Tank shield absorbs rear damage");
        until(boss,safe,b->b.attackNumber()==3&&b.state()==ArenaBoss.State.STRIKE&&b.hazardCount()>0,1200);
        check(boss.hazardCount()>=2,"Tank fissure did not place staggered spike targets");
        until(boss,safe,b->b.attackNumber()==4&&b.state()==ArenaBoss.State.STRIKE&&b.hazardCount()>0,600);
        check(boss.hazardCount()>=2,"Tank rockfall did not place boulder targets");
    }
    // [BLOCK: MAGE HAZARDS] ArenaBossTests.mage - Verify delayed real projectiles, solid-terrain blocking, bounded hazards and disengagement cleanup.
    private static void mage(){
        MageBoss boss=new MageBoss(world.forest.arenas().get(1));Player victim=near(boss,170);
        until(boss,victim,b->b.state()==ArenaBoss.State.WINDUP,300);ticks(boss,victim,25);
        check(victim.health()==victim.maxHealth()&&boss.hazardCount()==0,"Mage fires without its cast warning");
        until(boss,victim,b->b.hazardCount()>0,180);check(boss.hazardCount()<=18,"Mage exceeded its hazard cap");
        until(boss,victim,b->victim.health()<victim.maxHealth(),240);check(victim.health()==victim.maxHealth()-1,"Mage projectiles do not damage the target");
        boss=new MageBoss(world.forest.arenas().get(1));Player protectedPlayer=near(boss,170);
        int column=World.col(boss.x+70),center=World.row(boss.y);int[] saved=new int[5];
        try{
            for(int i=-2;i<=2;i++){saved[i+2]=world.tile[center+i][column];world.tile[center+i][column]=World.WALL;}
            until(boss,protectedPlayer,b->b.hazardCount()>0,300);ticks(boss,protectedPlayer,130);
            check(protectedPlayer.health()==protectedPlayer.maxHealth(),"Mage bolts pass through solid terrain");
        }finally{for(int i=-2;i<=2;i++)world.tile[center+i][column]=saved[i+2];}
        boss=new MageBoss(world.forest.arenas().get(1));Player safe=near(boss,170);safe.invincible=1000;
        for(int i=0;i<1800;i++){step(boss,safe);if(i%60==0)check(boss.hazardCount()<=18,"Spell population grows without a bound");}
        boss.damage(3,boss.x-20,boss.y);int hp=boss.health();safe.x=World.SPAWN_X;safe.y=World.SPAWN_Y;step(boss,safe);
        check(!boss.engaged()&&boss.hazardCount()==0,"Leaving the mage arena preserves active spells");
        ticks(boss,safe,240);check(boss.health()==hp&&boss.state()==ArenaBoss.State.DORMANT,"Disengaging duplicates health or fails to settle the boss");
    }
    // [BLOCK: FIGHTER SWEPT COLLISION] ArenaBossTests.fighter - Verify fast sword damage and a locked flame charge stopped by a thin wall.
    private static void fighter(){
        FighterBoss boss=new FighterBoss(world.forest.arenas().get(2));Player victim=near(boss,60);
        until(boss,victim,b->b.state()==ArenaBoss.State.WINDUP,300);ticks(boss,victim,15);
        check(victim.health()==victim.maxHealth(),"Fighter cuts before its sword warning");
        until(boss,victim,b->victim.health()<victim.maxHealth(),180);check(victim.health()==victim.maxHealth()-1,"Fighter sword combo has no real hit");
        boss=new FighterBoss(world.forest.arenas().get(2));Player guard=near(boss,60);guard.state=Player.State.GUARD;guard.dir=Player.Dir.LEFT;
        until(boss,guard,b->b.attackNumber()==2&&b.state()==ArenaBoss.State.WINDUP,500);
        int column=World.col(boss.x+70),row=World.row(boss.y-4),saved=world.tile[row][column];
        try{
            world.tile[row][column]=World.WALL;
            until(boss,guard,b->b.state()==ArenaBoss.State.RECOVER,180);
            check(!world.blocked(boss.feetBox())&&boss.feetBox().getMaxX()<=column*World.T+.001,"Fighter charge tunnels through a thin wall");
        }finally{world.tile[row][column]=saved;}
        Player far=new Player(World.SPAWN_X,World.SPAWN_Y);ticks(boss,far,240);
        ForestRegion.Arena arena=world.forest.arenas().get(2);
        check(!boss.engaged()&&Math.hypot(boss.x-(arena.c()+.5)*World.T,boss.y-(arena.r()+.5)*World.T)<2,"Fighter escapes its clearing or fails to return home");
        boss=new FighterBoss(arena);Player safe=near(boss,100);safe.invincible=1000;
        long normal=bodyHash(boss);boss.damage(boss.maxHealth()/2,boss.x-30,boss.y);
        check(boss.burning()&&bodyHash(boss)!=normal,"Fighter did not switch to its burning sprite");
        until(boss,safe,b->b.attackNumber()==2&&b.state()==ArenaBoss.State.STRIKE&&b.hazardCount()>0,850);
        check(boss.hazardCount()>=1,"Burning charge did not leave a ground hazard");
        until(boss,safe,b->b.attackNumber()==3&&b.state()==ArenaBoss.State.STRIKE&&b.hazardCount()>=5,550);
    }
    @SuppressWarnings("unchecked")
    private static void summon()throws Exception{
        GamePanel panel=new GamePanel();TitleMenuTests.startGame(panel);
        List<Enemy> enemies=(List<Enemy>)get(panel,"enemies");
        MageBoss boss=(MageBoss)enemies.stream().filter(MageBoss.class::isInstance).findFirst().orElseThrow();
        Player player=(Player)get(panel,"player");player.x=player.px=boss.x+140;player.y=player.py=boss.y;player.invincible=1000;
        panel.update(DT);dismissDialogue(panel);
        SpectralKnight first=waitForKnight(panel,enemies);
        for(int i=0;i<90;i++){Fx.clear();panel.update(DT);}
        check(first.alive()&&first.x>boss.x+56,"Spectral knight did not pursue the player after arriving");
        first.damage(100,player.x,player.y);
        check(!first.alive()&&!first.claimDefeat(),"Spectral knight cannot be defeated cleanly without a reward");
        for(int i=0;i<55;i++){Fx.clear();panel.update(DT);}
        check(!enemies.contains(first),"Spectral knight did not finish its defeat animation and leave");
        SpectralKnight second=waitForKnight(panel,enemies);
        check(second!=first,"Mage did not create a fresh summon");
        player.x=World.SPAWN_X;player.y=World.SPAWN_Y;Fx.clear();panel.update(DT);
        check(!boss.engaged()&&enemies.stream().noneMatch(SpectralKnight.class::isInstance),"Spectral knight persisted outside the encounter");
    }
    private static SpectralKnight waitForKnight(GamePanel panel,List<Enemy> enemies){
        for(int i=0;i<1300;i++){
            for(Enemy enemy:enemies)if(enemy instanceof SpectralKnight knight&&knight.alive())return knight;
            Fx.clear();panel.update(DT);
        }
        throw new AssertionError("Mage did not summon a spectral knight through the game update loop");
    }
    // [BLOCK: DEATH / READ-ONLY RENDER] ArenaBossTests.lifecycle - Verify exact-once claims, complete death timing, and graphics/cache state preservation.
    private static void lifecycle(){
        ArenaBoss[] bosses={new TankBoss(world.forest.arenas().get(0)),new MageBoss(world.forest.arenas().get(1)),new FighterBoss(world.forest.arenas().get(2))};
        for(ArenaBoss boss:bosses){
            Player player=near(boss,60);until(boss,player,b->b.state()==ArenaBoss.State.WINDUP,300);
            double phase=boss.phaseTime();long before=bodyHash(boss);check(bodyHash(boss)==before&&boss.phaseTime()==phase,"Drawing advances a boss attack");
            boss.damage(10000,boss.x-10,boss.y);check(!boss.alive()&&boss.state()==ArenaBoss.State.DEAD&&!boss.removable()&&boss.hazardCount()==0,"Boss death interrupts incorrectly");
            check(boss.claimDefeat()&&!boss.claimDefeat(),"Boss defeat reward can be claimed twice");
            boss.update(.5,player,world,null);check(!boss.removable(),"Boss death disappears before its authored poses finish");
            boss.update(1,player,world,null);check(boss.removable()&&boss.health()==0,"Boss death never completes");
            boss.damage(Integer.MAX_VALUE,0,0);check(boss.health()==0,"Boss corpse health underflows");
        }
    }
    // [BLOCK: SESSION PROGRESSION] ArenaBossTests.session - Exercise paused attacks, one-time boss rewards, live map state and fresh-session reset.
    @SuppressWarnings("unchecked")
    private static void session()throws Exception{
        GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);
        List<Enemy> enemies=(List<Enemy>)get(panel,"enemies");Player player=(Player)get(panel,"player");QuestLog quests=(QuestLog)get(panel,"quests");
        ArenaBoss boss=(ArenaBoss)enemies.stream().filter(e->e instanceof TankBoss).findFirst().orElseThrow();
        player.x=player.px=boss.x+70;player.y=player.py=boss.y;player.invincible=1000;panel.update(DT);
        dismissDialogue(panel);panel.update(DT);
        double phase=boss.phaseTime();tap(panel,KeyEvent.VK_M);panel.update(2);check(boss.phaseTime()==phase,"Map advances boss attacks");tap(panel,KeyEvent.VK_M);
        tap(panel,KeyEvent.VK_ESCAPE);phase=boss.phaseTime();panel.update(2);check(boss.phaseTime()==phase,"Pause advances boss attacks");tap(panel,KeyEvent.VK_ENTER);
        VillageMap map=new VillageMap((World)get(panel,"world"));Object cache=get(map,"terrain");long before=mapHash(map,player,quests);
        int healthPotions=player.inventory().count(Inventory.Item.HEALTH_POTION);boss.damage(10000,boss.x-20,boss.y);Fx.clear();panel.update(DT);
        check(quests.done("tank")&&player.inventory().count(Inventory.Item.HEALTH_POTION)==healthPotions+2,"Tank defeat event did not record its quest and health potion reward");
        check(before!=mapHash(map,player,quests)&&cache==get(map,"terrain"),"Boss map marker is stale or rebuilds static terrain");
        dismissDialogue(panel);
        healthPotions=player.inventory().count(Inventory.Item.HEALTH_POTION);boss.damage(10000,boss.x,boss.y);Fx.clear();panel.update(DT);
        check(player.inventory().count(Inventory.Item.HEALTH_POTION)==healthPotions,"Repeated boss defeat duplicated its reward");
        List<Enemy> ordinary=enemies.stream().filter(e->e instanceof WildBoar&&e.alive()).limit(2).toList();
        for(int i=0;i<ordinary.size();i++){
            ordinary.get(i).damage(10000,0,0);Fx.clear();panel.update(DT);
            check(player.inventory().count(Inventory.Item.HEALTH_POTION)==healthPotions+(i==0?0:1),"Boss defeat changes the two-ordinary-enemy health potion reward cadence");
        }
        player.damage(10000,0,0);player.invincible=0;player.damage(10000,0,0);Fx.clear();panel.update(DT);tap(panel,KeyEvent.VK_R);
        enemies=(List<Enemy>)get(panel,"enemies");quests=(QuestLog)get(panel,"quests");
        check(enemies.stream().filter(e->e instanceof ArenaBoss&&e.alive()).count()==3&&!quests.done("tank"),"Restart retains defeated boss state");
    }
    @SuppressWarnings("unchecked")
    private static void conversations()throws Exception{
        GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);
        List<Enemy> enemies=(List<Enemy>)get(panel,"enemies");
        Player player=(Player)get(panel,"player");
        QuestLog quests=(QuestLog)get(panel,"quests");
        BossDialogue dialogue=(BossDialogue)get(panel,"bossDialogue");
        BufferedImage gallery=new BufferedImage(1440,1080,BufferedImage.TYPE_INT_RGB);
        Graphics2D out=gallery.createGraphics();
        try{
            for(int i=0;i<3;i++){
                final int clearing=i+1;
                ArenaBoss boss=(ArenaBoss)enemies.stream().filter(e->e instanceof ArenaBoss b&&b.arenaId()==clearing).findFirst().orElseThrow();
                String name=List.of("BUGTA","BAYLAN","BAGANI").get(i);
                check(boss.bossName().equals(name),"Wrong boss display name in clearing "+clearing);
                player.x=player.px=boss.x+79;player.y=player.py=boss.y;player.invincible=1000;
                set(panel,"camX",boss.x-200);set(panel,"camY",boss.y-150);
                Fx.clear();panel.update(DT);
                check(dialogue.current()!=null&&dialogue.current().boss()==boss&&dialogue.current().moment()==BossDialogue.Moment.BEFORE
                        &&!boss.engaged()&&!dialogue.line().agyu(),"Opening conversation must start before combat");
                double time=(double)get(panel,"time");
                panel.update(.3);
                check((double)get(panel,"time")==time&&!boss.engaged(),"Opening conversation advances combat");
                dialogueFrame(panel,out,i,0);
                tap(panel,KeyEvent.VK_E);
                check(dialogue.line().agyu(),"Agyu has no reply to "+name);
                panel.dispatchEvent(new java.awt.event.MouseEvent(panel,java.awt.event.MouseEvent.MOUSE_PRESSED,
                        0,0,340*GamePanel.SCALE,324*GamePanel.SCALE,1,false,java.awt.event.MouseEvent.BUTTON1));
                panel.update(DT);
                check(!dialogue.open(),"Dialogue button did not close the opening scene");
                panel.update(DT);check(boss.engaged(),"Fight did not start after dialogue");
                double phaseTime=boss.phaseTime();
                boss.damage(boss.health()-boss.maxHealth()/2,boss.x-40,boss.y);
                Fx.clear();panel.update(DT);
                check(dialogue.current()!=null&&dialogue.current().moment()==BossDialogue.Moment.HALFWAY
                        &&boss.health()==boss.maxHealth()/2,"Missing halfway conversation for "+name);
                panel.update(.3);check(boss.phaseTime()==phaseTime,"Half-health conversation advances the fight");
                dialogueFrame(panel,out,i,1);
                dismissDialogue(panel);
                panel.update(DT);check(!dialogue.open()&&boss.phaseTime()>phaseTime,"Fight did not resume after the halfway conversation");
                boss.damage(10000,boss.x-40,boss.y);
                Fx.clear();panel.update(DT);
                check(dialogue.current()!=null&&dialogue.current().moment()==BossDialogue.Moment.AFTER
                        &&quests.done(boss.questId())&&!quests.done("forest"),"Defeat dialogue was missed or overtaken by victory");
                check(quests.history().get(0).contains(name),"Journal retained the old boss name");
                dialogueFrame(panel,out,i,2);
                if(i==1){tap(panel,KeyEvent.VK_ENTER);check(dialogue.line().agyu(),"Agyu has no post-fight reply");}
                dismissDialogue(panel);
                panel.update(DT);
                check(!dialogue.open()&&(i<2||get(panel,"mode")==GamePanel.Mode.VICTORY),"Defeat dialogue repeated or blocked victory");
            }
        }finally{out.dispose();}
        check(ImageIO.write(gallery,"png",new File("build/preview-boss-dialogue.png")),"Boss dialogue preview export failed");
        tap(panel,KeyEvent.VK_R);
        check(!dialogue.open(),"Restart retained a dialogue");
        player=(Player)get(panel,"player");
        ArenaBoss fresh=(ArenaBoss)enemies.stream().filter(TankBoss.class::isInstance).findFirst().orElseThrow();
        player.x=player.px=fresh.x+79;player.y=player.py=fresh.y;
        Fx.clear();panel.update(DT);
        check(dialogue.current()!=null&&dialogue.current().boss()==fresh
                &&dialogue.current().moment()==BossDialogue.Moment.BEFORE,"Restart did not reset conversation milestones");
    }
    private static void dialogueFrame(GamePanel panel,Graphics2D gallery,int column,int row){
        BufferedImage image=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();try{panel.paint(g);}finally{g.dispose();}
        gallery.drawImage(image,column*480,row*360,480,360,null);
    }
    static void dismissDialogue(GamePanel panel)throws Exception{
        BossDialogue dialogue=(BossDialogue)get(panel,"bossDialogue");
        if(dialogue.open())tap(panel,KeyEvent.VK_ESCAPE);
    }
    // [BLOCK: ACTUAL CAMERA EVIDENCE] ArenaBossTests.previews - Render all three boss encounters through the real game camera and HUD.
    @SuppressWarnings("unchecked")
    private static void previews()throws Exception{
        BufferedImage gallery=new BufferedImage(1440,390,BufferedImage.TYPE_INT_RGB);Graphics2D out=gallery.createGraphics();
        try{
            out.setColor(new Color(0x23382A));out.fillRect(0,0,gallery.getWidth(),gallery.getHeight());
            for(int id=1;id<=3;id++){
                GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);
                List<Enemy> enemies=(List<Enemy>)get(panel,"enemies");final int arenaId=id;
                ArenaBoss boss=(ArenaBoss)enemies.stream().filter(e->e instanceof ArenaBoss b&&b.arenaId()==arenaId).findFirst().orElseThrow();
                Player player=(Player)get(panel,"player");player.x=player.px=boss.x+90;player.y=player.py=boss.y+45;player.invincible=1000;
                panel.update(DT);dismissDialogue(panel);
                for(int i=0;i<400&&boss.state()!=ArenaBoss.State.WINDUP;i++){Fx.clear();panel.update(DT);}
                check(boss.engaged()&&boss.state()==ArenaBoss.State.WINDUP,"Encounter preview never reaches its real warning phase");
                set(panel,"camX",boss.x-240);set(panel,"prevCamX",boss.x-240);set(panel,"camY",boss.y-205);set(panel,"prevCamY",boss.y-205);set(panel,"alpha",1);
                player.invincible=0;
                BufferedImage frame=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);Graphics2D g=frame.createGraphics();try{panel.paint(g);}finally{g.dispose();}
                check(ImageIO.write(frame,"png",new File("build/preview-boss-"+boss.questId()+".png")),"Boss camera export failed");
                out.setColor(new Color(0xF1C979));out.drawString(id+" / "+boss.bossName(),(id-1)*480+10,18);out.drawImage(frame,(id-1)*480,30,480,360,null);
            }
        }finally{out.dispose();}
        check(ImageIO.write(gallery,"png",new File("build/preview-boss-encounters.png")),"Boss encounter gallery export failed");
    }
    // [BLOCK: RENDER FINGERPRINT] ArenaBossTests.bodyHash - Render warnings/body while verifying the incoming graphics state is restored.
    private static long bodyHash(ArenaBoss boss){
        BufferedImage image=new BufferedImage(360,300,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();
        try{g.translate(2,3);g.setColor(Color.MAGENTA);g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,.6f));AffineTransform before=g.getTransform();
            boss.drawGround(g,(int)boss.x-180,(int)boss.y-150,1);
            boss.draw(g,(int)boss.x-180,(int)boss.y-150,1);
            check(g.getTransform().equals(before)&&g.getColor().equals(Color.MAGENTA)&&g.getComposite().equals(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,.6f)),"Boss drawing leaks graphics state");
        }finally{g.dispose();}return hash(image);
    }
    // [BLOCK: LIVE MAP FINGERPRINT] ArenaBossTests.mapHash - Compare changing boss markers without mutating the cached map layer.
    private static long mapHash(VillageMap map,Player player,QuestLog quests){BufferedImage image=new BufferedImage(320,240,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();try{map.draw(g,player,quests,0,0,320,240,1,true);}finally{g.dispose();}return hash(image);}
    // [BLOCK: PIXEL FINGERPRINT] ArenaBossTests.hash - Compare a whole rendered image without inflating assertion counts by pixel.
    private static long hash(BufferedImage image){long result=1;for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)result=result*31+image.getRGB(x,y);return result;}
    // [BLOCK: COMBAT FIXTURE] ArenaBossTests.near - Place a fresh player on dry central arena ground in front of a fresh boss.
    private static Player near(ArenaBoss boss,double distance){return new Player(boss.x+distance,boss.y);}
    // [BLOCK: SIMULATION FIXTURE] ArenaBossTests.step - Advance the actual boss state machine once while keeping transient effects isolated.
    private static void step(ArenaBoss boss,Player player){boss.savePrev();boss.update(DT,player,world,null);Fx.clear();}
    // [BLOCK: SIMULATION FIXTURE] ArenaBossTests.ticks - Run a fixed number of real boss updates.
    private static void ticks(ArenaBoss boss,Player player,int ticks){for(int i=0;i<ticks;i++)step(boss,player);}
    // [BLOCK: STATE WAIT] ArenaBossTests.until - Advance until a public boss/health condition holds or report a finite timeout.
    private static void until(ArenaBoss boss,Player player,Predicate<ArenaBoss> condition,int limit){for(int i=0;i<limit&&!condition.test(boss);i++)step(boss,player);check(condition.test(boss),"Boss condition timed out: "+boss.questId()+" "+boss.state()+" attack "+boss.attackNumber());}
    // [BLOCK: INPUT FIXTURE] ArenaBossTests.tap - Route one fresh key press through GamePanel's normal input path.
    private static void tap(GamePanel panel,int code){panel.keys.keyPressed(new KeyEvent(panel,KeyEvent.KEY_PRESSED,0,0,code,KeyEvent.CHAR_UNDEFINED));panel.update(DT);panel.keys.clear();}
    // [BLOCK: TEST REFLECTION] ArenaBossTests.get - Inspect private session state without changing the runtime API.
    private static Object get(Object object,String name)throws Exception{Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);}
    // [BLOCK: CAMERA FIXTURE] ArenaBossTests.set - Position the real interpolation camera for deterministic visual review.
    private static void set(Object object,String name,double value)throws Exception{Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.setDouble(object,value);}
    // [BLOCK: ASSERTION] ArenaBossTests.check - Count a meaningful regression property and explain any failure.
    private static void check(boolean condition,String message){checks++;if(!condition)throw new AssertionError(message);}
}
