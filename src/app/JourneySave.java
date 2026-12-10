import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** The versioned local Continue slot. Transient movement and encounter effects are rebuilt on launch. */
final class JourneySave {
    private static final int MAGIC=0x41475955,VERSION=4;
    private static final double LEGACY_PHASE_SECONDS=180;
    private static final String FILE_NAME="journey.save";
    private static final Pattern FORMER_PACT=Pattern.compile("(?i)\\b(?:lost\\s+)?grove\\s+pact\\b");
    private static final Pattern FORMER_PLACE=Pattern.compile("(?i)\\b(?:lost\\s+)?grove(s?)\\b");

    record Hero(double x,double y,Player.Dir facing,int health,double energy,boolean exhausted,double energyDelay,
            int shield,int coins,int[] counts,Inventory.Item[] slots,int selected,
            EquipmentLoadout.Level[] owned,EquipmentLoadout.Level[] equipped){}
    record Snapshot(Hero hero,long forestSeed,double elapsed,double worldClock,int gates,int quests,
            List<String> journal,int[] sideQuests,int spoken,int kills,int ordinaryKills,long nextRaidNight,
            List<TerritoryEncounter.Checkpoint> bosses,List<CoinDrop.Checkpoint> drops){}

    private JourneySave(){}

    static Path defaultPath(){
        String local=System.getenv("LOCALAPPDATA");
        return local==null||local.isBlank()?Path.of(System.getProperty("user.home"),".agyu",FILE_NAME)
                :Path.of(local,"Agyu",FILE_NAME);
    }

    static Snapshot read(Path target)throws IOException{
        if(target==null)return null;
        java.io.InputStream stream;
        try{stream=Files.newInputStream(target);}
        catch(NoSuchFileException missing){return null;}
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(stream))){
            if(in.readInt()!=MAGIC)throw new IOException("Unrecognized journey save format");
            int version=in.readInt();
            if(version<1||version>VERSION)throw new IOException("Unrecognized journey save format");
            Hero hero=readHero(in);
            long seed=in.readLong();
            double elapsed=number(in,1e12),clock=number(in,1e12);
            int gates=integer(in,0,15),quests=integer(in,0,version<3?QuestLog.LEGACY_MASK:QuestLog.ALL_MASK);
            if(version<3){
                double phase=Math.floor(clock/LEGACY_PHASE_SECONDS);
                double progress=(clock-phase*LEGACY_PHASE_SECONDS)/LEGACY_PHASE_SECONDS;
                clock=(phase+progress)*DayNightCycle.PHASE_SECONDS;
                quests=QuestLog.migrateLegacyMask(quests);
            }
            int entries=integer(in,0,8);
            List<String> journal=new ArrayList<>(entries);
            for(int i=0;i<entries;i++){
                String line=FORMER_PACT.matcher(in.readUTF()).replaceAll(MainStory.PACT_NAME);
                journal.add(FORMER_PLACE.matcher(line).replaceAll("forest$1"));
            }
            int[] sideQuests=new int[SideQuests.TASKS.size()];
            for(SideQuests.Task task:SideQuests.TASKS)sideQuests[task.ordinal()]=integer(in,-2,task.goal);
            int spoken=integer(in,0,(1<<(BossIdentity.values().length*BossDialogue.Moment.values().length))-1);
            int kills=integer(in,0,Integer.MAX_VALUE),ordinary=integer(in,0,kills);
            long nextRaid=in.readLong();
            if(nextRaid<1||nextRaid>1_000_000_000_000L)throw new IOException("Invalid raid schedule");
            if(version==1){
                DayNightCycle restored=new DayNightCycle();
                restored.update(clock);
                nextRaid=restored.number();
            }
            List<TerritoryEncounter.Checkpoint> bosses=new ArrayList<>();
            for(BossIdentity boss:BossIdentity.values()){
                int health=integer(in,0,10_000);
                if(version<4)health=(int)Math.round(Math.min(1,health/(double)boss.legacyHealth)*boss.health);
                bosses.add(new TerritoryEncounter.Checkpoint(health,integer(in,0,2)));
            }
            int total=integer(in,0,100_000);
            List<CoinDrop.Checkpoint> drops=new ArrayList<>(total);
            for(int i=0;i<total;i++)drops.add(new CoinDrop.Checkpoint(number(in,100_000),number(in,100_000),integer(in,1,Integer.MAX_VALUE)));
            if(in.read()!=-1)throw new IOException("Unexpected data after journey save");
            return new Snapshot(hero,seed,elapsed,clock,gates,quests,journal,sideQuests,spoken,kills,ordinary,nextRaid,bosses,drops);
        }
    }

    static void write(Path target,Snapshot snapshot)throws IOException{
        Path file=target.toAbsolutePath();
        Path directory=file.getParent();
        Files.createDirectories(directory);
        Path staging=Files.createTempFile(directory,"journey-",".tmp");
        try{
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(staging)))){
                out.writeInt(MAGIC);out.writeInt(VERSION);
                writeHero(out,snapshot.hero());
                out.writeLong(snapshot.forestSeed());
                out.writeDouble(snapshot.elapsed());out.writeDouble(snapshot.worldClock());
                out.writeInt(snapshot.gates());out.writeInt(snapshot.quests());
                out.writeInt(snapshot.journal().size());
                for(String entry:snapshot.journal())out.writeUTF(entry);
                for(int count:snapshot.sideQuests())out.writeInt(count);
                out.writeInt(snapshot.spoken());out.writeInt(snapshot.kills());out.writeInt(snapshot.ordinaryKills());
                out.writeLong(snapshot.nextRaidNight());
                for(TerritoryEncounter.Checkpoint boss:snapshot.bosses()){
                    out.writeInt(boss.health());out.writeInt(boss.rematches());
                }
                out.writeInt(snapshot.drops().size());
                for(CoinDrop.Checkpoint drop:snapshot.drops()){
                    out.writeDouble(drop.x());out.writeDouble(drop.y());out.writeInt(drop.value());
                }
            }
            try{Files.move(staging,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException unsupported){Files.move(staging,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(staging);}
    }

    private static Hero readHero(DataInputStream in)throws IOException{
        double x=number(in,100_000),y=number(in,100_000);
        Player.Dir facing=enumValue(in,Player.Dir.values());
        int health=integer(in,1,100);
        double energy=number(in,EnergyMeter.MAX);
        boolean exhausted=in.readBoolean();
        double delay=number(in,EnergyMeter.REGEN_DELAY);
        int shield=integer(in,0,ShieldMeter.MAX),coins=integer(in,0,Integer.MAX_VALUE);
        Inventory.Item[] items=Inventory.Item.values(),slots=new Inventory.Item[Hotbar.SIZE];
        int[] counts=new int[items.length];
        for(int i=0;i<counts.length;i++)counts[i]=integer(in,0,Integer.MAX_VALUE);
        for(int i=0;i<slots.length;i++){
            int item=integer(in,-1,items.length-1);
            if(item>=0)slots[i]=items[item];
        }
        int selected=integer(in,0,Hotbar.SIZE-1);
        int gears=EquipmentLoadout.Gear.values().length;
        EquipmentLoadout.Level[] levels=EquipmentLoadout.Level.values(),owned=new EquipmentLoadout.Level[gears],equipped=owned.clone();
        for(int i=0;i<gears;i++){
            owned[i]=enumValue(in,levels);equipped[i]=enumValue(in,levels);
            if(equipped[i].ordinal()>owned[i].ordinal())throw new IOException("Unowned gear in equipped slot");
        }
        return new Hero(x,y,facing,health,energy,exhausted,delay,shield,coins,counts,slots,selected,owned,equipped);
    }

    private static void writeHero(DataOutputStream out,Hero hero)throws IOException{
        out.writeDouble(hero.x());out.writeDouble(hero.y());out.writeInt(hero.facing().ordinal());
        out.writeInt(hero.health());out.writeDouble(hero.energy());out.writeBoolean(hero.exhausted());out.writeDouble(hero.energyDelay());
        out.writeInt(hero.shield());out.writeInt(hero.coins());
        for(int count:hero.counts())out.writeInt(count);
        for(Inventory.Item slot:hero.slots())out.writeInt(slot==null?-1:slot.ordinal());
        out.writeInt(hero.selected());
        for(int i=0;i<hero.owned().length;i++){
            out.writeInt(hero.owned()[i].ordinal());out.writeInt(hero.equipped()[i].ordinal());
        }
    }

    private static <T> T enumValue(DataInputStream in,T[] values)throws IOException{
        return values[integer(in,0,values.length-1)];
    }

    private static int integer(DataInputStream in,int min,int max)throws IOException{
        int value=in.readInt();
        if(value<min||value>max)throw new IOException("Invalid number in journey save");
        return value;
    }

    private static double number(DataInputStream in,double max)throws IOException{
        double value=in.readDouble();
        if(!Double.isFinite(value)||value<0||value>max)throw new IOException("Invalid coordinate or timer in journey save");
        return value;
    }
}
