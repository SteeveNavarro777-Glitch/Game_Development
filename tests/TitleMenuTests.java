/* FILE PURPOSE: REGRESSION TEST | Gold title pages, navigation, settings and loading presentation. */
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

final class TitleMenuTests {
    private static int checks;
    private TitleMenuTests(){}

    static int run() throws Exception {
        checks=0;
        TitleMenu menu=new TitleMenu();
        check(menu.update(input(KeyHandler.START),1.0/60)==TitleMenu.Action.NEW_GAME,
                "Enter no longer starts New Game from the default title option");
        check(menu.click(300,174)==TitleMenu.Action.NONE,"Continue started an empty session");
        menu.open(true);
        check(menu.click(300,174)==TitleMenu.Action.CONTINUE,"Continue button hit area failed");
        menu.click(300,209);
        menu.click(247,131);
        check(menu.settings().master()==25&&menu.settings().music()==100,"Master slider changed the wrong setting");
        menu.click(282,179);
        check(menu.settings().music()==50,"Music slider did not change its percentage");
        menu.update(input(KeyHandler.MENU_RIGHT),0);
        check(menu.settings().music()==55,"Keyboard could not adjust the focused slider");
        menu.click(310,223);
        check(!menu.settings().effects()&&menu.settings().music()==55,"Effects control changed the music setting");
        preview(menu,"settings");
        menu.click(401,65);
        menu.click(300,243);preview(menu,"controls");menu.click(62,100);
        menu.click(300,277);preview(menu,"credits");menu.update(input(KeyHandler.PAUSE),0);
        menu.click(300,311);preview(menu,"exit");
        check(menu.update(input(KeyHandler.START),0)==TitleMenu.Action.NONE,"Exit confirmation does not default to No");
        menu.click(300,311);
        check(menu.click(304,226)==TitleMenu.Action.NONE,"Exit No did not cancel confirmation");
        menu.click(300,311);
        check(menu.click(171,226)==TitleMenu.Action.EXIT,"Exit Yes did not return the exit action");
        menu.click(67,104);
        menu.beginLoading();menu.update(input(0),.25);preview(menu,"loading");
        check(menu.update(input(KeyHandler.PAUSE),0)==TitleMenu.Action.NONE,"Escape interrupted the loading animation");
        new AudioSettings().applyEffects();

        GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);
        click(panel,300,143);
        check(((GamePanel.Mode)read(panel,"mode"))==GamePanel.Mode.TITLE,"Mouse start bypassed loading");
        panel.update(TitleMenu.LOADING_SECONDS);
        check(read(panel,"mode")==GamePanel.Mode.PLAYING,"Mouse New Game did not reach gameplay");
        Player player=(Player)read(panel,"player");
        int startingCoins=player.coins();
        check(startingCoins==0,"New Game did not open with zero coins");
        player.addCoins(42);
        tap(panel,KeyEvent.VK_ESCAPE);tap(panel,KeyEvent.VK_T);
        check(read(panel,"mode")==GamePanel.Mode.TITLE,"Pause to title did not return to the menu");
        tap(panel,KeyEvent.VK_ENTER);panel.update(TitleMenu.LOADING_SECONDS);
        check(read(panel,"mode")==GamePanel.Mode.PLAYING&&read(panel,"player")==player&&player.coins()==startingCoins+42,
                "Continue replaced the current adventure");
        tap(panel,KeyEvent.VK_ESCAPE);tap(panel,KeyEvent.VK_T);
        click(panel,300,143);panel.update(TitleMenu.LOADING_SECONDS);
        check(read(panel,"mode")==GamePanel.Mode.PLAYING&&read(panel,"player")!=player&&((Player)read(panel,"player")).coins()==startingCoins,
                "New Game resumed the previous adventure");
        pauseAndSave();
        return checks;
    }

    @SuppressWarnings("unchecked")
    private static void pauseAndSave()throws Exception{
        Path save=Files.createTempFile(Path.of("build"),"pause-test-",".save");
        try{
            Files.delete(save);
            GamePanel panel=new GamePanel(null,save);
            panel.setSize(GamePanel.W,GamePanel.H);
            startGame(panel);
            Player player=(Player)read(panel,"player");
            World world=(World)read(panel,"world");
            QuestLog quests=(QuestLog)read(panel,"quests");
            SideQuests tasks=(SideQuests)read(panel,"sideQuests");
            ForestEncounters forest=(ForestEncounters)read(panel,"forestEncounters");
            List<Enemy> enemies=(List<Enemy>)read(panel,"enemies");
            List<CoinDrop> drops=(List<CoinDrop>)read(panel,"coinDrops");
            // One Rare shield purchase leaves the former defense balance in the save.
            player.addCoins(220);
            player.damage(2,player.x-30,player.y);
            Fx.clear();
            player.buyUpgrade(EquipmentLoadout.Gear.SHIELD,EquipmentLoadout.Level.RARE,20);
            player.equipGear(8,Inventory.Item.SHIELD,EquipmentLoadout.Level.RARE);
            player.hotbar().select(8);
            player.inventory().add(Inventory.Item.HEALTH_POTION,5);
            quests.finish(QuestLog.BRIEFING);quests.finish(QuestLog.STONE);
            quests.finish(QuestLog.BOSSES[0]);
            quests.record("Renew the grove pact - complete.");
            quests.record("Agyu visited the Lost Grove.");
            forest.territories().get(0).restore(new TerritoryEncounter.Checkpoint(0,1),world,enemies,true);
            tasks.accept(SideQuests.Task.SAFE_ROADS);
            tasks.recordDefeat(new WildBoar(player.x+128,player.y+128,-1));
            world.toggleGate(world.palisade.gates().get(1));
            world.updateAmbient(201);
            drops.addAll(CoinDrop.scatter(player.x+50,player.y,11));
            double clock=world.dayNight.elapsed(),x=player.x,y=player.y;
            tap(panel,KeyEvent.VK_ESCAPE);
            previewPanel(panel,"pause");
            clickPause(panel,2);
            TitleMenu title=(TitleMenu)read(panel,"titleMenu");
            drag(panel,280,179,259);
            check(title.settings().music()==34&&read(panel,"mode")==GamePanel.Mode.PAUSED,"Pause drag did not update the shared volume");
            drag(panel,300,131,510);
            check(title.settings().master()==100,"Dragging outside the track did not clamp to 100%");
            click(panel,318,131);
            previewPanel(panel,"pause-options");
            tap(panel,KeyEvent.VK_ESCAPE);
            check(read(panel,"mode")==GamePanel.Mode.PAUSED,"Escape from Options did not return to Pause");
            clickPause(panel,2);
            click(panel,240,291);
            check(read(panel,"mode")==GamePanel.Mode.PLAYING,"Back to Game did not resume play");
            tap(panel,KeyEvent.VK_ESCAPE);
            clickPause(panel,1);
            tap(panel,KeyEvent.VK_ENTER);
            check(read(panel,"player")==player&&read(panel,"mode")==GamePanel.Mode.PAUSED,"Restart did not offer a safe default");
            clickPause(panel,3);
            check(Files.size(save)>0&&read(panel,"mode")==GamePanel.Mode.TITLE,"Save and Quit did not return to the lobby with a checkpoint");
            check(title.settings().music()==34,"Returning to the title lost the pause volume");

            GamePanel relaunched=new GamePanel(null,save);
            startGame(relaunched);
            Player restored=(Player)read(relaunched,"player");
            World reopened=(World)read(relaunched,"world");
            check(restored.x==x&&restored.y==y&&restored.health()==player.health()&&restored.coins()==200,
                    "Continue did not restore Agyu's position, health and wallet");
            check(restored.hotbar().selectedIndex()==8&&restored.hotbar().item(8)==Inventory.Item.SHIELD
                    &&restored.equipment().level(EquipmentLoadout.Gear.SHIELD)==EquipmentLoadout.Level.RARE
                    &&restored.inventory().count(Inventory.Item.HEALTH_POTION)==8,"Continue dropped equipment or supplies");
            check(reopened.dayNight.elapsed()==clock&&reopened.palisade.gates().get(1).open(),"Continue lost the clock or gate state");
            check(((QuestLog)read(relaunched,"quests")).done(QuestLog.BOSSES[0])
                    &&((List<Enemy>)read(relaunched,"enemies")).stream().filter(ArenaBoss.class::isInstance).count()==2,
                    "Continue respawned a defeated boss");
            check(read(relaunched,"story")==MainStory.BAYLAN,"Continue lost the current story chapter");
            List<String> journal=((QuestLog)read(relaunched,"quests")).history();
            check(journal.contains("Renew the "+MainStory.PACT_NAME+" - complete.")
                    &&journal.contains("Agyu visited the forest."),"Continue kept the retired region wording");
            check(((SideQuests)read(relaunched,"sideQuests")).summary(SideQuests.Task.SAFE_ROADS).endsWith("1/3"),
                    "Continue lost side quest progress");
            check(((List<CoinDrop>)read(relaunched,"coinDrops")).stream().mapToInt(CoinDrop::value).sum()==11,
                    "Continue lost uncollected coins");

            relaunched.setSize(GamePanel.W,GamePanel.H);
            int savedCoins=restored.coins();
            restored.addCoins(5);
            restored.damage(100,restored.x,restored.y);Fx.clear();relaunched.update(1.0/60);
            relaunched.update(.3);
            previewPanel(relaunched,"defeat-with-save");
            DefeatScreen defeat=(DefeatScreen)read(relaunched,"defeatScreen");
            var mainMenu=defeat.bounds(2);
            click(relaunched,(int)mainMenu.getCenterX(),(int)mainMenu.getCenterY());
            check(read(relaunched,"mode")==GamePanel.Mode.TITLE&&JourneySave.read(save).hero().coins()==savedCoins,
                    "Leaving defeat overwrote the last save or failed to open the title");
            startGame(relaunched);
            restored=(Player)read(relaunched,"player");
            check(restored.alive()&&restored.coins()==savedCoins,"Continue picked up the defeated run instead of the save");

            restored.addCoins(5);
            restored.damage(100,restored.x,restored.y);Fx.clear();relaunched.update(1.0/60);
            tap(relaunched,KeyEvent.VK_ENTER);
            check(read(relaunched,"mode")==GamePanel.Mode.TITLE,"Load Last Save bypassed the loading screen");
            relaunched.update(TitleMenu.LOADING_SECONDS);
            restored=(Player)read(relaunched,"player");
            check(restored.alive()&&restored.x==x&&restored.y==y&&restored.coins()==savedCoins
                    &&read(relaunched,"story")==MainStory.BAYLAN,"Load Last Save failed to restore the checkpoint");

            tap(relaunched,KeyEvent.VK_ESCAPE);
            clickPause(relaunched,1);
            tap(relaunched,KeyEvent.VK_LEFT);
            tap(relaunched,KeyEvent.VK_ENTER);
            check(read(relaunched,"mode")==GamePanel.Mode.PLAYING&&read(relaunched,"player")!=restored
                    &&((QuestLog)read(relaunched,"quests")).bossesDefeated()==0,"Confirming Restart did not start a new run");
            check(JourneySave.read(save).hero().coins()==player.coins(),"Restart changed the last saved checkpoint");
        }finally{Files.deleteIfExists(save);}
    }

    private static void clickPause(GamePanel panel,int index){
        var bounds=PauseMenu.button(index);
        click(panel,(int)bounds.getCenterX(),(int)bounds.getCenterY());
    }

    private static void previewPanel(GamePanel panel,String name)throws IOException{
        BufferedImage frame=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=frame.createGraphics();
        try{panel.paint(g);}finally{g.dispose();}
        check(ImageIO.write(frame,"png",new File("build/preview-"+name+".png")),"Could not export "+name);
    }

    static void startGame(GamePanel panel){
        tap(panel,KeyEvent.VK_ENTER);
        panel.update(TitleMenu.LOADING_SECONDS);
    }

    private static void tap(GamePanel panel,int key){
        panel.keys.keyPressed(new KeyEvent(panel,KeyEvent.KEY_PRESSED,0,0,key,KeyEvent.CHAR_UNDEFINED));
        panel.update(1.0/60);
        panel.keys.keyReleased(new KeyEvent(panel,KeyEvent.KEY_RELEASED,0,0,key,KeyEvent.CHAR_UNDEFINED));
    }

    private static void click(GamePanel panel,int x,int y){
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_PRESSED,0,0,x*2,y*2,1,false,MouseEvent.BUTTON1));
        panel.update(1.0/60);
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_RELEASED,0,0,x*2,y*2,1,false,MouseEvent.BUTTON1));
    }

    private static void drag(GamePanel panel,int fromX,int y,int toX){
        int mask=java.awt.event.InputEvent.BUTTON1_DOWN_MASK;
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_PRESSED,0,mask,fromX*2,y*2,1,false,MouseEvent.BUTTON1));
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_DRAGGED,0,mask,toX*2,y*2,0,false,MouseEvent.NOBUTTON));
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_RELEASED,0,0,toX*2,y*2,1,false,MouseEvent.BUTTON1));
        panel.update(1.0/60);
    }

    private static void preview(TitleMenu menu,String name) throws IOException {
        BufferedImage preview=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=preview.createGraphics();
        try{g.scale(2,2);menu.draw(g);}finally{g.dispose();}
        check(ImageIO.write(preview,"png",new File("build/preview-title-"+name+".png")),"Could not export menu preview");
    }

    private static Object read(GamePanel panel,String name) throws ReflectiveOperationException {
        Field field=GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(panel);
    }

    private static KeyHandler.Input input(int edge){return new KeyHandler.Input(false,false,false,false,false,false,edge);}
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
}
