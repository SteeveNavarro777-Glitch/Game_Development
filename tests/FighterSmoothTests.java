import java.awt.image.BufferedImage;
import java.util.HashSet;
public final class FighterSmoothTests {
 public static void main(String[] args)throws Exception{
 Assets.load();World w=new World(7);FighterBoss b=new FighterBoss(TankPortal.ROOMS[2]);Player p=new Player(b.x+90,b.y);p.invincible=10000;
 var f=FighterBoss.class.getDeclaredField("attack");f.setAccessible(true);var e=FighterBoss.class.getDeclaredField("effects");e.setAccessible(true);var seen=new HashSet<String>();var im=new BufferedImage(640,480,2);var g=im.createGraphics();
 for(int i=0;i<9000;i++){if(i==2200)b.damage(b.health()-b.maxHealth()/2,b.x-10,b.y);if(i==4800)b.damage(b.health()-b.maxHealth()/4,b.x-10,b.y);b.savePrev();b.update(1.0/60,p,w,null);if(b.state()==ArenaBoss.State.STRIKE)seen.add(f.get(b).toString());if(i%15==0){b.drawGround(g,(int)b.x-320,(int)b.y-240,.5);b.draw(g,(int)b.x-320,(int)b.y-240,.5);}}
 g.dispose();if(seen.size()!=5)throw new AssertionError(seen.toString()+" HP="+b.health());b.damage(1000,b.x-10,b.y);if(!((java.util.List<?>)e.get(b)).isEmpty())throw new AssertionError("Effects after death");System.out.println("Fighter attack/render/cleanup passed: "+seen);
 }
}
