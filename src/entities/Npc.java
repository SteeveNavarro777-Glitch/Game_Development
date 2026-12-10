/* FILE PURPOSE: NPC | Friendly worker/patrol state, circular route and conversation.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.Color;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;

/** Friendly villagers compose cached art, patrol routes and contextual conversations. */
final class Npc implements Drawable {
    enum Action { IDLE, WALK, WORK }
    enum Role { VILLAGER, FARMER, WEAVER, SMITH, FISHER, VENDOR, ELDER }
    interface Sprites {
        // [BLOCK: OOP CONTRACT] Npc.frame - Supply the cached animation frame for a direction, action and simulation time.
        BufferedImage frame(Player.Dir dir,Action action,double time);
        default BufferedImage portrait(){return frame(Player.Dir.DOWN,Action.IDLE,0);}
    }
    private static final double SPEED=24,TALK_RANGE=46;
    private static final double COMMUTE_SPEED=64, DOOR_SECONDS=.32;
    private static final double LAST_ERRAND_START=45, ERRAND_RETURN=68, VISIT_SECONDS=5;
    private static final double LAST_VISIT_EXIT=DayNightCycle.PHASE_SECONDS-DayNightCycle.TRANSITION_SECONDS-8;
    private static final Color SHADOW=new Color(0,0,0,65);
    private final String id,name;
    private final Role role;
    private final Sprites art;
    private final List<String> dialogue;
    // [SECTION: DSA - CIRCULAR LINKED LIST / COMPOSITION] Repeat the authored friendly patrol route.
    private final CircularList<Point> patrol=new CircularList<>();
    private double x,y,animationTime,waitTime;
    double px,py;
    private Player.Dir dir=Player.Dir.DOWN;
    private Action action=Action.IDLE;
    private List<Point> path=List.of();
    private int pathIndex;
    private enum Routine { DAY, ERRAND, HOMEWARD, ENTERING, INSIDE, LEAVING, WORKWARD }
    private Routine routine=Routine.DAY;
    private final VillageRoute commute=new VillageRoute(8,5,true);
    private final VillageRoute.Spot station;
    private List<VillageRoute.Spot> districts=List.of();
    private VillageRoute.Spot errand;
    private double departAt,errandWait,stayUntil;
    private long lastOuting;
    private boolean dayVisit;
    private World.Building home;
    private VillageRoute.Spot doorstep,interior;
    private double doorTime;
    private int raidHealth=3;

    // [BLOCK: FUNCTION] Npc.Npc - Initialize Npc state.
    Npc(String id,String name,Role role,double x,double y,Sprites art,List<Point> tilePatrol,String...dialogue){
        if(id==null||id.isBlank()||name==null||name.isBlank()||!Double.isFinite(x)||!Double.isFinite(y))
            throw new IllegalArgumentException("Invalid NPC identity or position");
        this.id=id;this.name=name;this.role=Objects.requireNonNull(role);this.art=Objects.requireNonNull(art);
        this.x=px=x;this.y=py=y;
        station=new VillageRoute.Spot(x,y);
        Objects.requireNonNull(tilePatrol);
        if(tilePatrol.size()>16)throw new IllegalArgumentException("Patrol is too large");
        for(Point point:tilePatrol){
            if(point==null||point.x<0||point.y<0)throw new IllegalArgumentException("Invalid patrol point");
            patrol.add(new Point(point));
        }
        for(String line:Objects.requireNonNull(dialogue))if(line==null||line.isBlank()||line.length()>300)
            throw new IllegalArgumentException("Invalid dialogue");
        this.dialogue=List.of(dialogue);
        waitTime=.8+Math.floorMod(id.hashCode(),12)*.1;
    }
    // [BLOCK: FUNCTION] Npc.id - Handle id for Npc.
    String id(){return id;}
    // [BLOCK: FUNCTION] Npc.name - Handle name for Npc.
    String name(){return name;}
    // [BLOCK: FUNCTION] Npc.role - Handle role for Npc.
    Role role(){return role;}
    // [BLOCK: FUNCTION] Npc.x - Handle x for Npc.
    double x(){return x;}
    // [BLOCK: FUNCTION] Npc.y - Handle y for Npc.
    double y(){return y;}
    void assignHome(World.Building house){
        home=house;
        doorstep=new VillageRoute.Spot(house.doorX(),house.y+8);
        interior=new VillageRoute.Spot(house.doorX(),house.doorY());
    }
    void assignDayTrips(List<VillageRoute.Spot> destinations,double departure){
        districts=List.copyOf(destinations);departAt=departure;
    }
    World.Building home(){return home;}
    void restoreSchedule(World world){
        if(home==null||!world.dayNight.night())return;
        routine=Routine.INSIDE;
        home.sheltered(true);
        x=interior.x();y=interior.y();savePrev();
    }
    VillageRoute.Spot doorstep(){return doorstep;}
    boolean visible(){return routine!=Routine.INSIDE;}
    boolean outdoors(){return routine==Routine.DAY||routine==Routine.ERRAND||routine==Routine.HOMEWARD||routine==Routine.WORKWARD;}
    boolean available(){return outdoors()&&raidHealth>0;}
    boolean canBeRaided(){return home!=null&&raidHealth>0;}
    void hitByRaid(){if(canBeRaided())raidHealth--;}
    // [BLOCK: NPC DIALOGUE DATA] Expose immutable lines and the cached portrait for this villager style.
    List<String> lines(){return dialogue;}
    BufferedImage portrait(){return art.portrait();}
    // [BLOCK: FUNCTION] Npc.action - Handle action for Npc.
    Action action(){return action;}
    // [BLOCK: FUNCTION] Npc.direction - Handle direction for Npc.
    Player.Dir direction(){return dir;}
    // [BLOCK: FUNCTION] Npc.animationTime - Handle animation time for Npc.
    double animationTime(){return animationTime;}
    // [BLOCK: FUNCTION] Npc.savePrev - Handle save prev for Npc.
    void savePrev(){px=x;py=y;}
    // [BLOCK: FUNCTION] Npc.canTalk - Handle can talk for Npc.
    boolean canTalk(Player player){
        return available()&&!dialogue.isEmpty()&&player.alive()&&!player.airborne()&&!player.dashing()&&!player.drinking()
                &&player.state!=Player.State.HURT&&player.state!=Player.State.ATTACK&&player.state!=Player.State.BASH
                &&Math.hypot(player.x-x,player.y-y)<=TALK_RANGE;
    }
    // [BLOCK: NPC: DIALOGUE] Face Agyu and stop the worker or patrol pose for the conversation.
    void facePlayer(Player player){
        action=Action.IDLE;
        face(player.x-x,player.y-y);
    }
    // [BLOCK: NPC: COMPOSITION / GRAPH ROUTES] Npc.update - Advance work, conversation and collision-safe circular patrol movement.
    private final FootstepSound footsteps=new FootstepSound();
    private double hammerWait=.5;

    void update(double dt,World world){
        if(dt<=0||!Double.isFinite(dt))return;
        animationTime+=dt;
        if(home!=null&&updateRoutine(dt,world))return;
        if(stationaryWorker()){
            action=Action.WORK;
            if(role==Role.SMITH){
                hammerWait-=dt;
                if(hammerWait<=0){hammerWait=1.28;GameSfx.backgroundNear("smith_hammer",3,x,y);}
            }
            return;
        }
        action=Action.IDLE;
        if(patrol.size()==0)return;
        if(waitTime>0){waitTime=Math.max(0,waitTime-dt);return;}
        if(pathIndex>=path.size()){
            if(!path.isEmpty()){finishLeg();return;}
            Point goal=patrol.current();int c=World.col(x),r=World.row(y);
            if(c==goal.x&&r==goal.y){
                double gx=(goal.x+.5)*World.T,gy=(goal.y+.5)*World.T;
                if(Math.hypot(gx-x,gy-y)<1){finishLeg();return;}
                path=List.of(new Point(goal));
            }else path=Pathfinder.find(world,c,r,goal.x,goal.y);
            pathIndex=0;if(path.isEmpty()){finishLeg();return;}
        }
        double remaining=SPEED*dt;
        while(remaining>1e-9&&pathIndex<path.size()){
            Point target=path.get(pathIndex);
            double dx=(target.x+.5)*World.T-x,dy=(target.y+.5)*World.T-y,distance=Math.hypot(dx,dy);
            if(distance<1e-6){pathIndex++;continue;}
            double travel=Math.min(3,Math.min(remaining,distance)),mx=dx/distance*travel,my=dy/distance*travel;
            face(dx,dy);if(!move(mx,my,world)){finishLeg();return;}
            action=Action.WALK;remaining-=travel;if(travel>=distance-1e-6)pathIndex++;
        }
    }
    private boolean updateRoutine(double dt,World world){
        DayNightCycle clock=world.dayNight;
        boolean homeTime=clock.shelterTime();
        if(!homeTime)raidHealth=3;
        if(raidHealth==0&&outdoors()){action=Action.IDLE;return true;}
        if(homeTime&&(routine==Routine.DAY||routine==Routine.ERRAND||routine==Routine.WORKWARD)){
            path=List.of();pathIndex=0;routine=Routine.HOMEWARD;dayVisit=false;
        }else if(!homeTime&&routine==Routine.HOMEWARD&&!dayVisit){
            routine=Routine.WORKWARD;
        }else if(!homeTime&&routine==Routine.INSIDE&&clock.elapsed()>=stayUntil
                &&(stayUntil==0||clock.phaseSeconds()<LAST_VISIT_EXIT)){
            home.sheltered(false);
            changeDoorwayState(Routine.LEAVING);
        }else if(!homeTime&&routine==Routine.DAY&&!districts.isEmpty()&&lastOuting!=clock.number()
                &&clock.phaseSeconds()>=departAt&&clock.phaseSeconds()<LAST_ERRAND_START){
            lastOuting=clock.number();
            errand=districts.get((int)((lastOuting-1)%districts.size()));
            errandWait=2.5;
            path=List.of();pathIndex=0;routine=Routine.ERRAND;
        }
        action=Action.IDLE;
        switch(routine){
            case DAY: return false;
            case ERRAND:
                if(clock.phaseSeconds()<ERRAND_RETURN&&commute(dt,world,errand))errandWait-=dt;
                if(errandWait<=0||clock.phaseSeconds()>=ERRAND_RETURN){
                    dayVisit=true;routine=Routine.HOMEWARD;
                }
                break;
            case HOMEWARD:
                if(commute(dt,world,doorstep))changeDoorwayState(Routine.ENTERING);
                break;
            case WORKWARD:
                if(commute(dt,world,station)){waitTime=.5;routine=Routine.DAY;}
                break;
            case ENTERING, LEAVING:
                crossDoorway(dt,world,homeTime);
                break;
            case INSIDE: break;
        }
        return true;
    }

    private void changeDoorwayState(Routine next){
        routine=next;
        doorTime=0;
        GameSfx.nearby("house_door_open",home.doorX(),home.doorY());
        dir=next==Routine.ENTERING?Player.Dir.UP:Player.Dir.DOWN;
    }

    private boolean commute(double dt,World world,VillageRoute.Spot destination){
        if(destination.distance(x,y)<.1)return true;
        VillageRoute.Spot next=commute.next(world,x,y,destination,dt);
        if(next!=null&&!walkToward(dt,world,next,COMMUTE_SPEED,null))commute.obstructed();
        return destination.distance(x,y)<.1;
    }

    private void crossDoorway(double dt,World world,boolean homeTime){
        boolean entering=routine==Routine.ENTERING;
        VillageRoute.Spot end=entering?interior:doorstep;
        if(doorTime<DOOR_SECONDS){
            doorTime+=dt;
            home.doorProgress(Math.min(1,doorTime/DOOR_SECONDS));
        }else if(end.distance(x,y)>.1){
            walkToward(dt,world,end,44,home);
        }else{
            if(doorTime<DOOR_SECONDS*2&&home.doorProgress()==1)GameSfx.nearby("house_door_close",home.doorX(),home.doorY());
            doorTime+=dt;
            home.doorProgress(Math.max(0,2-doorTime/DOOR_SECONDS));
            if(doorTime>=2*DOOR_SECONDS){
                routine=entering?Routine.INSIDE:Routine.WORKWARD;
                home.sheltered(entering);
                stayUntil=entering&&dayVisit&&!homeTime?world.dayNight.elapsed()+VISIT_SECONDS:0;
                dayVisit=false;
                GameSfx.nearby("house_door_latch",home.doorX(),home.doorY());
            }
        }
    }

    private boolean walkToward(double dt,World world,VillageRoute.Spot target,double speed,World.Building doorway){
        double distance=target.distance(x,y);
        if(distance<.1)return true;
        double travel=Math.min(speed*dt,distance);
        face(target.x()-x,target.y()-y);
        action=Action.WALK;
        int steps=Math.max(1,(int)Math.ceil(travel/3));
        double dx=(target.x()-x)*travel/(distance*steps),dy=(target.y()-y)*travel/(distance*steps);
        for(int i=0;i<steps;i++)if(!move(dx,dy,world,doorway))return false;
        return true;
    }
    // [BLOCK: FUNCTION] Npc.stationaryWorker - Handle stationary worker for Npc.
    private boolean stationaryWorker(){return role==Role.SMITH||role==Role.FISHER||role==Role.WEAVER||role==Role.VENDOR||role==Role.ELDER||(role==Role.FARMER&&patrol.size()==0);}
    // [BLOCK: FUNCTION] Npc.finishLeg - Handle finish leg for Npc.
    private void finishLeg(){path=List.of();pathIndex=0;if(patrol.size()>0)patrol.advance();waitTime=1.2;action=Action.IDLE;}
    // [BLOCK: FUNCTION] Npc.move - Handle move for Npc.
    private boolean move(double mx,double my,World world){
        return move(mx,my,world,null);
    }
    private boolean move(double mx,double my,World world,World.Building doorway){
        boolean clear=true;
        double oldX=x,oldY=y;
        x+=mx;if(world.blocked(feetBox(),doorway)){x-=mx;clear=false;}
        y+=my;if(world.blocked(feetBox(),doorway)){y-=my;clear=false;}
        if(GameSfx.active())footsteps.actor("villager_step",Math.hypot(x-oldX,y-oldY),22,x,y);
        return clear;
    }
    // [BLOCK: FUNCTION] Npc.feetBox - Handle feet box for Npc.
    Rectangle2D.Double feetBox(){return new Rectangle2D.Double(x-4,y-5,8,5);}
    // [BLOCK: FUNCTION] Npc.face - Handle face for Npc.
    private void face(double dx,double dy){
        if(Math.hypot(dx,dy)<.01)return;
        dir=Math.abs(dx)>Math.abs(dy)?dx<0?Player.Dir.LEFT:Player.Dir.RIGHT:dy<0?Player.Dir.UP:Player.Dir.DOWN;
    }
    // [BLOCK: FUNCTION] Npc.sortY - Handle sort y for Npc.
    public double sortY(){return home!=null&&!outdoors()?Math.max(y,home.y+.01):y;}
    // [BLOCK: FUNCTION] Npc.renderX - Handle render x for Npc.
    double renderX(double alpha){return px+(x-px)*blend(alpha);}
    // [BLOCK: FUNCTION] Npc.renderY - Handle render y for Npc.
    double renderY(double alpha){return py+(y-py)*blend(alpha);}
    // [BLOCK: FUNCTION] Npc.blend - Handle blend for Npc.
    private static double blend(double alpha){return Math.max(0,Math.min(1,alpha));}
    // [BLOCK: FUNCTION] Npc.draw - Render draw using the current graphics state.
    public void draw(Graphics2D target,int camX,int camY,double alpha){
        if(!visible())return;
        Graphics2D g=(Graphics2D)target.create();
        try{
            int sx=(int)Math.round(renderX(alpha))-camX,sy=(int)Math.round(renderY(alpha))-camY;
            int threshold=home==null?sy:(int)Math.round(home.doorY())-camY;
            if(!outdoors()&&sy<threshold+12){
                int aperture=home.doorWidth();
                int top=(int)Math.round(home.y)+home.doorTop()-camY;
                g.clipRect(sx-aperture/2,top,aperture,threshold-top+13);
                float opacity=(float)blend((sy-threshold)/12.0);
                g.setComposite(AlphaComposite.SrcOver.derive(opacity));
            }
            g.setColor(SHADOW);g.fillOval(sx-9,sy-3,18,6);
            BufferedImage frame=art.frame(dir,action,animationTime);
            if(raidHealth==0&&outdoors())g.rotate(Math.PI/2,sx,sy-12);
            if(frame!=null)g.drawImage(frame,sx-frame.getWidth()/2,sy-63,null);
        }finally{g.dispose();}
    }
}
