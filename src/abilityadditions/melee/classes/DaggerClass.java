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
import mindustry.game.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.ui.*;

public class DaggerClass extends MeleeWeaponClass{

    public static final DaggerClass INSTANCE = new DaggerClass();

    private static final float PAIR_FAST_RELOAD = 7.5f;
    private static final float PAIR_PAUSE_RELOAD = 21f;
    private static final float NO_DMG_STEALTH_TICKS = 180f;
    private static final float CONTINUOUS_DMG_LIMIT = 600f;
    private static final float DIRECT_HIT_GAP_TICKS = 110f;
    private static final float DISABLE_COOLDOWN_TICKS = 600f;
    private static final int SMOKE_BOMB_HITS = 20;
    private static final float SMOKE_RETREAT_TICKS = 300f;

    public static StatusEffect daggerInvisBuff;

    public static Effect daggerSlashEffect;
    public static Effect daggerSlashFlipEffect;
    public static Effect daggerThrustEffect;
    public static Effect daggerCloakPuffEffect;
    public static Effect smokeBombEffect;

    public static TextureRegion daggerFrontRegion;
    public static TextureRegion daggerFrontOutlineRegion;
    public static TextureRegion daggerBackRegion;
    public static TextureRegion daggerBackOutlineRegion;
    private static boolean outlineLookedUp = false;

    public static Sound quickSlashSound = Sounds.none;
    public static Sound smokeBombSound = Sounds.none;
    private static boolean soundsLoaded = false;
    private static boolean eventsHooked = false;

    public static MeleeType daggerQuickStrike;
    public static MeleeType daggerWideStrike;
    public static MeleeType daggerFinisherStrike;

    private static final IntMap<DaggerRuntime> runtimes = new IntMap<>();

    public DaggerClass(){
        super("dagger-t1", "Dagger Class (T1)", MeleeItems.DAGGER_COLOR);
        healthMultiplier = 1.0f;
        reloadLimit = PAIR_FAST_RELOAD;
    }

    @Override
    public void load(){
        classItem = MeleeItems.daggerClassT1;

        classBuff = new StatusEffect("ixen-dagger-class"){{
            healthMultiplier = 1.0f;
            speedMultiplier = 1.0f;
            color = MeleeItems.DAGGER_COLOR;
            show = true;
        }};

        daggerInvisBuff = new StatusEffect("ixen-dagger-invis"){{
            speedMultiplier = 1.18f;
            show = false;
        }};

        daggerSlashEffect = createSlashEffect(false, 92f);
        daggerSlashFlipEffect = createSlashEffect(true, 130f);

        daggerThrustEffect = new Effect(10f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float ox = e.x + Angles.trnsx(e.rotation, 7f + prog * 12f);
            float oy = e.y + Angles.trnsy(e.rotation, 7f + prog * 12f);
            Draw.color(e.color, MeleeItems.DAGGER_COLOR, 0.45f);
            Draw.alpha(alpha * 0.85f);
            Drawf.tri(ox, oy, 3.0f * alpha, 15f + prog * 12f, e.rotation);
            Draw.color(Color.white, e.color, 0.30f);
            Draw.alpha(alpha * 0.92f);
            Drawf.tri(ox, oy, 1.4f * alpha, 10f + prog * 9f, e.rotation);
            Draw.color();
        }).layer(Layer.effect + 0.02f);

        daggerCloakPuffEffect = new Effect(18f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            for(int i = 0; i < 6; i++){
                float a = i * 60f + prog * 28f, r = 6f + prog * 9f;
                Draw.color(MeleeItems.DAGGER_COLOR, Color.white, 0.25f);
                Draw.alpha(alpha * 0.85f);
                Fill.circle(e.x + Angles.trnsx(a, r), e.y + Angles.trnsy(a, r), 1.5f * alpha);
            }
            Draw.color();
        }).layer(Layer.effect);

        smokeBombEffect = new Effect(38f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            for(int i = 0; i < 10; i++){
                float a = i * 36f + (e.id % 17) * 5f + prog * 18f;
                float dist = (4f + (i % 3) * 4f) + prog * 18f;
                float rad = (3.2f + (i % 2) * 1.4f) * (0.65f + prog * 0.55f) * alpha;
                Draw.color(i % 3 == 0 ? MeleeItems.DAGGER_COLOR : Pal.darkerGray, Pal.gray, 0.45f);
                Draw.alpha(alpha * 0.72f);
                Fill.circle(e.x + Angles.trnsx(a, dist), e.y + Angles.trnsy(a, dist), rad);
            }
            for(int i = 0; i < 6; i++){
                float a = i * 60f + prog * 36f, r = 8f + prog * 15f;
                Draw.color(MeleeItems.DAGGER_COLOR, Color.white, 0.28f);
                Draw.alpha(alpha * 0.90f);
                Fill.circle(e.x + Angles.trnsx(a, r), e.y + Angles.trnsy(a, r), 1.6f * alpha);
            }
            Draw.color();
        }).layer(Layer.effect + 0.02f);

        daggerQuickStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 28f;
            arcAngle = 92f;
            damage = 22f;
            buildingDamageMultiplier = 1.15f;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 0.6f;
            hitEffect = Fx.hitBulletColor;
        }};

        daggerWideStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 30f;
            arcAngle = 155f;
            damage = 26f;
            buildingDamageMultiplier = 1.2f;
            maxTargets = 3;
            hitGround = true;
            hitAir = false;
            knockback = 1.1f;
            hitEffect = Fx.hitBulletColor;
        }};

        daggerFinisherStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 30f;
            arcAngle = 115f;
            damage = 30f;
            buildingDamageMultiplier = 1.25f;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 1.4f;
            hitEffect = Fx.hitBulletColor;
        }};

        aiProfile = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = 18f;
            desiredEdgeDist = 5.5f;
            tooCloseEdgeDist = 3.0f;
            canSprint = false;
            canZigzag = false;
            sightEvasion = true;
            lungeMinEdgeDist = 26f;
            lungeMaxEdgeDist = 52f;
            lungeBurstSpeed = 5.2f;
            lungeBurstTicks = 9f;
            lungeCooldownDuration = 180f;
            spacingImperfection = 1.2f;
            canDashCheck = u -> INSTANCE.isInvisible(u);
            retreatCheck = u -> INSTANCE.isRetreating(u);
            onLungeStart = u -> {
                if(getRuntime(u.id).invisible) daggerCloakPuffEffect.at(u.x, u.y, MeleeItems.DAGGER_COLOR);
            };
            onLungeStrike = (u, ang) -> executeDaggerHit(u, getRuntime(u.id), ang, true);
        }};
    }

    public void loadRegions(String unitName){
        daggerFrontRegion = findFirstRegion(unitName + "-dagger-front", "ability-additions-ixen-dagger-front", "ixen-dagger-front");
        daggerFrontOutlineRegion = findFirstRegion(unitName + "-dagger-front-outline", "ability-additions-ixen-dagger-front-outline", "ixen-dagger-front-outline");
        daggerBackRegion = findFirstRegion(unitName + "-dagger-back", "ability-additions-ixen-dagger-back", "ixen-dagger-back");
        daggerBackOutlineRegion = findFirstRegion(unitName + "-dagger-back-outline", "ability-additions-ixen-dagger-back-outline", "ixen-dagger-back-outline");
        outlineLookedUp = false;
    }

    public void collectRegionsToOutline(Seq<TextureRegion> out){
        if(daggerFrontRegion != null && daggerFrontRegion.found()) out.add(daggerFrontRegion);
        if(daggerBackRegion != null && daggerBackRegion.found()) out.add(daggerBackRegion);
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
        if(unit.hasEffect(daggerInvisBuff)) unit.unapply(daggerInvisBuff);
        runtimes.remove(unit.id);
    }

    @Override
    public boolean isInvisible(Unit unit){
        DaggerRuntime rt = runtimes.get(unit.id);
        return rt != null && rt.invisible;
    }

    @Override
    public boolean isTargetable(Unit unit, Team targeter){
        DaggerRuntime rt = runtimes.get(unit.id);
        return !(rt != null && rt.invisible && targeter != unit.team);
    }

    public boolean isRetreating(Unit unit){
        DaggerRuntime rt = runtimes.get(unit.id);
        return rt != null && rt.retreatTimer > 0f;
    }

    @Override
    public void onDirectHit(Unit unit, @Nullable Bullet bullet){
        DaggerRuntime rt = getRuntime(unit.id);
        rt.noDmgTimer = 0f;
        rt.hitGapTimer = DIRECT_HIT_GAP_TICKS;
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

        if(rt.animTimer > 0f) rt.animTimer = Math.max(0f, rt.animTimer - Time.delta / rt.animDur);
        if(rt.retreatTimer > 0f) rt.retreatTimer = Math.max(0f, rt.retreatTimer - Time.delta);

        if(rt.animTimer <= 0f && rt.comboResetTimer > 0f){
            rt.comboResetTimer -= Time.delta;
            if(rt.comboResetTimer <= 0f){
                rt.chainStep = 0;
                rt.leftReverse = Mathf.lerpDelta(rt.leftReverse, 0f, 0.30f);
                rt.rightForward = Mathf.lerpDelta(rt.rightForward, 0f, 0.30f);
            }
        }else if(rt.animTimer <= 0f && rt.chainStep == 0){
            rt.leftReverse = Mathf.lerpDelta(rt.leftReverse, 0f, 0.25f);
            rt.rightForward = Mathf.lerpDelta(rt.rightForward, 0f, 0.25f);
        }

        rt.crouchBlend = Mathf.lerpDelta(rt.crouchBlend, rt.invisible ? 1f : 0f, 0.16f);

        if(rt.hitGapTimer > 0f){
            rt.hitGapTimer = Math.max(0f, rt.hitGapTimer - Time.delta);
            rt.continuousDmgTimer += Time.delta;
            if(rt.continuousDmgTimer >= CONTINUOUS_DMG_LIMIT){
                rt.continuousDmgTimer = 0f;
                rt.hitGapTimer = 0f;
                rt.noDmgTimer = 0f;
                rt.disabledTimer = DISABLE_COOLDOWN_TICKS;
                if(rt.invisible){
                    rt.invisible = false;
                    daggerCloakPuffEffect.at(unit.x, unit.y, MeleeItems.DAGGER_COLOR);
                }
            }
        }else if(rt.continuousDmgTimer > 0f){
            rt.continuousDmgTimer = Math.max(0f, rt.continuousDmgTimer - Time.delta * 1.6f);
        }

        if(rt.disabledTimer > 0f){
            rt.disabledTimer = Math.max(0f, rt.disabledTimer - Time.delta);
            rt.invisible = false;
        }else if(!rt.invisible){
            rt.noDmgTimer += Time.delta;
            if(rt.noDmgTimer >= NO_DMG_STEALTH_TICKS){
                rt.invisible = true;
                rt.noDmgTimer = 0f;
                daggerCloakPuffEffect.at(unit.x, unit.y, MeleeItems.DAGGER_COLOR);
            }
        }

        if(rt.invisible) unit.apply(daggerInvisBuff, 8f);
        else if(unit.hasEffect(daggerInvisBuff)) unit.unapply(daggerInvisBuff);
    }

    @Override
    public float bodyTwistDeg(Unit unit, float gaitWave){
        DaggerRuntime rt = runtimes.get(unit.id);
        if(rt == null) return 0f;

        float crouchTwist = -11f * rt.crouchBlend;
        if(rt.animTimer > 0f){
            float p = 1f - rt.animTimer;
            switch(rt.activeStep){
                case 0: return -16f * Mathf.sin(p * Mathf.PI);
                case 1: return p < 0.24f
                    ? Mathf.lerp(0f, -24f, p / 0.24f)
                    : Mathf.lerp(-24f, 44f, Interp.pow2Out.apply((p - 0.24f) / 0.76f)) * (1f - Math.max(0f, (p - 0.75f) / 0.25f));
                case 2: return 24f * Mathf.sin(p * Mathf.PI);
                case 3: return -26f * Mathf.sin(p * Mathf.PI);
                case 4: return p < 0.22f
                    ? Mathf.lerp(0f, 36f, p / 0.22f)
                    : Mathf.lerp(36f, -52f, Interp.pow3Out.apply(Math.min(1f, (p - 0.22f) / 0.56f))) * (p > 0.78f ? (1f - (p - 0.78f) / 0.22f) : 1f);
                case 5: return Mathf.lerp(-32f, 38f, Interp.pow2Out.apply(Math.min(1f, p / 0.72f))) * (p > 0.72f ? (1f - (p - 0.72f) / 0.28f) : 1f);
            }
        }
        return crouchTwist + gaitWave * 3.5f;
    }

    @Override
    public void onStrike(Unit unit, WeaponMount mount, float ox, float oy, float angle, MeleeWeapon weapon){
        DaggerRuntime rt = getRuntime(unit.id);
        if(rt.retreatTimer > 0f) return;

        rt.justStruck = true;
        executeDaggerHit(unit, rt, angle, false);
    }

    private void executeDaggerHit(Unit unit, DaggerRuntime rt, float angle, boolean fromLunge){
        boolean wasInvisible = rt.invisible;
        if(rt.invisible) rt.invisible = false;
        rt.noDmgTimer = 0f;

        int step = rt.chainStep;
        rt.activeStep = step;
        rt.chainStep = (rt.chainStep + 1) % 6;
        rt.animTimer = 1f;
        rt.animDur = (step == 1 || step >= 4) ? 9.5f : 7.5f;
        rt.nextReload = (step % 2 == 0) ? PAIR_FAST_RELOAD : PAIR_PAUSE_RELOAD;
        rt.comboResetTimer = 85f;

        Color mixCol = getMixColor(unit);
        MeleeType activeStrike = (step == 1) ? daggerWideStrike : (step >= 4 ? daggerFinisherStrike : daggerQuickStrike);
        activeStrike.accentColor = mixCol;
        int hits = activeStrike.execute(unit, unit.x, unit.y, angle);

        if(step == 0) daggerThrustEffect.at(unit.x, unit.y, angle, mixCol);
        else if(step == 1 || step == 2 || step == 5) daggerSlashFlipEffect.at(unit.x, unit.y, angle, mixCol);
        else daggerSlashEffect.at(unit.x, unit.y, angle, mixCol);

        playSound(getQuickSlashSound(), unit.x, unit.y, step == 5 ? 0.90f : Mathf.random(1.00f, 1.15f), step >= 4 ? 0.88f : 0.78f);

        if(hits > 0){
            rt.smokeHits = Math.min(SMOKE_BOMB_HITS, rt.smokeHits + 1);
            if(rt.smokeHits >= SMOKE_BOMB_HITS){
                triggerSmokeBomb(unit, rt, angle);
            }
        }else if(fromLunge && wasInvisible){
            daggerCloakPuffEffect.at(unit.x, unit.y, MeleeItems.DAGGER_COLOR);
        }
    }

    private void triggerSmokeBomb(Unit unit, DaggerRuntime rt, float strikeAngle){
        rt.smokeHits = 0;
        rt.chainStep = 0;
        rt.disabledTimer = 0f;
        rt.continuousDmgTimer = 0f;
        rt.hitGapTimer = 0f;
        rt.noDmgTimer = 0f;
        rt.invisible = true;
        rt.retreatTimer = SMOKE_RETREAT_TICKS;

        smokeBombEffect.at(unit.x, unit.y, MeleeItems.DAGGER_COLOR);
        playSound(smokeBombSound, unit.x, unit.y, 1f, 0.94f);

        if(unit.controller() instanceof MeleeCommandAI ai){
            ai.triggerCustomDash(strikeAngle + 180f, 6.2f, 5f, (u, ang) ->
                daggerCloakPuffEffect.at(u.x, u.y, MeleeItems.DAGGER_COLOR));
        }
    }

    @Override
    public void onDrawArms(Unit unit, UnitType type, float gaitWave, float sprintBlend, float idleSway){
        if(!outlineLookedUp){
            daggerFrontOutlineRegion = findFirstRegion(type.name + "-dagger-front-outline", "ability-additions-ixen-dagger-front-outline", "ixen-dagger-front-outline");
            daggerBackOutlineRegion = findFirstRegion(type.name + "-dagger-back-outline", "ability-additions-ixen-dagger-back-outline", "ixen-dagger-back-outline");
            outlineLookedUp = true;
        }

        DaggerRuntime rt = getRuntime(unit.id);
        float crouch = rt.crouchBlend;
        float spriteAlpha = Mathf.lerp(1f, 0.28f, crouch);
        float baseRot = unit.rotation - 90f;

        float frontX = Mathf.lerp(-3.6f, -2.5f, crouch) - gaitWave * 0.35f;
        float frontY = Mathf.lerp(5.4f, 4.3f, crouch) + idleSway * 0.25f + gaitWave * 0.55f;
        float frontRot = Mathf.lerp(10f, 24f, crouch) + idleSway * 2.5f - gaitWave * 3.5f;

        float backX = Mathf.lerp(5.2f, 4.1f, crouch) + gaitWave * 0.35f;
        float backY = Mathf.lerp(-1.6f, -2.2f, crouch) - idleSway * 0.2f - gaitWave * 0.65f;
        float backRot = Mathf.lerp(-16f, -28f, crouch) - idleSway * 2.0f + gaitWave * 4.5f;

        float leftFlip = rt.leftReverse * 180f;
        float rightFlip = rt.rightForward * 180f;

        if(rt.animTimer > 0f){
            float p = 1f - rt.animTimer;
            switch(rt.activeStep){
                case 0: {
                    rt.leftReverse = 0f; rt.rightForward = 0f;
                    leftFlip = 0f; rightFlip = 0f;
                    if(p < 0.22f){
                        float w = Interp.pow2Out.apply(p / 0.22f);
                        frontRot = Mathf.lerp(frontRot, -32f, w);
                        frontX = Mathf.lerp(frontX, -2.6f, w);
                        frontY = Mathf.lerp(frontY, 3.0f, w);
                    }else if(p < 0.62f){
                        float s = Interp.pow3Out.apply((p - 0.22f) / 0.40f);
                        frontRot = Mathf.lerp(-32f, -45f, s);
                        frontX = Mathf.lerp(-2.6f, 0.2f, s);
                        frontY = Mathf.lerp(3.0f, 9.8f, s);
                    }else{
                        float r = Interp.pow2In.apply((p - 0.62f) / 0.38f);
                        frontRot = Mathf.lerp(-45f, frontRot, r);
                        frontX = Mathf.lerp(0.2f, frontX, r);
                        frontY = Mathf.lerp(9.8f, frontY, r);
                    }
                    break;
                }
                case 1: {
                    rt.leftReverse = 0f; leftFlip = 0f;
                    float spinProg = Interp.pow2Out.apply(Math.min(1f, p / 0.78f));
                    float orbitAng = Mathf.lerp(-35f, 158f, spinProg);
                    backX = Mathf.cosDeg(orbitAng) * 5.8f;
                    backY = Mathf.sinDeg(orbitAng) * 6.4f + 1.8f;
                    backRot = Mathf.lerp(-26f, 152f, spinProg);
                    if(p > 0.68f){
                        float f = (p - 0.68f) / 0.32f;
                        rt.rightForward = f;
                        rightFlip = f * 180f;
                    }
                    break;
                }
                case 2: {
                    rt.rightForward = 1f; rightFlip = 180f;
                    if(p < 0.24f){
                        float w = Interp.pow2Out.apply(p / 0.24f);
                        backX = Mathf.lerp(backX, 5.4f, w);
                        backY = Mathf.lerp(backY, 4.2f, w);
                        backRot = Mathf.lerp(40f, 84f, w);
                    }else if(p < 0.66f){
                        float s = Interp.pow3Out.apply((p - 0.24f) / 0.42f);
                        backX = Mathf.lerp(5.4f, -2.2f, s);
                        backY = Mathf.lerp(4.2f, 7.6f, s);
                        backRot = Mathf.lerp(84f, -56f, s);
                    }else{
                        float r = Interp.pow2In.apply((p - 0.66f) / 0.34f);
                        backX = Mathf.lerp(-2.2f, backX, r);
                        backY = Mathf.lerp(7.6f, backY, r);
                        backRot = Mathf.lerp(-56f, -20f, r);
                        rt.rightForward = 1f - r;
                        rightFlip = (1f - r) * 180f;
                    }
                    break;
                }
                case 3: {
                    rt.rightForward = 0f; rightFlip = 0f;
                    float flipIn = Math.min(1f, p / 0.28f);
                    rt.leftReverse = flipIn;
                    leftFlip = flipIn * 180f;
                    if(p < 0.24f){
                        float w = Interp.pow2Out.apply(p / 0.24f);
                        frontX = Mathf.lerp(frontX, -5.2f, w);
                        frontY = Mathf.lerp(frontY, 3.6f, w);
                        frontRot = Mathf.lerp(frontRot, 56f, w);
                    }else if(p < 0.68f){
                        float s = Interp.pow3Out.apply((p - 0.24f) / 0.44f);
                        frontX = Mathf.lerp(-5.2f, 3.2f, s);
                        frontY = Mathf.lerp(3.6f, 7.2f, s);
                        frontRot = Mathf.lerp(56f, -68f, s);
                    }else{
                        float r = Interp.pow2In.apply((p - 0.68f) / 0.32f);
                        frontX = Mathf.lerp(3.2f, -4.2f, r);
                        frontY = Mathf.lerp(7.2f, 4.4f, r);
                        frontRot = Mathf.lerp(-68f, 20f, r);
                    }
                    break;
                }
                case 4: {
                    rt.rightForward = 0f; rightFlip = 0f;
                    float turnBack = Math.min(1f, p / 0.34f);
                    rt.leftReverse = 1f - turnBack;
                    leftFlip = (1f - turnBack) * 180f;
                    if(p < 0.24f){
                        float w = Interp.pow2Out.apply(p / 0.24f);
                        frontX = Mathf.lerp(-4.2f, -5.6f, w);
                        frontY = Mathf.lerp(4.4f, 3.4f, w);
                        frontRot = Mathf.lerp(20f, 66f, w);
                    }else if(p < 0.68f){
                        float s = Interp.pow3Out.apply((p - 0.24f) / 0.44f);
                        frontX = Mathf.lerp(-5.6f, 3.6f, s);
                        frontY = Mathf.lerp(3.4f, 7.8f, s);
                        frontRot = Mathf.lerp(66f, -70f, s);
                    }else{
                        float r = Interp.pow2In.apply((p - 0.68f) / 0.32f);
                        frontX = Mathf.lerp(3.6f, frontX, r);
                        frontY = Mathf.lerp(7.8f, frontY, r);
                        frontRot = Mathf.lerp(-70f, frontRot, r);
                    }
                    break;
                }
                case 5: {
                    rt.leftReverse = 0f; rt.rightForward = 0f;
                    leftFlip = 0f; rightFlip = 0f;
                    if(p < 0.22f){
                        float w = Interp.pow2Out.apply(p / 0.22f);
                        backX = Mathf.lerp(backX, 5.8f, w);
                        backY = Mathf.lerp(backY, -2.0f, w);
                        backRot = Mathf.lerp(backRot, -38f, w);
                    }else if(p < 0.66f){
                        float s = Interp.pow3Out.apply((p - 0.22f) / 0.44f);
                        backX = Mathf.lerp(5.8f, -2.4f, s);
                        backY = Mathf.lerp(-2.0f, 7.4f, s);
                        backRot = Mathf.lerp(-38f, 114f, s);
                    }else{
                        float r = Interp.pow2In.apply((p - 0.66f) / 0.34f);
                        backX = Mathf.lerp(-2.4f, backX, r);
                        backY = Mathf.lerp(7.4f, backY, r);
                        backRot = Mathf.lerp(114f, backRot, r);
                    }
                    break;
                }
            }
        }

        float bodyTwist = rt.activeStep >= 4 && rt.animTimer > 0f ? bodyTwistDeg(unit, gaitWave) : 0f;
        float drawBaseRot = baseRot + bodyTwist;

        // Hands follow dagger coordinates while daggers rotate independently
        drawDaggerSprite(unit, type, spriteAlpha, daggerBackRegion, daggerBackOutlineRegion, drawBaseRot, backX, backY, backRot + rightFlip);
        drawDaggerSprite(unit, type, spriteAlpha, daggerFrontRegion, daggerFrontOutlineRegion, drawBaseRot, frontX, frontY, frontRot + leftFlip);

        if(Ixen.armRegion != null && Ixen.armRegion.found()){
            drawGrippedArm(unit, type, spriteAlpha, drawBaseRot, -1, frontX, frontY);
            drawGrippedArm(unit, type, spriteAlpha, drawBaseRot, 1, backX, backY);
        }

        Draw.color();
    }

    private static void drawDaggerSprite(Unit unit, UnitType type, float spriteAlpha, TextureRegion reg, TextureRegion outReg, float baseRot, float localX, float localY, float localRot){
        if(reg == null || !reg.found()) return;
        float dx = unit.x + Angles.trnsx(baseRot, localX, localY);
        float dy = unit.y + Angles.trnsy(baseRot, localX, localY);

        if(outReg != null && outReg.found()){
            type.applyOutlineColor(unit);
            if(spriteAlpha < 0.99f) Draw.alpha(spriteAlpha);
            Draw.rect(outReg, dx, dy, outReg.width * outReg.scl(), outReg.height * outReg.scl(), baseRot + localRot);
        }
        type.applyColor(unit);
        if(spriteAlpha < 0.99f) Draw.alpha(spriteAlpha);
        Draw.rect(reg, dx, dy, reg.width * reg.scl(), reg.height * reg.scl(), baseRot + localRot);
    }

    private static void drawGrippedArm(Unit unit, UnitType type, float spriteAlpha, float baseRot, int sideSign, float gripX, float gripY){
        float px = sideSign * 3.0f, py = -0.5f;
        float targetAng = Angles.angle(px, py, gripX, gripY);
        float deltaRot = targetAng - 90f;
        float reachShift = Mathf.clamp(Mathf.dst(px, py, gripX, gripY) - 3.6f, -2.5f, 3.6f);

        float cos = Mathf.cosDeg(deltaRot), sin = Mathf.sinDeg(deltaRot);
        float localX = Mathf.cosDeg(targetAng) * reachShift + px * (1f - cos) + py * sin;
        float localY = Mathf.sinDeg(targetAng) * reachShift + py * (1f - cos) - px * sin;
        float armX = unit.x + Angles.trnsx(baseRot, localX, localY);
        float armY = unit.y + Angles.trnsy(baseRot, localX, localY);

        if(Ixen.armOutlineRegion != null && Ixen.armOutlineRegion.found()){
            type.applyOutlineColor(unit);
            if(spriteAlpha < 0.99f) Draw.alpha(spriteAlpha);
            Draw.rect(Ixen.armOutlineRegion, armX, armY,
                Ixen.armOutlineRegion.width * Ixen.armOutlineRegion.scl() * sideSign,
                Ixen.armOutlineRegion.height * Ixen.armOutlineRegion.scl(), baseRot + deltaRot);
        }
        type.applyColor(unit);
        if(spriteAlpha < 0.99f) Draw.alpha(spriteAlpha);
        Draw.rect(Ixen.armRegion, armX, armY, Ixen.armRegion.width * Ixen.armRegion.scl() * sideSign, Ixen.armRegion.height * Ixen.armRegion.scl(), baseRot + deltaRot);
    }

    @Override
    public Bar createBar(Unit unit){
        DaggerRuntime rt = getRuntime(unit.id);
        return new Bar(
            () -> rt.retreatTimer > 0f ? "SMOKE RETREAT (" + Mathf.ceil(rt.retreatTimer / 60f) + "s)"
                : rt.disabledTimer > 0f ? "CLOAK DISABLED (" + Mathf.ceil(rt.disabledTimer / 60f) + "s)"
                : rt.invisible ? "INVISIBLE  |  Smoke: " + rt.smokeHits + "/" + SMOKE_BOMB_HITS
                : "Smoke Bomb: " + rt.smokeHits + "/" + SMOKE_BOMB_HITS,
            () -> (rt.invisible || rt.retreatTimer > 0f) ? MeleeItems.DAGGER_COLOR : unit.team.color,
            () -> rt.retreatTimer > 0f ? Mathf.clamp(rt.retreatTimer / SMOKE_RETREAT_TICKS) : Mathf.clamp((float)rt.smokeHits / SMOKE_BOMB_HITS)
        );
    }

    private static Effect createSlashEffect(boolean flipped, float arcSpan){
        return new Effect(11f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float sign = flipped ? -1f : 1f;
            float baseR = 14f + prog * 5f;
            float headOff = sign * Mathf.lerp(-arcSpan * 0.52f, arcSpan * 0.58f, prog);
            Draw.color(e.color, MeleeItems.DAGGER_COLOR, 0.45f);
            Draw.alpha(alpha * 0.80f);
            drawCrescent(e.x, e.y, e.rotation, baseR, 3.8f * alpha, headOff, -sign * arcSpan, 6);
            Draw.color(Color.white, e.color, 0.30f);
            Draw.alpha(alpha * 0.90f);
            drawCrescent(e.x, e.y, e.rotation, baseR + 1.0f, 1.7f * alpha, headOff + sign * 3f, -sign * arcSpan * 0.85f, 6);
            Draw.color();
        }).layer(Layer.effect);
    }

    private static void drawCrescent(float cx, float cy, float baseRot, float r, float maxThickness, float headOffsetDeg, float sweepSpanDeg, int segs){
        for(int i = 0; i < segs; i++){
            float f0 = (float)i / segs, f1 = (float)(i + 1) / segs;
            float a0 = baseRot + headOffsetDeg + sweepSpanDeg * f0, a1 = baseRot + headOffsetDeg + sweepSpanDeg * f1;
            float w0 = Mathf.sin(f0 * Mathf.PI) * maxThickness, w1 = Mathf.sin(f1 * Mathf.PI) * maxThickness;
            Fill.quad(
                cx + Angles.trnsx(a0, r - w0 * 0.5f), cy + Angles.trnsy(a0, r - w0 * 0.5f),
                cx + Angles.trnsx(a0, r + w0 * 0.5f), cy + Angles.trnsy(a0, r + w0 * 0.5f),
                cx + Angles.trnsx(a1, r + w1 * 0.5f), cy + Angles.trnsy(a1, r + w1 * 0.5f),
                cx + Angles.trnsx(a1, r - w1 * 0.5f), cy + Angles.trnsy(a1, r - w1 * 0.5f)
            );
        }
    }

    private static Color getMixColor(Unit unit){ return Tmp.c1.set(MeleeItems.DAGGER_COLOR).lerp(unit.team.color, 0.35f).cpy(); }
    private static Sound getQuickSlashSound(){ return quickSlashSound != Sounds.none ? quickSlashSound : Ixen.punchSound; }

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
        quickSlashSound = loadSoundOgg("quickSlash", "quick-slash", "quickslash", "quick slash");
        smokeBombSound = loadSoundOgg("smokeBomb", "smoke-bomb", "smokebomb", "smoke bomb");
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

    private static DaggerRuntime getRuntime(int id){
        DaggerRuntime rt = runtimes.get(id);
        if(rt == null){ rt = new DaggerRuntime(); runtimes.put(id, rt); }
        return rt;
    }

    private static class DaggerRuntime{
        boolean justStruck = false;
        int chainStep = 0, activeStep = 0;
        float animTimer = 0f, animDur = 8f, nextReload = PAIR_FAST_RELOAD, comboResetTimer = 0f;
        float leftReverse = 0f, rightForward = 0f, crouchBlend = 0f;
        boolean invisible = false;
        float noDmgTimer = 0f, hitGapTimer = 0f, continuousDmgTimer = 0f, disabledTimer = 0f;
        int smokeHits = 0;
        float retreatTimer = 0f;

        void reset(){
            justStruck = false; chainStep = 0; activeStep = 0; animTimer = 0f; animDur = 8f;
            nextReload = PAIR_FAST_RELOAD; comboResetTimer = 0f; leftReverse = 0f; rightForward = 0f; crouchBlend = 0f;
            invisible = false; noDmgTimer = 0f; hitGapTimer = 0f; continuousDmgTimer = 0f; disabledTimer = 0f;
            smokeHits = 0; retreatTimer = 0f;
        }
    }
                                                                                                       }
