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

public class SwordClass extends MeleeWeaponClass{

    public static final SwordClass INSTANCE = new SwordClass();

    private static final float SWORD_M1_RELOAD = 38f;
    private static final int DOUBLE_SLASH_HITS_REQUIRED = 10;
    private static final float DOUBLE_SLASH_CHARGE_TICKS = 120f;
    private static final float DOUBLE_SLASH_SECOND_DELAY = 11f;

    public static Effect swordCrescentEffect;
    public static Effect swordCrescentFlipEffect;
    public static Effect airSlashEffect;
    public static Effect airSlashFlipEffect;
    public static Effect windupFlashEffect;

    public static TextureRegion swordArmRegion;
    public static TextureRegion swordArmOutlineRegion;
    public static TextureRegion airSlashRegion;
    private static boolean outlineLookedUp = false;

    public static Sound slashSound = Sounds.none;
    public static Sound airSlashSound = Sounds.none;
    public static Sound windupAirSlashSound = Sounds.none;
    private static boolean soundsLoaded = false;
    private static boolean eventsHooked = false;

    public static MeleeType swordSlashStrike;
    public static MeleeType slashDashStrike;
    public static MeleeType doubleSlashFirst;
    public static MeleeType doubleSlashSecond;

    private static final IntMap<SwordRuntime> runtimes = new IntMap<>();

    public SwordClass(){
        super("sword-t1", "Sword Class (T1)", MeleeItems.SWORD_COLOR);
        healthMultiplier = 1.3334f;
        reloadLimit = SWORD_M1_RELOAD;
    }

    @Override
    public void load(){
        classItem = MeleeItems.swordClassT1;

        classBuff = new StatusEffect("ixen-sword-class"){{
            healthMultiplier = 1.3334f;
            speedMultiplier = 0.95f;
            color = MeleeItems.SWORD_COLOR;
            show = true;
        }};

        swordCrescentEffect = createSwordCrescentEffect(false);
        swordCrescentFlipEffect = createSwordCrescentEffect(true);
        airSlashEffect = createAirSlashEffect(false);
        airSlashFlipEffect = createAirSlashEffect(true);

        windupFlashEffect = new Effect(18f, e -> {
            float alpha = e.fout();
            float r = 6f + Interp.pow2Out.apply(e.fin()) * 16f;
            Draw.blend(Blending.additive);
            Draw.color(MeleeItems.SWORD_COLOR, Color.white, 0.55f);
            Draw.alpha(alpha * 0.85f);
            Lines.stroke(2.8f * alpha);
            Lines.circle(e.x, e.y, r);
            Drawf.tri(e.x, e.y, 3.2f * alpha, r * 1.4f, e.rotation);
            Drawf.tri(e.x, e.y, 3.2f * alpha, r * 1.4f, e.rotation + 180f);
            Draw.blend();
            Draw.color();
        }).layer(Layer.effect + 0.04f);

        swordSlashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 36f;
            arcAngle = 140f;
            damage = 74f;
            buildingDamageMultiplier = 1.35f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 2.1f;
            hitEffect = Fx.hitBulletColor;
        }};

        slashDashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 34f;
            arcAngle = 130f;
            damage = 52f;
            buildingDamageMultiplier = 1.25f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 2.4f;
            hitEffect = Fx.hitBulletColor;
        }};

        doubleSlashFirst = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 46f;
            arcAngle = 155f;
            damage = 105f;
            buildingDamageMultiplier = 1.6f;
            pierceArmor = true;
            maxTargets = 6;
            hitGround = true;
            hitAir = false;
            knockback = 4.2f;
            shake = 2.0f;
            hitEffect = Fx.flakExplosion;
        }};

        doubleSlashSecond = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 46f;
            arcAngle = 155f;
            damage = 80f;
            buildingDamageMultiplier = 1.45f;
            pierceArmor = true;
            maxTargets = 6;
            hitGround = true;
            hitAir = false;
            knockback = 3.2f;
            shake = 1.4f;
            hitEffect = Fx.flakExplosion;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = 24f;
            desiredEdgeDist = 8.5f;
            tooCloseEdgeDist = 5f;
            walkStartEdgeDist = 92f;
            sprintResumeEdgeDist = 106f;
            lungeMinEdgeDist = 28f;
            lungeMaxEdgeDist = 54f;
            lungeBurstSpeed = 3.8f;
            lungeBurstTicks = 5f;
            lungeCooldownDuration = 420f;
            spacingImperfection = 1.5f;
            onLungeStart = u -> {
                Ixen.emitTrailSmoke(u);
                startNextSwing(getRuntime(u.id), u.rotation, false);
            };
            onLungeStrike = (u, ang) -> {
                SwordRuntime rt = getRuntime(u.id);
                Color mixCol = getMixColor(u);
                slashDashStrike.accentColor = mixCol;
                int hits = slashDashStrike.execute(u, u.x, u.y, ang);

                Effect crescent = rt.swingLeftToRight ? swordCrescentFlipEffect : swordCrescentEffect;
                crescent.at(u.x, u.y, ang, mixCol);
                rt.crescentSpawned = true;
                playSound(slashSound, u.x, u.y, Mathf.random(0.96f, 1.06f), 0.88f);

                if(hits > 0){
                    rt.hits = Math.min(DOUBLE_SLASH_HITS_REQUIRED, rt.hits + 1);
                }
            };
        }};
    }

    public void loadRegions(String unitName){
        swordArmRegion = findFirstRegion(unitName + "-sword-arm", "ability-additions-ixen-sword-arm", "ixen-sword-arm");
        swordArmOutlineRegion = findFirstRegion(unitName + "-sword-arm-outline", "ability-additions-ixen-sword-arm-outline", "ixen-sword-arm-outline");
        airSlashRegion = findFirstRegion("ability-additions-air-slash", "air-slash");
        outlineLookedUp = false;
    }

    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(swordArmRegion != null && swordArmRegion.found()){
            out.add(swordArmRegion);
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
        SwordRuntime rt = getRuntime(unit.id);
        rt.reset();
    }

    @Override
    public void onUnequip(Unit unit){
        runtimes.remove(unit.id);
    }

    @Override
    public boolean pausesMovement(Unit unit){
        return false;
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        SwordRuntime rt = runtimes.get(unit.id);
        if(rt == null) return 0f;
        if(rt.charging){
            float ch = 1f - Mathf.clamp(rt.chargeTimer / DOUBLE_SLASH_CHARGE_TICKS);
            return (rt.pose > 0.5f ? 22f : -22f) * ch;
        }
        if(rt.swinging){
            float sign = rt.swingLeftToRight ? -1f : 1f;
            float p = rt.swingProg;
            if(p < 0.25f){
                return sign * -18f * Interp.pow2Out.apply(p / 0.25f);
            }else if(p < 0.72f){
                float t = (p - 0.25f) / 0.47f;
                return sign * Mathf.lerp(-18f, 24f, Interp.pow3Out.apply(t));
            }else{
                float t = (p - 0.72f) / 0.28f;
                return sign * Mathf.lerp(24f, 0f, Interp.pow2In.apply(t));
            }
        }
        return 0f;
    }

    private void startNextSwing(SwordRuntime rt, float angle, boolean doubleSlash){
        rt.swingLeftToRight = rt.pose >= 0.5f;
        rt.swinging = true;
        rt.swingProg = 0f;
        rt.swingAngle = angle;
        rt.crescentSpawned = doubleSlash;
        rt.doubleSlashActiveAnim = doubleSlash;
        rt.idleResetTimer = 55f;
    }

    @Override
    public void onUpdate(Unit unit){
        SwordRuntime rt = getRuntime(unit.id);
        Color mixCol = getMixColor(unit);

        if(rt.justStruck){
            rt.justStruck = false;
            if(unit.mounts != null && unit.mounts.length > 0){
                unit.mounts[0].reload = SWORD_M1_RELOAD;
            }
        }

        if(rt.swinging){
            float dur = rt.doubleSlashActiveAnim ? 22f : 28f;
            rt.swingProg = Math.min(1f, rt.swingProg + Time.delta / dur);

            float targetPose = rt.swingLeftToRight ? 0f : 1f;
            float startPose = rt.swingLeftToRight ? 1f : 0f;
            if(rt.swingProg < 0.24f){
                rt.pose = startPose;
            }else if(rt.swingProg < 0.78f){
                float t = (rt.swingProg - 0.24f) / 0.54f;
                rt.pose = Mathf.lerp(startPose, targetPose, Interp.pow3Out.apply(t));
            }else{
                rt.pose = targetPose;
            }

            if(!rt.crescentSpawned && rt.swingProg >= 0.30f){
                rt.crescentSpawned = true;
                Effect crescent = rt.swingLeftToRight ? swordCrescentFlipEffect : swordCrescentEffect;
                crescent.at(unit.x, unit.y, rt.swingAngle, mixCol);
            }

            if(rt.swingProg >= 1f){
                rt.swinging = false;
                rt.doubleSlashActiveAnim = false;
                rt.pose = targetPose;
            }
        }else if(!rt.charging && !rt.secondPending){
            if(rt.idleResetTimer > 0f){
                rt.idleResetTimer -= Time.delta;
            }else if(rt.pose > 0.001f){
                rt.pose = Mathf.lerpDelta(rt.pose, 0f, 0.12f);
            }
        }

        if(rt.charging){
            rt.chargeTimer -= Time.delta;
            float elapsed = DOUBLE_SLASH_CHARGE_TICKS - rt.chargeTimer;

            if(rt.flashStep == 0 && elapsed >= 38f){
                rt.flashStep = 1;
                windupFlashEffect.at(unit.x, unit.y, unit.rotation);
            }else if(rt.flashStep == 1 && elapsed >= 82f){
                rt.flashStep = 2;
                windupFlashEffect.at(unit.x, unit.y, unit.rotation + 45f);
            }

            if(rt.chargeTimer <= 0f){
                rt.charging = false;
                float dashAng = unit.rotation;
                if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null){
                    dashAng = unit.angleTo(ai.attackTarget);
                }
                rt.doubleSlashAngle = dashAng;

                // Dash 1 -> Slash 1
                if(unit.controller() instanceof MeleeCommandAI ai){
                    Ixen.emitTrailSmoke(unit);
                    ai.triggerCustomDash(dashAng, 4.9f, 6f, (u, arrAng) -> executeFirstDoubleSlash(u, rt, arrAng));
                }else{
                    executeFirstDoubleSlash(unit, rt, dashAng);
                }
            }
            return;
        }

        if(rt.secondPending){
            rt.flipTimer -= Time.delta;
            if(rt.flipTimer <= 0f){
                rt.secondPending = false;
                float dashAng2 = rt.doubleSlashAngle;
                if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null && !ai.attackTarget.within(unit, 1f)){
                    dashAng2 = unit.angleTo(ai.attackTarget);
                }
                rt.doubleSlashAngle = dashAng2;

                // Dash 2 -> Slash 2
                if(unit.controller() instanceof MeleeCommandAI ai){
                    Ixen.emitTrailSmoke(unit);
                    ai.triggerCustomDash(dashAng2, 4.9f, 6f, (u, arrAng) -> executeSecondDoubleSlash(u, rt, arrAng));
                }else{
                    executeSecondDoubleSlash(unit, rt, dashAng2);
                }
            }
        }
    }

    private void executeFirstDoubleSlash(Unit unit, SwordRuntime rt, float dashAng){
        Color mixCol = getMixColor(unit);
        float atkAng = dashAng;
        if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null && !ai.attackTarget.within(unit, 1f)){
            atkAng = unit.angleTo(ai.attackTarget);
        }
        unit.rotation = atkAng;
        rt.doubleSlashAngle = atkAng;

        rt.pose = 0f;
        startNextSwing(rt, atkAng, true);

        doubleSlashFirst.accentColor = mixCol;
        doubleSlashFirst.execute(unit, unit.x, unit.y, atkAng);
        airSlashEffect.at(unit.x, unit.y, atkAng, mixCol);
        playSound(airSlashSound != Sounds.none ? airSlashSound : slashSound, unit.x, unit.y, 1.05f, 0.94f);

        rt.secondPending = true;
        rt.flipTimer = DOUBLE_SLASH_SECOND_DELAY;
    }

    private void executeSecondDoubleSlash(Unit unit, SwordRuntime rt, float dashAng){
        Color mixCol = getMixColor(unit);
        float atkAng = dashAng;
        if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null && !ai.attackTarget.within(unit, 1f)){
            atkAng = unit.angleTo(ai.attackTarget);
        }
        unit.rotation = atkAng;

        rt.pose = 1f;
        startNextSwing(rt, atkAng, true);

        doubleSlashSecond.accentColor = mixCol;
        doubleSlashSecond.execute(unit, unit.x, unit.y, atkAng);
        airSlashFlipEffect.at(unit.x, unit.y, atkAng, mixCol);
        playSound(airSlashSound != Sounds.none ? airSlashSound : slashSound, unit.x, unit.y, 0.90f, 0.90f);
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, MeleeWeapon weapon){
        SwordRuntime rt = getRuntime(unit.id);
        if(rt.charging || rt.secondPending) return;

        if(rt.hits >= DOUBLE_SLASH_HITS_REQUIRED){
            rt.hits = 0;
            rt.charging = true;
            rt.chargeTimer = DOUBLE_SLASH_CHARGE_TICKS;
            rt.flashStep = 0;
            rt.doubleSlashAngle = angle;
            playSound(windupAirSlashSound, unit.x, unit.y, 1f, 0.92f);
            return;
        }

        rt.justStruck = true;
        startNextSwing(rt, angle, false);

        Color mixCol = getMixColor(unit);
        swordSlashStrike.accentColor = mixCol;
        int hits = swordSlashStrike.execute(unit, unit.x, unit.y, angle);

        playSound(slashSound, unit.x, unit.y, rt.swingLeftToRight ? 0.88f : 0.98f, 0.88f);
        if(hits > 0){
            rt.hits = Math.min(DOUBLE_SLASH_HITS_REQUIRED, rt.hits + 1);
        }
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(swordArmRegion == null || !swordArmRegion.found()) return;

        if(!outlineLookedUp || swordArmOutlineRegion == null || !swordArmOutlineRegion.found()){
            swordArmOutlineRegion = findFirstRegion(type.name + "-sword-arm-outline", "ability-additions-ixen-sword-arm-outline", "ixen-sword-arm-outline");
            outlineLookedUp = true;
        }

        SwordRuntime rt = getRuntime(unit.id);
        float baseRot = unit.rotation - 90f;

        // Smooth continuous angle & hand path between Right Shoulder (pose=0) and Left Side (pose=1)
        float swordRot = Mathf.lerp(0f, 146f, rt.pose);
        float handX = Mathf.lerp(3.6f, -2.8f, rt.pose);
        float handY = 1.6f + Mathf.sin(rt.pose * Mathf.PI) * 2.5f;

        if(rt.charging){
            float ch = 1f - Mathf.clamp(rt.chargeTimer / DOUBLE_SLASH_CHARGE_TICKS);
            float dir = rt.pose > 0.5f ? 1f : -1f;
            swordRot += dir * 20f * ch + Mathf.range(1.0f * ch);
        }else if(rt.swinging){
            float p = rt.swingProg;
            if(p < 0.24f){
                float ant = Interp.pow2Out.apply(p / 0.24f);
                float dir = rt.swingLeftToRight ? 1f : -1f;
                swordRot += dir * 24f * ant;
                handX -= dir * 0.5f * ant;
                handY -= 0.7f * ant;
            }
        }else{
            swordRot += -gaitWave * Mathf.lerp(4.5f, 8f, sprintBlend) - sprintBlend * 6f + idleSway * 3.2f;
            handY += idleSway * 0.25f;
        }

        float drawX = unit.x + Angles.trnsx(baseRot, handX, handY);
        float drawY = unit.y + Angles.trnsy(baseRot, handX, handY);
        float sw = swordArmRegion.width * swordArmRegion.scl();
        float sh = swordArmRegion.height * swordArmRegion.scl();

        if(swordArmOutlineRegion != null && swordArmOutlineRegion.found()){
            type.applyOutlineColor(unit);
            Draw.rect(swordArmOutlineRegion, drawX, drawY,
                swordArmOutlineRegion.width * swordArmOutlineRegion.scl(),
                swordArmOutlineRegion.height * swordArmOutlineRegion.scl(),
                baseRot + swordRot);
        }

        type.applyColor(unit);
        Draw.rect(swordArmRegion, drawX, drawY, sw, sh, baseRot + swordRot);

        if(rt.charging){
            float pulse = 0.42f + Mathf.absin(Time.time, 2.2f, 0.38f);
            Draw.blend(Blending.additive);
            Draw.color(MeleeItems.SWORD_COLOR, Color.white, 0.40f);
            Draw.alpha(pulse);
            Draw.rect(swordArmRegion, drawX, drawY, sw * 1.04f, sh * 1.04f, baseRot + swordRot);
            Draw.blend();
        }
        Draw.color();
    }

    @Override
    public Bar createBar(Unit unit){
        SwordRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.charging ? "WINDING UP DOUBLE SLASH..."
                : rt.secondPending ? "DOUBLE SLASH!"
                : rt.hits >= DOUBLE_SLASH_HITS_REQUIRED ? "DOUBLE SLASH READY!"
                : "Double Slash: " + rt.hits + "/" + DOUBLE_SLASH_HITS_REQUIRED,
            () -> (rt.charging || rt.hits >= DOUBLE_SLASH_HITS_REQUIRED) ? MeleeItems.SWORD_COLOR : unit.team.color,
            () -> rt.charging
                ? 1f - Mathf.clamp(rt.chargeTimer / DOUBLE_SLASH_CHARGE_TICKS)
                : Mathf.clamp((float)rt.hits / DOUBLE_SLASH_HITS_REQUIRED)
        );
    }

    private static Color getMixColor(Unit unit){
        return Tmp.c1.set(MeleeItems.SWORD_COLOR).lerp(unit.team.color, 0.38f).cpy();
    }

    private static Effect createSwordCrescentEffect(boolean flipped){
        return new Effect(16f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float sign = flipped ? -1f : 1f;
            float baseR = 17f + prog * 7f;
            float arcSpan = 112f;
            float headOff = sign * Mathf.lerp(-60f, 68f, prog);

            int segs = 7;
            Draw.blend(Blending.additive);

            Draw.color(e.color, MeleeItems.SWORD_COLOR, 0.45f);
            Draw.alpha(alpha * 0.78f);
            drawTaperedCrescent(e.x, e.y, e.rotation, baseR, 5.2f * alpha, headOff, -sign * arcSpan, segs);

            Draw.color(Color.white, e.color, 0.25f);
            Draw.alpha(alpha * 0.95f);
            drawTaperedCrescent(e.x, e.y, e.rotation, baseR + 1.4f, 2.2f * alpha, headOff + sign * 4f, -sign * arcSpan * 0.86f, segs);

            Draw.blend();
            Draw.color();
        }).layer(Layer.effect);
    }

    private static void drawTaperedCrescent(float cx, float cy, float baseRot, float r, float maxThickness, float headOffsetDeg, float sweepSpanDeg, int segs){
        for(int i = 0; i < segs; i++){
            float f0 = (float)i / segs;
            float f1 = (float)(i + 1) / segs;
            float a0 = baseRot + headOffsetDeg + sweepSpanDeg * f0;
            float a1 = baseRot + headOffsetDeg + sweepSpanDeg * f1;

            float w0 = Mathf.sin(f0 * Mathf.PI) * maxThickness;
            float w1 = Mathf.sin(f1 * Mathf.PI) * maxThickness;

            float x1 = cx + Angles.trnsx(a0, r - w0 * 0.5f);
            float y1 = cy + Angles.trnsy(a0, r - w0 * 0.5f);
            float x2 = cx + Angles.trnsx(a0, r + w0 * 0.5f);
            float y2 = cy + Angles.trnsy(a0, r + w0 * 0.5f);
            float x3 = cx + Angles.trnsx(a1, r + w1 * 0.5f);
            float y3 = cy + Angles.trnsy(a1, r + w1 * 0.5f);
            float x4 = cx + Angles.trnsx(a1, r - w1 * 0.5f);
            float y4 = cy + Angles.trnsy(a1, r - w1 * 0.5f);

            Fill.quad(x1, y1, x2, y2, x3, y3, x4, y4);
        }
    }

    private static Effect createAirSlashEffect(boolean flipped){
        return new Effect(22f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float startDist = 7f;
            float endDist = 37f;

            if(airSlashRegion != null && airSlashRegion.found()){
                float rawMax = Math.max(airSlashRegion.width * airSlashRegion.scl(), airSlashRegion.height * airSlashRegion.scl());
                float baseScale = 38f / Math.max(6f, rawMax);

                for(int t = 4; t >= 1; t--){
                    float tf = Math.max(0f, prog - t * 0.12f);
                    float tDist = Mathf.lerp(startDist, endDist, tf);
                    float tx = e.x + Angles.trnsx(e.rotation, tDist);
                    float ty = e.y + Angles.trnsy(e.rotation, tDist);
                    float tScale = baseScale * (0.72f + tf * 0.45f) * (1f - t * 0.06f);
                    float tw = airSlashRegion.width * airSlashRegion.scl() * tScale * (flipped ? -1f : 1f);
                    float th = airSlashRegion.height * airSlashRegion.scl() * tScale;

                    Draw.color(e.color, MeleeItems.SWORD_COLOR, 0.45f);
                    Draw.alpha(alpha * (0.32f / t));
                    Draw.rect(airSlashRegion, tx, ty, tw, th, e.rotation - 90f);
                }

                float mainDist = Mathf.lerp(startDist, endDist, prog);
                float ax = e.x + Angles.trnsx(e.rotation, mainDist);
                float ay = e.y + Angles.trnsy(e.rotation, mainDist);
                float scale = baseScale * (0.76f + prog * 0.48f);
                float w = airSlashRegion.width * airSlashRegion.scl() * scale * (flipped ? -1f : 1f);
                float h = airSlashRegion.height * airSlashRegion.scl() * scale;

                Draw.color(e.color, Color.white, 0.30f);
                Draw.alpha(alpha * 0.95f);
                Draw.rect(airSlashRegion, ax, ay, w, h, e.rotation - 90f);
            }else{
                float ax = e.x + Angles.trnsx(e.rotation, Mathf.lerp(startDist, endDist, prog));
                float ay = e.y + Angles.trnsy(e.rotation, Mathf.lerp(startDist, endDist, prog));
                Draw.color(e.color, Color.white, 0.35f);
                Draw.alpha(alpha * 0.85f);
                Lines.stroke(3.2f * alpha);
                Lines.arc(ax, ay, 14f + prog * 14f, 0.40f, e.rotation - 72f);
            }
            Draw.color();
        }).layer(Layer.effect + 0.05f);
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
        slashSound = loadSoundOgg("slash");
        airSlashSound = loadSoundOgg("airSlash", "air-slash", "airslash");
        windupAirSlashSound = loadSoundOgg("windupAirSlash", "windup-air-slash", "windupairslash");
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

    private static SwordRuntime getRuntime(int id){
        SwordRuntime rt = runtimes.get(id);
        if(rt == null){
            rt = new SwordRuntime();
            runtimes.put(id, rt);
        }
        return rt;
    }

    private static class SwordRuntime{
        int hits = 0;
        boolean justStruck = false;
        float pose = 0f;
        boolean swinging = false;
        boolean swingLeftToRight = false;
        float swingProg = 0f;
        float swingAngle = 0f;
        float idleResetTimer = 0f;
        boolean crescentSpawned = false;
        boolean charging = false;
        float chargeTimer = 0f;
        int flashStep = 0;
        boolean secondPending = false;
        float flipTimer = 0f;
        float doubleSlashAngle = 0f;
        boolean doubleSlashActiveAnim = false;

        void reset(){
            hits = 0;
            justStruck = false;
            pose = 0f;
            swinging = false;
            swingLeftToRight = false;
            swingProg = 0f;
            swingAngle = 0f;
            idleResetTimer = 0f;
            crescentSpawned = false;
            charging = false;
            chargeTimer = 0f;
            flashStep = 0;
            secondPending = false;
            flipTimer = 0f;
            doubleSlashAngle = 0f;
            doubleSlashActiveAnim = false;
        }
    }
                                                   } 
