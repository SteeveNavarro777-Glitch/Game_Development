import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/** Recovery choices over the scene where Agyu fell. */
final class DefeatScreen {
    enum Action {
        NONE("", ""), LOAD_SAVE("Load Last Save", ""), RESTART("Restart Journey", "R"),
        MAIN_MENU("Main Menu", "Esc");

        final String label, shortcut;

        Action(String label,String shortcut){
            this.label=label;this.shortcut=shortcut;
        }
    }

    private static final Action[] SAVED={Action.LOAD_SAVE,Action.RESTART,Action.MAIN_MENU};
    private static final Action[] FRESH={Action.RESTART,Action.MAIN_MENU};
    private static final int LEFT=42, WIDTH=183, HEIGHT=31, STEP=37, LAST_ROW=273;
    private static final Color CREAM=UiTheme.CREAM,MUTED=UiTheme.MUTED,GOLD=UiTheme.GOLD,
            EDGE=UiTheme.BRASS,DARK=UiTheme.INK,BUTTON=UiTheme.PANEL;
    private static final Font TITLE=new Font(Font.SERIF,Font.PLAIN,39),
            LABEL=new Font(Font.SERIF,Font.BOLD,15), DETAIL=new Font(Font.MONOSPACED,Font.PLAIN,9);
    private static final Paint SHADE=new LinearGradientPaint(0,0,460,315,
            new float[]{0,.52f,1},new Color[]{UiTheme.shade(232),UiTheme.shade(137),UiTheme.shade(96)});
    private static final Paint VIGNETTE=new RadialGradientPaint(302,160,320,
            new float[]{0,.53f,1},new Color[]{UiTheme.shade(0),UiTheme.shade(50),UiTheme.shade(200)});

    private Action[] choices=FRESH;
    private int selected,hovered=-1;
    private float reveal;

    void open(boolean canLoad){
        choices=canLoad?SAVED:FRESH;
        selected=0;hovered=-1;reveal=0;
    }

    Action update(KeyHandler.Input input,double dt){
        reveal=Math.min(1,reveal+(float)(dt*4));
        if(input.pressed(KeyHandler.RESTART))return Action.RESTART;
        if(input.pressed(KeyHandler.PAUSE|KeyHandler.TITLE_MENU))return Action.MAIN_MENU;
        if(input.pressed(KeyHandler.MENU_UP|KeyHandler.MENU_DOWN)){
            selected=Math.floorMod(selected+(input.pressed(KeyHandler.MENU_UP)?-1:1),choices.length);
            hovered=-1;
        }
        return input.pressed(KeyHandler.START)?choices[selected]:Action.NONE;
    }

    boolean hover(int x,int y){
        hovered=indexAt(x,y);
        return hovered>=0;
    }

    Action click(int x,int y){
        int index=indexAt(x,y);
        return index>=0?choices[index]:Action.NONE;
    }

    private int indexAt(int x,int y){
        for(int i=0;i<choices.length;i++)if(bounds(i).contains(x,y))return i;
        return -1;
    }

    Rectangle bounds(int index){
        return new Rectangle(LEFT,LAST_ROW-(choices.length-1-index)*STEP,WIDTH,HEIGHT);
    }

    void draw(Graphics2D target,String phase,int firstClears,int totalBosses){
        Graphics2D g=(Graphics2D)target.create();
        try{
            g.setPaint(SHADE);UiTheme.coverViewport(g);
            g.setPaint(VIGNETTE);UiTheme.coverViewport(g);
            g.setComposite(AlphaComposite.SrcOver.derive(.45f+.55f*reveal));
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(GOLD);g.fillRect(LEFT,82,31,2);
            g.setFont(TITLE);
            g.setColor(DARK);g.drawString("Agyu has fallen",LEFT+1,126);
            g.setColor(CREAM);g.drawString("Agyu has fallen",LEFT,125);
            g.setFont(DETAIL);
            g.setColor(MUTED);g.drawString(phase+"  /  "+firstClears+"/"+totalBosses+" bosses defeated",LEFT,145);
            int focused=hovered>=0?hovered:selected;
            for(int i=0;i<choices.length;i++)drawChoice(g,bounds(i),choices[i],i==focused);
            g.setFont(DETAIL);g.setColor(MUTED);
            g.drawString("Up / Down  Select   Enter  Confirm",LEFT,326);
        }finally{g.dispose();}
    }

    private static void drawChoice(Graphics2D g,Rectangle bounds,Action action,boolean focused){
        int x=bounds.x,y=bounds.y,w=bounds.width,h=bounds.height;
        g.setColor(focused?GOLD:BUTTON);g.fillRoundRect(x,y,w,h,5,5);
        g.setColor(focused?CREAM:EDGE);g.drawRoundRect(x,y,w,h,5,5);
        g.setColor(focused?DARK:CREAM);g.setFont(LABEL);
        g.drawString(action.label,x+15,y+20);
        if(!action.shortcut.isEmpty()){
            g.setFont(DETAIL);
            g.setColor(focused?DARK:MUTED);
            g.drawString(action.shortcut,x+w-12-g.getFontMetrics().stringWidth(action.shortcut),y+19);
        }
    }
}
