package abilityadditions.melee.units;

import abilityadditions.melee.core.*;
import abilityadditions.melee.core.MeleeType.*;
import abilityadditions.melee.items.*;
import arc.*;
import arc.audio.*;
import arc.files.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.scene.ui.layout.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.ai.types.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.abilities.*;
import mindustry.entities.units.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.ui.*;

public class Ixen{

    public static UnitType ixen;
    public static StatusEffect sprintBuff;
    public static StatusEffect swordClassBuff;
    public static StatusEffect kickStun;

    public static Effect trailSmokeEffect;
    public static Effect punchStrikeEffect;
    public static Effect rightKickStrikeEffect;
    public static Effect swordSmearEffect;
    public static Effect swordSmearFlipEffect;
    public static Effect airSlashEffect;
    public static Effect airSlashFlipEffect;
    public static Effect swordChargeSparkEffect;

    public static TextureRegion punchRegion;
    public static TextureRegion rightKickRegion;
    public static TextureRegion airSlashRegion;

    public static Sound punchSound = Sounds.none;
    public static Sound heavyPunchSound = Sounds.none;

    private static final IntMap<IxenState> states = new IntMap<>();
    private static boolean eventsHooked = false;
    private static boolean soundsLoaded = false;

    private static final int KICK_HITS_REQUIRED = 9;
    private static final float KICK_STUN_TICKS = 90f;

    private static final int DOUBLE_SLASH_HITS_REQUIRED = 10;
    private static final float DOUBLE_SLASH_CHARGE_TICKS = 120f;
    private static final float DOUBLE_SLASH_FLIP_DELAY = 12f;

    public static void load(){
        sprintBuff = new StatusEffect("ixen-sprint"){{
            speedMultiplier = 1.28f;
            show = false;
        }};

        swordClassBuff = new StatusEffect("ixen-sword-class"){{
            healthMultiplier = 1.3334f;
            speedMultiplier = 0.95f;
            color = MeleeItems.SWORD_COLOR;
            show = true;
        }};

        kickStun = new StatusEffect("ixen-kick-stun"){{
            disarm = true;
            speedMultiplier = 0.04f;
            reloadMultiplier = 0.04f;
            color = Pal.accent;
            show = true;
        }};

        trailSmokeEffect = new Effect(20f, e -> {
            Draw.color(Color.lightGray, Pal.gray, 0.35f);
            Draw.alpha(0.42f * e.fout());
            Fill.circle(e.x, e.y, 1.9f * e.fout() + 0.55f);
        }).layer(Layer.debris);

        punchStrikeEffect = new Effect(14f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float startDist = 5f;
            float endDist = 17f;

            if(punchRegion != null && punchRegion.found()){
                float w = punchRegion.width * punchRegion.scl();
                float h = punchRegion.height * punchRegion.scl();

                for(int t = 3; t >= 1; t--){
                    float tf = Math.max(0f, prog - t * 0.16f);
                    float dist = Mathf.lerp(startDist, endDist, tf);
                    float px = e.x + Angles.trnsx(e.rotation, dist);
                    float py = e.y + Angles.trnsy(e.rotation, dist);
                    Draw.color(e.color, Color.white, 0.15f);
                    Draw.alpha(alpha * (0.26f / t));
                    Draw.rect(punchRegion, px, py, w * (1f - t * 0.06f), h * (1f - t * 0.06f), e.rotation - 90f);
                }

                float mainDist = Mathf.lerp(startDist, endDist, prog);
                float mx = e.x + Angles.trnsx(e.rotation, mainDist);
                float my = e.y + Angles.trnsy(e.rotation, mainDist);
                Draw.color(e.color, Color.white, 0.30f);
                Draw.alpha(alpha * 0.95f);
                Draw.rect(punchRegion, mx, my, w, h, e.rotation - 90f);
            }else{
                float mx = e.x + Angles.trnsx(e.rotation, Mathf.lerp(startDist, endDist, prog));
                float my = e.y + Angles.trnsy(e.rotation, Mathf.lerp(startDist, endDist, prog));
                Draw.color(e.color, Color.white, 0.3f);
                Draw.alpha(alpha * 0.85f);
                Drawf.tri(mx, my, 4.5f * alpha, 11f, e.rotation);
            }
            Draw.color();
        }).layer(Layer.effect);

        rightKickStrikeEffect = new Effect(20f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float startDist = 6f;
            float endDist = 21f;

            if(rightKickRegion != null && rightKickRegion.found()){
                float w = rightKickRegion.width * rightKickRegion.scl();
                float h = rightKickRegion.height * rightKickRegion.scl();

                for(int t = 4; t >= 1; t--){
                    float tf = Math.max(0f, prog - t * 0.13f);
                    float dist = Mathf.lerp(startDist, endDist, tf);
                    float kx = e.x + Angles.trnsx(e.rotation, dist);
                    float ky = e.y + Angles.trnsy(e.rotation, dist);
                    Draw.color(e.color, Color.white, 0.2f);
                    Draw.alpha(alpha * (0.30f / t));
                    Draw.rect(rightKickRegion, kx, ky, w * (1f - t * 0.05f), h * (1f - t * 0.05f), e.rotation - 90f);
                }

                float mainDist = Mathf.lerp(startDist, endDist, prog);
                float mx = e.x + Angles.trnsx(e.rotation, mainDist);
                float my = e.y + Angles.trnsy(e.rotation, mainDist);
                Draw.color(e.color, Color.white, 0.38f);
                Draw.alpha(alpha);
                Draw.rect(rightKickRegion, mx, my, w * 1.08f, h * 1.08f, e.rotation - 90f);
            }else{
                float mx = e.x + Angles.trnsx(e.rotation, Mathf.lerp(startDist, endDist, prog));
                float my = e.y + Angles.trnsy(e.rotation, Mathf.lerp(startDist, endDist, prog));
                Draw.color(e.color, Color.white, 0.35f);
                Draw.alpha(alpha * 0.9f);
                Drawf.tri(mx, my, 7f * alpha, 15f, e.rotation);
            }

            Draw.color(e.color, Color.white, 0.4f);
            Draw.alpha(alpha * 0.8f);
            Lines.stroke(2.4f * alpha);
            Lines.arc(e.x, e.y, 12f + prog * 13f, 0.34f, e.rotation - 61f);
            Draw.color();
        }).layer(Layer.effect);

        swordSmearEffect = createSwordSmearEffect(false);
        swordSmearFlipEffect = createSwordSmearEffect(true);

        airSlashEffect = createAirSlashEffect(false);
        airSlashFlipEffect = createAirSlashEffect(true);

        swordChargeSparkEffect = new Effect(18f, e -> {
            float dist = 4f + e.fin() * 9f;
            float px = e.x + Angles.trnsx(e.rotation, dist);
            float py = e.y + Angles.trnsy(e.rotation, dist);
            Draw.color(MeleeItems.SWORD_COLOR, Color.white, 0.45f);
            Draw.alpha(e.fout() * 0.85f);
            Fill.circle(px, py, 1.8f * e.fout() + 0.5f);
            Draw.color();
        }).layer(Layer.effect);

        MeleeType jabStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 23f;
            halfWidth = 6.5f;
            damage = 32f;
            buildingDamageMultiplier = 1.15f;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 0.5f;
            hitEffect = Fx.hitBulletColor;
        }};

        MeleeType crossStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 25f;
            halfWidth = 7.5f;
            damage = 46f;
            buildingDamageMultiplier = 1.25f;
            maxTargets = 3;
            hitGround = true;
            hitAir = false;
            knockback = 2.2f;
            hitEffect = Fx.hitBulletColor;
        }};

        MeleeType rightKickStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 28f;
            arcAngle = 115f;
            damage = 92f;
            buildingDamageMultiplier = 1.4f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 5.4f;
            lungeSpeed = 0.85f;
            shake = 1.6f;
            hitStatus = kickStun;
            hitStatusDuration = KICK_STUN_TICKS;
            hitEffect = Fx.flakExplosion;
        }};

        MeleeType swordSlashStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 34f;
            arcAngle = 135f;
            damage = 56f;
            buildingDamageMultiplier = 1.35f;
            maxTargets = 4;
            hitGround = true;
            hitAir = false;
            knockback = 1.8f;
            hitEffect = Fx.hitBulletColor;
        }};

        MeleeType doubleSlashFirst = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 42f;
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

        MeleeType doubleSlashSecond = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 42f;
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

        MeleeWeapon ixenWeapon = new MeleeWeapon("", jabStrike){{
            x = 0f;
            y = 2f;
            shootX = 0f;
            shootY = 3f;
            reload = 20f;
            mirror = false;
            rotate = false;
            recoil = 0f;
            shootCone = 55f;
            shootSound = Sounds.none;

            strikeHandler = (unit, mount, ox, oy, angle, weapon) -> {
                IxenState st = getState(unit.id);
                Color teamCol = unit.team.color;

                if(st.hasSword){
                    if(st.doubleSlashCharging || st.doubleSlashSecondPending){
                        return;
                    }

                    if(st.swordHits >= DOUBLE_SLASH_HITS_REQUIRED){
                        st.swordHits = 0;
                        st.doubleSlashCharging = true;
                        st.doubleSlashChargeTimer = DOUBLE_SLASH_CHARGE_TICKS;
                        st.doubleSlashAngle = angle;
                        if(unit.controller() instanceof MeleeCommandAI ai){
                            ai.combatPaused = true;
                        }
                        return;
                    }

                    st.swordBackhand = !st.swordBackhand;
                    st.swordSwingAnim = 1f;
                    st.swordSwingFlip = st.swordBackhand;

                    Color mixCol = Tmp.c1.set(MeleeItems.SWORD_COLOR).lerp(teamCol, 0.38f).cpy();
                    swordSlashStrike.accentColor = mixCol;
                    int hits = swordSlashStrike.execute(unit, unit.x, unit.y, angle);

                    (st.swordBackhand ? swordSmearFlipEffect : swordSmearEffect).at(unit.x, unit.y, angle, mixCol);
                    playSound(punchSound, unit.x, unit.y, st.swordBackhand ? 0.84f : 0.94f, 0.85f);

                    if(hits > 0){
                        st.swordHits = Math.min(DOUBLE_SLASH_HITS_REQUIRED, st.swordHits + 1);
                    }
                    return;
                }

                if(st.kickHits >= KICK_HITS_REQUIRED){
                    st.kickHits = 0;
                    st.kickAnim = 1f;
                    rightKickStrike.accentColor = teamCol;
                    rightKickStrike.execute(unit, unit.x, unit.y, angle);
                    rightKickStrikeEffect.at(unit.x, unit.y, angle, teamCol);
                    playSound(heavyPunchSound, unit.x, unit.y, Mathf.random(0.95f, 1.05f), 0.9f);
                    return;
                }

                st.isCross = !st.isCross;
                int strikeSign = st.isCross ? 1 : -1;
                if(strikeSign < 0){
                    st.leftPunchAnim = 1f;
                    st.leftCrossStyle = false;
                }else{
                    st.rightPunchAnim = 1f;
                    st.rightCrossStyle = true;
                }

                float shoulderSide = strikeSign * 4.2f;
                float spawnX = unit.x + Angles.trnsx(angle - 90f, shoulderSide) + Angles.trnsx(angle, 2f);
                float spawnY = unit.y + Angles.trnsy(angle - 90f, shoulderSide) + Angles.trnsy(angle, 2f);

                MeleeType activeStrike = st.isCross ? crossStrike : jabStrike;
                activeStrike.accentColor = teamCol;
                int hits = activeStrike.execute(unit, unit.x, unit.y, angle);

                punchStrikeEffect.at(spawnX, spawnY, angle, teamCol);
                playSound(punchSound, unit.x, unit.y, st.isCross ? Mathf.random(0.88f, 0.96f) : Mathf.random(1.02f, 1.12f), 0.78f);

                if(hits > 0){
                    st.kickHits = Math.min(KICK_HITS_REQUIRED, st.kickHits + 1);
                }
            };
        }};

        ixen = new UnitType("ixen"){
            public TextureRegion armRegion;
            public TextureRegion armOutlineRegion;
            public TextureRegion legOutlineRegion;
            public TextureRegion swordArmRegion;
            public TextureRegion swordArmOutlineRegion;
            public TextureRegion classFlagTeamRegion;
            public TextureRegion classFlagClassRegion;
            private boolean extraLookedUp = false;

            {
                localizedName = "Ixen";
                description = "Tier 1 agile melee brawler. Sprints across long gaps, orbits targets, unleashes a 1.5s-stun Right Kick every 9 hits, or equips Sword Class (T1) for heavy two-handed slashes and Double Slash.";
                constructor = MechUnit::create;
                aiController = () -> createAI();
                controller = u -> createAI();

                playerControllable = false;

                flying = false;
                speed = 0.62f;
                rotateSpeed = 11f;
                baseRotateSpeed = 11f;
                hitSize = 9f;
                range = 24f;
                health = 270f;
                armor = 6f;
                drag = 0.35f;
                accel = 0.55f;

                targetAir = false;
                targetGround = true;
                autoFindTarget = false;
                faceTarget = true;
                omniMovement = true;
                mechStepParticles = false;

                stepSound = UnitTypes.dagger != null ? UnitTypes.dagger.stepSound : Sounds.mechStepSmall;
                stepSoundVolume = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundVolume : 0.45f;
                stepSoundPitch = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundPitch : 1f;
                stepSoundPitchRange = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundPitchRange : 0.1f;

                allowedInPayloads = true;

                weapons.add(ixenWeapon);
                abilities.add(new IxenClassAbility(doubleSlashFirst, doubleSlashSecond));
            }

            @Override
            public void load(){
                super.load();
                armRegion = Core.atlas.find(name + "-arm");
                armOutlineRegion = Core.atlas.find(name + "-arm-outline");
                legOutlineRegion = Core.atlas.find(name + "-leg-outline");
                swordArmRegion = Core.atlas.find(name + "-sword-arm");
                swordArmOutlineRegion = Core.atlas.find(name + "-sword-arm-outline");
                classFlagTeamRegion = Core.atlas.find(name + "-classFlag-team");
                classFlagClassRegion = Core.atlas.find(name + "-classFlag-class");
                extraLookedUp = false;

                punchRegion = Core.atlas.find("ability-additions-punch");
                if(!punchRegion.found()) punchRegion = Core.atlas.find("punch");

                rightKickRegion = Core.atlas.find("ability-additions-right-kick");
                if(!rightKickRegion.found()) rightKickRegion = Core.atlas.find("right-kick");

                airSlashRegion = Core.atlas.find("ability-additions-air-slash");
                if(!airSlashRegion.found()) airSlashRegion = Core.atlas.find("air-slash");
            }

            @Override
            public void createIcons(MultiPacker packer){
                super.createIcons(packer);
                try{
                    TextureRegion flagReg = Core.atlas.find(name + "-classFlag");
                    if(flagReg != null && flagReg.found()){
                        PixmapRegion src = Core.atlas.getPixmap(flagReg);
                        Pixmap teamPix = new Pixmap(src.width, src.height);
                        Pixmap classPix = new Pixmap(src.width, src.height);

                        for(int y = 0; y < src.height; y++){
                            for(int x = 0; x < src.width; x++){
                                int raw = src.get(x, y);
                                Tmp.c1.set(raw);
                                if(Tmp.c1.a <= 0.01f) continue;

                                if(Tmp.c1.r >= 0.95f && Tmp.c1.g >= 0.95f && Tmp.c1.b >= 0.95f){
                                    teamPix.setRaw(x, y, Color.rgba8888(1f, 1f, 1f, Tmp.c1.a));
                                }else{
                                    float lum = (Tmp.c1.r + Tmp.c1.g + Tmp.c1.b) / 3f;
                                    float bright = Mathf.clamp(lum / 0.78f, 0.25f, 1f);
                                    classPix.setRaw(x, y, Color.rgba8888(bright, bright, bright, Tmp.c1.a));
                                }
                            }
                        }

                        packer.add(MultiPacker.PageType.main, name + "-classFlag-team", teamPix);
                        packer.add(MultiPacker.PageType.main, name + "-classFlag-class", classPix);
                        teamPix.dispose();
                        classPix.dispose();
                    }
                }catch(Throwable t){
                    Log.err("[AbilityAdditions] Failed splitting ixen-classFlag", t);
                }
            }

            @Override
            public void getRegionsToOutline(Seq<TextureRegion> out){
                super.getRegionsToOutline(out);
                if(armRegion != null && armRegion.found()){
                    out.add(armRegion);
                }
                if(swordArmRegion != null && swordArmRegion.found()){
                    out.add(swordArmRegion);
                }
            }

            @Override
            public void update(Unit unit){
                super.update(unit);

                if(!(unit.controller() instanceof MeleeCommandAI) && !unit.isPlayer()){
                    UnitController prev = unit.controller();
                    MeleeCommandAI next = createAI();
                    if(prev instanceof CommandAI old){
                        next.command = old.command;
                        next.targetPos = old.targetPos;
                        if(!(old.attackTarget instanceof Unit u && u.isFlying())){
                            next.attackTarget = old.attackTarget;
                        }
                    }
                    unit.controller(next);
                }

                IxenState st = getState(unit.id);
                if(st.hasSword){
                    unit.apply(swordClassBuff, 10f);
                    if(unit.mounts != null && unit.mounts.length > 0){
                        unit.mounts[0].reload = Math.min(unit.mounts[0].reload, 26f);
                    }
                }

                if(unit.controller() instanceof MeleeCommandAI ai){
                    ai.meleeEdgeReach = st.hasSword ? 34f : 24f;
                    ai.desiredEdgeDist = st.hasSword ? 20f : 16f;
                    ai.combatPaused = st.doubleSlashCharging;
                }

                if(!st.posInit){
                    st.posInit = true;
                    st.prevX = unit.x;
                    st.prevY = unit.y;
                }
                float stepDist = Mathf.dst(unit.x, unit.y, st.prevX, st.prevY);
                st.prevX = unit.x;
                st.prevY = unit.y;

                boolean sprinting = false;
                boolean lunging = false;
                if(unit.controller() instanceof MeleeCommandAI ai){
                    sprinting = ai.sprinting;
                    lunging = ai.dashTimer > 0f;
                }

                float moveSpeed = unit.vel.len();
                if(stepDist > 0.02f || moveSpeed > 0.04f){
                    float prevSin = Mathf.sin(st.gaitPhase);
                    float speedMul = sprinting ? 1.38f : 1.0f;
                    st.gaitPhase += Math.max(stepDist, moveSpeed * Time.delta * 0.5f) * 0.24f * speedMul;
                    float curSin = Mathf.sin(st.gaitPhase);

                    if((prevSin < 0f && curSin >= 0f) || (prevSin > 0f && curSin <= 0f)){
                        if(!Vars.headless && stepSound != null && stepSound != Sounds.none){
                            stepSound.at(unit.x, unit.y, stepSoundPitch + Mathf.range(stepSoundPitchRange), stepSoundVolume);
                        }
                        if(Mathf.chance(0.7f)){
                            Fx.unitLandSmall.at(unit.x, unit.y, unit.hitSize * 0.45f, unit.floorOn().mapColor);
                        }
                    }

                    st.moveBlend = Mathf.lerpDelta(st.moveBlend, Mathf.clamp(Math.max(stepDist, moveSpeed) / Math.max(0.05f, speed)), 0.25f);
                }else{
                    st.moveBlend = Mathf.lerpDelta(st.moveBlend, 0f, 0.22f);
                }

                st.idlePhase += Time.delta * 0.055f;
                st.sprintBlend = Mathf.lerpDelta(st.sprintBlend, sprinting ? 1f : 0f, 0.18f);
                st.lungeBlend = Mathf.lerpDelta(st.lungeBlend, lunging ? 1f : 0f, lunging ? 0.45f : 0.16f);

                if(st.leftPunchAnim > 0f){
                    st.leftPunchAnim = Math.max(0f, st.leftPunchAnim - Time.delta / 13f);
                }
                if(st.rightPunchAnim > 0f){
                    st.rightPunchAnim = Math.max(0f, st.rightPunchAnim - Time.delta / 14f);
                }
                if(st.kickAnim > 0f){
                    st.kickAnim = Math.max(0f, st.kickAnim - Time.delta / 18f);
                }
                if(st.swordSwingAnim > 0f){
                    st.swordSwingAnim = Math.max(0f, st.swordSwingAnim - Time.delta / (st.doubleSlashActiveAnim ? 16f : 18f));
                    if(st.swordSwingAnim <= 0f){
                        st.doubleSlashActiveAnim = false;
                    }
                }

                float targetTwist = 0f;
                if(st.hasSword){
                    if(st.doubleSlashCharging){
                        float ch = 1f - Mathf.clamp(st.doubleSlashChargeTimer / DOUBLE_SLASH_CHARGE_TICKS);
                        targetTwist = -22f * ch;
                    }else if(st.swordSwingAnim > 0f){
                        float sign = st.swordSwingFlip ? -1f : 1f;
                        float p = 1f - st.swordSwingAnim;
                        if(p < 0.25f){
                            targetTwist = sign * -18f * Interp.pow2Out.apply(p / 0.25f);
                        }else if(p < 0.62f){
                            float t = (p - 0.25f) / 0.37f;
                            targetTwist = sign * Mathf.lerp(-18f, 24f, Interp.pow3Out.apply(t));
                        }else{
                            float t = (p - 0.62f) / 0.38f;
                            targetTwist = sign * Mathf.lerp(24f, 0f, Interp.pow2In.apply(t));
                        }
                    }else{
                        targetTwist = Mathf.sin(st.gaitPhase) * st.moveBlend * 4.5f;
                    }
                }
                st.bodyTwistDeg = Mathf.lerpDelta(st.bodyTwistDeg, targetTwist, 0.35f);

                if(sprinting){
                    unit.apply(sprintBuff, 8f);
                    if(moveSpeed > 0.2f && Mathf.chanceDelta(0.32f)){
                        emitTrailSmoke(unit);
                    }
                }else if(unit.hasEffect(sprintBuff)){
                    unit.unapply(sprintBuff);
                }

                if(lunging && Mathf.chanceDelta(0.85f)){
                    emitTrailSmoke(unit);
                }
            }

            @Override
            public void drawMech(Mechc mech){
                Unit unit = (Unit)mech;

                if(!extraLookedUp){
                    armOutlineRegion = Core.atlas.find(name + "-arm-outline");
                    legOutlineRegion = Core.atlas.find(name + "-leg-outline");
                    swordArmOutlineRegion = Core.atlas.find(name + "-sword-arm-outline");
                    if(classFlagTeamRegion == null || !classFlagTeamRegion.found()){
                        classFlagTeamRegion = Core.atlas.find(name + "-classFlag-team");
                    }
                    if(classFlagClassRegion == null || !classFlagClassRegion.found()){
                        classFlagClassRegion = Core.atlas.find(name + "-classFlag-class");
                    }
                    extraLookedUp = true;
                }

                IxenState st = states.get(unit.id);
                float gaitWave = st != null ? Mathf.sin(st.gaitPhase) * st.moveBlend : 0f;
                float moveBlend = st != null ? st.moveBlend : 0f;
                float sprintBlend = st != null ? st.sprintBlend : 0f;
                float lungeBlend = st != null ? st.lungeBlend : 0f;
                float idleSway = st != null ? Mathf.sin(st.idlePhase) * (1f - moveBlend * 0.8f) : 0f;

                float legStride = Mathf.lerp(1.55f, 2.05f, sprintBlend);
                float kickVal = st != null ? st.kickAnim : 0f;
                float kickCurve = kickVal > 0f ? Mathf.sin(kickVal * Mathf.PI) : 0f;
                float legRot = unit.rotation - 90f;

                if(legRegion != null && legRegion.found()){
                    float lw = legRegion.width * legRegion.scl();
                    float lh = legRegion.height * legRegion.scl();

                    for(int i : Mathf.signs){
                        float legShift = (i * gaitWave) * legStride;
                        float legAng = 0f;

                        if(i == 1 && kickVal > 0f){
                            if(kickVal > 0.72f){
                                float wind = (kickVal - 0.72f) / 0.28f;
                                legShift -= wind * 2.0f;
                                legAng = -wind * 15f;
                            }else{
                                legShift += kickCurve * 4.8f;
                                legAng = kickCurve * 22f;
                            }
                        }

                        float lx = unit.x + Angles.trnsx(unit.rotation, legShift);
                        float ly = unit.y + Angles.trnsy(unit.rotation, legShift);

                        if(legOutlineRegion != null && legOutlineRegion.found()){
                            applyOutlineColor(unit);
                            Draw.rect(legOutlineRegion, lx, ly,
                                legOutlineRegion.width * legOutlineRegion.scl() * i,
                                legOutlineRegion.height * legOutlineRegion.scl(),
                                legRot + legAng);
                        }
                        applyColor(unit);
                        Draw.rect(legRegion, lx, ly, lw * i, lh, legRot + legAng);
                    }
                }

                if(baseRegion != null && baseRegion.found()){
                    applyColor(unit);
                    Draw.rect(baseRegion, unit.x, unit.y, legRot);
                }

                if(st != null && st.hasSword && swordArmRegion != null && swordArmRegion.found()){
                    drawSwordArms(unit, st, gaitWave, sprintBlend);
                }else if(armRegion != null && armRegion.found()){
                    drawUnarmedArms(unit, st, gaitWave, moveBlend, sprintBlend, lungeBlend, idleSway, kickCurve);
                }

                Draw.color();
            }

            private void drawUnarmedArms(Unit unit, @Nullable IxenState st, float gaitWave, float moveBlend, float sprintBlend, float lungeBlend, float idleSway, float kickCurve){
                float armStride = Mathf.lerp(1.4f, 2.0f, sprintBlend);
                float swingDeg = Mathf.lerp(8.5f, 13.5f, sprintBlend);
                float baseRot = unit.rotation - 90f;

                float aw = armRegion.width * armRegion.scl();
                float ah = armRegion.height * armRegion.scl();

                for(int i : Mathf.signs){
                    float armWave = -i * gaitWave;
                    float forwardShift = 1.4f + armWave * armStride + 2.2f * lungeBlend;
                    float sideShift = 0f;
                    float deltaRot = i * (armWave * swingDeg + idleSway * 2.0f - sprintBlend * 4f + lungeBlend * 6f);

                    float punchVal = st != null ? (i < 0 ? st.leftPunchAnim : st.rightPunchAnim) : 0f;
                    boolean crossStyle = st != null && (i < 0 ? st.leftCrossStyle : st.rightCrossStyle);
                    if(punchVal > 0f){
                        float snap = punchVal > 0.7f
                            ? Interp.pow2Out.apply((1f - punchVal) / 0.3f)
                            : Interp.pow2In.apply(punchVal / 0.7f);
                        forwardShift += snap * (crossStyle ? 6.2f : 5.0f);
                        sideShift -= i * snap * (crossStyle ? 1.2f : 0.35f);
                        deltaRot += i * snap * (crossStyle ? 18f : 7f);
                    }

                    if(kickCurve > 0f){
                        forwardShift -= i * kickCurve * 1.2f;
                    }

                    float px = i * 3.0f;
                    float py = -0.5f;
                    float cos = Mathf.cosDeg(deltaRot);
                    float sin = Mathf.sinDeg(deltaRot);
                    float pivOffX = px * (1f - cos) + py * sin;
                    float pivOffY = py * (1f - cos) - px * sin;

                    float localX = sideShift + pivOffX;
                    float localY = forwardShift + pivOffY;
                    float armX = unit.x + Angles.trnsx(baseRot, localX, localY);
                    float armY = unit.y + Angles.trnsy(baseRot, localX, localY);

                    if(armOutlineRegion != null && armOutlineRegion.found()){
                        applyOutlineColor(unit);
                        Draw.rect(armOutlineRegion, armX, armY,
                            armOutlineRegion.width * armOutlineRegion.scl() * i,
                            armOutlineRegion.height * armOutlineRegion.scl(),
                            baseRot + deltaRot);
                    }
                    applyColor(unit);
                    Draw.rect(armRegion, armX, armY, aw * i, ah, baseRot + deltaRot);
                }
            }

            private void drawSwordArms(Unit unit, IxenState st, float gaitWave, float sprintBlend){
                float baseRot = unit.rotation - 90f;
                float flipSign = st.swordSwingFlip ? -1f : 1f;
                float swordRot = 0f;
                float forwardPush = 0f;

                if(st.doubleSlashCharging){
                    float ch = 1f - Mathf.clamp(st.doubleSlashChargeTimer / DOUBLE_SLASH_CHARGE_TICKS);
                    swordRot = -16f * ch + Mathf.range(1.2f * ch);
                }else if(st.swordSwingAnim > 0f){
                    float p = 1f - st.swordSwingAnim;
                    float lagWave;
                    if(p < 0.32f){
                        lagWave = Mathf.lerp(0f, -18f, Interp.pow2Out.apply(p / 0.32f));
                    }else if(p < 0.72f){
                        float t = (p - 0.32f) / 0.40f;
                        lagWave = Mathf.lerp(-18f, 118f, Interp.pow3Out.apply(t));
                        forwardPush = Mathf.sin(t * Mathf.PI) * 2.6f;
                    }else{
                        float t = (p - 0.72f) / 0.28f;
                        lagWave = Mathf.lerp(118f, 0f, Interp.pow2In.apply(t));
                    }
                    swordRot = flipSign * lagWave;
                }else{
                    swordRot = -gaitWave * Mathf.lerp(5f, 9f, sprintBlend) - sprintBlend * 8f;
                }

                float px = flipSign * 2.2f;
                float py = 1.2f;
                float cos = Mathf.cosDeg(swordRot);
                float sin = Mathf.sinDeg(swordRot);
                float pivOffX = px * (1f - cos) + py * sin;
                float pivOffY = py * (1f - cos) - px * sin + forwardPush;

                float drawX = unit.x + Angles.trnsx(baseRot, pivOffX, pivOffY);
                float drawY = unit.y + Angles.trnsy(baseRot, pivOffX, pivOffY);
                float sw = swordArmRegion.width * swordArmRegion.scl() * flipSign;
                float sh = swordArmRegion.height * swordArmRegion.scl();

                if(swordArmOutlineRegion != null && swordArmOutlineRegion.found()){
                    applyOutlineColor(unit);
                    Draw.rect(swordArmOutlineRegion, drawX, drawY,
                        swordArmOutlineRegion.width * swordArmOutlineRegion.scl() * flipSign,
                        swordArmOutlineRegion.height * swordArmOutlineRegion.scl(),
                        baseRot + swordRot);
                }

                applyColor(unit);
                Draw.rect(swordArmRegion, drawX, drawY, sw, sh, baseRot + swordRot);

                if(st.doubleSlashCharging){
                    float pulse = 0.45f + Mathf.absin(Time.time, 2.2f, 0.4f);
                    Draw.blend(Blending.additive);
                    Draw.color(MeleeItems.SWORD_COLOR, Color.white, 0.35f);
                    Draw.alpha(pulse);
                    Draw.rect(swordArmRegion, drawX, drawY, sw * 1.04f, sh * 1.04f, baseRot + swordRot);
                    Draw.blend();
                    Draw.color();
                }
            }

            @Override
            public void drawBody(Unit unit){
                IxenState st = states.get(unit.id);
                float twist = st != null && st.hasSword ? st.bodyTwistDeg : 0f;
                unit.rotation += twist;
                super.drawBody(unit);
                unit.rotation -= twist;
            }

            @Override
            public void drawCell(Unit unit){
                IxenState st = states.get(unit.id);
                float twist = st != null && st.hasSword ? st.bodyTwistDeg : 0f;
                unit.rotation += twist;
                super.drawCell(unit);

                if(st != null && st.hasSword){
                    float rot = unit.rotation - 90f;
                    if(classFlagClassRegion != null && classFlagClassRegion.found()){
                        Draw.color(MeleeItems.SWORD_COLOR);
                        Draw.rect(classFlagClassRegion, unit.x, unit.y, rot);
                    }
                    if(classFlagTeamRegion != null && classFlagTeamRegion.found()){
                        Draw.color(unit.team.color);
                        Draw.rect(classFlagTeamRegion, unit.x, unit.y, rot);
                    }
                    Draw.color();
                }

                unit.rotation -= twist;
            }
        };
    }

    private static Effect createSwordSmearEffect(boolean flipped){
        return new Effect(14f, e -> {
            float prog = Interp.pow3Out.apply(e.fin());
            float alpha = e.fout();
            float dir = flipped ? -1f : 1f;
            float rad = 17f + prog * 7f;
            float headAng = e.rotation + dir * Mathf.lerp(-66f, 66f, prog);
            float sweepSpan = 0.34f * (1f - e.fin() * 0.35f);
            float startAng = headAng - (dir > 0 ? sweepSpan * 360f : 0f);

            Draw.blend(Blending.additive);
            // Outer colored smear arc
            Draw.color(e.color, Color.orange, 0.25f);
            Draw.alpha(alpha * 0.78f);
            Lines.stroke(4.8f * alpha);
            Lines.arc(e.x, e.y, rad, sweepSpan, startAng);

            // Mid bright crescent
            Draw.color(e.color, Color.white, 0.55f);
            Draw.alpha(alpha * 0.90f);
            Lines.stroke(2.4f * alpha);
            Lines.arc(e.x, e.y, rad + 1.5f, sweepSpan * 0.85f, headAng - (dir > 0 ? sweepSpan * 0.85f * 360f : 0f));

            // Sharp white-hot blade tip streak
            float tipX = e.x + Angles.trnsx(headAng, rad + 2f);
            float tipY = e.y + Angles.trnsy(headAng, rad + 2f);
            Draw.color(Color.white, e.color, 0.25f);
            Draw.alpha(alpha * 0.95f);
            Drawf.tri(tipX, tipY, 2.8f * alpha, 11f * alpha, headAng + dir * 90f);
            Draw.blend();
            Draw.color();
        }).layer(Layer.effect);
    }

    private static Effect createAirSlashEffect(boolean flipped){
        return new Effect(22f, e -> {
            float prog = Interp.pow2Out.apply(e.fin());
            float alpha = e.fout();
            float startDist = 7f;
            float endDist = 38f;
            float flipW = flipped ? -1f : 1f;

            if(airSlashRegion != null && airSlashRegion.found()){
                float baseW = airSlashRegion.width * airSlashRegion.scl();
                float baseH = airSlashRegion.height * airSlashRegion.scl();
                float scale = (30f / Math.max(8f, Math.max(baseW, baseH))) * (0.78f + prog * 0.42f);

                // 4 fading trail copies behind the 98x98 air slash
                for(int t = 4; t >= 1; t--){
                    float tf = Math.max(0f, prog - t * 0.11f);
                    float dist = Mathf.lerp(startDist, endDist, tf);
                    float tx = e.x + Angles.trnsx(e.rotation, dist);
                    float ty = e.y + Angles.trnsy(e.rotation, dist);
                    float tScale = scale * (1f - t * 0.07f);
                    Draw.blend(Blending.additive);
                    Draw.color(e.color, Color.white, 0.2f);
                    Draw.alpha(alpha * (0.34f / t));
                    Draw.rect(airSlashRegion, tx, ty, baseW * tScale * flipW, baseH * tScale, e.rotation - 90f);
                    Draw.blend();
                }

                float mainDist = Mathf.lerp(startDist, endDist, prog);
                float ax = e.x + Angles.trnsx(e.rotation, mainDist);
                float ay = e.y + Angles.trnsy(e.rotation, mainDist);
                Draw.color(e.color, Color.white, 0.35f);
                Draw.alpha(alpha * 0.96f);
                Draw.rect(airSlashRegion, ax, ay, baseW * scale * flipW, baseH * scale, e.rotation - 90f);
            }else{
                float dist = Mathf.lerp(startDist, endDist, prog);
                Draw.color(e.color, Color.white, 0.35f);
                Draw.alpha(alpha * 0.85f);
                Lines.stroke(3.2f * alpha);
                Lines.arc(e.x + Angles.trnsx(e.rotation, dist * 0.35f), e.y + Angles.trnsy(e.rotation, dist * 0.35f), 16f + prog * 18f, 0.40f, e.rotation - 72f);
            }
            Draw.color();
        }).layer(Layer.effect + 0.05f);
    }

    public static void init(){
        resolveSounds();
        if(eventsHooked) return;
        eventsHooked = true;

        Events.on(UnitDamageEvent.class, e -> {
            if(e.unit != null && e.unit.type == ixen && e.unit.controller() instanceof MeleeCommandAI ai){
                ai.notifyThreatened();
            }
        });

        Events.on(ResetEvent.class, e -> states.clear());
    }

    public static boolean hasClass(Unit unit){
        IxenState st = states.get(unit.id);
        return st != null && st.hasSword;
    }

    public static boolean equipSword(Unit unit){
        if(unit == null || unit.dead || unit.type != ixen) return false;
        IxenState st = getState(unit.id);
        if(st.hasSword) return false;

        float hpFrac = unit.healthf();
        st.hasSword = true;
        st.swordHits = 0;
        st.kickHits = 0;
        st.kickAnim = 0f;
        unit.apply(swordClassBuff, 10f);
        unit.health = Math.max(1f, unit.maxHealth * hpFrac);
        return true;
    }

    public static boolean unequipClass(Unit unit){
        if(unit == null || unit.dead || unit.type != ixen) return false;
        IxenState st = states.get(unit.id);
        if(!st.hasSword) return false;

        float hpFrac = unit.healthf();
        st.hasSword = false;
        st.swordHits = 0;
        st.doubleSlashCharging = false;
        st.doubleSlashSecondPending = false;
        unit.unapply(swordClassBuff);
        unit.health = Math.max(1f, unit.maxHealth * hpFrac);
        return true;
    }

    public static class IxenClassAbility extends Ability{
        private final MeleeType slash1;
        private final MeleeType slash2;

        public IxenClassAbility(MeleeType slash1, MeleeType slash2){
            this.slash1 = slash1;
            this.slash2 = slash2;
        }

        @Override
        public String localized(){
            return "Right Kick / Double Slash";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Unarmed: every 9 hits unleashes a 2x-damage 1.5s-stun Right Kick. With Sword Class (T1): every 10 hits charges 2s for a two-hit Double Slash (95 -> 72 piercing AoE damage) with air-slash waves.[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            IxenState st = getState(unit.id);
            if(st.hasSword){
                bars.add(new Bar(
                    () -> st.doubleSlashCharging ? "CHARGING DOUBLE SLASH..."
                        : st.doubleSlashSecondPending ? "DOUBLE SLASH!"
                        : st.swordHits >= DOUBLE_SLASH_HITS_REQUIRED ? "DOUBLE SLASH READY!"
                        : "Double Slash: " + st.swordHits + "/" + DOUBLE_SLASH_HITS_REQUIRED,
                    () -> (st.doubleSlashCharging || st.swordHits >= DOUBLE_SLASH_HITS_REQUIRED) ? MeleeItems.SWORD_COLOR : unit.team.color,
                    () -> st.doubleSlashCharging
                        ? 1f - Mathf.clamp(st.doubleSlashChargeTimer / DOUBLE_SLASH_CHARGE_TICKS)
                        : Mathf.clamp((float)st.swordHits / DOUBLE_SLASH_HITS_REQUIRED)
                )).row();
            }else{
                bars.add(new Bar(
                    () -> st.kickHits >= KICK_HITS_REQUIRED
                        ? "RIGHT KICK READY!"
                        : "Right Kick: " + st.kickHits + "/" + KICK_HITS_REQUIRED,
                    () -> st.kickHits >= KICK_HITS_REQUIRED ? Pal.accent : unit.team.color,
                    () -> Mathf.clamp((float)st.kickHits / KICK_HITS_REQUIRED)
                )).row();
            }
        }

        @Override
        public void update(Unit unit){
            IxenState st = getState(unit.id);
            if(!st.hasSword) return;

            Color mixCol = Tmp.c1.set(MeleeItems.SWORD_COLOR).lerp(unit.team.color, 0.38f).cpy();

            if(st.doubleSlashCharging){
                st.doubleSlashChargeTimer -= Time.delta;
                if(Mathf.chanceDelta(0.5f)){
                    swordChargeSparkEffect.at(unit.x, unit.y, unit.rotation + Mathf.range(75f));
                }
                if(st.doubleSlashChargeTimer <= 0f){
                    st.doubleSlashCharging = false;
                    float atkAng = unit.rotation;
                    if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null){
                        atkAng = unit.angleTo(ai.attackTarget);
                        unit.rotation = atkAng;
                    }
                    st.doubleSlashAngle = atkAng;
                    st.swordSwingAnim = 1f;
                    st.swordSwingFlip = false;
                    st.doubleSlashActiveAnim = true;

                    slash1.accentColor = mixCol;
                    slash1.execute(unit, unit.x, unit.y, atkAng);
                    airSlashEffect.at(unit.x, unit.y, atkAng, mixCol);
                    playSound(heavyPunchSound, unit.x, unit.y, 1.06f, 0.92f);

                    st.doubleSlashSecondPending = true;
                    st.doubleSlashFlipTimer = DOUBLE_SLASH_FLIP_DELAY;
                }
                return;
            }

            if(st.doubleSlashSecondPending){
                st.doubleSlashFlipTimer -= Time.delta;
                if(st.doubleSlashFlipTimer <= 0f){
                    st.doubleSlashSecondPending = false;
                    float atkAng = st.doubleSlashAngle;
                    if(unit.controller() instanceof MeleeCommandAI ai && ai.attackTarget != null && !ai.attackTarget.within(unit, 1f)){
                        atkAng = unit.angleTo(ai.attackTarget);
                        unit.rotation = atkAng;
                    }

                    st.swordSwingAnim = 1f;
                    st.swordSwingFlip = true;
                    st.doubleSlashActiveAnim = true;

                    slash2.accentColor = mixCol;
                    slash2.execute(unit, unit.x, unit.y, atkAng);
                    airSlashFlipEffect.at(unit.x, unit.y, atkAng, mixCol);
                    playSound(heavyPunchSound, unit.x, unit.y, 0.90f, 0.88f);
                }
            }
        }
    }

    private static MeleeCommandAI createAI(){
        MeleeCommandAI ai = new MeleeCommandAI();
        ai.viewRange = 160f;
        ai.meleeEdgeReach = 24f;
        ai.desiredEdgeDist = 16f;
        ai.tooCloseEdgeDist = 11f;
        ai.walkStartEdgeDist = 80f;
        ai.sprintResumeEdgeDist = 94f;
        ai.lungeMinEdgeDist = 30f;
        ai.lungeMaxEdgeDist = 62f;
        ai.lungeBurstSpeed = 4.2f;
        ai.lungeBurstTicks = 8f;
        ai.lungeCooldownDuration = 240f;
        ai.onLungeStart = u -> emitTrailSmoke(u);
        return ai;
    }

    private static void emitTrailSmoke(Unit unit){
        float bx = unit.x - Angles.trnsx(unit.rotation, 5.5f) + Mathf.range(2.2f);
        float by = unit.y - Angles.trnsy(unit.rotation, 5.5f) + Mathf.range(2.2f);
        trailSmokeEffect.at(bx, by);
    }

    private static void resolveSounds(){
        if(soundsLoaded || Vars.headless) return;
        soundsLoaded = true;
        punchSound = loadSoundOgg("punch");
        heavyPunchSound = loadSoundOgg("heavy-punch");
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

    private static IxenState getState(int id){
        IxenState st = states.get(id);
        if(st == null){
            st = new IxenState();
            states.put(id, st);
        }
        return st;
    }

    private static class IxenState{
        boolean posInit = false;
        float prevX = 0f;
        float prevY = 0f;
        float gaitPhase = 0f;
        float moveBlend = 0f;
        float sprintBlend = 0f;
        float lungeBlend = 0f;
        float idlePhase = 0f;

        boolean isCross = false;
        float leftPunchAnim = 0f;
        float rightPunchAnim = 0f;
        boolean leftCrossStyle = false;
        boolean rightCrossStyle = false;

        int kickHits = 0;
        float kickAnim = 0f;

        boolean hasSword = false;
        boolean swordBackhand = false;
        boolean swordSwingFlip = false;
        float swordSwingAnim = 0f;
        float bodyTwistDeg = 0f;
        int swordHits = 0;

        boolean doubleSlashCharging = false;
        float doubleSlashChargeTimer = 0f;
        boolean doubleSlashSecondPending = false;
        float doubleSlashFlipTimer = 0f;
        float doubleSlashAngle = 0f;
        boolean doubleSlashActiveAnim = false;
    }
            }
