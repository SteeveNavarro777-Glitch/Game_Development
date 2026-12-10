/* FILE PURPOSE: REGRESSION TEST | House walls/approaches, dash collision, map arrows and compact HUD placement.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;

/** Authored-house collision, connected approaches, live arrows and HUD layout. */
public final class VillageTests {
    private static final Canvas SOURCE=new Canvas();
    private static int checks;
    // [BLOCK: TEST HELPER] VillageTests.VillageTests - Prevent instances of this test/helper class.
    private VillageTests(){}
    // [BLOCK: TEST HELPER] VillageTests.main - Entry point for this regression suite.
    public static void main(String[] args)throws Exception{
        Assets.load();System.out.println("Village checks passed: "+run());
    }
    // [BLOCK: TEST HELPER] VillageTests.run - Handle run for VillageTests.
    static int run()throws Exception{
        checks=0;World world=new World(7);
        houseChecks(world);mapChecks(world);panelChecks();homeChecks();previews(world);Fx.clear();return checks;
    }
    // [BLOCK: TEST HELPER] VillageTests.houseChecks - Handle house checks for VillageTests.
    private static void houseChecks(World world){
        check(world.buildings.size()==20,"Missing authored village houses");
        int[][] distances=Pathfinder.distances(world,World.col(World.SPAWN_X),World.row(World.SPAWN_Y));
        Random random=new Random(9011);
        for(int i=0;i<world.buildings.size();i++){
            World.Building house=world.buildings.get(i);Rectangle2D.Double box=house.footprint;
            check(world.blocked(new Rectangle2D.Double(box.getCenterX(),box.getCenterY(),1,1)),"House interior lacks collision");
            for(int j=i+1;j<world.buildings.size();j++)check(!box.intersects(world.buildings.get(j).footprint),"Overlapping house footprints");
            for(int sample=0;sample<30;sample++){
                Rectangle2D probe=new Rectangle2D.Double(box.x-24+random.nextDouble()*(box.width+48),
                        box.y-24+random.nextDouble()*(box.height+48),1+random.nextDouble()*28,1+random.nextDouble()*18);
                check(world.blocked(probe)==world.blockedBruteForce(probe),"Indexed house collision differs");
            }
            check(!world.blocked(new Rectangle2D.Double(house.x-5,house.y+14,10,6)),"Blocked house front");
            int dc=World.col(house.x),dr=World.row(house.y+20);boolean reachable=false;
            for(int r=dr-2;r<=dr+2;r++)for(int c=dc-2;c<=dc+2;c++)
                if(world.inside(c,r)&&world.walkable(c,r)&&distances[r][c]>=0)reachable=true;
            check(reachable,"House front lacks a connected approach");
            Player actor=new Player(house.x,house.y+36);check(!world.blocked(actor.feetBox()),"House dash starts blocked");
            actor.dir=Player.Dir.UP;KeyHandler keys=new KeyHandler();press(keys,KeyEvent.VK_Q);
            actor.update(.16,keys.poll(),world,List.of());
            check(!world.blocked(actor.feetBox())&&actor.feetBox().getMinY()>=box.getMaxY()-1e-6,"Dash crossed a house wall");
            check(!actor.dashing(),"House wall failed to stop dash");Fx.clear();
        }
        for(BufferedImage image:VillageArt.houses){
            check(image.getWidth()==224&&image.getHeight()==192&&image.getColorModel().hasAlpha(),"Invalid house canvas");
            int pixels=0;
            for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)if((image.getRGB(x,y)>>>24)>128)pixels++;
            check(pixels>5000&&pixels<224*192*.8,"House alpha silhouette is blank or rectangular");
            int foot=0;for(int x=0;x<224;x++)if((image.getRGB(x,191)>>>24)>128)foot++;
            check(foot>0,"House feet float above the shared ground baseline");
        }
    }
    // [BLOCK: TEST HELPER] VillageTests.mapChecks - Handle map checks for VillageTests.
    private static void mapChecks(World world){
        VillageMap map=new VillageMap(world);QuestLog quests=new QuestLog();Player actor=new Player(30.5*World.T,21.5*World.T);
        long before=fingerprint(world);Set<Long> directions=new HashSet<>();
        for(Player.Dir dir:Player.Dir.values()){
            actor.dir=dir;BufferedImage image=mapImage(map,actor,quests,1);
            Rectangle green=greenBounds(image,16,16,128,96);
            check(green!=null&&green.width>=3&&green.height>=3,"Missing minimap arrow");
            check(Math.abs(green.getCenterX()-(16+actor.x/(world.cols*World.T)*128))<2&&Math.abs(green.getCenterY()-(16+actor.y/(world.rows*World.T)*96))<2,"Arrow not at player feet");
            long hash=1;
            for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)if(isGreen(image.getRGB(x,y)))hash=hash*31+x+y*160;
            directions.add(hash);
        }
        check(directions.size()==4,"Arrow facing never changes");
        actor.dir=Player.Dir.RIGHT;actor.px=20*World.T;actor.py=18*World.T;actor.x=28*World.T;actor.y=26*World.T;
        for(double alpha:new double[]{0,.5,1}){
            Rectangle green=greenBounds(mapImage(map,actor,quests,alpha),16,16,128,96);
            double ex=16+(actor.px+(actor.x-actor.px)*alpha)/(world.cols*World.T)*128,ey=16+(actor.py+(actor.y-actor.py)*alpha)/(world.rows*World.T)*96;
            check(green!=null&&Math.abs(green.getCenterX()-ex)<2&&Math.abs(green.getCenterY()-ey)<2,"Arrow interpolation failed");
        }
        Player forestEdge=new Player((world.cols-6.5)*World.T,(world.rows-8.5)*World.T);
        Rectangle farArrow=greenBounds(mapImage(map,forestEdge,quests,1),16,16,128,96);
        check(farArrow!=null&&Math.abs(farArrow.getCenterX()-(16+forestEdge.x/(world.cols*World.T)*128))<2
                &&Math.abs(farArrow.getCenterY()-(16+forestEdge.y/(world.rows*World.T)*96))<2,"Southeast forest arrow is clipped or uses the old village dimensions");
        BufferedImage image=new BufferedImage(400,300,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();
        try{
            g.translate(2,3);g.clipRect(0,0,390,290);g.setColor(Color.MAGENTA);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,.37f));g.setStroke(new BasicStroke(3));
            AffineTransform transform=g.getTransform();Rectangle clip=g.getClipBounds();Composite composite=g.getComposite();
            Stroke stroke=g.getStroke();Color color=g.getColor();
            map.draw(g,actor,quests,16,16,320,240,.5,true);
            check(g.getTransform().equals(transform)&&g.getClipBounds().equals(clip)&&g.getComposite().equals(composite)
                    &&g.getStroke().equals(stroke)&&g.getColor().equals(color),"Map leaked graphics state");
        }finally{g.dispose();}
        check(fingerprint(world)==before,"Map drawing mutated terrain");
        check(actor.x==28*World.T&&actor.px==20*World.T,"Map drawing moved player");
    }
    // [BLOCK: TEST HELPER] VillageTests.panelChecks - Handle panel checks for VillageTests.
    private static void panelChecks()throws Exception{
        GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);
        World world=(World)field(panel,"world");Player actor=(Player)field(panel,"player");QuestLog quests=(QuestLog)field(panel,"quests");
        BufferedImage hud=drawPrivate(panel,"drawHud"),expected=new BufferedImage(GamePanel.VIEW_W,GamePanel.VIEW_H,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=expected.createGraphics();
        try{new VillageMap(world).draw(g,actor,quests,372,26,96,72,0,false);}finally{g.dispose();}
        check(sameRegion(hud,expected,372,26,96,72),"HUD retains old timer or corrupts minimap");
        check(greenBounds(hud,372,26,96,72)!=null,"HUD arrow missing");
        press(panel.keys,KeyEvent.VK_J);panel.update(1.0/60);panel.keys.clear();
        BufferedImage combo=drawPrivate(panel,"drawHud");
        check(actor.comboStep()>0&&sameRegion(hud,combo,372,26,96,72),"Combo overlaps minimap");
        int mapX=MapScreen.MINI.x+20,mapY=MapScreen.MINI.y+20;
        double elapsed=world.dayNight.elapsed();int comboStep=actor.comboStep();
        click(panel,mapX,mapY);panel.update(1.0/60);
        check((boolean)field(panel,"mapOpen")&&world.dayNight.elapsed()==elapsed
                &&actor.comboStep()==comboStep,"Clicking the minimap advanced play or triggered combat");
        double progress=(double)field(panel,"mapZoom");
        check(progress>0&&progress<1&&!MapScreen.mapBounds(progress).equals(MapScreen.FULL),
                "Map opened without the zoom transition");
        panel.update(.3);
        Rectangle atlas=MapScreen.FULL;
        check(greenBounds(drawPrivate(panel,"drawMap"),atlas.x,atlas.y,atlas.width,atlas.height)!=null,"Full map arrow missing");
        check(ImageIO.write(drawPrivate(panel,"drawMap"),"png",new File("build/preview-map-atlas.png")),"Map preview failed");
        click(panel,MapScreen.CLOSE.x+8,MapScreen.CLOSE.y+8);panel.update(1.0/60);
        check(!(boolean)field(panel,"mapOpen")&&(double)field(panel,"mapZoom")<1,"Map close button did not begin the reverse zoom");
        Fx.clear();
    }

    private static void homeChecks()throws Exception{
        Path save=Files.createTempFile(Path.of("build"),"agyu-home-", ".save");
        Files.delete(save);
        try{
            GamePanel panel=new GamePanel(null,save);
            panel.setSize(GamePanel.W,GamePanel.H);
            TitleMenuTests.startGame(panel);
            World world=(World)field(panel,"world");
            Player player=(Player)field(panel,"player");
            AgyuHome home=world.home;
            World.Building house=home.house;
            player.arriveAt(house.doorX(),house.y+13,Player.Dir.UP);
            check(!world.blocked(player.feetBox())&&home.byEntrance(player),"Home door has no safe approach");
            check(VillageRoute.access(world,player.x,player.y,10,6,
                    Pathfinder.distances(world,World.col(World.SPAWN_X),World.row(World.SPAWN_Y)))!=null,
                    "Home door is disconnected from the village");
            check(((List<?>)field(panel,"npcs")).stream().map(Npc.class::cast).noneMatch(npc->npc.home()==house),
                    "A villager shares Agyu's house");
            tap(panel,KeyEvent.VK_E);
            check(home.crossing()&&!AgyuHome.contains(player.x,player.y),"Door did not begin opening");
            panel.update(.35);
            check(AgyuHome.contains(player.x,player.y)&&!world.blocked(player.feetBox()),"Agyu arrived outside the walkable room");
            panel.update(.4);
            press(panel.keys,KeyEvent.VK_W);
            double startY=player.y;
            for(int i=0;i<16;i++)panel.update(1.0/60);
            panel.keys.clear();
            check(player.y<startY-10,"Movement inside the house is clamped to the overworld");
            player.arriveAt(AgyuHome.LEFT+122,AgyuHome.TOP+199,Player.Dir.UP);
            check(home.byBed(player)&&!world.blocked(player.feetBox()),"Bed is unreachable");
            check(world.blocked(new Rectangle2D.Double(AgyuHome.LEFT+120,AgyuHome.TOP+145,10,6)),
                    "The mattress has no collision");
            BufferedImage image=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();try{panel.paint(g);}finally{g.dispose();}
            check(ImageIO.write(image,"png",new File("build/preview-agyu-home.png")),"Home preview failed");
            tap(panel,KeyEvent.VK_E);
            check(!(boolean)field(panel,"resting"),"Daytime rest advanced the village clock");
            world.dayNight.update(DayNightCycle.PHASE_SECONDS);
            player.damage(2,player.x,player.y);Fx.clear();
            player.invincible=0;
            for(int i=0;i<35;i++)panel.update(1.0/60);
            ((EnergyMeter)field(player,"energy")).spend(40);
            check(player.health()<player.maxHealth()&&home.byBed(player),"Rest fixture failed to position an injured player at the bed");
            tap(panel,KeyEvent.VK_E);
            check((boolean)field(panel,"resting"),"Using the bed at night did not start sleep");
            for(int i=0;i<180&&(boolean)field(panel,"resting");i++)panel.update(1.0/60);
            check(!world.dayNight.night()&&world.dayNight.number()==2&&world.dayNight.phaseSeconds()<.01,
                    "Rest did not end at dawn");
            check(player.health()==player.maxHealth()&&player.energy()==player.maxEnergy(),"Rest did not restore health and energy");
            check(((VillageWatch)field(panel,"villageWatch")).nextRaidNight()==2,"Rest skipped the scheduled nightly raid");
            tap(panel,KeyEvent.VK_ESCAPE);tap(panel,KeyEvent.VK_T);
            GamePanel resumed=new GamePanel(null,save);
            TitleMenuTests.startGame(resumed);
            Player restored=(Player)field(resumed,"player");
            World restoredWorld=(World)field(resumed,"world");
            check(AgyuHome.contains(restored.x,restored.y)&&restoredWorld.dayNight.number()==2,"Continue lost the indoor dawn checkpoint");
            restored.arriveAt(AgyuHome.LEFT+240,AgyuHome.TOP+278,Player.Dir.DOWN);
            tap(resumed,KeyEvent.VK_E);resumed.update(.75);
            check(restoredWorld.home.byEntrance(restored)&&!restoredWorld.blocked(restored.feetBox()),"Leaving the house did not return to its doorstep");
        }finally{Files.deleteIfExists(save);}
    }

    private static void click(GamePanel panel,int x,int y){
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_PRESSED,0,0,x*GamePanel.SCALE,y*GamePanel.SCALE,1,false,MouseEvent.BUTTON1));
        panel.dispatchEvent(new MouseEvent(panel,MouseEvent.MOUSE_RELEASED,0,0,x*GamePanel.SCALE,y*GamePanel.SCALE,1,false,MouseEvent.BUTTON1));
    }

    private static void tap(GamePanel panel,int key){
        press(panel.keys,key);panel.update(1.0/60);panel.keys.keyReleased(new KeyEvent(SOURCE,KeyEvent.KEY_RELEASED,0,0,key,KeyEvent.CHAR_UNDEFINED));
    }
    // [BLOCK: TEST HELPER] VillageTests.previews - Handle previews for VillageTests.
    private static void previews(World world)throws Exception{
        BufferedImage overview=new BufferedImage(world.cols*World.T/4,world.rows*World.T/4,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=overview.createGraphics();g.scale(.25,.25);
        try{
            world.drawGround(g,0,0,world.cols*World.T,world.rows*World.T,0);
            List<Drawable> objects=new ArrayList<>();objects.addAll(world.trees);objects.addAll(world.buildings);world.collectLandscape(objects,0,0,world.cols*World.T,world.rows*World.T);
            objects.add(new Player(World.SPAWN_X,World.SPAWN_Y));objects.sort(Comparator.comparingDouble(Drawable::sortY));
            for(Drawable object:objects)object.draw(g,0,0,1);
        }finally{g.dispose();}
        check(ImageIO.write(overview,"png",new File("build/preview-village-overview.png")),"Overview export failed");
        GamePanel panel=new GamePanel();panel.setSize(GamePanel.W,GamePanel.H);TitleMenuTests.startGame(panel);
        World.Building house=((World)field(panel,"world")).buildings.get(6);
        Player actor=(Player)field(panel,"player");actor.x=actor.px=house.x+105;actor.y=actor.py=house.y-25;actor.dir=Player.Dir.LEFT;
        set(panel,"camX",house.x-220);set(panel,"prevCamX",house.x-220);set(panel,"camY",house.y-305);set(panel,"prevCamY",house.y-305);
        BufferedImage street=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);g=street.createGraphics();
        try{panel.paint(g);}finally{g.dispose();}
        check(ImageIO.write(street,"png",new File("build/preview-village-street.png")),"Street export failed");
    }
    // [BLOCK: TEST HELPER] VillageTests.mapImage - Handle map image for VillageTests.
    private static BufferedImage mapImage(VillageMap map,Player actor,QuestLog quests,double alpha){
        BufferedImage image=new BufferedImage(160,130,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();
        try{map.draw(g,actor,quests,16,16,128,96,alpha,false);}finally{g.dispose();}return image;
    }
    // [BLOCK: TEST HELPER] VillageTests.drawPrivate - Render draw private using the current graphics state.
    private static BufferedImage drawPrivate(GamePanel panel,String name)throws Exception{
        BufferedImage image=new BufferedImage(GamePanel.VIEW_W,GamePanel.VIEW_H,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();
        try{Method m=GamePanel.class.getDeclaredMethod(name,Graphics2D.class);m.setAccessible(true);m.invoke(panel,g);}finally{g.dispose();}return image;
    }
    // [BLOCK: TEST HELPER] VillageTests.isGreen - Handle is green for VillageTests.
    private static boolean isGreen(int rgb){return rgb==0xFF7EFF75||rgb==0xFFD5FFBC;}
    // [BLOCK: TEST HELPER] VillageTests.greenBounds - Handle green bounds for VillageTests.
    private static Rectangle greenBounds(BufferedImage image,int x,int y,int width,int height){
        Rectangle result=null;
        for(int yy=y;yy<y+height;yy++)for(int xx=x;xx<x+width;xx++)if(isGreen(image.getRGB(xx,yy))){
            if(result==null)result=new Rectangle(xx,yy,1,1);else result.add(new Rectangle(xx,yy,1,1));
        }
        return result;
    }
    // [BLOCK: TEST HELPER] VillageTests.sameRegion - Handle same region for VillageTests.
    private static boolean sameRegion(BufferedImage a,BufferedImage b,int x,int y,int width,int height){
        for(int yy=y;yy<y+height;yy++)for(int xx=x;xx<x+width;xx++)if(a.getRGB(xx,yy)!=b.getRGB(xx,yy))return false;return true;
    }
    // [BLOCK: TEST HELPER] VillageTests.fingerprint - Handle fingerprint for VillageTests.
    private static long fingerprint(World world){
        long hash=1;for(int[] row:world.tile)for(int t:row)hash=hash*31+t;
        for(World.Building h:world.buildings)hash=hash*31+Double.doubleToLongBits(h.x+h.y+h.footprint.width);return hash;
    }
    // [BLOCK: TEST HELPER] VillageTests.field - Handle field for VillageTests.
    private static Object field(Object object,String name)throws Exception{
        Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);
    }
    // [BLOCK: TEST HELPER] VillageTests.set - Handle set for VillageTests.
    private static void set(Object object,String name,double value)throws Exception{
        Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);f.setDouble(object,value);
    }
    // [BLOCK: TEST HELPER] VillageTests.press - Handle press for VillageTests.
    private static void press(KeyHandler keys,int code){keys.keyPressed(new KeyEvent(SOURCE,KeyEvent.KEY_PRESSED,0,0,code,KeyEvent.CHAR_UNDEFINED));}
    // [BLOCK: TEST HELPER] VillageTests.check - Handle check for VillageTests.
    private static void check(boolean valid,String message){checks++;if(!valid)throw new AssertionError(message);}
}
