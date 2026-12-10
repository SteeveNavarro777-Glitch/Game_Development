import java.awt.Graphics2D;
import java.awt.Point;

/** Blacksmith shop overlay and its fixed array of four upgrade offers. */
final class SmithShop {
    enum State { AVAILABLE, SHORT_OF_COINS, LOCKED, OWNED, EQUIPPED }

    static final class Offer {
        final EquipmentLoadout.Gear gear;
        final EquipmentLoadout.Level level;
        final int price;

        Offer(EquipmentLoadout.Gear gear, EquipmentLoadout.Level level, int price) {
            this.gear = gear;
            this.level = level;
            this.price = price;
        }
    }

    private static final Offer[] OFFERS = {
        new Offer(EquipmentLoadout.Gear.SPEAR, EquipmentLoadout.Level.RARE, 20),
        new Offer(EquipmentLoadout.Gear.SPEAR, EquipmentLoadout.Level.LEGENDARY, 35),
        new Offer(EquipmentLoadout.Gear.SHIELD, EquipmentLoadout.Level.RARE, 18),
        new Offer(EquipmentLoadout.Gear.SHIELD, EquipmentLoadout.Level.LEGENDARY, 32)
    };
    private boolean open;
    private int selected;
    private int hovered = -1;
    private boolean hoveringBuy, hoveringClose;
    private String message = "Select an upgrade";

    void open() {
        open = true;
        GameSfx.play("shop_open");
        selected = 0;
        hover(new Point(-1, -1));
        message = "Purchased gear goes to inventory [I] before use";
    }

    void close() {
        if(open)GameSfx.play("shop_close");
        open = false;
    }

    boolean isOpen() {
        return open;
    }

    int selected() {
        return selected;
    }

    // [BLOCK: SHOP FEEDBACK READ] SmithShop.message - Expose purchase guidance for focused regression tests.
    String message(){return message;}

    Offer offer(int index) {
        return OFFERS[Math.max(0, Math.min(index, OFFERS.length - 1))];
    }

    void select(int index) {
        if (index >= 0 && index < OFFERS.length) {
            if (selected != index) {message = null;GameSfx.play("smith_card_select");}
            selected = index;
        }
    }

    void cycle(int delta) {
        select(Math.floorMod(selected + delta, OFFERS.length));
    }

    void move(int dx, int dy) {
        int column = Math.max(0, Math.min(1, (selected % 2) + dx));
        int row = Math.max(0, Math.min(1, (selected / 2) + dy));
        select(row * 2 + column);
    }

    State state(Player player, int index) {
        Offer offer = OFFERS[index];
        EquipmentLoadout gear = player.equipment();
        if (gear.isEquipped(offer.gear, offer.level)) return State.EQUIPPED;
        if (gear.owns(offer.gear, offer.level)) return State.OWNED;
        if (!gear.canUpgrade(offer.gear, offer.level)) return State.LOCKED;
        return player.coins() >= offer.price ? State.AVAILABLE : State.SHORT_OF_COINS;
    }

    boolean purchase(Player player) {
        Offer offer = OFFERS[selected];
        State state = state(player, selected);
        if (state == State.OWNED || state == State.EQUIPPED) {
            message = offer.level.label + " " + offer.gear.label + " owned - open inventory [I] to equip";
            return false;
        }
        if (state == State.LOCKED) {
            message = "Forge the Rare " + offer.gear.label + " first";
            GameSfx.play("upgrade_locked");
            return false;
        }
        if (!player.buyUpgrade(offer.gear, offer.level, offer.price)) {
            message = "Not enough coins";
            GameSfx.play("insufficient_funds");
            return false;
        }
        message = "PURCHASED - OPEN INVENTORY [I] TO EQUIP";
        GameSfx.play("purchase_success");
        return true;
    }

    int cardAt(Point point) {
        return SmithShopView.cardAt(point);
    }

    boolean hover(Point point) {
        hovered = cardAt(point);
        hoveringBuy = hovered >= 0 && SmithShopView.buttonAt(hovered, point);
        hoveringClose = SmithShopView.closeAt(point);
        return hovered >= 0 || hoveringClose;
    }

    void click(Point point, Player player) {
        if (SmithShopView.closeAt(point)) {
            close();
            return;
        }
        int index = cardAt(point);
        if (index < 0) return;
        select(index);
        if (SmithShopView.buttonAt(index, point)) purchase(player);
    }

    String detail(Player player) {
        if (message != null) return message;
        Offer offer = OFFERS[selected];
        return switch (state(player, selected)) {
            case LOCKED -> "Forge the Rare " + offer.gear.label + " first";
            case SHORT_OF_COINS -> "You need " + (offer.price - player.coins()) + " more coins";
            case EQUIPPED -> "Agyu has this upgrade equipped";
            case AVAILABLE, OWNED -> "Open inventory [I] to equip purchased gear";
        };
    }

    void draw(Graphics2D g, Player player) {
        SmithShopView.draw(g, this, player, hovered, hoveringBuy, hoveringClose);
    }
}
