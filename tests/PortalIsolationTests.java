import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.List;
import javax.imageio.ImageIO;

/** Exercises each portal through the game loop and checks that its room is off the forest map. */
final class PortalIsolationTests {
    private static final double TICK=1.0/60;

    private PortalIsolationTests(){}

    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        GamePanel panel=new GamePanel();
        panel.setSize(GamePanel.W,GamePanel.H);
        tap(panel,KeyEvent.VK_ENTER);
        panel.update(TitleMenu.LOADING_SECONDS);
        World world=(World)field(panel,"world");
        Player player=(Player)field(panel,"player");
        ForestEncounters encounters=(ForestEncounters)field(panel,"forestEncounters");
        List<Enemy> enemies=(List<Enemy>)field(panel,"enemies");
        PortalTransition transition=(PortalTransition)field(panel,"portalTransition");
        for(var gate:world.palisade.gates())if(!gate.open())world.toggleGate(gate);

        BufferedImage preview=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);
        Graphics2D gallery=preview.createGraphics();
        try{
            for(int i=0;i<TankPortal.ROOMS.length;i++){
                ForestRegion.Arena room=TankPortal.ROOMS[i];
                int hallIndex=i;
                check(!world.inside(room.c(),room.r()),"Hall is on the overworld map");
                check(!world.blocked(feet(room.x(),room.y())),"Hall center is blocked");
                check(world.blocked(feet(room.x()+365,room.y())),"Hall wall is open");
                check(world.blocked(feet(room.x(),world.rows*World.T+12)),"There is no solid gap to the hall");
                check(Pathfinder.find(world,World.col(World.SPAWN_X),World.row(World.SPAWN_Y),room.c(),room.r()).isEmpty(),
                        "The forest graph routes directly to a hall");
                check(!Pathfinder.find(world,World.col(World.SPAWN_X),World.row(World.SPAWN_Y),
                        TankPortal.entranceColumn(i),TankPortal.entranceRow(i)).isEmpty(),"Portal is disconnected");
                check(enemies.stream().filter(ArenaBoss.class::isInstance).map(ArenaBoss.class::cast)
                        .anyMatch(boss->boss.arenaId()==hallIndex+1&&boss.x==room.x()&&boss.y==room.y()),"Boss is outside its hall");
                check(world.tile[145][room.c()]!=World.WALL&&world.forest.biomeAt(room.c(),145)!=room.biome(),
                        "Former hall still stains the forest map");

                place(player,TankPortal.entranceX(i),TankPortal.entranceY(i)+52);
                player.savePrev();
                double cx=player.x-GamePanel.VIEW_W/2.0,cy=player.y-GamePanel.VIEW_H/2.0-20;
                set(panel,"camX",cx);set(panel,"prevCamX",cx);
                set(panel,"camY",cy);set(panel,"prevCamY",cy);
                panel.keys.keyPressed(new KeyEvent(panel,KeyEvent.KEY_PRESSED,0,0,KeyEvent.VK_W,KeyEvent.CHAR_UNDEFINED));
                for(int tick=0;tick<60&&!transition.active();tick++)panel.update(TICK);
                panel.keys.keyReleased(new KeyEvent(panel,KeyEvent.KEY_RELEASED,0,0,KeyEvent.VK_W,KeyEvent.CHAR_UNDEFINED));
                check(transition.active()&&TankPortal.roomIndex(player.x,player.y)<0,"Entry skipped the transition");
                double clock=world.dayNight.elapsed();
                panel.update(.22);
                check(TankPortal.roomIndex(player.x,player.y)<0&&world.dayNight.elapsed()==clock,"Travel advanced combat time");
                if(i==0)draw(panel,gallery,0,0);
                panel.update(.31);
                check(TankPortal.roomIndex(player.x,player.y)==i&&transition.active(),"Portal did not switch at the midpoint");
                panel.update(.55);
                check(!transition.active()&&world.dayNight.elapsed()==clock,"Portal failed to release the scene");
                check(!world.blocked(player.feetBox()),"Agyu arrived in a wall");
                check(player.x-(double)field(panel,"camX")>=0&&player.x-(double)field(panel,"camX")<=GamePanel.VIEW_W
                        &&player.y-(double)field(panel,"camY")<=GamePanel.VIEW_H,"Camera lost Agyu in the hall");
                draw(panel,gallery,(i==0?1:i-1)*GamePanel.W/2,i==0?0:GamePanel.H/2);

                Player restored=new Player(World.SPAWN_X,World.SPAWN_Y);
                restored.restore(player.checkpoint(),world);
                check(restored.x==player.x&&restored.y==player.y,"A checkpoint cannot resume inside a hall");

                double start=player.y;
                KeyHandler.Input up=new KeyHandler.Input(true,false,false,false,false,false,0);
                for(int tick=0;tick<15;tick++)player.update(TICK,up,world,List.of());
                check(player.y<start-5&&TankPortal.roomIndex(player.x,player.y)==i,"Movement clamps Agyu to the forest edge");

                place(player,room.x(),TankPortal.exitY(i));
                check(TankPortal.passageAt(player,world,encounters.territories())==null,"A living boss unlocks the exit");
                encounters.territories().get(i).restore(new TerritoryEncounter.Checkpoint(0,0),world,enemies,true);
                panel.update(TICK);
                check(transition.active(),"Defeating the boss did not open the return portal");
                panel.update(.53);
                check(TankPortal.roomIndex(player.x,player.y)<0&&!world.blocked(player.feetBox()),"Return portal is obstructed");
                panel.update(.55);
                panel.update(TICK);
                check(!transition.active()&&TankPortal.entranceNear(player.x,player.y,75)==i,"Return portal immediately sent Agyu back");
            }
        }finally{gallery.dispose();}
        if(args.length>0)ImageIO.write(preview,"png",new File(args[0]));
        System.out.println("All three portal entries, halls, exits, camera bounds and checkpoints passed.");
    }

    private static Rectangle2D feet(double x,double y){return new Rectangle2D.Double(x-5,y-6,10,6);}

    private static void place(Player player,double x,double y){
        player.x=x;player.y=y;player.vx=player.vy=0;player.state=Player.State.IDLE;
    }

    private static void tap(GamePanel panel,int key){
        panel.keys.keyPressed(new KeyEvent(panel,KeyEvent.KEY_PRESSED,0,0,key,KeyEvent.CHAR_UNDEFINED));
        panel.update(TICK);
        panel.keys.keyReleased(new KeyEvent(panel,KeyEvent.KEY_RELEASED,0,0,key,KeyEvent.CHAR_UNDEFINED));
    }

    private static Object field(GamePanel panel,String name)throws ReflectiveOperationException{
        Field field=GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(panel);
    }

    private static void set(GamePanel panel,String name,double value)throws ReflectiveOperationException{
        Field field=GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        field.setDouble(panel,value);
    }

    private static void draw(GamePanel panel,Graphics2D gallery,int x,int y){
        BufferedImage frame=new BufferedImage(GamePanel.W,GamePanel.H,BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics=frame.createGraphics();
        try{panel.paint(graphics);}finally{graphics.dispose();}
        gallery.drawImage(frame,x,y,GamePanel.W/2,GamePanel.H/2,null);
    }

    private static void check(boolean condition,String reason){
        if(!condition)throw new AssertionError(reason);
    }
}
