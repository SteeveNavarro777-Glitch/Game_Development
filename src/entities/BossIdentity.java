/** Display names in clearing order, paired with their existing quest keys. */
enum BossIdentity {
    BUGTA("tank",96,72), BAYLAN("mage",112,48), BAGANI("fighter",138,60);

    private static final BossIdentity[] CLEARINGS = values();
    final String questId;
    final int health,legacyHealth;

    BossIdentity(String questId,int health,int legacyHealth) {
        this.questId = questId;
        this.health=health;
        this.legacyHealth=legacyHealth;
    }

    static BossIdentity inClearing(int number) {
        return CLEARINGS[number - 1];
    }
}
