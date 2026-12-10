import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;

/** Shared interface colors for the village, story, and menus. */
final class UiTheme {
    static final Color INK=new Color(0x121C18), WELL=new Color(0x19251D), PANEL=new Color(0x243128),
            FACE=new Color(0x29372D), PANEL_LIGHT=new Color(0x344333),
            WALNUT_DARK=new Color(0x30261E), WALNUT=new Color(0x46362A),
            WALNUT_LIGHT=new Color(0x57452F), BRASS_DARK=new Color(0x685039),
            BRASS=new Color(0x896446), GOLD=new Color(0xEAC889), CREAM=new Color(0xF2E5C7),
            MUTED=new Color(0xB9C3A6), DISABLED=new Color(0xA7AB90), READY=new Color(0xB6E99B),
            RARE=new Color(0x79D4FF), LEGENDARY=new Color(0xFFA95F);

    private UiTheme(){}

    static Color shade(int alpha){return new Color(8,16,12,alpha);}

    static void coverViewport(Graphics2D g){
        Rectangle clip=g.getClipBounds();
        if(clip==null)g.fillRect(0,0,GamePanel.VIEW_W,GamePanel.VIEW_H);
        else g.fillRect(clip.x,clip.y,clip.width,clip.height);
    }

    static void frame(Graphics2D g,Rectangle bounds,int cut,Color top,Color bottom,Color edge){
        int x=bounds.x,y=bounds.y,right=x+bounds.width,base=y+bounds.height;
        Polygon shape=new Polygon(new int[]{x+cut,right-cut,right,right,right-cut,x+cut,x,x},
                new int[]{y,y,y+cut,base-cut,base,base,base-cut,y+cut},8);
        g.setPaint(new GradientPaint(0,y,top,0,base,bottom));g.fillPolygon(shape);
        g.setColor(edge);g.drawPolygon(shape);
    }
}
