/* FILE PURPOSE: PLAYER | Selected equipment, sip-time resources and composed movement/combat state.
 * Code labels and course examples: docs/CODE_GUIDE.md.
 */
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** Agyu. Units are art pixels. Smoothness comes from: acceleration, render interpolation, dust, hit-stop, shake. */
public final class Player implements Drawable, Damageable {
    public enum State { IDLE, WALK, RUN, DASH, ATTACK, GUARD, BASH, DRINK, HURT, DEAD }
    public enum Dir { DOWN, UP, LEFT, RIGHT }

    static final double WALK_SPEED = 92, RUN_SPEED = 150;       // art pixels per second
    static final double ACCEL = 900, DECEL = 1300;              // how fast velocity changes (px/s^2)
    static final double HURT_TIME = 0.30;

    double x, y, px, py;                // current and previous feet position (px,py are used for interpolation)
    double vx, vy;                      // current velocity
    Dir dir = Dir.DOWN;
    State state = State.IDLE;
    final int maxHp = 5;
    // [SECTION: OOP - ENCAPSULATION] Damage and healing methods control private health.
    private int hp = maxHp;
    private final Inventory inventory = new Inventory();
    // [SECTION: OOP - COMPOSITION / ENCAPSULATION] One wallet owns all dropped and spent coins.
    private final Wallet wallet = new Wallet();
    // [SECTION: OOP - COMPOSITION] Gear progression is owned by one encapsulated loadout.
    private final EquipmentLoadout equipment = new EquipmentLoadout();
    double stateTime, animTime, invincible, kbx, kby, dustT;
    // [SECTION: OOP - COMPOSITION] Player owns these focused movement/resource/combat components.
    private final SpearAttack spear = new SpearAttack();
    private final ShieldGuard shield = new ShieldGuard();
    private final ShieldBash bash = new ShieldBash();
    private final JumpMotion jump = new JumpMotion();
    private boolean jumpOnLanding;
    private final EnergyMeter energy = new EnergyMeter();
    private final DashMotion dash = new DashMotion();
    private final ShieldMeter protection = new ShieldMeter();
    private final Hotbar hotbar = new Hotbar();
    private final PotionEffects potionEffects = new PotionEffects();
    private final DrinkMotion drink = new DrinkMotion();
    private double potionCooldown,itemMessageTime;
    private String itemMessage="";
    private double attackBuffer,comboGrace;
    private double gaitDistance;
    private final FootstepSound footsteps=new FootstepSound();
    private int nextCombo;
    private Dir bufferedDir = Dir.DOWN;

    // [BLOCK: FUNCTION] Player.Player - Initialize Player state.
    Player(double x, double y) {
        this.x = px = x; this.y = py = y;
        inventory.add(Inventory.Item.SPEAR, 1);inventory.add(Inventory.Item.SHIELD, 1);
        inventory.add(Inventory.Item.HEALTH_POTION, 3);
        // A new journey uses the wallet's default empty balance.
        inventory.add(Inventory.Item.ENERGY_POTION, 3);inventory.add(Inventory.Item.SHIELD_POTION, 2);
    }

    JourneySave.Hero checkpoint(){
        Inventory.Item[] items=Inventory.Item.values();
        int[] counts=new int[items.length];
        for(Inventory.Item item:items)counts[item.ordinal()]=inventory.count(item);
        Inventory.Item[] slots=new Inventory.Item[Hotbar.SIZE];
        for(int i=0;i<slots.length;i++)slots[i]=hotbar.item(i);
        EquipmentLoadout.Gear[] gear=EquipmentLoadout.Gear.values();
        EquipmentLoadout.Level[] owned=new EquipmentLoadout.Level[gear.length],equipped=owned.clone();
        for(EquipmentLoadout.Gear type:gear){
            owned[type.ordinal()]=equipment.ownedLevel(type);
            equipped[type.ordinal()]=equipment.level(type);
        }
        return new JourneySave.Hero(x,y,dir,hp,energy.value(),energy.exhausted(),energy.recoveryDelay(),
                protection.value(),coins(),counts,slots,hotbar.selectedIndex(),owned,equipped);
    }

    void restore(JourneySave.Hero saved,World world){
        x=saved.x();y=saved.y();dir=saved.facing();
        if(world.blocked(feetBox())){x=World.SPAWN_X;y=World.SPAWN_Y;}
        savePrev();hp=Math.min(maxHp,saved.health());
        energy.restoreProgress(saved.energy(),saved.exhausted(),saved.energyDelay());
        protection.restore();protection.absorb(ShieldMeter.MAX-saved.shield());
        if(coins()>0)wallet.spend(coins());
        if(saved.coins()>0)addCoins(saved.coins());
        for(Inventory.Item item:Inventory.Item.values())inventory.restoreCount(item,saved.counts()[item.ordinal()]);
        for(int i=0;i<Hotbar.SIZE;i++)hotbar.clear(i);
        for(int i=0;i<Hotbar.SIZE;i++)if(saved.slots()[i]!=null)hotbar.assign(i,saved.slots()[i]);
        hotbar.select(saved.selected());
        EquipmentLoadout.Level[] levels=EquipmentLoadout.Level.values();
        for(EquipmentLoadout.Gear type:EquipmentLoadout.Gear.values()){
            for(int i=1;i<=saved.owned()[type.ordinal()].ordinal();i++)equipment.upgrade(type,levels[i]);
            equipment.equip(type,saved.equipped()[type.ordinal()]);
        }
    }
    // [BLOCK: OOP: ENCAPSULATION] Player.health - Read current private health through the damage contract.
    public int health() { return hp; }
    // [BLOCK: OOP: ENCAPSULATION] Player.maxHealth - Read the maximum health allowed for Agyu.
    public int maxHealth() { return maxHp; }
    // [BLOCK: OOP: COMPOSITION] Player.energy - Read current energy from the owned EnergyMeter.
    public double energy() { return energy.value(); }
    // [BLOCK: RESOURCE LIMIT] Player.maxEnergy - Read the shared energy capacity.
    public double maxEnergy() { return EnergyMeter.MAX; }
    // [BLOCK: ECONOMY READ] Player.coins - Expose the wallet balance to the HUD and smith shop.
    int coins(){return wallet.balance();}
    // [BLOCK: ECONOMY REWARD] Player.addCoins - Route enemy rewards through the wallet invariant.
    void addCoins(int amount){wallet.deposit(amount);}
    boolean collectCoins(int amount){return wallet.tryDeposit(amount);}
    // [BLOCK: ECONOMY TRANSACTION] Player.spendCoins - Let shops charge atomically without mutating balance directly.
    boolean spendCoins(int price){return wallet.spend(price);}
    // [BLOCK: EQUIPMENT READ] Player.equipment - Expose upgrade queries without exposing mutable fields.
    EquipmentLoadout equipment(){return equipment;}
    // [BLOCK: EQUIPMENT TRANSACTION] Player.buyUpgrade - Charge only after validating the next legal tier.
    boolean buyUpgrade(EquipmentLoadout.Gear gear,EquipmentLoadout.Level level,int price){
        if(!equipment.canUpgrade(gear,level)||!wallet.spend(price))return false;
        boolean purchased=equipment.upgrade(gear,level);
        if(purchased)message("Purchased "+level.label+" "+gear.label+" - open inventory [I] to equip",4.0);
        return purchased;
    }
    // [BLOCK: COMBAT PROGRESSION] Player.spearDamage - Apply the equipped spear tier to each hit.
    int spearDamage(int baseDamage){return equipment.spearDamage(baseDamage);}
    // [BLOCK: EQUIPMENT LABEL] Player.itemLabel - Show the equipped tier in inventory/hotbar UI.
    String itemLabel(Inventory.Item item){
        if(item==Inventory.Item.SPEAR)return equipment.level(EquipmentLoadout.Gear.SPEAR).label+" Spear";
        if(item==Inventory.Item.SHIELD)return equipment.level(EquipmentLoadout.Gear.SHIELD).label+" Shield";
        return item==null?"Empty Hands":item.label;
    }
    // [BLOCK: FUNCTION] Player.energyExhausted - Handle energy exhausted for Player.
    boolean energyExhausted() { return energy.exhausted(); }
    // [BLOCK: FUNCTION] Player.dashing - Handle dashing for Player.
    boolean dashing() { return state == State.DASH; }
    // [BLOCK: FUNCTION] Player.dashCooldown - Handle dash cooldown for Player.
    double dashCooldown() { return dash.cooldown(); }
    // [BLOCK: FUNCTION] Player.inventory - Handle inventory for Player.
    Inventory inventory() { return inventory; }
    // [BLOCK: RESOURCE READ] Player.protection - Read blue potion damage absorption separately from directional guarding.
    int protection(){return protection.value();}
    // [BLOCK: RESOURCE READ] Player.maxProtection - Read the fixed blue potion shield capacity.
    int maxProtection(){return ShieldMeter.MAX;}
    // [BLOCK: COMPOSED ARRAY] Player.hotbar - Expose validated slot operations without exposing its backing array.
    Hotbar hotbar(){return hotbar;}
    // [BLOCK: ITEM FEEDBACK] Player.itemMessage - Read the last short potion-use result for the hotbar.
    String itemMessage(){return itemMessage;}
    // [BLOCK: ITEM FEEDBACK] Player.itemMessageTime - Read how long temporary item feedback remains visible.
    double itemMessageTime(){return itemMessageTime;}
    // [BLOCK: ITEM FEEDBACK] Player.message - Keep failed or successful item actions visible briefly.
    private void message(String text){itemMessage=text;itemMessageTime=1.5;}
    // [BLOCK: TIMED ITEM FEEDBACK] Player.message - Keep important purchase instructions visible after leaving the smith.
    private void message(String text,double seconds){itemMessage=text;itemMessageTime=Math.max(0,seconds);}
    // [BLOCK: ITEM RENDER STATE] Player.drinking - Expose an active drinking action to the HUD and renderer.
    boolean drinking(){return state==State.DRINK&&drink.active();}
    // [BLOCK: ITEM PROGRESS] Player.drinkProgress - Read the active action's normalized progress for the selected slot.
    double drinkProgress(){return drink.progress();}
    // [BLOCK: ITEM POSE] Player.drinkPose - Read the authored pose selected by the drinking timeline.
    int drinkPose(){return drink.pose();}
    // [BLOCK: VISIBLE EQUIPMENT] Player.heldItem - Show the current bottle during a sip and only owned equipment otherwise.
    Inventory.Item heldItem(){Inventory.Item item=drinking()?drink.item():hotbar.selectedItem();return drinking()||inventory.count(item)>0?item:null;}
    // [BLOCK: INVENTORY EQUIP] Player.equipItem - Move an owned item to a hotbar slot without duplicating supplies and cancel conflicting hand actions.
    boolean equipItem(int slot,Inventory.Item item){
        if(item==null||inventory.count(item)==0)return false;
        hotbar.assign(slot,item);itemMessageTime=0;
        GameSfx.play("equip_item");
        if(drink.active()&&drink.item()!=item)cancelDrink();
        if(item!=Inventory.Item.SPEAR&&(state==State.ATTACK||comboGrace>0)){
            resetCombo();if(state==State.ATTACK)setState(State.IDLE);
        }
        if(item!=Inventory.Item.SHIELD){bash.cancel();if(state==State.BASH)setState(State.IDLE);}
        return true;
    }
    // [BLOCK: INVENTORY GEAR EQUIP] Player.equipGear - Equip only an owned smith tier and bind its generic gear item to the chosen quick slot.
    boolean equipGear(int slot,Inventory.Item item,EquipmentLoadout.Level level){
        EquipmentLoadout.Gear gear=item==Inventory.Item.SPEAR?EquipmentLoadout.Gear.SPEAR:
                item==Inventory.Item.SHIELD?EquipmentLoadout.Gear.SHIELD:null;
        EquipmentLoadout.Level previous=gear==null?null:equipment.level(gear);
        if(gear==null||inventory.count(item)==0||!equipment.equip(gear,level)){
            message("That gear tier is not owned");return false;
        }
        if(gear==EquipmentLoadout.Gear.SPEAR&&previous!=level){
            resetCombo();
            if(state==State.ATTACK)setState(State.IDLE);
        }
        if(gear==EquipmentLoadout.Gear.SHIELD&&previous!=level){
            bash.cancel();
            if(state==State.BASH)setState(State.IDLE);
        }
        equipItem(slot,item);message(level.label+" "+gear.label+" equipped",2.5);return true;
    }
    // [BLOCK: INVENTORY STOW] Player.clearSlot - Remove a quick reference while retaining every item quantity in the bag.
    void clearSlot(int slot){
        hotbar.clear(slot);itemMessageTime=0;
        if(drink.active())cancelDrink();
        if(state==State.ATTACK){resetCombo();setState(State.IDLE);}
        if(hotbar.selectedItem()!=Inventory.Item.SHIELD){bash.cancel();if(state==State.BASH)setState(State.IDLE);}
    }
    // [BLOCK: INVENTORY USE AVAILABILITY] Player.inventoryCanUse - Enable the inventory use action only for owned, useful potions and stable player states.
    boolean inventoryCanUse(Inventory.Item item){return item!=null&&item.potion()&&alive()&&inventory.count(item)>0&&potionUseful(item)&&potionCooldown<=1e-9&&!airborne()&&
        (state==State.IDLE||state==State.WALK||state==State.RUN||state==State.GUARD);}
    // [BLOCK: RESOURCE VALIDATION] Player.potionUseful - Test whether a resource still needs recovery at start and at the sip commit.
    private boolean potionUseful(Inventory.Item item){return switch(item){case HEALTH_POTION->hp<maxHp;case ENERGY_POTION->energy.value()<EnergyMeter.MAX-1e-9;case SHIELD_POTION->protection.value()<ShieldMeter.MAX;default->false;};}
    // [BLOCK: ITEM ACTION / ENCAPSULATION] Player.usePotion - Start a validated raise-sip-lower action; consumption happens only at the sip.
    boolean usePotion(Inventory.Item item) {
        if(item==null||!item.potion()||!alive())return false;
        if(state==State.DASH||state==State.ATTACK||state==State.GUARD||state==State.BASH||state==State.HURT||state==State.DRINK||airborne()){
            message("Cannot drink during this action");return false;
        }
        if(potionCooldown>1e-9){message("Potion is not ready yet");return false;}
        if(inventory.count(item)==0){message("No "+item.label.toLowerCase(java.util.Locale.ROOT)+"s left");return false;}
        if(!potionUseful(item)){message("Resource already full");return false;}
        int slot=hotbar.indexOf(item);if(slot>=0)hotbar.select(slot);else hotbar.assign(hotbar.selectedIndex(),item);
        GameSfx.play("bottle_handle");
        resetCombo();vx=vy=0;drink.begin(item);setState(State.DRINK);potionCooldown=DrinkMotion.DURATION;
        message("Drinking "+item.label.toLowerCase(java.util.Locale.ROOT));return true;
    }
    // [BLOCK: ONE-SHOT ITEM COMMIT] Player.sipPotion - Spend one useful potion at the mouth-contact frame and apply its matching resource/effect.
    private void sipPotion(){
        Inventory.Item item=drink.item();
        if(!alive()||item==null)return;
        if(!potionUseful(item)){message("Resource already full");return;}
        if(!inventory.consume(item)){message("No potion left");return;}
        switch(item){case HEALTH_POTION:hp=Math.min(maxHp,hp+2);break;case ENERGY_POTION:energy.restore(60);break;
            case SHIELD_POTION:protection.restore();break;default:throw new IllegalStateException("Potion required");}
        GameSfx.play("potion_drink");
        GameSfx.play(switch(item){
            case HEALTH_POTION -> "restore_health";
            case ENERGY_POTION -> "restore_energy";
            case SHIELD_POTION -> "restore_shield";
            default -> throw new IllegalStateException("Potion required");
        });
        potionEffects.play(item);message(item.label+" used");
    }
    // [BLOCK: ITEM INTERRUPTION] Player.cancelDrink - Release the bottle animation without consuming an uncommitted potion.
    private void cancelDrink(){drink.cancel();if(state==State.DRINK)setState(State.IDLE);}

    // [BLOCK: ARRAY SELECTION / EQUIPMENT] Player.itemsInput - Apply hotbar commands and route the primary action to the selected owned item.
    private KeyHandler.Input itemsInput(KeyHandler.Input input){
        Inventory.Item previousItem=hotbar.selectedItem();
        int previousSlot=hotbar.selectedIndex();
        if(input.slot>=0)hotbar.select(input.slot);
        hotbar.cycle(input.scroll);
        if(input.swapFrom>=0){
            hotbar.swap(input.swapFrom,input.swapTo);
            GameSfx.play("hotbar_drop");
        }else if(hotbar.selectedIndex()!=previousSlot)GameSfx.play("hotbar_select");
        Inventory.Item item=hotbar.selectedItem();boolean owned=inventory.count(item)>0;
        if(item!=previousItem)itemMessageTime=0;
        if(item!=Inventory.Item.SPEAR&&(state==State.ATTACK||comboGrace>0)){
            resetCombo();if(state==State.ATTACK)setState(State.IDLE);
        }
        if(item!=Inventory.Item.SHIELD&&(item!=previousItem||state==State.BASH)){
            bash.cancel();if(state==State.BASH)setState(State.IDLE);
        }
        boolean guarding=inventory.count(Inventory.Item.SHIELD)>0&&(input.guard||
                item==Inventory.Item.SHIELD&&owned&&(input.primary||input.pressed(KeyHandler.ATTACK)));
        if(drink.active()&&(item!=drink.item()||guarding||input.pressed(KeyHandler.DASH)||input.pressed(KeyHandler.JUMP)))cancelDrink();
        boolean potionCommand=input.pressed(KeyHandler.HEAL)||item!=null&&item.potion()&&
                (input.pressed(KeyHandler.ATTACK)||input.pressed(KeyHandler.USE_ITEM));
        if(!guarding&&potionCommand){
            if(state==State.GUARD)setState(State.IDLE);
            if(input.pressed(KeyHandler.HEAL))usePotion(Inventory.Item.HEALTH_POTION);
            else if(item!=null&&item.potion()&&(input.pressed(KeyHandler.ATTACK)||input.pressed(KeyHandler.USE_ITEM)))usePotion(item);
        }
        return input.combat(hotbar.selectedItem()==Inventory.Item.SPEAR&&inventory.count(Inventory.Item.SPEAR)>0,guarding);
    }

    // [BLOCK: FUNCTION] Player.savePrev - Handle save prev for Player.
    void savePrev() { px = x; py = y; jump.savePrev(); }
    // [BLOCK: FUNCTION] Player.airborne - Handle airborne for Player.
    boolean airborne() { return jump.airborne(); }
    // [BLOCK: FUNCTION] Player.jumpHeight - Handle jump height for Player.
    double jumpHeight() { return jump.height(); }
    // [BLOCK: FUNCTION] Player.comboStep - Handle combo step for Player.
    int comboStep() { return state == State.ATTACK || comboGrace > 0 ? spear.stage() + 1 : 0; }
    // [BLOCK: FUNCTION] Player.comboName - Handle combo name for Player.
    String comboName() { return comboStep() == 0 ? "" : spear.name(); }
    // [BLOCK: FUNCTION] Player.feetBox - Handle feet box for Player.
    Rectangle2D.Double feetBox() { return new Rectangle2D.Double(x-5*GameScale.AGYU,y-6*GameScale.AGYU,10*GameScale.AGYU,6*GameScale.AGYU); }

    // [BLOCK: PLAYER STATE MACHINE] Player.update - Resolve input priority, movement, jumps, shield, energy and spear combos.
    void update(double dt, KeyHandler.Input keys, World world, List<Enemy> enemies) {
        potionEffects.update(dt);potionCooldown=Math.max(0,potionCooldown-dt);itemMessageTime=Math.max(0,itemMessageTime-dt);
        if(alive())keys=itemsInput(keys);
        animTime += dt;
        double previousTime = stateTime;
        stateTime += dt;
        invincible = Math.max(0, invincible - dt);
        comboGrace = Math.max(0, comboGrace - dt);
        shield.update(dt);
        bash.tick(dt);
        dash.updateCooldown(dt);
        if (alive()) energy.update(dt, state != State.RUN && state != State.DASH);
        boolean wasAirborne = jump.airborne();
        boolean jumpPressed = keys.pressed(KeyHandler.JUMP);
        if (keys.guard || state == State.HURT || state == State.DEAD) jumpOnLanding = false;
        else if (jumpPressed && jump.nearLanding()) jumpOnLanding = true;
        boolean landed = jump.update(dt);
        boolean repeatJump = landed && jumpOnLanding;
        if (landed) {
            jumpOnLanding = false;
            if (alive()) {Fx.dust(x, y);GameSfx.play("jump_land");}
        }
        if (state == State.DEAD) {
            resetCombo();
            return;
        }
        if (state == State.HURT) {
            resetCombo();
            move(kbx * dt, kby * dt, world);
            kbx *= Math.exp(-6 * dt); kby *= Math.exp(-6 * dt); vx = vy = 0;
            if (stateTime >= HURT_TIME) setState(State.IDLE);
            return;
        }
        if (state == State.DASH) {
            updateDash(dt, world);
            return; // Inputs during the burst do not leave a queued jump or attack.
        }
        if(state==State.DRINK){
            dir=facingFor(keys);moveFromInput(dt,keys,world,WALK_SPEED*.35);
            if(drink.advance(dt))sipPotion();
            if(drink.finished()){drink.cancel();setState(State.IDLE);}return;
        }
        if (keys.pressed(KeyHandler.DASH) && !keys.guard && !wasAirborne && !jump.airborne()
                && dash.ready() && energy.spend(DashMotion.COST)) {
            resetCombo();bash.cancel();
            dir = facingFor(keys);
            double dx = (keys.right ? 1 : 0) - (keys.left ? 1 : 0);
            double dy = (keys.down ? 1 : 0) - (keys.up ? 1 : 0);
            if (dx == 0 && dy == 0) { double[] facing = vec(); dx = facing[0]; dy = facing[1]; }
            dash.begin(dx, dy); vx = vy = 0; setState(State.DASH);
            GameSfx.play("dash_lightning");
            Fx.burst(x, y - 15*GameScale.AGYU, 0x9EF3FF, 10, 65, .2, 0, 1);
            updateDash(dt, world);
            return;
        }
        // Guard wins simultaneous ground inputs, but never snaps an airborne hop down.
        boolean freeToJump = state == State.IDLE || state == State.WALK || state == State.RUN;
        if (freeToJump && !keys.guard && (repeatJump || (jumpPressed && !wasAirborne))) {
            resetCombo();bash.cancel();jump.begin();
            GameSfx.play("jump_takeoff");
        }
        if (jump.airborne()) resetCombo();
        if (keys.guard && !jump.airborne()) {
            resetCombo();
            if (state != State.GUARD) {
                bash.cancel();vx=vy=0;shield.raise();setState(State.GUARD);
                GameSfx.play(GameSfx.tier(equipment.level(EquipmentLoadout.Gear.SHIELD))+"_shield_raise_01");
            }
            dir = facingFor(keys);
            moveFromInput(dt, keys, world, WALK_SPEED * equipment.guardMoveMultiplier());
            return;
        }
        if (state == State.BASH) {
            if (keys.pressed(KeyHandler.USE_ITEM)) bash.queue(facingFor(keys));
            updateShieldBash(previousTime,world,enemies);
            return;
        }
        if (!wasAirborne && !jump.airborne() && keys.pressed(KeyHandler.USE_ITEM)
                && heldItem()==Inventory.Item.SHIELD){
            beginShieldBash(facingFor(keys),false);
            return;
        }
        if (state == State.GUARD) setState(State.IDLE);
        if (keys.pressed(KeyHandler.ATTACK) && !jump.airborne()) {
            attackBuffer = 1; // One follow-up slot; it survives until this move can chain.
            bufferedDir = facingFor(keys);
        }
        if (state != State.ATTACK) dir = facingFor(keys);
        if (state == State.ATTACK) {
            double lunge = spear.lungeSpeed(stateTime);
            double[] direction = vec();
            move(direction[0] * lunge * dt, direction[1] * lunge * dt, world);
            vx = vy = 0;
            spear.update(this, previousTime, stateTime, enemies);
            if (attackBuffer > 0 && stateTime >= spear.chainAt()) {
                beginAttack();
            } else if (stateTime >= spear.duration()) {
                nextCombo = spear.nextStage();
                spear.cancel();
                setState(State.IDLE);
                comboGrace = .30;
            }
            return;
        }
        if (attackBuffer > 0) {
            beginAttack();
            return;
        }
        boolean sprinting = keys.run && energy.canSprint();
        double beforeX = x, beforeY = y;
        boolean moving = moveFromInput(dt, keys, world, sprinting ? RUN_SPEED : WALK_SPEED);
        boolean traveled = Math.hypot(x - beforeX, y - beforeY) > 1e-6;
        if (moving) {
            if (sprinting && traveled) energy.sprint(dt);
            setState(sprinting && traveled ? State.RUN : State.WALK);
            dustT -= dt;
            if (dustT <= 0 && !jump.airborne()) {
                Fx.dust(x - vx * 0.03, y);
                dustT = state == State.RUN ? 0.09 : 0.22;
            }
        } else if (Math.hypot(vx, vy) < 8) setState(State.IDLE);
    }

    // [BLOCK: SHIELD COMBO] Use the selected shield for a committed two-strike chain.
    private void beginShieldBash(Dir direction,boolean chaining){
        resetCombo();
        dir=direction;
        bash.begin(equipment.level(EquipmentLoadout.Gear.SHIELD),chaining);
        setState(State.BASH);stateTime=0;vx=vy=0;
    }

    private void updateShieldBash(double previous,World world,List<Enemy> enemies){
        double[] facing=vec();
        double travel=bash.travel(previous,stateTime);
        move(facing[0]*travel,facing[1]*travel,world);
        bash.update(this,previous,stateTime,facing[0],facing[1],enemies);
        if(stateTime<bash.duration())return;
        if(bash.queued()!=null)beginShieldBash(bash.queued(),true);
        else{bash.finish();setState(State.IDLE);}
    }

    // [BLOCK: FUNCTION] Player.updateDash - Advance update dash state with elapsed time.
    private void updateDash(double dt, World world) {
        double travel = dash.advance(dt);
        // At most three art pixels per collision query, even with a coarse simulation step.
        int steps = Math.max(1, (int) Math.ceil(travel / 3));
        double mx = dash.dx() * travel / steps, my = dash.dy() * travel / steps;
        double trailX = x, trailY = y;
        for (int i = 0; i < steps; i++) {
            double beforeX = x, beforeY = y;
            move(mx, my, world);
            if (Math.hypot(x - trailX, y - trailY) >= 11 || i == steps - 1) {
                BufferedImage body = HeldItemArt.dashFrame(heldItem(),dir,HeldItemArt.walkPose(animTime,true),
                        equipment.level(EquipmentLoadout.Gear.SPEAR),equipment.level(EquipmentLoadout.Gear.SHIELD));
                DashEffects.emit(trailX, trailY, x, y, body); trailX = x; trailY = y;
            }
            if (Math.abs(x - beforeX - mx) > 1e-6 || Math.abs(y - beforeY - my) > 1e-6) {
                dash.cancel(); break;
            }
        }
        vx = vy = 0;
        if (!dash.active()) {
            Fx.burst(x, y - 12*GameScale.AGYU, 0x9EF3FF, 5, 34, .16, 0, 1);
            setState(State.IDLE);
        }
    }

    // [BLOCK: FUNCTION] Player.moveFromInput - Handle move from input for Player.
    private boolean moveFromInput(double dt, KeyHandler.Input keys, World world, double speed) {
        double dx = (keys.right ? 1 : 0) - (keys.left ? 1 : 0);
        double dy = (keys.down ? 1 : 0) - (keys.up ? 1 : 0);
        boolean moving = dx != 0 || dy != 0;
        double length = Math.max(1, Math.hypot(dx, dy));
        vx = approach(vx, moving ? dx / length * speed : 0, (moving ? ACCEL : DECEL) * dt);
        vy = approach(vy, moving ? dy / length * speed : 0, (moving ? ACCEL : DECEL) * dt);
        double oldX=x,oldY=y;
        move(vx * dt, vy * dt, world);
        // Wrap at a common multiple of the 64-, 48- and 16-pixel gait loops.
        double distance=Math.hypot(x-oldX,y-oldY);
        gaitDistance=(gaitDistance+distance)%192;
        if(moving&&!jump.airborne())footsteps.player(world,speed==RUN_SPEED,distance,x,y);
        return moving;
    }

    // [BLOCK: FUNCTION] Player.facingFor - Handle facing for for Player.
    private Dir facingFor(KeyHandler.Input keys) {
        int dx = (keys.right ? 1 : 0) - (keys.left ? 1 : 0);
        int dy = (keys.down ? 1 : 0) - (keys.up ? 1 : 0);
        if (dx != 0) return dx < 0 ? Dir.LEFT : Dir.RIGHT;
        if (dy != 0) return dy < 0 ? Dir.UP : Dir.DOWN;
        return dir;
    }

    // [BLOCK: FUNCTION] Player.resetCombo - Handle reset combo for Player.
    private void resetCombo() {
        attackBuffer = comboGrace = 0;nextCombo = 0;spear.cancel();
    }

    // [BLOCK: COMBAT: COMPOSITION] Player.beginAttack - Start the selected spear move and reset matching combo timers.
    private void beginAttack() {
        int stage = state == State.ATTACK ? spear.nextStage() :
                comboGrace > 0 ? nextCombo : 0;
        dir = bufferedDir;
        setState(State.ATTACK);
        stateTime = 0;
        attackBuffer = comboGrace = 0;
        vx = vy = 0;
        spear.begin(stage,equipment.level(EquipmentLoadout.Gear.SPEAR));
    }

    // [BLOCK: FUNCTION] Player.approach - Handle approach for Player.
    private static double approach(double v, double target, double step) {
        return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
    }

    // [BLOCK: FUNCTION] Player.setState - Handle set state for Player.
    private void setState(State s) { if (state != s) { state = s; stateTime = 0; } }

    void arriveThroughPortal(TankPortal.Passage passage){
        arriveAt(passage.x(),passage.y(),passage.facing());
    }

    void arriveAt(double x,double y,Dir facing){
        this.x=x;this.y=y;dir=facing;
        vx=vy=kbx=kby=0;
        jumpOnLanding=false;
        resetCombo();
        setState(State.IDLE);
        savePrev();
    }

    void restAtHome(){
        hp=maxHp;
        energy.restoreProgress(EnergyMeter.MAX,false,0);
    }

    // [BLOCK: FUNCTION] Player.move - Handle move for Player.
    private void move(double mx, double my, World w) {
        int steps=Math.max(1,(int)Math.ceil(Math.max(Math.abs(mx),Math.abs(my))/3));
        double dx=mx/steps,dy=my/steps;
        boolean inRoom=y>=w.rows*World.T;
        for(int i=0;i<steps;i++){
            if(dx!=0){double old=x;x=Math.max(16,Math.min(w.cols*World.T-16,x+dx));if(w.blocked(feetBox())){x=old;vx=0;dx=0;}else if(Math.abs(x-old-dx)>1e-6){vx=0;dx=0;}}
            if(dy!=0){double old=y;y=inRoom?y+dy:Math.max(48,Math.min(w.rows*World.T-4,y+dy));if(w.blocked(feetBox())){y=old;vy=0;dy=0;}else if(Math.abs(y-old-dy)>1e-6){vy=0;dy=0;}}
            if(dx==0&&dy==0)break;
        }
    }

    // [BLOCK: FUNCTION] Player.vec - Handle vec for Player.
    private double[] vec() {
        switch (dir) {
            case UP: return new double[]{0, -1};
            case DOWN: return new double[]{0, 1};
            case LEFT: return new double[]{-1, 0};
            default: return new double[]{1, 0};
        }
    }


    // [BLOCK: FUNCTION] Player.blocksFrom - Handle blocks from for Player.
    boolean blocksFrom(double fromX, double fromY) {
        return state == State.GUARD && alive() && ShieldGuard.faces(dir, fromX - x, fromY - y,
                equipment.guardThreshold());
    }

    // [BLOCK: OOP: ENCAPSULATION] Player.damage - Resolve dash/guard protection, update private health and apply hurt/death state.
    public void damage(int dmg, double fromX, double fromY) {
        if (dmg <= 0 || state == State.DEAD || state == State.DASH) return;
        if (blocksFrom(fromX, fromY)) { shield.block(this); return; }
        if (invincible > 0) return;
        resetCombo();bash.cancel();cancelDrink();
        int previousProtection=protection.value();dmg=protection.absorb(dmg);
        if(previousProtection!=protection.value())potionEffects.play(Inventory.Item.SHIELD_POTION);
        if(previousProtection>0&&protection.value()==0)GameSfx.play("potion_shield_break");
        hp -= dmg; invincible = 1.0;
        Fx.shake(3, 0.25); Fx.hitStop(0.07);
        if (hp <= 0) { hp = 0; state = State.DEAD; stateTime = 0; GameSfx.play("agyu_defeat"); return; }
        if(dmg>0&&GameSfx.active())GameSfx.play(GameSfx.variant("agyu_hurt",3));
        state = State.HURT; stateTime = 0;
        double ax = x - fromX, ay = y - fromY, len = Math.max(1, Math.hypot(ax, ay));
        kbx = ax / len * 210; kby = ay / len * 210;
    }

    // [BLOCK: FUNCTION] Player.sortY - Handle sort y for Player.
    public double sortY() { return y; }

    // [BLOCK: FUNCTION] Player.draw - Render draw using the current graphics state.
    public void draw(Graphics2D graphics, int camX, int camY, double alpha) {
        int sx = (int) Math.round(px + (x - px) * alpha) - camX;
        int sy = (int) Math.round(py + (y - py) * alpha) - camY;
        Graphics2D g=GameScale.agyuGraphics(graphics,sx,sy);
        try{
        sx=sy=0;
        g.setColor(new Color(0, 0, 0, 70));
        g.fillOval(sx - 11, sy - 4, 22, 8);
        // The shadow and collision stay on the ground; all held gear rises with Agyu.
        sy -= (int) Math.round(jump.renderHeight(alpha));
        if(alive())potionEffects.draw(g,sx,sy,protection.value()>0);
        Composite original = g.getComposite();
        if (invincible > 0 && state != State.DEAD && ((int) (invincible * 14)) % 2 == 0)
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.4f));
        // Weapon angle determines layering during both directional cuts and the full turn.
        boolean attacking = state == State.ATTACK;
        EquipmentLoadout.Level spearLevel=equipment.level(EquipmentLoadout.Gear.SPEAR);
        EquipmentLoadout.Level shieldLevel=equipment.level(EquipmentLoadout.Gear.SHIELD);
        SpearAttack.Pose attackPose = attacking ? spear.pose(dir, stateTime) : null;
        CombatBody.Frame attackBody = attacking ? spear.body(dir, stateTime) : null;
        Dir attackFacing = attacking ? spear.poseDirection(dir,stateTime) : dir;
        boolean behindBody = attacking && Math.sin(attackPose.angle()) < -.12;
        if (attacking) {
            spear.drawTrail(g,sx,sy,dir,stateTime);
            if (behindBody) spear.drawWeapon(g,sx,sy,attackFacing,attackPose);
        }
        int leanX = attacking ? spear.bodyOffsetX(dir, stateTime) : 0;
        int leanY = attacking ? spear.bodyOffsetY(dir, stateTime) : 0;
        if(state==State.BASH){
            int lean=bash.lean(stateTime);
            leanX=switch(dir){case LEFT->-lean;case RIGHT->lean;default->0;};
            leanY=switch(dir){case UP->-lean;case DOWN->lean;default->0;};
        }
        Inventory.Item held=heldItem();
        // Every non-combat state uses one complete supplied sprite at the same native foot anchor.
        boolean selectedBody=state!=State.DEAD&&state!=State.ATTACK;
        if(selectedBody){
            boolean moving=Math.hypot(vx,vy)>3;
            if(state==State.GUARD||state==State.BASH)
                HeldItemArt.drawGuard(g,sx+leanX,sy+leanY,held,dir,gaitDistance,moving,spearLevel,shieldLevel);
            else if(drinking())HeldItemArt.drawDrinking(g,sx,sy,held,dir,drink.pose(),animTime,moving,spearLevel,shieldLevel);
            else if(state==State.HURT)HeldItemArt.drawHurt(g,sx,sy,dir,stateTime,spearLevel,shieldLevel);
            else if(state==State.DASH)
                HeldItemArt.drawFrame(g,sx,sy,HeldItemArt.dashFrame(held,dir,HeldItemArt.walkPose(animTime,true),spearLevel,shieldLevel));
            else if((state==State.WALK||state==State.RUN)&&moving&&!airborne()){
                if(state==State.RUN)HeldItemArt.drawRun(g,sx,sy,held,dir,gaitDistance,spearLevel,shieldLevel);
                else HeldItemArt.drawWalk(g,sx,sy,held,dir,gaitDistance,spearLevel,shieldLevel);
            }else HeldItemArt.draw(g,sx,sy,held,dir,airborne()?0:HeldItemArt.walkPose(animTime,false),spearLevel,shieldLevel);
        }else{
            BufferedImage image=state==State.DEAD?Assets.die[dir.ordinal()]:
                    GearPoseArt.attackBody(attackBody.image(),attackFacing,shieldLevel);
            g.drawImage(image,sx-image.getWidth()/2+leanX,sy-image.getHeight()+1+leanY,null);
        }
        if (attacking && !behindBody && spear.drawWeapon(g,sx,sy,attackFacing,attackPose))
            attackBody.drawGrip(g,sx-32+leanX,sy-63+leanY);
        if (state == State.GUARD) shield.drawImpact(g,sx,sy,dir,shieldLevel);
        if (state == State.BASH) bash.draw(g,sx+leanX,sy+leanY,dir,stateTime);
        g.setComposite(original);
        }finally{g.dispose();}
    }
}
