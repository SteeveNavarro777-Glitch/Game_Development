/** Display names in clearing order, paired with their existing quest keys. */
enum BossIdentity {
    BUGTA("tank"), BAYLAN("mage"), BAGANI("fighter");

    private static final BossIdentity[] CLEARINGS = values();
    final String questId;

    BossIdentity(String questId) {
        this.questId = questId;
    }

    static BossIdentity inClearing(int number) {
        return CLEARINGS[number - 1];
    }
}
