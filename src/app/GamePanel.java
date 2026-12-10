/* FILE PURPOSE: SESSION | Fixed-step loop, session state, event queue, navigation and HUD.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.locks.LockSupport;
import javax.swing.JPanel;

/** Fixed-step simulation and interpolated rendering share one consistent lock. */
public final class GamePanel extends JPanel implements Runnable {
    private static final long serialVersionUID=1L;
    static final int VIEW_W=480,VIEW_H=360,SCALE=2,W=VIEW_W*SCALE,H=VIEW_H*SCALE,FPS=60;
    static final int HUD_VITAL_X=66,HUD_VITAL_WIDTH=112;
    enum Mode { TITLE, PLAYING, PAUSED, DEFEAT, VICTORY }
    private record GameEvent(Enemy enemy) {}
    private static final Color INK=new Color(0x171D25),GOLD=new Color(0xF1C979),
            CREAM=new Color(0xF8EBD3),MUTED=new Color(0xB8C9BB);
    private static final Font SMALL=new Font("Monospaced",Font.PLAIN,10),
            BOLD=new Font("Monospaced",Font.BOLD,11),TITLE=new Font("Serif",Font.BOLD,34);
    private final Object lock=new Object();
    final KeyHandler keys=new KeyHandler();
    private final BufferedImage buffer=new BufferedImage(VIEW_W,VIEW_H,BufferedImage.TYPE_INT_RGB);
    private final WorldLighting lighting=new WorldLighting(VIEW_W,VIEW_H);
    // [SECTION: OOP - POLYMORPHISM / DSA - ARRAY LIST] One list renders every Drawable subtype.
    private final List<Drawable> drawList=new ArrayList<>(128);
    // [SECTION: OOP - POLYMORPHISM] Forest wildlife and the three villains share the Enemy abstraction.
    private final List<Enemy> enemies=new ArrayList<>();
    private final List<Npc> npcs=new ArrayList<>();
    private VillageWatch villageWatch;
    // [SECTION: DSA - ARRAY LIST] Active coin bundles are updated and depth-sorted with actors.
    private final List<CoinDrop> coinDrops=new ArrayList<>();
    // [SECTION: DSA - FIFO EVENT QUEUE] Defer defeat rewards until actor traversal finishes.
    private final ArrayDeque<GameEvent> events=new ArrayDeque<>();
    private World world;
    private VillageMap villageMap;
    private ForestEncounters forestEncounters;
    private Player player;
    private QuestLog quests;
    private SideQuests sideQuests;
    private Mode mode=Mode.TITLE;
    private final GameMusic music;
    private final Soundscape soundscape=new Soundscape();
    private boolean hotbarDragSound;
    private double time,camX,camY,prevCamX,prevCamY,alpha,flowTimer,pathTimer;
    private int[][] flow;
    private int flowC=-1,flowR=-1,flowBuilds,pathBuilds,kills,ordinaryKills;
    private long flowVersion=-1;
    private List<Point> path=List.of();
    private boolean mapOpen,journalOpen,inventoryOpen,hint,debug;
    private final InventoryScreen inventoryScreen=new InventoryScreen();
    private final SmithShop smithShop=new SmithShop();
    private final VillageDialogue dialogue=new VillageDialogue();
    private final BossDialogue bossDialogue=new BossDialogue();
    private final PauseMenu pauseMenu=new PauseMenu();
    private final PortalTransition portalTransition=new PortalTransition();
    private BossDialogueScreen.Action bossDialogueClick;
    private final TitleMenu titleMenu;
    private final Path saveFile;
    private JourneySave.Snapshot savedJourney;
    private boolean liveContinue;
    private long forestSeed;
    // [SECTION: DSA - BOUNDED FIFO QUEUE] UI clicks are applied by the simulation thread while the world is paused.
    private final ArrayDeque<Point> inventoryClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> shopClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> dialogueClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> titleClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> pauseClicks=new ArrayDeque<>();
    private TitleMenu.Action pendingTitleAction=TitleMenu.Action.NONE;
    private double titleLoading;
    private boolean closingTitle;
    private int hotbarDrag=-1;
    private volatile boolean running;
    private Thread thread;
    private double updateMs,renderMs;
    private long frameWindow=System.nanoTime();
    private int frames,shownFps;

    // [BLOCK: FUNCTION] GamePanel.GamePanel - Initialize GamePanel state.
    GamePanel() throws java.io.IOException {
        this(null,null);
    }

    GamePanel(TitleAnimation menuAnimation) throws java.io.IOException {
        this(menuAnimation,JourneySave.defaultPath());
    }

    GamePanel(TitleAnimation menuAnimation,Path saveFile) throws IOException {
        this(menuAnimation,saveFile,new AudioSettings());
    }

    GamePanel(TitleAnimation menuAnimation,Path saveFile,AudioSettings audioSettings) throws IOException {
        this.saveFile=saveFile;
        titleMenu=new TitleMenu(menuAnimation,audioSettings);
        music=new GameMusic(audioSettings);
        setPreferredSize(new Dimension(W,H));
        setBackground(Color.BLACK);setFocusable(true);setFocusTraversalKeysEnabled(false);
        addKeyListener(keys);
        addMouseListener(new java.awt.event.MouseAdapter(){
            // [BLOCK: UI INPUT ROUTING] GamePanel.mousePressed - Select hotbar boxes without leaking UI clicks into combat.
            @Override public void mousePressed(java.awt.event.MouseEvent event){
                requestFocusInWindow();synchronized(lock){
                    if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&audioOptionsOpen()){
                        Point p=pointer(event);
                        if(titleMenu.options().beginDrag(p.x,p.y))return;
                    }
                    if(mode==Mode.TITLE){
                        if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&titleClicks.size()<16)titleClicks.addLast(pointer(event));
                        return;
                    }
                    if(mode==Mode.PAUSED){
                        if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&pauseClicks.size()<16)pauseClicks.addLast(pointer(event));
                        return;
                    }
                    if(bossDialogue.open()){
                        Point p=pointer(event);
                        if(mode==Mode.PLAYING&&event.getButton()==java.awt.event.MouseEvent.BUTTON1)
                            bossDialogueClick=BossDialogueScreen.actionAt(p.x,p.y);
                        return;
                    }
                    if(dialogue.open()){
                        if(mode==Mode.PLAYING&&event.getButton()==java.awt.event.MouseEvent.BUTTON1&&dialogueClicks.size()<8)
                            dialogueClicks.addLast(pointer(event));
                        return;
                    }
                    if(smithShop.isOpen()){
                        if(mode==Mode.PLAYING&&event.getButton()==java.awt.event.MouseEvent.BUTTON1&&shopClicks.size()<16)shopClicks.addLast(pointer(event));
                        return;
                    }
                    if(inventoryOpen){
                        if(mode==Mode.PLAYING&&event.getButton()==java.awt.event.MouseEvent.BUTTON1&&inventoryClicks.size()<32)inventoryClicks.addLast(pointer(event));
                        return;
                    }
                    int slot=pointerSlot(event);
                    if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&mode==Mode.PLAYING&&!mapOpen&&!journalOpen&&slot>=0){hotbarDrag=slot;hotbarDragSound=false;keys.selectSlot(slot);}
                    else keys.mousePressed(event);
                }
            }
            // [BLOCK: HOTBAR DRAG] GamePanel.mouseReleased - Swap dropped slots through deferred input, then release held combat buttons.
            @Override public void mouseReleased(java.awt.event.MouseEvent event){synchronized(lock){
                if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&audioOptionsOpen()){
                    titleMenu.options().dragTo(optionsPointerX(event));
                    titleMenu.options().endDrag();
                }
                if(smithShop.isOpen()){keys.mouseReleased(event);return;}
                if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&hotbarDrag>=0){
                    int slot=pointerSlot(event);if(mode==Mode.PLAYING&&!mapOpen&&!journalOpen&&!inventoryOpen&&slot>=0&&slot!=hotbarDrag)keys.swapSlots(hotbarDrag,slot);
                    hotbarDrag=-1;
                }
                keys.mouseReleased(event);
            }}
            @Override public void mouseExited(java.awt.event.MouseEvent event){
                synchronized(lock){
                    if(mode==Mode.TITLE)titleMenu.hover(-1,-1);
                    if(mode==Mode.PAUSED)pauseMenu.hover(-1,-1,titleMenu);
                    if(smithShop.isOpen())smithShop.hover(new Point(-1,-1));
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter(){
            @Override public void mouseDragged(java.awt.event.MouseEvent event){
                synchronized(lock){
                    if(audioOptionsOpen()&&titleMenu.options().dragTo(optionsPointerX(event)))return;
                    if(hotbarDrag>=0&&!hotbarDragSound&&pointerSlot(event)!=hotbarDrag){
                        hotbarDragSound=true;
                        GameSfx.play("hotbar_drag");
                    }
                }
            }
            @Override public void mouseMoved(java.awt.event.MouseEvent event){
                synchronized(lock){
                    Point p=pointer(event);
                    int cursor=mode==Mode.TITLE?titleMenu.hover(p.x,p.y):Cursor.DEFAULT_CURSOR;
                    if(mode==Mode.PAUSED&&pauseMenu.hover(p.x,p.y,titleMenu))cursor=Cursor.HAND_CURSOR;
                    if(mode==Mode.PLAYING&&smithShop.isOpen()&&smithShop.hover(p))cursor=Cursor.HAND_CURSOR;
                    if(mode==Mode.PLAYING&&dialogue.open()&&DialogueScreen.choiceAt(dialogue,p.x,p.y)!=null)
                        cursor=Cursor.HAND_CURSOR;
                    if(mode==Mode.PLAYING&&bossDialogue.open()&&BossDialogueScreen.actionAt(p.x,p.y)!=null)
                        cursor=Cursor.HAND_CURSOR;
                    if(getCursor().getType()!=cursor)setCursor(Cursor.getPredefinedCursor(cursor));
                }
            }
        });
        addMouseWheelListener(keys);
        addFocusListener(new FocusAdapter(){
            // [BLOCK: FUNCTION] GamePanel.focusLost - Handle focus lost for GamePanel.
            @Override public void focusLost(FocusEvent event){
                keys.clear();
                synchronized(lock){
                    titleMenu.options().endDrag();
                    hotbarDrag=-1;dialogueClicks.clear();bossDialogueClick=null;
                    if(mode==Mode.PLAYING)enterPause();
                }
            }
        });
        Assets.load();TankPortal.load();reset();
        try{savedJourney=JourneySave.read(saveFile);}
        catch(IOException|SecurityException error){titleMenu.saveNotice("Saved journey could not be read");}
        titleMenu.open(savedJourney!=null);
    }
    // [BLOCK: POINTER COORDINATES] GamePanel.pointer - Scale inventory clicks with the same viewport transform used for rendering.
    private java.awt.Rectangle viewport(){double scale=Math.min(getWidth()/(double)VIEW_W,getHeight()/(double)VIEW_H);int w=(int)(VIEW_W*scale),h=(int)(VIEW_H*scale);return new java.awt.Rectangle((getWidth()-w)/2,(getHeight()-h)/2,w,h);}
    private boolean audioOptionsOpen(){
        return mode==Mode.TITLE&&titleMenu.settingsOpen()||mode==Mode.PAUSED&&pauseMenu.optionsOpen();
    }
    private int optionsPointerX(java.awt.event.MouseEvent event){
        java.awt.Rectangle v=viewport();
        return v.width<=0?0:(event.getX()-v.x)*VIEW_W/v.width;
    }
    private Point pointer(java.awt.event.MouseEvent event){java.awt.Rectangle v=viewport();if(!v.contains(event.getPoint())||v.width==0||v.height==0)return new Point(-1,-1);return new Point((event.getX()-v.x)*VIEW_W/v.width,(event.getY()-v.y)*VIEW_H/v.height);}
    private int pointerSlot(java.awt.event.MouseEvent event){Point p=pointer(event);return p.x<0?-1:HotbarHud.slotAt(p.x,p.y,VIEW_W,VIEW_H);}
    // [BLOCK: SESSION: RESTART] GamePanel.reset - Create a fresh world, actors, inventory, quests and timing state.
    void reset(){
        reset(java.util.concurrent.ThreadLocalRandom.current().nextLong());
    }

    private void reset(long seed){
        synchronized(lock){
            portalTransition.clear();Fx.clear();keys.clear();hotbarDrag=-1;inventoryClicks.clear();shopClicks.clear();titleClicks.clear();smithShop.close();
            pauseClicks.clear();liveContinue=false;forestSeed=seed;
            dialogue.close();dialogueClicks.clear();bossDialogue.reset();bossDialogueClick=null;
            pendingTitleAction=TitleMenu.Action.NONE;titleLoading=0;closingTitle=false;
            world=new World(7);villageMap=new VillageMap(world);player=new Player(World.SPAWN_X,World.SPAWN_Y);
            quests=new QuestLog();sideQuests=new SideQuests(quests);
            enemies.clear();coinDrops.clear();events.clear();drawList.clear();
            npcs.clear();npcs.addAll(NpcPopulation.create(world));
            villageWatch=new VillageWatch(world,npcs,forestSeed);
            forestEncounters=new ForestEncounters(world,forestSeed);forestEncounters.populate(enemies);
            time=flowTimer=pathTimer=0;alpha=0;
            flow=null;flowVersion=-1;flowC=flowR=-1;flowBuilds=pathBuilds=kills=ordinaryKills=0;
            path=List.of();mapOpen=journalOpen=inventoryOpen=hint=debug=false;
            camX=prevCamX=targetX();camY=prevCamY=targetY();
            mode=Mode.TITLE;
        }
    }

    private JourneySave.Snapshot checkpoint(){
        int gates=0;
        List<Palisade.Gate> villageGates=world.palisade.gates();
        for(int i=0;i<villageGates.size();i++)if(villageGates.get(i).open())gates|=1<<i;
        int[] tasks=new int[SideQuests.TASKS.size()];
        for(SideQuests.Task task:SideQuests.TASKS)tasks[task.ordinal()]=sideQuests.savedProgress(task);
        return new JourneySave.Snapshot(player.checkpoint(),forestSeed,time,world.dayNight.elapsed(),gates,
                quests.completionMask(),quests.history(),tasks,bossDialogue.spokenMask(),kills,ordinaryKills,
                villageWatch.nextRaidNight(),forestEncounters.territories().stream().map(TerritoryEncounter::checkpoint).toList(),
                coinDrops.stream().filter(drop->!drop.collected()).map(CoinDrop::checkpoint).toList());
    }

    private void restoreJourney(JourneySave.Snapshot saved){
        reset(saved.forestSeed());
        time=saved.elapsed();
        world.dayNight.update(saved.worldClock());
        List<Palisade.Gate> gates=world.palisade.gates();
        for(int i=0;i<gates.size();i++)if((saved.gates()&(1<<i))!=0)world.toggleGate(gates.get(i));
        player.restore(saved.hero(),world);
        quests.restore(saved.quests(),saved.journal());
        for(SideQuests.Task task:SideQuests.TASKS)sideQuests.restore(task,saved.sideQuests()[task.ordinal()]);
        bossDialogue.restore(saved.spoken());kills=saved.kills();ordinaryKills=saved.ordinaryKills();
        List<TerritoryEncounter> territories=forestEncounters.territories();
        for(int i=0;i<territories.size();i++){
            TerritoryEncounter territory=territories.get(i);
            BossIdentity identity=BossIdentity.inClearing(territory.arena.id());
            territory.restore(saved.bosses().get(i),world,enemies,quests.done(identity.questId));
        }
        for(CoinDrop.Checkpoint drop:saved.drops())coinDrops.add(CoinDrop.restore(drop));
        for(Npc npc:npcs)npc.restoreSchedule(world);
        villageWatch.restoreRaidSchedule(saved.nextRaidNight());
        camX=prevCamX=targetX();camY=prevCamY=targetY();
    }
    // [BLOCK: FUNCTION] GamePanel.start - Handle start for GamePanel.
    synchronized void start(){
        if(running)return;
        titleMenu.startAudio();
        music.start();
        GameSfx.start();
        running=true;thread=new Thread(this,"agyu-game-loop");thread.setDaemon(true);thread.start();
    }
    // [BLOCK: FUNCTION] GamePanel.stop - Handle stop for GamePanel.
    synchronized void stop(){
        running=false;
        if(thread!=null)thread.interrupt();
        synchronized(lock){
            titleMenu.stopAudio();
            music.close();
            GameSfx.stop();
            ForestAudio.stop();
        }
    }
    // [BLOCK: TIMING: FIXED STEP] GamePanel.run - Advance simulation at 60 Hz and interpolate rendering.
    @Override public void run(){
        final double step=1.0/FPS;
        double accumulator=0;long previous=System.nanoTime(),nextPaint=previous;
        while(running){
            long now=System.nanoTime();accumulator+=Math.min(0.25,(now-previous)/1e9);previous=now;
            while(accumulator>=step&&running){
                synchronized(lock){
                    long begin=System.nanoTime();update(step);
                    updateMs=updateMs*0.9+(System.nanoTime()-begin)/1e6*0.1;
                }
                accumulator-=step;
            }
            synchronized(lock){alpha=accumulator/step;}
            long tick=System.nanoTime();
            if(tick>=nextPaint){repaint();nextPaint=tick+1_000_000_000L/120;}
            long untilUpdate=(long)((step-accumulator)*1e9);
            LockSupport.parkNanos(Math.max(100_000L,Math.min(untilUpdate,nextPaint-System.nanoTime())));
            if(Thread.interrupted()&&!running)break;
        }
    }
    // [BLOCK: FUNCTION] GamePanel.targetX - Handle target x for GamePanel.
    private double targetX(){
        int room=TankPortal.roomIndex(player.x,player.y);
        return room>=0?TankPortal.cameraX(room,player.x,VIEW_W):Math.max(0,Math.min(player.x-VIEW_W/2.0,world.cols*World.T-VIEW_W));
    }
    // [BLOCK: FUNCTION] GamePanel.targetY - Handle target y for GamePanel.
    private double targetY(){
        int room=TankPortal.roomIndex(player.x,player.y);
        return room>=0?TankPortal.cameraY(room,player.y,VIEW_H):
                Math.max(-64,Math.min(player.y-20-VIEW_H/2.0-world.mountain.lookAhead(player.x,player.y),world.rows*World.T-VIEW_H));
    }
    // [BLOCK: FUNCTION] GamePanel.freezeInterpolation - Handle freeze interpolation for GamePanel.
    private void freezeInterpolation(){
        player.savePrev();for(Enemy enemy:enemies)enemy.savePrev();for(Npc npc:npcs)npc.savePrev();for(CoinDrop coin:coinDrops)coin.savePrev();
        villageWatch.savePrev();
        prevCamX=camX;prevCamY=camY;
    }
    // [BLOCK: SIMULATION / DSA EVENT QUEUE] GamePanel.update - Apply input, update actors, enqueue defeats, then process rewards safely.
    void update(double dt){
        GameSfx.listener(player.x,player.y);
        updateWorld(dt);
        int room=mode==Mode.TITLE?-1:TankPortal.roomIndex(player.x,player.y);
        music.select(sceneMusic(room));
        boolean worldAudible=mode==Mode.PLAYING&&!portalTransition.active()&&!mapOpen&&!journalOpen
                &&!inventoryOpen&&!dialogue.open()&&!bossDialogue.open()&&!smithShop.isOpen();
        ForestAudio.updateWalking(player,enemies,worldAudible&&room<0);
        if(GameSfx.active()){
            double portalDistance=Double.POSITIVE_INFINITY;
            if(worldAudible&&room<0){
                for(int i=0;i<TankPortal.ROOMS.length;i++)portalDistance=Math.min(portalDistance,
                    Math.hypot(player.x-TankPortal.entranceX(i),player.y-TankPortal.entranceY(i)));
            }else if(worldAudible&&forestEncounters.territories().get(room).defeated()){
                portalDistance=Math.hypot(player.x-TankPortal.ROOMS[room].x(),player.y-TankPortal.exitY(room));
            }
            soundscape.update(dt,world,player,villageWatch.guards(),room,portalDistance,worldAudible);
        }
    }
    private GameMusic.Track sceneMusic(int room){
        if(mode==Mode.TITLE)return GameMusic.Track.MENU;
        if(!player.alive())return null;
        if(room>=0){
            if(forestEncounters.territories().get(room).defeated())return null;
            return switch(room){
                case 0->GameMusic.Track.BUGTA;
                case 1->GameMusic.Track.BAYLAN;
                case 2->GameMusic.Track.BAGANI;
                default->null;
            };
        }
        return world.dayNight.night()?GameMusic.Track.NIGHT:GameMusic.Track.DAY;
    }
    private void updateWorld(double dt){
        KeyHandler.Input input=keys.poll();
        if(input.pressed(KeyHandler.DEBUG))debug=!debug;
        if(mode==Mode.TITLE){updateTitle(input,dt);return;}
        if(mode==Mode.PAUSED){updatePause(input);return;}
        if(mode==Mode.PLAYING&&bossDialogue.open()){
            updateBossDialogue(input,dt);return;
        }
        if(mode==Mode.DEFEAT||mode==Mode.VICTORY){
            if(input.pressed(KeyHandler.RESTART)){reset();mode=Mode.PLAYING;}
            else if(mode==Mode.VICTORY&&input.pressed(KeyHandler.START)){
                mode=Mode.PLAYING;keys.clearOverlayActions();freezeInterpolation();
            }
            else {
                // Finish an interrupted jump under the defeat overlay and settle interpolation.
                player.savePrev();
                if(mode==Mode.DEFEAT&&player.airborne())player.update(dt,input,world,enemies);
            }
            return;
        }
        if(mode==Mode.PLAYING&&dialogue.open()){
            updateDialogue(input,dt);freezeInterpolation();return;
        }
        if(mode==Mode.PLAYING&&smithShop.isOpen()){
            if(input.pressed(KeyHandler.PAUSE)||input.pressed(KeyHandler.INTERACT)){closeShop();freezeInterpolation();return;}
            updateShop(input);freezeInterpolation();return;
        }
        if(mode==Mode.PLAYING&&inventoryOpen&&input.pressed(KeyHandler.PAUSE)){closeInventory();freezeInterpolation();return;}
        if(input.pressed(KeyHandler.PAUSE)){enterPause();return;}
        if(mode!=Mode.PLAYING)return;
        if(portalTransition.active()){
            TankPortal.Passage arrival=portalTransition.advance(dt);
            if(arrival!=null){
                player.arriveThroughPortal(arrival);
                GameSfx.play("portal_arrival");
                Fx.clear();
                camX=prevCamX=targetX();camY=prevCamY=targetY();
                flow=null;flowTimer=pathTimer=0;path=List.of();
            }
            if(!portalTransition.active())keys.clearOverlayActions();
            return;
        }
        if(input.pressed(KeyHandler.INVENTORY)){
            if(inventoryOpen)closeInventory();
            else {GameSfx.play("inventory_open");inventoryOpen=true;mapOpen=journalOpen=false;inventoryScreen.open(player);inventoryClicks.clear();keys.clearOverlayActions();hotbarDrag=-1;}
            freezeInterpolation();return;
        }
        if(input.pressed(KeyHandler.MAP)){mapOpen=!mapOpen;journalOpen=false;closeInventory();GameSfx.play(mapOpen?"map_open":"map_close");}
        if(input.pressed(KeyHandler.JOURNAL)){journalOpen=!journalOpen;mapOpen=false;closeInventory();GameSfx.play(journalOpen?"journal_open":"journal_close");}
        if(inventoryOpen){updateInventory(input);freezeInterpolation();return;}
        if(input.pressed(KeyHandler.HINT)){hint=!hint;pathTimer=0;GameSfx.play("route_toggle");}
        // Reading the map or journal pauses the world, including combat timers.
        if(mapOpen||journalOpen){freezeInterpolation();return;}
        player.savePrev();for(Enemy enemy:enemies)enemy.savePrev();for(Npc npc:npcs)npc.savePrev();for(CoinDrop coin:coinDrops)coin.savePrev();
        villageWatch.savePrev();
        prevCamX=camX;prevCamY=camY;
        if(Fx.hitStop>0){
            keys.defer(input,KeyHandler.ATTACK|KeyHandler.JUMP|KeyHandler.DASH|KeyHandler.INTERACT|KeyHandler.HEAL|KeyHandler.USE_ITEM);
            Fx.hitStop=Math.max(0,Fx.hitStop-dt);Fx.update(dt);return;
        }
        time+=dt;world.updateAmbient(dt);
        for(Enemy enemy:enemies)enemy.refreshNightPower(world);
        player.update(dt,input,world,enemies);
        TankPortal.Passage passage=TankPortal.passageAt(player,world,forestEncounters.territories());
        if(passage!=null){
            portalTransition.begin(passage);
            GameSfx.play("portal_entry");
            keys.clearOverlayActions();
            freezeInterpolation();
            return;
        }
        queueBossFightDialogue();
        if(bossDialogue.open()){
            beginBossDialogue();return;
        }
        for(Npc npc:npcs)npc.update(dt,world);
        villageWatch.update(dt,world,player,enemies);
        if(player.alive())sideQuests.checkWaterfall(player);
        updateNavigation(dt);
        // [SECTION: OOP - DYNAMIC DISPATCH] Each enemy subtype dispatches its movement and combat policy through Enemy.update.
        int actorsAtStart=enemies.size();
        for(int i=0;i<actorsAtStart;i++){
            Enemy enemy=enemies.get(i);
            enemy.update(dt,player,world,flow);
            if(enemy.claimDefeat())events.addLast(new GameEvent(enemy));
            if(enemy instanceof ArenaBoss boss){
                Enemy summon=boss.takeSummon();
                if(summon!=null){
                    enemies.add(summon);
                    GameSfx.nearby("minion_summon",summon.x,summon.y);
                }
            }
        }
        enemies.removeIf(enemy->{
            if(!enemy.removable())return false;
            if(enemy instanceof BossMinion)GameSfx.nearby("minion_disappear",enemy.x,enemy.y);
            return true;
        });
        processEvents();
        if(bossDialogue.open()){
            beginBossDialogue();return;
        }
        for(CoinDrop coin:coinDrops)coin.update(dt,player);
        coinDrops.removeIf(CoinDrop::collected);
        forestEncounters.update(dt,player,enemies);
        if(!player.alive()){mode=Mode.DEFEAT;GameSfx.play("defeat_screen");freezeInterpolation();}
        else if(!player.airborne()&&!player.dashing()&&quests.finish("forest")){mode=Mode.VICTORY;GameSfx.play("victory_screen");freezeInterpolation();}
        else if(input.pressed(KeyHandler.INTERACT)&&!player.airborne()&&!player.dashing())interact();
        Fx.update(dt);
        double follow=1-Math.exp(-6*dt);
        camX+=(targetX()-camX)*follow;camY+=(targetY()-camY)*follow;
    }

    private void enterPause(){
        GameSfx.clearWorld();
        GameSfx.play("pause");
        pauseMenu.open();pauseClicks.clear();hotbarDrag=-1;
        keys.clearOverlayActions();mode=Mode.PAUSED;freezeInterpolation();
    }

    private void updatePause(KeyHandler.Input input){
        PauseMenu.Action action=pauseMenu.update(input,titleMenu);
        while(action==PauseMenu.Action.NONE&&!pauseClicks.isEmpty()){
            Point click=pauseClicks.removeFirst();
            action=pauseMenu.click(click.x,click.y,titleMenu);
        }
        if(action==PauseMenu.Action.NONE)return;
        pauseClicks.clear();
        switch(action){
            case PLAY -> {mode=Mode.PLAYING;GameSfx.play("resume");keys.clearOverlayActions();freezeInterpolation();}
            case RESTART -> {reset();mode=Mode.PLAYING;}
            case SAVE_AND_QUIT -> {
                JourneySave.Snapshot snapshot=checkpoint();
                try{if(saveFile!=null)JourneySave.write(saveFile,snapshot);}
                catch(IOException|SecurityException error){pauseMenu.saveFailed();GameSfx.play("save_failure");return;}
                if(saveFile!=null)GameSfx.play("save_success");
                savedJourney=snapshot;liveContinue=true;
                closeInventory();closeShop();closeDialogue();mapOpen=journalOpen=false;titleClicks.clear();
                titleMenu.saveNotice(null);titleMenu.open(true);mode=Mode.TITLE;
            }
            default -> { }
        }
        java.awt.EventQueue.invokeLater(()->setCursor(Cursor.getDefaultCursor()));
    }
    private void queueBossFightDialogue(){
        for(Enemy enemy:enemies)if(enemy instanceof ArenaBoss boss&&boss.alive()&&boss.playerInRange(player)){
            bossDialogue.queue(boss,BossDialogue.Moment.BEFORE);
            if(boss.belowHalf())bossDialogue.queue(boss,BossDialogue.Moment.HALFWAY);
        }
    }

    private void beginBossDialogue(){
        bossDialogueClick=null;hotbarDrag=-1;keys.clearOverlayActions();freezeInterpolation();
    }

    private void updateBossDialogue(KeyHandler.Input input,double dt){
        BossDialogue.Scene scene=bossDialogue.current();
        ArenaBoss boss=scene.boss();
        if(scene.moment()==BossDialogue.Moment.AFTER&&!boss.removable()){
            boss.update(dt,player,world,null);
            Fx.hitStop=Math.max(0,Fx.hitStop-dt);
            Fx.update(dt);
        }
        double follow=1-Math.exp(-8*dt);
        double centerX=(player.x+boss.x)/2,centerY=(player.y+boss.y)/2;
        int room=TankPortal.roomIndex(player.x,player.y);
        if(room>=0){
            camX+=(TankPortal.cameraX(room,centerX,VIEW_W)-camX)*follow;
            camY+=(TankPortal.cameraY(room,centerY+50,VIEW_H)-camY)*follow;
        }else{
            camX+=(Math.max(0,Math.min(centerX-VIEW_W/2.0,world.cols*World.T-VIEW_W))-camX)*follow;
            camY+=(Math.max(-64,centerY-150)-camY)*follow;
        }
        freezeInterpolation();
        BossDialogueScreen.Action click=bossDialogueClick;bossDialogueClick=null;
        if(input.pressed(KeyHandler.PAUSE)||click==BossDialogueScreen.Action.SKIP)bossDialogue.skip();
        else if(input.pressed(KeyHandler.INTERACT|KeyHandler.START)||click==BossDialogueScreen.Action.ADVANCE){
            bossDialogue.advance();
            GameSfx.play("dialogue_advance");
        }
        else return;
        keys.clearOverlayActions();
        EventQueue.invokeLater(()->setCursor(Cursor.getDefaultCursor()));
    }

    // [BLOCK: TITLE TRANSACTION] Keep the world paused through a single mouse or keyboard loading transition.
    private void updateTitle(KeyHandler.Input input,double dt){
        if(closingTitle)return;
        TitleMenu.Action action=titleMenu.update(input,dt);
        if(pendingTitleAction!=TitleMenu.Action.NONE){
            titleClicks.clear();
            titleLoading-=dt;
            if(titleLoading>1e-9)return;
            if(pendingTitleAction==TitleMenu.Action.NEW_GAME&&titleMenu.canContinue())reset();
            if(pendingTitleAction==TitleMenu.Action.CONTINUE&&!liveContinue&&savedJourney!=null)restoreJourney(savedJourney);
            pendingTitleAction=TitleMenu.Action.NONE;
            keys.clearOverlayActions();mode=Mode.PLAYING;
            java.awt.EventQueue.invokeLater(()->setCursor(Cursor.getDefaultCursor()));
            return;
        }
        while(action==TitleMenu.Action.NONE&&!titleClicks.isEmpty()){
            Point click=titleClicks.removeFirst();
            action=titleMenu.click(click.x,click.y);
        }
        if(action==TitleMenu.Action.NEW_GAME||action==TitleMenu.Action.CONTINUE){
            pendingTitleAction=action;titleLoading=TitleMenu.LOADING_SECONDS;titleClicks.clear();titleMenu.beginLoading();
        }else if(action==TitleMenu.Action.EXIT){
            closingTitle=true;
            java.awt.EventQueue.invokeLater(()->{
                java.awt.Window window=javax.swing.SwingUtilities.getWindowAncestor(this);
                if(window!=null){stop();window.dispose();}
            });
        }
    }
    // [BLOCK: MODAL INPUT] GamePanel.closeInventory - Release mouse actions and discard queued UI clicks without retriggering held keys.
    private void closeInventory(){if(inventoryOpen)GameSfx.play("inventory_close");inventoryOpen=false;inventoryClicks.clear();hotbarDrag=-1;keys.clearOverlayActions();}
    // [BLOCK: SHOP MODAL] GamePanel.closeShop - Close smith UI and discard queued pointer actions.
    private void closeShop(){smithShop.close();shopClicks.clear();hotbarDrag=-1;keys.clearOverlayActions();}
    private void closeDialogue(){
        if(!dialogue.open())return;
        dialogue.close();dialogueClicks.clear();keys.clearOverlayActions();
        EventQueue.invokeLater(()->setCursor(Cursor.getDefaultCursor()));
    }

    // [BLOCK: DSA - FIFO DIALOGUE INPUT] Resolve one response before another click can use the next page's buttons.
    private void updateDialogue(KeyHandler.Input input,double dt){
        if(input.pressed(KeyHandler.PAUSE)){closeDialogue();return;}
        dialogue.tick(dt);
        // Keep both in-world speakers above the portrait panel while their simulation stays paused.
        Npc npc=dialogue.speaker();
        double follow=1-Math.exp(-9*dt);
        camX+=(targetX()+(npc.x()-player.x)*.5-camX)*follow;
        camY+=(targetY()+(npc.y()-player.y)*.5+44-camY)*follow;
        if(input.pressed(KeyHandler.MENU_UP|KeyHandler.MENU_LEFT))dialogue.moveSelection(-1);
        else if(input.pressed(KeyHandler.MENU_DOWN|KeyHandler.MENU_RIGHT))dialogue.moveSelection(1);
        if(input.pressed(KeyHandler.INTERACT|KeyHandler.START)){
            dialogueClicks.clear();
            GameSfx.play("dialogue_advance");
            applyDialogueResult(dialogue.confirm(sideQuests,player));
            return;
        }
        while(!dialogueClicks.isEmpty()){
            Point click=dialogueClicks.removeFirst();
            VillageDialogue.Choice choice=DialogueScreen.choiceAt(dialogue,click.x,click.y);
            if(choice!=null){
                dialogueClicks.clear();
                GameSfx.play("dialogue_advance");
                applyDialogueResult(dialogue.choose(choice,sideQuests,player));
                return;
            }
            if(DialogueScreen.textAt(dialogue,click.x,click.y)&&!dialogue.fullyRevealed()){dialogue.reveal();GameSfx.play("dialogue_advance");}
        }
    }

    private void applyDialogueResult(VillageDialogue.Result result){
        if(result==VillageDialogue.Result.STAY)return;
        closeDialogue();
        if(result==VillageDialogue.Result.TRADE){smithShop.open();shopClicks.clear();}
    }
    // [BLOCK: SHOP INPUT] GamePanel.updateShop - Select and purchase upgrades while world clocks remain paused.
    private void updateShop(KeyHandler.Input input){
        if(input.slot>=0&&input.slot<4)smithShop.select(input.slot);
        if(input.scroll!=0)smithShop.cycle(input.scroll>0?1:-1);
        int dx=(input.pressed(KeyHandler.MENU_RIGHT)?1:0)-(input.pressed(KeyHandler.MENU_LEFT)?1:0);
        int dy=(input.pressed(KeyHandler.MENU_DOWN)?1:0)-(input.pressed(KeyHandler.MENU_UP)?1:0);
        if(dx!=0||dy!=0)smithShop.move(dx,dy);
        if(input.pressed(KeyHandler.START)||input.pressed(KeyHandler.ATTACK)||input.pressed(KeyHandler.USE_ITEM))smithShop.purchase(player);
        while(smithShop.isOpen()&&!shopClicks.isEmpty()){
            smithShop.click(shopClicks.removeFirst(),player);
            if(!smithShop.isOpen())closeShop();
        }
    }
    // [BLOCK: INVENTORY TRANSACTION] GamePanel.inventoryAction - Apply references on the simulation thread and route drinking through the normal animated use action.
    private void inventoryAction(InventoryScreen.Action action,int index){
        switch(action){
            case ITEM:inventoryScreen.selectEntry(index);break;
            case SLOT:selectInventorySlot(index);break;
            case EQUIP:
                Inventory.Item selected=inventoryScreen.item();
                int slot=player.hotbar().selectedIndex();
                if(selected==Inventory.Item.SPEAR||selected==Inventory.Item.SHIELD){
                    int currentSlot=player.hotbar().indexOf(selected);
                    player.equipGear(currentSlot>=0?currentSlot:slot,selected,inventoryScreen.selectedLevel());
                }else player.equipItem(slot,selected);
                break;
            case CLEAR:player.clearSlot(player.hotbar().selectedIndex());break;
            case TURN:inventoryScreen.turn();break;
            case CLOSE:closeInventory();break;
            case USE:
                if(player.inventoryCanUse(inventoryScreen.item())&&player.equipItem(player.hotbar().selectedIndex(),inventoryScreen.item())){
                    closeInventory();keys.useSelectedItem();
                }break;
            default:break;
        }
    }
    // [BLOCK: PAUSED UI / FIFO] GamePanel.updateInventory - Process bag selection and bounded pointer commands while gameplay clocks remain frozen.
    private void selectInventorySlot(int slot){
        if(player.hotbar().selectedIndex()!=slot)GameSfx.play("hotbar_select");
        player.hotbar().select(slot);
    }
    private void updateInventory(KeyHandler.Input input){
        if(input.slot>=0)selectInventorySlot(input.slot);
        if(input.scroll!=0)inventoryScreen.cycle(input.scroll);
        if(input.pressed(KeyHandler.MENU_UP))inventoryScreen.cycle(-3);
        if(input.pressed(KeyHandler.MENU_DOWN))inventoryScreen.cycle(3);
        if(input.pressed(KeyHandler.MENU_LEFT))inventoryScreen.cycle(-1);
        if(input.pressed(KeyHandler.MENU_RIGHT))inventoryScreen.cycle(1);
        if(input.pressed(KeyHandler.START))inventoryAction(InventoryScreen.Action.EQUIP,0);
        if(input.pressed(KeyHandler.USE_ITEM))inventoryAction(InventoryScreen.Action.USE,0);
        while(inventoryOpen&&!inventoryClicks.isEmpty()){
            Point click=inventoryClicks.removeFirst();InventoryScreen.Command command=inventoryScreen.hit(click.x,click.y);
            inventoryAction(command.action(),command.index());
        }
    }
    // [BLOCK: DSA: BFS / A* CACHES] GamePanel.updateNavigation - Refresh enemy flow distances and the optional player trail when needed.
    private void updateNavigation(double dt){
        if(TankPortal.roomIndex(player.x,player.y)>=0)return;
        flowTimer-=dt;pathTimer-=dt;
        if(flowVersion!=world.navigationVersion()){flow=null;pathTimer=0;flowVersion=world.navigationVersion();}
        int c=World.col(player.x),r=World.row(player.y);
        // The player is narrower than enemies: choose a nearby valid flow root.
        if(!world.walkable(c,r)){
            search:for(int radius=1;radius<=3;radius++)for(int y=r-radius;y<=r+radius;y++)
                for(int x=c-radius;x<=c+radius;x++)if(world.walkable(x,y)){c=x;r=y;break search;}
        }
        if(flow==null||(flowTimer<=0&&(c!=flowC||r!=flowR))){
            flow=Pathfinder.distances(world,c,r);flowC=c;flowR=r;flowBuilds++;flowTimer=0.35;
        }
        if(hint&&pathTimer<=0){
            int[] goal=objectiveSite();
            path=Pathfinder.find(world,c,r,goal[0],goal[1]);
            // [SECTION: DSA - SHORTEST ROUTE SELECTION] A closed gate becomes the next reachable trail waypoint.
            if(path.isEmpty()&&(c!=goal[0]||r!=goal[1])){
                List<Point> best=List.of();double score=Double.MAX_VALUE;
                for(Palisade.Gate gate:world.palisade.gates()){
                    double gx=gate.closed.getCenterX(),gy=gate.closed.getCenterY();
                    int toward=world.forest.contains(player.x,player.y)?-1:1;
                    switch(gate.side){case NORTH->gy+=36*toward;case SOUTH->gy-=36*toward;case WEST->gx+=36*toward;case EAST->gx-=36*toward;}
                    List<Point> route=Pathfinder.find(world,c,r,World.col(gx),World.row(gy));
                    double cost=route.size()+Math.hypot(gx/World.T-goal[0],gy/World.T-goal[1]);
                    if(!route.isEmpty()&&cost<score){best=route;score=cost;}
                }
                path=best;
            }
            pathBuilds++;pathTimer=0.6;
        }
    }
    // [BLOCK: DSA: FIFO QUEUE] GamePanel.processEvents - Remove defeat events in insertion order after actor updates, then award progression.
    private void processEvents(){
        while(!events.isEmpty()){
            Enemy enemy=events.removeFirst().enemy();
            if(enemy instanceof ArenaBoss boss&&quests.done(boss.questId()))continue;
            kills++;
            // [SECTION: DSA - PARTITION] Split one immutable reward into bounded collectible bundles.
            coinDrops.addAll(CoinDrop.scatter(enemy.x,enemy.y,enemy.coinReward()));
            GameSfx.nearby("coin_drop",enemy.x,enemy.y);
            sideQuests.recordDefeat(enemy);
            if(enemy instanceof ArenaBoss boss){
                if(quests.finish(boss.questId())){
                    player.inventory().add(Inventory.Item.HEALTH_POTION,2);
                    player.inventory().add(Inventory.Item.ENERGY_POTION,1);player.inventory().add(Inventory.Item.SHIELD_POTION,1);
                    if(player.alive())bossDialogue.queue(boss,BossDialogue.Moment.AFTER);
                }
                pathTimer=0;
            }else{
                ordinaryKills++;
                if(ordinaryKills%2==0)player.inventory().add(Inventory.Item.HEALTH_POTION,1);
                if(ordinaryKills%4==0)player.inventory().add(ordinaryKills%8==0?Inventory.Item.SHIELD_POTION:Inventory.Item.ENERGY_POTION,1);
            }
        }
    }
    // [BLOCK: GAMEPLAY INTERACTION] GamePanel.interact - Open a nearby gate or talk to the nearest available villager.
    private void interact(){
        if(world.interactGate(player,enemies,npcs,villageWatch))return;
        if(forestEncounters.recallBoss(player,enemies))return;
        Npc nearest=nearestVillager();
        if(nearest==null)return;
        nearest.facePlayer(player);
        double dx=nearest.x()-player.x,dy=nearest.y()-player.y;
        if(Math.abs(dx)>Math.abs(dy))player.dir=dx<0?Player.Dir.LEFT:Player.Dir.RIGHT;
        else if(dy!=0)player.dir=dy<0?Player.Dir.UP:Player.Dir.DOWN;
        player.vx=player.vy=0;player.state=Player.State.IDLE;
        dialogue.open(nearest,sideQuests);dialogueClicks.clear();keys.clearOverlayActions();hotbarDrag=-1;
        freezeInterpolation();
    }

    private Npc nearestVillager(){
        Npc nearest=null;double range=Double.MAX_VALUE;
        for(Npc npc:npcs)if(npc.canTalk(player)){
            double d=Math.hypot(npc.x()-player.x,npc.y()-player.y);
            if(d<range){range=d;nearest=npc;}
        }
        return nearest;
    }
    // [BLOCK: BOSS OBJECTIVE SELECTION] GamePanel.objectiveSite - Route the optional trail to the nearest undefeated villain.
    private int[] objectiveSite(){
        int targetC=World.col(World.SPAWN_X),targetR=World.row(World.SPAWN_Y);
        double best=Double.MAX_VALUE;
        for(ForestRegion.Arena arena:world.forest.arenas()){
            if(quests.done(BossIdentity.inClearing(arena.id()).questId))continue;
            int c=arena.c(),r=arena.r();
            double distance=Math.hypot(player.x-(c+.5)*World.T,player.y-(r+.5)*World.T);
            if(distance<best){best=distance;targetC=c;targetR=r;}
        }
        return new int[]{targetC,targetR};
    }
    // [BLOCK: OOP: POLYMORPHISM / SORTING] GamePanel.paintComponent - Sort Drawable objects by feet depth and dispatch each concrete draw implementation.
    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);
        synchronized(lock){
            long begin=System.nanoTime();
            if(mode==Mode.TITLE){
                Graphics2D screen=(Graphics2D)graphics.create();
                try{
                    java.awt.Rectangle v=viewport();Graphics2D title=buffer.createGraphics();try{titleMenu.draw(title);}finally{title.dispose();}
                    screen.drawImage(buffer,v.x,v.y,v.width,v.height,null);
                }finally{screen.dispose();}
                return;
            }
            Graphics2D g=buffer.createGraphics();
            try{
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
                int cx=(int)Math.round(prevCamX+(camX-prevCamX)*alpha)+Fx.shakeX;
                int cy=(int)Math.round(prevCamY+(camY-prevCamY)*alpha)+Fx.shakeY;
                int roomIndex=TankPortal.roomIndex(player.x,player.y);
                boolean inHall=roomIndex>=0;
                if(inHall){
                    g.setColor(INK);g.fillRect(0,0,VIEW_W,VIEW_H);
                    TankPortal.drawHall(g,cx,cy,roomIndex);
                    if(forestEncounters.territories().get(roomIndex).defeated())
                        TankPortal.drawPortal(g,cx,cy,TankPortal.ROOMS[roomIndex].x(),TankPortal.exitY(roomIndex),roomIndex,time);
                }
                else world.drawGround(g,cx,cy,VIEW_W,VIEW_H,time);
                if(!inHall)for(int i=0;i<TankPortal.ROOMS.length;i++){
                    double x=TankPortal.entranceX(i),y=TankPortal.entranceY(i);
                    if(visible(x,y,cx,cy,140))TankPortal.drawPortal(g,cx,cy,x,y,i,time);
                }
                for(Enemy enemy:enemies){
                    if(TankPortal.roomIndex(enemy.x,enemy.y)!=roomIndex)continue;
                    if(enemy instanceof ArenaBoss boss&&visible(boss.x,boss.y,cx,cy,512))boss.drawGround(g,cx,cy,alpha);
                    else if(enemy instanceof SpectralKnight knight&&visible(knight.x,knight.y,cx,cy,128))knight.drawGround(g,cx,cy);
                    else if(enemy instanceof BossMinion minion&&visible(minion.x,minion.y,cx,cy,224))minion.drawGround(g,cx,cy);
                    else if(enemy instanceof ForestBeast boar&&visible(boar.x,boar.y,cx,cy,128))boar.drawGround(g,cx,cy,alpha);
                }
                if(hint&&mode==Mode.PLAYING){
                    g.setColor(new Color(241,201,121,150));
                    for(Point p:path)g.fillRect((int)((p.x+0.5)*World.T)-cx-1,(int)((p.y+0.5)*World.T)-cy-1,3,3);
                }
                drawList.clear();
                if(!inHall){
                    for(World.Tree tree:world.trees)if(visible(tree.x,tree.y,cx,cy,160))drawList.add(tree);
                    for(World.Building house:world.buildings)if(visible(house.x,house.y,cx,cy,224))drawList.add(house);
                    for(World.Prop prop:world.props)if(visible(prop.x,prop.y,cx,cy,160))drawList.add(prop);
                    for(Npc npc:npcs)if(npc.visible()&&visible(npc.x(),npc.y(),cx,cy,112))drawList.add(npc);
                    for(VillageGuard guard:villageWatch.guards())if(visible(guard.x(),guard.y(),cx,cy,80))drawList.add(guard);
                    world.collectLandscape(drawList,cx,cy,VIEW_W,VIEW_H);
                }
                for(Enemy enemy:enemies)if(TankPortal.roomIndex(enemy.x,enemy.y)==roomIndex
                        &&visible(enemy.x,enemy.y,cx,cy,enemy instanceof ArenaBoss?512:enemy instanceof BossMinion?260:96))drawList.add(enemy);
                for(CoinDrop coin:coinDrops)drawList.add(coin);
                drawList.add(player);
                // [SECTION: DSA - SORTING] Ascending feet depth gives correct foreground overlap.
                drawList.sort(Comparator.comparingDouble(Drawable::sortY));
                // Keep lightning and afterimages behind the complete current character.
                DashEffects.draw(g,cx,cy);
                for(Drawable drawable:drawList){
                    if(drawable instanceof World.Tree tree)tree.draw(g,cx,cy,alpha,player);
                    else drawable.draw(g,cx,cy,alpha);
                }
                boolean showPrompts=mode==Mode.PLAYING&&!portalTransition.active()&&!dialogue.open()&&!bossDialogue.open()&&!inventoryOpen&&!smithShop.isOpen()&&!mapOpen&&!journalOpen;
                if(showPrompts)world.palisade.drawPrompt(g,player,cx,cy,VIEW_W,VIEW_H);
                Fx.draw(g,cx,cy);
                lighting.draw(g,world,player,enemies,villageWatch.guards(),cx,cy,alpha);
                if(!inHall)for(Enemy enemy:enemies)if(enemy instanceof Sigbin creature)creature.drawOverlay(g,VIEW_W,VIEW_H);
                if(showPrompts)drawVillagePrompts(g,cx,cy);
                drawHud(g);
                if(showPrompts)drawTerritoryStatus(g);
                if(mapOpen)drawMap(g);
                if(journalOpen)drawJournal(g);
                if(inventoryOpen)inventoryScreen.draw(g,player);
                if(smithShop.isOpen())smithShop.draw(g,player);
                if(debug)drawDiagnostics(g);
                if(dialogue.open())DialogueScreen.draw(g,dialogue,sideQuests);
                if(bossDialogue.open())BossDialogueScreen.draw(g,bossDialogue);
                portalTransition.draw(g,(int)Math.round(player.x)-cx,(int)Math.round(player.y)-cy-24);
                if(mode==Mode.PAUSED)pauseMenu.draw(g,titleMenu);
                else if(mode==Mode.DEFEAT)drawModal(g,"AGYU HAS FALLEN","Press R to begin a new journey");
                else if(mode==Mode.VICTORY)drawModal(g,"THE GROVE REMEMBERS","Enter to explore and rematch   |   R to restart");
            }finally{g.dispose();}
            Graphics2D screen=(Graphics2D)graphics.create();
            try{
                screen.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                java.awt.Rectangle v=viewport();screen.drawImage(buffer,v.x,v.y,v.width,v.height,null);
            }finally{screen.dispose();}
            renderMs=renderMs*0.9+(System.nanoTime()-begin)/1e6*0.1;
            frames++;long now=System.nanoTime();
            if(now-frameWindow>=1_000_000_000L){shownFps=(int)(frames*1e9/(now-frameWindow));frames=0;frameWindow=now;}
        }
    }
    // [BLOCK: FUNCTION] GamePanel.visible - Handle visible for GamePanel.
    private boolean visible(double x,double y,int cx,int cy,int margin){
        return x>cx-margin&&x<cx+VIEW_W+margin&&y>cy-margin&&y<cy+VIEW_H+margin;
    }
    private void drawTerritoryStatus(Graphics2D g){
        int room=TankPortal.roomIndex(player.x,player.y);
        int col=World.col(player.x),row=World.row(player.y);
        ArenaBiome biome=room>=0?TankPortal.ROOMS[room].biome():world.inside(col,row)?world.forest.biomeAt(col,row):null;
        if(biome==null)return;
        g.setFont(BOLD);
        text(g,biome.name,19,89,INK);text(g,biome.name,18,88,biome.glow);
        String prompt=forestEncounters.shrinePrompt(player);
        if(prompt==null&&room<0&&TankPortal.entranceNear(player.x,player.y,68)>=0)prompt="Step into the portal";
        if(prompt==null&&room>=0&&forestEncounters.territories().get(room).defeated()
                &&Math.hypot(player.x-TankPortal.ROOMS[room].x(),player.y-TankPortal.exitY(room))<68)prompt="Step into the return portal";
        if(prompt!=null){
            int width=g.getFontMetrics().stringWidth(prompt)+18;
            card(g,(VIEW_W-width)/2,235,width,20);center(g,prompt,249,CREAM);
        }
    }
    // [BLOCK: QUEST DISCOVERY] Visible quest givers have a small marker, with one E prompt for the closest villager.
    private void drawVillagePrompts(Graphics2D g,int cx,int cy){
        Npc nearby=world.palisade.nearest(player.x,player.y)==null?nearestVillager():null;
        for(Npc npc:npcs){
            if(!npc.available()||!visible(npc.x(),npc.y(),cx,cy,40))continue;
            int x=(int)Math.round(npc.renderX(alpha))-cx,y=(int)Math.round(npc.renderY(alpha))-cy;
            if(npc==nearby){
                DialogueScreen.drawPrompt(g,npc,x,y-59);
                continue;
            }
            SideQuests.Task task=SideQuests.offeredBy(npc.id());
            boolean cord=SideQuests.CORD_SOURCE.equals(npc.id())
                    &&sideQuests.status(SideQuests.Task.FORGE_CORD)==SideQuests.Status.ACTIVE;
            if(task==null&&!cord)continue;
            SideQuests.Status status=cord?SideQuests.Status.OFFERED:sideQuests.status(task);
            if(status==SideQuests.Status.OFFERED||status==SideQuests.Status.READY)
                DialogueScreen.drawQuestMark(g,x,y-67,status==SideQuests.Status.READY);
        }
        double bankX=(MountainRiver.VIEWING_BANK_COL+.5)*World.T,bankY=(MountainRiver.VIEWING_BANK_ROW+.5)*World.T;
        if(sideQuests.status(SideQuests.Task.RIVER_WATCH)==SideQuests.Status.ACTIVE&&visible(bankX,bankY,cx,cy,12))
            DialogueScreen.drawQuestMark(g,(int)bankX-cx,(int)bankY-cy-11,false);
    }
    // [BLOCK: FUNCTION] GamePanel.card - Handle card for GamePanel.
    private void card(Graphics2D g,int x,int y,int width,int height){
        g.setColor(new Color(18,26,29,235));g.fillRect(x,y,width,height);
        g.setColor(new Color(0x796848));g.drawRect(x,y,width,height);
    }
    // [BLOCK: FUNCTION] GamePanel.text - Handle text for GamePanel.
    private void text(Graphics2D g,String text,int x,int y,Color color){g.setColor(color);g.drawString(text,x,y);}
    // [BLOCK: FUNCTION] GamePanel.center - Handle center for GamePanel.
    private void center(Graphics2D g,String text,int y,Color color){
        text(g,text,(VIEW_W-g.getFontMetrics().stringWidth(text))/2,y,color);
    }
    // [BLOCK: FUNCTION] GamePanel.vitalBar - Handle vital bar for GamePanel.
    private void vitalBar(Graphics2D g,int x,int y,int width,int height,double ratio,Color fill,Color shine){
        g.setColor(new Color(0x080F17));g.fillRect(x-1,y-1,width+2,height+2);
        g.setColor(new Color(0x35444C));g.fillRect(x,y,width,height);
        int filled=(int)Math.round(width*Math.max(0,Math.min(1,ratio)));
        g.setColor(fill);g.fillRect(x,y,filled,height);
        if(filled>0){g.setColor(shine);g.fillRect(x,y,filled,2);}
    }
    // [BLOCK: FUNCTION] GamePanel.drawHud - Render draw hud using the current graphics state.
    private void drawHud(Graphics2D g){
        g.setFont(SMALL);
        text(g,"HEALTH",19,22,INK);text(g,"HEALTH",18,21,CREAM);
        vitalBar(g,HUD_VITAL_X,13,HUD_VITAL_WIDTH,10,player.health()/(double)player.maxHealth(),new Color(0x69C833),new Color(0xC3F578));
        text(g,"ENERGY",19,38,INK);text(g,"ENERGY",18,37,CREAM);
        vitalBar(g,HUD_VITAL_X,29,HUD_VITAL_WIDTH,10,player.energy()/player.maxEnergy(),new Color(player.energyExhausted()?0xAD6925:0xED9C23),new Color(0xFFE07B));
        text(g,"SHIELD",19,54,INK);text(g,"SHIELD",18,53,CREAM);
        vitalBar(g,HUD_VITAL_X,45,HUD_VITAL_WIDTH,10,player.protection()/(double)player.maxProtection(),new Color(0x22A9EB),new Color(0x8CEDFF));
        text(g,"COINS "+player.coins(),192,22,INK);text(g,"COINS "+player.coins(),191,21,new Color(0xFFD45A));
        card(g,VIEW_W-112,10,104,92);
        boolean inHall=TankPortal.roomIndex(player.x,player.y)>=0;
        text(g,inHall?"BOSS HALL":world.forest.contains(player.x,player.y)?"FOREST":"VILLAGE",VIEW_W-104,21,GOLD);text(g,"N",VIEW_W-22,21,MUTED);
        g.setColor(new Color(0x796848));g.drawRect(VIEW_W-109,25,98,74);
        villageMap.draw(g,player,quests,VIEW_W-108,26,96,72,alpha,false,villageWatch.alarmGate(world));
        drawTimeOfDay(g);
        drawBossHealth(g);
        String raidNotice=villageWatch.notice(player,world);
        if(raidNotice!=null){
            int width=g.getFontMetrics().stringWidth(raidNotice)+18;
            card(g,(VIEW_W-width)/2,108,width,20);
            center(g,raidNotice,122,GOLD);
        }
        if(!inventoryOpen&&!smithShop.isOpen()&&!dialogue.open()&&!bossDialogue.open())HotbarHud.draw(g,player,VIEW_W,VIEW_H);
    }
    // [BLOCK: WORLD CLOCK HUD] GamePanel.drawTimeOfDay - Show a compact numbered phase and next-change countdown below the resource bars.
    private void drawTimeOfDay(Graphics2D g){
        DayNightCycle cycle=world.dayNight;Color color=new Color(cycle.night()?0xD2B8FF:0xF1D894);
        String label=cycle.label()+"  "+cycle.countdown();
        text(g,label,19,71,INK);text(g,label,18,70,color);
        if(cycle.night()){text(g,"STRONGER FOES",139,71,INK);text(g,"STRONGER FOES",138,70,color);}
    }
    // [BLOCK: BOSS HUD] GamePanel.drawBossHealth - Show one continuous health bar only during a nearby arena fight.
    private void drawBossHealth(Graphics2D g){
        ArenaBoss nearest=null;double range=420;
        for(Enemy enemy:enemies)if(enemy instanceof ArenaBoss boss&&boss.engaged()){
            double distance=Math.hypot(player.x-boss.x,player.y-boss.y);
            if(distance<range){range=distance;nearest=boss;}
        }
        if(nearest==null)return;
        Color color=new Color(nearest.accent());
        String name=nearest.bossName()+(nearest.state()==ArenaBoss.State.SUMMON?"  /  SUMMONING":"");
        int tx=(VIEW_W-g.getFontMetrics().stringWidth(name))/2;
        int barY=bossDialogue.open()?207:VIEW_H-84;
        text(g,name,tx+1,barY-5,INK);text(g,name,tx,barY-6,CREAM);
        vitalBar(g,VIEW_W/2-100,barY,200,8,nearest.health()/(double)nearest.maxHealth(),color,new Color(0xF6E5C6));
        String ally=nearest.allyName();
        if(ally!=null&&!bossDialogue.open()){
            g.setFont(SMALL);
            center(g,ally,barY-16,CREAM);
        }
    }

    // [BLOCK: FUNCTION] GamePanel.drawMap - Render draw map using the current graphics state.
    private void drawMap(Graphics2D g){
        g.setColor(new Color(0,0,0,145));g.fillRect(0,0,VIEW_W,VIEW_H);
        card(g,66,42,348,277);g.setFont(BOLD);center(g,"VILLAGE OF THE LOST GROVE",61,GOLD);
        villageMap.draw(g,player,quests,80,72,320,240,alpha,true,villageWatch.alarmGate(world));
        for(SideQuests.Task task:SideQuests.TASKS){
            String npcId=sideQuests.targetNpc(task);
            if(npcId!=null){
                for(Npc npc:npcs)if(npcId.equals(npc.id()))
                    villageMap.drawQuestPin(g,80,72,320,240,npc.x(),npc.y());
            }else if(task==SideQuests.Task.RIVER_WATCH&&sideQuests.status(task)==SideQuests.Status.ACTIVE){
                villageMap.drawQuestPin(g,80,72,320,240,(MountainRiver.VIEWING_BANK_COL+.5)*World.T,
                        (MountainRiver.VIEWING_BANK_ROW+.5)*World.T);
            }
        }
        g.setFont(SMALL);center(g,"Portals use solid diamonds  |  M to close",332,CREAM);
    }
    // [BLOCK: FUNCTION] GamePanel.drawJournal - Render draw journal using the current graphics state.
    private void drawJournal(Graphics2D g){
        g.setColor(new Color(0,0,0,145));g.fillRect(0,0,VIEW_W,VIEW_H);
        card(g,28,35,424,285);g.setFont(BOLD);center(g,"AGYU'S JOURNAL",56,GOLD);
        text(g,"MAIN QUEST",47,81,GOLD);text(g,"SIDE QUESTS",251,81,GOLD);
        g.setColor(new Color(0x455650));g.drawLine(237,71,237,181);g.drawLine(47,192,432,192);
        g.setFont(SMALL);int y=104;
        for(BossIdentity boss:BossIdentity.values()){
            text(g,(quests.done(boss.questId)?"[x] ":"[ ] ")+boss.name()+" / portal "+(boss.ordinal()+1),47,y,CREAM);y+=18;
        }
        text(g,(quests.done("forest")?"[x] ":"[ ] ")+"Protect the forest",47,y,CREAM);
        int sideY=103;
        for(SideQuests.Task task:SideQuests.TASKS){
            SideQuests.Status status=sideQuests.status(task);
            if(status==SideQuests.Status.OFFERED)continue;
            text(g,(status==SideQuests.Status.CLAIMED?"[x] ":"[ ] ")+task.title,251,sideY,
                    status==SideQuests.Status.READY?GOLD:CREAM);
            text(g,sideQuests.summary(task),251,sideY+12,MUTED);
            sideY+=32;
        }
        if(sideY==103)text(g,"Ask villagers about quests.",251,sideY,MUTED);
        y=209;text(g,"LATEST EVENTS",47,y,GOLD);
        for(String event:quests.history()){
            y+=14;if(event.length()>62)event=event.substring(0,59)+"...";
            text(g,event,47,y,MUTED);if(y>=293)break;
        }
        center(g,"Tab: close / resume",330,CREAM);
    }
    // [BLOCK: FUNCTION] GamePanel.drawDiagnostics - Render draw diagnostics using the current graphics state.
    private void drawDiagnostics(Graphics2D g){
        card(g,10,112,259,66);g.setFont(SMALL);
        text(g,"F1 / ALGORITHM DIAGNOSTICS",18,126,GOLD);
        text(g,String.format(java.util.Locale.ROOT,"Paint %d/s | update %.2fms | render %.2fms",shownFps,updateMs,renderMs),18,140,CREAM);
        text(g,"BFS builds "+flowBuilds+" | A* builds "+pathBuilds+" | trail "+path.size(),18,154,CREAM);
        text(g,"Tree checks "+world.collisionChecks+" | particles "+Fx.list.size(),18,168,MUTED);
    }
    // [BLOCK: FUNCTION] GamePanel.drawModal - Render draw modal using the current graphics state.
    private void drawModal(Graphics2D g,String title,String subtitle){
        g.setColor(new Color(8,15,18,195));g.fillRect(0,0,VIEW_W,VIEW_H);
        card(g,35,125,410,103);g.setFont(new Font("Serif",Font.BOLD,25));center(g,title,163,GOLD);
        g.setFont(SMALL);center(g,subtitle,191,CREAM);
        if(mode==Mode.VICTORY)center(g,"Bosses "+quests.bossesDefeated()+"/3 / enemies "+kills+" / time "+(int)time+"s",213,MUTED);
    }
}
