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

    private static final float HAMMER_M1_RELOAD = 52f;
    private static final int SLAM_HITS_REQUIRED = 4;
    private static final float SLAM_CHARGE_TICKS = 42f;

    public static StatusEffect hammerStun;

    public static Effect hammerSwingEffect;
    public static Effect hammerSlamEffect;
    public static Effect hammerChargeEffect;

    public static TextureRegion hammerRegion;
    public static TextureRegion hammerOutlineRegion;
    public static TextureRegion hammerSlamRegion;
    public static TextureRegion hammerSlamOutlineRegion;
    private static boolean outlineLookedUp = false;

    public static Sound hammerSwingSound = Sounds.none;
    public static Sound hammerSlamSound = Sounds.none;
    private static boolean soundsLoaded = false;
    private static boolean eventsHooked = false;

    public static MeleeType hammerSwingStrike;
    public static MeleeType hammerSlamStrike;

    private static final IntMap<HammerRuntime> runtimes = new IntMap<>();

    public HammerClass(){
        super("hammer-t1", "Hammer Class (T1)", MeleeItems.HAMMER_COLOR);
        healthMultiplier = 1.45f;
        reloadLimit = HAMMER_M1_RELOAD;
    }

    @Override
    public void load(){
        classItem = MeleeItems.hammerClassT1;

        classBuff = new StatusEffect("ixen-hammer-class"){{
            healthMultiplier = 1.45f;
            speedMultiplier = 0.85f;
            color = MeleeItems.HAMMER_COLOR;
            show = true;
        }};

        hammerStun = new StatusEffect("ixen-hammer-stun"){{
            disarm = true;
            speedMultiplier = 0.04f;
            reloadMultiplier = 0.04f;
            color = MeleeItems.HAMMER_COLOR;
            show = true;
        }};

        hammerSwingEffect = new Effect(18f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float r = 18f + prog * 10f;
            Draw.color(e.color, MeleeItems.HAMMER_COLOR, 0.45f);
            Draw.alpha(alpha * 0.80f);
            Lines.stroke(4.2f * alpha);
            Lines.arc(e.x, e.y, r, 0.36f, e.rotation - 65f);
            Draw.color(Color.white, e.color, 0.30f);
            Draw.alpha(alpha * 0.90f);
            Lines.stroke(1.8f * alpha);
            Lines.arc(e.x, e.y, r + 2f, 0.30f, e.rotation - 54f);
            Draw.color();
        }).layer(Layer.effect);

        hammerSlamEffect = new Effect(28f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float r1 = 10f + prog * 34f;
            float r2 = 6f + prog * 22f;

            Draw.color(e.color, MeleeItems.HAMMER_COLOR, 0.55f);
            Draw.alpha(alpha * 0.82f);
            Lines.stroke(4.5f * alpha);
            Lines.circle(e.x, e.y, r1);

            Draw.color(Color.white, MeleeItems.HAMMER_COLOR, 0.35f);
            Draw.alpha(alpha * 0.90f);
            Lines.stroke(2.4f * alpha);
            Lines.circle(e.x, e.y, r2);

            for(int i = 0; i < 8; i++){
                float a = i * 45f + (e.id % 13) * 4f;
                float dist = 8f + prog * 24f;
                Fill.circle(e.x + Angles.trnsx(a, dist), e.y + Angles.trnsy(a, dist), 2.2f * alpha);
            }
            Draw.color();
        }).layer(Layer.effect + 0.04f);

        hammerChargeEffect = new Effect(18f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            Draw.color(MeleeItems.HAMMER_COLOR, Color.white, 0.4f);
            Draw.alpha(alpha * 0.78f);
            Lines.stroke(2.2f * alpha);
            Lines.circle(e.x, e.y, 18f - prog * 11f);
            Draw.color();
        }).layer(Layer.effect + 0.02f);

        hammerSwingStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 38f;
            arcAngle = 125f;
            damage = 96f;
            buildingDamageMultiplier = 1.6f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 4.0f;
            shake = 1.2f;
            hitEffect = Fx.hitBulletColor;
        }};

        hammerSlamStrike = new MeleeType(){{
            shape = MeleeShape.SLAM;
            reach = 46f;
            halfWidth = 22f;
            damage = 148f;
            buildingDamageMultiplier = 2.0f;
            pierceArmor = true;
            maxTargets = 8;
            hitGround = true;
            hitAir = false;
            knockback = 6.2f;
            shake = 3.2f;
            hitStatus = hammerStun;
            hitStatusDuration = 75f;
            hitEffect = Fx.flakExplosion;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = 25f;
            desiredEdgeDist = 10f;
            tooCloseEdgeDist = 6f;
            walkStartEdgeDist = 92f;
            sprintResumeEdgeDist = 106f;
            lungeMinEdgeDist = 30f;
            lungeMaxEdgeDist = 52f;
            lungeBurstSpeed = 3.6f;
            lungeBurstTicks = 6f;
            lungeCooldownDuration = 480f;
            canZigzag = false;
            spacingImperfection = 1.4f;
            onLungeStart = u -> {
                Ixen.emitTrailSmoke(u);
                HammerRuntime rt = getRuntime(u.id);
                rt.swingDir = -rt.swingDir;
                rt.swingAnim = 1f;
            };
            onLungeStrike = (u, ang) -> {
                HammerRuntime rt = getRuntime(u.id);
                Color mixCol = getMixColor(u);
                hammerSwingStrike.accentColor = mixCol;
                int hits = hammerSwingStrike.execute(u, u.x, u.y, ang);
                hammerSwingEffect.at(u.x, u.y, ang, mixCol);
                playSound(getSwingSound(), u.x, u.y, Mathf.random(0.84f, 0.94f), 0.92f);
                if(hits > 0){
                    rt.hits = Math.min(SLAM_HITS_REQUIRED, rt.hits + 1);
                }
            };
        }};
    }

    public void loadRegions(String unitName){
        hammerRegion = findFirstRegion(unitName + "-hammer", "ability-additions-ixen-hammer", "ixen-hammer");
        hammerOutlineRegion = findFirstRegion(unitName + "-hammer-outline", "ability-additions-ixen-hammer-outline", "ixen-hammer-outline");
        hammerSlamRegion = findFirstRegion(
            unitName + "-hammer-slam", "ability-additions-ixen-hammer-slam", "ixen-hammer-slam",
            unitName + "-hammer-ability", "ability-additions-ixen-hammer-ability", "ixen-hammer-ability"
        );
        hammerSlamOutlineRegion = findFirstRegion(
            unitName + "-hammer-slam-outline", "ability-additions-ixen-hammer-slam-outline", "ixen-hammer-slam-outline",
            unitName + "-hammer-ability-outline", "ability-additions-ixen-hammer-ability-outline", "ixen-hammer-ability-outline"
        );
        outlineLookedUp = false;
    }

    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(hammerRegion != null && hammerRegion.found()) out.add(hammerRegion);
        if(hammerSlamRegion != null && hammerSlamRegion.found()) out.add(hammerSlamRegion);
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
        runtimes.remove(unit.id);
    }

    @Override
    public boolean pausesMovement(Unit unit){
        HammerRuntime rt = runtimes.get(unit.id);
        return rt != null && rt.slamCharging;
    }

    @Override
    public void onUpdate(Unit unit){
        HammerRuntime rt = getRuntime(unit.id);

        if(rt.justStruck){
            rt.justStruck = false;
            if(unit.mounts != null && unit.mounts.length > 0){
                unit.mounts[0].reload = HAMMER_M1_RELOAD;
            }
        }

        if(rt.swingAnim > 0f) rt.swingAnim = Math.max(0f, rt.swingAnim - Time.delta / 24f);
        if(rt.slamAnim > 0f) rt.slamAnim = Math.max(0f, rt.slamAnim - Time.delta / 26f);

        if(rt.slamCharging){
            rt.chargeTimer -= Time.delta;
            if(rt.chargeTimer > 10f && Mathf.chanceDelta(0.18f)){
                hammerChargeEffect.at(unit.x, unit.y);
            }
            if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null && ai.attackTarget.isAdded()){
                rt.slamAngle = unit.angleTo(ai.attackTarget);
                unit.lookAt(rt.slamAngle);
            }
            if(rt.chargeTimer <= 0f){
                rt.slamCharging = false;
                executeHeavySlam(unit, rt);
            }
        }
    }

    private void executeHeavySlam(Unit unit, HammerRuntime rt){
        Color mixCol = getMixColor(unit);
        rt.slamAnim = 1f;
        float slamX = unit.x + Angles.trnsx(rt.slamAngle, 22f);
        float slamY = unit.y + Angles.trnsy(rt.slamAngle, 22f);

        hammerSlamStrike.accentColor = mixCol;
        hammerSlamStrike.execute(unit, unit.x, unit.y, rt.slamAngle);
        hammerSlamEffect.at(slamX, slamY, rt.slamAngle, mixCol);
        playSound(getSlamSound(), slamX, slamY, Mathf.random(0.92f, 1.02f), 0.96f);
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        HammerRuntime rt = runtimes.get(unit.id);
        if(rt == null) return 0f;
        if(rt.slamCharging){
            float ch = 1f - Mathf.clamp(rt.chargeTimer / SLAM_CHARGE_TICKS);
            return -14f * ch;
        }
        if(rt.slamAnim > 0f){
            float p = 1f - rt.slamAnim;
            return p < 0.35f ? 22f * Mathf.sin((p / 0.35f) * Mathf.PI) : 0f;
        }
        if(rt.swingAnim > 0f){
            float p = 1f - rt.swingAnim;
            float dir = rt.swingDir;
            return p < 0.30f
                ? dir * -18f * (p / 0.30f)
                : dir * 28f * Mathf.sin(((p - 0.30f) / 0.70f) * Mathf.PI);
        }
        return gaitWave * 3.0f;
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, MeleeWeapon weapon){
        HammerRuntime rt = getRuntime(unit.id);
        if(rt.slamCharging) return;

        if(rt.hits >= SLAM_HITS_REQUIRED){
            rt.hits = 0;
            rt.slamCharging = true;
            rt.chargeTimer = SLAM_CHARGE_TICKS;
            rt.slamAngle = angle;
            hammerChargeEffect.at(unit.x, unit.y);
            return;
        }

        rt.justStruck = true;
        rt.swingDir = -rt.swingDir;
        rt.swingAnim = 1f;

        Color mixCol = getMixColor(unit);
        hammerSwingStrike.accentColor = mixCol;
        int hits = hammerSwingStrike.execute(unit, unit.x, unit.y, angle);
        hammerSwingEffect.at(unit.x, unit.y, angle, mixCol);
        playSound(getSwingSound(), unit.x, unit.y, Mathf.random(0.84f, 0.96f), 0.90f);

        if(hits > 0){
            rt.hits = Math.min(SLAM_HITS_REQUIRED, rt.hits + 1);
        }
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(!outlineLookedUp){
            hammerOutlineRegion = findFirstRegion(type.name + "-hammer-outline", "ability-additions-ixen-hammer-outline", "ixen-hammer-outline");
            hammerSlamOutlineRegion = findFirstRegion(
                type.name + "-hammer-slam-outline", "ability-additions-ixen-hammer-slam-outline", "ixen-hammer-slam-outline",
                type.name + "-hammer-ability-outline", "ability-additions-ixen-hammer-ability-outline", "ixen-hammer-ability-outline"
            );
            outlineLookedUp = true;
        }

        HammerRuntime rt = getRuntime(unit.id);
        float baseRot = unit.rotation - 90f;

        // PNG 150x150: Head is on LEFT (-X), green handle runs RIGHT (+X). Rot -90 points head straight FORWARD.
        float hammerX = -0.8f;
        float hammerY = 4.6f + idleSway * 0.25f;
        float hammerRot = -18f - gaitWave * Mathf.lerp(3.5f, 6.5f, sprintBlend) - sprintBlend * 8f + idleSway * 2.0f;

        // Shaft offsets along handle axis (+X in PNG) so both hands stay in front of shoulders
        float leftShaftOff = 1.2f;
        float rightShaftOff = 5.6f;

        boolean useSlamSprite = (rt.slamCharging || rt.slamAnim > 0f) && hammerSlamRegion != null && hammerSlamRegion.found();

        if(rt.slamCharging){
            float ch = 1f - Mathf.clamp(rt.chargeTimer / SLAM_CHARGE_TICKS);
            hammerRot = Mathf.lerp(hammerRot, -90f, ch);
            hammerX = Mathf.lerp(-0.8f, 0.0f, ch) + Mathf.range(0.5f * ch);
            hammerY = Mathf.lerp(4.6f, 6.2f, ch);
        }else if(rt.slamAnim > 0f){
            float p = 1f - rt.slamAnim;
            if(p < 0.25f){
                float slam = Interp.pow3Out.apply(p / 0.25f);
                hammerRot = -90f;
                hammerX = 0f;
                hammerY = Mathf.lerp(6.2f, 9.6f, slam);
            }else{
                float rec = Interp.pow2In.apply((p - 0.25f) / 0.75f);
                hammerRot = Mathf.lerp(-90f, hammerRot, rec);
                hammerX = Mathf.lerp(0f, -0.8f, rec);
                hammerY = Mathf.lerp(9.6f, 4.6f, rec);
            }
        }else if(rt.swingAnim > 0f){
            float p = 1f - rt.swingAnim;
            if(rt.swingDir > 0){
                // Forehand sweep: Left (-25) -> cock (+12) -> across front to Right (-142) -> recover
                if(p < 0.30f){
                    float w = Interp.pow2Out.apply(p / 0.30f);
                    hammerRot = Mathf.lerp(hammerRot, 12f, w);
                    hammerX = Mathf.lerp(-0.8f, -1.6f, w);
                    hammerY = Mathf.lerp(4.6f, 4.2f, w);
                }else if(p < 0.72f){
                    float s = Interp.pow3Out.apply((p - 0.30f) / 0.42f);
                    hammerRot = Mathf.lerp(12f, -142f, s);
                    hammerX = Mathf.lerp(-1.6f, 1.8f, s);
                    hammerY = 4.2f + Mathf.sin(s * Mathf.PI) * 3.0f;
                }else{
                    float r = Interp.pow2In.apply((p - 0.72f) / 0.28f);
                    hammerRot = Mathf.lerp(-142f, hammerRot, r);
                    hammerX = Mathf.lerp(1.8f, -0.8f, r);
                    hammerY = Mathf.lerp(4.2f, 4.6f, r);
                }
            }else{
                // Backhand sweep: Right (-148) -> across front to Left (-24) -> recover
                if(p < 0.30f){
                    float w = Interp.pow2Out.apply(p / 0.30f);
                    hammerRot = Mathf.lerp(hammerRot, -152f, w);
                    hammerX = Mathf.lerp(-0.8f, 2.0f, w);
                    hammerY = Mathf.lerp(4.6f, 4.2f, w);
                }else if(p < 0.72f){
                    float s = Interp.pow3Out.apply((p - 0.30f) / 0.42f);
                    hammerRot = Mathf.lerp(-152f, -22f, s);
                    hammerX = Mathf.lerp(2.0f, -1.2f, s);
                    hammerY = 4.2f + Mathf.sin(s * Mathf.PI) * 3.0f;
                }else{
                    float r = Interp.pow2In.apply((p - 0.72f) / 0.28f);
                    hammerRot = Mathf.lerp(-22f, hammerRot, r);
                    hammerX = Mathf.lerp(-1.2f, -0.8f, r);
                    hammerY = Mathf.lerp(4.2f, 4.6f, r);
                }
            }
        }

        TextureRegion activeReg = useSlamSprite ? hammerSlamRegion : hammerRegion;
        TextureRegion activeOut = useSlamSprite ? hammerSlamOutlineRegion : hammerOutlineRegion;

        if(activeReg != null && activeReg.found()){
            float drawX = unit.x + Angles.trnsx(baseRot, hammerX, hammerY);
            float drawY = unit.y + Angles.trnsy(baseRot, hammerX, hammerY);

            if(activeOut != null && activeOut.found()){
                type.applyOutlineColor(unit);
                Draw.rect(activeOut, drawX, drawY,
                    activeOut.width * activeOut.scl(), activeOut.height * activeOut.scl(), baseRot + hammerRot);
            }
            type.applyColor(unit);
            Draw.rect(activeReg, drawX, drawY,
                activeReg.width * activeReg.scl(), activeReg.height * activeReg.scl(), baseRot + hammerRot);
        }

        if(Ixen.armRegion != null && Ixen.armRegion.found()){
            float hx = Mathf.cosDeg(hammerRot);
            float hy = Mathf.sinDeg(hammerRot);
            float gxL = hammerX + hx * leftShaftOff;
            float gyL = hammerY + hy * leftShaftOff;
            float gxR = hammerX + hx * rightShaftOff;
            float gyR = hammerY + hy * rightShaftOff;

            drawGrippedArm(unit, type, baseRot, -1, gxL, gyL);
            drawGrippedArm(unit, type, baseRot, 1, gxR, gyR);
        }

        Draw.color();
    }

    private static void drawGrippedArm(Unit unit, UnitType type, float baseRot, int sideSign, float gripX, float gripY){
        float px = sideSign * 3.0f, py = -0.5f;
        float targetAng = Angles.angle(px, py, gripX, gripY);
        float deltaRot = targetAng - 90f;
        float reachShift = Mathf.clamp(Mathf.dst(px, py, gripX, gripY) - 3.6f, -1.2f, 3.6f);

        float cos = Mathf.cosDeg(deltaRot), sin = Mathf.sinDeg(deltaRot);
        float localX = Mathf.cosDeg(targetAng) * reachShift + px * (1f - cos) + py * sin;
        float localY = Mathf.sinDeg(targetAng) * reachShift + py * (1f - cos) - px * sin;
        float armX = unit.x + Angles.trnsx(baseRot, localX, localY);
        float armY = unit.y + Angles.trnsy(baseRot, localX, localY);

        if(Ixen.armOutlineRegion != null && Ixen.armOutlineRegion.found()){
            type.applyOutlineColor(unit);
            Draw.rect(Ixen.armOutlineRegion, armX, armY,
                Ixen.armOutlineRegion.width * Ixen.armOutlineRegion.scl() * sideSign,
                Ixen.armOutlineRegion.height * Ixen.armOutlineRegion.scl(), baseRot + deltaRot);
        }
        type.applyColor(unit);
        Draw.rect(Ixen.armRegion, armX, armY, Ixen.armRegion.width * Ixen.armRegion.scl() * sideSign, Ixen.armRegion.height * Ixen.armRegion.scl(), baseRot + deltaRot);
    }

    @Override
    public Bar createBar(Unit unit){
        HammerRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.slamCharging ? "CHARGING SLAM..."
                : rt.hits >= SLAM_HITS_REQUIRED ? "GROUND SLAM READY!"
                : "Ground Slam: " + rt.hits + "/" + SLAM_HITS_REQUIRED,
            () -> (rt.slamCharging || rt.hits >= SLAM_HITS_REQUIRED) ? MeleeItems.HAMMER_COLOR : unit.team.color,
            () -> rt.slamCharging
                ? 1f - Mathf.clamp(rt.chargeTimer / SLAM_CHARGE_TICKS)
                : Mathf.clamp((float)rt.hits / SLAM_HITS_REQUIRED)
        );
    }

    private static Color getMixColor(Unit unit){ return Tmp.c1.set(MeleeItems.HAMMER_COLOR).lerp(unit.team.color, 0.35f).cpy(); }
    private static Sound getSwingSound(){ return hammerSwingSound != Sounds.none ? hammerSwingSound : Ixen.punchSound; }
    private static Sound getSlamSound(){ return hammerSlamSound != Sounds.none ? hammerSlamSound : Ixen.heavyPunchSound; }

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
        hammerSwingSound = loadSoundOgg("hammerSwing", "hammer-swing", "hammerswing");
        hammerSlamSound = loadSoundOgg("hammerSlam", "hammer-slam", "hammerslam");
    }

    private static Sound loadSoundOgg(String... baseNames){
        for(String baseName : baseNames){
            try{
                for(String k : new String[]{baseName + ".ogg", "sounds/" + baseName + ".ogg"}){
                    Sound existing = Core.assets.getOrNull(k, Sound.class);
                    if(existing != null) return existing;
                }
                Fi target = Vars.tree.get("sounds/" + baseName + ".ogg").exists() ? Vars.tree.get("sounds/" + baseName + ".ogg") : null;
                if(target == null){
                    Mods.LoadedMod mod = Vars.mods.locateMod("ability-additions");
                    if(mod != null && mod.root != null){
                        for(String rel : new String[]{"sounds/" + baseName + ".ogg", "assets/sounds/" + baseName + ".ogg"}){
                            Fi fi = mod.root.child(rel);
                            if(fi.exists()){ target = fi; break; }
                        }
                    }
                }
                if(target != null && target.exists()) return new Sound(target);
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

    private static HammerRuntime getRuntime(int id){
        HammerRuntime rt = runtimes.get(id);
        if(rt == null){ rt = new HammerRuntime(); runtimes.put(id, rt); }
        return rt;
    }

    private static class HammerRuntime{
        int hits = 0;
        int swingDir = 1;
        boolean justStruck = false;
        float swingAnim = 0f;
        boolean slamCharging = false;
        float chargeTimer = 0f;
        float slamAngle = 0f;
        float slamAnim = 0f;

        void reset(){
            hits = 0;
            swingDir = 1;
            justStruck = false;
            swingAnim = 0f;
            slamCharging = false;
            chargeTimer = 0f;
            slamAngle = 0f;
            slamAnim = 0f;
        }
    }
                }
