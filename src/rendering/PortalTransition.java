import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;

/** The scene changes once, under the fully opaque part of the portal effect. */
final class PortalTransition {
    private static final double MIDPOINT=.50,DURATION=1.04;
    private static final BasicStroke RING_STROKE=new BasicStroke(2);
    private TankPortal.Passage passage;
    private double elapsed;

    void begin(TankPortal.Passage next){passage=next;elapsed=0;}
    boolean active(){return passage!=null;}
    void clear(){passage=null;elapsed=0;}

    TankPortal.Passage advance(double dt){
        if(!active())return null;
        double before=elapsed;
        elapsed+=dt;
        TankPortal.Passage swap=before<MIDPOINT&&elapsed>=MIDPOINT?passage:null;
        if(elapsed>=DURATION)clear();
        return swap;
    }

    void draw(Graphics2D target,int x,int y){
        if(!active())return;
        Graphics2D g=(Graphics2D)target.create();
        try{
            boolean arriving=elapsed>=MIDPOINT;
            double phase=arriving?(elapsed-MIDPOINT)/(DURATION-MIDPOINT):elapsed/MIDPOINT;
            double cover=Math.min(1,arriving?(1-phase)*1.13:phase*1.13);
            cover=cover*cover*(3-2*cover);
            Color tint=TankPortal.accent(passage.room());
            g.setColor(new Color(7,10,22,(int)(255*cover)));
            g.fillRect(0,0,GamePanel.VIEW_W,GamePanel.VIEW_H);
            double brightness=arriving?1-phase:Math.min(1,phase*4);
            double spin=elapsed*6;
            int radius=(int)(arriving?14+phase*94:26+phase*22);
            g.setStroke(RING_STROKE);
            for(int i=0;i<3;i++){
                int size=radius+8*i;
                g.setColor(alpha(tint,(int)((190-38*i)*brightness)));
                g.drawArc(x-size,y-size,2*size,2*size,(int)Math.toDegrees(spin)+i*120,112);
            }
            for(int i=0;i<24;i++){
                double angle=i*Math.PI/12+spin*(.7+(i%3)*.15);
                double distance=arriving?(phase*103+10+i%5*6):((1-phase)*79+12+i%5*5);
                int sx=x+(int)(Math.cos(angle)*distance);
                int sy=y+(int)(Math.sin(angle)*distance*.76);
                g.setColor(alpha(i%4==0?Color.WHITE:tint,(int)((215-(i%5)*24)*brightness)));
                int size=i%4==0?3:2;
                g.fillRect(sx,sy,size,size);
            }
            double flash=Math.max(0,1-Math.abs(elapsed-MIDPOINT)/.105);
            if(flash>0){
                g.setColor(alpha(tint,(int)(flash*175)));
                int spread=(int)(116*flash);
                g.fillRect(x-spread,y-1,spread*2,3);
                g.fillRect(x-1,y-spread/3,3,spread*2/3);
            }
        }finally{g.dispose();}
    }

    private static Color alpha(Color color,int opacity){
        return new Color(color.getRed(),color.getGreen(),color.getBlue(),opacity);
    }
}
