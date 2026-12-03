package abilityadditions.melee.classes;

import abilityadditions.melee.core.*;
import abilityadditions.melee.core.MeleeType.*;
import abilityadditions.melee.items.*;
import abilityadditions.melee.units.*;
import arc.*;
import arc.audio.*;
import arc.files.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.units.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.ui.*;

public class SpearClass extends MeleeWeaponClass{

    public static final SpearClass INSTANCE = new SpearClass();

    private static final float SPEAR_M1_RELOAD = 14f;
    private static final float RUN_CHARGE_TICKS = 300f;
    private static final float STOP_RESET_TICKS = 180f;
    private static final int SPEED_TIER_COUNT = 10;

    private static final int RAPID_HITS_REQUIRED = 12;
    private static final float RAPID_BARRAGE_TICKS = 102f;
    private static final int RAPID_POKE_COUNT = 35;
    private static final float RAPID_POKE_INTERVAL = RAPID_BARRAGE_TICKS / RAPID_POKE_COUNT;

    private static final int TRAIL_POINTS = 14;

    public static final StatusEffect[] spearSpeedTiers = new StatusEffect[SPEED_TIER_COUNT];
    public static StatusEffect spearStun;
    public static StatusEffect spearBarrageSelfSlow;
    public static StatusEffect spearBarrageTargetSlow;

    public static Effect spearNeedleEffect;
    public static Effect spearWindFrontEffect;
    public static Effect spearEmpoweredBurstEffect;

    public static TextureRegion spearRegion;
    public static TextureRegion spearOutlineRegion;
    private static boolean outlineLookedUp = false;

    public static Sound thrustSound = Sounds.none;
    public static Sound rapidThrustSound = Sounds.none;
    private static boolean soundsLoaded = false;
    private static boolean eventsHooked = false;

    public static MeleeType spearThrustStrike;
    public static MeleeType spearLungeStrike;
    public static MeleeType spearEmpoweredLungeStrike;
    public static MeleeType spearRapidPokeStrike;

    private static final IntMap<SpearRuntime> runtimes = new IntMap<>();

    public SpearClass(){
        super("spear-t1", "Spear Class (T1)", MeleeItems.SPEAR_COLOR);
        healthMultiplier = 1.25f;
        reloadLimit = SPEAR_M1_RELOAD;
    }

    @Override
    public void load(){
        classItem = MeleeItems.spearClassT1;

        classBuff = new StatusEffect("ixen-spear-class"){{
            healthMultiplier = 1.25f;
            speedMultiplier = 1.12f;
            color = MeleeItems.SPEAR_COLOR;
            show = true;
        }};

        for(int i = 0; i < SPEED_TIER_COUNT; i++){
            final float mult = 1.025f + (0.225f * (i + 1) / SPEED_TIER_COUNT);
            spearSpeedTiers[i] = new StatusEffect("ixen-spear-momentum-" + i){{
                speedMultiplier = mult;
                show = false;
            }};
        }

        spearStun = new StatusEffect("ixen-spear-stun"){{
            disarm = true;
            speedMultiplier = 0.04f;
            reloadMultiplier = 0.04f;
            color = MeleeItems.SPEAR_COLOR;
            show = true;
        }};

        spearBarrageSelfSlow = new StatusEffect("ixen-spear-barrage-self"){{
            speedMultiplier = 0.72f;
            show = false;
        }};

        spearBarrageTargetSlow = new StatusEffect("ixen-spear-barrage-slow"){{
            speedMultiplier = 0.45f;
            show = false;
        }};

        spearNeedleEffect = new Effect(11f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float len = 13f + prog * 24f;
            float ox = e.x + Angles.trnsx(e.rotation, 8f + prog * 12f);
            float oy = e.y + Angles.trnsy(e.rotation, 8f + prog * 12f);

            Draw.color(e.color, MeleeItems.SPEAR_COLOR, 0.45f);
            Draw.alpha(alpha * 0.75f);
            Drawf.tri(ox, oy, 3.2f * alpha, len, e.rotation);
            Draw.color(Color.white, e.color, 0.30f);
            Draw.alpha(alpha * 0.90f);
            Drawf.tri(ox, oy, 1.5f * alpha, len * 0.76f, e.rotation);
            Draw.color();
        }).layer(Layer.effect + 0.03f);

        spearWindFrontEffect = new Effect(11f, e -> {
            float intensity = e.data instanceof Float f ? Mathf.clamp(f) : 0.5f;
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout() * (0.22f + intensity * 0.52f);
            float travel = prog * (4f + intensity * 7f);

            float cx = e.x - Angles.trnsx(e.rotation, travel);
            float cy = e.y - Angles.trnsy(e.rotation, travel);

            Draw.color(Color.white, MeleeItems.SPEAR_COLOR, 0.42f);
            Draw.alpha(alpha);
            Lines.stroke((0.8f + intensity * 1.5f) * e.fout());
            float span = 0.24f + intensity * 0.14f;
            float rad = 6.5f + intensity * 3.5f + prog * 2.5f;
            Lines.arc(cx, cy, rad, span, e.rotation - span * 180f);

            if(intensity > 0.45f){
                Draw.alpha(alpha * 0.75f);
                Lines.stroke((0.6f + intensity * 0.9f) * e.fout());
                float side = (e.id % 2 == 0 ? 1f : -1f) * (3.2f + intensity * 2.0f);
                float sx = cx + Angles.trnsx(e.rotation + 90f, side);
                float sy = cy + Angles.trnsy(e.rotation + 90f, side);
                float streakLen = 5f + intensity * 8f;
                Lines.lineAngle(sx, sy, e.rotation + 180f, streakLen * (0.5f + prog * 0.5f));
            }
            Draw.color();
        }).layer(Layer.effect + 0.01f);

        spearEmpoweredBurstEffect = new Effect(20f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Draw.color(MeleeItems.SPEAR_COLOR, Color.white, 0.4f);
            Draw.alpha(alpha * 0.85f);
            Lines.stroke(2.6f * alpha);
            Lines.circle(e.x, e.y, 8f + prog * 17f);
            Drawf.tri(e.x, e.y, 5.2f * alpha, 26f * (0.6f + prog * 0.5f), e.rotation);
            Draw.color();
        }).layer(Layer.effect + 0.05f);

        spearThrustStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 42f;
            halfWidth = 4.5f;
            damage = 24f;
            buildingDamageMultiplier = 1.15f;
            pierceArmor = true;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 1.0f;
            hitEffect = Fx.hitBulletColor;
        }};

        spearLungeStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 48f;
            halfWidth = 5.5f;
            damage = 46f;
            buildingDamageMultiplier = 1.25f;
            pierceArmor = true;
            maxTargets = 3;
            hitGround = true;
            hitAir = false;
            knockback = 2.5f;
            hitEffect = Fx.hitBulletColor;
        }};

        spearEmpoweredLungeStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 52f;
            halfWidth = 6.5f;
            damage = 78f;
            buildingDamageMultiplier = 1.45f;
            pierceArmor = true;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 4.5f;
            shake = 1.8f;
            hitStatus = spearStun;
            hitStatusDuration = 90f;
            hitEffect = Fx.flakExplosion;
        }};

        spearRapidPokeStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 46f;
            halfWidth = 5.0f;
            damage = 4.0f;
            buildingDamageMultiplier = 1.05f;
            pierceArmor = true;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 0.18f;
            hitStatus = spearBarrageTargetSlow;
            hitStatusDuration = 22f;
            hitEffect = Fx.hitBulletColor;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = 30f;
            desiredEdgeDist = 11f;
            tooCloseEdgeDist = 7f;
            walkStartEdgeDist = 94f;
            sprintResumeEdgeDist = 108f;
            lungeMinEdgeDist = 28f;
            lungeMaxEdgeDist = 80f;
            lungeBurstSpeed = 4.8f;
            lungeBurstTicks = 8f;
            lungeCooldownDuration = 360f;
            spacingImperfection = 1.5f;
            onLungeStart = u -> {
                Ixen.emitTrailSmoke(u);
                SpearRuntime rt = getRuntime(u.id);
                rt.thrustAnim = 1f;
            };
            onLungeStrike = (u, ang) -> {
                SpearRuntime rt = getRuntime(u.id);
                Color mixCol = getMixColor(u);
                float chargeFrac = Mathf.clamp(rt.runCharge / RUN_CHARGE_TICKS);
                boolean fullStun = rt.runCharge >= RUN_CHARGE_TICKS;

                int hits;
                if(fullStun){
                    spearEmpoweredLungeStrike.accentColor = mixCol;
                    hits = spearEmpoweredLungeStrike.execute(u, u.x, u.y, ang);
                }else{
                    spearLungeStrike.damage = Mathf.lerp(46f, 78f, chargeFrac);
                    spearLungeStrike.accentColor = mixCol;
                    hits = spearLungeStrike.execute(u, u.x, u.y, ang);
                }

                if(fullStun && hits > 0){
                    spearEmpoweredBurstEffect.at(u.x + Angles.trnsx(ang, 18f), u.y + Angles.trnsy(ang, 18f), ang, mixCol);
                    playSound(getThrustSound(), u.x, u.y, 0.82f, 0.96f);
                }else{
                    spearNeedleEffect.at(u.x, u.y, ang, mixCol);
                    playSound(getThrustSound(), u.x, u.y, Mathf.random(0.95f, 1.05f), 0.85f);
                }

                if(hits > 0){
                    clearMomentum(u, rt);
                    rt.hits = Math.min(RAPID_HITS_REQUIRED, rt.hits + 1);
                }
            };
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
        resolveSounds();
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
        clearSpeedTiers(unit);
        if(unit.hasEffect(spearBarrageSelfSlow)){
            unit.unapply(spearBarrageSelfSlow);
        }
        runtimes.remove(unit.id);
    }

    @Override
    public boolean pausesMovement(Unit unit){
        return false;
    }

    @Override
    public void onUpdate(Unit unit){
        SpearRuntime rt = getRuntime(unit.id);
        Color mixCol = getMixColor(unit);

        if(rt.justStruck){
            rt.justStruck = false;
            if(unit.mounts != null && unit.mounts.length > 0){
                unit.mounts[0].reload = SPEAR_M1_RELOAD;
            }
        }

        if(!rt.posInit){
            rt.posInit = true;
            rt.prevX = unit.x;
            rt.prevY = unit.y;
        }
        float stepDist = Mathf.dst(unit.x, unit.y, rt.prevX, rt.prevY);
        rt.prevX = unit.x;
        rt.prevY = unit.y;

        float velLen = unit.vel.len();
        float speedRatio = Mathf.clamp(Math.max(stepDist, velLen) / Math.max(0.05f, unit.type.speed));
        boolean moving = stepDist > 0.04f || velLen > unit.type.speed * 0.45f;
        rt.runBlend = Mathf.lerpDelta(rt.runBlend, moving ? Mathf.clamp(speedRatio, 0.45f, 1f) : 0f, moving ? 0.16f : 0.14f);

        if(rt.thrustAnim > 0f){
            rt.thrustAnim = Math.max(0f, rt.thrustAnim - Time.delta / 14f);
        }

        // 5-second movement buildup; stops wipe all buildup instantly after 3s
        boolean stunned = unit.hasEffect(Ixen.kickStun) || unit.hasEffect(spearStun);
        if(moving && !rt.barraging && !stunned){
            rt.runStopTimer = 0f;
            rt.runCharge = Math.min(RUN_CHARGE_TICKS, rt.runCharge + Time.delta);
        }else if(rt.runCharge > 0f){
            rt.runStopTimer += Time.delta;
            if(rt.runStopTimer >= STOP_RESET_TICKS){
                clearMomentum(unit, rt);
            }
        }

        float chargeFrac = Mathf.clamp(rt.runCharge / RUN_CHARGE_TICKS);
        applySpeedTier(unit, chargeFrac);

        // Update trailing bullet-style wind ribbon & front wind strokes
        if(!Vars.headless){
            if(chargeFrac > 0.04f && moving){
                rt.trailTimer -= Time.delta;
                if(rt.trailTimer <= 0f){
                    rt.trailTimer = 2f;
                    float tx = unit.x - Angles.trnsx(unit.rotation, 4.2f);
                    float ty = unit.y - Angles.trnsy(unit.rotation, 4.2f);
                    rt.pushTrail(tx, ty);
                }

                if(Mathf.chanceDelta(0.10f + chargeFrac * 0.55f)){
                    float fx = unit.x + Angles.trnsx(unit.rotation, 7f) + Mathf.range(2.2f);
                    float fy = unit.y + Angles.trnsy(unit.rotation, 7f) + Mathf.range(2.2f);
                    spearWindFrontEffect.at(fx, fy, unit.rotation, chargeFrac);
                }
            }else if(rt.trailCount > 0 && (!moving || chargeFrac <= 0.04f)){
                rt.trailTimer -= Time.delta;
                if(rt.trailTimer <= 0f){
                    rt.trailTimer = 2.5f;
                    rt.trailCount = Math.max(0, rt.trailCount - 1);
                }
            }
        }

        // 1.7s Rapid Thrust Barrage (35 pokes, smooth accel/decel animation)
        if(rt.barraging){
            unit.apply(spearBarrageSelfSlow, 8f);
            rt.barrageTimer -= Time.delta;
            rt.barrageTickAccum -= Time.delta;

            float bProg = 1f - Mathf.clamp(rt.barrageTimer / RAPID_BARRAGE_TICKS);
            float ramp = getBarrageRamp(bProg);
            rt.barragePhase += Time.delta * Mathf.lerp(0.45f, 2.35f, ramp);

            if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null && ai.attackTarget.isAdded() && !(ai.attackTarget instanceof Healthc h && h.dead())){
                rt.barrageAngle = unit.angleTo(ai.attackTarget);
                unit.lookAt(rt.barrageAngle);
            }else{
                rt.barrageAngle = unit.rotation;
            }

            while(rt.barrageTickAccum <= 0f && rt.barragePokes < RAPID_POKE_COUNT){
                rt.barrageTickAccum += RAPID_POKE_INTERVAL;
                rt.barragePokes++;

                float pokeAngle = rt.barrageAngle + Mathf.range(13f);
                spearRapidPokeStrike.accentColor = mixCol;
                int hits = spearRapidPokeStrike.execute(unit, unit.x, unit.y, pokeAngle);
                spearNeedleEffect.at(unit.x, unit.y, pokeAngle, mixCol);

                if(hits > 0 && rt.runCharge > 0f){
                    clearMomentum(unit, rt);
                }

                if(rapidThrustSound == Sounds.none){
                    playSound(getThrustSound(), unit.x, unit.y, Mathf.lerp(0.95f, 1.38f, ramp) + Mathf.range(0.06f), 0.48f);
                }
            }

            if(rt.barrageTimer <= 0f){
                rt.barraging = false;
                rt.barrageTimer = 0f;
                if(unit.hasEffect(spearBarrageSelfSlow)){
                    unit.unapply(spearBarrageSelfSlow);
                }
            }
        }else if(unit.hasEffect(spearBarrageSelfSlow)){
            unit.unapply(spearBarrageSelfSlow);
        }
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        SpearRuntime rt = runtimes.get(unit.id);
        if(rt == null) return 0f;
        if(rt.barraging){
            float bProg = 1f - Mathf.clamp(rt.barrageTimer / RAPID_BARRAGE_TICKS);
            float ramp = getBarrageRamp(bProg);
            return Mathf.sin(rt.barragePhase * 0.72f) * (9f * ramp);
        }
        if(rt.thrustAnim > 0f){
            float p = 1f - rt.thrustAnim;
            return p < 0.28f ? -11f * (p / 0.28f) : 13f * Mathf.sin(((p - 0.28f) / 0.72f) * Mathf.PI);
        }
        return 0f;
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, MeleeWeapon weapon){
        SpearRuntime rt = getRuntime(unit.id);
        if(rt.barraging) return;

        if(rt.hits >= RAPID_HITS_REQUIRED){
            rt.hits = 0;
            rt.barraging = true;
            rt.barrageTimer = RAPID_BARRAGE_TICKS;
            rt.barrageTickAccum = 0f;
            rt.barragePokes = 0;
            rt.barragePhase = 0f;
            rt.barrageAngle = angle;
            playSound(rapidThrustSound != Sounds.none ? rapidThrustSound : getThrustSound(), unit.x, unit.y, 1.0f, 0.90f);
            return;
        }

        rt.justStruck = true;
        rt.thrustAnim = 1f;

        Color mixCol = getMixColor(unit);
        spearThrustStrike.accentColor = mixCol;
        int hits = spearThrustStrike.execute(unit, unit.x, unit.y, angle);
        spearNeedleEffect.at(unit.x, unit.y, angle, mixCol);
        playSound(getThrustSound(), unit.x, unit.y, Mathf.random(0.95f, 1.08f), 0.78f);

        if(hits > 0){
            clearMomentum(unit, rt);
            rt.hits = Math.min(RAPID_HITS_REQUIRED, rt.hits + 1);
        }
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

        // 0 = horizontal chest carry (+45 deg pointing left), 1 = running pointing stance (-34 deg forward)
        float runFactor = Math.max(rt.runBlend, sprintBlend);

        float idleSpearRot = 45f + idleSway * 2.5f;
        float idleOffX = 0.0f;
        float idleOffY = 3.2f + idleSway * 0.25f;
        float idleFrontGrip = 2.2f;
        float idleRearGrip = -2.2f;

        float runSpearRot = -34f - gaitWave * Mathf.lerp(2.5f, 4.5f, sprintBlend) - sprintBlend * 4f;
        float runOffX = 1.4f;
        float runOffY = 2.6f + gaitWave * 0.45f;
        float runFrontGrip = 1.8f;
        float runRearGrip = -2.8f;

        float spearRot = Mathf.lerp(idleSpearRot, runSpearRot, runFactor);
        float offsetX = Mathf.lerp(idleOffX, runOffX, runFactor);
        float offsetY = Mathf.lerp(idleOffY, runOffY, runFactor);
        float frontGrip = Mathf.lerp(idleFrontGrip, runFrontGrip, runFactor);
        float rearGrip = Mathf.lerp(idleRearGrip, runRearGrip, runFactor);

        float barrageRamp = 0f;
        if(rt.barraging){
            float bProg = 1f - Mathf.clamp(rt.barrageTimer / RAPID_BARRAGE_TICKS);
            barrageRamp = getBarrageRamp(bProg);

            float piston = Mathf.sin(rt.barragePhase) * 0.5f + 0.5f;
            float spread = Mathf.sin(rt.barragePhase * 0.58f) * (11f * barrageRamp);
            spearRot = Mathf.lerp(spearRot, -43f + spread, Math.max(0.45f, barrageRamp));
            offsetX = 1.4f + Mathf.sin(rt.barragePhase * 0.58f) * (0.7f * barrageRamp);
            offsetY = Mathf.lerp(1.6f, 1.6f + 5.6f * barrageRamp, piston);
            frontGrip = Mathf.lerp(1.7f, -2.6f, piston * barrageRamp);
            rearGrip = Mathf.lerp(-2.8f, -4.0f, piston * barrageRamp);
        }else if(rt.thrustAnim > 0f){
            float p = 1f - rt.thrustAnim;
            if(p < 0.24f){
                float wind = Interp.pow2Out.apply(p / 0.24f);
                spearRot = Mathf.lerp(spearRot, -28f, wind);
                offsetX = Mathf.lerp(offsetX, 1.3f, wind);
                offsetY = Mathf.lerp(offsetY, -0.4f, wind);
                frontGrip = Mathf.lerp(frontGrip, 2.0f, wind);
                rearGrip = Mathf.lerp(rearGrip, -2.5f, wind);
            }else if(p < 0.58f){
                float jab = Interp.pow3Out.apply((p - 0.24f) / 0.34f);
                spearRot = Mathf.lerp(-28f, -44f, jab);
                offsetX = Mathf.lerp(1.3f, 1.5f, jab);
                offsetY = Mathf.lerp(-0.4f, 7.6f, jab);
                frontGrip = Mathf.lerp(2.0f, -2.8f, jab);
                rearGrip = Mathf.lerp(-2.5f, -4.2f, jab);
            }else{
                float rec = Interp.pow2In.apply((p - 0.58f) / 0.42f);
                spearRot = Mathf.lerp(-44f, spearRot, rec);
                offsetX = Mathf.lerp(1.5f, offsetX, rec);
                offsetY = Mathf.lerp(7.6f, offsetY, rec);
                frontGrip = Mathf.lerp(-2.8f, frontGrip, rec);
                rearGrip = Mathf.lerp(-4.2f, rearGrip, rec);
            }
        }

        // 1. Draw Spear (and ramping Silver Chariot phantom fan) UNDER the arms
        if(spearRegion != null && spearRegion.found()){
            float sw = spearRegion.width * spearRegion.scl();
            float sh = spearRegion.height * spearRegion.scl();

            if(rt.barraging && barrageRamp > 0.12f){
                for(int e = 0; e < 4; e++){
                    float angOff = (e - 1.5f) * 8.5f * barrageRamp + Mathf.sin(rt.barragePhase * 0.72f + e * 1.7f) * 3.5f * barrageRamp;
                    float echoPiston = Mathf.sin(rt.barragePhase * 1.08f + e * 1.55f) * 0.5f + 0.5f;
                    float exOff = offsetX + Mathf.sin(angOff * Mathf.degRad) * 1.4f;
                    float eyOff = Mathf.lerp(2.5f, 2.5f + 6.5f * barrageRamp, echoPiston);
                    float ex = unit.x + Angles.trnsx(baseRot, exOff, eyOff);
                    float ey = unit.y + Angles.trnsy(baseRot, exOff, eyOff);

                    Draw.color(MeleeItems.SPEAR_COLOR, Color.white, 0.45f);
                    Draw.alpha(0.32f * barrageRamp);
                    Draw.rect(spearRegion, ex, ey, sw, sh, baseRot - 43f + angOff);
                }
            }

            float drawX = unit.x + Angles.trnsx(baseRot, offsetX, offsetY);
            float drawY = unit.y + Angles.trnsy(baseRot, offsetX, offsetY);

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

        // 2. Draw Ixen's 60x60 Arms OVER the spear, locked onto front & rear shaft grips
        if(Ixen.armRegion != null && Ixen.armRegion.found()){
            float shaftAng = 135f + spearRot;
            float sx = Mathf.cosDeg(shaftAng);
            float sy = Mathf.sinDeg(shaftAng);

            float gxL = offsetX + sx * frontGrip;
            float gyL = offsetY + sy * frontGrip;
            float gxR = offsetX + sx * rearGrip;
            float gyR = offsetY + sy * rearGrip;

            drawGrippedArm(unit, type, baseRot, -1, gxL, gyL);
            drawGrippedArm(unit, type, baseRot, 1, gxR, gyR);
        }

        Draw.color();
    }

    @Override
    public void onDrawOverlay(Unit unit){
        SpearRuntime rt = runtimes.get(unit.id);
        if(rt == null || rt.trailCount < 2) return;

        float chargeFrac = Mathf.clamp(rt.runCharge / RUN_CHARGE_TICKS);
        float maxWidth = 0.6f + chargeFrac * 2.1f;
        float baseAlpha = 0.14f + chargeFrac * 0.56f;
        if(baseAlpha <= 0.02f) return;

        float prevZ = Draw.z();
        Draw.z(Layer.effect - 0.02f);
        Draw.color(MeleeItems.SPEAR_COLOR, Color.white, 0.35f);

        int count = rt.trailCount;
        for(int i = 0; i < count - 1; i++){
            float f0 = (float)i / (count - 1);
            float f1 = (float)(i + 1) / (count - 1);

            float x0 = rt.getTrailX(i);
            float y0 = rt.getTrailY(i);
            float x1 = rt.getTrailX(i + 1);
            float y1 = rt.getTrailY(i + 1);

            float ang = Angles.angle(x0, y0, x1, y1);
            float nx = -Mathf.sinDeg(ang);
            float ny = Mathf.cosDeg(ang);

            float w0 = maxWidth * f0 * 0.5f;
            float w1 = maxWidth * f1 * 0.5f;

            Draw.alpha(baseAlpha * ((f0 + f1) * 0.5f));
            Fill.quad(
                x0 - nx * w0, y0 - ny * w0,
                x0 + nx * w0, y0 + ny * w0,
                x1 + nx * w1, y1 + ny * w1,
                x1 - nx * w1, y1 - ny * w1
            );
        }

        Draw.color();
        Draw.z(prevZ);
    }

    private static float getBarrageRamp(float prog){
        if(prog < 0.24f) return Interp.pow2Out.apply(prog / 0.24f);
        if(prog > 0.76f) return Interp.pow2In.apply((1f - prog) / 0.24f);
        return 1f;
    }

    private static void applySpeedTier(Unit unit, float chargeFrac){
        int targetTier = chargeFrac < 0.08f ? -1 : Math.min(SPEED_TIER_COUNT - 1, (int)(chargeFrac * SPEED_TIER_COUNT));
        for(int i = 0; i < SPEED_TIER_COUNT; i++){
            StatusEffect eff = spearSpeedTiers[i];
            if(eff == null) continue;
            if(i == targetTier){
                unit.apply(eff, 10f);
            }else if(unit.hasEffect(eff)){
                unit.unapply(eff);
            }
        }
    }

    private static void clearSpeedTiers(Unit unit){
        for(int i = 0; i < SPEED_TIER_COUNT; i++){
            StatusEffect eff = spearSpeedTiers[i];
            if(eff != null && unit.hasEffect(eff)){
                unit.unapply(eff);
            }
        }
    }

    private static void clearMomentum(Unit unit, SpearRuntime rt){
        rt.runCharge = 0f;
        rt.runStopTimer = 0f;
        rt.trailCount = 0;
        clearSpeedTiers(unit);
    }

    private static void drawGrippedArm(Unit unit, UnitType type, float baseRot, int sideSign, float gripX, float gripY){
        float px = sideSign * 3.0f;
        float py = -0.5f;

        float targetAng = Angles.angle(px, py, gripX, gripY);
        float deltaRot = targetAng - 90f;
        float dist = Mathf.dst(px, py, gripX, gripY);
        float reachShift = Mathf.clamp(dist - 3.6f, -2.0f, 3.4f);

        float cos = Mathf.cosDeg(deltaRot);
        float sin = Mathf.sinDeg(deltaRot);
        float pivOffX = px * (1f - cos) + py * sin;
        float pivOffY = py * (1f - cos) - px * sin;

        float localX = Mathf.cosDeg(targetAng) * reachShift + pivOffX;
        float localY = Mathf.sinDeg(targetAng) * reachShift + pivOffY;
        float armX = unit.x + Angles.trnsx(baseRot, localX, localY);
        float armY = unit.y + Angles.trnsy(baseRot, localX, localY);

        if(Ixen.armOutlineRegion != null && Ixen.armOutlineRegion.found()){
            type.applyOutlineColor(unit);
            Draw.rect(Ixen.armOutlineRegion, armX, armY,
                Ixen.armOutlineRegion.width * Ixen.armOutlineRegion.scl() * sideSign,
                Ixen.armOutlineRegion.height * Ixen.armOutlineRegion.scl(),
                baseRot + deltaRot);
        }

        float aw = Ixen.armRegion.width * Ixen.armRegion.scl();
        float ah = Ixen.armRegion.height * Ixen.armRegion.scl();
        type.applyColor(unit);
        Draw.rect(Ixen.armRegion, armX, armY, aw * sideSign, ah, baseRot + deltaRot);
    }

    @Override
    public Bar createBar(Unit unit){
        SpearRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.barraging ? "RAPID THRUST!"
                : rt.hits >= RAPID_HITS_REQUIRED ? "RAPID THRUST READY!"
                : "Rapid Thrust: " + rt.hits + "/" + RAPID_HITS_REQUIRED,
            () -> (rt.barraging || rt.hits >= RAPID_HITS_REQUIRED)
                ? MeleeItems.SPEAR_COLOR : unit.team.color,
            () -> rt.barraging
                ? Mathf.clamp(rt.barrageTimer / RAPID_BARRAGE_TICKS)
                : Mathf.clamp((float)rt.hits / RAPID_HITS_REQUIRED)
        );
    }

    private static Color getMixColor(Unit unit){
        return Tmp.c1.set(MeleeItems.SPEAR_COLOR).lerp(unit.team.color, 0.35f).cpy();
    }

    private static Sound getThrustSound(){
        return thrustSound != Sounds.none ? thrustSound : Ixen.punchSound;
    }

    private static TextureRegion findFirstRegion(String... names){
        for(String n : names){
            TextureRegion r = Core.atlas.find(n);
            if(r != null && r.found()) return r;
        }
        return Core.atlas.find(names[0]);
    }

    private static void resolveSounds(){
        if(soundsLoaded || Vars.headless) return;
        soundsLoaded = true;
        thrustSound = loadSoundOgg("spearThrust", "spear-thrust", "thrust");
        rapidThrustSound = loadSoundOgg("rapidThrust", "rapid-thrust", "spearRapidThrust");
    }

    private static Sound loadSoundOgg(String... baseNames){
        for(String baseName : baseNames){
            try{
                String[] keys = {baseName + ".ogg", "sounds/" + baseName + ".ogg"};
                for(String k : keys){
                    Sound existing = Core.assets.getOrNull(k, Sound.class);
                    if(existing != null) return existing;
                }
                Fi target = null;
                if(Vars.tree.get("sounds/" + baseName + ".ogg").exists()){
                    target = Vars.tree.get("sounds/" + baseName + ".ogg");
                }else{
                    Mods.LoadedMod mod = Vars.mods.locateMod("ability-additions");
                    if(mod != null && mod.root != null){
                        String[] rels = {"sounds/" + baseName + ".ogg", "assets/sounds/" + baseName + ".ogg"};
                        for(String rel : rels){
                            Fi fi = mod.root.child(rel);
                            if(fi.exists()){
                                target = fi;
                                break;
                            }
                        }
                    }
                }
                if(target != null && target.exists()){
                    return new Sound(target);
                }
            }catch(Throwable t){
                Log.err("[AbilityAdditions] Failed loading sound " + baseName + ".ogg", t);
            }
        }
        return Sounds.none;
    }

    private static void playSound(Sound s, float x, float y, float pitch, float vol){
        if(Vars.headless || s == null || s == Sounds.none) return;
        s.at(x, y, pitch, vol);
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
        boolean posInit = false;
        float prevX = 0f;
        float prevY = 0f;
        float runBlend = 0f;

        boolean justStruck = false;
        float thrustAnim = 0f;

        float runCharge = 0f;
        float runStopTimer = 0f;

        final float[] trailX = new float[TRAIL_POINTS];
        final float[] trailY = new float[TRAIL_POINTS];
        int trailHead = 0;
        int trailCount = 0;
        float trailTimer = 0f;

        int hits = 0;
        boolean barraging = false;
        float barrageTimer = 0f;
        float barrageTickAccum = 0f;
        int barragePokes = 0;
        float barragePhase = 0f;
        float barrageAngle = 0f;

        void pushTrail(float x, float y){
            trailX[trailHead] = x;
            trailY[trailHead] = y;
            trailHead = (trailHead + 1) % TRAIL_POINTS;
            if(trailCount < TRAIL_POINTS) trailCount++;
        }

        float getTrailX(int oldestIndex){
            int start = (trailHead - trailCount + TRAIL_POINTS) % TRAIL_POINTS;
            return trailX[(start + oldestIndex) % TRAIL_POINTS];
        }

        float getTrailY(int oldestIndex){
            int start = (trailHead - trailCount + TRAIL_POINTS) % TRAIL_POINTS;
            return trailY[(start + oldestIndex) % TRAIL_POINTS];
        }

        void reset(){
            posInit = false;
            prevX = 0f;
            prevY = 0f;
            runBlend = 0f;
            justStruck = false;
            thrustAnim = 0f;
            runCharge = 0f;
            runStopTimer = 0f;
            trailHead = 0;
            trailCount = 0;
            trailTimer = 0f;
            hits = 0;
            barraging = false;
            barrageTimer = 0f;
            barrageTickAccum = 0f;
            barragePokes = 0;
            barragePhase = 0f;
            barrageAngle = 0f;
        }
    }
                }
