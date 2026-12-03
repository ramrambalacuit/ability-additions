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

    private static final float SWORD_M1_RELOAD = 34f;
    private static final float BASE_EDGE_REACH = 24f;
    private static final float EXPANDED_EDGE_REACH = 46f;
    private static final int AIR_SLASH_HITS_REQUIRED = 10;

    public static Effect swordCrescentEffect;
    public static Effect swordCrescentFlipEffect;
    public static Effect airSlashEffect;
    public static Effect airSlashFlipEffect;

    public static TextureRegion swordArmRegion;
    public static TextureRegion swordArmOutlineRegion;
    public static TextureRegion airSlashRegion;
    private static boolean outlineLookedUp = false;

    public static Sound slashSound = Sounds.none;
    public static Sound airSlashSound = Sounds.none;
    private static boolean soundsLoaded = false;
    private static boolean eventsHooked = false;

    public static MeleeType swordSlashStrike;
    public static MeleeType slashDashStrike;
    public static MeleeType airSlashStrike;

    private static final IntMap<SwordRuntime> runtimes = new IntMap<>();

    public SwordClass(){
        super("sword-t1", "Sword Class (T1)", MeleeItems.SWORD_COLOR);
        healthMultiplier = 1.35f;
        reloadLimit = SWORD_M1_RELOAD;
    }

    @Override
    public void load(){
        classItem = MeleeItems.swordClassT1;

        classBuff = new StatusEffect("ixen-sword-class"){{
            healthMultiplier = 1.35f;
            speedMultiplier = 0.95f;
            color = MeleeItems.SWORD_COLOR;
            show = true;
        }};

        swordCrescentEffect = createSwordCrescentEffect(false);
        swordCrescentFlipEffect = createSwordCrescentEffect(true);
        airSlashEffect = createAirSlashEffect(false);
        airSlashFlipEffect = createAirSlashEffect(true);

        swordSlashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 36f;
            arcAngle = 140f;
            damage = 76f;
            buildingDamageMultiplier = 1.35f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 2.0f;
            hitEffect = Fx.hitBulletColor;
        }};

        slashDashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 36f;
            arcAngle = 135f;
            damage = 58f;
            buildingDamageMultiplier = 1.25f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 2.3f;
            hitEffect = Fx.hitBulletColor;
        }};

        airSlashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 50f;
            arcAngle = 225f;
            damage = 112f;
            buildingDamageMultiplier = 1.55f;
            pierceArmor = true;
            maxTargets = 7;
            hitGround = true;
            hitAir = false;
            knockback = 4.0f;
            shake = 1.6f;
            hitEffect = Fx.flakExplosion;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = BASE_EDGE_REACH;
            desiredEdgeDist = 8.5f;
            tooCloseEdgeDist = 5f;
            walkStartEdgeDist = 92f;
            sprintResumeEdgeDist = 106f;
            lungeMinEdgeDist = 26f;
            lungeMaxEdgeDist = 44f;
            lungeBurstSpeed = 4.6f;
            lungeBurstTicks = 8f;
            lungeCooldownDuration = 360f;
            canZigzag = true;
            zigzagSpeed = 0.16f;
            spacingImperfection = 1.5f;
            onLungeStart = u -> {
                Ixen.emitTrailSmoke(u);
                startNextSwing(getRuntime(u.id), u.rotation, false);
            };
            onLungeStrike = (u, ang) -> {
                SwordRuntime rt = getRuntime(u.id);
                if(rt.hits >= AIR_SLASH_HITS_REQUIRED){
                    rt.hits = 0;
                    fireWideAirSlash(u, rt, ang);
                    return;
                }

                Color mixCol = getMixColor(u);
                slashDashStrike.accentColor = mixCol;
                int hits = slashDashStrike.execute(u, u.x, u.y, ang);

                Effect crescent = rt.swingLeftToRight ? swordCrescentFlipEffect : swordCrescentEffect;
                crescent.at(u.x, u.y, ang, mixCol);
                rt.crescentSpawned = true;
                playSound(slashSound, u.x, u.y, Mathf.random(0.96f, 1.06f), 0.88f);

                if(hits > 0){
                    rt.hits = Math.min(AIR_SLASH_HITS_REQUIRED, rt.hits + 1);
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
        getRuntime(unit.id).reset();
    }

    @Override
    public void onUnequip(Unit unit){
        runtimes.remove(unit.id);
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        SwordRuntime rt = runtimes.get(unit.id);
        if(rt == null) return 0f;
        if(rt.swinging){
            float sign = rt.swingLeftToRight ? -1f : 1f;
            float amp = rt.airSlashActiveAnim ? 34f : 24f;
            float p = rt.swingProg;
            if(p < 0.25f){
                return sign * -18f * Interp.pow2Out.apply(p / 0.25f);
            }else if(p < 0.72f){
                float t = (p - 0.25f) / 0.47f;
                return sign * Mathf.lerp(-18f, amp, Interp.pow3Out.apply(t));
            }else{
                float t = (p - 0.72f) / 0.28f;
                return sign * Mathf.lerp(amp, 0f, Interp.pow2In.apply(t));
            }
        }
        return 0f;
    }

    private void startNextSwing(SwordRuntime rt, float angle, boolean airSlash){
        rt.swingLeftToRight = rt.pose >= 0.5f;
        rt.swinging = true;
        rt.swingProg = 0f;
        rt.swingAngle = angle;
        rt.crescentSpawned = airSlash;
        rt.airSlashActiveAnim = airSlash;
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

        // Expand Sword melee engagement range when Air Slash is ready at 10 hits
        if(unit.controller() instanceof MeleeCommandAI ai){
            ai.meleeEdgeReach = rt.hits >= AIR_SLASH_HITS_REQUIRED ? EXPANDED_EDGE_REACH : BASE_EDGE_REACH;
        }

        if(rt.swinging){
            float dur = rt.airSlashActiveAnim ? 24f : 26f;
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
                rt.airSlashActiveAnim = false;
                rt.pose = targetPose;
            }
        }else{
            if(rt.idleResetTimer > 0f){
                rt.idleResetTimer -= Time.delta;
            }else if(rt.pose > 0.001f){
                rt.pose = Mathf.lerpDelta(rt.pose, 0f, 0.12f);
            }
        }
    }

    private void fireWideAirSlash(Unit unit, SwordRuntime rt, float angle){
        Color mixCol = getMixColor(unit);
        unit.rotation = angle;
        startNextSwing(rt, angle, true);

        airSlashStrike.accentColor = mixCol;
        airSlashStrike.execute(unit, unit.x, unit.y, angle);

        Effect eff = rt.swingLeftToRight ? airSlashFlipEffect : airSlashEffect;
        eff.at(unit.x, unit.y, angle, mixCol);
        playSound(airSlashSound != Sounds.none ? airSlashSound : slashSound, unit.x, unit.y, 1.0f, 0.94f);
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, MeleeWeapon weapon){
        SwordRuntime rt = getRuntime(unit.id);

        if(rt.hits >= AIR_SLASH_HITS_REQUIRED){
            rt.hits = 0;
            rt.justStruck = true;

            float edgeDst = BASE_EDGE_REACH;
            if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null){
                float tr = ai.attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
                edgeDst = Math.max(0f, unit.dst(ai.attackTarget) - unit.hitSize * 0.5f - tr);

                if(edgeDst > BASE_EDGE_REACH){
                    // Outside original sword range -> lunge in while firing the wide Air Slash
                    float dashAng = unit.angleTo(ai.attackTarget);
                    Ixen.emitTrailSmoke(unit);
                    ai.triggerCustomDash(dashAng, 5.1f, 7f, (u, arrAng) -> fireWideAirSlash(u, rt, arrAng));
                    return;
                }
            }

            // Close enemy -> no lunge, Air Slash only
            fireWideAirSlash(unit, rt, angle);
            return;
        }

        rt.justStruck = true;
        startNextSwing(rt, angle, false);

        Color mixCol = getMixColor(unit);
        swordSlashStrike.accentColor = mixCol;
        int hits = swordSlashStrike.execute(unit, unit.x, unit.y, angle);

        playSound(slashSound, unit.x, unit.y, rt.swingLeftToRight ? 0.88f : 0.98f, 0.88f);
        if(hits > 0){
            rt.hits = Math.min(AIR_SLASH_HITS_REQUIRED, rt.hits + 1);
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

        float swordRot = Mathf.lerp(0f, 146f, rt.pose);
        float handX = Mathf.lerp(3.6f, -2.8f, rt.pose);
        float handY = 1.6f + Mathf.sin(rt.pose * Mathf.PI) * 2.5f;

        if(rt.swinging){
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
        Draw.color();
    }

    @Override
    public Bar createBar(Unit unit){
        SwordRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.hits >= AIR_SLASH_HITS_REQUIRED
                ? "AIR SLASH READY! (RANGE+)"
                : "Air Slash: " + rt.hits + "/" + AIR_SLASH_HITS_REQUIRED,
            () -> rt.hits >= AIR_SLASH_HITS_REQUIRED ? MeleeItems.SWORD_COLOR : unit.team.color,
            () -> Mathf.clamp((float)rt.hits / AIR_SLASH_HITS_REQUIRED)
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
            float sign = flipped ? -1f : 1f;
            float sweepSpan = 136f;

            if(airSlashRegion != null && airSlashRegion.found()){
                float rawMax = Math.max(airSlashRegion.width * airSlashRegion.scl(), airSlashRegion.height * airSlashRegion.scl());
                float baseScale = 44f / Math.max(6f, rawMax);

                for(int t = 4; t >= 1; t--){
                    float tf = Math.max(0f, prog - t * 0.11f);
                    float tAng = e.rotation + sign * Mathf.lerp(-sweepSpan * 0.5f, sweepSpan * 0.5f, tf);
                    float tDist = 17f + tf * 18f;
                    float tx = e.x + Angles.trnsx(tAng, tDist);
                    float ty = e.y + Angles.trnsy(tAng, tDist);
                    float tScale = baseScale * (0.86f + tf * 0.40f) * (1f - t * 0.05f);
                    float tw = airSlashRegion.width * airSlashRegion.scl() * tScale * 1.65f * sign;
                    float th = airSlashRegion.height * airSlashRegion.scl() * tScale * 1.15f;

                    Draw.color(e.color, MeleeItems.SWORD_COLOR, 0.45f);
                    Draw.alpha(alpha * (0.34f / t));
                    Draw.rect(airSlashRegion, tx, ty, tw, th, tAng - 90f);
                }

                float mainAng = e.rotation + sign * Mathf.lerp(-sweepSpan * 0.5f, sweepSpan * 0.5f, prog);
                float mainDist = 18f + prog * 18f;
                float ax = e.x + Angles.trnsx(mainAng, mainDist);
                float ay = e.y + Angles.trnsy(mainAng, mainDist);
                float scale = baseScale * (0.90f + prog * 0.42f);
                float w = airSlashRegion.width * airSlashRegion.scl() * scale * 1.68f * sign;
                float h = airSlashRegion.height * airSlashRegion.scl() * scale * 1.18f;

                Draw.color(e.color, Color.white, 0.30f);
                Draw.alpha(alpha * 0.96f);
                Draw.rect(airSlashRegion, ax, ay, w, h, mainAng - 90f);
            }else{
                Draw.color(e.color, Color.white, 0.35f);
                Draw.alpha(alpha * 0.85f);
                Lines.stroke(3.8f * alpha);
                Lines.arc(e.x, e.y, 18f + prog * 24f, 0.62f, e.rotation - 112f);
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
        boolean airSlashActiveAnim = false;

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
            airSlashActiveAnim = false;
        }
    }
            }
