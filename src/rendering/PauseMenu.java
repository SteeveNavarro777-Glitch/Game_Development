import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/** Paused navigation with the lobby's settings and a confirmation for restarting. */
final class PauseMenu {
    enum Action { NONE, PLAY, RESTART, SAVE_AND_QUIT }
    private enum Page { MAIN, OPTIONS, RESTART }
    private static final String[] LABELS={"Play", "Restart", "Options", "Save and Quit"};
    private static final Color GOLD=new Color(0xEBC476),CREAM=new Color(0xF6E7C9),BROWN=new Color(0x745133);
    private static final Font TITLE=new Font(Font.SERIF,Font.BOLD,24),BUTTON=new Font(Font.SERIF,Font.BOLD,16),
            DETAIL=new Font(Font.MONOSPACED,Font.PLAIN,10);
    private static final Rectangle[] CONFIRM={new Rectangle(138,194,94,30),new Rectangle(248,194,94,30)};
    private static final Rectangle CLOSE=new Rectangle(227,279,26,26);
    private Page page=Page.MAIN;
    private int selected,hovered=-1;
    private String error;

    void open(){go(Page.MAIN,0);error=null;}
    void saveFailed(){error="Could not save your journey. Try again.";}
    private void go(Page next,int index){page=next;selected=index;hovered=-1;}

    static Rectangle button(int index){return new Rectangle(146,111+index*39,188,30);}

    boolean optionsOpen(){return page==Page.OPTIONS;}

    Action update(KeyHandler.Input input,TitleMenu title){
        if(optionsOpen()){
            if(input.pressed(KeyHandler.TITLE_MENU)){
                title.options().close();
                return Action.SAVE_AND_QUIT;
            }
            return optionsResult(title.options().update(input),title);
        }
        if(input.pressed(KeyHandler.PAUSE))return back(title);
        if(input.pressed(KeyHandler.TITLE_MENU))return Action.SAVE_AND_QUIT;
        boolean across=input.pressed(KeyHandler.MENU_LEFT|KeyHandler.MENU_RIGHT);
        if(input.pressed(KeyHandler.MENU_UP|KeyHandler.MENU_DOWN)||(page==Page.RESTART&&across)){
            selected=Math.floorMod(selected+(input.pressed(KeyHandler.MENU_UP|KeyHandler.MENU_LEFT)?-1:1),page==Page.MAIN?4:2);
            hovered=-1;
        }
        if(input.pressed(KeyHandler.START))return activate(selected,title);
        return Action.NONE;
    }

    boolean hover(int x,int y,TitleMenu title){
        if(optionsOpen())return title.options().hover(x,y);
        hovered=targetAt(x,y);
        return hovered!=-1;
    }
    Action click(int x,int y,TitleMenu title){
        if(optionsOpen())return optionsResult(title.options().click(x,y),title);
        int target=targetAt(x,y);
        if(target==-2)return back(title);
        return target<0?Action.NONE:activate(target,title);
    }

    private int targetAt(int x,int y){
        if(page==Page.MAIN){
            if(CLOSE.contains(x,y))return -2;
            for(int i=0;i<LABELS.length;i++)if(button(i).contains(x,y))return i;
        }else for(int i=0;i<CONFIRM.length;i++)if(CONFIRM[i].contains(x,y))return i;
        return -1;
    }

    private Action optionsResult(AudioOptions.Result result,TitleMenu title){
        if(result==AudioOptions.Result.NONE)return Action.NONE;
        title.options().close();
        title.playClick();
        go(Page.MAIN,2);
        return result==AudioOptions.Result.RETURN?Action.PLAY:Action.NONE;
    }

    private Action back(TitleMenu title){
        title.playClick();
        if(page==Page.MAIN)return Action.PLAY;
        go(Page.MAIN,1);
        return Action.NONE;
    }

    private Action activate(int index,TitleMenu title){
        error=null;
        title.playClick();
        if(page==Page.RESTART){
            if(index==0)return Action.RESTART;
            go(Page.MAIN,1);return Action.NONE;
        }
        return switch(index){
            case 0 -> Action.PLAY;
            case 1 -> {go(Page.RESTART,1);yield Action.NONE;}
            case 2 -> {title.options().open();go(Page.OPTIONS,0);yield Action.NONE;}
            default -> Action.SAVE_AND_QUIT;
        };
    }

    void draw(Graphics2D target,TitleMenu title){
        Graphics2D g=(Graphics2D)target.create();
        try{
            g.setColor(new Color(3,7,13,190));
            g.fillRect(0,0,GamePanel.VIEW_W,GamePanel.VIEW_H);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int focus=hovered>=0?hovered:selected;
            if(optionsOpen()){title.options().draw(g,true);return;}
            if(page==Page.RESTART){
                frame(g,new Rectangle(116,112,248,136),10,false);
                text(g,"Restart journey?",240,148,TITLE,GOLD);
                text(g,"This resets the current run.",240,173,DETAIL,CREAM);
                drawButton(g,CONFIRM[0],"Restart",focus==0);
                drawButton(g,CONFIRM[1],"Cancel",focus==1);
                return;
            }
            frame(g,new Rectangle(123,66,234,224),12,false);
            frame(g,new Rectangle(173,54,134,39),9,false);
            text(g,"Paused",240,81,TITLE,GOLD);
            for(int i=0;i<LABELS.length;i++)drawButton(g,button(i),LABELS[i],focus==i&&hovered!=-2);
            frame(g,CLOSE,8,hovered==-2);
            text(g,"×",240,298,BUTTON,GOLD);
            if(error!=null)text(g,error,240,325,DETAIL,new Color(0xFFD0A4));
        }finally{g.dispose();}
    }

    private static void drawButton(Graphics2D g,Rectangle bounds,String label,boolean focused){
        frame(g,bounds,7,focused);
        text(g,label,bounds.x+bounds.width/2,bounds.y+21,BUTTON,focused?GOLD:CREAM);
    }

    private static void frame(Graphics2D g,Rectangle r,int cut,boolean focused){
        int x=r.x,y=r.y,w=r.width,h=r.height;
        Polygon border=new Polygon(new int[]{x+cut,x+w-cut,x+w,x+w,x+w-cut,x+cut,x,x},
                new int[]{y,y,y+cut,y+h-cut,y+h,y+h,y+h-cut,y+cut},8);
        g.setPaint(new GradientPaint(0,y,new Color(focused?0x59462F:0x38342B),0,y+h,new Color(0x201D1C)));
        g.fillPolygon(border);
        g.setColor(focused?GOLD:BROWN);g.drawPolygon(border);
        g.setColor(GOLD);g.drawLine(x+cut+2,y+2,x+w-cut-2,y+2);
    }

    private static void text(Graphics2D g,String value,int x,int y,Font font,Color color){
        g.setFont(font);
        int left=x-g.getFontMetrics().stringWidth(value)/2;
        g.setColor(new Color(0x17120E));g.drawString(value,left+1,y+1);
        g.setColor(color);g.drawString(value,left,y);
    }
}
