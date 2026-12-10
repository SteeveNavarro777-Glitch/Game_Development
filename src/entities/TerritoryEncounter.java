import java.util.List;

/** One walkable shrine and one boss spawn slot. */
final class TerritoryEncounter {
    record Checkpoint(int health,int rematches){}
    private static final int SHRINE_REACH=75;
    final ForestRegion.Arena arena;
    private ArenaBoss boss;
    private int rematches;

    TerritoryEncounter(ForestRegion.Arena arena){
        this.arena=TankPortal.ROOMS[arena.id()-1];
    }

    void populate(World world,List<Enemy> enemies){
        boss=switch(BossIdentity.inClearing(arena.id())){
            case BUGTA -> new TankBoss(arena);
            case BAYLAN -> new MageBoss(arena);
            case BAGANI -> new FighterBoss(arena);
        };
        boss.refreshNightPower(world);
        enemies.add(boss);
    }

    Checkpoint checkpoint(){return new Checkpoint(boss.health(),rematches);}
    boolean defeated(){return !boss.alive();}

    void restore(Checkpoint saved,World world,List<Enemy> enemies,boolean firstClear){
        enemies.remove(boss);
        rematches=saved.rematches();
        populate(world,enemies);
        if(firstClear)boss.enableRematchMinion(rematches);
        boss.restoreHealth(saved.health());
        if(!boss.alive())enemies.remove(boss);
    }

    boolean recall(Player player,World world,List<Enemy> enemies){
        if(!nearShrine(player)||!boss.removable())return false;
        enemies.remove(boss);
        rematches=(rematches+1)%3;
        populate(world,enemies);
        boss.enableRematchMinion(rematches);
        boss.playRematch();
        Fx.burst(arena.x(),arena.y()-6,arena.biome().glow.getRGB()&0xFFFFFF,22,78,.62,-26,3);
        return true;
    }

    String shrinePrompt(Player player){
        return nearShrine(player)&&boss.removable()?"E  Recall "+boss.bossName():null;
    }

    private boolean nearShrine(Player player){
        return Math.hypot(player.x-arena.x(),player.y-arena.y())<=SHRINE_REACH;
    }
}
