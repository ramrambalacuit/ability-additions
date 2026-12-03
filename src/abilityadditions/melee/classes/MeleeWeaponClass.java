package abilityadditions.melee.classes;

import abilityadditions.melee.core.*;
import arc.graphics.*;
import arc.struct.*;
import arc.util.*;
import mindustry.entities.units.*;
import mindustry.game.*;
import mindustry.gen.*;
import mindustry.type.*;
import mindustry.ui.*;

public abstract class MeleeWeaponClass{

    private static final Seq<MeleeWeaponClass> all = new Seq<>();

    public final String id;
    public String displayName;
    public Color themeColor;
    public @Nullable Item classItem;
    public @Nullable StatusEffect classBuff;
    public float healthMultiplier = 1f;
    public float reloadLimit = 24f;
    public MeleeCommandAI.Profile aiProfile = new MeleeCommandAI.Profile();

    public MeleeWeaponClass(String id, String displayName, Color themeColor){
        this.id = id;
        this.displayName = displayName;
        this.themeColor = themeColor;
        all.add(this);
    }

    public static Seq<MeleeWeaponClass> all(){
        return all;
    }

    public static @Nullable MeleeWeaponClass getByItem(@Nullable Item item){
        if(item == null) return null;
        for(int i = 0; i < all.size; i++){
            MeleeWeaponClass c = all.get(i);
            if(c.classItem == item) return c;
        }
        return null;
    }

    public void load(){}

    public void init(){}

    public void onEquip(Unit unit){}

    public void onUnequip(Unit unit){}

    public void onUpdate(Unit unit){}

    public boolean pausesMovement(Unit unit){
        return false;
    }

    public boolean isInvisible(Unit unit){
        return false;
    }

    public boolean isTargetable(Unit unit, Team targeter){
        return true;
    }

    public void onDirectHit(Unit unit, @Nullable Bullet bullet){}

    public float bodyTwistDeg(Unit unit, float gaitWave){
        return 0f;
    }

    public void onStrike(Unit unit, WeaponMount mount, float originX, float originY, float angle, MeleeWeapon weapon){}

    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){}

    public void onDrawOverlay(Unit unit){}

    public @Nullable Bar createBar(Unit unit){
        return null;
    }
}
