package abilityadditions.melee.items;

import abilityadditions.melee.classes.*;
import abilityadditions.melee.units.*;
import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.scene.style.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.type.*;
import mindustry.ui.*;
import mindustry.ui.dialogs.*;
import mindustry.world.*;
import mindustry.world.blocks.distribution.*;

public class MeleeItems{

    public static final Color SWORD_COLOR = Color.valueOf("ff3f00");
    public static final Color SPEAR_COLOR = Color.valueOf("0000ff");
    public static final Color DAGGER_COLOR = Color.valueOf("9d00eb");

    public static final float EQUIP_RANGE = 145f;
    public static final float UNIT_RING_RADIUS = 20f;
    public static final float EQUIP_HITBOX_RADIUS = 22f;

    public static Item swordClassT1;
    public static Item spearClassT1;
    public static Item daggerClassT1;
    public static Effect simpleEquipEffect;

    private static boolean eventsHooked = false;
    private static boolean wasTouched = false;
    private static boolean skipNextRelease = false;
    private static long equipBlockUntilMs = 0L;
    private static long lastControlWarnMs = 0L;

    private static int tapCount = 0;
    private static long lastTapMs = 0L;
    private static int lastTappedUnitId = -1;
    private static @Nullable Building lastTappedBuilding;

    private static final IntMap<PrevCarry> prevCarries = new IntMap<>();

    public static void load(){
        swordClassT1 = new Item("sword-class-t1", SWORD_COLOR){{
            localizedName = "Sword Class (T1)";
            description = "Tier 1 Sword equipment class. Core units can carry only 1 Class item at a time. Drag or tap inside an Ixen's ring to equip it.";
            cost = 1.5f;
            shownPlanets.add(Planets.serpulo);
        }};

        spearClassT1 = new Item("spear-class-t1", SPEAR_COLOR){{
            localizedName = "Spear Class (T1)";
            description = "Tier 1 Spear equipment class. Core units can carry only 1 Class item at a time. Drag or tap inside an Ixen's ring to equip it.";
            cost = 1.5f;
            shownPlanets.add(Planets.serpulo);
        }};

        daggerClassT1 = new Item("dagger-class-t1", DAGGER_COLOR){{
            localizedName = "Dagger Class (T1)";
            description = "Tier 1 Dagger equipment class. Core units can carry only 1 Class item at a time. Drag or tap inside an Ixen's ring to equip it.";
            cost = 1.5f;
            shownPlanets.add(Planets.serpulo);
        }};

        simpleEquipEffect = new Effect(16f, e -> {
            Draw.color(e.color, Color.white, 0.3f);
            Draw.alpha(e.fout() * 0.9f);
            for(int i = 0; i < 6; i++){
                float a = i * 60f + e.fin() * 25f;
                float r = 7f + Interp.pow2Out.apply(e.fin()) * 7f;
                Fill.circle(e.x + Angles.trnsx(a, r), e.y + Angles.trnsy(a, r), 1.35f * e.fout());
            }
            Draw.color();
        }).layer(Layer.effect);
    }

    public static boolean isGearItem(@Nullable Item item){
        return item != null && (MeleeWeaponClass.getByItem(item) != null || MeleeArmor.getByItem(item) != null);
    }

    public static void init(){
        if(eventsHooked) return;
        eventsHooked = true;

        Events.run(Trigger.update, () -> {
            if(!Vars.state.isGame()){
                prevCarries.clear();
                lastTappedBuilding = null;
                return;
            }
            if(Vars.state.isPaused()) return;

            if(!Vars.headless && Core.input.isTouched() && !wasTouched){
                Vec2 downWorld = Core.input.mouseWorld();
                Building b = Vars.world.buildWorld(downWorld.x, downWorld.y);
                if(b != null && Vars.player != null && b.team == Vars.player.team()){
                    lastTappedBuilding = b;
                }
            }

            enforceOneGearCarry();

            if(Vars.headless || Vars.player == null) return;

            boolean nowTouched = Core.input.isTouched();
            if(!nowTouched && wasTouched){
                if(skipNextRelease){
                    skipNextRelease = false;
                    wasTouched = false;
                    return;
                }

                Vec2 worldPos = Core.input.mouseWorld();
                Unit playerUnit = Vars.player.unit();

                if(Time.millis() >= equipBlockUntilMs
                    && playerUnit != null && !playerUnit.dead
                    && playerUnit.stack.amount > 0){
                    MeleeWeaponClass cls = MeleeWeaponClass.getByItem(playerUnit.stack.item);
                    if(cls != null){
                        Unit target = Units.closest(playerUnit.team, worldPos.x, worldPos.y, EQUIP_HITBOX_RADIUS,
                            u -> !u.dead && u.type == Ixen.ixen && Ixen.getWeaponClass(u) == null && u.within(playerUnit, EQUIP_RANGE));
                        if(target != null && Ixen.equipClass(target, cls)){
                            playerUnit.clearItem();
                            PrevCarry pc = prevCarries.get(playerUnit.id);
                            if(pc != null){
                                pc.item = null;
                                pc.amount = 0;
                            }
                            Sounds.unitCreate.at(target.x, target.y, 1.08f, 0.72f);
                            simpleEquipEffect.at(target.x, target.y, cls.themeColor);
                            if(Vars.ui != null && Vars.ui.hudfrag != null){
                                Vars.ui.hudfrag.showToast("Equipped " + cls.displayName + "!");
                            }
                            wasTouched = false;
                            return;
                        }
                    }

                    MeleeArmor armor = MeleeArmor.getByItem(playerUnit.stack.item);
                    if(armor != null){
                        Unit target = Units.closest(playerUnit.team, worldPos.x, worldPos.y, EQUIP_HITBOX_RADIUS,
                            u -> !u.dead && u.type == Ixen.ixen && Ixen.getArmor(u) == null && u.within(playerUnit, EQUIP_RANGE));
                        if(target != null && Ixen.equipArmor(target, armor)){
                            playerUnit.clearItem();
                            PrevCarry pc = prevCarries.get(playerUnit.id);
                            if(pc != null){
                                pc.item = null;
                                pc.amount = 0;
                            }
                            Sounds.unitCreate.at(target.x, target.y, 1.08f, 0.72f);
                            simpleEquipEffect.at(target.x, target.y, armor.themeColor);
                            if(Vars.ui != null && Vars.ui.hudfrag != null){
                                Vars.ui.hudfrag.showToast("Equipped " + armor.displayName + "!");
                            }
                            wasTouched = false;
                            return;
                        }
                    }
                }

                Unit tappedMelee = Units.closest(Vars.player.team(), worldPos.x, worldPos.y, EQUIP_HITBOX_RADIUS,
                    u -> !u.dead && u.type == Ixen.ixen);
                if(tappedMelee != null){
                    long now = Time.millis();
                    if(tappedMelee.id == lastTappedUnitId && now - lastTapMs <= 420L){
                        tapCount++;
                    }else{
                        lastTappedUnitId = tappedMelee.id;
                        tapCount = 1;
                    }
                    lastTapMs = now;

                    if(tapCount == 2){
                        if(now - lastControlWarnMs >= 20000L && Vars.ui != null && Vars.ui.hudfrag != null){
                            lastControlWarnMs = now;
                            Vars.ui.hudfrag.showToast("Cannot control melee units directly: dashes, lunges & combos are too complex for manual control. Use Command Mode!");
                        }
                    }else if(tapCount >= 3){
                        tapCount = 0;
                        lastTappedUnitId = -1;
                        openGearDialog(tappedMelee);
                    }
                }else{
                    tapCount = 0;
                    lastTappedUnitId = -1;
                }
            }
            wasTouched = nowTouched;
        });

        Events.run(Trigger.draw, () -> {
            if(Vars.headless || !Vars.state.isGame() || Vars.player == null) return;
            Unit playerUnit = Vars.player.unit();
            if(playerUnit == null || playerUnit.dead || playerUnit.stack.amount <= 0) return;

            MeleeWeaponClass cls = MeleeWeaponClass.getByItem(playerUnit.stack.item);
            MeleeArmor armor = MeleeArmor.getByItem(playerUnit.stack.item);
            if(cls == null && armor == null) return;

            Color ringCol = cls != null ? cls.themeColor : armor.themeColor;
            Vec2 cursor = Core.input.mouseWorld();
            boolean touching = Core.input.isTouched();
            Unit hovered = touching ? Units.closest(playerUnit.team, cursor.x, cursor.y, EQUIP_HITBOX_RADIUS,
                u -> !u.dead && u.type == Ixen.ixen
                    && (cls != null ? Ixen.getWeaponClass(u) == null : Ixen.getArmor(u) == null)
                    && u.within(playerUnit, EQUIP_RANGE)) : null;

            float oldZ = Draw.z();
            Draw.z(Layer.effect);

            Draw.color(ringCol, Color.white, 0.2f);
            Draw.alpha(0.32f);
            Lines.stroke(1.4f);
            Lines.dashCircle(playerUnit.x, playerUnit.y, EQUIP_RANGE);

            Units.nearby(playerUnit.team, playerUnit.x, playerUnit.y, EQUIP_RANGE, u -> {
                if(u == null || u.dead || u.type != Ixen.ixen) return;
                if(cls != null && Ixen.getWeaponClass(u) != null) return;
                if(armor != null && Ixen.getArmor(u) != null) return;

                boolean isHovered = u == hovered;
                Draw.color(isHovered ? Color.white : ringCol, ringCol, isHovered ? 0.35f : 0.75f);
                Draw.alpha(isHovered ? 0.95f : 0.62f);
                Lines.stroke(isHovered ? 2.4f : 1.5f);
                Lines.circle(u.x, u.y, UNIT_RING_RADIUS);
            });

            Draw.color();
            Draw.z(oldZ);
        });

        Events.on(ResetEvent.class, e -> {
            wasTouched = false;
            skipNextRelease = false;
            equipBlockUntilMs = 0L;
            tapCount = 0;
            lastTappedUnitId = -1;
            lastTapMs = 0L;
            lastTappedBuilding = null;
            prevCarries.clear();
        });
    }

    private static void enforceOneGearCarry(){
        for(Unit u : Groups.unit){
            if(u == null || u.dead) continue;
            PrevCarry pc = prevCarries.get(u.id);
            if(pc == null){
                pc = new PrevCarry();
                prevCarries.put(u.id, pc);
            }

            Item curItem = u.stack.item;
            int curAmt = u.stack.amount;

            if(isGearItem(curItem) && curAmt > 1){
                int excess = curAmt - 1;
                refundExcessToSource(u, curItem, excess);
                u.stack.amount = 1;
                curAmt = 1;
            }else if(isGearItem(pc.item) && pc.amount >= 1 && isGearItem(curItem) && curItem != pc.item){
                refundExcessToSource(u, pc.item, 1);
                u.stack.amount = 1;
                curAmt = 1;
            }

            pc.item = curAmt > 0 ? curItem : null;
            pc.amount = curAmt;
        }
    }

    private static void refundExcessToSource(Unit u, Item item, int excess){
        if(excess <= 0 || item == null) return;
        int remaining = excess;

        Building src = null;
        if(!Vars.headless && Vars.player != null && Vars.player.unit() == u && lastTappedBuilding != null && lastTappedBuilding.isAdded() && u.within(lastTappedBuilding, 240f)){
            src = lastTappedBuilding;
        }else{
            src = findNearestRefundBuilding(u, item);
        }

        if(src instanceof Conveyor.ConveyorBuild cb){
            remaining = refundToConveyorChain(cb, item, remaining, u);
            if(remaining <= 0) return;
        }else if(src != null){
            int acc = src.acceptStack(item, remaining, u);
            if(acc > 0){
                int give = Math.min(remaining, acc);
                src.handleStack(item, give, u);
                remaining -= give;
            }
        }

        if(remaining > 0){
            Building near = findNearestRefundBuilding(u, item);
            if(near instanceof Conveyor.ConveyorBuild cb){
                remaining = refundToConveyorChain(cb, item, remaining, u);
            }else if(near != null && near != src){
                int acc = near.acceptStack(item, remaining, u);
                if(acc > 0){
                    int give = Math.min(remaining, acc);
                    near.handleStack(item, give, u);
                    remaining -= give;
                }
            }
        }

        if(remaining > 0 && !(src instanceof Conveyor.ConveyorBuild)){
            Building core = u.closestCore();
            if(core != null && core != src){
                int acc = core.acceptStack(item, remaining, u);
                if(acc > 0){
                    int give = Math.min(remaining, acc);
                    core.handleStack(item, give, u);
                }
            }
        }
    }

    private static int refundToConveyorChain(Conveyor.ConveyorBuild start, Item item, int remaining, Unit u){
        remaining = putOntoConveyor(start, item, remaining, u);
        if(remaining <= 0) return 0;

        if(start.nextc != null && start.nextc.team == u.team){
            remaining = putOntoConveyor(start.nextc, item, remaining, u);
            if(remaining <= 0) return 0;
        }
        if(start.back() instanceof Conveyor.ConveyorBuild back && back.team == u.team){
            remaining = putOntoConveyor(back, item, remaining, u);
        }
        return remaining;
    }

    private static int putOntoConveyor(Conveyor.ConveyorBuild cb, Item item, int remaining, Unit u){
        if(remaining <= 0 || cb.dead || !cb.isAdded()) return remaining;
        int space = cb.block.itemCapacity - cb.len;
        if(space > 0){
            int give = Math.min(remaining, space);
            cb.handleStack(item, give, u);
            remaining -= give;
        }
        return remaining;
    }

    private static @Nullable Building findNearestRefundBuilding(Unit u, Item item){
        Building best = null;
        float bestDst2 = 240f * 240f;
        Vec2 ref = (!Vars.headless && Vars.player != null && Vars.player.unit() == u)
            ? Core.input.mouseWorld()
            : Tmp.v3.set(u.x, u.y);

        for(Building b : u.team.data().buildings){
            if(b == null || !b.isAdded() || b.dead || !u.within(b, 240f)) continue;

            boolean canTake = false;
            if(b instanceof Conveyor.ConveyorBuild cb){
                canTake = cb.len < cb.block.itemCapacity;
            }else if(b.acceptStack(item, 1, u) > 0){
                canTake = true;
            }

            if(canTake){
                float d2 = Mathf.dst2(ref.x, ref.y, b.x, b.y);
                if(d2 < bestDst2){
                    bestDst2 = d2;
                    best = b;
                }
            }
        }
        return best;
    }

    private static void openGearDialog(Unit tappedUnit){
        Seq<Unit> selected = new Seq<>();
        if(Vars.control != null && Vars.control.input != null && Vars.control.input.selectedUnits != null){
            for(Unit u : Vars.control.input.selectedUnits){
                if(u != null && !u.dead && u.type == Ixen.ixen && u.team == tappedUnit.team){
                    selected.add(u);
                }
            }
        }

        boolean multiMode = selected.size > 1 && selected.contains(tappedUnit);

        BaseDialog dialog = new BaseDialog(multiMode ? "Squad Equipment (" + selected.size + " Units)" : "Ixen Equipment");
        dialog.closeOnBack();
        dialog.addCloseButton();
        dialog.cont.defaults().pad(6f);

        if(multiMode){
            int classCount = 0;
            int armorCount = 0;
            MeleeWeaponClass firstCls = null;
            MeleeArmor firstArmor = null;
            for(Unit u : selected){
                MeleeWeaponClass c = Ixen.getWeaponClass(u);
                if(c != null){
                    classCount++;
                    if(firstCls == null) firstCls = c;
                }
                MeleeArmor a = Ixen.getArmor(u);
                if(a != null){
                    armorCount++;
                    if(firstArmor == null) firstArmor = a;
                }
            }

            dialog.cont.add("[lightgray]Selected Melee Units: [white]" + selected.size).row();

            int finalClassCount = classCount;
            MeleeWeaponClass sampleCls = firstCls;
            dialog.cont.table(Tex.pane, box -> {
                box.margin(8f);
                if(finalClassCount > 0 && sampleCls != null && sampleCls.classItem != null){
                    box.button(new TextureRegionDrawable(sampleCls.classItem.uiIcon), Styles.cleari, 40f, () -> {
                        int removed = 0;
                        for(Unit u : selected){
                            MeleeWeaponClass uc = Ixen.getWeaponClass(u);
                            if(uc != null && Ixen.unequipClass(u) != null){
                                simpleEquipEffect.at(u.x, u.y, uc.themeColor);
                                removed++;
                            }
                        }
                        if(removed > 0){
                            Sounds.unitCreate.at(tappedUnit.x, tappedUnit.y, 0.9f, 0.7f);
                            if(Vars.ui != null && Vars.ui.hudfrag != null){
                                Vars.ui.hudfrag.showToast("Removed Weapon Class from " + removed + " unit(s).");
                            }
                        }
                        equipBlockUntilMs = Time.millis() + 650L;
                        skipNextRelease = true;
                        dialog.hide();
                    }).size(48f);
                    box.add("  Equipped Classes x" + finalClassCount + "\n  [lightgray]Tap icon to remove from all[]").left();
                }else{
                    box.add("[gray]Weapon Class: None equipped").pad(6f);
                }
            }).width(320f).row();

            int finalArmorCount = armorCount;
            MeleeArmor sampleArmor = firstArmor;
            dialog.cont.table(Tex.pane, box -> {
                box.margin(8f);
                if(finalArmorCount > 0 && sampleArmor != null && sampleArmor.armorItem != null){
                    box.button(new TextureRegionDrawable(sampleArmor.armorItem.uiIcon), Styles.cleari, 40f, () -> {
                        int removed = 0;
                        for(Unit u : selected){
                            MeleeArmor ua = Ixen.getArmor(u);
                            if(ua != null && Ixen.unequipArmor(u) != null){
                                simpleEquipEffect.at(u.x, u.y, ua.themeColor);
                                removed++;
                            }
                        }
                        if(removed > 0){
                            Sounds.unitCreate.at(tappedUnit.x, tappedUnit.y, 0.9f, 0.7f);
                            if(Vars.ui != null && Vars.ui.hudfrag != null){
                                Vars.ui.hudfrag.showToast("Removed Armor from " + removed + " unit(s).");
                            }
                        }
                        equipBlockUntilMs = Time.millis() + 650L;
                        skipNextRelease = true;
                        dialog.hide();
                    }).size(48f);
                    box.add("  Equipped Armors x" + finalArmorCount + "\n  [lightgray]Tap icon to remove from all[]").left();
                }else{
                    box.add("[gray]Armor Slot: Empty (None equipped)").pad(6f);
                }
            }).width(320f).row();
        }else{
            MeleeWeaponClass equippedCls = Ixen.getWeaponClass(tappedUnit);
            MeleeArmor equippedArmor = Ixen.getArmor(tappedUnit);

            dialog.cont.table(Tex.pane, box -> {
                box.margin(8f);
                if(equippedCls != null && equippedCls.classItem != null){
                    box.button(new TextureRegionDrawable(equippedCls.classItem.uiIcon), Styles.cleari, 42f, () -> {
                        Unit playerUnit = Vars.player != null ? Vars.player.unit() : null;
                        MeleeWeaponClass removed = Ixen.unequipClass(tappedUnit);
                        if(removed != null && removed.classItem != null){
                            if(playerUnit != null && !playerUnit.dead && playerUnit.stack.amount == 0 && playerUnit.within(tappedUnit, EQUIP_RANGE + 20f)){
                                playerUnit.addItem(removed.classItem, 1);
                                PrevCarry pc = prevCarries.get(playerUnit.id);
                                if(pc != null){
                                    pc.item = removed.classItem;
                                    pc.amount = 1;
                                }
                                if(Vars.ui != null && Vars.ui.hudfrag != null){
                                    Vars.ui.hudfrag.showToast("Picked up " + removed.displayName + "!");
                                }
                            }else{
                                Building core = tappedUnit.closestCore();
                                if(core != null && core.acceptStack(removed.classItem, 1, tappedUnit) > 0){
                                    core.handleStack(removed.classItem, 1, tappedUnit);
                                }
                                if(Vars.ui != null && Vars.ui.hudfrag != null){
                                    Vars.ui.hudfrag.showToast("Unequipped " + removed.displayName + "!");
                                }
                            }
                            simpleEquipEffect.at(tappedUnit.x, tappedUnit.y, removed.themeColor);
                            Sounds.unitCreate.at(tappedUnit.x, tappedUnit.y, 0.92f, 0.72f);
                        }
                        equipBlockUntilMs = Time.millis() + 650L;
                        skipNextRelease = true;
                        dialog.hide();
                    }).size(50f);
                    box.add("  [white]" + equippedCls.displayName + "[]\n  [lightgray]Tap icon to pick up / unequip[]").left();
                }else{
                    box.add("[gray]Weapon Class: Empty[]\n[lightgray]Drag a Class item inside the ring to equip[]").left().pad(4f);
                }
            }).width(330f).row();

            dialog.cont.table(Tex.pane, box -> {
                box.margin(8f);
                if(equippedArmor != null && equippedArmor.armorItem != null){
                    box.button(new TextureRegionDrawable(equippedArmor.armorItem.uiIcon), Styles.cleari, 42f, () -> {
                        Unit playerUnit = Vars.player != null ? Vars.player.unit() : null;
                        MeleeArmor removed = Ixen.unequipArmor(tappedUnit);
                        if(removed != null && removed.armorItem != null){
                            if(playerUnit != null && !playerUnit.dead && playerUnit.stack.amount == 0 && playerUnit.within(tappedUnit, EQUIP_RANGE + 20f)){
                                playerUnit.addItem(removed.armorItem, 1);
                                PrevCarry pc = prevCarries.get(playerUnit.id);
                                if(pc != null){
                                    pc.item = removed.armorItem;
                                    pc.amount = 1;
                                }
                            }else{
                                Building core = tappedUnit.closestCore();
                                if(core != null && core.acceptStack(removed.armorItem, 1, tappedUnit) > 0){
                                    core.handleStack(removed.armorItem, 1, tappedUnit);
                                }
                            }
                            simpleEquipEffect.at(tappedUnit.x, tappedUnit.y, removed.themeColor);
                            Sounds.unitCreate.at(tappedUnit.x, tappedUnit.y, 0.92f, 0.72f);
                        }
                        equipBlockUntilMs = Time.millis() + 650L;
                        skipNextRelease = true;
                        dialog.hide();
                    }).size(50f);
                    box.add("  [white]" + equippedArmor.displayName + "[]\n  [lightgray]Tap icon to pick up / unequip[]").left();
                }else{
                    box.add("[gray]Armor: Empty[]").pad(4f);
                }
            }).width(330f).row();
        }

        dialog.show();
    }

    private static class PrevCarry{
        @Nullable Item item;
        int amount;
    }
           }
