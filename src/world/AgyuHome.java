import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Agyu's doorstep and the walkable room reached through it. */
final class AgyuHome {
    static final int LEFT=60*World.T, TOP=(World.OVERWORLD_ROWS+32)*World.T;
    private static final int DOOR_X=240, DOOR_Y=278, BED_X=122, BED_Y=199;
    private static final Rectangle2D FLOOR=area(67,104,346,185);
    private static final Rectangle2D BED=area(89,108,66,82), TABLE=area(318,143,70,48),
            CHEST=area(205,104,57,23), BENCH=area(340,226,56,25);
    private static final double CROSS=.32, DURATION=.7;
    private static final Font SIGN=new Font(Font.MONOSPACED,Font.BOLD,9);
    private static final BufferedImage ROOM=buildRoom();
    final World.Building house;
    private double doorTime;
    private boolean crossing, entering;

    AgyuHome(World.Building house){this.house=house;}

    private static Rectangle2D area(int x,int y,int width,int height){
        return new Rectangle2D.Double(LEFT+x,TOP+y,width,height);
    }

    static boolean contains(double x,double y){return FLOOR.contains(x,y);}

    static boolean onFloor(Rectangle2D feet){
        return FLOOR.contains(feet)&&!BED.intersects(feet)&&!TABLE.intersects(feet)
                &&!CHEST.intersects(feet)&&!BENCH.intersects(feet);
    }

    boolean byEntrance(Player player){
        return Math.abs(player.x-house.doorX())<=25&&player.y>=house.y&&player.y<=house.y+28;
    }

    boolean byExit(Player player){return near(player,DOOR_X,DOOR_Y,22);}
    boolean byBed(Player player){return near(player,BED_X,BED_Y,24);}

    private boolean near(Player player,int x,int y,int reach){
        return contains(player.x,player.y)&&Math.hypot(player.x-LEFT-x,player.y-TOP-y)<=reach;
    }

    boolean crossing(){return crossing;}

    void openDoor(boolean enter){
        entering=enter;
        crossing=true;
        doorTime=0;
        GameSfx.play("house_door_open");
    }

    boolean advanceDoor(double dt,Player player){
        double before=doorTime;
        doorTime+=dt;
        boolean arrived=before<CROSS&&doorTime>=CROSS;
        if(arrived){
            if(entering)player.arriveAt(LEFT+DOOR_X,TOP+DOOR_Y-14,Player.Dir.UP);
            else player.arriveAt(house.doorX(),house.y+13,Player.Dir.DOWN);
            GameSfx.play("house_door_close");
        }
        house.doorProgress(Math.min(1,Math.max(0,doorTime<CROSS?doorTime/CROSS:(DURATION-doorTime)/(DURATION-CROSS))));
        if(doorTime>=DURATION){
            crossing=false;
            GameSfx.play("house_door_latch");
        }
        return arrived;
    }

    double doorFade(){
        if(!crossing)return 0;
        return Math.min(1,doorTime<CROSS?doorTime/CROSS:(DURATION-doorTime)/(DURATION-CROSS));
    }

    void drawSign(Graphics2D g,int cx,int cy){
        int x=(int)house.doorX()-cx,y=(int)house.y-cy-41;
        fill(g,0x201815,x-19,y-9,38,13);
        fill(g,0x8C5A35,x-18,y-8,36,11);
        fill(g,0x563728,x-17,y-7,34,9);
        g.setFont(SIGN);
        g.setColor(new Color(0xF4D78D));
        g.drawString("HOME",x-g.getFontMetrics().stringWidth("HOME")/2,y+1);
    }

    void draw(Graphics2D g,int cx,int cy){
        g.drawImage(ROOM,LEFT-cx,TOP-cy,null);
        if(crossing){
            int width=(int)Math.round(25*doorFade());
            fill(g,0x302122,LEFT+227-cx,TOP+286-cy,width,12);
        }
    }

    private static BufferedImage buildRoom(){
        BufferedImage art=new BufferedImage(GamePanel.VIEW_W,GamePanel.VIEW_H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=art.createGraphics();
        try{
            Random grain=new Random(317);
            fill(g,0x121918,0,0,art.getWidth(),art.getHeight());
            fill(g,0x221918,52,38,376,268);
            fill(g,0x493127,55,40,370,256);
            fill(g,0x806244,63,48,354,57);
            for(int x=65;x<417;x+=5){
                fill(g,grain.nextBoolean()?0x977650:0x70553C,x,49,1,54);
            }
            fill(g,0x402922,63,96,354,9);
            fill(g,0xB88551,63,97,354,2);
            for(int y=104;y<289;y+=11){
                int shade=grain.nextInt(16);
                fill(g,0x715034+shade*0x010101,64,y,352,11);
                fill(g,0x54372A,64,y+10,352,1);
                for(int x=70+grain.nextInt(36);x<398;x+=23+grain.nextInt(54)){
                    fill(g,0x98704C,x,y+3,8+grain.nextInt(7),1);
                    fill(g,0x674733,x+1,y+7,5,1);
                }
            }
            fill(g,0x392821,61,60,6,229);
            fill(g,0x4A3226,413,60,6,229);
            window(g,110,55);window(g,310,55);
            rug(g,174,159,132,93,0x784437);
            rug(g,213,264,54,24,0x52604A);
            fill(g,0x58392A,63,287,351,10);
            fill(g,0xA57045,64,288,350,2);
            fill(g,0x302B25,216,287,48,15);
            fill(g,0xB18454,216,297,48,2);
            fill(g,0x634B3B,221,302,38,5);
            bed(g);
            furniture(g,205,104,57,23,0x98613C);
            fill(g,0xC79752,232,111,5,6);
            furniture(g,318,143,70,48,0x805638);
            furniture(g,340,226,56,25,0x96653E);
            fill(g,0x573C2D,325,150,49,17);
            fill(g,0x9E7450,327,151,39,2);
            fill(g,0x305E5C,340,153,12,11);
            fill(g,0x569288,342,154,6,2);
            fill(g,0xAD6246,355,151,10,13);
            fill(g,0xD08E59,356,153,7,2);
            lantern(g,175,80);lantern(g,296,80);
            g.setPaint(new GradientPaint(0,48,new Color(255,184,102,20),0,281,new Color(10,24,22,27)));
            g.fillRect(63,48,354,241);
            fill(g,0x724832,54,41,373,8);
            fill(g,0xAE7948,55,41,371,2);
        }finally{g.dispose();}
        return art;
    }

    private static void window(Graphics2D g,int x,int y){
        fill(g,0x432B22,x-3,y-2,66,32);
        fill(g,0x1C302A,x,y,60,27);
        fill(g,0x354E40,x+1,y+8,58,17);
        for(int i=3;i<58;i+=7)fill(g,0x4B6248,x+i,y+15+i%9,5,8);
        fill(g,0x956540,x+28,y,3,27);
        fill(g,0xB18051,x-4,y+26,68,3);
    }

    private static void rug(Graphics2D g,int x,int y,int w,int h,int color){
        fill(g,0x49312A,x-2,y-2,w+4,h+4);
        fill(g,0xC18C58,x,y,w,h);
        fill(g,color,x+3,y+3,w-6,h-6);
        for(int dy=7;dy<h-6;dy+=5)fill(g,0x393E35,x+8,y+dy,w-16,1);
        for(int dx=8;dx<w-8;dx+=10){
            fill(g,0xD2A56C,x+dx,y+5,3,3);
            fill(g,0xD2A56C,x+dx,y+h-8,3,3);
        }
        for(int cx=x+19;cx<x+w-13;cx+=23){
            int cy=y+h/2;
            g.setColor(new Color(0xCC9563));
            g.drawPolygon(new int[]{cx-7,cx,cx+7,cx},new int[]{cy,cy-9,cy,cy+9},4);
            fill(g,0xE6B77C,cx-1,cy-2,3,5);
        }
    }

    private static void furniture(Graphics2D g,int x,int y,int w,int h,int face){
        fill(g,0x372521,x-2,y+2,w+5,h+1);
        fill(g,face,x,y,w,h-7);
        fill(g,0xB07E4C,x+1,y,w-2,3);
        fill(g,0x5D3A2B,x,y+h-10,w,6);
        fill(g,0x402A24,x+3,y+h-5,5,6);
        fill(g,0x402A24,x+w-8,y+h-5,5,6);
    }

    private static void bed(Graphics2D g){
        furniture(g,89,108,66,82,0x9A6540);
        fill(g,0xE0C99F,95,116,54,62);
        fill(g,0xB9A883,97,118,50,15);
        fill(g,0xEFE0BD,101,119,42,12);
        rug(g,96,136,52,44,0x703A36);
        fill(g,0x4E3028,89,183,66,5);
        fill(g,0xC68D55,89,182,66,2);
        for(int x:new int[]{89,150}){
            fill(g,0x56372A,x,109,5,82);
            fill(g,0xBD8653,x,110,2,78);
        }
    }

    private static void lantern(Graphics2D g,int x,int y){
        fill(g,0x56372A,x-6,y-16,12,25);
        fill(g,0xBC8045,x-4,y-9,8,12);
        fill(g,0xFFCE77,x-2,y-8,4,9);
        fill(g,0xFFF0A9,x-1,y-6,2,4);
    }

    private static void fill(Graphics2D g,int rgb,int x,int y,int w,int h){
        g.setColor(new Color(rgb));
        g.fillRect(x,y,w,h);
    }
}
