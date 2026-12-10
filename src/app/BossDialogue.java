import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

/** A journey plays each encounter conversation once, in the order it was triggered. */
final class BossDialogue {
    enum Moment { BEFORE, HALFWAY, AFTER }

    record Line(boolean agyu, List<String> rows) {}
    record Scene(ArenaBoss boss, Moment moment, List<Line> lines) {}

    private final EnumMap<BossIdentity, EnumSet<Moment>> spoken = new EnumMap<>(BossIdentity.class);
    private final ArrayDeque<Scene> scenes = new ArrayDeque<>();
    private int line;

    Scene current() { return scenes.peekFirst(); }
    boolean open() { return current() != null; }
    Line line() { return current().lines().get(line); }
    boolean lastLine() { return line == current().lines().size() - 1; }

    void reset() {
        spoken.clear();
        scenes.clear();
        line = 0;
    }

    int spokenMask(){
        int mask=0;
        for(var entry:spoken.entrySet())for(Moment moment:entry.getValue())
            mask|=1<<(entry.getKey().ordinal()*Moment.values().length+moment.ordinal());
        return mask;
    }

    void restore(int mask){
        reset();
        for(BossIdentity identity:BossIdentity.values())for(Moment moment:Moment.values()){
            if((mask&(1<<(identity.ordinal()*Moment.values().length+moment.ordinal())))!=0)
                spoken.computeIfAbsent(identity,key->EnumSet.noneOf(Moment.class)).add(moment);
        }
    }

    void queue(ArenaBoss boss, Moment moment) {
        if (spoken.computeIfAbsent(boss.identity, identity -> EnumSet.noneOf(Moment.class)).add(moment)) {
            scenes.addLast(new Scene(boss, moment, script(boss.identity, moment)));
        }
    }

    void advance() {
        if (lastLine()) skip();
        else line++;
    }

    void skip() {
        scenes.removeFirst();
        line = 0;
    }

    private static List<Line> script(BossIdentity boss, Moment moment) {
        return switch (boss) {
            case BUGTA -> switch (moment) {
                case BEFORE -> exchange("I hear the spring failing. The stones that held its banks now sit under your village gates.",
                        "We built those gates for safety. We owe you the stones that kept the spring alive.");
                case HALFWAY -> exchange("You found the gap in my shield. Now mind the ground when my hammer comes down.",
                        "I'll get clear of the shockwave. Then we can talk about rebuilding the spring.");
                case AFTER -> exchange("Bring the builders back with the stones. I'll show them where the first row belongs.",
                        "I'll bring them. We'll set that first row before we ask you to open the road.");
            };
            case BAYLAN -> switch (moment) {
                case BEFORE -> exchange("My lantern once guided voices downstream. Since your walls narrowed the river, the voices keep returning.",
                        "Show me where the water used to run. I'll ask the Elder to restore its banks.");
                case HALFWAY -> exchange("Can you hear them now? The current turns like the light from this lantern.",
                        "I hear them, Baylan. I'll cross behind the light when it sweeps past.");
                case AFTER -> exchange("It's quiet enough to hear the water. Leave the low bank open when the river rises.",
                        "I'll take the fisher to that bank with you. Our walls can stand farther back.");
            };
            case BAGANI -> switch (moment) {
                case BEFORE -> exchange("I kept both watchfires lit until your watchkeepers stopped coming. I closed the pass that night.",
                        "You should never have been left alone here. I'll take the first watch with you.");
                case HALFWAY -> exchange("Hold that promise, Agyu. My blade is burning now. Watch where I set my feet.",
                        "I see your charge coming. I'll keep that promise when we've put our weapons down.");
                case AFTER -> exchange("Bring someone to relieve us at dawn. I'll open the pass when our first shared watch begins.",
                        "I'll ask the Elder for a relief watch. Tonight I'll bring the lamp myself.");
            };
        };
    }

    private static List<Line> exchange(String boss, String agyu) {
        List<Line> pages=new ArrayList<>();
        for(List<String> rows:DialogueText.pages(boss,DialogueText.BOSS_WIDTH,DialogueText.MAX_ROWS))pages.add(new Line(false,rows));
        for(List<String> rows:DialogueText.pages(agyu,DialogueText.BOSS_WIDTH,DialogueText.MAX_ROWS))pages.add(new Line(true,rows));
        return List.copyOf(pages);
    }
}
