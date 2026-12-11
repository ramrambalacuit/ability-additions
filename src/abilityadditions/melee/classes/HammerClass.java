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

public class HammerClass extends MeleeWeaponClass{

    public static final HammerClass INSTANCE = new HammerClass();

    private static final int SLAM_HITS_REQUIRED = 4;
    private static final float M1_RELOAD = 52f;
    private static final float M1_WINDUP_TICKS = 30f;        // 0.50s windup before M1 impact
    private static final float M1_SWING_TICKS = 10f;         // Fast 1-direction forehand sweep
    private static final float M1_RECOVER_TICKS = 34f;       // Slow heavy drop back to ground drag

    private static final float RUN_WINDUP_TICKS = 22f;       // 0.37s hoist windup before running at target
    private static final float SLAM_WINDUP_TICKS = 42f;      // 0.70s windup behind unit
    private static final float SLAM_ANIM_TICKS = 22f;        // Fast overhead whip -> quick sprite swap -> slam
    private static final float SLAM_STUN_TICKS = 120f;

    public static StatusEffect chargeSlowBuff;
    public static StatusEffect runWindupSlowBuff;
    public static StatusEffect slamStun;

    public static Effect hammerTrailEffect;
    public static Effect hammerGrindEffect;
    public static Effect hammerHitSparks;
    public static Effect hammerSlamEffect;
    public static Effect slamSwapFlashEffect;

    public static Sound hammerSwingSound = Sounds.none;
    public static Sound hammerSlamSound = Sounds.none;
    private static boolean soundsLoaded = false;

    public TextureRegion hammerRegion;
    public TextureRegion hammerOutlineRegion;
    public TextureRegion hammerSlamRegion;
    public TextureRegion hammerSlamOutlineRegion;

    private MeleeType hammerSwingStrike;
    private MeleeType hammerSlamStrike;

    private final IntMap<HammerRuntime> runtimes = new IntMap<>();
    private boolean resetHooked = false;

    public HammerClass(){
        super("hammer-t1", "Hammer Class (T1)", MeleeItems.HAMMER_COLOR);
        healthMultiplier = 1.45f;
        reloadLimit = M1_RELOAD;
    }

    @Override
    public void load(){
        classItem = MeleeItems.hammerClassT1;

        classBuff = new StatusEffect("ixen-hammer-buff"){{
            speedMultiplier = 0.85f;
            show = false;
        }};

        chargeSlowBuff = new StatusEffect("ixen-hammer-charge-slow"){{
            speedMultiplier = 0.28f;
            show = false;
        }};

        runWindupSlowBuff = new StatusEffect("ixen-hammer-run-windup"){{
            speedMultiplier = 0.55f;
            show = false;
        }};

        slamStun = new StatusEffect("ixen-hammer-stun"){{
            disarm = true;
            speedMultiplier = 0.05f;
            reloadMultiplier = 0.05f;
            color = MeleeItems.HAMMER_COLOR;
            show = true;
        }};

        hammerTrailEffect = new Effect(16f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Draw.color(MeleeItems.HAMMER_COLOR, Color.white, 0.30f);
            Draw.alpha(alpha * 0.72f);
            Lines.stroke(4.2f * alpha);
            Lines.arc(e.x, e.y, 13f + prog * 11f, 0.42f, e.rotation - 75f);
            Draw.color();
        }).layer(Layer.effect);

        hammerGrindEffect = new Effect(16f, e -> {
            float alpha = e.fout();
            Draw.color(Color.lightGray, Pal.gray, 0.45f);
            Draw.alpha(alpha * 0.46f);
            Fill.circle(e.x + Mathf.range(1.6f), e.y + Mathf.range(1.6f), 1.4f * alpha + 0.5f);
            if(Mathf.chance(0.40f)){
                Draw.color(Color.white, Pal.lightOrange, 0.55f);
                Draw.alpha(alpha * 0.72f);
                Fill.square(e.x, e.y, 0.7f * alpha, e.rotation);
            }
            Draw.color();
        }).layer(Layer.debris);

        hammerHitSparks = new Effect(16f, e -> {
            float alpha = e.fout();
            Angles.randLenVectors(e.id, 7, 3f + e.fin() * 14f, (rx, ry) -> {
                Draw.color(MeleeItems.HAMMER_COLOR, Color.white, 0.45f);
                Draw.alpha(alpha);
                Fill.circle(e.x + rx, e.y + ry, 1.8f * alpha);
            });
            Draw.color();
        }).layer(Layer.effect);

        slamSwapFlashEffect = new Effect(12f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Draw.color(Color.lightGray, Color.white, 0.4f);
            Draw.alpha(alpha * 0.65f);
            Lines.stroke(2.4f * alpha);
            Lines.arc(e.x, e.y, 11f + prog * 10f, 0.48f, e.rotation - 85f);
            Draw.color();
        }).layer(Layer.effect);

        hammerSlamEffect = new Effect(34f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();

            Draw.color(MeleeItems.HAMMER_COLOR, Color.white, 0.35f);
            Draw.alpha(alpha * 0.85f);
            Lines.stroke(4.0f * alpha);
            Lines.circle(e.x, e.y, 6f + prog * 36f);

            Angles.randLenVectors(e.id, 14, 5f + prog * 34f, (rx, ry) -> {
                Draw.color(Color.lightGray, Pal.gray, 0.4f);
                Draw.alpha(alpha * 0.72f);
                Fill.circle(e.x + rx, e.y + ry, (4.2f - prog * 1.4f) * alpha + 1.0f);
            });
            Draw.color();
        }).layer(Layer.effect);

        hammerSwingStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 28f;
            arcAngle = 145f;
            damage = 96f;
            buildingDamageMultiplier = 1.85f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 3.8f;
            shake = 1.4f;
            hitEffect = hammerHitSparks;
        }};

        hammerSlamStrike = new MeleeType(){{
            shape = MeleeShape.SLAM;
            reach = 42f;
            damage = 148f;
            buildingDamageMultiplier = 2.40f;
            maxTargets = 8;
            hitGround = true;
            hitAir = false;
            knockback = 5.4f;
            shake = 4.2f;
            hitStatus = slamStun;
            hitStatusDuration = SLAM_STUN_TICKS;
            hitEffect = hammerHitSparks;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 165f;
            meleeEdgeReach = 20f;
            desiredEdgeDist = 6.0f;
            tooCloseEdgeDist = 3.0f;
            walkStartEdgeDist = 18f;
            sprintResumeEdgeDist = 26f;
            canSprint = true;
            canLunge = false;
            canZigzag = false;
            spacingImperfection = 1.0f;

            // Never run when not targeting something; only run after finishing the Run Windup toward a target
            canSprintCheck = u -> {
                if(!(u.controller() instanceof MeleeCommandAI ai) || ai.attackTarget == null) return false;
                HammerRuntime rt = runtimes.get(u.id);
                if(rt == null || !rt.runWindupDone) return false;
                return rt.m1WindupTimer <= 0f && rt.swingTimer <= 0f && rt.slamWindupTimer <= 0f && rt.slamAnim <= 0f;
            };
        }};
    }

    @Override
    public void init(){
        resolveSounds();
        if(!resetHooked){
            resetHooked = true;
            Events.on(ResetEvent.class, e -> runtimes.clear());
        }
    }

    public void loadRegions(String unitName){
        hammerRegion = findFirstRegion(unitName + "-hammer", "ability-additions-ixen-hammer", "ixen-hammer");
        hammerOutlineRegion = findFirstRegion(unitName + "-hammer-outline", "ability-additions-ixen-hammer-outline", "ixen-hammer-outline");
        hammerSlamRegion = findFirstRegion(unitName + "-hammer-slam", "ability-additions-ixen-hammer-slam", "ixen-hammer-slam");
        hammerSlamOutlineRegion = findFirstRegion(unitName + "-hammer-slam-outline", "ability-additions-ixen-hammer-slam-outline", "ixen-hammer-slam-outline");
    }

    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(hammerRegion != null && hammerRegion.found()) out.add(hammerRegion);
        if(hammerSlamRegion != null && hammerSlamRegion.found()) out.add(hammerSlamRegion);
    }

    @Override
    public void onEquip(Unit unit){
        getRuntime(unit.id).reset();
    }

    @Override
    public void onUnequip(Unit unit){
        runtimes.remove(unit.id);
        unit.unapply(chargeSlowBuff);
        unit.unapply(runWindupSlowBuff);
        if(unit.mounts != null && unit.mounts.length > 0){
            unit.mounts[0].reload = 20f;
        }
    }

    @Override
    public boolean pausesMovement(Unit unit){
        HammerRuntime rt = runtimes.get(unit.id);
        return rt != null && (rt.slamAnim > 0f || rt.swingTimer > 0f);
    }

    @Override
    public void onUpdate(Unit unit){
        HammerRuntime rt = getRuntime(unit.id);

        // Run Windup: hoisting before sprinting when acquiring a distant target (never runs when attackTarget == null)
        boolean hasTarget = unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null;
        boolean busyAttack = rt.m1WindupTimer > 0f || rt.swingTimer > 0f || rt.slamWindupTimer > 0f || rt.slamAnim > 0f;
        if(hasTarget && !busyAttack){
            MeleeCommandAI ai = (MeleeCommandAI)unit.controller();
            float edgeDst = edgeDistToTarget(unit, ai.attackTarget);
            if(edgeDst > ai.meleeEdgeReach + 4f){
                if(!rt.runWindupDone){
                    rt.runWindupTimer += Time.delta;
                    unit.apply(runWindupSlowBuff, 6f);
                    if(rt.runWindupTimer >= RUN_WINDUP_TICKS){
                        rt.runWindupDone = true;
                        unit.unapply(runWindupSlowBuff);
                    }
                }
            }
        }else if(!hasTarget){
            rt.runWindupTimer = 0f;
            rt.runWindupDone = false;
            if(unit.hasEffect(runWindupSlowBuff)) unit.unapply(runWindupSlowBuff);
        }

        // M1 Windup -> Execute Impact -> Fast Swing -> Slow Heavy Recovery
        if(rt.m1WindupTimer > 0f){
            unit.apply(chargeSlowBuff, 6f);
            rt.m1WindupTimer = Math.max(0f, rt.m1WindupTimer - Time.delta);
            if(rt.m1WindupTimer <= 0f){
                unit.unapply(chargeSlowBuff);
                executeM1Impact(unit, rt);
            }
        }else if(rt.swingTimer > 0f){
            rt.swingTimer = Math.max(0f, rt.swingTimer - Time.delta);
            if(rt.swingTimer <= 0f){
                rt.recoverTimer = M1_RECOVER_TICKS;
            }
        }else if(rt.recoverTimer > 0f){
            rt.recoverTimer = Math.max(0f, rt.recoverTimer - Time.delta);
        }

        // Ability Slam Windup behind unit -> Fast overhead whip + quick sprite swap -> Impact
        if(rt.slamWindupTimer > 0f){
            unit.apply(chargeSlowBuff, 6f);
            rt.slamWindupTimer = Math.max(0f, rt.slamWindupTimer - Time.delta);
            if(rt.slamWindupTimer <= 0f){
                unit.unapply(chargeSlowBuff);
                rt.slamAnim = 1f;
                rt.slamFlashFired = false;
                rt.slamImpactFired = false;
                rt.recoverTimer = 0f;
            }
        }else if(unit.hasEffect(chargeSlowBuff) && rt.m1WindupTimer <= 0f){
            unit.unapply(chargeSlowBuff);
        }

        if(rt.slamAnim > 0f){
            rt.slamAnim = Math.max(0f, rt.slamAnim - Time.delta / SLAM_ANIM_TICKS);
            float prog = 1f - rt.slamAnim;

            if(!rt.slamFlashFired && prog >= 0.24f){
                rt.slamFlashFired = true;
                slamSwapFlashEffect.at(unit.x, unit.y, unit.rotation);
            }
            if(!rt.slamImpactFired && prog >= 0.36f){
                rt.slamImpactFired = true;
                executeGroundSlamImpact(unit, rt, unit.rotation);
            }
            if(rt.slamAnim <= 0f){
                rt.recoverTimer = M1_RECOVER_TICKS;
            }
        }

        // Pyramid Head drag dust/sparks at the trailing hammer head while walking on the ground
        if(!Vars.headless && isDraggingOnGround(rt) && unit.vel.len2() > 0.004f && Mathf.chanceDelta(0.45f)){
            float baseRot = unit.rotation - 90f;
            HammerPose p = computePose(rt, 0f, 0f);
            float headX = p.hammerX - Mathf.cosDeg(p.hammerRot) * 11.5f;
            float headY = p.hammerY - Mathf.sinDeg(p.hammerRot) * 11.5f;
            float wx = unit.x + Angles.trnsx(baseRot, headX, headY);
            float wy = unit.y + Angles.trnsy(baseRot, headX, headY);
            hammerGrindEffect.at(wx, wy, unit.rotation);
        }
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, MeleeWeapon weapon){
        HammerRuntime rt = getRuntime(unit.id);

        if(rt.m1WindupTimer > 0f || rt.swingTimer > 0f || rt.slamWindupTimer > 0f || rt.slamAnim > 0f){
            mount.reload = 4f;
            return;
        }

        if(rt.slamHits >= SLAM_HITS_REQUIRED){
            rt.slamHits = 0;
            rt.slamWindupTimer = SLAM_WINDUP_TICKS;
            rt.recoverTimer = 0f;
            mount.reload = SLAM_WINDUP_TICKS + SLAM_ANIM_TICKS + 12f;
            return;
        }

        rt.m1WindupTimer = M1_WINDUP_TICKS;
        rt.recoverTimer = 0f;
        mount.reload = M1_WINDUP_TICKS + M1_RELOAD;
    }

    private void executeM1Impact(Unit unit, HammerRuntime rt){
        float ang = unit.rotation;
        rt.swingTimer = M1_SWING_TICKS;
        rt.recoverTimer = 0f;

        hammerSwingStrike.accentColor = MeleeItems.HAMMER_COLOR;
        int hits = hammerSwingStrike.execute(unit, unit.x, unit.y, ang);
        hammerTrailEffect.at(unit.x, unit.y, ang, MeleeItems.HAMMER_COLOR);
        playSound(hammerSwingSound, unit.x, unit.y, Mathf.random(0.88f, 0.98f), 0.85f);

        if(unit.mounts != null && unit.mounts.length > 0){
            unit.mounts[0].reload = M1_RELOAD;
        }
        if(hits > 0){
            rt.slamHits = Math.min(SLAM_HITS_REQUIRED, rt.slamHits + 1);
        }
    }

    private void executeGroundSlamImpact(Unit unit, HammerRuntime rt, float angle){
        float slamX = unit.x + Angles.trnsx(angle, 14f);
        float slamY = unit.y + Angles.trnsy(angle, 14f);

        hammerSlamStrike.accentColor = MeleeItems.HAMMER_COLOR;
        hammerSlamStrike.execute(unit, slamX, slamY, angle);
        hammerSlamEffect.at(slamX, slamY, angle, MeleeItems.HAMMER_COLOR);
        playSound(hammerSlamSound, slamX, slamY, Mathf.random(0.86f, 0.96f), 0.95f);

        if(unit.mounts != null && unit.mounts.length > 0){
            unit.mounts[0].reload = M1_RELOAD;
        }
    }

    private static boolean isDraggingOnGround(HammerRuntime rt){
        return rt.m1WindupTimer <= 0f && rt.swingTimer <= 0f && rt.recoverTimer <= 0f
            && rt.slamWindupTimer <= 0f && rt.slamAnim <= 0f && !rt.runWindupDone && rt.runWindupTimer <= 0f;
    }

    private static float edgeDistToTarget(Unit unit, Teamc tgt){
        if(tgt instanceof Building b){
            float hs = b.block.size * Vars.tilesize * 0.5f;
            float dx = Math.max(0f, Math.abs(unit.x - b.x) - hs);
            float dy = Math.max(0f, Math.abs(unit.y - b.y) - hs);
            return Math.max(0f, Mathf.sqrt(dx * dx + dy * dy) - unit.hitSize * 0.5f);
        }
        float tr = tgt instanceof Sized s ? s.hitSize() * 0.5f : 4f;
        return Math.max(0f, unit.dst(tgt) - unit.hitSize * 0.5f - tr);
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        HammerRuntime rt = runtimes.get(unit.id);
        if(rt == null) return -8f + gaitWave * 4.5f;

        if(rt.slamWindupTimer > 0f){
            float p = 1f - (rt.slamWindupTimer / SLAM_WINDUP_TICKS);
            return 8f * Interp.pow2Out.apply(p);
        }
        if(rt.slamAnim > 0f){
            float prog = 1f - rt.slamAnim;
            return prog < 0.36f ? Mathf.lerp(8f, -10f, prog / 0.36f) : Mathf.lerp(-10f, 0f, (prog - 0.36f) / 0.64f);
        }
        if(rt.m1WindupTimer > 0f){
            float p = 1f - (rt.m1WindupTimer / M1_WINDUP_TICKS);
            return -32f * Interp.pow2.apply(p);
        }
        if(rt.swingTimer > 0f){
            float p = 1f - (rt.swingTimer / M1_SWING_TICKS);
            return Mathf.lerp(-32f, 34f, Interp.pow2Out.apply(p));
        }
        if(rt.recoverTimer > 0f){
            float p = 1f - (rt.recoverTimer / M1_RECOVER_TICKS);
            return Mathf.lerp(34f, -8f, Interp.pow2Out.apply(p));
        }
        return -8f + gaitWave * 4.5f;
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(Ixen.armRegion == null || !Ixen.armRegion.found()) return;

        HammerRuntime rt = runtimes.get(unit.id);
        float baseRot = unit.rotation - 90f;
        HammerPose p = computePose(rt, gaitWave, idleSway);

        float hx = Mathf.cosDeg(p.hammerRot);
        float hy = Mathf.sinDeg(p.hammerRot);

        float gxL = p.hammerX + hx * p.leftShaftOff;
        float gyL = Math.max(1.5f, p.hammerY + hy * p.leftShaftOff);
        float gxR = p.hammerX + hx * p.rightShaftOff;
        float gyR = Math.max(1.5f, p.hammerY + hy * p.rightShaftOff);

        boolean useSlamSprite = rt != null && rt.slamAnim > 0f && (1f - rt.slamAnim) >= 0.26f
            && hammerSlamRegion != null && hammerSlamRegion.found();
        TextureRegion weaponReg = useSlamSprite ? hammerSlamRegion : hammerRegion;
        TextureRegion weaponOut = useSlamSprite ? hammerSlamOutlineRegion : hammerOutlineRegion;

        if(weaponReg != null && weaponReg.found()){
            float wx = unit.x + Angles.trnsx(baseRot, p.hammerX, p.hammerY);
            float wy = unit.y + Angles.trnsy(baseRot, p.hammerX, p.hammerY);
            float drawRot = baseRot + p.hammerRot;
            float sclW = weaponReg.width * weaponReg.scl() * p.scale;
            float sclH = weaponReg.height * weaponReg.scl() * p.scale;

            if(weaponOut != null && weaponOut.found()){
                type.applyOutlineColor(unit);
                Draw.rect(weaponOut, wx, wy,
                    weaponOut.width * weaponOut.scl() * p.scale,
                    weaponOut.height * weaponOut.scl() * p.scale, drawRot);
            }
            type.applyColor(unit);
            Draw.rect(weaponReg, wx, wy, sclW, sclH, drawRot);
        }

        drawGrippedArm(unit, type, baseRot, -1, gxL, gyL);
        drawGrippedArm(unit, type, baseRot, 1, gxR, gyR);
        Draw.color();
    }

    private void drawGrippedArm(Unit unit, UnitType type, float baseRot, int sideSign, float gripX, float gripY){
        float px = sideSign * 3.0f;
        float py = -0.5f;
        float targetAng = Angles.angle(px, py, gripX, gripY);
        float deltaRot = targetAng - 90f;
        float dist = Mathf.dst(px, py, gripX, gripY);
        float reachShift = Mathf.clamp(dist - 3.6f, -1.2f, 3.6f);

        float armX = unit.x + Angles.trnsx(baseRot, px + Mathf.cosDeg(targetAng) * reachShift, py + Mathf.sinDeg(targetAng) * reachShift);
        float armY = unit.y + Angles.trnsy(baseRot, px + Mathf.cosDeg(targetAng) * reachShift, py + Mathf.sinDeg(targetAng) * reachShift);
        float armRot = baseRot + deltaRot;

        if(Ixen.armOutlineRegion != null && Ixen.armOutlineRegion.found()){
            type.applyOutlineColor(unit);
            Draw.rect(Ixen.armOutlineRegion, armX, armY,
                Ixen.armOutlineRegion.width * Ixen.armOutlineRegion.scl() * sideSign,
                Ixen.armOutlineRegion.height * Ixen.armOutlineRegion.scl(), armRot);
        }
        type.applyColor(unit);
        Draw.rect(Ixen.armRegion, armX, armY,
            Ixen.armRegion.width * Ixen.armRegion.scl() * sideSign,
            Ixen.armRegion.height * Ixen.armRegion.scl(), armRot);
    }

    private HammerPose computePose(@Nullable HammerRuntime rt, float gaitWave, float idleSway){
        HammerPose p = new HammerPose();

        // Pyramid Head two-handed ground drag behind-right (both grips forward >= 1.5f & dst >= 2.6f)
        p.hammerX = 4.2f + gaitWave * 0.35f;
        p.hammerY = 0.8f + gaitWave * 0.65f + idleSway * 0.25f;
        p.hammerRot = -218f + gaitWave * 3.5f + idleSway * 1.4f;
        p.leftShaftOff = 6.2f;
        p.rightShaftOff = 2.4f;
        p.scale = 1f;

        if(rt == null) return p;

        if(rt.slamWindupTimer > 0f){
            // Windup directly behind the unit: head pulls back behind torso, handle points forward over shoulders
            float prog = 1f - (rt.slamWindupTimer / SLAM_WINDUP_TICKS);
            float ease = Interp.pow2Out.apply(prog);
            float tremor = prog > 0.45f ? Mathf.sin(Time.time * 0.9f) * 1.6f : 0f;
            p.hammerX = Mathf.lerp(4.2f, 0.0f, ease) + tremor * 0.25f;
            p.hammerY = Mathf.lerp(0.8f, 1.2f, ease);
            p.hammerRot = Mathf.lerp(-218f, -270f, ease) + tremor;
            p.leftShaftOff = Mathf.lerp(6.2f, 4.8f, ease);
            p.rightShaftOff = Mathf.lerp(2.4f, 1.8f, ease);
            return p;
        }

        if(rt.slamAnim > 0f){
            // Fast overhead arc -> quick sprite swap at prog ~ 0.26 -> slam down in front
            float prog = 1f - rt.slamAnim;
            if(prog < 0.36f){
                float rise = Interp.pow2Out.apply(prog / 0.36f);
                p.hammerX = 0.0f;
                p.hammerY = Mathf.lerp(1.2f, 8.6f, rise);
                p.hammerRot = prog < 0.26f ? Mathf.lerp(-270f, -90f, prog / 0.26f) : -90f;
                p.leftShaftOff = Mathf.lerp(4.8f, 3.0f, rise);
                p.rightShaftOff = Mathf.lerp(1.8f, -0.5f, rise);
                p.scale = 1f + 0.18f * Mathf.sin(rise * Mathf.PI);
            }else{
                float hold = (prog - 0.36f) / 0.64f;
                float easeOut = Interp.pow2In.apply(hold);
                p.hammerX = Mathf.lerp(0.0f, 1.8f, easeOut);
                p.hammerY = Mathf.lerp(8.6f, 5.4f, easeOut);
                p.hammerRot = Mathf.lerp(-90f, -125f, easeOut);
                p.leftShaftOff = Mathf.lerp(3.0f, 4.2f, easeOut);
                p.rightShaftOff = Mathf.lerp(-0.5f, 1.0f, easeOut);
                p.scale = 1f;
            }
            return p;
        }

        if(rt.m1WindupTimer > 0f){
            // Hoist off the ground back-right into heavy forehand windup
            float prog = 1f - (rt.m1WindupTimer / M1_WINDUP_TICKS);
            float ease = Interp.pow2.apply(prog);
            p.hammerX = Mathf.lerp(4.2f, 4.8f, ease);
            p.hammerY = Mathf.lerp(0.8f, 2.0f, ease);
            p.hammerRot = Mathf.lerp(-218f, -152f, ease);
            p.leftShaftOff = Mathf.lerp(6.2f, 4.6f, ease);
            p.rightShaftOff = Mathf.lerp(2.4f, 1.2f, ease);
            return p;
        }

        if(rt.swingTimer > 0f){
            // Fast 1-direction forehand sweep across the front
            float prog = 1f - (rt.swingTimer / M1_SWING_TICKS);
            float snap = Interp.pow2Out.apply(prog);
            float ext = Mathf.sin(prog * Mathf.PI) * 2.4f;
            p.hammerX = Mathf.lerp(4.8f, -2.4f, snap);
            p.hammerY = Mathf.lerp(2.0f, 4.6f, snap) + ext;
            p.hammerRot = Mathf.lerp(-152f, -22f, snap);
            p.leftShaftOff = 4.6f;
            p.rightShaftOff = 1.2f;
            return p;
        }

        if(rt.recoverTimer > 0f){
            // Slow heavy drop back down into Pyramid Head ground drag
            float prog = 1f - (rt.recoverTimer / M1_RECOVER_TICKS);
            float ease = Interp.pow2Out.apply(prog);
            p.hammerX = Mathf.lerp(-2.4f, 4.2f, ease);
            p.hammerY = Mathf.lerp(4.6f, 0.8f, ease);
            p.hammerRot = Mathf.lerp(-22f, -218f, ease);
            p.leftShaftOff = Mathf.lerp(4.6f, 6.2f, ease);
            p.rightShaftOff = Mathf.lerp(1.2f, 2.4f, ease);
            return p;
        }

        if(rt.runWindupDone || rt.runWindupTimer > 0f){
            // Hoisted two-handed charging run stance when chasing an enemy
            float hoist = rt.runWindupDone ? 1f : Interp.pow2Out.apply(rt.runWindupTimer / RUN_WINDUP_TICKS);
            p.hammerX = Mathf.lerp(4.2f, 3.6f, hoist) + gaitWave * 0.4f;
            p.hammerY = Mathf.lerp(0.8f, 2.2f, hoist) + gaitWave * 0.8f;
            p.hammerRot = Mathf.lerp(-218f, -168f, hoist) + gaitWave * 5f;
            p.leftShaftOff = Mathf.lerp(6.2f, 4.8f, hoist);
            p.rightShaftOff = Mathf.lerp(2.4f, 1.4f, hoist);
        }

        return p;
    }

    @Override
    public Bar createBar(Unit unit){
        HammerRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.slamWindupTimer > 0f
                ? "OVERHEAD SLAM!"
                : (rt.slamHits >= SLAM_HITS_REQUIRED
                    ? "GROUND SLAM READY!"
                    : "Ground Slam: " + rt.slamHits + "/" + SLAM_HITS_REQUIRED),
            () -> rt.slamWindupTimer > 0f ? MeleeItems.HAMMER_COLOR
                : (rt.slamHits >= SLAM_HITS_REQUIRED ? Pal.accent : unit.team.color),
            () -> rt.slamWindupTimer > 0f ? (1f - rt.slamWindupTimer / SLAM_WINDUP_TICKS)
                : Mathf.clamp((float)rt.slamHits / SLAM_HITS_REQUIRED)
        );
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
        hammerSwingSound = loadSoundOgg("hammerSwing");
        hammerSlamSound = loadSoundOgg("hammerSlam");
    }

    private static Sound loadSoundOgg(String baseName){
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
        return Sounds.none;
    }

    private static void playSound(Sound s, float x, float y, float pitch, float vol){
        if(Vars.headless || s == null || s == Sounds.none) return;
        s.at(x, y, pitch, vol);
    }

    private HammerRuntime getRuntime(int id){
        HammerRuntime rt = runtimes.get(id);
        if(rt == null){
            rt = new HammerRuntime();
            runtimes.put(id, rt);
        }
        return rt;
    }

    private static class HammerPose{
        float hammerX, hammerY, hammerRot, leftShaftOff, rightShaftOff, scale;
    }

    private static class HammerRuntime{
        int slamHits = 0;
        float m1WindupTimer = 0f;
        float swingTimer = 0f;
        float recoverTimer = 0f;
        float runWindupTimer = 0f;
        boolean runWindupDone = false;
        float slamWindupTimer = 0f;
        float slamAnim = 0f;
        boolean slamFlashFired = false;
        boolean slamImpactFired = false;

        void reset(){
            slamHits = 0;
            m1WindupTimer = 0f;
            swingTimer = 0f;
            recoverTimer = 0f;
            runWindupTimer = 0f;
            runWindupDone = false;
            slamWindupTimer = 0f;
            slamAnim = 0f;
            slamFlashFired = false;
            slamImpactFired = false;
        }
    }
                }
