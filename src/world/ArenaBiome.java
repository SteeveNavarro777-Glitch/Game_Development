import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.util.Random;

/** The territory palette, cached terrain variations and four-pillar shrine masonry. */
enum ArenaBiome {
    KITANGLAD("Kitanglad Stonewood", 0x506445, 0x6F7061, 0xC0B58A, 0xEDBE68),
    PULANGI("Pulangi Lantern Fen", 0x345C58, 0x526E68, 0x7F9E91, 0x77E5D6),
    KALATUNGAN("Kalatungan Emberfield", 0x62433D, 0x80594B, 0xAD8070, 0xFA8454);

    final String name;
    final Color mapColor, glow;
    private final BufferedImage[][] ground = new BufferedImage[2][8];
    final BufferedImage floor, pillar, feature;

    ArenaBiome(String name, int wild, int trail, int stone, int accent) {
        this.name = name;
        this.mapColor = new Color(wild);
        this.glow = new Color(accent);
        for (int i = 0; i < 8; i++) {
            ground[0][i] = terrainTile(wild, i, false);
            ground[1][i] = terrainTile(trail, i, true);
        }
        Color masonry = new Color(stone);
        floor = shrineFloor(masonry, glow);
        pillar = shrinePillar(masonry, glow);
        feature = groundFeature(masonry);
    }

    BufferedImage tile(boolean trail, int variant) {
        return ground[trail ? 1 : 0][variant & 7];
    }

    private BufferedImage groundFeature(Color stone) {
        BufferedImage image=new BufferedImage(96,54,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        try{
            switch(ordinal()){
                case 0 -> {
                    polygon(g,new Color(42,57,37,105),2,40, 36,24, 71,29, 92,43, 63,51, 20,49);
                    for(int x:new int[]{10,31,54,70}){
                        int y=31+(x%3)*3;
                        polygon(g,tone(stone,-48), x,y+8, x+7,y-13, x+15,y-18, x+22,y-4, x+20,y+9);
                        polygon(g,tone(stone,3), x+1,y+5, x+7,y-13, x+15,y-18, x+12,y-4);
                        polygon(g,new Color(0x778952), x+8,y-11, x+15,y-18, x+22,y-4, x+17,y-4);
                    }
                }
                case 1 -> {
                    polygon(g,new Color(0x384E48),3,35, 17,17, 44,10, 79,18, 92,37, 70,50, 30,49);
                    polygon(g,new Color(0x408087),7,34, 23,20, 45,15, 76,22, 86,36, 67,45, 32,45);
                    g.setColor(new Color(0x70B5B2));
                    g.drawLine(23,27,36,26);g.drawLine(52,23,67,24);g.drawLine(41,37,61,37);g.drawLine(62,33,73,32);
                    g.setColor(new Color(0x8FA66B));
                    for(int x:new int[]{16,23,68,78,84}){
                        int y=x<30?40:28;
                        g.drawLine(x,y,x-3,y-11);g.drawLine(x,y,x+4,y-8);g.fillRect(x-3,y-11,2,3);
                    }
                }
                default -> {
                    polygon(g,new Color(0x57302C),2,38, 26,19, 52,14, 85,27, 94,43, 58,51, 29,47);
                    polygon(g,new Color(0x382729),6,37, 30,22, 54,17, 81,29, 90,42, 56,47, 30,44);
                    g.setColor(new Color(0xD45937));
                    g.drawPolyline(new int[]{12,37,45,57,82},new int[]{37,34,27,31,25},5);
                    g.drawPolyline(new int[]{45,48,64,79},new int[]{27,37,41,42},4);
                    g.setColor(new Color(0xF3A15C));g.fillRect(44,27,4,2);g.fillRect(58,39,5,2);
                }
            }
            return image;
        }finally{g.dispose();}
    }

    private BufferedImage terrainTile(int color, int variant, boolean path) {
        BufferedImage image = new BufferedImage(World.T, World.T, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        Random random = new Random(color * 19L + variant);
        try {
            Color base = new Color(color);
            g.setColor(base);g.fillRect(0, 0, World.T, World.T);
            for (int i = 0; i < 49; i++) {
                g.setColor(tone(base, random.nextInt(23) - 13));
                g.fillRect(random.nextInt(World.T), random.nextInt(World.T), 1 + random.nextInt(4), 1 + random.nextInt(2));
            }
            if (!path) for (int i = 0; i < 3; i++) {
                int x = 3 + random.nextInt(25), y = 5 + random.nextInt(21);
                if (ordinal() == 0) {
                    polygon(g, tone(base, 37), x-2,y+2, x,y-2, x+4,y-1, x+5,y+2);
                    g.setColor(tone(base, -20));g.fillRect(x-1, y+2, 6, 1);
                } else if (ordinal() == 1) {
                    g.setColor(tone(base, 24));g.drawLine(x,y+2,x-1,y-3);g.drawLine(x,y+2,x+2,y-2);
                    g.setColor(new Color(0x91B8C2));g.fillRect(x+1,y-3,2,1);
                } else {
                    g.setColor(tone(base, -25));g.drawLine(x-2,y-1,x+1,y+2);g.drawLine(x+1,y+2,x+4,y);
                    g.setColor(new Color(0xB2714D));g.fillRect(x+1,y+1,2,1);
                }
            }
            return image;
        } finally { g.dispose(); }
    }

    private static BufferedImage shrineFloor(Color stone, Color glow) {
        BufferedImage image = new BufferedImage(216, 164, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            polygon(g,new Color(0,0,0,68), 8,77, 62,24, 157,24, 211,77, 157,140, 62,140);
            polygon(g,tone(stone,-51), 12,73, 64,21, 152,21, 204,73, 154,137, 62,137);
            polygon(g,stone, 12,69, 64,17, 152,17, 204,69, 154,126, 62,126);
            for (int y = 126; y <= 149; y += 7) {
                int inset = (y-126)/7*2;
                g.setColor(tone(stone,-47));g.fillRect(64-inset,y,88+inset*2,7);
                g.setColor(tone(stone,-5-inset));g.fillRect(64-inset,y,88+inset*2,4);
            }
            g.setColor(tone(stone,24));g.drawPolygon(new int[]{24,68,149,192,149,68},new int[]{69,25,25,69,117,117},6);
            g.setColor(tone(stone,-24));g.drawLine(64,18,152,125);g.drawLine(152,18,64,125);
            polygon(g,tone(stone,-34),108,34, 162,71, 108,112, 54,71);
            polygon(g,tone(stone,9),108,38, 155,71, 108,107, 61,71);
            g.setColor(glow);
            g.drawPolygon(new int[]{108,143,108,73},new int[]{47,71,96,71},4);
            g.drawPolygon(new int[]{108,134,108,82},new int[]{54,71,89,71},4);
            g.drawLine(106,71,110,71);g.drawLine(108,69,108,73);
            return image;
        } finally { g.dispose(); }
    }

    private static BufferedImage shrinePillar(Color stone, Color glow) {
        BufferedImage image = new BufferedImage(31, 60, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            polygon(g,new Color(0,0,0,75), 1,53, 18,48, 30,53, 18,59, 7,59);
            polygon(g,tone(stone,-33), 5,15, 16,22, 16,57, 5,51);
            polygon(g,tone(stone,-13), 16,22, 25,15, 25,50, 16,57);
            polygon(g,tone(stone,24), 5,15, 16,1, 25,15, 16,22);
            g.setColor(glow);g.drawLine(18,31,21,29);g.drawLine(21,29,21,37);g.drawLine(21,37,18,39);
            g.setColor(tone(stone,18));g.drawLine(8,27,8,48);
            return image;
        } finally { g.dispose(); }
    }

    private static void polygon(Graphics2D g, Color color, int... coordinates) {
        Polygon p = new Polygon();
        for (int i = 0; i < coordinates.length; i += 2) p.addPoint(coordinates[i], coordinates[i + 1]);
        g.setColor(color);g.fillPolygon(p);
    }

    private static Color tone(Color base, int variation) {
        return new Color(channel(base.getRed()+variation),channel(base.getGreen()+variation),channel(base.getBlue()+variation));
    }

    private static int channel(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
