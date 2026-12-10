/* FILE PURPOSE: DSA GRAPH / MAP / SET | Prerequisites, completion membership and bounded journal deque.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A small prerequisite graph; three independent villain defeats unlock the final forest objective. */
public final class QuestLog {
    public static final String[] BOSSES = java.util.Arrays.stream(BossIdentity.values())
            .map(boss -> boss.questId).toArray(String[]::new);
    static final String BRIEFING="elder-briefing", STONE="river-stone", ENDING="forest";
    private static final int ENDING_BIT=1<<3;
    static final int LEGACY_MASK=15, ALL_MASK=63;
    // [SECTION: DSA - DIRECTED PREREQUISITE GRAPH] Each quest stores its incoming requirements.
    private static final class Quest {
        final String label;
        final List<String> requires;
        // [BLOCK: FUNCTION] QuestLog.Quest - Initialize Quest state.
        Quest(String label, String... requires) {
            this.label = label; this.requires = List.of(requires);
        }
    }
    // [SECTION: DSA - LINKED HASH MAP] ID lookup preserves definition order; this is a library map.
    private final Map<String, Quest> quests = new LinkedHashMap<>();
    // [SECTION: DSA - HASH SET] Membership prevents duplicate completion rewards.
    private final Set<String> complete = new HashSet<>();
    // [SECTION: DSA - BOUNDED DEQUE] Newest-first journal; the pathfinder supplies the LIFO stack example.
    private final ArrayDeque<String> journal = new ArrayDeque<>();

    // [BLOCK: FUNCTION] QuestLog.QuestLog - Initialize QuestLog state.
    public QuestLog() {
        for (BossIdentity boss : BossIdentity.values()) {
            quests.put(boss.questId, new Quest("Defeat " + boss.name()));
        }
        // Keep the first four saved bits stable for journeys made before the story update.
        quests.put(ENDING, new Quest("Renew the " + MainStory.PACT_NAME, BRIEFING, STONE,
                BossIdentity.BUGTA.questId, BossIdentity.BAYLAN.questId, BossIdentity.BAGANI.questId));
        quests.put(BRIEFING, new Quest("Hear the Elder's account"));
        quests.put(STONE, new Quest("Read the River Stone", BRIEFING));
        record("The Elder is waiting in the village square.");
    }
    // [BLOCK: DSA: PREREQUISITE GRAPH] QuestLog.ready - Check that every required quest is complete before unlocking a quest.
    public boolean ready(String id) {
        Quest quest = quests.get(id);
        return quest != null && !done(id) && complete.containsAll(quest.requires);
    }
    // [BLOCK: OOP: ENCAPSULATION / HASH SET] QuestLog.finish - Complete a ready quest once and record it in the journal.
    public boolean finish(String id) {
        if (!ready(id)) return false;
        complete.add(id);
        record(quests.get(id).label + " - complete.");
        return true;
    }
    // [BLOCK: DSA: HASH SET] QuestLog.done - Test completion membership by quest ID.
    public boolean done(String id) { return complete.contains(id); }
    // [BLOCK: FUNCTION] QuestLog.bossesDefeated - Count completed villain objectives.
    public int bossesDefeated() {
        int count = 0;
        for (String id : BOSSES) if (done(id)) count++;
        return count;
    }
    // [BLOCK: DSA: BOUNDED DEQUE] QuestLog.record - Add the newest journal entry first and discard the oldest beyond eight entries.
    public void record(String text) {
        journal.addFirst(text);
        if (journal.size() > 8) journal.removeLast();
    }
    // [BLOCK: OOP: ENCAPSULATION] QuestLog.history - Return a copy of journal entries without exposing its deque.
    public List<String> history() { return new ArrayList<>(journal); }

    int completionMask(){
        int mask=0,index=0;
        for(String id:quests.keySet()){if(done(id))mask|=1<<index;index++;}
        return mask;
    }

    void restore(int mask,List<String> entries){
        complete.clear();
        int index=0;
        for(String id:quests.keySet()){
            if(!id.equals(ENDING)&&(mask&(1<<index))!=0)finish(id);
            index++;
        }
        if((mask&ENDING_BIT)!=0)finish(ENDING);
        journal.clear();
        journal.addAll(entries);
    }

    static int migrateLegacyMask(int mask){
        return (mask&ENDING_BIT)!=0?mask|(ALL_MASK^LEGACY_MASK):mask;
    }
}
