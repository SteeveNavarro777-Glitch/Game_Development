/* FILE PURPOSE: DIALOGUE STATE | Speaker, typewriter pages and optional quest choices. */
import java.util.ArrayList;
import java.util.List;

final class VillageDialogue {
    enum Choice {
        NEXT("Next"), LEAVE("Leave"), STORY("Main Story"), STORY_DONE("Continue"), SIDE_QUEST("Side Quest"), TRADE("Trade"),
        ACCEPT("Accept Quest"), LATER("Maybe Later"), CLAIM("Claim Reward"),
        BACK("Back"), PICK_UP("Pick Up Cord");

        final String label;
        Choice(String label) { this.label = label; }
    }
    enum Result { STAY, LEAVE, TRADE, STORY_DONE }

    private static final double CHARACTERS_PER_SECOND = 48;
    private Npc speaker;
    private List<List<String>> greetings = List.of();
    private List<List<String>> storyPages = List.of();
    private List<String> lines = List.of();
    private List<Choice> choices = List.of();
    private SideQuests.Task quest;
    private boolean readingStory;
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
        open(npc,tasks,null);
    }

    void open(Npc npc, SideQuests tasks, MainStory story) {
        speaker = npc;
        greetings = pages(story==null?npc.lines():story.elderGreeting(npc.lines()));
        storyPages = story!=null&&story.needsElder()?pages(story.elderLines):List.of();
        readingStory = false;
        page = 0;
        showGreeting(tasks);
    }

    private static List<List<String>> pages(List<String> lines) {
        List<List<String>> pages = new ArrayList<>();
        for(String text:lines)pages.addAll(DialogueText.pages(text,DialogueText.VILLAGE_WIDTH,DialogueText.MAX_ROWS));
        return List.copyOf(pages);
    }

    void close() {
        speaker = null;
        quest = null;
        greetings = List.of();
        storyPages = List.of();
        readingStory = false;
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
            case NEXT -> { page++; if(readingStory)showStory();else showGreeting(tasks); }
            case STORY -> { readingStory=true;page=0;showStory(); }
            case STORY_DONE -> { return Result.STORY_DONE; }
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
        if (!storyPages.isEmpty()) options.add(Choice.STORY);
        options.add(page + 1 < greetings.size() ? Choice.NEXT : Choice.LEAVE);
        if (SideQuests.offeredBy(speaker.id()) != null) options.add(Choice.SIDE_QUEST);
        if (speaker.role() == Npc.Role.SMITH) options.add(Choice.TRADE);
        if (SideQuests.CORD_SOURCE.equals(speaker.id())
                && tasks.status(SideQuests.Task.FORGE_CORD) == SideQuests.Status.ACTIVE) options.add(Choice.PICK_UP);
        say(greetings.get(page), options, 0);
    }

    private void showStory(){
        say(storyPages.get(page),List.of(page+1<storyPages.size()?Choice.NEXT:Choice.STORY_DONE),0);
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
        return DialogueText.wrap(text,DialogueText.VILLAGE_WIDTH);
    }
}
