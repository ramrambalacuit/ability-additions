package abilityadditions.melee.items;

import abilityadditions.melee.units.*;
import arc.*;
import arc.graphics.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.type.*;

public class MeleeItems{

    public static final Color SWORD_COLOR = Color.valueOf("ff3f00");

    public static Item swordClassT1;

    private static boolean eventsHooked = false;
    private static boolean wasTouched = false;
    private static long lastDoubleTapMs = 0L;
    private static int lastTappedUnitId = -1;

    public static void load(){
        swordClassT1 = new Item("sword-class-t1", SWORD_COLOR){{
            localizedName = "Sword Class (T1)";
            description = "Tier 1 Sword equipment class. Core units can carry only 1 Class item at a time. Drag or tap onto a nearby Ixen to equip it.";
            cost = 1.5f;
            shownPlanets.add(Planets.serpulo);
        }};
    }

    public static boolean isClassItem(@Nullable Item item){
        return item != null && item == swordClassT1;
    }

    public static void init(){
        if(eventsHooked) return;
        eventsHooked = true;

        Events.run(Trigger.update, () -> {
            if(!Vars.state.isGame() || Vars.state.isPaused()) return;

            for(Unit u : Groups.unit){
                if(u != null && !u.dead && isClassItem(u.stack.item) && u.stack.amount > 1){
                    u.stack.amount = 1;
                }
            }

            if(Vars.headless || Vars.player == null) return;

            boolean nowTouched = Core.input.isTouched();
            if(!nowTouched && wasTouched){
                Vec2 worldPos = Core.input.mouseWorld();
                Unit playerUnit = Vars.player.unit();

                if(playerUnit != null && !playerUnit.dead && isClassItem(playerUnit.stack.item) && playerUnit.stack.amount > 0){
                    Unit target = Units.closest(playerUnit.team, worldPos.x, worldPos.y, 26f,
                        u -> !u.dead && u.type == Ixen.ixen && !Ixen.hasClass(u) && u.within(playerUnit, 130f));
                    if(target != null){
                        if(playerUnit.stack.item == swordClassT1 && Ixen.equipSword(target)){
                            playerUnit.clearItem();
                            Sounds.unitCreate.at(target.x, target.y, 1.05f, 0.85f);
                            Fx.healWave.at(target.x, target.y, SWORD_COLOR);
                            if(Vars.ui != null && Vars.ui.hudfrag != null){
                                Vars.ui.hudfrag.showToast("Equipped Sword Class (T1)!");
                            }
                        }
                    }
                }else{
                    Unit tappedMelee = Units.closest(Vars.player.team(), worldPos.x, worldPos.y, 18f,
                        u -> !u.dead && u.type == Ixen.ixen);
                    if(tappedMelee != null){
                        long now = Time.millis();
                        if(tappedMelee.id == lastTappedUnitId && now - lastDoubleTapMs <= 380L){
                            lastTappedUnitId = -1;
                            if(Vars.ui != null && Vars.ui.hudfrag != null){
                                Vars.ui.hudfrag.showToast("Cannot control melee units directly: dashes, lunges & combos are too complex for manual control. Use Command Mode!");
                            }
                        }else{
                            lastTappedUnitId = tappedMelee.id;
                            lastDoubleTapMs = now;
                        }
                    }
                }
            }
            wasTouched = nowTouched;
        });

        Events.on(ResetEvent.class, e -> {
            wasTouched = false;
            lastTappedUnitId = -1;
            lastDoubleTapMs = 0L;
        });
    }
                                  }
