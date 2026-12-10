import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.util.List;

/** The current chapter is derived from saved milestones and first clears. */
enum MainStory {
    BRIEFING(QuestLog.BRIEFING,"Meet the Elder","Follow the map marker",null,List.of(
            "The watchfires went out last night. By dawn the forest road was closed, and our traders had turned back.",
            "The Highland Pact gave us safe passage while we tended the spring, the river, and the watch. We let our duties slip.",
            "Read the River Stone on the dry bank east of here, below the waterfall. Then ask the wardens what would reopen the road.")),
    RIVER_STONE(QuestLog.STONE,"Read the River Stone","Below the waterfall",null,List.of()),
    BUGTA(BossIdentity.BUGTA.questId,"Face Bugta","Kitanglad portal",BossIdentity.BUGTA,List.of()),
    BAYLAN(BossIdentity.BAYLAN.questId,"Face Baylan","Pulangi portal",BossIdentity.BAYLAN,List.of()),
    BAGANI(BossIdentity.BAGANI.questId,"Face Bagani","Kalatungan portal",BossIdentity.BAGANI,List.of()),
    REPORT(QuestLog.ENDING,"Report to the Elder","Bring back the wardens' terms",null,List.of(
            "I'll send builders to Bugta with the spring stones at dawn. The fisher can show Baylan where our walls can move.",
            "I'll send someone to relieve you and Bagani at dawn. The village owes him a watch of its own.",
            "The Highland Pact is renewed. I'll light the lamp in the square so the village can see we've kept our word.")),
    COMPLETE(null,"Highland Pact renewed","Explore the village and forest",null,List.of());

    static final String ELDER_ID="elder";
    static final String PACT_NAME="Highland Pact";
    static final List<MainStory> CHAPTERS=List.of(BRIEFING,RIVER_STONE,BUGTA,BAYLAN,BAGANI,REPORT);
    static final List<String> INSCRIPTION=List.of(
            "Return the stones that cradle the spring.",
            "Leave the low bank for the rising river.",
            "Send a watchkeeper to the pass each night.",
            "Keep these duties and the road stays open.");
    private static final double STONE_X=(MountainRiver.VIEWING_BANK_COL+.5)*World.T;
    private static final double STONE_Y=(MountainRiver.VIEWING_BANK_ROW+.5)*World.T;
    private static final Color SHADOW=new Color(29,29,22,110), STONE_DARK=new Color(0x393D38),
            STONE_FACE=new Color(0x6E7164), RUNE=new Color(0xE5C88E);
    final String questId,task,detail;
    final BossIdentity boss;
    final List<String> elderLines;

    MainStory(String questId,String task,String detail,BossIdentity boss,List<String> elderLines){
        this.questId=questId;this.task=task;this.detail=detail;this.boss=boss;this.elderLines=elderLines;
    }

    static MainStory current(QuestLog quests){
        if(quests.done(QuestLog.ENDING))return COMPLETE;
        for(MainStory chapter:CHAPTERS)if(!quests.done(chapter.questId))return chapter;
        return COMPLETE;
    }

    boolean needsElder(){return this==BRIEFING||this==REPORT;}

    List<String> elderGreeting(List<String> normal){
        return switch(this){
            case REPORT -> List.of("You’re back, Agyu. Tell me what the wardens asked of us.");
            case COMPLETE -> List.of("The first watch is ours tonight. The builders are getting their tools ready for dawn.");
            default -> normal;
        };
    }

    String progress(){return this==COMPLETE?"STORY COMPLETE":"MAIN STORY  "+(ordinal()+1)+"/"+CHAPTERS.size();}

    String guidance(World world,Npc elder,int room,boolean cleared){
        if(room>=0)return cleared?"Use the return portal":"Defeat "+BossIdentity.inClearing(room+1).name();
        if(needsElder()&&!elder.available())return world.dayNight.shelterTime()?"Rest until dawn":"Elder is at home";
        return detail;
    }

    Point target(World world,Npc elder){
        if(needsElder()){
            if(elder.available())return tile(elder.x(),elder.y());
            if(world.dayNight.shelterTime())return tile(world.home.house.doorX(),world.home.house.y+13);
            return tile(elder.home().doorX(),elder.home().y+8);
        }
        if(this==RIVER_STONE)return tile(STONE_X,STONE_Y);
        if(boss!=null)return new Point(TankPortal.entranceColumn(boss.ordinal()),TankPortal.entranceRow(boss.ordinal()));
        return null;
    }

    private static Point tile(double x,double y){return new Point(World.col(x),World.row(y));}

    static boolean byStone(Player player){
        return Math.abs(player.x-STONE_X)<=24&&Math.abs(player.y-STONE_Y)<=24;
    }

    static void drawStone(Graphics2D g,int cx,int cy){
        int x=(int)STONE_X-cx,y=(int)STONE_Y-cy;
        if(x<-16||x>GamePanel.VIEW_W+16||y<-8||y>GamePanel.VIEW_H+32)return;
        g.setColor(SHADOW);g.fillOval(x-13,y-4,26,7);
        g.setColor(STONE_DARK);
        g.fillPolygon(new int[]{x-11,x-10,x-3,x+8,x+11,x+10},new int[]{y,y-18,y-25,y-22,y-15,y},6);
        g.setColor(STONE_FACE);
        g.fillPolygon(new int[]{x-7,x-7,x-2,x+6,x+7,x+6},new int[]{y-3,y-17,y-22,y-19,y-15,y-3},6);
        g.setColor(RUNE);
        g.drawPolygon(new int[]{x,x+4,x,x-4},new int[]{y-19,y-14,y-9,y-14},4);
        g.fillRect(x-4,y-6,9,1);
    }
}
