import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

/** A journey plays each encounter conversation once, in the order it was triggered. */
final class BossDialogue {
    enum Moment { BEFORE, HALFWAY, AFTER }

    record Line(boolean agyu, String text) {}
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
                case BEFORE -> exchange("Every gate in your village stands on stone taken from this hill.",
                        "Then speak to the villagers, Bugta. Burying their road will settle nothing.");
                case HALFWAY -> exchange("You cracked my shield, Agyu. Now hear what answers beneath it.",
                        "I feel the ground moving. I won't be here when it breaks.");
                case AFTER -> exchange("The hill has gone quiet. Tell your people they can pass.",
                        "I will. And I'll tell them what you asked of them.");
            };
            case BAYLAN -> switch (moment) {
                case BEFORE -> exchange("The forest called for help long before your village heard it.",
                        "I heard it tonight, Baylan. Let the living go home. I'll listen.");
                case HALFWAY -> exchange("One flame for the living. One for the dead. My lantern can hold them both.",
                        "Call what you wish from that lantern. I'm here for the people still waiting for dawn.");
                case AFTER -> exchange("The voices have quieted. I can barely remember what the wind sounds like.",
                        "Listen. The trees are still here, and so are we.");
            };
            case BAGANI -> switch (moment) {
                case BEFORE -> exchange("I kept watch on this trail for years, Agyu. Today you come to take it from me.",
                        "I came to open the trail again. You can still stand aside.");
                case HALFWAY -> exchange("My blade can still burn. Let's see what your spear can do against the blaze.",
                        "I'll keep my feet. Your fire can't reach everywhere at once.");
                case AFTER -> exchange("The fire is out. When the road opens, tell them I stood my watch.",
                        "I will, Bagani. I'll see the first travelers through myself.");
            };
        };
    }

    private static List<Line> exchange(String boss, String agyu) {
        return List.of(new Line(false, boss), new Line(true, agyu));
    }
}
