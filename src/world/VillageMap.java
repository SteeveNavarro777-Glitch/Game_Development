/* FILE PURPOSE: MAP UI | Cached terrain map and current player/quest markers.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** Terrain is cached once per world; Agyu and quest markers remain live. */
final class VillageMap {
    static final Color PLAYER_COLOR=new Color(0x7EFF75), HOME_COLOR=new Color(0xEBD6A2),
            GATE_COLOR=new Color(0xD2A05C), QUEST_COLOR=new Color(0xFFD281), ALARM_COLOR=new Color(0xF56752);
    private static final Color INK=new Color(0x152920),LIGHT=new Color(0xD5FFBC);
    private static final Color[] GROUND={
        new Color(0x476548),new Color(0xBB9F71),new Color(0x237873),
        new Color(0x684D39),new Color(0xDBC79A),new Color(0xC98E56),new Color(0xBB9F71),new Color(0x67715C),new Color(0x237873)};
    private static final Color[] CANOPY={new Color(0x2C4938),new Color(0x35553F),new Color(0x3A5A42)};
    private static final Color BANK=new Color(0x71B0A4);
    private static final Color ROOF_EDGE=new Color(0x3D3325),ROOF_DARK=new Color(0x866337),ROOF_LIGHT=new Color(0xBE9A59);
    private static final Font LABEL_FONT=new Font("Monospaced",Font.BOLD,9);
    private static final BasicStroke OUTLINE=new BasicStroke(2),THIN=new BasicStroke(1);
    private static final BasicStroke ROUTE=new BasicStroke(1,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND,1,new float[]{2,2},0);
    private static final Polygon SMALL=new Polygon(new int[]{0,3,0,-3},new int[]{-4,3,1,3},4);
    private static final Polygon LARGE=new Polygon(new int[]{0,5,0,-5},new int[]{-7,5,2,5},4);
    private final World world;
    private final BufferedImage terrain=new BufferedImage(256,192,BufferedImage.TYPE_INT_RGB);
    // [BLOCK: FUNCTION] VillageMap.VillageMap - Initialize VillageMap state.
    VillageMap(World world){
        this.world=world;
        Graphics2D g=terrain.createGraphics();
        try{
            boolean[][] wooded=new boolean[world.rows][world.cols];
            for(World.Tree tree:world.trees){
                int cellX=World.col(tree.x),cellY=World.row(tree.y);
                for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++)
                    if(world.inside(cellX+dx,cellY+dy))wooded[cellY+dy][cellX+dx]=true;
            }
            for(int r=0;r<world.rows;r++)for(int c=0;c<world.cols;c++){
                int left=cacheX(c*World.T),top=cacheY(r*World.T),right=cacheX((c+1)*World.T),bottom=cacheY((r+1)*World.T);
                int kind=world.tile[r][c];ArenaBiome biome=world.forest.biomeAt(c,r);
                Color tint=GROUND[kind];
                if(kind==World.GRASS){
                    if(wooded[r][c])tint=CANOPY[((r/3)*17+(c/3)*11)%CANOPY.length];
                    else if(biome!=null)tint=biome.mapColor;
                }
                g.setColor(tint);
                g.fillRect(left,top,right-left,bottom-top);
                if(kind==World.WATER||kind==World.CULVERT){
                    g.setColor(BANK);
                    if(r>0&&world.tile[r-1][c]!=World.WATER)g.drawLine(left,top,right-1,top);
                    if(c>0&&world.tile[r][c-1]!=World.WATER)g.drawLine(left,top,left,bottom-1);
                }else if(kind==World.BRIDGE){
                    g.setColor(ROOF_DARK);g.drawLine(left,top,right-1,top);
                }
            }
            for(World.Building house:world.buildings){
                Rectangle2D box=house.footprint;
                int left=cacheX(box.getMinX()),top=cacheY(box.getMinY());
                int width=Math.max(3,cacheX(box.getMaxX())-left),height=Math.max(3,cacheY(box.getMaxY())-top);
                g.setColor(ROOF_EDGE);g.fillRect(left-1,top-1,width+2,height+2);
                g.setColor(ROOF_DARK);g.fillRect(left,top,width,height);
                g.setColor(ROOF_LIGHT);g.fillRect(left,top,width,Math.max(1,height/2));
                g.setColor(ROOF_EDGE);g.drawLine(left,top+height/2,left+width-1,top+height/2);
            }
            world.mountain.drawOverview(g,256,192);
        }finally{g.dispose();}
    }
    // [BLOCK: FUNCTION] VillageMap.cacheX - Handle cache x for VillageMap.
    private int cacheX(double x){return (int)Math.round(x/(world.cols*World.T)*256);}
    // [BLOCK: FUNCTION] VillageMap.cacheY - Handle cache y for VillageMap.
    private int cacheY(double y){return (int)Math.round(y/(world.rows*World.T)*192);}
    // [BLOCK: FUNCTION] VillageMap.draw - Render draw using the current graphics state.
    void draw(Graphics2D target,Player player,QuestLog quests,int x,int y,int width,int height,double alpha,boolean labels){
        draw(target,player,quests,x,y,width,height,alpha,labels,null);
    }
    void draw(Graphics2D target,Player player,QuestLog quests,int x,int y,int width,int height,double alpha,boolean labels,Palisade.Gate alarm){
        if(width<=0||height<=0)return;
        Graphics2D g=(Graphics2D)target.create();
        try{
            g.clipRect(x,y,width,height);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(terrain,x,y,width,height,null);
            boolean large=width>=256;g.setFont(LABEL_FONT);
            for(int i=0;i<TankPortal.ROOMS.length;i++){
                BossIdentity boss=BossIdentity.inClearing(i+1);
                int ax=x+(int)Math.round((TankPortal.entranceColumn(i)+.5)/world.cols*width);
                int ay=y+(int)Math.round((TankPortal.entranceRow(i)+.5)/world.rows*height);
                int radius=large?5:3;
                int[] diamondX={ax,ax+radius,ax,ax-radius},diamondY={ay-radius,ay,ay+radius,ay};
                g.setColor(quests.done(boss.questId)?new Color(0x8DC779):TankPortal.accent(i));
                g.fillPolygon(diamondX,diamondY,4);
                g.setColor(INK);g.drawPolygon(diamondX,diamondY,4);
                if(labels&&large)label(g,boss.name(),ax,ay,x,y,width,height);
            }
            if(labels&&large){
                label(g,"WATERFALL",x+(int)Math.round(176.5/world.cols*width),y+(int)Math.round(51.0/world.rows*height),x,y,width,height);
            }
            for(Palisade.Gate gate:world.palisade.gates()){
                Rectangle2D box=gate.closed;
                int gx=x+(int)Math.round(box.getCenterX()/(world.cols*World.T)*width);
                int gy=y+(int)Math.round(box.getCenterY()/(world.rows*World.T)*height);
                boolean horizontal=gate.side==Palisade.Side.NORTH||gate.side==Palisade.Side.SOUTH;
                int span=large?5:2;
                g.setColor(new Color(0x2D291C));g.fillRect(gx-(horizontal?span:1)-1,gy-(horizontal?1:span)-1,horizontal?span*2+3:5,horizontal?5:span*2+3);
                g.setColor(gate.open()?new Color(0x8DAF71):GATE_COLOR);
                if(horizontal){g.fillRect(gx-span,gy-1,span*2+1,3);if(gate.open()){g.setColor(GROUND[1]);g.fillRect(gx,gy-1,1,3);}}
                else{g.fillRect(gx-1,gy-span,3,span*2+1);if(gate.open()){g.setColor(GROUND[1]);g.fillRect(gx-1,gy,3,1);}}
                if(gate==alarm){
                    int radius=large?8:4;
                    g.setColor(new Color(0xFFAB7C));g.drawOval(gx-radius,gy-radius,radius*2,radius*2);
                    g.setColor(ALARM_COLOR);g.fillRect(gx-1,gy-1,3,3);
                }
            }
            World.Building home=world.home.house;
            int hx=x+(int)Math.round(home.doorX()/(world.cols*World.T)*width);
            int hy=y+(int)Math.round(home.y/(world.rows*World.T)*height);
            int roof=large?5:3;
            g.setColor(INK);g.fillRect(hx-roof-1,hy-roof-1,roof*2+3,roof*2+3);
            g.setColor(HOME_COLOR);g.fillPolygon(new int[]{hx-roof,hx,hx+roof},new int[]{hy,hy-roof,hy},3);
            g.fillRect(hx-roof+1,hy,roof*2-1,roof);
            double blend=Math.max(0,Math.min(1,alpha));
            double feetX=player.px+(player.x-player.px)*blend,feetY=player.py+(player.y-player.py)*blend;
            if(TankPortal.roomIndex(feetX,feetY)>=0)return;
            if(AgyuHome.contains(feetX,feetY)){feetX=home.doorX();feetY=home.y+World.T;}
            g.translate(Math.round(x+feetX/(world.cols*World.T)*width),Math.round(y+feetY/(world.rows*World.T)*height));
            g.rotate(switch(player.dir){case UP->0;case RIGHT->Math.PI/2;case DOWN->Math.PI;case LEFT->-Math.PI/2;});
            Polygon arrow=large?LARGE:SMALL;
            g.setStroke(OUTLINE);g.setColor(INK);g.drawPolygon(arrow);
            g.setColor(PLAYER_COLOR);g.fillPolygon(arrow);g.setStroke(THIN);g.setColor(LIGHT);
            g.drawLine(0,large?-4:-2,0,0);
        }finally{g.dispose();}
    }
    // [BLOCK: OPTIONAL MAP TARGET] A small hollow gold marker keeps the terrain and player arrow visible.
    void drawQuestPin(Graphics2D g,int x,int y,int width,int height,double worldX,double worldY){
        int px=x+(int)Math.round(worldX/(world.cols*World.T)*width);
        int py=y+(int)Math.round(worldY/(world.rows*World.T)*height);
        g.setColor(INK);g.drawPolygon(new int[]{px,px+6,px,px-6},new int[]{py-6,py,py+6,py},4);
        g.setColor(QUEST_COLOR);g.drawPolygon(new int[]{px,px+5,px,px-5},new int[]{py-5,py,py+5,py},4);
    }

    void drawRoute(Graphics2D target,Rectangle bounds,List<Point> path){
        if(path.size()<2)return;
        Graphics2D g=(Graphics2D)target.create();
        try{
            g.clip(bounds);g.setStroke(ROUTE);g.setColor(QUEST_COLOR);
            Point before=path.get(0);
            for(int i=1;i<path.size();i++){
                Point next=path.get(i);
                g.drawLine(bounds.x+(int)((before.x+.5)/world.cols*bounds.width),
                        bounds.y+(int)((before.y+.5)/world.rows*bounds.height),
                        bounds.x+(int)((next.x+.5)/world.cols*bounds.width),
                        bounds.y+(int)((next.y+.5)/world.rows*bounds.height));
                before=next;
            }
        }finally{g.dispose();}
    }
    // [BLOCK: MAP WAYFINDING] VillageMap.label - Keep remote clearing and mountain labels inside the full-map viewport.
    private void label(Graphics2D g,String text,int sx,int sy,int x,int y,int width,int height){
        int tw=g.getFontMetrics().stringWidth(text),tx=Math.max(x+2,Math.min(x+width-tw-2,sx-tw/2));
        int ty=Math.max(y+10,Math.min(y+height-3,sy-4));
        g.setColor(INK);g.fillRect(tx-1,ty-8,tw+2,10);g.setColor(new Color(0xE7CF9C));g.drawString(text,tx,ty);
    }
}
