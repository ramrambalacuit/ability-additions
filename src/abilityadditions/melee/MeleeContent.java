package abilityadditions.melee;

import abilityadditions.melee.classes.*;
import abilityadditions.melee.items.*;
import abilityadditions.melee.units.*;

public class MeleeContent{

    public static void load(){
        MeleeItems.load();

        SwordClass.INSTANCE.register();
        SpearClass.INSTANCE.register();
        DaggerClass.INSTANCE.register();
        HammerClass.INSTANCE.register();

        Ixen.load();
    }

    public static void init(){
        Ixen.init();
        MeleeItems.init();
    }
}
