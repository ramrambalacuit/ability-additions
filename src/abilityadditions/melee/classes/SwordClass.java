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

    private static final int DOUBLE_SLASH_HITS_REQUIRED = 10;
    private static final float DOUBLE_SLASH_CHARGE_TICKS = 120f;
    private static final float DOUBLE_SLASH_FLIP_DELAY = 12f;

    public static Effect airSlashEffect;
    public static Effect airSlashFlipEffect;
    public static Effect windupFlashEffect;
    public static Effect windupChargeStreakEffect;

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
        reloadLimit = 26f;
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

        windupChargeStreakEffect = new Effect(18f, e -> {
            float startDist = 26f;
            float dist = Mathf.lerp(startDist, 3f, Interp.pow2In.apply(e.fin()));
            float px = e.x + Angles.trnsx(e.rotation, dist);
            float py = e.y + Angles.trnsy(e.rotation, dist);
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.white, 0.4f);
            Draw.alpha(0.75f * e.fin() * e.fout() * 2.4f);
            Drawf.tri(px, py, 2.2f * e.fout(), 11f, e.rotation + 180f);
            Draw.blend();
            Draw.color();
        }).layer(Layer.effect);

        swordSlashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 36f;
            arcAngle = 135f;
            damage = 56f;
            buildingDamageMultiplier = 1.35f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 1.8f;
            hitEffect = Fx.hitBulletColor;
        }};

        slashDashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 34f;
            arcAngle = 125f;
            damage = 44f;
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
            damage = 95f;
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
            damage = 72f;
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
            meleeEdgeReach = 29f;
            desiredEdgeDist = 15f;
            tooCloseEdgeDist = 11f;
            walkStartEdgeDist = 100f;
            sprintResumeEdgeDist = 114f;
            lungeMinEdgeDist = 46f;
            lungeMaxEdgeDist = 78f;
            lungeBurstSpeed = 4.6f;
            lungeBurstTicks = 9f;
            lungeCooldownDuration = 240f;
            spacingImperfection = 1.8f;
            onLungeStart = u -> Ixen.emitTrailSmoke(u);
            onLungeStrike = (u, ang) -> {
                SwordRuntime rt = getRuntime(u.id);
                rt.backhand = !rt.backhand;
                rt.swingAnim = 1f;
                rt.swingFlip = rt.backhand;
                rt.trail.clear();
                rt.trailFade = 1f;

                Color mixCol = getMixColor(u);
                slashDashStrike.accentColor = mixCol;
                int hits = slashDashStrike.execute(u, u.x, u.y, ang);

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
        SwordRuntime rt = runtimes.get(unit.id);
        return rt != null && rt.charging;
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        SwordRuntime rt = runtimes.get(unit.id);
        if(rt == null) return 0f;
        if(rt.charging){
            float ch = 1f - Mathf.clamp(rt.chargeTimer / DOUBLE_SLASH_CHARGE_TICKS);
            return -20f * ch;
        }
        if(rt.swingAnim > 0f){
            float sign = rt.swingFlip ? -1f : 1f;
            float p = 1f - rt.swingAnim;
            if(p < 0.25f){
                return sign * -16f * Interp.pow2Out.apply(p / 0.25f);
            }else if(p < 0.62f){
                float t = (p - 0.25f) / 0.37f;
                return sign * Mathf.lerp(-16f, 22f, Interp.pow3Out.apply(t));
            }else{
                float t = (p - 0.62f) / 0.38f;
                return sign * Mathf.lerp(22f, 0f, Interp.pow2In.apply(t));
            }
        }
        return 0f;
    }

    @Override
    public void onUpdate(Unit unit){
        SwordRuntime rt = getRuntime(unit.id);
        Color mixCol = getMixColor(unit);

        if(rt.swingAnim > 0f){
            rt.swingAnim = Math.max(0f, rt.swingAnim - Time.delta / (rt.doubleSlashActiveAnim ? 16f : 18f));
            if(rt.swingAnim <= 0f){
                rt.doubleSlashActiveAnim = false;
            }
        }

        if(rt.swingAnim > 0f){
            updateSwordTipTrail(unit, rt);
            rt.trailFade = 1f;
        }else if(rt.trailFade > 0f){
            rt.trailFade = Math.max(0f, rt.trailFade - Time.delta / 9f);
            if(rt.trailFade <= 0f){
                rt.trail.clear();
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

            if(Mathf.chanceDelta(0.70f)){
                windupChargeStreakEffect.at(unit.x, unit.y, unit.rotation + Mathf.range(95f), mixCol);
            }

            if(rt.chargeTimer <= 0f){
                rt.charging = false;
                float atkAng = unit.rotation;
                if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null){
                    atkAng = unit.angleTo(ai.attackTarget);
                    unit.rotation = atkAng;
                }
                rt.doubleSlashAngle = atkAng;
                rt.swingAnim = 1f;
                rt.swingFlip = false;
                rt.doubleSlashActiveAnim = true;
                rt.trail.clear();
                rt.trailFade = 1f;

                doubleSlashFirst.accentColor = mixCol;
                doubleSlashFirst.execute(unit, unit.x, unit.y, atkAng);
                airSlashEffect.at(unit.x, unit.y, atkAng, mixCol);
                playSound(airSlashSound != Sounds.none ? airSlashSound : slashSound, unit.x, unit.y, 1.05f, 0.94f);

                rt.secondPending = true;
                rt.flipTimer = DOUBLE_SLASH_FLIP_DELAY;
            }
            return;
        }

        if(rt.secondPending){
            rt.flipTimer -= Time.delta;
            if(rt.flipTimer <= 0f){
                rt.secondPending = false;
                float atkAng = rt.doubleSlashAngle;
                if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null && !ai.attackTarget.within(unit, 1f)){
                    atkAng = unit.angleTo(ai.attackTarget);
                    unit.rotation = atkAng;
                }

                rt.swingAnim = 1f;
                rt.swingFlip = true;
                rt.doubleSlashActiveAnim = true;
                rt.trail.clear();
                rt.trailFade = 1f;

                doubleSlashSecond.accentColor = mixCol;
                doubleSlashSecond.execute(unit, unit.x, unit.y, atkAng);
                airSlashFlipEffect.at(unit.x, unit.y, atkAng, mixCol);
                playSound(airSlashSound != Sounds.none ? airSlashSound : slashSound, unit.x, unit.y, 0.90f, 0.90f);
            }
        }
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
            if(unit.controller() instanceof MeleeCommandAI ai){
                ai.combatPaused = true;
            }
            playSound(windupAirSlashSound, unit.x, unit.y, 1f, 0.92f);
            return;
        }

        rt.backhand = !rt.backhand;
        rt.swingAnim = 1f;
        rt.swingFlip = rt.backhand;
        rt.trail.clear();
        rt.trailFade = 1f;

        Color mixCol = getMixColor(unit);
        swordSlashStrike.accentColor = mixCol;
        int hits = swordSlashStrike.execute(unit, unit.x, unit.y, angle);

        playSound(slashSound, unit.x, unit.y, rt.backhand ? 0.90f : 1.02f, 0.86f);
        if(hits > 0){
            rt.hits = Math.min(DOUBLE_SLASH_HITS_REQUIRED, rt.hits + 1);
        }
    }

    private float computeSwordRot(SwordRuntime rt, float gaitWave, float sprintBlend, float idleSway){
        float flipSign = rt.swingFlip ? -1f : 1f;
        if(rt.charging){
            float ch = 1f - Mathf.clamp(rt.chargeTimer / DOUBLE_SLASH_CHARGE_TICKS);
            return -14f * ch + Mathf.range(1.0f * ch);
        }
        if(rt.swingAnim > 0f){
            float p = 1f - rt.swingAnim;
            float lagWave;
            if(p < 0.30f){
                lagWave = Mathf.lerp(0f, -16f, Interp.pow2Out.apply(p / 0.30f));
            }else if(p < 0.72f){
                float t = (p - 0.30f) / 0.42f;
                lagWave = Mathf.lerp(-16f, 108f, Interp.pow3Out.apply(t));
            }else{
                float t = (p - 0.72f) / 0.28f;
                lagWave = Mathf.lerp(108f, 0f, Interp.pow2In.apply(t));
            }
            return flipSign * lagWave;
        }
        return -gaitWave * Mathf.lerp(4.5f, 8f, sprintBlend) - sprintBlend * 6f + idleSway * 3.2f;
    }

    private float computeForwardPush(SwordRuntime rt, float idleSway){
        if(rt.swingAnim > 0f){
            float p = 1f - rt.swingAnim;
            if(p >= 0.30f && p < 0.72f){
                float t = (p - 0.30f) / 0.42f;
                return Mathf.sin(t * Mathf.PI) * 2.4f;
            }
            return 0f;
        }
        return idleSway * 0.25f;
    }

    private void updateSwordTipTrail(Unit unit, SwordRuntime rt){
        float baseRot = unit.rotation - 90f;
        float flipSign = rt.swingFlip ? -1f : 1f;
        float swordRot = computeSwordRot(rt, 0f, 0f, 0f);
        float forwardPush = computeForwardPush(rt, 0f);

        float restX = flipSign * 3.6f;
        float restY = 1.6f + forwardPush;
        float handX = unit.x + Angles.trnsx(baseRot, restX, restY);
        float handY = unit.y + Angles.trnsy(baseRot, restX, restY);

        float bladeLocalAng = flipSign > 0f ? -45f : -135f;
        float bladeWorldAng = baseRot + swordRot + bladeLocalAng;
        float tipX = handX + Angles.trnsx(bladeWorldAng, 11.5f);
        float tipY = handY + Angles.trnsy(bladeWorldAng, 11.5f);
        rt.trail.update(tipX, tipY);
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
        float flipSign = rt.swingFlip ? -1f : 1f;
        float swordRot = computeSwordRot(rt, gaitWave, sprintBlend, idleSway);
        float forwardPush = computeForwardPush(rt, idleSway);

        float restX = flipSign * 3.6f;
        float restY = 1.6f + forwardPush;

        float drawX = unit.x + Angles.trnsx(baseRot, restX, restY);
        float drawY = unit.y + Angles.trnsy(baseRot, restX, restY);
        float sw = swordArmRegion.width * swordArmRegion.scl() * flipSign;
        float sh = swordArmRegion.height * swordArmRegion.scl();

        if(swordArmOutlineRegion != null && swordArmOutlineRegion.found()){
            type.applyOutlineColor(unit);
            Draw.rect(swordArmOutlineRegion, drawX, drawY,
                swordArmOutlineRegion.width * swordArmOutlineRegion.scl() * flipSign,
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
    public void onDrawOverlay(Unit unit){
        SwordRuntime rt = runtimes.get(unit.id);
        if(rt == null || rt.trailFade <= 0.01f) return;

        float z = Draw.z();
        Draw.z(Layer.effect);
        Color mixCol = getMixColor(unit);
        rt.trail.draw(mixCol, 2.6f * rt.trailFade);
        rt.trail.draw(Color.white, 1.0f * rt.trailFade);
        Draw.z(z);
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
        boolean backhand = false;
        boolean swingFlip = false;
        float swingAnim = 0f;
        boolean charging = false;
        float chargeTimer = 0f;
        int flashStep = 0;
        boolean secondPending = false;
        float flipTimer = 0f;
        float doubleSlashAngle = 0f;
        boolean doubleSlashActiveAnim = false;

        final Trail trail = new Trail(10);
        float trailFade = 0f;

        void reset(){
            hits = 0;
            backhand = false;
            swingFlip = false;
            swingAnim = 0f;
            charging = false;
            chargeTimer = 0f;
            flashStep = 0;
            secondPending = false;
            flipTimer = 0f;
            doubleSlashAngle = 0f;
            doubleSlashActiveAnim = false;
            trail.clear();
            trailFade = 0f;
        }
    }
                 }
