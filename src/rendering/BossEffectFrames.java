import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Locale;

/** Loads compact alpha frames once and culls effect draws against the current buffer. */
final class BossEffectFrames {
    private BossEffectFrames(){}

    static BufferedImage[] load(String folder,String effect,int count)throws IOException{
        BufferedImage[] frames=new BufferedImage[count];
        for(int i=0;i<count;i++){
            String path=String.format(Locale.ROOT,"res/bosses/%s/%s/%03d.png",folder,effect,i);
            BufferedImage source=Assets.readImage(path);
            if(!source.getColorModel().hasAlpha())throw new IOException("Boss effect needs transparency: "+path);
            int width=Math.min(256,source.getWidth()),height=Math.min(256,source.getHeight());
            BufferedImage frame=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=frame.createGraphics();
            try{
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(source,0,0,width,height,null);
            }finally{g.dispose();}
            frames[i]=frame;
        }
        return frames;
    }

    static void draw(Graphics2D g,BufferedImage frame,double x,double y,double angle,int width,int height,boolean fromOrigin){
        int cx=(int)Math.round(x),cy=(int)Math.round(y);
        int margin=fromOrigin?width+height:Math.max(width,height);
        if(!g.hitClip(cx-margin,cy-margin,margin*2+1,margin*2+1))return;
        int left=fromOrigin?0:-width/2;
        if(angle==0){
            g.drawImage(frame,cx+left,cy-height/2,width,height,null);
        }else{
            var original=g.getTransform();
            try{
                g.translate(x,y);g.rotate(angle);
                g.drawImage(frame,left,-height/2,width,height,null);
            }finally{g.setTransform(original);}
        }
    }
}
