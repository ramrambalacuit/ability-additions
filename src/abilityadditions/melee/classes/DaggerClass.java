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
import mindustry.game.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.ui.*;

public class DaggerClass extends MeleeWeaponClass{

    public static final DaggerClass INSTANCE = new DaggerClass();

    private static final int SMOKE_HITS_REQUIRED = 20;
    private static final float INVIS_NO_HIT_TICKS = 180f;
    private static final float REVEAL_LOCKOUT_TICKS = 600f;
    private static final float SMOKE_RETREAT_TICKS = 300f;
    private static final float PAIR_INTERVAL = 7.5f;
    private static final float COMBO_PAUSE = 21f;
    private static final float HIT_STEP_ANIM_TICKS = 11f;

    public static Effect quickSlashEffect;
    public static Effect smokePuffEffect;

    public static Sound quickSlashSound = Sounds.none;
    public static Sound smokeBombSound = Sounds.none;
    private static boolean soundsLoaded = false;

    public TextureRegion daggerFrontRegion;
    public TextureRegion daggerFrontOutlineRegion;
    public TextureRegion daggerBackRegion;
    public TextureRegion daggerBackOutlineRegion;

    private final MeleeType daggerSlash;
    private final IntMap<DaggerRuntime> runtimes = new IntMap<>();
    private boolean resetHooked = false;

    public DaggerClass(){
        id = "dagger-t1";
        displayName = "Dagger";
        itemName = "dagger-class-t1";
        themeColor = Color.valueOf("9D00EB");
        healthMultiplier = 1.00f;

        classBuff = new StatusEffect("ixen-dagger-buff"){{
            speedMultiplier = 1.18f;
            show = false;
        }};

        quickSlashEffect = new Effect(11f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Draw.color(e.color, Color.white, 0.25f);
            Draw.alpha(alpha * 0.85f);
            Lines.stroke(2.0f * alpha);
            Lines.arc(e.x, e.y, 11f + prog * 9f, 0.24f, e.rotation - 44f);
            Draw.color();
        }).layer(Layer.effect);

        smokePuffEffect = new Effect(38f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Angles.randLenVectors(e.id, 14, 5f + prog * 22f, (rx, ry) -> {
                Draw.color(Color.gray, Pal.darkishGray, 0.45f);
                Draw.alpha(alpha * 0.72f);
                Fill.circle(e.x + rx, e.y + ry, (4.8f - prog * 1.4f) * e.fout() + 1.1f);
            });
            Draw.color(Color.darkGray);
            Draw.alpha(alpha * 0.55f);
            Lines.stroke(2.2f * alpha);
            Lines.circle(e.x, e.y, 7f + prog * 20f);
            Draw.color();
        }).layer(Layer.debris);

        daggerSlash = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 22f;
            arcAngle = 95f;
            damage = 28f;
            buildingDamageMultiplier = 0.85f;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 0f;
            hitEffect = Fx.hitBulletColor;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 175f;
            meleeEdgeReach = 15f;
            desiredEdgeDist = 3.5f;
            tooCloseEdgeDist = 1.8f;
            walkStartEdgeDist = 80f;
            sprintResumeEdgeDist = 96f;
            lungeMinEdgeDist = 26f;
            lungeMaxEdgeDist = 60f;
            lungeBurstSpeed = 4.6f;
            lungeBurstTicks = 7f;
            lungeCooldownDuration = 180f;
            canSprint = false;
            canLunge = true;
            canZigzag = true;
            zigzagSpeed = 0.34f;
            spacingImperfection = 1.1f;
            sightEvasion = true;

            canDashCheck = u -> {
                DaggerRuntime rt = runtimes.get(u.id);
                return rt != null && rt.invisible;
            };
            retreatCheck = u -> {
                DaggerRuntime rt = runtimes.get(u.id);
                return rt != null && rt.retreatTimer > 0f;
            };
            onLungeStart = u -> Ixen.emitTrailSmoke(u);
            onLungeStrike = (u, ang) -> {
                DaggerRuntime rt = getRuntime(u.id);
                if(!rt.invisible) return;
                rt.invisible = false;
                rt.noDirectHitTimer = 0f;
                daggerSlash.damage = 44f;
                daggerSlash.accentColor = u.team.color;
                int hits = daggerSlash.execute(u, u.x, u.y, ang);
                daggerSlash.damage = 28f;
                quickSlashEffect.at(u.x, u.y, ang, themeColor);
                playSound(quickSlashSound, u.x, u.y, Mathf.random(1.0f, 1.14f), 0.72f);
                if(hits > 0){
                    rt.smokeHits = Math.min(SMOKE_HITS_REQUIRED, rt.smokeHits + 1);
                }
            };
        }};
    }

    @Override
    public void loadRegions(String unitName){
        resolveSounds();
        daggerFrontRegion = findFirstRegion(unitName + "-dagger-front", "ability-additions-ixen-dagger-front", "ixen-dagger-front");
        daggerFrontOutlineRegion = findFirstRegion(unitName + "-dagger-front-outline", "ability-additions-ixen-dagger-front-outline", "ixen-dagger-front-outline");
        daggerBackRegion = findFirstRegion(unitName + "-dagger-back", "ability-additions-ixen-dagger-back", "ixen-dagger-back");
        daggerBackOutlineRegion = findFirstRegion(unitName + "-dagger-back-outline", "ability-additions-ixen-dagger-back-outline", "ixen-dagger-back-outline");

        if(!resetHooked){
            resetHooked = true;
            Events.on(EventType.ResetEvent.class, e -> runtimes.clear());
        }
    }

    @Override
    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(daggerFrontRegion != null && daggerFrontRegion.found()){
            out.add(daggerFrontRegion);
        }
        if(daggerBackRegion != null && daggerBackRegion.found()){
            out.add(daggerBackRegion);
        }
    }

    @Override
    public void onEquip(Unit unit){
        DaggerRuntime rt = getRuntime(unit.id);
        rt.reset();
    }

    @Override
    public void onUnequip(Unit unit){
        runtimes.remove(unit.id);
        if(unit.mounts != null && unit.mounts.length > 0){
            unit.mounts[0].reload = 20f;
        }
    }

    @Override
    public boolean isInvisible(Unit unit){
        DaggerRuntime rt = runtimes.get(unit.id);
        return rt != null && rt.invisible;
    }

    @Override
    public boolean isTargetable(Unit unit, Team targeter){
        DaggerRuntime rt = runtimes.get(unit.id);
        if(rt != null && rt.invisible && unit.team != targeter){
            return false;
        }
        return true;
    }

    @Override
    public void onDirectHit(Unit unit, @Nullable Bullet bullet){
        if(bullet == null || bullet.team == unit.team) return;
        DaggerRuntime rt = getRuntime(unit.id);
        rt.noDirectHitTimer = 0f;
        if(rt.invisible){
            rt.continuousDamageTimer += 12f;
            if(rt.continuousDamageTimer >= 600f){
                rt.invisible = false;
                rt.continuousDamageTimer = 0f;
                rt.invisDisabledTimer = REVEAL_LOCKOUT_TICKS;
            }
        }
    }

    @Override
    public void onUpdate(Unit unit){
        DaggerRuntime rt = getRuntime(unit.id);

        if(rt.justStruck){
            rt.justStruck = false;
            if(unit.mounts != null && unit.mounts.length > 0){
                unit.mounts[0].reload = rt.nextReload;
            }
        }

        if(rt.pairAnim > 0f){
            rt.pairAnim = Math.max(0f, rt.pairAnim - Time.delta / HIT_STEP_ANIM_TICKS);
        }
        if(rt.smokeAnim > 0f){
            rt.smokeAnim = Math.max(0f, rt.smokeAnim - Time.delta / 18f);
        }
        if(rt.retreatTimer > 0f){
            rt.retreatTimer = Math.max(0f, rt.retreatTimer - Time.delta);
        }

        if(rt.invisDisabledTimer > 0f){
            rt.invisDisabledTimer = Math.max(0f, rt.invisDisabledTimer - Time.delta);
            rt.noDirectHitTimer = 0f;
        }else if(!rt.invisible){
            rt.noDirectHitTimer += Time.delta;
            if(rt.noDirectHitTimer >= INVIS_NO_HIT_TICKS){
                rt.invisible = true;
                rt.continuousDamageTimer = 0f;
            }
        }else{
            rt.continuousDamageTimer = Math.max(0f, rt.continuousDamageTimer - Time.delta * 0.25f);
        }

        if(rt.comboResetTimer > 0f){
            rt.comboResetTimer = Math.max(0f, rt.comboResetTimer - Time.delta);
            if(rt.comboResetTimer <= 0f){
                rt.comboIndex = 0;
            }
        }
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, Weapon weapon){
        DaggerRuntime rt = getRuntime(unit.id);

        if(rt.smokeHits >= SMOKE_HITS_REQUIRED){
            rt.smokeHits = 0;
            rt.smokeAnim = 1f;
            rt.invisible = true;
            rt.noDirectHitTimer = INVIS_NO_HIT_TICKS;
            rt.invisDisabledTimer = 0f;
            rt.continuousDamageTimer = 0f;
            rt.retreatTimer = SMOKE_RETREAT_TICKS;

            smokePuffEffect.at(unit.x, unit.y, angle, themeColor);
            playSound(smokeBombSound, unit.x, unit.y, Mathf.random(0.95f, 1.05f), 0.90f);

            if(unit.controller() instanceof MeleeCommandAI ai){
                ai.triggerCustomDash(angle + 180f, 5.4f, 6f, (u, dir) ->
                    smokePuffEffect.at(u.x, u.y, dir, themeColor));
            }
            rt.nextReload = PAIR_INTERVAL;
            rt.justStruck = true;
            return;
        }

        boolean ambush = rt.invisible;
        if(ambush){
            rt.invisible = false;
            rt.noDirectHitTimer = 0f;
        }

        int step = rt.comboIndex;
        rt.comboIndex = (rt.comboIndex + 1) % 6;
        rt.comboResetTimer = 72f;
        rt.activePair = (step / 2) + 1;
        rt.activeSecondInPair = (step % 2) == 1;
        rt.pairAnim = 1f;

        daggerSlash.damage = ambush ? 46f : (step == 5 ? 36f : 28f);
        daggerSlash.accentColor = unit.team.color;
        int hits = daggerSlash.execute(unit, unit.x, unit.y, angle);
        daggerSlash.damage = 28f;

        float sweepAng = angle + (rt.activeSecondInPair ? -14f : 14f);
        quickSlashEffect.at(unit.x, unit.y, sweepAng, themeColor);
        playSound(quickSlashSound, unit.x, unit.y,
            rt.activeSecondInPair ? Mathf.random(1.06f, 1.18f) : Mathf.random(0.94f, 1.04f), 0.72f);

        if(hits > 0){
            rt.smokeHits = Math.min(SMOKE_HITS_REQUIRED, rt.smokeHits + 1);
        }

        rt.nextReload = rt.activeSecondInPair ? COMBO_PAUSE : PAIR_INTERVAL;
        rt.justStruck = true;
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        DaggerRuntime rt = runtimes.get(unit.id);
        if(rt == null) return gaitWave * 5f;
        if(rt.pairAnim > 0f && rt.activePair == 3){
            float curve = Mathf.sin(rt.pairAnim * Mathf.PI);
            return rt.activeSecondInPair ? 28f * curve : -26f * curve;
        }
        if(rt.pairAnim > 0f){
            float curve = Mathf.sin(rt.pairAnim * Mathf.PI);
            return rt.activeSecondInPair ? 14f * curve : -12f * curve;
        }
        return gaitWave * 5f;
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(Ixen.armRegion == null || !Ixen.armRegion.found()) return;

        DaggerRuntime rt = runtimes.get(unit.id);
        float baseRot = unit.rotation - 90f;
        float invis = rt != null && rt.invisible ? 1f : 0f;
        float alpha = Mathf.lerp(1f, 0.28f, invis);

        DaggerPose pose = computePairPose(rt, gaitWave, idleSway, invis);

        // Left is always Front Grip (ixen-dagger-front), Right is always Reverse Grip (ixen-dagger-back)
        drawSingleDagger(unit, type, baseRot, -1, pose.leftArmX, pose.leftArmY, pose.leftArmDeg,
            pose.leftDagX, pose.leftDagY, pose.leftDagDeg, true, alpha);

        drawSingleDagger(unit, type, baseRot, 1, pose.rightArmX, pose.rightArmY, pose.rightArmDeg,
            pose.rightDagX, pose.rightDagY, pose.rightDagDeg, false, alpha);
    }

    private DaggerPose computePairPose(@Nullable DaggerRuntime rt, float gaitWave, float idleSway, float invis){
        DaggerPose p = new DaggerPose();

        float walkL = -gaitWave * 1.15f;
        float walkR = gaitWave * 1.15f;
        float crouchPull = -0.8f * invis;

        p.leftArmX = -3.2f;
        p.leftArmY = 1.4f + walkL + crouchPull;
        p.leftArmDeg = -14f + idleSway * 1.8f;
        p.leftDagX = p.leftArmX - 0.6f;
        p.leftDagY = p.leftArmY + 3.2f;
        p.leftDagDeg = p.leftArmDeg;

        p.rightArmX = 3.2f;
        p.rightArmY = 1.4f + walkR + crouchPull;
        p.rightArmDeg = 14f - idleSway * 1.8f;
        p.rightDagX = p.rightArmX + 0.6f;
        p.rightDagY = p.rightArmY + 3.2f;
        p.rightDagDeg = p.rightArmDeg;

        if(rt == null) return p;

        if(rt.smokeAnim > 0f){
            float s = Mathf.sin(rt.smokeAnim * Mathf.PI);
            p.leftArmX = -4.2f - s * 1.4f;
            p.leftArmY = 0.6f - s * 1.0f;
            p.leftArmDeg = -34f * s;
            p.leftDagX = p.leftArmX - 0.5f;
            p.leftDagY = p.leftArmY + 2.6f;
            p.leftDagDeg = p.leftArmDeg;

            p.rightArmX = 4.2f + s * 1.4f;
            p.rightArmY = 0.6f - s * 1.0f;
            p.rightArmDeg = 34f * s;
            p.rightDagX = p.rightArmX + 0.5f;
            p.rightDagY = p.rightArmY + 2.6f;
            p.rightDagDeg = p.rightArmDeg;
            return p;
        }

        if(rt.pairAnim <= 0f) return p;

        float prog = 1f - rt.pairAnim;
        float snap = Interp.pow2Out.apply(Mathf.clamp(prog / 0.55f));
        float easeBack = prog > 0.55f ? Interp.pow2In.apply((prog - 0.55f) / 0.45f) : 0f;
        float thrust = snap * (1f - easeBack);

        int pair = rt.activePair;
        boolean second = rt.activeSecondInPair;

        if(pair == 1){
            if(!second){
                // Pair 1-1: Left forward stab
                p.leftArmX = Mathf.lerp(-3.2f, -1.6f, thrust);
                p.leftArmY = 1.6f + thrust * 6.4f;
                p.leftArmDeg = Mathf.lerp(-14f, -6f, thrust);
                p.leftDagX = p.leftArmX + Angles.trnsx(p.leftArmDeg + 90f, 3.3f);
                p.leftDagY = p.leftArmY + Angles.trnsy(p.leftArmDeg + 90f, 3.3f);
                p.leftDagDeg = p.leftArmDeg;
            }else{
                // Pair 1-2: Right reverse sweep
                p.rightArmX = Mathf.lerp(4.2f, -1.2f, snap) * (1f - easeBack * 0.5f);
                p.rightArmY = 2.0f + thrust * 4.4f;
                p.rightArmDeg = Mathf.lerp(-18f, 44f, snap);
                p.rightDagX = p.rightArmX + Angles.trnsx(p.rightArmDeg + 90f, 3.1f);
                p.rightDagY = p.rightArmY + Angles.trnsy(p.rightArmDeg + 90f, 3.1f);
                p.rightDagDeg = p.rightArmDeg;
            }
        }else if(pair == 2){
            if(!second){
                // Pair 2-1: Right reverse cross slash
                p.rightArmX = Mathf.lerp(4.4f, -1.6f, snap);
                p.rightArmY = 1.8f + thrust * 5.2f;
                p.rightArmDeg = Mathf.lerp(-26f, 44f, snap);
                p.rightDagX = p.rightArmX + Angles.trnsx(p.rightArmDeg + 90f, 3.2f);
                p.rightDagY = p.rightArmY + Angles.trnsy(p.rightArmDeg + 90f, 3.2f);
                p.rightDagDeg = p.rightArmDeg;
            }else{
                // Pair 2-2: Left forward cross slash
                p.leftArmX = Mathf.lerp(-4.4f, 1.6f, snap);
                p.leftArmY = 1.8f + thrust * 5.2f;
                p.leftArmDeg = Mathf.lerp(28f, -42f, snap);
                p.leftDagX = p.leftArmX + Angles.trnsx(p.leftArmDeg + 90f, 3.2f);
                p.leftDagY = p.leftArmY + Angles.trnsy(p.leftArmDeg + 90f, 3.2f);
                p.leftDagDeg = p.leftArmDeg;
            }
        }else{
            if(!second){
                // Pair 3-1: Left forward lunge slash with body twist
                p.leftArmX = Mathf.lerp(-4.6f, 1.8f, snap);
                p.leftArmY = 2.0f + thrust * 6.0f;
                p.leftArmDeg = Mathf.lerp(34f, -48f, snap);
                p.leftDagX = p.leftArmX + Angles.trnsx(p.leftArmDeg + 90f, 3.4f);
                p.leftDagY = p.leftArmY + Angles.trnsy(p.leftArmDeg + 90f, 3.4f);
                p.leftDagDeg = p.leftArmDeg;
            }else{
                // Pair 3-2: Right reverse heavy follow-up with body twist
                p.rightArmX = Mathf.lerp(4.6f, -2.0f, snap);
                p.rightArmY = 2.0f + thrust * 5.8f;
                p.rightArmDeg = Mathf.lerp(-28f, 48f, snap);
                p.rightDagX = p.rightArmX + Angles.trnsx(p.rightArmDeg + 90f, 3.3f);
                p.rightDagY = p.rightArmY + Angles.trnsy(p.rightArmDeg + 90f, 3.3f);
                p.rightDagDeg = p.rightArmDeg;
            }
        }

        return p;
    }

    private void drawSingleDagger(Unit unit, UnitType type, float baseRot, int sideSign,
                                  float armLx, float armLy, float armDeltaDeg,
                                  float dagLx, float dagLy, float dagAngDeg,
                                  boolean forwardGrip, float alpha){

        float armX = unit.x + Angles.trnsx(baseRot, armLx, armLy);
        float armY = unit.y + Angles.trnsy(baseRot, armLx, armLy);
        float armRot = baseRot + armDeltaDeg;

        float dagX = unit.x + Angles.trnsx(baseRot, dagLx, dagLy);
        float dagY = unit.y + Angles.trnsy(baseRot, dagLx, dagLy);
        float dagRot = baseRot + dagAngDeg;

        TextureRegion dagReg = forwardGrip ? daggerFrontRegion : daggerBackRegion;
        TextureRegion dagOut = forwardGrip ? daggerFrontOutlineRegion : daggerBackOutlineRegion;

        if(dagReg != null && dagReg.found()){
            if(dagOut != null && dagOut.found()){
                type.applyOutlineColor(unit);
                if(alpha < 0.99f) Draw.alpha(alpha);
                Draw.rect(dagOut, dagX, dagY,
                    dagOut.width * dagOut.scl() * sideSign,
                    dagOut.height * dagOut.scl(), dagRot);
            }
            type.applyColor(unit);
            if(alpha < 0.99f) Draw.alpha(alpha);
            Draw.rect(dagReg, dagX, dagY,
                dagReg.width * dagReg.scl() * sideSign,
                dagReg.height * dagReg.scl(), dagRot);
        }

        if(Ixen.armOutlineRegion != null && Ixen.armOutlineRegion.found()){
            type.applyOutlineColor(unit);
            if(alpha < 0.99f) Draw.alpha(alpha);
            Draw.rect(Ixen.armOutlineRegion, armX, armY,
                Ixen.armOutlineRegion.width * Ixen.armOutlineRegion.scl() * sideSign,
                Ixen.armOutlineRegion.height * Ixen.armOutlineRegion.scl(), armRot);
        }
        type.applyColor(unit);
        if(alpha < 0.99f) Draw.alpha(alpha);
        Draw.rect(Ixen.armRegion, armX, armY,
            Ixen.armRegion.width * Ixen.armRegion.scl() * sideSign,
            Ixen.armRegion.height * Ixen.armRegion.scl(), armRot);
        Draw.color();
    }

    @Override
    public Bar createBar(Unit unit){
        DaggerRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.retreatTimer > 0f
                ? "SMOKE RETREAT (" + Mathf.ceil(rt.retreatTimer / 60f) + "s)"
                : (rt.smokeHits >= SMOKE_HITS_REQUIRED
                    ? "SMOKE BOMB READY!"
                    : (rt.invisible
                        ? "INVISIBLE  |  Smoke: " + rt.smokeHits + "/" + SMOKE_HITS_REQUIRED
                        : "Smoke Bomb: " + rt.smokeHits + "/" + SMOKE_HITS_REQUIRED)),
            () -> rt.invisible ? themeColor : (rt.smokeHits >= SMOKE_HITS_REQUIRED ? Pal.accent : unit.team.color),
            () -> Mathf.clamp((float)rt.smokeHits / SMOKE_HITS_REQUIRED)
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
        quickSlashSound = loadSoundOgg("quickSlash");
        smokeBombSound = loadSoundOgg("smokeBomb");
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

    private DaggerRuntime getRuntime(int id){
        DaggerRuntime rt = runtimes.get(id);
        if(rt == null){
            rt = new DaggerRuntime();
            runtimes.put(id, rt);
        }
        return rt;
    }

    private static class DaggerPose{
        float leftArmX, leftArmY, leftArmDeg, leftDagX, leftDagY, leftDagDeg;
        float rightArmX, rightArmY, rightArmDeg, rightDagX, rightDagY, rightDagDeg;
    }

    private static class DaggerRuntime{
        int comboIndex = 0;
        int activePair = 0;
        boolean activeSecondInPair = false;
        float pairAnim = 0f;
        float comboResetTimer = 0f;
        int smokeHits = 0;
        float smokeAnim = 0f;
        float retreatTimer = 0f;

        boolean invisible = false;
        float noDirectHitTimer = 0f;
        float continuousDamageTimer = 0f;
        float invisDisabledTimer = 0f;

        float nextReload = PAIR_INTERVAL;
        boolean justStruck = false;

        void reset(){
            comboIndex = 0;
            activePair = 0;
            activeSecondInPair = false;
            pairAnim = 0f;
            comboResetTimer = 0f;
            smokeHits = 0;
            smokeAnim = 0f;
            retreatTimer = 0f;
            invisible = false;
            noDirectHitTimer = 0f;
            continuousDamageTimer = 0f;
            invisDisabledTimer = 0f;
            nextReload = PAIR_INTERVAL;
            justStruck = false;
        }
    }
                }
