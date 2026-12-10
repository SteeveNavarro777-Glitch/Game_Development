import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;

/** A temporary ally that shares the summoner's arena and has its own attack telegraphs. */
final class BossMinion extends Enemy {
    enum Move { CLEAVE, SLAM, VOLLEY, RUNE, LUNGE }

    enum Kind {
        OX("Impasugong Horn", Move.CLEAVE, 7, 54, 59, 0, 0xE1AD64),
        BULWARK("Sumilao Bulwark", Move.CLEAVE, 9, 40, 52, 0, 0xB2CD78),
        STONEBACK("Fortich Stoneback", Move.SLAM, 8, 43, 66, 0, 0xC6D19B),
        HYDRA("Manupali Threefang", Move.VOLLEY, 7, 49, 136, 3, 0x66D3C2),
        ARCHER("Sawaga Reedbow", Move.VOLLEY, 6, 55, 163, 1, 0xD5E895),
        LANTERN("Tagoloan Lantern", Move.RUNE, 6, 51, 138, 0, 0x8AE9FC),
        FORGEGUARD("Lantapan Forgeguard", Move.SLAM, 8, 49, 63, 0, 0xFFBA79),
        DRAKE("Musuan Emberwing", Move.VOLLEY, 8, 62, 103, 5, 0xFF885B),
        SKYBLADE("Pangantucan Skyblade", Move.LUNGE, 7, 71, 110, 0, 0xEF9BDB);

        final String title;
        final Move move;
        final int health, speed, reach, shots;
        final Color color;

        Kind(String title, Move move, int health, int speed, int reach, int shots, int rgb) {
            this.title=title;this.move=move;this.health=health;this.speed=speed;
            this.reach=reach;this.shots=shots;this.color=new Color(rgb);
        }
    }

    private enum Phase { ARRIVE, APPROACH, WINDUP, LUNGE, RECOVER }
    private static final double ARRIVAL_TIME=.70, LIFETIME=15;
    private static final int[][] CARDINALS={{1,0},{-1,0},{0,1},{0,-1}};
    private static final Color SHADOW=new Color(0,0,0,80), HEALTH_BACK=new Color(0x291F27);
    private static final Kind[] KINDS=Kind.values();
    private static final class Shot {
        double x,y,dx,dy,remaining=1.45;
        Shot(double x,double y,double angle,double speed){
            this.x=x;this.y=y;dx=Math.cos(angle)*speed;dy=Math.sin(angle)*speed;
        }
    }

    private final ArenaBoss owner;
    final Kind kind;
    private final ArrayList<Shot> shots=new ArrayList<>();
    private Phase phase=Phase.ARRIVE;
    private Player.Dir facing=Player.Dir.RIGHT;
    private boolean mirrored,hit;
    private double clock,angle,targetX,targetY;

    BossMinion(ArenaBoss owner,Kind kind,double x,double y){
        super(x,y,kind.health,-3);
        this.owner=owner;this.kind=kind;
    }

    static Kind forBoss(BossIdentity identity,int variant){return KINDS[identity.ordinal()*3+variant];}
    boolean ownerDisengaged(){return !owner.engaged();}
    @Override protected double speed(){return kind.speed;}
    @Override protected int contactDamage(){return 0;}
    @Override boolean claimDefeat(){return false;}
    @Override boolean removable(){return ownerDisengaged()||t>=LIFETIME||super.removable();}
    @Override Rectangle2D.Double hurtBox(){return new Rectangle2D.Double(x-19,y-49,38,49);}
    @Override protected boolean positionAllowed(World world){
        return owner.inside(x,y,.96);
    }

    @Override public void damage(int amount,double fromX,double fromY){
        if(amount<=0||!alive()||ownerDisengaged()||t>=LIFETIME)return;
        if(kind==Kind.BULWARK&&phase==Phase.APPROACH&&ShieldGuard.faces(facing,fromX-x,fromY-y,.48)){
            amount=Math.max(1,amount/2);
        }
        super.damage(amount,fromX,fromY);
        GameSfx.nearby("minion_hit",x,y);
        if(!alive())shots.clear();
    }

    @Override void update(double dt,Player player,World world,int[][] flow){
        if(dt<=0||!Double.isFinite(dt)||ownerDisengaged()||!player.alive()||t>=LIFETIME)return;
        if(!alive()){deathTime+=dt;return;}
        t+=dt;
        if(t>=LIFETIME){Fx.poof(x,y-6);shots.clear();return;}
        flash=Math.max(0,flash-dt);
        refreshNightPower(world);
        updateShots(dt,player,world);
        if(kbx*kbx+kby*kby>1){
            moveThroughWorld(kbx*dt*.5,kby*dt*.5,world);
            double damping=Math.exp(-10*dt);kbx*=damping;kby*=damping;
        }
        clock+=dt;
        switch(phase){
            case ARRIVE -> {if(clock>=ARRIVAL_TIME)enter(Phase.APPROACH);}
            case APPROACH -> {
                double distance=Math.hypot(player.x-x,player.y-y);
                face(player);
                if(distance<=kind.reach&&ArenaBoss.clearLine(x,y,player.x,player.y,world)){
                    targetX=player.x;targetY=player.y;angle=Math.atan2(targetY-y,targetX-x);
                    enter(Phase.WINDUP);
                }else advance(player.x,player.y,speed()*pursuitMultiplier()*dt,flow,world);
            }
            case WINDUP -> {
                if(clock>=.55+.10*(kind.ordinal()%3))strike(player,world);
            }
            case LUNGE -> {
                double travelTime=Math.min(dt,Math.max(0,.39-(clock-dt)));
                moveThroughWorld(Math.cos(angle)*245*travelTime,Math.sin(angle)*245*travelTime,world);
                if(!hit&&squareDistance(player.x,player.y,x,y)<35*35&&ArenaBoss.clearLine(x,y,player.x,player.y,world)){
                    player.damage(attackDamage(1),x,y);hit=true;
                }
                if(clock>=.39)enter(Phase.RECOVER);
            }
            case RECOVER -> {
                if(clock>=.9)enter(Phase.APPROACH);
            }
        }
    }

    private void strike(Player player,World world){
        enter(Phase.RECOVER);
        GameSfx.nearby("minion_attack",x,y);
        switch(kind.move){
            case CLEAVE -> {
                double dx=player.x-x,dy=player.y-y,range=Math.hypot(dx,dy);
                if(range<=kind.reach&&dx*Math.cos(angle)+dy*Math.sin(angle)>=range*.30
                        &&ArenaBoss.clearLine(x,y,player.x,player.y,world))player.damage(attackDamage(1),x,y);
                burst(x+Math.cos(angle)*30,y+Math.sin(angle)*30);
            }
            case SLAM -> {
                areaHit(player,world,x,y,kind.reach);
                burst(x,y);
            }
            case RUNE -> {
                if(ArenaBoss.clearLine(x,y,targetX,targetY,world))areaHit(player,world,targetX,targetY,29);
                burst(targetX,targetY);
            }
            case VOLLEY -> {
                double shotSpeed=kind==Kind.ARCHER?228:kind==Kind.DRAKE?161:145;
                for(int i=0;i<kind.shots&&shots.size()<8;i++)shots.add(new Shot(x,y,angle+(i-(kind.shots-1)*.5)*.23,shotSpeed));
                burst(x,y);
            }
            case LUNGE -> {
                hit=false;
                enter(Phase.LUNGE);
                burst(x,y);
            }
        }
    }

    private void areaHit(Player player,World world,double atX,double atY,int radius){
        if(!player.airborne()&&squareDistance(player.x,player.y,atX,atY)<=radius*radius
                &&ArenaBoss.clearLine(atX,atY,player.x,player.y,world))
            player.damage(attackDamage(1),x,y);
    }

    private void updateShots(double dt,Player player,World world){
        for(int i=shots.size()-1;i>=0;i--){
            Shot shot=shots.get(i);shot.remaining-=dt;
            if(shot.remaining<=0){shots.remove(i);continue;}
            int steps=Math.max(1,(int)Math.ceil(Math.hypot(shot.dx,shot.dy)*dt/4));
            for(int step=0;step<steps;step++){
                shot.x+=shot.dx*dt/steps;shot.y+=shot.dy*dt/steps;
                if(world.blocked(new Rectangle2D.Double(shot.x-2,shot.y-2,4,4))){
                    shots.remove(i);break;
                }
                if(squareDistance(shot.x,shot.y,player.x,player.y)<14*14){
                    player.damage(attackDamage(1),shot.x-shot.dx*.1,shot.y-shot.dy*.1);
                    shots.remove(i);break;
                }
            }
        }
    }

    private void face(Player player){
        double dx=player.x-x,dy=player.y-y;
        if(Math.abs(dx)>3)mirrored=dx<0;
        facing=Math.abs(dx)>=Math.abs(dy)?(dx<0?Player.Dir.LEFT:Player.Dir.RIGHT):(dy<0?Player.Dir.UP:Player.Dir.DOWN);
    }

    private void advance(double tx,double ty,double travel,int[][] flow,World world){
        double dx=tx-x,dy=ty-y,range=Math.hypot(dx,dy);
        if(range<.01)return;
        double previousX=x,previousY=y;
        travel=Math.min(travel,range);
        moveThroughWorld(dx*travel/range,dy*travel/range,world);
        if(flow==null||squareDistance(x,y,previousX,previousY)>travel*travel*.20)return;
        int c=World.col(x),r=World.row(y),best=flow[r][c];
        int nextC=c,nextR=r;
        for(int[] d:CARDINALS){
            int nx=c+d[0],ny=r+d[1];
            if(world.walkable(nx,ny)&&flow[ny][nx]>=0&&(best<0||flow[ny][nx]<best)){
                best=flow[ny][nx];nextC=nx;nextR=ny;
            }
        }
        if(nextC!=c||nextR!=r)advance((nextC+.5)*World.T,(nextR+.5)*World.T,travel,null,world);
    }

    private void enter(Phase next){phase=next;clock=0;}
    private void burst(double impactX,double impactY){
        Fx.burst(impactX,impactY-4,kind.color.getRGB()&0xFFFFFF,9,62,.32,-10,2);
    }
    private static double squareDistance(double ax,double ay,double bx,double by){
        double dx=ax-bx,dy=ay-by;return dx*dx+dy*dy;
    }

    void drawGround(Graphics2D target,int cx,int cy){
        if(!alive()||removable()||(phase!=Phase.WINDUP&&phase!=Phase.ARRIVE))return;
        Graphics2D g=(Graphics2D)target.create();
        try{
            int sx=(int)x-cx,sy=(int)y-cy;
            Color shade=new Color(kind.color.getRed(),kind.color.getGreen(),kind.color.getBlue(),65);
            if(phase==Phase.ARRIVE){circle(g,sx,sy,24,shade);return;}
            switch(kind.move){
                case RUNE -> circle(g,(int)targetX-cx,(int)targetY-cy,29,shade);
                case SLAM -> circle(g,sx,sy,kind.reach,shade);
                case CLEAVE, VOLLEY -> {
                    double extent=kind.move==Move.CLEAVE?145:Math.max(9,14*kind.shots);
                    int r=kind.reach;
                    Arc2D arc=new Arc2D.Double(sx-r,sy-r,2*r,2*r,-Math.toDegrees(angle)-extent/2,extent,Arc2D.PIE);
                    g.setColor(shade);g.fill(arc);g.setColor(kind.color);g.draw(arc);
                }
                case LUNGE -> {
                    g.translate(sx,sy);g.rotate(angle);
                    g.setColor(shade);g.fillRoundRect(-20,-35,151,70,26,26);
                    g.setColor(kind.color);g.drawRoundRect(-20,-35,151,70,26,26);
                }
            }
        }finally{g.dispose();}
    }

    private void circle(Graphics2D g,int x,int y,int r,Color shade){
        g.setColor(shade);g.fillOval(x-r,y-r,2*r,2*r);
        g.setColor(kind.color);g.drawOval(x-r,y-r,2*r,2*r);
        int inner=(int)(r*Math.min(1,clock/(.55+.10*(kind.ordinal()%3))));
        g.drawOval(x-inner,y-inner,2*inner,2*inner);
    }

    @Override public void draw(Graphics2D target,int cx,int cy,double alpha){
        if(removable())return;
        Graphics2D g=(Graphics2D)target.create();
        try{
            for(Shot shot:shots){
                int sx=(int)shot.x-cx,sy=(int)shot.y-cy-18;
                g.setColor(kind.color);
                g.drawLine((int)(sx-shot.dx*.045),(int)(sy-shot.dy*.045),sx,sy);
                g.fillOval(sx-4,sy-4,8,8);g.setColor(Color.WHITE);g.fillOval(sx-1,sy-2,3,3);
            }
            int sx=(int)Math.round(px+(x-px)*alpha)-cx,sy=(int)Math.round(py+(y-py)*alpha)-cy;
            if(!alive())g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,(float)Math.max(0,1-deathTime/.36)));
            else if(phase==Phase.ARRIVE)g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,(float)(.25+.75*clock/ARRIVAL_TIME)));
            g.setColor(SHADOW);g.fillOval(sx-18,sy-4,36,9);
            int bob=kind==Kind.SKYBLADE||kind==Kind.LANTERN?6+(int)(Math.sin(t*7)*3):
                    phase==Phase.APPROACH?(int)(Math.abs(Math.sin(t*12))*3):0;
            int reach=phase==Phase.LUNGE?4:phase==Phase.WINDUP?-2:0;
            BufferedImage image=BossMinionArt.sprite(kind);
            int left=sx-BossMinionArt.WIDTH/2+reach*(mirrored?-1:1);
            int top=sy-BossMinionArt.BASELINE-bob;
            if(mirrored)g.drawImage(image,left+BossMinionArt.WIDTH,top,left,top+BossMinionArt.HEIGHT,
                    0,0,BossMinionArt.WIDTH,BossMinionArt.HEIGHT,null);
            else g.drawImage(image,left,top,null);
            if(alive()&&health()<maxHealth()){
                g.setColor(HEALTH_BACK);g.fillRect(sx-17,top-3,34,4);
                g.setColor(kind.color);g.fillRect(sx-16,top-2,32*health()/maxHealth(),2);
            }
        }finally{g.dispose();}
    }
}
