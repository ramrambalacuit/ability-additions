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

    public static TextureRegion spearRegion;
    public static TextureRegion spearOutlineRegion;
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
        spearRegion = findFirstRegion(
            unitName + "-spear", "ability-additions-ixen-spear", "ixen-spear",
            unitName + "-spear-arm", "ability-additions-ixen-spear-arm", "ixen-spear-arm"
        );
        spearOutlineRegion = findFirstRegion(
            unitName + "-spear-outline", "ability-additions-ixen-spear-outline", "ixen-spear-outline",
            unitName + "-spear-arm-outline", "ability-additions-ixen-spear-arm-outline", "ixen-spear-arm-outline"
        );
        outlineLookedUp = false;
    }

    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(spearRegion != null && spearRegion.found()){
            out.add(spearRegion);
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
        if(!outlineLookedUp || spearOutlineRegion == null || !spearOutlineRegion.found()){
            spearOutlineRegion = findFirstRegion(
                type.name + "-spear-outline", "ability-additions-ixen-spear-outline", "ixen-spear-outline",
                type.name + "-spear-arm-outline", "ability-additions-ixen-spear-arm-outline", "ixen-spear-arm-outline"
            );
            outlineLookedUp = true;
        }

        SpearRuntime rt = getRuntime(unit.id);
        float baseRot = unit.rotation - 90f;

        // Spear idle stance (diagonal across body, not pointing forward)
        float offsetX = 0.6f;
        float offsetY = 1.5f + idleSway * 0.2f;
        float spearRot = -gaitWave * Mathf.lerp(3.5f, 6f, sprintBlend) - sprintBlend * 4f + idleSway * 2.4f;

        // Arm idle/walk grip values (left = -1, right = +1)
        float leftFwd = 1.6f + gaitWave * 0.9f;
        float leftSide = 0.4f;
        float leftRot = -18f + gaitWave * 3.5f - idleSway * 1.8f;

        float rightFwd = 0.2f - gaitWave * 0.9f;
        float rightSide = -0.3f;
        float rightRot = 22f - gaitWave * 3.5f + idleSway * 1.8f;

        if(rt.thrustAnim > 0f){
            float p = 1f - rt.thrustAnim;
            if(p < 0.25f){
                float wind = Interp.pow2Out.apply(p / 0.25f);
                spearRot = Mathf.lerp(spearRot, -18f, wind);
                offsetX = Mathf.lerp(0.6f, 0.9f, wind);
                offsetY = Mathf.lerp(1.5f, -0.8f, wind);

                leftFwd = Mathf.lerp(leftFwd, 1.9f, wind);
                leftSide = Mathf.lerp(leftSide, 0.3f, wind);
                leftRot = Mathf.lerp(leftRot, -16f, wind);

                rightFwd = Mathf.lerp(rightFwd, -1.1f, wind);
                rightSide = Mathf.lerp(rightSide, -0.1f, wind);
                rightRot = Mathf.lerp(rightRot, 10f, wind);
            }else if(p < 0.60f){
                float jab = Interp.pow3Out.apply((p - 0.25f) / 0.35f);
                // Spearhead in PNG points up-left (+45 deg): rotate -42 deg clockwise to aim straight forward
                spearRot = Mathf.lerp(-18f, -42f, jab);
                offsetX = Mathf.lerp(0.9f, 1.6f, jab);
                offsetY = Mathf.lerp(-0.8f, 7.2f, jab);

                leftFwd = Mathf.lerp(1.9f, 2.6f, jab);
                leftSide = Mathf.lerp(0.3f, 0.6f, jab);
                leftRot = Mathf.lerp(-16f, -14f, jab);

                rightFwd = Mathf.lerp(-1.1f, 3.8f, jab);
                rightSide = Mathf.lerp(-0.1f, -0.8f, jab);
                rightRot = Mathf.lerp(10f, 16f, jab);
            }else{
                float rec = Interp.pow2In.apply((p - 0.60f) / 0.40f);
                spearRot = Mathf.lerp(-42f, spearRot, rec);
                offsetX = Mathf.lerp(1.6f, 0.6f, rec);
                offsetY = Mathf.lerp(7.2f, 1.5f, rec);

                leftFwd = Mathf.lerp(2.6f, leftFwd, rec);
                leftSide = Mathf.lerp(0.6f, leftSide, rec);
                leftRot = Mathf.lerp(-14f, leftRot, rec);

                rightFwd = Mathf.lerp(3.8f, rightFwd, rec);
                rightSide = Mathf.lerp(-0.8f, rightSide, rec);
                rightRot = Mathf.lerp(16f, rightRot, rec);
            }
        }

        // 1. Draw Spear UNDER the arms
        if(spearRegion != null && spearRegion.found()){
            float drawX = unit.x + Angles.trnsx(baseRot, offsetX, offsetY);
            float drawY = unit.y + Angles.trnsy(baseRot, offsetX, offsetY);
            float sw = spearRegion.width * spearRegion.scl();
            float sh = spearRegion.height * spearRegion.scl();

            if(spearOutlineRegion != null && spearOutlineRegion.found()){
                type.applyOutlineColor(unit);
                Draw.rect(spearOutlineRegion, drawX, drawY,
                    spearOutlineRegion.width * spearOutlineRegion.scl(),
                    spearOutlineRegion.height * spearOutlineRegion.scl(),
                    baseRot + spearRot);
            }

            type.applyColor(unit);
            Draw.rect(spearRegion, drawX, drawY, sw, sh, baseRot + spearRot);
        }

        // 2. Draw Ixen's 60x60 Arms OVER the spear
        if(Ixen.armRegion != null && Ixen.armRegion.found()){
            float aw = Ixen.armRegion.width * Ixen.armRegion.scl();
            float ah = Ixen.armRegion.height * Ixen.armRegion.scl();

            for(int i : Mathf.signs){
                float forwardShift = i < 0 ? leftFwd : rightFwd;
                float sideShift = i < 0 ? leftSide : rightSide;
                float deltaRot = i < 0 ? leftRot : rightRot;

                float px = i * 3.0f;
                float py = -0.5f;
                float cos = Mathf.cosDeg(deltaRot);
                float sin = Mathf.sinDeg(deltaRot);
                float pivOffX = px * (1f - cos) + py * sin;
                float pivOffY = py * (1f - cos) - px * sin;

                float localX = sideShift + pivOffX;
                float localY = forwardShift + pivOffY;
                float armX = unit.x + Angles.trnsx(baseRot, localX, localY);
                float armY = unit.y + Angles.trnsy(baseRot, localX, localY);

                if(Ixen.armOutlineRegion != null && Ixen.armOutlineRegion.found()){
                    type.applyOutlineColor(unit);
                    Draw.rect(Ixen.armOutlineRegion, armX, armY,
                        Ixen.armOutlineRegion.width * Ixen.armOutlineRegion.scl() * i,
                        Ixen.armOutlineRegion.height * Ixen.armOutlineRegion.scl(),
                        baseRot + deltaRot);
                }

                type.applyColor(unit);
                Draw.rect(Ixen.armRegion, armX, armY, aw * i, ah, baseRot + deltaRot);
            }
        }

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