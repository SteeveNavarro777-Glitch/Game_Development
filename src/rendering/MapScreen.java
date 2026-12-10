import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Shared map geometry for hit testing and the minimap-to-atlas transition. */
final class MapScreen {
    static final Rectangle MINI_FRAME=new Rectangle(368,10,104,92);
    static final Rectangle MINI=new Rectangle(372,26,96,72);
    static final Rectangle FULL=new Rectangle(27,70,320,240);
    static final Rectangle CLOSE=new Rectangle(424,32,30,23);
    private static final Color GOLD=UiTheme.GOLD,CREAM=UiTheme.CREAM,MUTED=UiTheme.MUTED,EDGE=UiTheme.BRASS,INK=UiTheme.WELL;
    private static final Font TITLE=new Font(Font.SERIF,Font.BOLD,22), SMALL=new Font(Font.MONOSPACED,Font.PLAIN,10),
            LABEL=new Font(Font.MONOSPACED,Font.BOLD,10);
    private static final BufferedImage FRAME=makeFrame();

    private MapScreen(){}

    static Rectangle mapBounds(double progress){
        double p=ease(progress);
        return new Rectangle(lerp(MINI.x,FULL.x,p),lerp(MINI.y,FULL.y,p),
                lerp(MINI.width,FULL.width,p),lerp(MINI.height,FULL.height,p));
    }

    static void drawFrame(Graphics2D target,double progress){
        float reveal=(float)ease(progress);
        Graphics2D g=(Graphics2D)target.create();
        try{
            g.setColor(UiTheme.shade(Math.round(172*reveal)));
            UiTheme.coverViewport(g);
            g.setComposite(AlphaComposite.SrcOver.derive(reveal));
            g.drawImage(FRAME,0,0,null);
        }finally{g.dispose();}
    }

    static void rim(Graphics2D g,Rectangle map){
        g.setColor(EDGE);g.drawRect(map.x-2,map.y-2,map.width+3,map.height+3);
        g.setColor(INK);g.drawRect(map.x-1,map.y-1,map.width+1,map.height+1);
    }

    private static BufferedImage makeFrame(){
        BufferedImage image=new BufferedImage(GamePanel.VIEW_W,GamePanel.VIEW_H,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        try{
            g.setColor(new Color(0,0,0,95));g.fillRect(17,26,449,313);
            g.setColor(EDGE);g.fillRect(14,22,451,314);
            g.setPaint(new GradientPaint(0,22,UiTheme.WALNUT,0,335,UiTheme.WALNUT_DARK));
            g.fillRect(16,24,447,310);
            g.setColor(UiTheme.PANEL);g.fillRect(20,29,439,300);
            g.setColor(INK);g.fillRect(354,69,103,242);
            g.setColor(EDGE);g.drawRect(354,69,103,242);
            g.drawLine(27,62,453,62);g.drawLine(27,317,453,317);
            g.setColor(GOLD);
            for(Point corner:new Point[]{new Point(17,25),new Point(461,25),new Point(17,333),new Point(461,333)}){
                g.fillRect(corner.x-1,corner.y,3,1);
                g.fillRect(corner.x,corner.y-1,1,3);
            }
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(TITLE);g.drawString("Map",28,53);
            g.setFont(LABEL);g.setColor(GOLD);g.drawString("MAP KEY",363,86);
            label(g,106,"Agyu",VillageMap.PLAYER_COLOR,0);
            label(g,125,"Home",VillageMap.HOME_COLOR,1);
            label(g,144,"Portal",TankPortal.accent(1),2);
            label(g,163,"Village gate",VillageMap.GATE_COLOR,3);
            label(g,182,"Quest",VillageMap.QUEST_COLOR,4);
            label(g,201,"Raid alarm",VillageMap.ALARM_COLOR,5);
            g.setColor(EDGE);g.drawLine(362,214,447,214);
            g.setColor(MUTED);g.setFont(SMALL);
            g.drawString("Green portals",362,231);
            g.drawString("are cleared.",362,244);
            g.setColor(CREAM);g.drawString("N",398,266);
            g.setColor(GOLD);g.fillPolygon(new int[]{397,401,405},new int[]{285,273,285},3);
            g.setColor(EDGE);g.drawLine(401,286,401,296);
            g.setColor(MUTED);g.drawString("M / Esc  Close",28,329);
            g.drawString("N  Route to main task",325,329);
            g.setColor(UiTheme.WALNUT);g.fillRect(CLOSE.x,CLOSE.y,CLOSE.width,CLOSE.height);
            g.setColor(EDGE);g.drawRect(CLOSE.x,CLOSE.y,CLOSE.width,CLOSE.height);
            g.setColor(CREAM);g.drawLine(435,39,443,47);g.drawLine(443,39,435,47);
        }finally{g.dispose();}
        return image;
    }

    private static void label(Graphics2D g,int y,String text,Color color,int icon){
        int x=369,cy=y-4;
        g.setColor(color);
        switch(icon){
            case 0 -> g.fillPolygon(new int[]{x,x+5,x,x-5},new int[]{cy-5,cy+4,cy+2,cy+4},4);
            case 1 -> {
                g.fillPolygon(new int[]{x-5,x,x+5},new int[]{cy,cy-5,cy},3);
                g.fillRect(x-3,cy,7,5);
            }
            case 2 -> g.fillPolygon(new int[]{x,x+5,x,x-5},new int[]{cy-5,cy,cy+5,cy},4);
            case 3 -> g.fillRect(x-5,cy-2,11,5);
            case 4 -> g.drawPolygon(new int[]{x,x+5,x,x-5},new int[]{cy-5,cy,cy+5,cy},4);
            default -> {g.drawOval(x-5,cy-5,10,10);g.fillRect(x-1,cy-1,3,3);}
        }
        g.setFont(SMALL);
        g.setColor(CREAM);g.drawString(text,379,y);
    }

    private static double ease(double p){return p*p*(3-2*p);}
    private static int lerp(int a,int b,double p){return (int)Math.round(a+(b-a)*p);}
}
