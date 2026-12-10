import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;

/** Centers each conversation page around a framed portrait and a fixed, shared text area. */
final class BossDialogueScreen {
    enum Action { ADVANCE, SKIP }

    private static final Font NAME=new Font(Font.SERIF,Font.BOLD,18),
            KEY=new Font(Font.MONOSPACED,Font.BOLD,10);
    private static final Rectangle PANEL=new Rectangle(22,222,436,125);
    static final Rectangle PORTRAIT=new Rectangle(33,233,101,101);
    static final Rectangle TEXT=new Rectangle(151,255,DialogueText.BOSS_WIDTH,53);
    private static final Rectangle SKIP=new Rectangle(151,316,82,21);
    private static final Rectangle NEXT=new Rectangle(277,316,168,21);
    private static final GradientPaint SHADE=new GradientPaint(0,165,UiTheme.shade(0),
            0,GamePanel.VIEW_H,UiTheme.shade(224));

    private BossDialogueScreen(){}

    static Action actionAt(int x,int y){
        if(NEXT.contains(x,y))return Action.ADVANCE;
        if(SKIP.contains(x,y))return Action.SKIP;
        return null;
    }

    static void draw(Graphics2D target,BossDialogue dialogue){
        BossDialogue.Scene scene=dialogue.current();
        BossDialogue.Line line=dialogue.line();
        Graphics2D g=(Graphics2D)target.create();
        try{
            g.setPaint(SHADE);UiTheme.coverViewport(g);
            g.setColor(UiTheme.PANEL);g.fill(PANEL);
            g.setColor(UiTheme.BRASS);g.draw(PANEL);
            g.setColor(UiTheme.GOLD);g.drawLine(PANEL.x+9,PANEL.y+2,PANEL.x+PANEL.width-9,PANEL.y+2);
            drawPortrait(g,portrait(scene,line.agyu()));

            g.setFont(NAME);
            g.setColor(UiTheme.GOLD);
            center(g,line.agyu()?"Agyu":scene.boss().bossName(),TEXT,245);
            g.setColor(UiTheme.BRASS);g.drawLine(TEXT.x,250,TEXT.x+TEXT.width,250);
            drawText(g,line.rows());

            g.setFont(KEY);
            button(g,SKIP,"Esc  Skip",false);
            String prompt=!dialogue.lastLine()?"Next":switch(scene.moment()){
                case BEFORE -> "Fight";
                case HALFWAY -> "Resume fight";
                case AFTER -> "Continue";
            };
            button(g,NEXT,"E / Enter  "+prompt,true);
        }finally{g.dispose();}
    }

    static BufferedImage portrait(BossDialogue.Scene scene,boolean agyu){
        if(agyu)return Portraits.AGYU;
        return switch(scene.boss().identity){
            case BUGTA -> Portraits.BUGTA;
            case BAYLAN -> Portraits.BAYLAN;
            case BAGANI -> scene.moment()==BossDialogue.Moment.HALFWAY?Portraits.BURNING:Portraits.BAGANI;
        };
    }

    /** Head-and-shoulder regions measured on the front-facing idle frames. */
    private static final class Portraits {
        static final BufferedImage AGYU=Assets.idle[0][0].getSubimage(17,9,33,33),
                BUGTA=crop(BossArt.Sheet.TANK,51,9,74),
                BAYLAN=crop(BossArt.Sheet.MAGE,78,0,64),
                BAGANI=crop(BossArt.Sheet.FIGHTER,63,0,72),
                BURNING=crop(BossArt.Sheet.BURNING,63,0,72);

        private static BufferedImage crop(BossArt.Sheet sheet,int x,int y,int size){
            return BossArt.sequence(sheet,BossArt.Anim.IDLE).frame(0).getSubimage(x,y,size,size);
        }
    }

    private static void drawPortrait(Graphics2D g,BufferedImage image){
        g.setPaint(new GradientPaint(0,PORTRAIT.y,UiTheme.PANEL_LIGHT,
                0,PORTRAIT.y+PORTRAIT.height,UiTheme.WELL));
        g.fill(PORTRAIT);
        g.setColor(UiTheme.BRASS);g.draw(PORTRAIT);
        int padding=6;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(image,PORTRAIT.x+padding,PORTRAIT.y+padding,PORTRAIT.width-padding*2,PORTRAIT.height-padding*2,null);
    }

    private static void drawText(Graphics2D parent,List<String> rows){
        Graphics2D g=(Graphics2D)parent.create();
        try{
            g.clip(TEXT);g.setFont(DialogueText.BODY);g.setColor(UiTheme.CREAM);
            int baseline=TEXT.y+(TEXT.height-rows.size()*DialogueText.LINE_HEIGHT)/2+g.getFontMetrics().getAscent();
            for(String row:rows){center(g,row,TEXT,baseline);baseline+=DialogueText.LINE_HEIGHT;}
        }finally{g.dispose();}
    }

    private static void button(Graphics2D g,Rectangle bounds,String label,boolean primary){
        g.setColor(primary?UiTheme.WALNUT:UiTheme.WELL);g.fill(bounds);
        g.setColor(primary?UiTheme.GOLD:UiTheme.BRASS);g.draw(bounds);
        g.setColor(primary?UiTheme.CREAM:UiTheme.MUTED);center(g,label,bounds,bounds.y+14);
    }

    private static void center(Graphics2D g,String text,Rectangle bounds,int baseline){
        g.drawString(text,bounds.x+(bounds.width-g.getFontMetrics().stringWidth(text))/2,baseline);
    }
}
