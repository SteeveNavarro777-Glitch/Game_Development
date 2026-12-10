import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.lang.reflect.Field;
public final class MageArcaneTests {
 public static void main(String[] args)throws Exception{
  Assets.load();World w=new World(7);MageBoss b=new MageBoss(TankPortal.ROOMS[1]);Player p=new Player(b.x+140,b.y);p.invincible=10000;
  Field attack=MageBoss.class.getDeclaredField("attack");attack.setAccessible(true);
  Field shots=MageBoss.class.getDeclaredField("shots");shots.setAccessible(true);
  var seen=new HashSet<String>();var fired=new HashSet<String>();
  var image=new BufferedImage(640,480,BufferedImage.TYPE_INT_ARGB);var g=image.createGraphics();
  for(int i=0;i<5400;i++){
   if(i==1800)b.damage(b.health()-b.maxHealth()/2,b.x-10,b.y);
   if(i==3500)b.damage(b.health()-b.maxHealth()/4,b.x-10,b.y);
   b.savePrev();
   b.update(1.0/60,p,w,null);
   if(b.state()==ArenaBoss.State.SUMMON||b.takeSummon()!=null)throw new AssertionError("Unexpected summon");
   Object a=attack.get(b);if(a!=null){seen.add(a.toString());if(b.state()==ArenaBoss.State.STRIKE)fired.add(a.toString());}
   if(i%10==0){b.drawGround(g,(int)b.x-320,(int)b.y-240,.5);b.draw(g,(int)b.x-320,(int)b.y-240,.5);}
  }
  g.dispose();if(fired.size()!=4)throw new AssertionError("Missing attacks: "+fired);
  b.damage(100,b.x-10,b.y);if(!((java.util.List<?>)shots.get(b)).isEmpty())throw new AssertionError("Hazards after death");
  System.out.println("Mage attack/render/no-summon/death cleanup checks passed: "+fired);
 }
}
