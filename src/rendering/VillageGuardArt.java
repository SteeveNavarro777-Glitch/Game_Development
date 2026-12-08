import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Foot-registered village guard poses with the shield and carried item drawn into each frame. */
final class VillageGuardArt {
    enum Uniform { BEARDED, TOPKNOT }
    record Pose(BufferedImage image, int flameX, int flameY) {}

    static final int CELL=64, FOOT_X=32, FOOT_Y=59;
    private static final int FRAMES=3;
    private static Pose[][][][] poses;

    private VillageGuardArt() {}

    static void load() throws IOException {
        if(poses!=null)return;
        BufferedImage atlas;
        try(InputStream stream=Assets.openResource("res/village/guard-poses.png")){
            atlas=ImageIO.read(stream);
        }
        if(atlas==null||atlas.getWidth()!=6*CELL||atlas.getHeight()!=6*CELL||!atlas.getColorModel().hasAlpha())
            throw new IOException("Expected a 384x384 transparent village guard atlas");
        Pose[][][][] loaded=new Pose[Uniform.values().length][4][2][FRAMES];
        Player.Dir[] directions={Player.Dir.DOWN,Player.Dir.RIGHT,Player.Dir.UP};
        for(Uniform uniform:Uniform.values())for(int row=0;row<directions.length;row++){
            Player.Dir dir=directions[row];
            for(int gear=0;gear<2;gear++)for(int frame=0;frame<FRAMES;frame++){
                BufferedImage image=atlas.getSubimage((gear*FRAMES+frame)*CELL,(uniform.ordinal()*3+row)*CELL,CELL,CELL);
                int[] flame=gear==0?new int[]{FOOT_X,FOOT_Y}:findFlame(image,dir);
                Pose pose=new Pose(image,flame[0]-FOOT_X,flame[1]-FOOT_Y);
                loaded[uniform.ordinal()][dir.ordinal()][gear][frame]=pose;
                if(dir==Player.Dir.RIGHT)loaded[uniform.ordinal()][Player.Dir.LEFT.ordinal()][gear][frame]=
                        new Pose(Assets.flip(image),CELL-1-flame[0]-FOOT_X,pose.flameY());
            }
        }
        poses=loaded;
    }

    static Pose pose(Uniform uniform,Player.Dir facing,boolean torch,int frame){
        return poses[uniform.ordinal()][facing.ordinal()][torch?1:0][frame];
    }

    private static int[] findFlame(BufferedImage image,Player.Dir dir) throws IOException {
        int sumX=0,sumY=0,total=0;
        int minX=dir==Player.Dir.DOWN?0:FOOT_X+6;
        int maxX=dir==Player.Dir.DOWN?FOOT_X-6:CELL;
        for(int y=0;y<FOOT_Y-20;y++)for(int x=minX;x<maxX;x++){
            int pixel=image.getRGB(x,y),red=(pixel>>>16)&255,green=(pixel>>>8)&255,blue=pixel&255;
            if((pixel>>>24)<128||red<220||green<150||blue>red-60)continue;
            int weight=green-142;
            sumX+=x*weight;sumY+=y*weight;total+=weight;
        }
        if(total==0)throw new IOException("No visible flame in village guard torch frame facing "+dir);
        return new int[]{sumX/total,sumY/total};
    }
}
