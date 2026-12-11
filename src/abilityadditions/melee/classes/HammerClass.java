package abilityadditions.melee.classes;

import abilityadditions.melee.core.*;
import abilityadditions.melee.core.MeleeType.*;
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
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.ui.*;

public class HammerClass extends MeleeWeaponClass{

    public static final HammerClass INSTANCE = new HammerClass();

    // Tunable balance & ability constants
    private static final int SLAM_HITS_REQUIRED = 5;
    private static final float SLAM_COOLDOWN_TICKS = 600f;   // 10s cooldown
    private static final float SLAM_CHARGE_TICKS = 150f;     // 2.5s charge up
    private static final float SLAM_LUNGE_MIN = 14f;
    private static final float SLAM_LUNGE_MAX = 72f;         // Customizable lunge range limit
    private static final float SLAM_LUNGE_SPEED = 5.2f;
    private static final float SLAM_STUN_TICKS = 600f;       // 10s slam stun
    private static final boolean COUNT_HITS_ON_COOLDOWN = false;

    private static final float M1_WINDUP_TICKS = 60f;        // 1.0s swing windup
    private static final float M1_SWING_TICKS = 9f;          // Fast 1-direction forehand whip
    private static final float M1_RECOVER_TICKS = 48f;       // 0.8s slow drag back to ground
    private static final float M1_RELOAD = 68f;              // Half Sword's 34 reload
    private static final float RAM_STUN_TICKS = 75f;         // 1.25s nerfed ram stun
    private static final float SLAM_SWAP_ANIM_TICKS = 16f;

    public static StatusEffect slamChargeSlow;
    public static StatusEffect marchSlowOffset;
    public static StatusEffect ramStun;
    public static StatusEffect slamStun;

    public static Effect hammerGrindEffect;
    public static Effect hammerSwingDustEffect;
    public static Effect slamSwapBurstEffect;
    public static Effect groundSlamShockwaveEffect;

    public static Sound hammerSwingSound = Sounds.none;
    public static Sound hammerSlamSound = Sounds.none;
    private static boolean soundsLoaded = false;

    public TextureRegion hammerRegion;
    public TextureRegion hammerOutlineRegion;
    public TextureRegion hammerSlamRegion;
    public TextureRegion hammerSlamOutlineRegion;

    private final MeleeType hammerM1;
    private final MeleeType ramStrike;
    private final MeleeType groundSlamStrike;

    private final Seq<StatusEffect> hostileCC = new Seq<>();
    private boolean ccCached = false;

    private final IntMap<HammerRuntime> runtimes = new IntMap<>();
    private boolean resetHooked = false;

    public HammerClass(){
        id = "hammer-t1";
        displayName = "Hammer";
        itemName = "hammer-class-t1";
        themeColor = Color.valueOf("00DC49");
        healthMultiplier = 1.75f; // 595 HP: buffed for 0.50x walk, no sprint & 1.0s windup

        classBuff = new StatusEffect("ixen-hammer-buff"){{
            speedMultiplier = 0.50f;
            show = false;
        }};

        slamChargeSlow = new StatusEffect("ixen-hammer-charge-slow"){{
            speedMultiplier = 0.55f;
            show = false;
        }};

        marchSlowOffset = new StatusEffect("ixen-hammer-march-cc-resist"){{
            speedMultiplier = 1.35f;
            reloadMultiplier = 1.25f;
            show = false;
        }};

        ramStun = new StatusEffect("ixen-hammer-ram-stun"){{
            disarm = true;
            speedMultiplier = 0.04f;
            reloadMultiplier = 0.04f;
            color = Pal.accent;
            show = true;
        }};

        slamStun = new StatusEffect("ixen-hammer-slam-stun"){{
            disarm = true;
            speedMultiplier = 0.02f;
            reloadMultiplier = 0.02f;
            color = Color.valueOf("00DC49");
            show = true;
        }};

        hammerGrindEffect = new Effect(16f, e -> {
            float alpha = e.fout();
            Draw.color(Color.lightGray, Pal.gray, 0.5f);
            Draw.alpha(alpha * 0.48f);
            Fill.circle(e.x + Mathf.range(1.6f), e.y + Mathf.range(1.6f), 1.4f * alpha + 0.5f);
            if(Mathf.chance(0.45f)){
                Draw.color(Color.white, Pal.lightOrange, 0.6f);
                Draw.alpha(alpha * 0.75f);
                Fill.square(e.x, e.y, 0.7f * alpha, e.rotation);
            }
            Draw.color();
        }).layer(Layer.debris);

        hammerSwingDustEffect = new Effect(18f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Draw.color(Color.lightGray, Color.gray, 0.4f);
            Draw.alpha(alpha * 0.60f);
            Lines.stroke(2.4f * alpha);
            Lines.arc(e.x, e.y, 14f + prog * 14f, 0.36f, e.rotation - 65f);
            Draw.color();
        }).layer(Layer.debris);

        slamSwapBurstEffect = new Effect(18f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Angles.randLenVectors(e.id, 10, 4f + prog * 16f, (rx, ry) -> {
                Draw.color(Color.gray, Pal.darkishGray, 0.4f);
                Draw.alpha(alpha * 0.75f);
                Fill.circle(e.x + rx, e.y + ry, 3.2f * alpha + 0.9f);
            });
            Draw.color(Color.white, Color.lightGray, 0.5f);
            Draw.alpha(alpha * 0.65f);
            Lines.stroke(2.2f * alpha);
            Lines.circle(e.x, e.y, 6f + prog * 14f);
            Draw.color();
        }).layer(Layer.effect);

        groundSlamShockwaveEffect = new Effect(32f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Draw.color(Color.gray, Pal.darkishGray, 0.45f);
            Draw.alpha(alpha * 0.85f);
            Lines.stroke(3.6f * alpha);
            Lines.circle(e.x, e.y, 8f + prog * 40f);
            Angles.randLenVectors(e.id, 16, 8f + prog * 38f, (rx, ry) -> {
                Draw.color(Pal.gray, Color.darkGray, 0.5f);
                Draw.alpha(alpha * 0.75f);
                Fill.circle(e.x + rx, e.y + ry, 3.6f * alpha + 1.0f);
            });
            Draw.color();
        }).layer(Layer.debris);

        hammerM1 = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 29f;
            arcAngle = 120f;
            damage = 245f;
            buildingDamageMultiplier = 2.0f;
            maxTargets = 3;
            hitGround = true;
            hitAir = false;
            knockback = 4.2f;
            shake = 1.8f;
            hitEffect = Fx.flakExplosion;
        }};

        ramStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 27f;
            arcAngle = 95f;
            damage = 105f;
            buildingDamageMultiplier = 1.8f;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 4.8f;
            shake = 1.5f;
            hitStatus = ramStun;
            hitStatusDuration = RAM_STUN_TICKS;
            hitEffect = Fx.flakExplosion;
        }};

        groundSlamStrike = new MeleeType(){{
            shape = MeleeShape.SLAM;
            reach = 46f;
            damage = 240f;
            buildingDamageMultiplier = 2.0f;
            maxTargets = 8;
            hitGround = true;
            hitAir = false;
            knockback = 6.2f;
            shake = 4.8f;
            hitStatus = slamStun;
            hitStatusDuration = SLAM_STUN_TICKS;
            hitEffect = Fx.flakExplosionBig;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = 20f;
            desiredEdgeDist = 5.5f;
            tooCloseEdgeDist = 2.5f;
            walkStartEdgeDist = 80f;
            sprintResumeEdgeDist = 96f;
            lungeMinEdgeDist = 24f;
            lungeMaxEdgeDist = 60f;
            lungeBurstSpeed = 4.2f;
            lungeBurstTicks = 11f;
            lungeCooldownDuration = 420f;
            canSprint = false;
            canLunge = true;
            canZigzag = false;
            spacingImperfection = 1.0f;

            canDashCheck = u -> {
                HammerRuntime rt = runtimes.get(u.id);
                return rt == null || (rt.chargeTimer <= 0f && rt.windupTimer <= 0f && rt.swingTimer <= 0f && rt.slamAnim <= 0f);
            };
            onLungeStart = u -> Ixen.emitTrailSmoke(u);
            onLungeStrike = (u, ang) -> {
                HammerRuntime rt = getRuntime(u.id);
                rt.swingTimer = M1_SWING_TICKS;
                rt.recoverTimer = 0f;
                ramStrike.accentColor = u.team.color;
                int hits = ramStrike.execute(u, u.x, u.y, ang);
                hammerSwingDustEffect.at(u.x, u.y, ang, themeColor);
                playSound(hammerSwingSound, u.x, u.y, Mathf.random(0.85f, 0.96f), 0.9f);
                if(hits > 0 && (COUNT_HITS_ON_COOLDOWN || rt.slamCooldown <= 0f)){
                    rt.slamHits = Math.min(SLAM_HITS_REQUIRED, rt.slamHits + 1);
                }
            };
        }};
    }

    private void ensureHostileCCList(){
        if(ccCached || Vars.content == null) return;
        ccCached = true;
        hostileCC.clear();
        Seq<StatusEffect> all = Vars.content.statusEffects();
        for(int i = 0; i < all.size; i++){
            StatusEffect s = all.get(i);
            if(s == null || s == classBuff || s == slamChargeSlow || s == marchSlowOffset || s == Ixen.sprintBuff) continue;
            if(s.disarm || s.speedMultiplier < 0.99f || s.reloadMultiplier < 0.99f){
                hostileCC.add(s);
            }
        }
    }

    @Override
    public void loadRegions(String unitName){
        resolveSounds();
        ensureHostileCCList();
        hammerRegion = findFirstRegion(unitName + "-hammer", "ability-additions-ixen-hammer", "ixen-hammer");
        hammerOutlineRegion = findFirstRegion(unitName + "-hammer-outline", "ability-additions-ixen-hammer-outline", "ixen-hammer-outline");
        hammerSlamRegion = findFirstRegion(unitName + "-hammer-slam", "ability-additions-ixen-hammer-slam", "ixen-hammer-slam");
        hammerSlamOutlineRegion = findFirstRegion(unitName + "-hammer-slam-outline", "ability-additions-ixen-hammer-slam-outline", "ixen-hammer-slam-outline");

        if(!resetHooked){
            resetHooked = true;
            Events.on(EventType.ResetEvent.class, e -> runtimes.clear());
        }
    }

    @Override
    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(hammerRegion != null && hammerRegion.found()) out.add(hammerRegion);
        if(hammerSlamRegion != null && hammerSlamRegion.found()) out.add(hammerSlamRegion);
    }

    @Override
    public void onEquip(Unit unit){
        HammerRuntime rt = getRuntime(unit.id);
        rt.reset(unit);
    }

    @Override
    public void onUnequip(Unit unit){
        runtimes.remove(unit.id);
        unit.unapply(slamChargeSlow);
        unit.unapply(marchSlowOffset);
        if(unit.mounts != null && unit.mounts.length > 0){
            unit.mounts[0].reload = 20f;
        }
    }

    @Override
    public boolean pausesMovement(Unit unit){
        HammerRuntime rt = runtimes.get(unit.id);
        return rt != null && (rt.swingTimer > 0f || rt.slamAnim > 0f);
    }

    @Override
    public void onUpdate(Unit unit){
        ensureHostileCCList();
        HammerRuntime rt = getRuntime(unit.id);

        if(rt.slamCooldown > 0f){
            rt.slamCooldown = Math.max(0f, rt.slamCooldown - Time.delta);
        }

        // Hidden Ability: Staged Unstoppable Stance (50% CC/knockback resist marching; 100% planted & M1-ing / charging slam)
        boolean lunging = unit.controller() instanceof MeleeCommandAI ai && ai.dashTimer > 0f;
        float speed2 = unit.vel.len2();
        boolean lowVel = speed2 < 0.01f;
        boolean activelyAttacking = rt.windupTimer > 0f || rt.swingTimer > 0f || rt.recoverTimer > 0f
            || (unit.mounts != null && unit.mounts.length > 0 && unit.mounts[0].shoot);

        if(lowVel && activelyAttacking){
            rt.plantedTimer = Math.min(30f, rt.plantedTimer + Time.delta);
        }else if(!lowVel){
            rt.plantedTimer = 0f;
        }

        boolean fullImmunity = rt.chargeTimer > 0f || rt.swingTimer > 0f || rt.slamAnim > 0f || rt.plantedTimer >= 10f;

        if(!lunging && rt.velInit){
            float dvx = unit.vel.x - rt.prevVelX;
            float dvy = unit.vel.y - rt.prevVelY;
            float spike2 = dvx * dvx + dvy * dvy;
            if(spike2 > 0.20f){
                // Dampen sudden external knockback spikes (100% when planted/charging, 50% while marching)
                float damp = fullImmunity ? 0.95f : 0.50f;
                unit.vel.x -= dvx * damp;
                unit.vel.y -= dvy * damp;
            }
        }
        rt.prevVelX = unit.vel.x;
        rt.prevVelY = unit.vel.y;
        rt.velInit = true;

        if(fullImmunity){
            unit.unapply(marchSlowOffset);
            rt.marchStunElapsed = 0f;
            for(int i = 0; i < hostileCC.size; i++){
                StatusEffect s = hostileCC.get(i);
                if(unit.hasEffect(s)) unit.unapply(s);
            }
        }else{
            boolean hasSlow = false;
            boolean hasDisarm = false;
            for(int i = 0; i < hostileCC.size; i++){
                StatusEffect s = hostileCC.get(i);
                if(unit.hasEffect(s)){
                    if(s.disarm){
                        hasDisarm = true;
                        if(rt.marchStunElapsed >= 36f){
                            unit.unapply(s);
                        }
                    }else{
                        hasSlow = true;
                    }
                }
            }
            if(hasDisarm){
                rt.marchStunElapsed += Time.delta;
            }else{
                rt.marchStunElapsed = 0f;
            }
            if(hasSlow){
                unit.apply(marchSlowOffset, 8f);
            }else{
                unit.unapply(marchSlowOffset);
            }
        }

        // Ground Slam 2.5s Charge -> Customizable Clamped Lunge -> 10s Stun Slam
        if(rt.chargeTimer > 0f){
            unit.apply(slamChargeSlow, 8f);
            rt.chargeTimer = Math.max(0f, rt.chargeTimer - Time.delta);

            if(!Vars.headless && Mathf.chanceDelta(0.35f)){
                hammerGrindEffect.at(unit.x + Mathf.range(4f), unit.y + Mathf.range(4f), unit.rotation);
            }

            if(rt.chargeTimer <= 0f){
                unit.unapply(slamChargeSlow);
                triggerSlamLungeOrImpact(unit, rt);
            }
            return;
        }else if(unit.hasEffect(slamChargeSlow)){
            unit.unapply(slamChargeSlow);
        }

        // 1.0s M1 Windup -> Impact at end of windup
        if(rt.windupTimer > 0f){
            rt.windupTimer = Math.max(0f, rt.windupTimer - Time.delta);
            if(rt.windupTimer <= 0f){
                executeM1Impact(unit, rt);
            }
        }

        if(rt.swingTimer > 0f){
            rt.swingTimer = Math.max(0f, rt.swingTimer - Time.delta);
            if(rt.swingTimer <= 0f){
                rt.recoverTimer = M1_RECOVER_TICKS;
            }
        }else if(rt.recoverTimer > 0f){
            rt.recoverTimer = Math.max(0f, rt.recoverTimer - Time.delta);
        }

        if(rt.slamAnim > 0f){
            rt.slamAnim = Math.max(0f, rt.slamAnim - Time.delta / SLAM_SWAP_ANIM_TICKS);
            if(rt.slamAnim <= 0f){
                rt.recoverTimer = M1_RECOVER_TICKS;
            }
        }

        // Emit non-glowing ground grinding sparks/dust from hammer head while dragging on ground
        if(!Vars.headless && isDraggingOnGround(rt) && unit.vel.len2() > 0.004f && Mathf.chanceDelta(0.45f)){
            float baseRot = unit.rotation - 90f;
            HammerPose p = computePose(rt, 0f, 0f);
            float hWorldDeg = unit.rotation + p.headOffsetDeg;
            float hx = unit.x + Angles.trnsx(baseRot, p.hammerX, p.hammerY) + Angles.trnsx(hWorldDeg, 11.5f);
            float hy = unit.y + Angles.trnsy(baseRot, p.hammerX, p.hammerY) + Angles.trnsy(hWorldDeg, 11.5f);
            hammerGrindEffect.at(hx, hy, unit.rotation);
        }
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, Weapon weapon){
        HammerRuntime rt = getRuntime(unit.id);

        if(rt.chargeTimer > 0f || rt.windupTimer > 0f || rt.swingTimer > 0f || rt.slamAnim > 0f){
            mount.reload = 4f;
            return;
        }

        // Trigger 2.5s Ground Slam Charge once 5 hits + 10s cooldown are both satisfied
        if(rt.slamHits >= SLAM_HITS_REQUIRED && rt.slamCooldown <= 0f){
            rt.slamHits = 0;
            rt.chargeTimer = SLAM_CHARGE_TICKS;
            rt.recoverTimer = 0f;
            mount.reload = 10f;
            return;
        }

        // Start 1.0s M1 windup; hit lands at the end of windup
        rt.windupTimer = M1_WINDUP_TICKS;
        rt.recoverTimer = 0f;
        mount.reload = M1_WINDUP_TICKS + M1_RELOAD;
    }

    private void executeM1Impact(Unit unit, HammerRuntime rt){
        float ang = unit.rotation;
        rt.swingTimer = M1_SWING_TICKS;
        rt.recoverTimer = 0f;

        hammerM1.accentColor = unit.team.color;
        int hits = hammerM1.execute(unit, unit.x, unit.y, ang);
        hammerSwingDustEffect.at(unit.x, unit.y, ang, themeColor);
        playSound(hammerSwingSound, unit.x, unit.y, Mathf.random(0.88f, 0.98f), 0.90f);

        if(unit.mounts != null && unit.mounts.length > 0){
            unit.mounts[0].reload = M1_RELOAD;
        }

        if(hits > 0 && (COUNT_HITS_ON_COOLDOWN || rt.slamCooldown <= 0f)){
            rt.slamHits = Math.min(SLAM_HITS_REQUIRED, rt.slamHits + 1);
        }
    }

    private void triggerSlamLungeOrImpact(Unit unit, HammerRuntime rt){
        float ang = unit.rotation;
        float dist = 0f;

        if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null){
            Teamc tgt = ai.attackTarget;
            ang = unit.angleTo(tgt);
            float tr = tgt instanceof Building b ? b.block.size * Vars.tilesize * 0.5f
                : (tgt instanceof Sized s ? s.hitSize() * 0.5f : 4f);
            dist = Math.max(0f, unit.dst(tgt) - unit.hitSize * 0.5f - tr);
        }

        if(dist > SLAM_LUNGE_MIN && unit.controller() instanceof MeleeCommandAI ai){
            float clamped = Math.min(SLAM_LUNGE_MAX, dist + 4f);
            float ticks = Mathf.clamp(clamped / SLAM_LUNGE_SPEED, 3f, SLAM_LUNGE_MAX / SLAM_LUNGE_SPEED);
            ai.triggerCustomDash(ang, SLAM_LUNGE_SPEED, ticks, (u, dir) -> executeGroundSlam(u, rt, dir));
        }else{
            executeGroundSlam(unit, rt, ang);
        }
    }

    private void executeGroundSlam(Unit unit, HammerRuntime rt, float angle){
        rt.slamCooldown = SLAM_COOLDOWN_TICKS;
        rt.slamHits = 0;
        rt.slamAnim = 1f;
        rt.recoverTimer = 0f;

        float impactX = unit.x + Angles.trnsx(angle, 12f);
        float impactY = unit.y + Angles.trnsy(angle, 12f);

        slamSwapBurstEffect.at(unit.x + Angles.trnsx(angle, 6f), unit.y + Angles.trnsy(angle, 6f), angle);
        groundSlamShockwaveEffect.at(impactX, impactY, angle);
        playSound(hammerSlamSound, impactX, impactY, Mathf.random(0.86f, 0.96f), 1.0f);

        groundSlamStrike.accentColor = unit.team.color;
        groundSlamStrike.execute(unit, impactX, impactY, angle);

        if(unit.mounts != null && unit.mounts.length > 0){
            unit.mounts[0].reload = M1_RELOAD * 0.6f;
        }
    }

    private boolean isDraggingOnGround(HammerRuntime rt){
        return rt.chargeTimer <= 0f && rt.windupTimer <= 0f && rt.swingTimer <= 0f && rt.slamAnim <= 0f && rt.recoverTimer <= 0f;
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        HammerRuntime rt = runtimes.get(unit.id);
        if(rt == null) return gaitWave * 4.5f;

        if(rt.chargeTimer > 0f){
            float p = 1f - (rt.chargeTimer / SLAM_CHARGE_TICKS);
            return -34f * Interp.pow2Out.apply(Mathf.clamp(p * 1.4f));
        }
        if(rt.slamAnim > 0f){
            float s = Mathf.sin(rt.slamAnim * Mathf.PI);
            return 28f * s;
        }
        if(rt.windupTimer > 0f){
            float p = 1f - (rt.windupTimer / M1_WINDUP_TICKS);
            return -34f * Interp.pow2Out.apply(p);
        }
        if(rt.swingTimer > 0f){
            float p = 1f - (rt.swingTimer / M1_SWING_TICKS);
            return Mathf.lerp(-34f, 38f, Interp.pow2Out.apply(p));
        }
        if(rt.recoverTimer > 0f){
            float p = 1f - (rt.recoverTimer / M1_RECOVER_TICKS);
            return Mathf.lerp(38f, 0f, Interp.pow2Out.apply(p));
        }
        return -8f + gaitWave * 5.5f;
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(Ixen.armRegion == null || !Ixen.armRegion.found()) return;

        HammerRuntime rt = runtimes.get(unit.id);
        float baseRot = unit.rotation - 90f;
        HammerPose p = computePose(rt, gaitWave, idleSway);

        float worldHeadDeg = unit.rotation + p.headOffsetDeg;
        float hX = unit.x + Angles.trnsx(baseRot, p.hammerX, p.hammerY);
        float hY = unit.y + Angles.trnsy(baseRot, p.hammerX, p.hammerY);

        boolean useSlamSprite = rt != null && rt.slamAnim > 0f && hammerSlamRegion != null && hammerSlamRegion.found();
        TextureRegion weaponReg = useSlamSprite ? hammerSlamRegion : hammerRegion;
        TextureRegion weaponOut = useSlamSprite ? hammerSlamOutlineRegion : hammerOutlineRegion;

        if(weaponReg != null && weaponReg.found()){
            float drawRot = worldHeadDeg - 180f;
            if(weaponOut != null && weaponOut.found()){
                type.applyOutlineColor(unit);
                Draw.rect(weaponOut, hX, hY,
                    weaponOut.width * weaponOut.scl(),
                    weaponOut.height * weaponOut.scl(), drawRot);
            }
            type.applyColor(unit);
            Draw.rect(weaponReg, hX, hY,
                weaponReg.width * weaponReg.scl(),
                weaponReg.height * weaponReg.scl(), drawRot);
        }

        // Right arm always grips the shaft
        float rGripX = hX + Angles.trnsx(worldHeadDeg, p.rearGrip);
        float rGripY = hY + Angles.trnsy(worldHeadDeg, p.rearGrip);
        drawArmToGrip(unit, type, baseRot, 1, rGripX, rGripY);

        // Left arm swings naturally during ground-drag idle/walk, and locks onto the shaft for windup/swing/recovery/slam
        if(p.twoHanded){
            float lGripX = hX + Angles.trnsx(worldHeadDeg, p.frontGrip);
            float lGripY = hY + Angles.trnsy(worldHeadDeg, p.frontGrip);
            drawArmToGrip(unit, type, baseRot, -1, lGripX, lGripY);
        }else{
            drawFreeLeftArm(unit, type, baseRot, gaitWave, idleSway);
        }

        Draw.color();
    }

    private void drawArmToGrip(Unit unit, UnitType type, float baseRot, int sideSign, float gripX, float gripY){
        float shoulderX = unit.x + Angles.trnsx(baseRot, sideSign * 3.0f, 0.8f);
        float shoulderY = unit.y + Angles.trnsy(baseRot, sideSign * 3.0f, 0.8f);
        float ang = Angles.angle(shoulderX, shoulderY, gripX, gripY);
        float dist = Mathf.dst(shoulderX, shoulderY, gripX, gripY);
        float reach = Mathf.clamp(dist - 6.5f, -1.8f, 3.8f);
        float armX = shoulderX + Angles.trnsx(ang, reach);
        float armY = shoulderY + Angles.trnsy(ang, reach);
        float armRot = ang - 90f;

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

    private void drawFreeLeftArm(Unit unit, UnitType type, float baseRot, float gaitWave, float idleSway){
        float armFwd = 1.1f + gaitWave * 1.4f;
        float armDeg = 14f - gaitWave * 9f - idleSway * 2f;
        float armX = unit.x + Angles.trnsx(baseRot, -3.1f, armFwd);
        float armY = unit.y + Angles.trnsy(baseRot, -3.1f, armFwd);
        float armRot = baseRot + armDeg;

        if(Ixen.armOutlineRegion != null && Ixen.armOutlineRegion.found()){
            type.applyOutlineColor(unit);
            Draw.rect(Ixen.armOutlineRegion, armX, armY,
                Ixen.armOutlineRegion.width * Ixen.armOutlineRegion.scl() * -1f,
                Ixen.armOutlineRegion.height * Ixen.armOutlineRegion.scl(), armRot);
        }
        type.applyColor(unit);
        Draw.rect(Ixen.armRegion, armX, armY,
            Ixen.armRegion.width * Ixen.armRegion.scl() * -1f,
            Ixen.armRegion.height * Ixen.armRegion.scl(), armRot);
    }

    private HammerPose computePose(@Nullable HammerRuntime rt, float gaitWave, float idleSway){
        HammerPose p = new HammerPose();

        // Default Idle/Walk: 1-arm heavy ground drag trailing behind-right
        float dragLag = gaitWave * 0.9f + idleSway * 0.35f;
        p.twoHanded = false;
        p.hammerX = 4.6f + gaitWave * 0.35f;
        p.hammerY = -2.0f + dragLag;
        p.headOffsetDeg = -136f + gaitWave * 4.5f + idleSway * 1.6f;
        p.rearGrip = 4.2f;
        p.frontGrip = 1.2f;

        if(rt == null) return p;

        if(rt.chargeTimer > 0f){
            // 2.5s Heavy Slam Charge: both hands grab & hoist the giant hammer high/back with slight strain shake
            float prog = 1f - (rt.chargeTimer / SLAM_CHARGE_TICKS);
            float ease = Interp.pow2Out.apply(Mathf.clamp(prog * 1.35f));
            float strain = prog > 0.4f ? Mathf.sin(Time.time * 0.85f) * 1.4f : 0f;
            p.twoHanded = true;
            p.hammerX = Mathf.lerp(4.6f, 2.2f, ease) + strain * 0.25f;
            p.hammerY = Mathf.lerp(-2.0f, 2.8f, ease);
            p.headOffsetDeg = Mathf.lerp(-136f, -124f, ease) + strain;
            p.rearGrip = Mathf.lerp(4.2f, -3.5f, ease);
            p.frontGrip = Mathf.lerp(1.2f, 2.6f, ease);
            return p;
        }

        if(rt.slamAnim > 0f){
            // Dedicated Slam impact pose: both hands slam forward onto the ground
            float prog = 1f - rt.slamAnim;
            float smash = Interp.pow2Out.apply(Mathf.clamp(prog / 0.35f));
            p.twoHanded = true;
            p.hammerX = Mathf.lerp(1.5f, 0.2f, smash);
            p.hammerY = Mathf.lerp(6.5f, 9.2f, smash);
            p.headOffsetDeg = Mathf.lerp(-20f, 8f, smash);
            p.rearGrip = -4.2f;
            p.frontGrip = 2.4f;
            return p;
        }

        if(rt.windupTimer > 0f){
            // 1.0s M1 Windup: left hand snaps on shaft, hefts head off ground back-right with choke-up leverage
            float prog = 1f - (rt.windupTimer / M1_WINDUP_TICKS);
            float ease = Interp.pow2InOut.apply(prog);
            p.twoHanded = true;
            p.hammerX = Mathf.lerp(4.6f, 3.8f, ease);
            p.hammerY = Mathf.lerp(-2.0f, 1.4f, ease);
            p.headOffsetDeg = Mathf.lerp(-136f, -106f, ease);
            p.rearGrip = Mathf.lerp(4.2f, -3.8f, ease);
            p.frontGrip = Mathf.lerp(1.2f, 2.2f, ease);
            return p;
        }

        if(rt.swingTimer > 0f){
            // Fast 1-direction forehand whip (-106 -> +84) with forward arm extension
            float prog = 1f - (rt.swingTimer / M1_SWING_TICKS);
            float snap = Interp.pow2Out.apply(prog);
            float reachPush = Mathf.sin(prog * Mathf.PI) * 3.4f;
            p.twoHanded = true;
            p.hammerX = Mathf.lerp(3.8f, -2.6f, snap);
            p.hammerY = Mathf.lerp(1.4f, 4.8f, snap) + reachPush;
            p.headOffsetDeg = Mathf.lerp(-106f, 84f, snap);
            p.rearGrip = -4.0f;
            p.frontGrip = 2.6f;
            return p;
        }

        if(rt.recoverTimer > 0f){
            // 0.8s slow heavy drop back down to right-side ground drag
            float prog = 1f - (rt.recoverTimer / M1_RECOVER_TICKS);
            float ease = Interp.pow2Out.apply(prog);
            p.twoHanded = prog < 0.72f;
            p.hammerX = Mathf.lerp(-2.6f, 4.6f, ease);
            p.hammerY = Mathf.lerp(4.8f, -2.0f, ease);
            // Sweep back across front (+84 -> -136) naturally
            p.headOffsetDeg = Mathf.lerp(84f, -136f, ease);
            p.rearGrip = Mathf.lerp(-4.0f, 4.2f, ease);
            p.frontGrip = Mathf.lerp(2.6f, 1.2f, ease);
            return p;
        }

        return p;
    }

    @Override
    public Bar createBar(Unit unit){
        HammerRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.chargeTimer > 0f
                ? "CHARGING SLAM (" + Strings.fixed(rt.chargeTimer / 60f, 1) + "s)"
                : (rt.slamCooldown > 0f
                    ? "Slam Cooldown: " + Mathf.ceil(rt.slamCooldown / 60f) + "s"
                    : (rt.slamHits >= SLAM_HITS_REQUIRED
                        ? "GROUND SLAM READY!"
                        : "Ground Slam: " + rt.slamHits + "/" + SLAM_HITS_REQUIRED)),
            () -> rt.chargeTimer > 0f ? themeColor
                : (rt.slamCooldown > 0f ? Pal.gray
                : (rt.slamHits >= SLAM_HITS_REQUIRED ? Pal.accent : unit.team.color)),
            () -> rt.chargeTimer > 0f ? (1f - rt.chargeTimer / SLAM_CHARGE_TICKS)
                : (rt.slamCooldown > 0f ? (1f - rt.slamCooldown / SLAM_COOLDOWN_TICKS)
                : Mathf.clamp((float)rt.slamHits / SLAM_HITS_REQUIRED))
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
        boolean twoHanded;
        float hammerX, hammerY, headOffsetDeg, rearGrip, frontGrip;
    }

    private static class HammerRuntime{
        int slamHits = 0;
        float slamCooldown = 0f;
        float chargeTimer = 0f;
        float windupTimer = 0f;
        float swingTimer = 0f;
        float recoverTimer = 0f;
        float slamAnim = 0f;

        float plantedTimer = 0f;
        float marchStunElapsed = 0f;
        float prevVelX = 0f, prevVelY = 0f;
        boolean velInit = false;

        void reset(Unit u){
            slamHits = 0;
            slamCooldown = 0f;
            chargeTimer = 0f;
            windupTimer = 0f;
            swingTimer = 0f;
            recoverTimer = 0f;
            slamAnim = 0f;
            plantedTimer = 0f;
            marchStunElapsed = 0f;
            prevVelX = u != null ? u.vel.x : 0f;
            prevVelY = u != null ? u.vel.y : 0f;
            velInit = u != null;
        }
    }
          }
