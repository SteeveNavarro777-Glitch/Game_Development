import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Wraps the dialogue once in logical pixels and paginates before drawing. */
final class DialogueText {
    static final Font BODY=new Font(Font.MONOSPACED,Font.PLAIN,12);
    static final int LINE_HEIGHT=14,MAX_ROWS=3,BOSS_WIDTH=294,VILLAGE_WIDTH=319;
    private static final FontMetrics METRICS=metrics();

    private DialogueText(){}

    private static FontMetrics metrics(){
        Graphics2D g=new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB).createGraphics();
        try{return g.getFontMetrics(BODY);}
        finally{g.dispose();}
    }

    static List<List<String>> pages(String text,int width,int rows){
        List<String> lines=wrap(text,width);
        List<List<String>> pages=new ArrayList<>();
        for(int start=0;start<lines.size();start+=rows)
            pages.add(List.copyOf(lines.subList(start,Math.min(start+rows,lines.size()))));
        return List.copyOf(pages);
    }

    static List<String> wrap(String text,int width){
        List<String> lines=new ArrayList<>();
        String current="";
        for(String word:text.strip().split("\\s+")){
            if(word.isEmpty())continue;
            String joined=current.isEmpty()?word:current+" "+word;
            if(METRICS.stringWidth(joined)<=width){current=joined;continue;}
            if(!current.isEmpty())lines.add(current);
            while(METRICS.stringWidth(word)>width&&word.codePointCount(0,word.length())>1){
                int end=word.offsetByCodePoints(0,1);
                while(end<word.length()){
                    int next=word.offsetByCodePoints(end,1);
                    if(METRICS.stringWidth(word.substring(0,next))>width)break;
                    end=next;
                }
                lines.add(word.substring(0,end));
                word=word.substring(end);
            }
            current=word;
        }
        if(!current.isEmpty())lines.add(current);
        return List.copyOf(lines);
    }
}
