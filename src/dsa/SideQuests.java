/* FILE PURPOSE: SIDE QUESTS | Optional objectives, progress and one-time rewards. */
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

/** Side quests track their own progress and write milestones to the existing journal. */
final class SideQuests {
    enum Status { OFFERED, ACTIVE, READY, CLAIMED }

    record Reward(int coins, Inventory.Item potion, String potionName) {
        String label() { return coins + " coins  +  1 " + potionName; }

        boolean grant(Player player) {
            Inventory bag = player.inventory();
            if (player.coins() > Integer.MAX_VALUE - coins || bag.count(potion) == Integer.MAX_VALUE) return false;
            player.addCoins(coins);
            bag.add(potion, 1);
            return true;
        }
    }

    enum Task {
        SAFE_ROADS("elder", "Village Elder", "Safe Roads", 3,
                "Could you clear a few wild boars from the forest trails?",
                "Defeat 3 wild boars outside the village.",
                "The trails are quieter now. Thank you, Agyu.",
                new Reward(12, Inventory.Item.HEALTH_POTION, "Health Potion")),
        FORGE_CORD("smith", "Village Smith", "Cord for the Forge", 1,
                "The weaver has a roll of cord for my spear grips. Can you pick it up?",
                "Talk to the Village Weaver and pick up the cord.",
                "That's the cord I was waiting for. My thanks.",
                new Reward(10, Inventory.Item.SHIELD_POTION, "Shield Potion")),
        RIVER_WATCH("fisher", "River Fisher", "Along the River", 1,
                "Could you check the dry south bank below the waterfall? Follow the river east.",
                "Visit the marked bank at the eastern waterfall.",
                "So the bank is still clear. That's good news.",
                new Reward(16, Inventory.Item.ENERGY_POTION, "Energy Potion"));

        final String giverId, giver, title, offer, objective, thanks;
        final int goal;
        final Reward reward;

        Task(String giverId, String giver, String title, int goal,
                String offer, String objective, String thanks, Reward reward) {
            this.giverId = giverId;
            this.giver = giver;
            this.title = title;
            this.goal = goal;
            this.offer = offer;
            this.objective = objective;
            this.thanks = thanks;
            this.reward = reward;
        }
    }

    static final List<Task> TASKS = List.of(Task.values());
    static final String CORD_SOURCE = "weaver";
    // [SECTION: DSA - ENUM MAP / SET] Unaccepted tasks have no progress entry; claimed tasks cannot pay out twice.
    private final EnumMap<Task, Integer> progress = new EnumMap<>(Task.class);
    private final EnumSet<Task> claimed = EnumSet.noneOf(Task.class);
    private final QuestLog journal;

    SideQuests(QuestLog journal) {
        this.journal = journal;
    }

    int savedProgress(Task task){return claimed.contains(task)?-2:progress.getOrDefault(task,-1);}

    void restore(Task task,int count){
        if(count==-2){claimed.add(task);progress.put(task,task.goal);}
        else if(count>=0)progress.put(task,count);
    }

    static Task offeredBy(String npcId) {
        for (Task task : TASKS) if (task.giverId.equals(npcId)) return task;
        return null;
    }

    Status status(Task task) {
        if (claimed.contains(task)) return Status.CLAIMED;
        Integer count = progress.get(task);
        if (count == null) return Status.OFFERED;
        return count >= task.goal ? Status.READY : Status.ACTIVE;
    }

    boolean accept(Task task) {
        if (status(task) != Status.OFFERED) return false;
        progress.put(task, 0);
        journal.record("Accepted: " + task.title);
        GameSfx.play("quest_accept");
        return true;
    }

    // [BLOCK: OPTIONAL OBJECTIVE EVENTS] Progress advances only on the matching event after acceptance.
    void recordDefeat(Enemy enemy) {
        if (enemy instanceof WildBoar) advance(Task.SAFE_ROADS);
    }

    boolean pickUpCord(String npcId) {
        return CORD_SOURCE.equals(npcId) && advance(Task.FORGE_CORD);
    }

    void checkWaterfall(Player player) {
        if (!player.airborne() && World.col(player.x) == MountainRiver.VIEWING_BANK_COL
                && World.row(player.y) == MountainRiver.VIEWING_BANK_ROW) advance(Task.RIVER_WATCH);
    }

    private boolean advance(Task task) {
        if (status(task) != Status.ACTIVE) return false;
        int count = progress.get(task) + 1;
        progress.put(task, count);
        if (count == task.goal) {
            journal.record(task.title + ": return to the " + task.giver + ".");
            GameSfx.play("quest_complete");
        }
        return true;
    }

    // [BLOCK: ONE-TIME REWARD] Only the original giver can close a ready task.
    boolean claim(Task task, String npcId, Player player) {
        if (!task.giverId.equals(npcId) || status(task) != Status.READY || !task.reward.grant(player)) return false;
        claimed.add(task);
        journal.record("Completed: " + task.title);
        GameSfx.play("reward_claim");
        return true;
    }

    String summary(Task task) {
        return switch (status(task)) {
            case OFFERED -> task.objective;
            case ACTIVE -> switch (task) {
                case SAFE_ROADS -> "Boars defeated: " + progress.get(task) + "/" + task.goal;
                case FORGE_CORD -> "Pick up cord from the Weaver.";
                case RIVER_WATCH -> "Visit the falls' south bank.";
            };
            case READY -> "Return to the " + task.giver + ".";
            case CLAIMED -> "Reward collected.";
        };
    }

    // [BLOCK: QUEST ROUTING] Resolve the current conversation destination for an active quest.
    String targetNpc(Task task) {
        return switch (status(task)) {
            case READY -> task.giverId;
            case ACTIVE -> task == Task.FORGE_CORD ? CORD_SOURCE : null;
            default -> null;
        };
    }
}
