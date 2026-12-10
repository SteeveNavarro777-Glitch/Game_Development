import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

/** Connects forest entrances to isolated halls outside the overworld grid. */
final class TankPortal {
    private static final int HALL_ROW=World.OVERWORLD_ROWS+12;
    private static final int HALL_WIDTH=800,HALL_HEIGHT=600,HALL_TOP=320;
    static final ForestRegion.Arena[] ROOMS={
        new ForestRegion.Arena(1,ArenaBiome.KITANGLAD,22,HALL_ROW,8,7),
        new ForestRegion.Arena(2,ArenaBiome.PULANGI,168,HALL_ROW,11,8),
        new ForestRegion.Arena(3,ArenaBiome.KALATUNGAN,64,HALL_ROW,11,8)
    };
    private static final int[] PORTAL_COLUMNS={22,144,96}, PORTAL_ROWS={25,24,132};
    private static final Color[] COLORS={new Color(0xFFCC80),new Color(0x6BD8FF),new Color(0xFF8E48)};
    private static final Rectangle2D[] FLOORS={
        floor(0,320,-133,208),floor(1,304,-202,173),floor(2,301,-207,161)
    };
    private static final double TRIGGER=23;
    private static final BufferedImage[] portals=new BufferedImage[ROOMS.length],halls=new BufferedImage[ROOMS.length];
    private static boolean loaded;

    record Passage(int room, double x, double y, Player.Dir facing) {}

    private TankPortal() {}

    private static Rectangle2D floor(int room,int halfWidth,int top,int bottom){
        ForestRegion.Arena arena=ROOMS[room];
        return new Rectangle2D.Double(arena.x()-halfWidth,arena.y()+top,halfWidth*2,bottom-top);
    }

    static int entranceColumn(int room){return PORTAL_COLUMNS[room];}
    static int entranceRow(int room){return PORTAL_ROWS[room];}
    static double entranceX(int room){return (entranceColumn(room)+.5)*World.T;}
    static double entranceY(int room){return (entranceRow(room)+.5)*World.T;}
    static double exitY(int room){return ROOMS[room].y()+133;}
    static Color accent(int room){return COLORS[room];}

    static int roomIndex(double x,double y){
        if(y<World.OVERWORLD_ROWS*World.T)return -1;
        for(int i=0;i<ROOMS.length;i++){
            if(x>=left(i)&&x<left(i)+HALL_WIDTH&&y>=top(i)&&y<top(i)+HALL_HEIGHT)return i;
        }
        return -1;
    }

    static boolean onFloor(Rectangle2D box){
        int room=roomIndex(box.getCenterX(),box.getCenterY());
        return room>=0&&FLOORS[room].contains(box);
    }

    static int entranceNear(double x,double y,double radius){
        for(int i=0;i<ROOMS.length;i++){
            double dx=x-entranceX(i),dy=y-entranceY(i);
            if(dx*dx+dy*dy<radius*radius)return i;
        }
        return -1;
    }

    static Passage passageAt(Player player,World world,List<TerritoryEncounter> territories){
        if(!player.alive()||player.airborne()
                ||(player.state!=Player.State.IDLE&&player.state!=Player.State.WALK&&player.state!=Player.State.RUN))return null;
        int room=roomIndex(player.x,player.y);
        if(room>=0){
            if(!territories.get(room).defeated()||Math.hypot(player.x-ROOMS[room].x(),player.y-exitY(room))>=TRIGGER)return null;
            for(Player.Dir direction:Player.Dir.values()){
                double x=entranceX(room)+(direction==Player.Dir.LEFT?-54:direction==Player.Dir.RIGHT?54:0);
                double y=entranceY(room)+(direction==Player.Dir.UP?-54:direction==Player.Dir.DOWN?54:0);
                if(!world.blocked(new Rectangle2D.Double(x-5,y-6,10,6)))return new Passage(room,x,y,direction);
            }
            return null;
        }
        int entrance=entranceNear(player.x,player.y,TRIGGER);
        if(entrance<0)return null;
        ForestRegion.Arena destination=ROOMS[entrance];
        return new Passage(entrance,destination.x(),destination.y()+64,Player.Dir.UP);
    }

    static double cameraX(int room,double x,int width){
        if(width>=HALL_WIDTH)return ROOMS[room].x()-width*.5;
        return Math.max(left(room),Math.min(x-width*.5,left(room)+HALL_WIDTH-width));
    }

    static double cameraY(int room,double y,int height){
        return Math.max(top(room),Math.min(y-height*.5-20,top(room)+HALL_HEIGHT-height));
    }

    private static int left(int room){return (int)ROOMS[room].x()-HALL_WIDTH/2;}
    private static int top(int room){return (int)ROOMS[room].y()-HALL_TOP;}

    static void drawHall(Graphics2D g,int cx,int cy,int room){
        g.drawImage(halls[room],left(room)-cx,top(room)-cy,null);
    }

    static void drawPortal(Graphics2D g,int cx,int cy,double x,double y,int room,double time){
        int sx=(int)x-cx,sy=(int)y-cy;
        g.drawImage(portals[room],sx-58,sy-103,null);
        double phase=(time%1.2)/1.2;
        int radius=12+(int)(phase*30);
        Color tint=accent(room);
        g.setColor(new Color(tint.getRed(),tint.getGreen(),tint.getBlue(),(int)(120*(1-phase))));
        g.drawOval(sx-radius,sy-radius/3,radius*2,radius*2/3);
    }

    static synchronized void load() throws IOException {
        if(loaded)return;
        String[] names={"tank","mage","fighter"};
        for(int i=0;i<names.length;i++){
            String path="res/bosses/"+names[i];
            portals[i]=readScaled(path+"-portal.png",116,116);
            halls[i]=readScaled(path+"-arena.png",HALL_WIDTH,HALL_HEIGHT);
        }
        loaded=true;
    }

    private static BufferedImage readScaled(String path,int width,int height) throws IOException {
        BufferedImage source=Assets.readImage(path);
        BufferedImage result=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=result.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(source,0,0,width,height,null);
        }finally{g.dispose();}
        return result;
    }
}
