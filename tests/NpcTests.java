/* FILE PURPOSE: REGRESSION TEST | NPC sprite caches, occupations, patrols, conversations, pause/focus and restart.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Real NPC movement, art, conversations, pause handling and interaction at the plain village spawn. */
public final class NpcTests {
    private static final Canvas SOURCE=new Canvas();
    private static final double DT=1.0/60;
    private static int checks;
    // [BLOCK: TEST HELPER] NpcTests.NpcTests - Prevent instances of this test/helper class.
    private NpcTests(){}
    // [BLOCK: TEST HELPER] NpcTests.main - Entry point for this regression suite.
    public static void main(String[] args)throws Exception{Assets.load();System.out.println("NPC checks passed: "+run());}
    // [BLOCK: TEST HELPER] NpcTests.run - Handle run for NpcTests.
    static int run()throws Exception{
        checks=0;art();patrols();dialogue();render();session();sideQuests();Fx.clear();return checks;
    }
    // [BLOCK: TEST HELPER] NpcTests.art - Handle art for NpcTests.
    private static void art(){
        Set<Long> portraits=new HashSet<>();
        for(int role=0;role<6;role++){
            Npc.Sprites sprites=RpgArt.npc(role);Set<Long> facings=new HashSet<>(),work=new HashSet<>();
            BufferedImage portrait=sprites.portrait();
            check(portrait==sprites.portrait()&&portrait.getHeight()>=100&&portrait.getColorModel().hasAlpha(),
                    "NPC portrait is not a cached cutout");
            check(portraits.add(hash(portrait)),"Distinct occupations share the same portrait");
            for(int frame=0;frame<8;frame++){
                BufferedImage raw=RpgArt.npcFrame(role,frame);int foot=0;
                for(int x=0;x<raw.getWidth();x++)if((raw.getRGB(x,63)>>>24)>128)foot++;
                check(foot>0,"NPC feet drift off the shared ground baseline");
            }
            for(Player.Dir dir:Player.Dir.values()){
                for(Npc.Action action:Npc.Action.values()){
                    BufferedImage image=sprites.frame(dir,action,0);
                    check(image!=null&&image.getWidth()==112&&image.getHeight()==64&&image.getColorModel().hasAlpha(),"Invalid NPC canvas");
                    check(image==sprites.frame(dir,action,0),"NPC images recreated during animation");
                }
                facings.add(hash(sprites.frame(dir,Npc.Action.IDLE,0)));
            }
            for(double t:new double[]{0,.13,.26,.39,.52,.65})work.add(hash(sprites.frame(Player.Dir.RIGHT,Npc.Action.WORK,t)));
            check(facings.size()>=3,"NPC facing poses missing");check(work.size()>=2,"Worker animation is static");
        }
    }
    // [BLOCK: TEST HELPER] NpcTests.patrols - Handle patrols for NpcTests.
    private static void patrols(){
        World world=new World(7);int c=World.col(World.SPAWN_X),r=World.row(World.SPAWN_Y);
        List<Point> route=List.of(new Point(c-1,r),new Point(c+1,r),new Point(c+1,r+1),new Point(c-1,r+1));
        for(Point point:route)check(world.walkable(point.x,point.y),"Patrol fixture blocked");
        Npc walker=new Npc("walker","Walker",Npc.Role.VILLAGER,World.SPAWN_X,World.SPAWN_Y,RpgArt.npc(0),route,"Hello.");
        double moved=0;
        for(int i=0;i<600;i++){
            walker.savePrev();walker.update(DT,world);moved=Math.max(moved,Math.hypot(walker.x()-World.SPAWN_X,walker.y()-World.SPAWN_Y));
            check(!world.blocked(walker.feetBox())&&walker.x()>=(c-.5)*World.T-1e-6&&walker.x()<=(c+1.5)*World.T+1e-6
                    &&walker.y()>=(r+.5)*World.T-1e-6&&walker.y()<=(r+1.5)*World.T+1e-6,"Patrol escaped safe route");
        }
        check(moved>20&&walker.animationTime()>9.9,"Villager never walked");
        Npc smith=new Npc("smith","Smith",Npc.Role.SMITH,World.SPAWN_X,World.SPAWN_Y,RpgArt.npc(2),route,"Hello.");
        for(int i=0;i<600;i++)smith.update(DT,world);
        check(smith.x()==World.SPAWN_X&&smith.y()==World.SPAWN_Y&&smith.action()==Npc.Action.WORK,"Worker left station");
        List<Npc> population=NpcPopulation.create(world);Set<String> ids=new HashSet<>();EnumSet<Npc.Role> roles=EnumSet.noneOf(Npc.Role.class);
        check(population.size()>=8,"Population missing");
        for(Npc npc:population){check(ids.add(npc.id()),"Duplicate NPC");roles.add(npc.role());}
        check(roles.containsAll(EnumSet.of(Npc.Role.FARMER,Npc.Role.WEAVER,Npc.Role.SMITH,Npc.Role.FISHER,Npc.Role.VENDOR,Npc.Role.ELDER)),"Missing occupation");
        for(int i=0;i<600;i++)for(Npc npc:population){npc.savePrev();npc.update(DT,world);check(!world.blocked(npc.feetBox()),"NPC entered an obstacle or river");}
    }
    // [BLOCK: TEST HELPER] NpcTests.dialogue - Handle dialogue for NpcTests.
    private static void dialogue(){
        World world=new World(7);Npc npc=new Npc("neighbor","Neighbor",Npc.Role.ELDER,World.SPAWN_X,World.SPAWN_Y,RpgArt.npc(5),List.of(),"First.","Second.");
        Player player=new Player(npc.x()+20,npc.y());
        check(npc.canTalk(player),"Nearby player could not speak to the villager");
        npc.facePlayer(player);
        check(npc.direction()==Player.Dir.RIGHT&&npc.action()==Npc.Action.IDLE,"Speaker did not face Agyu");
        SideQuests quests=new SideQuests(new QuestLog());VillageDialogue dialogue=new VillageDialogue();
        dialogue.open(npc,quests);
        check(dialogue.open()&&dialogue.lines().equals(List.of("First."))&&!dialogue.fullyRevealed(),"Conversation did not start typing");
        dialogue.confirm(quests,player);
        check(dialogue.lines().equals(List.of("First."))&&dialogue.fullyRevealed(),"Early confirm skipped the current line");
        dialogue.confirm(quests,player);
        check(dialogue.lines().equals(List.of("Second."))&&!dialogue.fullyRevealed(),"Dialogue failed to advance");
        dialogue.tick(10);
        check(dialogue.confirm(quests,player)==VillageDialogue.Result.LEAVE,"Final line did not offer to leave");
        for(Player.State state:new Player.State[]{Player.State.HURT,Player.State.ATTACK,Player.State.DASH}){
            player.state=state;check(!npc.canTalk(player),"Combat state allowed talking");
        }
        player.state=Player.State.IDLE;KeyHandler keys=new KeyHandler();press(keys,KeyEvent.VK_SPACE);
        player.update(DT,keys.poll(),world,List.of());check(player.airborne()&&!npc.canTalk(player),"Air conversation allowed");
        Player dead=new Player(npc.x()+20,npc.y());dead.damage(100,0,0);check(!npc.canTalk(dead),"Dead player talked");Fx.clear();
        check(!npc.canTalk(new Player(npc.x()+150,npc.y())),"Distant player could talk");
    }
    // [BLOCK: TEST HELPER] NpcTests.render - Handle render for NpcTests.
    private static void render()throws Exception{
        Npc npc=new Npc("render","Village Weaver",Npc.Role.WEAVER,100,110,RpgArt.npc(1),List.of(),"These woven mats are made with care. Welcome to our village.");
        SideQuests quests=new SideQuests(new QuestLog());VillageDialogue dialogue=new VillageDialogue();
        dialogue.open(npc,quests);dialogue.tick(.43);
        int letters=dialogue.visibleCharacters();double time=npc.animationTime();
        BufferedImage image=new BufferedImage(GamePanel.VIEW_W,GamePanel.VIEW_H,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        try{
            g.translate(2,3);g.clipRect(0,0,250,210);g.setColor(Color.MAGENTA);g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,.37f));
            g.setStroke(new BasicStroke(3));g.setFont(new Font("Serif",Font.BOLD,12));
            AffineTransform t=g.getTransform();Rectangle clip=g.getClipBounds();Composite comp=g.getComposite();Stroke stroke=g.getStroke();Font font=g.getFont();Color color=g.getColor();
            npc.draw(g,0,0,.5);DialogueScreen.draw(g,dialogue,quests);
            check(g.getTransform().equals(t)&&g.getClipBounds().equals(clip)&&g.getComposite().equals(comp)
                    &&g.getStroke().equals(stroke)&&g.getFont().equals(font)&&g.getColor().equals(color),"NPC drawing leaked graphics state");
        }finally{g.dispose();}
        check(npc.animationTime()==time&&dialogue.visibleCharacters()==letters&&dialogue.open(),"Painting advanced dialogue state");
    }
    // [BLOCK: TEST HELPER] NpcTests.session - Handle session for NpcTests.
    private static void session()throws Exception{
        GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);((List<?>)field(panel,"enemies")).clear();
        List<Npc> npcs=npcs(panel);check(npcs.size()>=8,"Panel population missing");long[] initial=snapshot(npcs);
        for(int i=0;i<20;i++)panel.update(DT);check(!Arrays.equals(initial,snapshot(npcs)),"NPC clocks frozen in play");
        tap(panel,KeyEvent.VK_P);long[] frozen=snapshot(npcs);for(int i=0;i<10;i++)panel.update(DT);check(Arrays.equals(frozen,snapshot(npcs)),"Pause advanced NPCs");
        tap(panel,KeyEvent.VK_ENTER);panel.update(DT);check(!Arrays.equals(frozen,snapshot(npcs)),"Resume failed");
        tap(panel,KeyEvent.VK_M);frozen=snapshot(npcs);for(int i=0;i<10;i++)panel.update(DT);check(Arrays.equals(frozen,snapshot(npcs)),"Map advanced NPCs");tap(panel,KeyEvent.VK_M);
        press(panel.keys,KeyEvent.VK_E);press(panel.keys,KeyEvent.VK_SHIFT);
        for(FocusListener listener:panel.getFocusListeners())listener.focusLost(new FocusEvent(panel,FocusEvent.FOCUS_LOST));
        frozen=snapshot(npcs);for(int i=0;i<10;i++)panel.update(DT);KeyHandler.Input input=panel.keys.poll();
        check(Arrays.equals(frozen,snapshot(npcs))&&!input.run&&!input.pressed(KeyHandler.INTERACT),"Focus handling failed");tap(panel,KeyEvent.VK_ENTER);
        Fx.hitStop=.04;frozen=snapshot(npcs);panel.update(DT);panel.update(DT);check(Arrays.equals(frozen,snapshot(npcs)),"Hit-stop advanced NPCs");
        for(int i=0;i<3;i++)panel.update(DT);check(!Arrays.equals(frozen,snapshot(npcs)),"NPCs stuck after hit-stop");
        Player player=(Player)field(panel,"player");Npc smith=npcs.get(1);player.x=player.px=smith.x()+20;player.y=player.py=smith.y();
        player.state=Player.State.IDLE;player.vx=player.vy=0;Fx.clear();tap(panel,KeyEvent.VK_E);
        VillageDialogue dialogue=(VillageDialogue)field(panel,"dialogue");
        SmithShop shop=(SmithShop)field(panel,"smithShop");
        check(dialogue.speaker()==smith&&!shop.isOpen(),"Actual E did not start the Village Smith conversation");
        clickChoice(panel,VillageDialogue.Choice.TRADE);
        check(shop.isOpen()&&!dialogue.open(),"Trade did not open the smith shop");
        press(panel.keys,KeyEvent.VK_E);panel.update(DT);check(!shop.isOpen(),"Fresh E failed to close the smith shop");
        for(int i=0;i<20;i++)panel.update(DT);check(!shop.isOpen(),"Held E repeatedly reopened the smith shop");
        panel.keys.clear();
        player.x=player.px=World.SPAWN_X;player.y=player.py=World.SPAWN_Y;player.state=Player.State.IDLE;player.vx=player.vy=0;
        Npc neighbor=npcs.get(0);set(neighbor,"x",World.SPAWN_X+16);set(neighbor,"y",World.SPAWN_Y);neighbor.px=neighbor.x();neighbor.py=neighbor.y();
        Fx.clear();tap(panel,KeyEvent.VK_E);check(dialogue.speaker()==neighbor,"A retired home beacon intercepted NPC interaction");
        tap(panel,KeyEvent.VK_ESCAPE);
        check(!dialogue.open()&&field(panel,"mode")==GamePanel.Mode.PLAYING,"Esc paused the world instead of closing the conversation");
        player.damage(100,0,0);Fx.clear();panel.update(DT);
        tap(panel,KeyEvent.VK_R);List<Npc> restarted=npcs(panel);
        check(restarted.size()==npcs.size()&&Arrays.equals(initial,snapshot(restarted)),"Restart retained NPC state");
        check(!dialogue.open(),"Restart retained dialogue");Fx.clear();
    }

    // [BLOCK: SIDE QUEST INTEGRATION] Use real NPC interaction, clicks, defeat events, travel and journal state.
    @SuppressWarnings("unchecked")
    private static void sideQuests()throws Exception{
        GamePanel panel=new GamePanel(null,null,new AudioSettings(),()->7L);
        panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);
        Player player=(Player)field(panel,"player");World world=(World)field(panel,"world");
        List<Enemy> enemies=(List<Enemy>)field(panel,"enemies");
        SideQuests quests=(SideQuests)field(panel,"sideQuests");
        VillageDialogue dialogue=(VillageDialogue)field(panel,"dialogue");
        SideQuests.Task roads=SideQuests.Task.SAFE_ROADS,cord=SideQuests.Task.FORGE_CORD,river=SideQuests.Task.RIVER_WATCH;
        defeat(panel,enemies,new WildBoar(player.x+140,player.y+140,-1),player);
        check(quests.status(roads)==SideQuests.Status.OFFERED,"Pre-acceptance activity started a side quest");

        visit(panel,player,"elder");
        long[] before=snapshot(npcs(panel));double time=world.dayNight.phaseSeconds(),x=player.x,y=player.y;
        press(panel.keys,KeyEvent.VK_D);press(panel.keys,KeyEvent.VK_J);press(panel.keys,KeyEvent.VK_E);
        for(int i=0;i<140;i++)panel.update(DT);
        check(Arrays.equals(before,snapshot(npcs(panel)))&&time==world.dayNight.phaseSeconds()
                &&player.x==x&&player.y==y&&player.state!=Player.State.ATTACK,"Dialogue leaked movement, combat or time");
        check(dialogue.open()&&dialogue.fullyRevealed(),"Conversation did not wait for the player's next input");
        panel.keys.clear();
        view(panel,"npc-dialogue");
        clickChoice(panel,VillageDialogue.Choice.SIDE_QUEST);
        check(dialogue.quest()==roads&&roads.reward.coins()==12,"Elder's offer omitted the quest/reward");
        dialogue.reveal();view(panel,"side-quest");
        tap(panel,KeyEvent.VK_ENTER);
        check(quests.status(roads)==SideQuests.Status.OFFERED&&dialogue.quest()==null,"Default Enter accepted an optional quest");
        clickChoice(panel,VillageDialogue.Choice.SIDE_QUEST);
        tap(panel,KeyEvent.VK_LEFT);
        tap(panel,KeyEvent.VK_ENTER);
        check(quests.status(roads)==SideQuests.Status.OFFERED&&dialogue.fullyRevealed(),"First Enter should reveal the offer");
        tap(panel,KeyEvent.VK_ENTER);
        check(quests.status(roads)==SideQuests.Status.ACTIVE&&quests.summary(roads).endsWith("0/3"),"Keyboard acceptance counted old defeats");
        tap(panel,KeyEvent.VK_ESCAPE);
        defeat(panel,enemies,new Wolf(player.x+140,player.y+140),player);
        check(quests.summary(roads).endsWith("0/3"),"A wolf counted toward the boar task");
        for(int i=0;i<3;i++)defeat(panel,enemies,new WildBoar(player.x+140,player.y+140,-1),player);
        check(quests.status(roads)==SideQuests.Status.READY,"Three real boar defeat events did not complete the task");
        turnIn(panel,player,quests,roads);

        visit(panel,player,"weaver");
        check(!dialogue.choices().contains(VillageDialogue.Choice.PICK_UP),"The weaver offered cord before the smith quest");
        tap(panel,KeyEvent.VK_ESCAPE);
        accept(panel,player,quests,cord);
        visit(panel,player,"weaver");
        clickChoice(panel,VillageDialogue.Choice.PICK_UP);
        check(quests.status(cord)==SideQuests.Status.READY,"Weaver conversation did not give the smith's cord");
        tap(panel,KeyEvent.VK_ESCAPE);
        turnIn(panel,player,quests,cord);

        accept(panel,player,quests,river);
        tap(panel,KeyEvent.VK_M);view(panel,"side-quest-map");tap(panel,KeyEvent.VK_M);
        int bankCol=MountainRiver.VIEWING_BANK_COL,bankRow=MountainRiver.VIEWING_BANK_ROW;
        ForestTests.openGates(world);
        check(!Pathfinder.find(world,World.col(player.x),World.row(player.y),bankCol,bankRow).isEmpty(),
                "The fisher's marked bank is unreachable");
        player.x=(bankCol+.5)*World.T;player.y=(bankRow+.5)*World.T;
        // The fixture teleports onto a bank that can overlap a randomly spawned boar.
        player.invincible=1;
        panel.update(DT);
        check(quests.status(river)==SideQuests.Status.READY,"Visiting the marked bank did not update the fisher quest");
        turnIn(panel,player,quests,river);
        tap(panel,KeyEvent.VK_TAB);view(panel,"side-quest-journal");tap(panel,KeyEvent.VK_TAB);
        check(!((QuestLog)field(panel,"quests")).done("forest"),"Optional quests incorrectly completed the main quest");
        buyUpgradesWithEarnedCoins(panel,player,enemies);
        panel.reset();
        check(((SideQuests)field(panel,"sideQuests")).status(roads)==SideQuests.Status.OFFERED&&!dialogue.open(),
                "New Game kept a previous run's quest state");
    }

    private static void buyUpgradesWithEarnedCoins(GamePanel panel,Player player,List<Enemy> enemies)throws Exception{
        check(player.coins()==38,"Three optional quests did not fund the expected 38 coins from a fresh wallet");
        // The quest rewards plus 23 forest boars cover all four upgrades before the boss quests.
        List<Enemy> boars=enemies.stream().filter(enemy->enemy instanceof WildBoar&&enemy.alive()).limit(23).toList();
        check(boars.size()==23,"The forest fixture lacks enough ordinary enemies for the economy test");
        player.invincible=30;
        for(Enemy boar:boars){
            player.arriveAt(boar.x,boar.y,Player.Dir.DOWN);
            int expected=player.coins()+boar.coinReward();
            boar.damage(boar.health(),player.x,player.y);
            Fx.clear();
            for(int tick=0;tick<60&&player.coins()<expected;tick++)panel.update(DT);
        }
        check(player.coins()==107,"Ordinary defeat drops and quest rewards did not yield 107 coins");
        visit(panel,player,"smith");
        clickChoice(panel,VillageDialogue.Choice.TRADE);
        SmithShop shop=(SmithShop)field(panel,"smithShop");
        check(shop.isOpen(),"The smith did not open trading after the player earned coins");
        for(int offer=0;offer<4;offer++){
            tap(panel,KeyEvent.VK_1+offer);
            SmithShop.Offer item=shop.offer(offer);
            int balance=player.coins();
            tap(panel,KeyEvent.VK_ENTER);
            check(player.coins()==balance-item.price&&player.equipment().owns(item.gear,item.level),
                    "Earned coins did not buy "+item.level+" "+item.gear);
        }
        check(player.coins()==2,"The smith should charge 105 coins for the four upgrades");
        tap(panel,KeyEvent.VK_ESCAPE);
    }

    private static void accept(GamePanel panel,Player player,SideQuests quests,SideQuests.Task task)throws Exception{
        visit(panel,player,task.giverId);
        clickChoice(panel,VillageDialogue.Choice.SIDE_QUEST);
        clickChoice(panel,VillageDialogue.Choice.ACCEPT);
        check(quests.status(task)==SideQuests.Status.ACTIVE,"Click did not accept "+task.title);
        tap(panel,KeyEvent.VK_ESCAPE);
    }

    private static void turnIn(GamePanel panel,Player player,SideQuests quests,SideQuests.Task task)throws Exception{
        visit(panel,player,task.giverId);
        clickChoice(panel,VillageDialogue.Choice.SIDE_QUEST);
        int coins=player.coins(),potions=player.inventory().count(task.reward.potion());
        clickChoice(panel,VillageDialogue.Choice.CLAIM);
        check(quests.status(task)==SideQuests.Status.CLAIMED&&player.coins()==coins+task.reward.coins()
                &&player.inventory().count(task.reward.potion())==potions+1,"Reward was not paid exactly once for "+task.title);
        check(!quests.claim(task,task.giverId,player),"A claimed quest paid twice");
        tap(panel,KeyEvent.VK_ESCAPE);
    }

    private static void defeat(GamePanel panel,List<Enemy> enemies,Enemy enemy,Player player){
        enemies.add(enemy);enemy.damage(100,player.x,player.y);Fx.clear();panel.update(DT);
    }

    private static void visit(GamePanel panel,Player player,String id)throws Exception{
        Npc npc=npcs(panel).stream().filter(n->n.id().equals(id)).findFirst().orElseThrow();
        World world=(World)field(panel,"world");
        boolean found=false;
        for(Point step:List.of(new Point(14,0),new Point(-14,0),new Point(0,14),new Point(0,-14))){
            player.x=npc.x()+step.x;player.y=npc.y()+step.y;
            if(!world.blocked(player.feetBox())){found=true;break;}
        }
        check(found,"Could not stand near "+id);
        player.vx=player.vy=0;
        player.savePrev();Fx.clear();
        for(String name:new String[]{"camX","prevCamX"})set(panel,name,player.x-GamePanel.VIEW_W/2.0);
        for(String name:new String[]{"camY","prevCamY"})set(panel,name,player.y-GamePanel.VIEW_H/2.0-20);
        tap(panel,KeyEvent.VK_E);
        check(((VillageDialogue)field(panel,"dialogue")).speaker()==npc,"Could not visit "+id);
    }

    private static void clickChoice(GamePanel panel,VillageDialogue.Choice choice)throws Exception{
        VillageDialogue dialogue=(VillageDialogue)field(panel,"dialogue");
        int index=dialogue.choices().indexOf(choice);
        check(index>=0,"Dialogue lacks "+choice.label);
        Rectangle button=DialogueScreen.choiceBounds(index,dialogue.choices().size());
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_PRESSED,0,0,
                (int)button.getCenterX()*2,(int)button.getCenterY()*2,1,false,MouseEvent.BUTTON1));
        panel.update(DT);
    }

    private static void view(GamePanel panel,String name)throws Exception{
        BufferedImage image=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        try{panel.paint(g);}finally{g.dispose();}
        check(ImageIO.write(image,"png",new File("build/preview-"+name+".png")),"Preview failed: "+name);
    }
    // [BLOCK: TEST HELPER] NpcTests.snapshot - Handle snapshot for NpcTests.
    private static long[] snapshot(List<Npc> npcs){
        long[] result=new long[npcs.size()*4];int i=0;
        for(Npc n:npcs){result[i++]=n.id().hashCode();result[i++]=Double.doubleToLongBits(n.x());result[i++]=Double.doubleToLongBits(n.y());result[i++]=Double.doubleToLongBits(n.animationTime());}return result;
    }
    // [BLOCK: TEST HELPER] NpcTests.hash - Handle hash for NpcTests.
    private static long hash(BufferedImage image){long result=1;for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)result=result*31+image.getRGB(x,y);return result;}
    // [BLOCK: TEST HELPER] NpcTests.npcs - Handle npcs for NpcTests.
    @SuppressWarnings("unchecked") private static List<Npc> npcs(GamePanel panel)throws Exception{return (List<Npc>)field(panel,"npcs");}
    // [BLOCK: TEST HELPER] NpcTests.field - Handle field for NpcTests.
    private static Object field(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    // [BLOCK: TEST HELPER] NpcTests.set - Handle set for NpcTests.
    private static void set(Object o,String name,double value)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.setDouble(o,value);}
    // [BLOCK: TEST HELPER] NpcTests.tap - Handle tap for NpcTests.
    private static void tap(GamePanel p,int key){press(p.keys,key);p.update(DT);p.keys.keyReleased(new KeyEvent(SOURCE,KeyEvent.KEY_RELEASED,0,0,key,KeyEvent.CHAR_UNDEFINED));}
    // [BLOCK: TEST HELPER] NpcTests.press - Handle press for NpcTests.
    private static void press(KeyHandler keys,int key){keys.keyPressed(new KeyEvent(SOURCE,KeyEvent.KEY_PRESSED,0,0,key,KeyEvent.CHAR_UNDEFINED));}
    // [BLOCK: TEST HELPER] NpcTests.check - Handle check for NpcTests.
    private static void check(boolean valid,String message){checks++;if(!valid)throw new AssertionError(message);}
}
