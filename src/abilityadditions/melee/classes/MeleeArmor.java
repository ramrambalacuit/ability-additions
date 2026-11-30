package abilityadditions.melee.classes;

import arc.graphics.*;
import arc.struct.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.type.*;

public abstract class MeleeArmor{

    private static final Seq<MeleeArmor> all = new Seq<>();

    public final String id;
    public String displayName;
    public Color themeColor;
    public @Nullable Item armorItem;
    public @Nullable StatusEffect armorBuff;
    public float healthMultiplier = 1f;
    public float armorBonus = 0f;

    public MeleeArmor(String id, String displayName, Color themeColor){
        this.id = id;
        this.displayName = displayName;
        this.themeColor = themeColor;
        all.add(this);
    }

    public static Seq<MeleeArmor> all(){
        return all;
    }

    public static @Nullable MeleeArmor getByItem(@Nullable Item item){
        if(item == null) return null;
        for(int i = 0; i < all.size; i++){
            MeleeArmor a = all.get(i);
            if(a.armorItem == item) return a;
        }
        return null;
    }

    public void load(){}

    public void init(){}

    public void onEquip(Unit unit){}

    public void onUnequip(Unit unit){}

    public void onUpdate(Unit unit){}

    public void onDraw(Unit unit, UnitType type){}
}
