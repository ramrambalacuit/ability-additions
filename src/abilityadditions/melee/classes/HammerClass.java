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
    private static final float M1_WINDUP_TICKS = 30f;
    private static final float M1_SWING_TICKS = 12f;
    private static final float M1_RECOVER_TICKS = 50f;

    private static final float CHARGE_RANGE_MAX = 54f; // Half of SwordClass sprint/approach range (108f)
    private static final float RUN_WINDUP_TICKS = 22f;
    private static final float SLAM_WINDUP_TICKS = 42f;
    private static final float SLAM_ANIM_TICKS = 24f;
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

            // Only run inside charge range (<= 54f = half of SwordClass) after Run Windup finishes
            canSprintCheck = u -> {
                if(!(u.controller() instanceof MeleeCommandAI ai) || ai.attackTarget == null) return false;
                HammerRuntime rt = runtimes.get(u.id);
                if(rt == null || !rt.runWindupDone) return false;
                if(rt.m1WindupTimer > 0f || rt.swingTimer > 0f || rt.slamWindupTimer > 0f || rt.slamAnim > 0f) return false;
                float edgeDst = edgeDistToTarget(u, ai.attackTarget);
                return edgeDst <= CHARGE_RANGE_MAX;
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

        boolean hasTarget = unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null;
        boolean busyAttack = rt.m1WindupTimer > 0f || rt.swingTimer > 0f || rt.slamWindupTimer > 0f || rt.slamAnim > 0f;
        if(hasTarget && !busyAttack){
            MeleeCommandAI ai = (MeleeCommandAI)unit.controller();
            float edgeDst = edgeDistToTarget(unit, ai.attackTarget);
            if(edgeDst > ai.meleeEdgeReach + 4f && edgeDst <= CHARGE_RANGE_MAX){
                if(!rt.runWindupDone){
                    rt.runWindupTimer += Time.delta;
                    unit.apply(runWindupSlowBuff, 6f);
                    if(rt.runWindupTimer >= RUN_WINDUP_TICKS){
                        rt.runWindupDone = true;
                        unit.unapply(runWindupSlowBuff);
                    }
                }
            }else if(edgeDst > CHARGE_RANGE_MAX){
                rt.runWindupTimer = 0f;
                rt.runWindupDone = false;
                if(unit.hasEffect(runWindupSlowBuff)) unit.unapply(runWindupSlowBuff);
            }
        }else if(!hasTarget){
            rt.runWindupTimer = 0f;
            rt.runWindupDone = false;
            if(unit.hasEffect(runWindupSlowBuff)) unit.unapply(runWindupSlowBuff);
        }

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
                snapshotStart(rt);
                rt.recoverTimer = M1_RECOVER_TICKS;
                rt.dropThudFired = false;
            }
        }else if(rt.recoverTimer > 0f){
            rt.recoverTimer = Math.max(0f, rt.recoverTimer - Time.delta);
            float rProg = 1f - (rt.recoverTimer / M1_RECOVER_TICKS);
            if(!Vars.headless && !rt.dropThudFired && rProg >= 0.94f){
                rt.dropThudFired = true;
                emitHeadGroundDust(unit, rt);
            }
        }

        if(rt.slamWindupTimer > 0f){
            unit.apply(chargeSlowBuff, 6f);
            rt.slamWindupTimer = Math.max(0f, rt.slamWindupTimer - Time.delta);
            if(rt.slamWindupTimer <= 0f){
                unit.unapply(chargeSlowBuff);
                snapshotStart(rt);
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
            // No duplicate recoverTimer after slamAnim: slamAnim already settles smoothly to -210f
        }

        updateSmoothPose(rt);

        if(!Vars.headless && isDraggingOnGround(rt) && unit.vel.len2() > 0.004f && Mathf.chanceDelta(0.45f)){
            emitHeadGroundDust(unit, rt);
        }
    }

    private void emitHeadGroundDust(Unit unit, HammerRuntime rt){
        float baseRot = unit.rotation - 90f;
        float headX = rt.curX - Mathf.cosDeg(rt.curRot) * 11.5f;
        float headY = rt.curY - Mathf.sinDeg(rt.curRot) * 11.5f;
        float wx = unit.x + Angles.trnsx(baseRot, headX, headY);
        float wy = unit.y + Angles.trnsy(baseRot, headX, headY);
        hammerGrindEffect.at(wx, wy, unit.rotation);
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
            snapshotStart(rt);
            rt.slamWindupTimer = SLAM_WINDUP_TICKS;
            rt.recoverTimer = 0f;
            mount.reload = SLAM_WINDUP_TICKS + SLAM_ANIM_TICKS + 12f;
            return;
        }

        snapshotStart(rt);
        rt.m1WindupTimer = M1_WINDUP_TICKS;
        rt.recoverTimer = 0f;
        mount.reload = M1_WINDUP_TICKS + M1_RELOAD;
    }

    private void executeM1Impact(Unit unit, HammerRuntime rt){
        float ang = unit.rotation;
        snapshotStart(rt);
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

    private static void snapshotStart(HammerRuntime rt){
        rt.startX = rt.curX;
        rt.startY = rt.curY;
        rt.startRot = rt.curRot;
        rt.startLeftOff = rt.curLeftOff;
        rt.startRightOff = rt.curRightOff;
        rt.startScale = rt.curScale;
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
            return 10f * Interp.pow2Out.apply(p);
        }
        if(rt.slamAnim > 0f){
            float prog = 1f - rt.slamAnim;
            if(prog < 0.28f){
                return Mathf.lerp(10f, -14f, Interp.pow3Out.apply(prog / 0.28f));
            }
            return Mathf.lerp(-14f, -8f, Interp.pow2Out.apply((prog - 0.28f) / 0.72f));
        }
        if(rt.m1WindupTimer > 0f){
            float p = 1f - (rt.m1WindupTimer / M1_WINDUP_TICKS);
            return -30f * Interp.pow2Out.apply(p);
        }
        if(rt.swingTimer > 0f){
            float p = 1f - (rt.swingTimer / M1_SWING_TICKS);
            return Mathf.lerp(-30f, 36f, Interp.pow3Out.apply(Mathf.clamp(p * 1.18f)));
        }
        if(rt.recoverTimer > 0f){
            float p = 1f - (rt.recoverTimer / M1_RECOVER_TICKS);
            return Mathf.lerp(36f, -8f, Interp.pow2Out.apply(p));
        }
        return -8f + gaitWave * 4.5f;
    }

    private void updateSmoothPose(HammerRuntime rt){
        if(rt.slamWindupTimer > 0f){
            float prog = 1f - (rt.slamWindupTimer / SLAM_WINDUP_TICKS);
            float ease = Interp.pow2Out.apply(prog);
            float tremor = prog > 0.35f ? Mathf.sin(Time.time * 0.9f) * 1.5f : 0f;
            rt.curX = Mathf.lerp(rt.startX, 1.6f, ease) + tremor * 0.2f;
            rt.curY = Mathf.lerp(rt.startY, 2.0f, ease);
            rt.curRot = Mathf.lerp(rt.startRot, -248f, ease) + tremor;
            rt.curLeftOff = Mathf.lerp(rt.startLeftOff, 4.0f, ease);
            rt.curRightOff = Mathf.lerp(rt.startRightOff, 1.0f, ease);
            rt.curScale = Mathf.lerp(rt.startScale, 1f, ease);
            return;
        }

        if(rt.slamAnim > 0f){
            float prog = 1f - rt.slamAnim;
            if(prog < 0.28f){
                float whip = Interp.pow3Out.apply(prog / 0.28f);
                rt.curX = Mathf.lerp(rt.startX, 0.8f, whip);
                rt.curY = Mathf.lerp(rt.startY, 5.6f, whip);
                rt.curRot = Mathf.lerp(rt.startRot, -90f, whip);
                rt.curLeftOff = Mathf.lerp(rt.startLeftOff, 1.0f, whip);
                rt.curRightOff = Mathf.lerp(rt.startRightOff, 3.6f, whip);
                rt.curScale = 1f + 0.18f * Mathf.sin(whip * Mathf.PI * 0.8f);
            }else if(prog < 0.62f){
                float over = Interp.pow2Out.apply((prog - 0.28f) / 0.34f);
                rt.curX = Mathf.lerp(0.8f, 0.4f, over);
                rt.curY = Mathf.lerp(5.6f, 5.9f, over);
                rt.curRot = Mathf.lerp(-90f, -78f, over);
                rt.curLeftOff = 1.0f;
                rt.curRightOff = 3.6f;
                rt.curScale = Mathf.lerp(1.10f, 1.0f, over);
            }else{
                float settle = Interp.pow2Out.apply((prog - 0.62f) / 0.38f);
                rt.curX = Mathf.lerp(0.4f, 4.0f, settle);
                rt.curY = Mathf.lerp(5.9f, 1.8f, settle);
                rt.curRot = Mathf.lerp(-78f, -210f, settle);
                rt.curLeftOff = Mathf.lerp(1.0f, 4.6f, settle);
                rt.curRightOff = Mathf.lerp(3.6f, 1.6f, settle);
                rt.curScale = 1f;
            }
            return;
        }

        if(rt.m1WindupTimer > 0f){
            // Heavy start: slow initial lift off the ground, accelerating cleanly into backswing
            float prog = 1f - (rt.m1WindupTimer / M1_WINDUP_TICKS);
            float lift = Interp.pow2In.apply(prog);
            rt.curX = Mathf.lerp(rt.startX, 4.2f, lift);
            rt.curY = Mathf.lerp(rt.startY, 3.6f, lift);
            rt.curRot = Mathf.lerp(rt.startRot, -165f, lift);
            rt.curLeftOff = Mathf.lerp(rt.startLeftOff, 4.0f, lift);
            rt.curRightOff = Mathf.lerp(rt.startRightOff, 0.8f, lift);
            rt.curScale = Mathf.lerp(rt.startScale, 1f, lift);
            return;
        }

        if(rt.swingTimer > 0f){
            float prog = 1f - (rt.swingTimer / M1_SWING_TICKS);
            float whip = Interp.pow3Out.apply(prog);
            float ext = Mathf.sin(prog * Mathf.PI) * 1.0f;
            rt.curX = Mathf.lerp(rt.startX, -1.4f, whip);
            rt.curY = Mathf.lerp(rt.startY, 6.0f, whip) + ext;
            rt.curRot = Mathf.lerp(rt.startRot, -42f, whip);
            rt.curLeftOff = Mathf.lerp(rt.startLeftOff, 0.8f, whip);
            rt.curRightOff = Mathf.lerp(rt.startRightOff, 4.2f, whip);
            rt.curScale = 1f;
            return;
        }

        if(rt.recoverTimer > 0f){
            // Overshoot past target, then heavy gravity drop & settle back onto floor drag
            float prog = 1f - (rt.recoverTimer / M1_RECOVER_TICKS);
            if(prog < 0.22f){
                float over = Interp.pow2Out.apply(prog / 0.22f);
                rt.curX = Mathf.lerp(rt.startX, -1.6f, over);
                rt.curY = Mathf.lerp(rt.startY, 5.7f, over);
                rt.curRot = Mathf.lerp(rt.startRot, -34f, over);
                rt.curLeftOff = Mathf.lerp(rt.startLeftOff, 1.0f, over);
                rt.curRightOff = Mathf.lerp(rt.startRightOff, 4.0f, over);
            }else{
                float settle = Interp.pow2Out.apply((prog - 0.22f) / 0.78f);
                rt.curX = Mathf.lerp(-1.6f, 4.0f, settle);
                rt.curY = Mathf.lerp(5.7f, 1.8f, settle);
                rt.curRot = Mathf.lerp(-34f, -210f, settle);
                rt.curLeftOff = Mathf.lerp(1.0f, 4.6f, settle);
                rt.curRightOff = Mathf.lerp(4.0f, 1.6f, settle);
            }
            rt.curScale = 1f;
            return;
        }

        // Weighty lerpDelta blending between Pyramid Head drag and hoisted charge run
        float targetX = 4.0f;
        float targetY = 1.8f;
        float targetRot = -210f;
        float targetLeftOff = 4.6f;
        float targetRightOff = 1.6f;

        if(rt.runWindupDone || rt.runWindupTimer > 0f){
            float hoist = rt.runWindupDone ? 1f : Interp.pow2Out.apply(rt.runWindupTimer / RUN_WINDUP_TICKS);
            targetX = Mathf.lerp(4.0f, 3.6f, hoist);
            targetY = Mathf.lerp(1.8f, 2.8f, hoist);
            targetRot = Mathf.lerp(-210f, -170f, hoist);
            targetLeftOff = Mathf.lerp(4.6f, 4.4f, hoist);
            targetRightOff = Mathf.lerp(1.6f, 1.0f, hoist);
        }

        rt.curX = Mathf.lerpDelta(rt.curX, targetX, 0.09f);
        rt.curY = Mathf.lerpDelta(rt.curY, targetY, 0.09f);
        rt.curRot = Mathf.lerpDelta(rt.curRot, targetRot, 0.09f);
        rt.curLeftOff = Mathf.lerpDelta(rt.curLeftOff, targetLeftOff, 0.10f);
        rt.curRightOff = Mathf.lerpDelta(rt.curRightOff, targetRightOff, 0.10f);
        rt.curScale = Mathf.lerpDelta(rt.curScale, 1f, 0.15f);
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(Ixen.armRegion == null || !Ixen.armRegion.found()) return;

        HammerRuntime rt = getRuntime(unit.id);
        float baseRot = unit.rotation - 90f;

        boolean activeSnap = rt.swingTimer > 0f || rt.slamAnim > 0f;
        float secScale = activeSnap ? 0.15f : 1f;
        float hamX = rt.curX + gaitWave * 0.30f * secScale;
        float hamY = rt.curY + (gaitWave * 0.55f + idleSway * 0.25f) * secScale;
        float hamRot = rt.curRot + (gaitWave * 3.2f + idleSway * 1.4f) * secScale;

        float hx = Mathf.cosDeg(hamRot);
        float hy = Mathf.sinDeg(hamRot);

        float gxL = hamX + hx * rt.curLeftOff;
        float gyL = hamY + hy * rt.curLeftOff;
        float gxR = hamX + hx * rt.curRightOff;
        float gyR = hamY + hy * rt.curRightOff;

        boolean useSlamSprite = rt.slamAnim > 0f && (1f - rt.slamAnim) >= 0.24f
            && hammerSlamRegion != null && hammerSlamRegion.found();
        TextureRegion weaponReg = useSlamSprite ? hammerSlamRegion : hammerRegion;
        TextureRegion weaponOut = useSlamSprite ? hammerSlamOutlineRegion : hammerOutlineRegion;

        if(weaponReg != null && weaponReg.found()){
            float wx = unit.x + Angles.trnsx(baseRot, hamX, hamY);
            float wy = unit.y + Angles.trnsy(baseRot, hamX, hamY);
            float drawRot = baseRot + hamRot;

            if(weaponOut != null && weaponOut.found()){
                type.applyOutlineColor(unit);
                Draw.rect(weaponOut, wx, wy,
                    weaponOut.width * weaponOut.scl() * rt.curScale,
                    weaponOut.height * weaponOut.scl() * rt.curScale, drawRot);
            }
            type.applyColor(unit);
            Draw.rect(weaponReg, wx, wy,
                weaponReg.width * weaponReg.scl() * rt.curScale,
                weaponReg.height * weaponReg.scl() * rt.curScale, drawRot);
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
        float reachShift = Mathf.clamp(Mathf.dst(px, py, gripX, gripY) - 3.6f, -1.2f, 3.6f);
        float cos = Mathf.cosDeg(deltaRot);
        float sin = Mathf.sinDeg(deltaRot);
        float pivOffX = px * (1f - cos) + py * sin;
        float pivOffY = py * (1f - cos) - px * sin;
        float localX = Mathf.cosDeg(targetAng) * reachShift + pivOffX;
        float localY = Mathf.sinDeg(targetAng) * reachShift + pivOffY;

        float armX = unit.x + Angles.trnsx(baseRot, localX, localY);
        float armY = unit.y + Angles.trnsy(baseRot, localX, localY);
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
        boolean dropThudFired = false;

        float startX = 4.0f, startY = 1.8f, startRot = -210f;
        float startLeftOff = 4.6f, startRightOff = 1.6f, startScale = 1f;

        float curX = 4.0f, curY = 1.8f, curRot = -210f;
        float curLeftOff = 4.6f, curRightOff = 1.6f, curScale = 1f;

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
            dropThudFired = false;
            startX = curX = 4.0f;
            startY = curY = 1.8f;
            startRot = curRot = -210f;
            startLeftOff = curLeftOff = 4.6f;
            startRightOff = curRightOff = 1.6f;
            startScale = curScale = 1f;
        }
    }
                        }
