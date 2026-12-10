import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Small daytime birds with cached pixel poses and flights between roof and canopy perches. */
final class BirdFlocks {
    private static final int CELL_TILES=16, W=15, H=11;
    private static final int[] COLORS={0,0xff263443,0xff526b86,0xff83a8bf,0xffc4dce5,0xfff3e5bf,0xffc28b53};
    private static final BufferedImage[][] POSES=makePoses();
    private static final int[] WING_BEAT={1,2,3,2};
    private final List<Flight> flights;

    BirdFlocks(World world,long seed){
        Random random=new Random(seed);
        List<Flight> routes=new ArrayList<>();
        List<World.Building> houses=world.buildings;
        for(int i=0;i<houses.size();i++){
            World.Building a=houses.get(i);
            World.Building nearest=null;
            double closest=Double.MAX_VALUE;
            for(World.Building b:houses){
                if(b==a||Math.abs(a.x-b.x)<48)continue;
                double distance=Math.hypot(a.x-b.x,1.5*(a.y-b.y));
                if(distance<closest){nearest=b;closest=distance;}
            }
            if(nearest!=null){
                int offset=(i%2==0)?12:-12;
                add(routes,random,(int)a.x+offset,a.roofY()+10,
                        (int)nearest.x-offset,nearest.roofY()+10,24+random.nextInt(20));
            }
        }

        int columns=(world.cols+CELL_TILES-1)/CELL_TILES;
        int rows=(world.rows+CELL_TILES-1)/CELL_TILES;
        World.Tree[] first=new World.Tree[columns*rows],second=new World.Tree[first.length];
        for(World.Tree tree:world.trees){
            if(!world.forest.contains(tree.x,tree.y))continue;
            int cell=World.row(tree.y)/CELL_TILES*columns+World.col(tree.x)/CELL_TILES;
            World.Tree perch=first[cell];
            if(perch==null)first[cell]=tree;
            else if(second[cell]==null&&Math.abs(tree.x-perch.x)>100
                    &&Math.hypot(tree.x-perch.x,tree.y-perch.y)<325)second[cell]=tree;
        }
        for(int i=0;i<first.length;i++){
            World.Tree a=first[i],b=second[i];
            if(b==null)continue;
            add(routes,random,(int)a.x-12,(int)a.y-116,(int)b.x+10,(int)b.y-118,32+random.nextInt(24));
            if(i%3==0)add(routes,random,(int)b.x-12,(int)b.y-119,(int)a.x+10,(int)a.y-120,45);
        }
        flights=List.copyOf(routes);
    }

    private static void add(List<Flight> routes,Random random,int ax,int ay,int bx,int by,int height){
        double travel=Math.max(1.4,Math.hypot(bx-ax,by-ay)/63);
        double rest=1.1+random.nextDouble()*1.2;
        routes.add(new Flight(ax,ay,bx,by,height,travel,rest,random.nextDouble()*2*(travel+rest),
                Math.min(ax,bx)-W,Math.max(ax,bx)+W,Math.min(ay,by)-height-H,Math.max(ay,by)+2));
    }

    void draw(Graphics2D g,DayNightCycle clock,int cx,int cy,int width,int height,double time){
        if(clock.night())return;
        for(Flight flight:flights){
            if(flight.right<=cx||flight.left>=cx+width||flight.bottom<=cy||flight.top>=cy+height)continue;
            flight.draw(g,cx,cy,time);
        }
    }

    private record Flight(int ax,int ay,int bx,int by,int height,double travel,double rest,double offset,
                          int left,int right,int top,int bottom){
        void draw(Graphics2D g,int cx,int cy,double time){
            double leg=travel+rest;
            double phase=(time+offset)%(2*leg);
            boolean back=phase>=leg;
            double elapsed=(back?phase-leg:phase)-rest;
            double progress=Math.max(0,elapsed/travel);
            double arc=Math.sin(Math.PI*progress);
            double glide=progress*progress*(3-2*progress);
            double factor=back?1-glide:glide;
            int x=(int)Math.round(ax+(bx-ax)*factor);
            int y=(int)Math.round(ay+(by-ay)*factor-height*arc);
            int frame=elapsed<0?0:WING_BEAT[(int)(elapsed*14)%WING_BEAT.length];
            int direction=((bx<ax)^back)?1:0;
            g.drawImage(POSES[direction][frame],x-cx-W/2,y-cy-H+1,null);
        }
    }

    private static BufferedImage[][] makePoses(){
        String[][] pixels={
            {
                "", "", "", ".........111", "........13461", "...11..12351",
                "..1221123451", "...123334451", "....1122341", ".......1616", ".......6.6"
            },{
                "....11", "...1231", "....1241", ".....1241.111", "......12313461", "..11...123451",
                "...121123451", "....1233441", ".....11111", "", ""
            },{
                "", "", "", "..........111", ".........13461", "..111...12351",
                "...1221123441", "....12333441", "......11211", "", ""
            },{
                "", "", "", "..........111", ".........13461", "..11....12351",
                "...1211123441", "....11223341", ".......1241", "......1241", "......111"
            }
        };
        BufferedImage[][] poses=new BufferedImage[2][pixels.length];
        for(int pose=0;pose<pixels.length;pose++)for(int direction=0;direction<2;direction++){
            BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
            for(int y=0;y<H;y++)for(int x=0;x<pixels[pose][y].length();x++){
                char pixel=pixels[pose][y].charAt(x);
                if(pixel!='.')image.setRGB(direction==0?x:W-1-x,y,COLORS[pixel-'0']);
            }
            poses[direction][pose]=image;
        }
        return poses;
    }
}
