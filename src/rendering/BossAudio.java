/** Keeps existing boss attack cues on the shared mixer. */
final class BossAudio {
    private BossAudio() {}

    static void play(String name) { GameSfx.playBoss(name); }
}
