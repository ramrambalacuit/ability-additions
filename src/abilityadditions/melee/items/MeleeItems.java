package abilityadditions.melee.items;

import abilityadditions.melee.classes.*;
import abilityadditions.melee.core.*;
import abilityadditions.melee.units.*;
import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.input.*;
import arc.math.*;
import arc.scene.ui.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.type.*;
import mindustry.ui.dialogs.*;

public class MeleeItems{

    public static final Color SWORD_COLOR = Color.valueOf("ff3f00");
    public static final Color SPEAR_COLOR = Color.valueOf("0000ff");
    public static final Color DAGGER_COLOR = Color.valueOf("9d00eb");
    public static final Color HAMMER_COLOR = Color.valueOf("00dc49");

    public static final float EQUIP_RANGE = 145f;

    public static Item swordClassT1;
    public static Item spearClassT1;
    public static Item daggerClassT1;
    public static Item hammerClassT1;

    private static final ObjectMap<Item, MeleeWeaponClass> classMap = new ObjectMap<>();
    private static final ObjectMap<Item, MeleeArmor> armorMap = new ObjectMap<>();
    private static boolean eventsHooked = false;

    private static long lastTapTimeMs = 0L;
    private static int tapStreak = 0;
    private static int lastTapUnitId = -1;
    private static long lastDialogMs = 0L;
    private static boolean touchDownActive = false;

    private static @Nullable Unit tmpBestUnit;
    private static float tmpBestDist2;

    public static void load(){
        swordClassT1 = new Item("sword-class-t1", SWORD_COLOR){{
            localizedName = "Sword Class (T1)";
            description = "Equips an Ixen with a heavy Crimson Broadsword (#FF3F00): high HP, wide cleave, Slash Dash lunge, and 10-hit Air Slash.";
        }};
        spearClassT1 = new Item("spear-class-t1", SPEAR_COLOR){{
            localizedName = "Spear Class (T1)";
            description = "Equips an Ixen with a Cobalt Spear (#0000FF): fast walk, narrow true-damage thrust, 5s sprint momentum ramp, and 12-hit Rapid Thrust.";
        }};
        daggerClassT1 = new Item("dagger-class-t1", DAGGER_COLOR){{
            localizedName = "Dagger Class (T1)";
            description = "Equips an Ixen with Violet Twin Daggers (#9D00EB): 6-hit alternating combo, passive invisibility after 3s out of danger, bullet dodging, and 20-hit Smoke Bomb.";
        }};
        hammerClassT1 = new Item("hammer-class-t1", HAMMER_COLOR){{
            localizedName = "Hammer Class (T1)";
            description = "Equips an Ixen with a heavy Siege Hammer (#00DC49): Pyramid Head ground drag, windup-into-run chase, heavy forehand windup swings, and behind-back overhead Ground Slam.";
        }};
    }

    public static void init(){
        classMap.clear();
        classMap.put(swordClassT1, SwordClass.INSTANCE);
        classMap.put(spearClassT1, SpearClass.INSTANCE);
        classMap.put(daggerClassT1, DaggerClass.INSTANCE);
        classMap.put(hammerClassT1, HammerClass.INSTANCE);

        if(eventsHooked) return;
        eventsHooked = true;

        Events.run(Trigger.update, () -> {
            if(Vars.state == null || !Vars.state.isGame()) return;

            Player player = Vars.player;
            if(player != null && !player.dead() && player.unit() != null){
                Unit coreUnit = player.unit();
                Item held = coreUnit.item();
                if(held != null && coreUnit.stack.amount > 1){
                    int excess = coreUnit.stack.amount - 1;
                    coreUnit.stack.amount = 1;
                    Building core = coreUnit.closestCore();
                    if(core != null && core.items != null){
                        core.items.add(held, excess);
                    }
                }
            }

            if(!Vars.headless && Core.input != null){
                boolean down = Core.input.isTouched() || Core.input.keyDown(KeyCode.mouseLeft);
                if(down && !touchDownActive){
                    touchDownActive = true;
                    handleWorldTap();
                }else if(!down){
                    touchDownActive = false;
                }
            }
        });

        Events.run(Trigger.draw, () -> {
            if(Vars.headless || Vars.state == null || !Vars.state.isGame()) return;
            Player player = Vars.player;
            if(player == null || player.dead() || player.unit() == null) return;

            Unit coreUnit = player.unit();
            Item held = coreUnit.item();
            if(held == null || coreUnit.stack.amount <= 0) return;

            if(classMap.containsKey(held)){
                MeleeWeaponClass cls = classMap.get(held);
                if(cls != null){
                    drawEquipRings(coreUnit, cls.themeColor, true);
                }
            }else if(armorMap.containsKey(held)){
                MeleeArmor armor = armorMap.get(held);
                if(armor != null){
                    drawEquipRings(coreUnit, armor.themeColor, false);
                }
            }
        });
    }

    private static void handleWorldTap(){
        if(Vars.ui == null || Core.scene == null || Core.scene.hasDialog()) return;
        if(Core.scene.hit(Core.input.mouseX(), Core.input.mouseY(), true) != null) return;

        Player player = Vars.player;
        if(player == null) return;

        float wx = Core.input.mouseWorldX();
        float wy = Core.input.mouseWorldY();

        // Tap-to-equip: press an eligible Ixen inside the core unit's equipper range circle
        Unit coreUnit = player.unit();
        if(coreUnit != null && !coreUnit.dead() && coreUnit.stack.amount > 0 && coreUnit.item() != null){
            Item held = coreUnit.item();
            if(classMap.containsKey(held)){
                MeleeWeaponClass cls = classMap.get(held);
                Unit target = findNearestEligibleIxen(player.team(), wx, wy, 20f, true);
                if(cls != null && target != null && target.within(coreUnit, EQUIP_RANGE) && Ixen.equipClass(target, cls)){
                    consumeCoreGear(coreUnit);
                    tapStreak = 0;
                    lastTapUnitId = -1;
                    return;
                }
            }else if(armorMap.containsKey(held)){
                MeleeArmor armor = armorMap.get(held);
                Unit target = findNearestEligibleIxen(player.team(), wx, wy, 20f, false);
                if(armor != null && target != null && target.within(coreUnit, EQUIP_RANGE) && Ixen.equipArmor(target, armor)){
                    consumeCoreGear(coreUnit);
                    tapStreak = 0;
                    lastTapUnitId = -1;
                    return;
                }
            }
        }

        // Triple-tap an already equipped Ixen to open the Unequip dialog
        Unit tapped = findNearestEquippedIxen(player.team(), wx, wy, 20f);
        if(tapped == null){
            tapStreak = 0;
            lastTapUnitId = -1;
            return;
        }

        long now = Time.millis();
        if(tapped.id == lastTapUnitId && (now - lastTapTimeMs) <= 450L){
            tapStreak++;
        }else{
            tapStreak = 1;
            lastTapUnitId = tapped.id;
        }
        lastTapTimeMs = now;

        if(tapStreak >= 3 && (now - lastDialogMs) > 400L){
            tapStreak = 0;
            lastTapUnitId = -1;
            lastDialogMs = now;
            showGearUnequipDialog(player, tapped);
        }
    }

    private static void showGearUnequipDialog(Player player, Unit tapped){
        MeleeWeaponClass cls = Ixen.getWeaponClass(tapped);
        MeleeArmor arm = Ixen.getArmor(tapped);
        if(cls == null && arm == null) return;

        BaseDialog dlg = new BaseDialog("Ixen Gear");
        dlg.cont.add("Unequip gear from this Ixen or your selected squad?").padBottom(12f).row();

        if(cls != null){
            String clsHex = cls.themeColor.toString();
            dlg.cont.button("Unequip [#" + clsHex + "]" + cls.displayName + "[] (This Unit)", () -> {
                unequipClassToCore(player.team(), tapped);
                dlg.hide();
            }).size(290f, 48f).pad(4f).row();
        }
        if(arm != null){
            String armHex = arm.themeColor.toString();
            dlg.cont.button("Unequip [#" + armHex + "]" + arm.displayName + "[] (This Unit)", () -> {
                unequipArmorToCore(player.team(), tapped);
                dlg.hide();
            }).size(290f, 48f).pad(4f).row();
        }

        Seq<Unit> squad = getSelectedOrNearbyIxens(player, tapped);
        if(squad.size > 1){
            if(cls != null){
                dlg.cont.button("Unequip Class (" + squad.size + " Units)", () -> {
                    for(int i = 0; i < squad.size; i++){
                        unequipClassToCore(player.team(), squad.get(i));
                    }
                    dlg.hide();
                }).size(290f, 48f).pad(4f).row();
            }
            if(arm != null){
                dlg.cont.button("Unequip Armor (" + squad.size + " Units)", () -> {
                    for(int i = 0; i < squad.size; i++){
                        unequipArmorToCore(player.team(), squad.get(i));
                    }
                    dlg.hide();
                }).size(290f, 48f).pad(4f).row();
            }
        }

        dlg.addCloseButton();
        dlg.show();
    }

    private static Seq<Unit> getSelectedOrNearbyIxens(Player player, Unit origin){
        Seq<Unit> out = new Seq<>();
        if(Vars.control != null && Vars.control.input != null && Vars.control.input.selectedUnits.size > 0){
            for(int i = 0; i < Vars.control.input.selectedUnits.size; i++){
                Unit u = Vars.control.input.selectedUnits.get(i);
                if(u != null && !u.dead && u.team == player.team() && u.type == Ixen.ixen){
                    out.add(u);
                }
            }
        }
        if(!out.contains(origin)){
            out.clear();
            out.add(origin);
        }
        return out;
    }

    private static void unequipClassToCore(mindustry.game.Team team, Unit u){
        MeleeWeaponClass old = Ixen.unequipClass(u);
        if(old != null){
            Item item = findClassItem(old);
            Building core = team.core();
            if(item != null && core != null && core.items != null){
                core.items.add(item, 1);
            }
        }
    }

    private static void unequipArmorToCore(mindustry.game.Team team, Unit u){
        MeleeArmor old = Ixen.unequipArmor(u);
        if(old != null){
            Item item = findArmorItem(old);
            Building core = team.core();
            if(item != null && core != null && core.items != null){
                core.items.add(item, 1);
            }
        }
    }

    private static @Nullable Item findClassItem(MeleeWeaponClass cls){
        for(ObjectMap.Entry<Item, MeleeWeaponClass> e : classMap.entries()){
            if(e.value == cls) return e.key;
        }
        return null;
    }

    private static @Nullable Item findArmorItem(MeleeArmor arm){
        for(ObjectMap.Entry<Item, MeleeArmor> e : armorMap.entries()){
            if(e.value == arm) return e.key;
        }
        return null;
    }

    private static void drawEquipRings(Unit coreUnit, Color themeCol, boolean forWeaponClass){
        Draw.z(Layer.overlayUI);
        float pulse = 0.72f + 0.28f * Mathf.sin(Time.time * 0.14f);

        // Outline around core unit showing equipper range
        Draw.color(themeCol);
        Draw.alpha(0.45f * pulse);
        Lines.stroke(1.8f);
        Lines.dashCircle(coreUnit.x, coreUnit.y, EQUIP_RANGE);

        Groups.unit.intersect(coreUnit.x - EQUIP_RANGE, coreUnit.y - EQUIP_RANGE, EQUIP_RANGE * 2f, EQUIP_RANGE * 2f, u -> {
            if(u == null || u.dead || u.team != coreUnit.team || u.type != Ixen.ixen) return;
            if(!u.within(coreUnit, EQUIP_RANGE)) return;
            boolean eligible = forWeaponClass ? Ixen.getWeaponClass(u) == null : Ixen.getArmor(u) == null;
            if(!eligible) return;
            Draw.color(themeCol);
            Draw.alpha(0.75f * pulse);
            Lines.stroke(1.4f);
            Lines.circle(u.x, u.y, u.hitSize * 0.85f + 5f);
        });
        Draw.color();
    }

    private static void consumeCoreGear(Unit coreUnit){
        coreUnit.stack.amount--;
        if(coreUnit.stack.amount <= 0){
            coreUnit.clearItem();
        }
    }

    private static @Nullable Unit findNearestEligibleIxen(mindustry.game.Team team, float x, float y, float radius, boolean forWeaponClass){
        tmpBestUnit = null;
        tmpBestDist2 = radius * radius;
        Groups.unit.intersect(x - radius, y - radius, radius * 2f, radius * 2f, u -> {
            if(u == null || u.dead || u.team != team || u.type != Ixen.ixen) return;
            if(forWeaponClass ? Ixen.getWeaponClass(u) != null : Ixen.getArmor(u) != null) return;
            float d2 = Mathf.dst2(x, y, u.x, u.y);
            if(d2 <= tmpBestDist2){
                tmpBestDist2 = d2;
                tmpBestUnit = u;
            }
        });
        return tmpBestUnit;
    }

    private static @Nullable Unit findNearestEquippedIxen(mindustry.game.Team team, float x, float y, float radius){
        tmpBestUnit = null;
        tmpBestDist2 = radius * radius;
        Groups.unit.intersect(x - radius, y - radius, radius * 2f, radius * 2f, u -> {
            if(u == null || u.dead || u.team != team || u.type != Ixen.ixen) return;
            if(Ixen.getWeaponClass(u) == null && Ixen.getArmor(u) == null) return;
            float d2 = Mathf.dst2(x, y, u.x, u.y);
            if(d2 <= tmpBestDist2){
                tmpBestDist2 = d2;
                tmpBestUnit = u;
            }
        });
        return tmpBestUnit;
    }

    public static boolean tryAcceptGearIntoUnit(Unit coreUnit, Item item, int amount){
        if(coreUnit == null || item == null || amount <= 0) return false;
        boolean isGear = classMap.containsKey(item) || armorMap.containsKey(item);
        if(!isGear) return false;

        if(coreUnit.stack.amount > 0){
            if(coreUnit.stack.item == item){
                Building core = coreUnit.closestCore();
                if(core != null && core.items != null){
                    core.items.add(item, amount);
                }
                return true;
            }
            return false;
        }

        coreUnit.addItem(item, 1);
        if(amount > 1){
            Building core = coreUnit.closestCore();
            if(core != null && core.items != null){
                core.items.add(item, amount - 1);
            }
        }
        return true;
    }
    }
