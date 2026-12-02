package abilityadditions.melee.classes;

import abilityadditions.melee.core.*;
import abilityadditions.melee.core.MeleeType.*;
import abilityadditions.melee.items.*;
import abilityadditions.melee.units.*;
import arc.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import mindustry.content.*;
import mindustry.entities.units.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.type.*;
import mindustry.ui.*;

public class SpearClass extends MeleeWeaponClass{

    public static final SpearClass INSTANCE = new SpearClass();

    public static TextureRegion spearArmRegion;
    public static TextureRegion spearArmOutlineRegion;
    private static boolean outlineLookedUp = false;
    private static boolean eventsHooked = false;

    public static MeleeType spearThrustStrike;
    private static final IntMap<SpearRuntime> runtimes = new IntMap<>();

    public SpearClass(){
        super("spear-t1", "Spear Class (T1)", MeleeItems.SPEAR_COLOR);
        healthMultiplier = 1.25f;
        reloadLimit = 28f;
    }

    @Override
    public void load(){
        classItem = MeleeItems.spearClassT1;

        classBuff = new StatusEffect("ixen-spear-class"){{
            healthMultiplier = 1.25f;
            speedMultiplier = 1.0f;
            color = MeleeItems.SPEAR_COLOR;
            show = true;
        }};

        spearThrustStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 42f;
            halfWidth = 6f;
            damage = 64f;
            buildingDamageMultiplier = 1.25f;
            pierceArmor = true;
            maxTargets = 3;
            hitGround = true;
            hitAir = false;
            knockback = 1.6f;
            hitEffect = Fx.hitBulletColor;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = 30f;
            desiredEdgeDist = 11f;
            tooCloseEdgeDist = 7f;
            walkStartEdgeDist = 94f;
            sprintResumeEdgeDist = 108f;
            lungeMinEdgeDist = 36f;
            lungeMaxEdgeDist = 68f;
            lungeBurstSpeed = 4.5f;
            lungeBurstTicks = 7f;
            lungeCooldownDuration = 280f;
            spacingImperfection = 1.5f;
            onLungeStart = u -> Ixen.emitTrailSmoke(u);
        }};
    }

    public void loadRegions(String unitName){
        spearArmRegion = findFirstRegion(unitName + "-spear-arm", "ability-additions-ixen-spear-arm", "ixen-spear-arm");
        spearArmOutlineRegion = findFirstRegion(unitName + "-spear-arm-outline", "ability-additions-ixen-spear-arm-outline", "ixen-spear-arm-outline");
        outlineLookedUp = false;
    }

    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(spearArmRegion != null && spearArmRegion.found()){
            out.add(spearArmRegion);
        }
    }

    @Override
    public void init(){
        if(eventsHooked) return;
        eventsHooked = true;
        Events.on(ResetEvent.class, e -> runtimes.clear());
    }

    @Override
    public void onEquip(Unit unit){
        getRuntime(unit.id).reset();
    }

    @Override
    public void onUnequip(Unit unit){
        runtimes.remove(unit.id);
    }

    @Override
    public void onUpdate(Unit unit){
        SpearRuntime rt = getRuntime(unit.id);
        if(rt.justStruck){
            rt.justStruck = false;
            if(unit.mounts != null && unit.mounts.length > 0){
                unit.mounts[0].reload = 28f;
            }
        }
        if(rt.thrustAnim > 0f){
            rt.thrustAnim = Math.max(0f, rt.thrustAnim - Time.delta / 16f);
        }
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        SpearRuntime rt = runtimes.get(unit.id);
        if(rt == null || rt.thrustAnim <= 0f) return 0f;
        float p = 1f - rt.thrustAnim;
        return p < 0.35f ? -12f * (p / 0.35f) : 14f * Mathf.sin(((p - 0.35f) / 0.65f) * Mathf.PI);
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, MeleeWeapon weapon){
        SpearRuntime rt = getRuntime(unit.id);
        rt.justStruck = true;
        rt.thrustAnim = 1f;

        Color mixCol = Tmp.c1.set(MeleeItems.SPEAR_COLOR).lerp(unit.team.color, 0.35f).cpy();
        spearThrustStrike.accentColor = mixCol;
        spearThrustStrike.execute(unit, unit.x, unit.y, angle);
        Ixen.punchSound.at(unit.x, unit.y, Mathf.random(0.95f, 1.05f), 0.78f);
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(spearArmRegion == null || !spearArmRegion.found()) return;

        if(!outlineLookedUp || spearArmOutlineRegion == null || !spearArmOutlineRegion.found()){
            spearArmOutlineRegion = findFirstRegion(type.name + "-spear-arm-outline", "ability-additions-ixen-spear-arm-outline", "ixen-spear-arm-outline");
            outlineLookedUp = true;
        }

        SpearRuntime rt = getRuntime(unit.id);
        float baseRot = unit.rotation - 90f;

        // 100x100 sprite centered around shaft midpoint; slight forward-right offset aligns both hands to Ixen's torso
        float offsetX = 0.6f;
        float offsetY = 1.5f;
        float spearRot = -gaitWave * Mathf.lerp(3.5f, 6f, sprintBlend) + idleSway * 2.0f;

        if(rt.thrustAnim > 0f){
            float p = 1f - rt.thrustAnim;
            if(p < 0.25f){
                float wind = Interp.pow2Out.apply(p / 0.25f);
                spearRot -= 18f * wind;
                offsetY -= 1.8f * wind;
            }else if(p < 0.60f){
                float jab = Interp.pow3Out.apply((p - 0.25f) / 0.35f);
                // Spearhead in PNG points up-left (+45 deg): rotate -42 deg clockwise to aim straight forward
                spearRot = Mathf.lerp(-18f, -42f, jab);
                offsetX = Mathf.lerp(0.6f, 2.2f, jab);
                offsetY = Mathf.lerp(-0.3f, 5.4f, jab);
            }else{
                float rec = Interp.pow2In.apply((p - 0.60f) / 0.40f);
                spearRot = Mathf.lerp(-42f, 0f, rec);
                offsetX = Mathf.lerp(2.2f, 0.6f, rec);
                offsetY = Mathf.lerp(5.4f, 1.5f, rec);
            }
        }

        float drawX = unit.x + Angles.trnsx(baseRot, offsetX, offsetY);
        float drawY = unit.y + Angles.trnsy(baseRot, offsetX, offsetY);
        float sw = spearArmRegion.width * spearArmRegion.scl();
        float sh = spearArmRegion.height * spearArmRegion.scl();

        if(spearArmOutlineRegion != null && spearArmOutlineRegion.found()){
            type.applyOutlineColor(unit);
            Draw.rect(spearArmOutlineRegion, drawX, drawY,
                spearArmOutlineRegion.width * spearArmOutlineRegion.scl(),
                spearArmOutlineRegion.height * spearArmOutlineRegion.scl(),
                baseRot + spearRot);
        }

        type.applyColor(unit);
        Draw.rect(spearArmRegion, drawX, drawY, sw, sh, baseRot + spearRot);
        Draw.color();
    }

    @Override
    public Bar createBar(Unit unit){
        return new Bar(
            () -> "Spear Class (T1)",
            () -> MeleeItems.SPEAR_COLOR,
            () -> 1f
        );
    }

    private static TextureRegion findFirstRegion(String... names){
        for(String n : names){
            TextureRegion r = Core.atlas.find(n);
            if(r != null && r.found()) return r;
        }
        return Core.atlas.find(names[0]);
    }

    private static SpearRuntime getRuntime(int id){
        SpearRuntime rt = runtimes.get(id);
        if(rt == null){
            rt = new SpearRuntime();
            runtimes.put(id, rt);
        }
        return rt;
    }

    private static class SpearRuntime{
        boolean justStruck = false;
        float thrustAnim = 0f;

        void reset(){
            justStruck = false;
            thrustAnim = 0f;
        }
    }
}
