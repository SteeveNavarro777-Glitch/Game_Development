/* FILE PURPOSE: DIALOGUE STATE | Speaker, typewriter pages and optional quest choices. */
import java.util.ArrayList;
import java.util.List;

final class VillageDialogue {
    enum Choice {
        NEXT("Next"), LEAVE("Leave"), SIDE_QUEST("Side Quest"), TRADE("Trade"),
        ACCEPT("Accept Quest"), LATER("Maybe Later"), CLAIM("Claim Reward"),
        BACK("Back"), PICK_UP("Pick Up Cord");

        final String label;
        Choice(String label) { this.label = label; }
    }
    enum Result { STAY, LEAVE, TRADE }

    private static final int COLUMNS = 45, ROWS = 3;
    private static final double CHARACTERS_PER_SECOND = 48;
    private Npc speaker;
    private List<List<String>> greetings = List.of();
    private List<String> lines = List.of();
    private List<Choice> choices = List.of();
    private SideQuests.Task quest;
    private int page, selected, length;
    private double visible;

    boolean open() { return speaker != null; }
    Npc speaker() { return speaker; }
    List<String> lines() { return lines; }
    List<Choice> choices() { return choices; }
    SideQuests.Task quest() { return quest; }
    int selected() { return selected; }
    int visibleCharacters() { return (int) visible; }
    boolean fullyRevealed() { return visible >= length; }

    // [BLOCK: DIALOGUE START] Wrap authored lines into bounded pages before any letters are revealed.
    void open(Npc npc, SideQuests tasks) {
        speaker = npc;
        List<List<String>> pages = new ArrayList<>();
        for (String text : npc.lines()) {
            List<String> wrapped = wrap(text);
            for (int first = 0; first < wrapped.size(); first += ROWS)
                pages.add(wrapped.subList(first, Math.min(first + ROWS, wrapped.size())));
        }
        greetings = List.copyOf(pages);
        page = 0;
        showGreeting(tasks);
    }

    void close() {
        speaker = null;
        quest = null;
        greetings = List.of();
        lines = List.of();
        choices = List.of();
    }

    void tick(double dt) {
        visible = Math.min(length, visible + Math.max(0, dt) * CHARACTERS_PER_SECOND);
    }

    void reveal() { visible = length; }

    void moveSelection(int direction) {
        selected = Math.floorMod(selected + direction, choices.size());
    }

    Result confirm(SideQuests tasks, Player player) {
        if (!fullyRevealed()) {
            reveal();
            return Result.STAY;
        }
        return choose(choices.get(selected), tasks, player);
    }

    // [BLOCK: EXPLICIT CHOICES] Movement keys select a response and only a confirmation applies it.
    Result choose(Choice choice, SideQuests tasks, Player player) {
        if (choice == null || (choice != Choice.LEAVE && !choices.contains(choice))) return Result.STAY;
        switch (choice) {
            case TRADE -> { return Result.TRADE; }
            case NEXT -> { page++; showGreeting(tasks); }
            case SIDE_QUEST -> showQuest(SideQuests.offeredBy(speaker.id()), tasks, null);
            case BACK, LATER -> showGreeting(tasks);
            case ACCEPT -> {
                if (tasks.accept(quest)) showQuest(quest, tasks, "Thank you, Agyu. Come back when you're done.");
            }
            case CLAIM -> {
                if (tasks.claim(quest, speaker.id(), player)) showQuest(quest, tasks, quest.thanks);
            }
            case PICK_UP -> {
                if (tasks.pickUpCord(speaker.id())) {
                    say(wrap("Here's the cord for the smith. Tell him I'll have more ready next market day."),
                            List.of(Choice.LEAVE), 0);
                }
            }
            case LEAVE -> { return Result.LEAVE; }
        }
        return Result.STAY;
    }

    private void showGreeting(SideQuests tasks) {
        quest = null;
        List<Choice> options = new ArrayList<>(3);
        options.add(page + 1 < greetings.size() ? Choice.NEXT : Choice.LEAVE);
        if (SideQuests.offeredBy(speaker.id()) != null) options.add(Choice.SIDE_QUEST);
        if (speaker.role() == Npc.Role.SMITH) options.add(Choice.TRADE);
        if (SideQuests.CORD_SOURCE.equals(speaker.id())
                && tasks.status(SideQuests.Task.FORGE_CORD) == SideQuests.Status.ACTIVE) options.add(Choice.PICK_UP);
        say(greetings.get(page), options, 0);
    }

    private void showQuest(SideQuests.Task task, SideQuests tasks, String reply) {
        quest = task;
        SideQuests.Status status = tasks.status(task);
        String text = reply != null ? reply : switch (status) {
            case OFFERED -> task.offer;
            case ACTIVE -> "How's it going, Agyu?";
            case READY, CLAIMED -> task.thanks;
        };
        List<Choice> options = switch (status) {
            case OFFERED -> List.of(Choice.ACCEPT, Choice.LATER);
            case READY -> List.of(Choice.CLAIM, Choice.BACK);
            default -> List.of(Choice.BACK, Choice.LEAVE);
        };
        // A fresh Enter on the offer or turn-in page selects the noncommittal option by default.
        say(wrap(text), options, status == SideQuests.Status.OFFERED || status == SideQuests.Status.READY ? 1 : 0);
    }

    private void say(List<String> text, List<Choice> options, int selection) {
        lines = List.copyOf(text);
        choices = List.copyOf(options);
        selected = selection;
        length = lines.stream().mapToInt(String::length).sum();
        visible = Math.min(length, 1);
    }

    private static List<String> wrap(String text) {
        List<String> result = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split("\\s+")) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > COLUMNS) {
                result.add(line.toString());
                line.setLength(0);
            }
            while (word.length() > COLUMNS) {
                result.add(word.substring(0, COLUMNS));
                word = word.substring(COLUMNS);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) result.add(line.toString());
        return List.copyOf(result);
    }
}
