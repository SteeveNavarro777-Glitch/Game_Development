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
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;
import java.util.concurrent.locks.LockSupport;
import javax.swing.JPanel;

/** Fixed-step simulation and interpolated rendering share one consistent lock. */
public final class GamePanel extends JPanel implements Runnable {
    private static final long serialVersionUID=1L;
    static final int VIEW_W=480,VIEW_H=360,SCALE=2,W=VIEW_W*SCALE,H=VIEW_H*SCALE,FPS=60;
    static final int HUD_VITAL_X=66,HUD_VITAL_WIDTH=112;
    enum Mode { TITLE, PLAYING, PAUSED, DEFEAT, VICTORY }
    private record GameEvent(Enemy enemy) {}
    private static final Color INK=UiTheme.INK,GOLD=UiTheme.GOLD,CREAM=UiTheme.CREAM,MUTED=UiTheme.MUTED;
    private static final Font SMALL=new Font("Monospaced",Font.PLAIN,10),
            BOLD=new Font("Monospaced",Font.BOLD,11),TITLE=new Font("Serif",Font.BOLD,34);
    private static final Font TASK_LABEL=new Font(Font.MONOSPACED,Font.PLAIN,8),
            TASK_TEXT=new Font(Font.MONOSPACED,Font.BOLD,9);
    private static final Comparator<Drawable> BY_DEPTH=Comparator.comparingDouble(Drawable::sortY);
    private final Object lock=new Object();
    final KeyHandler keys=new KeyHandler();
    private BufferedImage buffer=new BufferedImage(VIEW_W,VIEW_H,BufferedImage.TYPE_INT_RGB);
    private WorldLighting lighting=new WorldLighting(VIEW_W,VIEW_H);
    private long displayChangedAt;
    // [SECTION: OOP - POLYMORPHISM / DSA - ARRAY LIST] One list renders every Drawable subtype.
    private final List<Drawable> drawList=new ArrayList<>(128);
    private final List<Enemy> visibleEnemies=new ArrayList<>();
    // [SECTION: OOP - POLYMORPHISM] Forest wildlife and the three villains share the Enemy abstraction.
    private final List<Enemy> enemies=new ArrayList<>();
    private final List<Npc> npcs=new ArrayList<>();
    private Npc elder;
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
    private MainStory story;
    private double taskNotice;
    private boolean readingStone,storyClick;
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
    private record RouteQuery(int col,int row,Point goal){}
    private RouteQuery lastRoute;
    private boolean mapOpen,journalOpen,inventoryOpen,hint,debug;
    private boolean mapClick,resting;
    private double mapZoom,restFade;
    private final InventoryScreen inventoryScreen=new InventoryScreen();
    private final SmithShop smithShop=new SmithShop();
    private final VillageDialogue dialogue=new VillageDialogue();
    private final BossDialogue bossDialogue=new BossDialogue();
    private final PauseMenu pauseMenu=new PauseMenu();
    private final DefeatScreen defeatScreen=new DefeatScreen();
    private final PortalTransition portalTransition=new PortalTransition();
    private BossDialogueScreen.Action bossDialogueClick;
    private final TitleMenu titleMenu;
    private final Path saveFile;
    private final LongSupplier journeySeeds;
    private JourneySave.Snapshot savedJourney;
    private boolean liveContinue;
    private long forestSeed;
    // [SECTION: DSA - BOUNDED FIFO QUEUE] UI clicks are applied by the simulation thread while the world is paused.
    private final ArrayDeque<Point> inventoryClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> shopClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> dialogueClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> titleClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> pauseClicks=new ArrayDeque<>();
    private final ArrayDeque<Point> defeatClicks=new ArrayDeque<>();
    private TitleMenu.Action pendingTitleAction=TitleMenu.Action.NONE;
    private double titleLoading;
    private boolean closingTitle;
    private int hotbarDrag=-1;
    private volatile boolean running;
    private volatile long paintInterval=1_000_000_000L/FPS;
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
        this(menuAnimation,saveFile,audioSettings,()->ThreadLocalRandom.current().nextLong());
    }

    GamePanel(TitleAnimation menuAnimation,Path saveFile,AudioSettings audioSettings,LongSupplier journeySeeds) throws IOException {
        this.saveFile=saveFile;
        this.journeySeeds=journeySeeds;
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
                    if(mode==Mode.DEFEAT){
                        if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&defeatClicks.size()<4)defeatClicks.addLast(pointer(event));
                        return;
                    }
                    if(mode==Mode.VICTORY||readingStone){
                        if(event.getButton()==java.awt.event.MouseEvent.BUTTON1&&StoryScreen.accepts(pointer(event)))storyClick=true;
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
                    if(mode!=Mode.PLAYING||portalTransition.active()||world.home.crossing()||resting)return;
                    Point mapPointer=pointer(event);
                    if(mapOpen||(!journalOpen&&overMinimap(event))){
                        if(event.getButton()==java.awt.event.MouseEvent.BUTTON1
                                &&(!mapOpen||MapScreen.CLOSE.contains(mapPointer)))mapClick=true;
                        return;
                    }
                    if(mapZoom>0||journalOpen)return;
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
                    if(mode==Mode.DEFEAT)defeatScreen.hover(-1,-1);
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
                    if(mode==Mode.DEFEAT&&defeatScreen.hover(p.x,p.y))cursor=Cursor.HAND_CURSOR;
                    if((mode==Mode.VICTORY||readingStone)&&StoryScreen.accepts(p))cursor=Cursor.HAND_CURSOR;
                    if(mode==Mode.PLAYING&&smithShop.isOpen()&&smithShop.hover(p))cursor=Cursor.HAND_CURSOR;
                    if(mode==Mode.PLAYING&&dialogue.open()&&DialogueScreen.choiceAt(dialogue,p.x,p.y)!=null)
                        cursor=Cursor.HAND_CURSOR;
                    if(mode==Mode.PLAYING&&bossDialogue.open()&&BossDialogueScreen.actionAt(p.x,p.y)!=null)
                        cursor=Cursor.HAND_CURSOR;
                    if(mode==Mode.PLAYING&&!readingStone&&!dialogue.open()&&!bossDialogue.open()&&!smithShop.isOpen()&&!inventoryOpen
                            &&!journalOpen&&!portalTransition.active()&&!world.home.crossing()&&!resting
                            &&(mapOpen?MapScreen.CLOSE.contains(p):overMinimap(event)))cursor=Cursor.HAND_CURSOR;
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
                    if(mode==Mode.PLAYING&&System.nanoTime()-displayChangedAt>250_000_000L)enterPause();
                }
            }
        });
        Assets.load();TankPortal.load();reset();
        try{savedJourney=JourneySave.read(saveFile);}
        catch(IOException|SecurityException error){titleMenu.saveNotice("Saved journey could not be read");}
        titleMenu.open(savedJourney!=null);
    }
    // Full-width world at the original vertical scale, with the modal UI centered.
    record Viewport(int width,int height,int top,int sceneWidth) {
        int margin(){return (sceneWidth-VIEW_W)/2;}
        int x(int pixel){return (int)Math.floor(pixel*(double)sceneWidth/width);}
        Point point(int px,int py,int offset){
            if(width<=0||height<=0||px<0||px>=width||py<top||py>=top+height)return new Point(-1,-1);
            return new Point(x(px)-offset,(py-top)*VIEW_H/height);
        }
    }
    static Viewport viewport(int width,int height){
        int viewportHeight=Math.min(height,(int)Math.round(width*(double)VIEW_H/VIEW_W));
        int sceneWidth=viewportHeight==0?VIEW_W:Math.max(VIEW_W,2*(int)Math.round(width*(double)VIEW_H/viewportHeight/2));
        return new Viewport(width,viewportHeight,(height-viewportHeight)/2,sceneWidth);
    }
    private Viewport viewport(){return viewport(getWidth(),getHeight());}
    void displayRefreshRate(int refreshRate){
        paintInterval=1_000_000_000L/Math.max(FPS,Math.min(refreshRate,144));
    }
    void changingDisplay(){displayChangedAt=System.nanoTime();}
    private boolean audioOptionsOpen(){
        return mode==Mode.TITLE&&titleMenu.settingsOpen()||mode==Mode.PAUSED&&pauseMenu.optionsOpen();
    }
    private int optionsPointerX(java.awt.event.MouseEvent event){
        Viewport v=viewport();
        return v.width()==0?0:v.x(event.getX())-v.margin();
    }
    private Point pointer(java.awt.event.MouseEvent event){
        Viewport v=viewport();return v.point(event.getX(),event.getY(),v.margin());
    }
    private boolean overMinimap(java.awt.event.MouseEvent event){
        Viewport v=viewport();return MapScreen.MINI_FRAME.contains(v.point(event.getX(),event.getY(),2*v.margin()));
    }
    private int pointerSlot(java.awt.event.MouseEvent event){Point p=pointer(event);return p.x<0?-1:HotbarHud.slotAt(p.x,p.y,VIEW_W,VIEW_H);}
    // [BLOCK: SESSION: RESTART] GamePanel.reset - Create a fresh world, actors, inventory, quests and timing state.
    void reset(){
        reset(journeySeeds.getAsLong());
    }

    private void reset(long seed){
        synchronized(lock){
            portalTransition.clear();Fx.clear();keys.clear();hotbarDrag=-1;inventoryClicks.clear();shopClicks.clear();titleClicks.clear();smithShop.close();
            pauseClicks.clear();defeatClicks.clear();liveContinue=false;forestSeed=seed;
            dialogue.close();dialogueClicks.clear();bossDialogue.reset();bossDialogueClick=null;
            pendingTitleAction=TitleMenu.Action.NONE;titleLoading=0;closingTitle=false;
            world=new World(7);villageMap=new VillageMap(world);player=new Player(World.SPAWN_X,World.SPAWN_Y);
            quests=new QuestLog();sideQuests=new SideQuests(quests);
            story=MainStory.current(quests);taskNotice=3.5;readingStone=storyClick=false;
            enemies.clear();coinDrops.clear();events.clear();drawList.clear();visibleEnemies.clear();
            npcs.clear();npcs.addAll(NpcPopulation.create(world));
            elder=npcs.stream().filter(npc->npc.id().equals(MainStory.ELDER_ID)).findFirst().orElseThrow();
            villageWatch=new VillageWatch(world,npcs,forestSeed);
            forestEncounters=new ForestEncounters(world,forestSeed);forestEncounters.populate(enemies);
            time=flowTimer=pathTimer=0;alpha=0;
            flow=null;flowVersion=-1;flowC=flowR=-1;flowBuilds=pathBuilds=kills=ordinaryKills=0;
            path=List.of();lastRoute=null;mapOpen=journalOpen=inventoryOpen=hint=debug=false;
            mapZoom=restFade=0;mapClick=resting=false;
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
        story=MainStory.current(quests);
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
            if(tick>=nextPaint){repaint();nextPaint=tick+paintInterval;}
            long untilUpdate=(long)((step-accumulator)*1e9);
            LockSupport.parkNanos(Math.max(100_000L,Math.min(untilUpdate,nextPaint-System.nanoTime())));
            if(Thread.interrupted()&&!running)break;
        }
    }
    // [BLOCK: FUNCTION] GamePanel.targetX - Handle target x for GamePanel.
    private double targetX(){
        if(AgyuHome.contains(player.x,player.y))return AgyuHome.LEFT;
        int room=TankPortal.roomIndex(player.x,player.y);
        return room>=0?TankPortal.cameraX(room,player.x,VIEW_W):Math.max(0,Math.min(player.x-VIEW_W/2.0,world.cols*World.T-VIEW_W));
    }
    // [BLOCK: FUNCTION] GamePanel.targetY - Handle target y for GamePanel.
    private double targetY(){
        if(AgyuHome.contains(player.x,player.y))return AgyuHome.TOP;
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
        MainStory next=MainStory.current(quests);
        if(next!=story){
            story=next;taskNotice=3.5;pathTimer=0;
        }else if(mode==Mode.PLAYING&&!readingStone&&!mapOpen&&!journalOpen&&!dialogue.open()&&!bossDialogue.open()){
            taskNotice=Math.max(0,taskNotice-dt);
        }
        int room=mode==Mode.TITLE?-1:TankPortal.roomIndex(player.x,player.y);
        music.select(sceneMusic(room));
        boolean worldAudible=mode==Mode.PLAYING&&!AgyuHome.contains(player.x,player.y)&&!world.home.crossing()
                &&!portalTransition.active()&&!mapOpen&&!journalOpen
                &&!readingStone&&!inventoryOpen&&!dialogue.open()&&!bossDialogue.open()&&!smithShop.isOpen();
        if(GameSfx.active()){
            double portalDistance=Double.POSITIVE_INFINITY;
            if(worldAudible&&room<0){
                for(int i=0;i<TankPortal.ROOMS.length;i++)portalDistance=Math.min(portalDistance,
                    Math.hypot(player.x-TankPortal.entranceX(i),player.y-TankPortal.entranceY(i)));
            }else if(worldAudible&&forestEncounters.territories().get(room).defeated()){
                portalDistance=Math.hypot(player.x-TankPortal.ROOMS[room].x(),player.y-TankPortal.exitY(room));
            }
            soundscape.update(dt,world,player,villageWatch.guards(),enemies,room,portalDistance,worldAudible);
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
        if(mode==Mode.DEFEAT){updateDefeat(input,dt);return;}
        if(mode==Mode.PLAYING&&bossDialogue.open()){
            updateBossDialogue(input,dt);return;
        }
        if(mode==Mode.VICTORY){
            if(input.pressed(KeyHandler.RESTART)){reset();mode=Mode.PLAYING;}
            else if(input.pressed(KeyHandler.START)||storyClick){
                storyClick=false;mode=Mode.PLAYING;keys.clearOverlayActions();freezeInterpolation();
            }else player.savePrev();
            return;
        }
        if(readingStone){
            boolean confirm=storyClick||input.pressed(KeyHandler.INTERACT|KeyHandler.START);
            if(input.pressed(KeyHandler.PAUSE)||confirm){
                readingStone=storyClick=false;
                if(confirm&&quests.finish(QuestLog.STONE)){
                    quests.record("Seek the wardens of the spring, river and pass.");
                    GameSfx.play("quest_complete");
                }
                keys.clearOverlayActions();freezeInterpolation();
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
        if(mapOpen&&input.pressed(KeyHandler.PAUSE)){toggleMap();return;}
        if(input.pressed(KeyHandler.PAUSE)){enterPause();return;}
        if(mode!=Mode.PLAYING)return;
        if(portalTransition.active()){
            TankPortal.Passage arrival=portalTransition.advance(dt);
            if(arrival!=null){
                player.arriveThroughPortal(arrival);
                GameSfx.play("portal_arrival");
                repositionCamera();
            }
            if(!portalTransition.active())keys.clearOverlayActions();
            return;
        }
        if(world.home.crossing()){
            if(world.home.advanceDoor(dt,player))repositionCamera();
            if(!world.home.crossing())keys.clearOverlayActions();
            return;
        }
        if(resting){updateRest(dt);return;}
        restFade=Math.max(0,restFade-dt*3);
        if(input.pressed(KeyHandler.INVENTORY)){
            if(inventoryOpen)closeInventory();
            else {GameSfx.play("inventory_open");inventoryOpen=true;mapOpen=journalOpen=mapClick=false;mapZoom=0;inventoryScreen.open(player);inventoryClicks.clear();keys.clearOverlayActions();hotbarDrag=-1;}
            freezeInterpolation();return;
        }
        if(input.pressed(KeyHandler.MAP)||mapClick)toggleMap();
        if(input.pressed(KeyHandler.JOURNAL)){journalOpen=!journalOpen;mapOpen=false;mapZoom=0;closeInventory();GameSfx.play(journalOpen?"journal_open":"journal_close");}
        mapZoom=Math.max(0,Math.min(1,mapZoom+(mapOpen?1:-1)*dt/.26));
        if(inventoryOpen){updateInventory(input);freezeInterpolation();return;}
        if(input.pressed(KeyHandler.HINT)){
            hint=!hint;pathTimer=0;GameSfx.play("route_toggle");
            if(mapOpen&&hint)updateNavigation(0);
        }
        // Reading the map or journal pauses the world, including combat timers.
        if(mapOpen||journalOpen){if(journalOpen)freezeInterpolation();return;}
        player.savePrev();for(Enemy enemy:enemies)enemy.savePrev();for(Npc npc:npcs)npc.savePrev();for(CoinDrop coin:coinDrops)coin.savePrev();
        villageWatch.savePrev();
        prevCamX=camX;prevCamY=camY;
        if(Fx.hitStop>0){
            keys.defer(input,KeyHandler.ATTACK|KeyHandler.JUMP|KeyHandler.DASH|KeyHandler.INTERACT|KeyHandler.HEAL|KeyHandler.USE_ITEM);
            Fx.hitStop=Math.max(0,Fx.hitStop-dt);Fx.update(dt);return;
        }
        time+=dt;world.updateAmbient(dt);
        for(Enemy enemy:enemies)enemy.refreshNightPower(world);
        player.update(dt,input,world,AgyuHome.contains(player.x,player.y)?List.of():enemies);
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
        if(!player.alive())enterDefeat();
        else if(input.pressed(KeyHandler.INTERACT)&&!player.airborne()&&!player.dashing())interact();
        Fx.update(dt);
        double follow=1-Math.exp(-6*dt);
        camX+=(targetX()-camX)*follow;camY+=(targetY()-camY)*follow;
    }

    private void enterDefeat(){
        mode=Mode.DEFEAT;
        defeatScreen.open(savedJourney!=null);
        defeatClicks.clear();
        hotbarDrag=-1;
        keys.clearOverlayActions();
        GameSfx.play("defeat_screen");
        freezeInterpolation();
    }

    private void updateDefeat(KeyHandler.Input input,double dt){
        DefeatScreen.Action action=defeatScreen.update(input,dt);
        while(action==DefeatScreen.Action.NONE&&!defeatClicks.isEmpty()){
            Point click=defeatClicks.removeFirst();
            action=defeatScreen.click(click.x,click.y);
        }
        if(action==DefeatScreen.Action.NONE){
            // Settle an interrupted jump while the rest of the scene stays frozen.
            player.savePrev();
            if(player.airborne())player.update(dt,input,world,enemies);
            return;
        }
        titleMenu.playClick();
        defeatClicks.clear();
        keys.clearOverlayActions();
        if(action==DefeatScreen.Action.RESTART){
            reset();
            mode=Mode.PLAYING;
        }else{
            liveContinue=false;
            titleClicks.clear();
            titleMenu.open(savedJourney!=null);
            mode=Mode.TITLE;
            if(action==DefeatScreen.Action.LOAD_SAVE)beginTitleLoad(TitleMenu.Action.CONTINUE);
        }
        EventQueue.invokeLater(()->setCursor(Cursor.getDefaultCursor()));
    }

    private void toggleMap(){
        mapClick=false;
        mapOpen=!mapOpen;
        journalOpen=false;
        closeInventory();
        GameSfx.play(mapOpen?"map_open":"map_close");
        freezeInterpolation();
        EventQueue.invokeLater(()->setCursor(Cursor.getDefaultCursor()));
    }

    private void repositionCamera(){
        Fx.clear();
        camX=prevCamX=targetX();camY=prevCamY=targetY();
        flow=null;flowTimer=pathTimer=0;path=List.of();lastRoute=null;
    }

    private void updateRest(double dt){
        if(restFade<1){restFade=Math.min(1,restFade+dt*3);return;}
        // Keep the patrol and raid simulation running in short steps while Agyu is safely asleep.
        for(int i=0;i<15&&world.dayNight.night();i++){
            double step=Math.min(.125,DayNightCycle.PHASE_SECONDS-world.dayNight.phaseSeconds());
            for(Npc npc:npcs)npc.update(step,world);
            villageWatch.update(step,world,player,enemies);
            for(Enemy enemy:enemies)if(enemy instanceof VillageRaider)enemy.update(step,player,world,null);
            enemies.removeIf(enemy->enemy instanceof VillageRaider&&enemy.removable());
            Fx.update(step);
            world.dayNight.update(step);
        }
        if(!world.dayNight.night()){
            resting=false;
            player.restAtHome();
            GameSfx.play("restore_health");
            keys.clearOverlayActions();
            freezeInterpolation();
        }
    }

    private void enterPause(){
        GameSfx.clearWorld();
        GameSfx.play("pause");
        pauseMenu.open();pauseClicks.clear();hotbarDrag=-1;mapClick=false;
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
                closeInventory();closeShop();closeDialogue();mapOpen=journalOpen=false;mapZoom=0;titleClicks.clear();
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
            beginTitleLoad(action);
        }else if(action==TitleMenu.Action.EXIT){
            closingTitle=true;
            java.awt.EventQueue.invokeLater(()->{
                java.awt.Window window=javax.swing.SwingUtilities.getWindowAncestor(this);
                if(window!=null){stop();window.dispose();}
            });
        }
    }

    private void beginTitleLoad(TitleMenu.Action action){
        pendingTitleAction=action;
        titleLoading=TitleMenu.LOADING_SECONDS;
        titleClicks.clear();
        titleMenu.beginLoading();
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
        else if(result==VillageDialogue.Result.STORY_DONE){
            if(story==MainStory.BRIEFING&&quests.finish(QuestLog.BRIEFING))GameSfx.play("quest_accept");
            if(story==MainStory.REPORT&&quests.finish(QuestLog.ENDING)){
                mode=Mode.VICTORY;
                GameSfx.play("victory_screen");
                freezeInterpolation();
            }
        }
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
        if(player.y>=world.rows*World.T)return;
        flowTimer-=dt;pathTimer-=dt;
        if(flowVersion!=world.navigationVersion()){flow=null;lastRoute=null;pathTimer=0;flowVersion=world.navigationVersion();}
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
            pathTimer=0.6;
            Point goal=story.target(world,elder);
            if(goal==null){lastRoute=null;path=List.of();return;}
            RouteQuery query=new RouteQuery(c,r,goal);
            if(query.equals(lastRoute))return;
            lastRoute=query;
            path=Pathfinder.find(world,c,r,goal.x,goal.y);
            pathBuilds++;
            if(path.isEmpty()&&(c!=goal.x||r!=goal.y))path=routeToGate(c,r,goal);
        }
    }
    // [BLOCK: DSA - BFS / A* ROUTE FALLBACK] Use the distance field to select one reachable gate.
    private List<Point> routeToGate(int col,int row,Point goal){
        int[][] distances=col==flowC&&row==flowR?flow:Pathfinder.distances(world,col,row);
        Point best=null;
        double score=Double.MAX_VALUE;
        int toward=world.forest.contains(player.x,player.y)?-1:1;
        for(Palisade.Gate gate:world.palisade.gates()){
            double gx=gate.closed.getCenterX(),gy=gate.closed.getCenterY();
            switch(gate.side){case NORTH->gy+=36*toward;case SOUTH->gy-=36*toward;case WEST->gx+=36*toward;case EAST->gx-=36*toward;}
            int x=World.col(gx),y=World.row(gy),distance=distances[y][x];
            double cost=distance+Math.hypot(x-goal.x,y-goal.y);
            if(distance>=0&&cost<score){best=new Point(x,y);score=cost;}
        }
        if(best==null)return List.of();
        pathBuilds++;
        return Pathfinder.find(world,col,row,best.x,best.y);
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
                    player.inventory().addLoot(Inventory.Item.HEALTH_POTION,2);
                    player.inventory().addLoot(Inventory.Item.ENERGY_POTION,1);player.inventory().addLoot(Inventory.Item.SHIELD_POTION,1);
                    if(player.alive())bossDialogue.queue(boss,BossDialogue.Moment.AFTER);
                }
                pathTimer=0;
            }else{
                ordinaryKills++;
                if(ordinaryKills%2==0)player.inventory().addLoot(Inventory.Item.HEALTH_POTION,1);
                if(ordinaryKills%4==0)player.inventory().addLoot(ordinaryKills%8==0?Inventory.Item.SHIELD_POTION:Inventory.Item.ENERGY_POTION,1);
            }
        }
    }
    // [BLOCK: GAMEPLAY INTERACTION] GamePanel.interact - Open a nearby gate or talk to the nearest available villager.
    private void interact(){
        AgyuHome home=world.home;
        if(AgyuHome.contains(player.x,player.y)){
            if(home.byExit(player))home.openDoor(false);
            else if(home.byBed(player)&&world.dayNight.night()){
                resting=true;
                GameSfx.clearWorld();
                player.arriveAt(player.x,player.y,Player.Dir.UP);
            }
            if(home.crossing()||resting){keys.clearOverlayActions();freezeInterpolation();}
            return;
        }
        if(home.byEntrance(player)){
            home.openDoor(true);
            player.arriveAt(player.x,player.y,Player.Dir.UP);
            keys.clearOverlayActions();
            freezeInterpolation();
            return;
        }
        if(world.interactGate(player,enemies,npcs,villageWatch))return;
        if(forestEncounters.recallBoss(player,enemies))return;
        if(quests.done(QuestLog.BRIEFING)&&MainStory.byStone(player)){
            readingStone=true;storyClick=false;
            GameSfx.play("dialogue_advance");
            keys.clearOverlayActions();freezeInterpolation();
            return;
        }
        Npc nearest=nearestVillager();
        if(nearest==null)return;
        nearest.facePlayer(player);
        double dx=nearest.x()-player.x,dy=nearest.y()-player.y;
        if(Math.abs(dx)>Math.abs(dy))player.dir=dx<0?Player.Dir.LEFT:Player.Dir.RIGHT;
        else if(dy!=0)player.dir=dy<0?Player.Dir.UP:Player.Dir.DOWN;
        player.vx=player.vy=0;player.state=Player.State.IDLE;
        dialogue.open(nearest,sideQuests,nearest==elder?story:null);
        dialogueClicks.clear();keys.clearOverlayActions();hotbarDrag=-1;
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
    // [BLOCK: OOP: POLYMORPHISM / SORTING] GamePanel.paintComponent - Sort Drawable objects by feet depth and dispatch each concrete draw implementation.
    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);
        synchronized(lock){
            long begin=System.nanoTime();
            Viewport view=viewport();
            if(view.width()==0||view.height()==0)return;
            int sceneWidth=view.sceneWidth(),margin=view.margin();
            if(buffer.getWidth()!=sceneWidth){
                buffer=new BufferedImage(sceneWidth,VIEW_H,BufferedImage.TYPE_INT_RGB);
                lighting=new WorldLighting(sceneWidth,VIEW_H);
            }
            Graphics2D g=buffer.createGraphics();
            try{
                g.setClip(0,0,sceneWidth,VIEW_H);
                if(mode==Mode.TITLE)titleMenu.draw(g,sceneWidth);
                else drawScene(g,sceneWidth,margin);
            }finally{g.dispose();}
            Graphics2D screen=(Graphics2D)graphics.create();
            try{
                screen.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                screen.drawImage(buffer,0,view.top(),view.width(),view.height(),null);
            }finally{screen.dispose();}
            renderMs=renderMs*0.9+(System.nanoTime()-begin)/1e6*0.1;
            frames++;long now=System.nanoTime();
            if(now-frameWindow>=1_000_000_000L){shownFps=(int)(frames*1e9/(now-frameWindow));frames=0;frameWindow=now;}
        }
    }

    private void drawScene(Graphics2D g,int sceneWidth,int margin){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        double centerX=prevCamX+(camX-prevCamX)*alpha+VIEW_W*.5;
        int cy=(int)Math.round(prevCamY+(camY-prevCamY)*alpha)+Fx.shakeY;
        int roomIndex=TankPortal.roomIndex(player.x,player.y);
        boolean inHall=roomIndex>=0;
        boolean atHome=AgyuHome.contains(player.x,player.y);
        boolean outdoors=!inHall&&!atHome;
        int cx=(int)Math.round(outdoors?Math.max(0,Math.min(centerX-sceneWidth*.5,world.cols*World.T-sceneWidth))
                :inHall?TankPortal.cameraX(roomIndex,centerX,sceneWidth):centerX-sceneWidth*.5)+Fx.shakeX;
        if(atHome){
            g.setColor(INK);g.fillRect(0,0,sceneWidth,VIEW_H);
            world.home.draw(g,cx,cy);
        }
        else if(inHall){
            g.setColor(INK);g.fillRect(0,0,sceneWidth,VIEW_H);
            TankPortal.drawHall(g,cx,cy,roomIndex);
            if(forestEncounters.territories().get(roomIndex).defeated())
                TankPortal.drawPortal(g,cx,cy,TankPortal.ROOMS[roomIndex].x(),TankPortal.exitY(roomIndex),roomIndex,time);
        }
        else world.drawGround(g,cx,cy,sceneWidth,VIEW_H,time);
        if(outdoors)MainStory.drawStone(g,cx,cy);
        if(outdoors)for(int i=0;i<TankPortal.ROOMS.length;i++){
            double x=TankPortal.entranceX(i),y=TankPortal.entranceY(i);
            if(visible(x,y,cx,cy,sceneWidth,140))TankPortal.drawPortal(g,cx,cy,x,y,i,time);
        }
        visibleEnemies.clear();
        if(!atHome)for(Enemy enemy:enemies){
            int cull=enemy instanceof ArenaBoss?512:enemy instanceof BossMinion?260:128;
            if(!visible(enemy.x,enemy.y,cx,cy,sceneWidth,cull)||TankPortal.roomIndex(enemy.x,enemy.y)!=roomIndex)continue;
            visibleEnemies.add(enemy);
            if(enemy instanceof ArenaBoss boss)boss.drawGround(g,cx,cy,alpha);
            else if(enemy instanceof BossMinion minion)minion.drawGround(g,cx,cy);
            else if(enemy instanceof ForestBeast beast)beast.drawGround(g,cx,cy,alpha);
        }
        if(outdoors&&hint&&mode==Mode.PLAYING){
            g.setColor(new Color(GOLD.getRed(),GOLD.getGreen(),GOLD.getBlue(),150));
            for(Point p:path)g.fillRect((int)((p.x+0.5)*World.T)-cx-1,(int)((p.y+0.5)*World.T)-cy-1,3,3);
        }
        drawList.clear();
        if(outdoors){
            for(World.Tree tree:world.trees)if(visible(tree.x,tree.y,cx,cy,sceneWidth,160))drawList.add(tree);
            for(World.Building house:world.buildings)if(house.visibleIn(cx,cy,sceneWidth,VIEW_H))drawList.add(house);
            for(World.Prop prop:world.props)if(visible(prop.x,prop.y,cx,cy,sceneWidth,160))drawList.add(prop);
            for(Npc npc:npcs)if(npc.visible()&&visible(npc.x(),npc.y(),cx,cy,sceneWidth,112))drawList.add(npc);
            for(VillageGuard guard:villageWatch.guards())if(visible(guard.x(),guard.y(),cx,cy,sceneWidth,80))drawList.add(guard);
            world.collectLandscape(drawList,cx,cy,sceneWidth,VIEW_H);
        }
        for(Enemy enemy:visibleEnemies)drawList.add(enemy);
        if(!atHome)for(CoinDrop coin:coinDrops)if(coin.visibleIn(cx,cy,sceneWidth,VIEW_H))drawList.add(coin);
        drawList.add(player);
        // [SECTION: DSA - SORTING] Ascending feet depth gives correct foreground overlap.
        drawList.sort(BY_DEPTH);
        // Keep lightning and afterimages behind the complete current character.
        DashEffects.draw(g,cx,cy);
        for(Drawable drawable:drawList){
            if(drawable instanceof World.Tree tree)tree.draw(g,cx,cy,alpha,player);
            else {
                drawable.draw(g,cx,cy,alpha);
                if(drawable==world.home.house)world.home.drawSign(g,cx,cy);
            }
        }
        if(outdoors)world.birds.draw(g,world.dayNight,cx,cy,sceneWidth,VIEW_H,time);
        boolean showPrompts=mode==Mode.PLAYING&&!readingStone&&!portalTransition.active()&&!world.home.crossing()&&!resting
                &&!dialogue.open()&&!bossDialogue.open()&&!inventoryOpen&&!smithShop.isOpen()&&mapZoom==0&&!journalOpen;
        if(showPrompts&&outdoors)world.palisade.drawPrompt(g,player,cx,cy,sceneWidth,VIEW_H);
        if(!atHome){
            Fx.draw(g,cx,cy);
            lighting.draw(g,world,player,visibleEnemies,villageWatch.guards(),cx,cy,alpha);
        }
        if(outdoors&&mode!=Mode.DEFEAT)for(Enemy enemy:enemies)
            if(enemy instanceof Sigbin creature)creature.drawOverlay(g,sceneWidth,VIEW_H);
        g.translate(margin,0);
        int uiCameraX=cx+margin;
        if(mode==Mode.DEFEAT){
            defeatScreen.draw(g,world.dayNight.label(),quests.bossesDefeated(),QuestLog.BOSSES.length);
        }else{
            if(showPrompts&&outdoors&&!world.home.byEntrance(player))drawVillagePrompts(g,uiCameraX,cy);
            drawHud(g);
            if(showPrompts){drawTerritoryStatus(g);drawActionPrompt(g);}
            if(mapZoom>0)drawMap(g);
            if(journalOpen)drawJournal(g);
            if(inventoryOpen)inventoryScreen.draw(g,player);
            if(smithShop.isOpen())smithShop.draw(g,player);
            if(debug)drawDiagnostics(g);
            if(dialogue.open())DialogueScreen.draw(g,dialogue,sideQuests);
            if(bossDialogue.open())BossDialogueScreen.draw(g,bossDialogue);
            portalTransition.draw(g,(int)Math.round(player.x)-uiCameraX,(int)Math.round(player.y)-cy-24);
            drawHomeFade(g);
            if(mode==Mode.PAUSED)pauseMenu.draw(g,titleMenu);
            else if(mode==Mode.VICTORY)StoryScreen.ending(g);
            else if(readingStone)StoryScreen.inscription(g,quests.done(QuestLog.STONE));
        }
    }
    // [BLOCK: FUNCTION] GamePanel.visible - Handle visible for GamePanel.
    private boolean visible(double x,double y,int cx,int cy,int width,int margin){
        return x>cx-margin&&x<cx+width+margin&&y>cy-margin&&y<cy+VIEW_H+margin;
    }
    private void drawActionPrompt(Graphics2D g){
        AgyuHome home=world.home;
        String prompt=null;
        if(home.byEntrance(player))prompt="E  Enter Agyu's home";
        else if(home.byExit(player))prompt="E  Leave";
        else if(home.byBed(player))prompt=world.dayNight.night()?"E  Sleep until dawn":"Rest here at night";
        else if(quests.done(QuestLog.BRIEFING)&&MainStory.byStone(player))prompt="E  Read the River Stone";
        if(prompt==null)return;
        g.setFont(BOLD);
        int width=g.getFontMetrics().stringWidth(prompt)+20;
        card(g,(VIEW_W-width)/2,265,width,21);
        center(g,prompt,279,CREAM);
    }

    private void drawHomeFade(Graphics2D g){
        double fade=Math.max(world.home.doorFade(),restFade);
        if(fade<=0)return;
        g.setColor(UiTheme.shade((int)Math.round(255*fade)));
        UiTheme.coverViewport(g);
        if(resting&&fade>.8){
            g.setFont(BOLD);
            center(g,"Sleeping until dawn",VIEW_H/2,GOLD);
        }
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
            if(!npc.available()||!visible(npc.x(),npc.y(),cx,cy,VIEW_W,40))continue;
            int x=(int)Math.round(npc.renderX(alpha))-cx,y=(int)Math.round(npc.renderY(alpha))-cy;
            if(npc==nearby){
                DialogueScreen.drawPrompt(g,npc,x,y-59);
                continue;
            }
            if(npc==elder&&story.needsElder()){
                DialogueScreen.drawQuestMark(g,x,y-67,true);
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
        if(sideQuests.status(SideQuests.Task.RIVER_WATCH)==SideQuests.Status.ACTIVE&&visible(bankX,bankY,cx,cy,VIEW_W,12))
            DialogueScreen.drawQuestMark(g,(int)bankX-cx,(int)bankY-cy-11,false);
    }
    // [BLOCK: FUNCTION] GamePanel.card - Handle card for GamePanel.
    private void card(Graphics2D g,int x,int y,int width,int height){
        g.setColor(new Color(UiTheme.WELL.getRed(),UiTheme.WELL.getGreen(),UiTheme.WELL.getBlue(),235));g.fillRect(x,y,width,height);
        g.setColor(UiTheme.BRASS);g.drawRect(x,y,width,height);
    }
    // [BLOCK: FUNCTION] GamePanel.text - Handle text for GamePanel.
    private void text(Graphics2D g,String text,int x,int y,Color color){g.setColor(color);g.drawString(text,x,y);}
    // [BLOCK: FUNCTION] GamePanel.center - Handle center for GamePanel.
    private void center(Graphics2D g,String text,int y,Color color){
        text(g,text,(VIEW_W-g.getFontMetrics().stringWidth(text))/2,y,color);
    }
    // [BLOCK: FUNCTION] GamePanel.vitalBar - Handle vital bar for GamePanel.
    private void vitalBar(Graphics2D g,int x,int y,int width,int height,double ratio,Color fill,Color shine){
        g.setColor(INK);g.fillRect(x-1,y-1,width+2,height+2);
        g.setColor(UiTheme.PANEL_LIGHT);g.fillRect(x,y,width,height);
        int filled=(int)Math.round(width*Math.max(0,Math.min(1,ratio)));
        g.setColor(fill);g.fillRect(x,y,filled,height);
        if(filled>0){g.setColor(shine);g.fillRect(x,y,filled,2);}
    }
    // [BLOCK: FUNCTION] GamePanel.drawHud - Render draw hud using the current graphics state.
    private void drawHud(Graphics2D g){
        int margin=(buffer.getWidth()-VIEW_W)/2;
        g.translate(-margin,0);
        g.setFont(SMALL);
        text(g,"HEALTH",19,22,INK);text(g,"HEALTH",18,21,CREAM);
        vitalBar(g,HUD_VITAL_X,13,HUD_VITAL_WIDTH,10,player.health()/(double)player.maxHealth(),new Color(0x69C833),new Color(0xC3F578));
        text(g,"ENERGY",19,38,INK);text(g,"ENERGY",18,37,CREAM);
        vitalBar(g,HUD_VITAL_X,29,HUD_VITAL_WIDTH,10,player.energy()/player.maxEnergy(),new Color(player.energyExhausted()?0xAD6925:0xED9C23),new Color(0xFFE07B));
        text(g,"SHIELD",19,54,INK);text(g,"SHIELD",18,53,CREAM);
        vitalBar(g,HUD_VITAL_X,45,HUD_VITAL_WIDTH,10,player.protection()/(double)player.maxProtection(),new Color(0x22A9EB),new Color(0x8CEDFF));
        text(g,"COINS "+player.coins(),192,22,INK);text(g,"COINS "+player.coins(),191,21,GOLD);
        drawTimeOfDay(g);
        g.translate(2*margin,0);
        if(mapZoom==0){
            Rectangle frame=MapScreen.MINI_FRAME,map=MapScreen.MINI;
            card(g,frame.x,frame.y,frame.width,frame.height);
            boolean inHall=TankPortal.roomIndex(player.x,player.y)>=0;
            boolean atHome=AgyuHome.contains(player.x,player.y);
            text(g,atHome?"HOME":inHall?"BOSS HALL":world.forest.contains(player.x,player.y)?"FOREST":"VILLAGE",frame.x+8,21,GOLD);
            text(g,"[M]",frame.x+79,21,MUTED);
            g.setColor(UiTheme.BRASS);g.drawRect(map.x-1,map.y-1,map.width+2,map.height+2);
            villageMap.draw(g,player,quests,map.x,map.y,map.width,map.height,alpha,false,villageWatch.alarmGate(world));
            drawStoryTask(g,frame);
        }
        g.translate(-margin,0);
        drawBossHealth(g);
        String raidNotice=villageWatch.notice(player,world);
        if(raidNotice!=null){
            int width=g.getFontMetrics().stringWidth(raidNotice)+18;
            card(g,(VIEW_W-width)/2,160,width,20);
            center(g,raidNotice,174,GOLD);
        }
        if(!inventoryOpen&&!smithShop.isOpen()&&!dialogue.open()&&!bossDialogue.open())HotbarHud.draw(g,player,VIEW_W,VIEW_H);
    }

    private void drawStoryTask(Graphics2D g,Rectangle minimap){
        int right=minimap.x+minimap.width-3,y=minimap.y+minimap.height+10;
        g.setFont(TASK_LABEL);
        taskLine(g,story.progress(),right,y,taskNotice>0?GOLD:MUTED);
        g.setFont(TASK_TEXT);
        taskLine(g,story.task,right,y+10,CREAM);
        g.setFont(TASK_LABEL);
        int room=TankPortal.roomIndex(player.x,player.y);
        String detail=story.guidance(world,elder,room,room>=0&&forestEncounters.territories().get(room).defeated());
        taskLine(g,detail,right,y+19,MUTED);
        g.setFont(SMALL);
    }

    private void taskLine(Graphics2D g,String label,int right,int y,Color color){
        int x=right-g.getFontMetrics().stringWidth(label);
        text(g,label,x+1,y+1,INK);
        text(g,label,x,y,color);
    }
    // [BLOCK: WORLD CLOCK HUD] GamePanel.drawTimeOfDay - Show a compact numbered phase and next-change countdown below the resource bars.
    private void drawTimeOfDay(Graphics2D g){
        DayNightCycle cycle=world.dayNight;Color color=cycle.night()?CREAM:GOLD;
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
        String name=nearest.bossName()+(nearest.state()==ArenaBoss.State.SUMMON?"  /  SUMMONING":"");
        int tx=(VIEW_W-g.getFontMetrics().stringWidth(name))/2;
        int barY=bossDialogue.open()?207:VIEW_H-84;
        text(g,name,tx+1,barY-5,INK);text(g,name,tx,barY-6,CREAM);
        vitalBar(g,VIEW_W/2-100,barY,200,8,nearest.health()/(double)nearest.maxHealth(),GOLD,CREAM);
        String ally=nearest.allyName();
        if(ally!=null&&!bossDialogue.open()){
            g.setFont(SMALL);
            center(g,ally,barY-16,CREAM);
        }
    }

    // [BLOCK: FUNCTION] GamePanel.drawMap - Render draw map using the current graphics state.
    private void drawMap(Graphics2D g){
        MapScreen.drawFrame(g,mapZoom);
        Rectangle map=MapScreen.mapBounds(mapZoom);
        MapScreen.rim(g,map);
        boolean showLabels=mapZoom>=.75;
        villageMap.draw(g,player,quests,map.x,map.y,map.width,map.height,alpha,showLabels,villageWatch.alarmGate(world));
        if(!showLabels)return;
        if(hint)villageMap.drawRoute(g,map,path);
        Point target=story.target(world,elder);
        if(target!=null)villageMap.drawQuestPin(g,map.x,map.y,map.width,map.height,
                (target.x+.5)*World.T,(target.y+.5)*World.T);
        for(SideQuests.Task task:SideQuests.TASKS){
            String npcId=sideQuests.targetNpc(task);
            if(npcId!=null){
                for(Npc npc:npcs)if(npcId.equals(npc.id()))
                    villageMap.drawQuestPin(g,map.x,map.y,map.width,map.height,npc.x(),npc.y());
            }else if(task==SideQuests.Task.RIVER_WATCH&&sideQuests.status(task)==SideQuests.Status.ACTIVE){
                villageMap.drawQuestPin(g,map.x,map.y,map.width,map.height,(MountainRiver.VIEWING_BANK_COL+.5)*World.T,
                        (MountainRiver.VIEWING_BANK_ROW+.5)*World.T);
            }
        }
    }
    // [BLOCK: FUNCTION] GamePanel.drawJournal - Render draw journal using the current graphics state.
    private void drawJournal(Graphics2D g){
        g.setColor(UiTheme.shade(145));UiTheme.coverViewport(g);
        card(g,28,35,424,285);g.setFont(BOLD);center(g,"AGYU'S JOURNAL",56,GOLD);
        text(g,"MAIN QUEST",47,81,GOLD);text(g,"SIDE QUESTS",251,81,GOLD);
        g.setColor(UiTheme.BRASS_DARK);g.drawLine(237,71,237,181);g.drawLine(47,192,432,192);
        g.setFont(SMALL);int y=104;
        for(MainStory chapter:MainStory.CHAPTERS){
            text(g,(quests.done(chapter.questId)?"[x] ":"[ ] ")+chapter.task,47,y,story==chapter?GOLD:CREAM);y+=14;
        }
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
}
