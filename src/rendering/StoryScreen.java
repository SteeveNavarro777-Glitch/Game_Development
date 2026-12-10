import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/** The River Stone inscription and the ending use the same village UI palette. */
final class StoryScreen {
    private static final Color INK=UiTheme.WELL,BRASS=UiTheme.BRASS,GOLD=UiTheme.GOLD,CREAM=UiTheme.CREAM,MUTED=UiTheme.MUTED;
    private static final Font TITLE=new Font(Font.SERIF,Font.BOLD,24),
            BODY=new Font(Font.SERIF,Font.PLAIN,15),KEY=new Font(Font.MONOSPACED,Font.BOLD,10);
    private static final Rectangle PRIMARY=new Rectangle(177,240,126,24);

    private StoryScreen(){}

    static boolean accepts(Point point){return PRIMARY.contains(point);}

    static void inscription(Graphics2D target,boolean read){
        Graphics2D g=(Graphics2D)target.create();
        try{
            frame(g,"The River Stone");
            g.setFont(BODY);
            int y=144;
            for(String line:MainStory.INSCRIPTION){center(g,line,y,CREAM);y+=21;}
            button(g,read?"Close":"Carry the message");
            g.setFont(KEY);center(g,read?"E / Enter / Esc  Close":"E / Enter  Continue     Esc  Back",285,MUTED);
        }finally{g.dispose();}
    }

    static void ending(Graphics2D target){
        Graphics2D g=(Graphics2D)target.create();
        try{
            frame(g,MainStory.PACT_NAME+" Renewed");
            g.setFont(BODY);
            center(g,"The village will help Bugta mend the spring,",148,CREAM);
            center(g,"leave Baylan's river room to rise,",170,CREAM);
            center(g,"and send watchkeepers to Bagani's pass.",192,CREAM);
            button(g,"Keep exploring");
            g.setFont(KEY);center(g,"Enter  Explore     R  New journey",285,MUTED);
        }finally{g.dispose();}
    }

    private static void frame(Graphics2D g,String heading){
        g.setColor(UiTheme.shade(197));UiTheme.coverViewport(g);
        g.setColor(BRASS);g.fillRect(59,68,362,228);
        g.setPaint(new GradientPaint(0,72,UiTheme.PANEL_LIGHT,0,293,INK));
        g.fillRect(62,71,356,222);
        g.setColor(GOLD);
        for(int x:new int[]{61,418})for(int y:new int[]{70,293}){
            g.fillRect(x-2,y,5,1);g.fillRect(x,y-2,1,5);
        }
        g.setColor(BRASS);g.drawLine(92,118,388,118);
        g.setFont(TITLE);center(g,heading,107,GOLD);
    }

    private static void button(Graphics2D g,String label){
        g.setColor(UiTheme.WALNUT);g.fill(PRIMARY);
        g.setColor(BRASS);g.draw(PRIMARY);
        g.setFont(KEY);center(g,label,255,CREAM);
    }

    private static void center(Graphics2D g,String text,int y,Color color){
        g.setColor(color);g.drawString(text,(GamePanel.VIEW_W-g.getFontMetrics().stringWidth(text))/2,y);
    }
}
