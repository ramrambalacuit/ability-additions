package abilityadditions.melee;

import abilityadditions.melee.classes.*;
import abilityadditions.melee.items.*;
import abilityadditions.melee.units.*;

public class MeleeContent{

    public static void load(){
        MeleeItems.load();

        SwordClass.INSTANCE.load();
        SpearClass.INSTANCE.load();
        DaggerClass.INSTANCE.load();
        HammerClass.INSTANCE.load();

        Ixen.load();
    }

    public static void init(){
        SwordClass.INSTANCE.init();
        SpearClass.INSTANCE.init();
        DaggerClass.INSTANCE.init();
        HammerClass.INSTANCE.init();

        Ixen.init();
        MeleeItems.init();
    }
}
