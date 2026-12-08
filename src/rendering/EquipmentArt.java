/* FILE PURPOSE: EQUIPMENT ART | Shop icons, equipped spear models and tier effects. */
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

final class EquipmentArt {
    private static final SmithShopArt SHOP = new SmithShopArt();
    private static final int SPEAR_WIDTH = 13;
    private static final int HEAD_HEIGHT = 18;
    private static final int CAP_HEIGHT = 5;
    // [BLOCK: EQUIPMENT MODEL CACHE] The two purchased models are drawn once at player-sprite resolution.
    private static final BufferedImage RARE_SPEAR = buildSpear(false);
    private static final BufferedImage LEGENDARY_SPEAR = buildSpear(true);

    private EquipmentArt() {}

    // [BLOCK: SHARED CATALOG ICON] The shop, inventory and hotbar use the same icon for each tier.
    static BufferedImage icon(EquipmentLoadout.Gear gear, EquipmentLoadout.Level level) {
        if (level == EquipmentLoadout.Level.BASIC) {
            return PotionArt.icon(gear == EquipmentLoadout.Gear.SPEAR
                    ? Inventory.Item.SPEAR : Inventory.Item.SHIELD);
        }
        return SHOP.icon(gear, level);
    }

    static BufferedImage spear(EquipmentLoadout.Level level) {
        return switch (level) {
            case BASIC -> SpearAttack.icon();
            case RARE -> RARE_SPEAR;
            case LEGENDARY -> LEGENDARY_SPEAR;
        };
    }

    // [BLOCK: NATIVE SPEAR MODEL] Stretch the straight shaft between the two fittings. Keep the blade and cap crisp.
    static void drawSpear(Graphics2D target, EquipmentLoadout.Level level, double handX, double handY,
            double angle, double reach, double rearLength, boolean mirrored) {
        BufferedImage model = spear(level);
        if (model == null) return;
        Graphics2D g = (Graphics2D) target.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.translate(handX, handY);
            g.rotate(angle + Math.PI / 2);
            if (mirrored) g.scale(-1, 1);

            int width = model.getWidth(), height = model.getHeight(), left = -width / 2;
            int tip = -(int) Math.round(reach), tail = (int) Math.round(rearLength);
            int head = level == EquipmentLoadout.Level.BASIC ? 14 : HEAD_HEIGHT;
            int cap = height - CAP_HEIGHT;
            int headEnd = Math.min(tip + head, -3), capStart = tail - CAP_HEIGHT;
            g.drawImage(model, left, tip, left + width, headEnd, 0, 0, width, head, null);
            g.drawImage(model, left, headEnd, left + width, capStart, 0, head, width, cap, null);
            g.drawImage(model, left, capStart, left + width, tail, 0, cap, width, height, null);
        } finally {
            g.dispose();
        }
    }

    // [BLOCK: PURCHASED EFFECTS] Reuse the supplied blue and gold animation sheets.
    static BufferedImage spearEffect(EquipmentLoadout.Level level, int frame) {
        return level == EquipmentLoadout.Level.BASIC ? null : SHOP.effect(EquipmentLoadout.Gear.SPEAR, level, frame);
    }

    static BufferedImage shieldEffect(EquipmentLoadout.Level level, int frame) {
        return level == EquipmentLoadout.Level.BASIC ? null : SHOP.effect(EquipmentLoadout.Gear.SHIELD, level, frame);
    }

    // [BLOCK: PIXEL ART] Draw a continuous narrow shaft, tier-specific blade, collar and metal cap.
    private static BufferedImage buildSpear(boolean legendary) {
        BufferedImage image = new BufferedImage(SPEAR_WIDTH, 52, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            Color ink = new Color(0x1C1E23);
            Color dark = new Color(legendary ? 0x9B3C22 : 0x234E72);
            Color metal = new Color(legendary ? 0xEFA23A : 0x4894BC);
            Color light = new Color(legendary ? 0xFFE095 : 0xC3E7EF);
            g.setColor(ink);
            g.fillRect(5, 10, 3, 42);
            g.setColor(new Color(legendary ? 0x973519 : 0x364964));
            g.drawLine(6, 13, 6, 48);
            g.setColor(metal);
            for (int y = 17; y < 48; y += 6) g.fillRect(6, y, 1, 2);

            // The point, curved steel wings and the gilded wings use the same centerline.
            g.setColor(ink);
            int[] bladeX = legendary
                    ? new int[]{6, 10, 9, 8, 12, 12, 8, 6, 4, 0, 0, 4, 3, 2}
                    : new int[]{6, 9, 10, 8, 10, 9, 7, 5, 3, 2, 4, 2, 3};
            int[] bladeY = legendary
                    ? new int[]{0, 8, 11, 12, 10, 14, 15, 17, 15, 14, 10, 12, 11, 8}
                    : new int[]{0, 7, 10, 12, 13, 15, 16, 16, 15, 13, 12, 10, 7};
            g.fillPolygon(bladeX, bladeY, bladeX.length);
            g.setColor(dark);
            g.fillPolygon(new int[]{6, 9, 8, 7, 4, 3}, new int[]{2, 9, 12, 14, 13, 9}, 6);
            g.setColor(metal);
            g.fillPolygon(new int[]{6, 8, 7, 5, 4}, new int[]{2, 8, 12, 13, 9}, 5);
            g.setColor(light);
            g.drawLine(6, 2, 5, 8);
            g.drawLine(5, 8, 5, 11);
            g.setColor(metal);
            g.fillRect(4, 13, 5, 2);
            g.setColor(light);
            g.fillRect(5, 13, 2, 1);

            if (legendary) {
                g.setColor(ink);
                g.fillPolygon(new int[]{7, 11, 12, 9, 8, 7}, new int[]{13, 15, 23, 22, 24, 18}, 6);
                g.setColor(new Color(0xB22F26));
                g.fillPolygon(new int[]{8, 10, 11, 9, 8}, new int[]{14, 16, 21, 20, 21}, 5);
                g.setColor(light);
                g.fillRect(9, 19, 1, 2);
            }

            g.setColor(ink);
            g.fillRect(4, 47, 5, 4);
            g.setColor(metal);
            g.fillRect(5, 48, 3, 2);
            g.setColor(light);
            g.fillRect(6, 48, 1, 1);
        } finally {
            g.dispose();
        }
        return image;
    }
}
