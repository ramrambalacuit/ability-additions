package abilityadditions.melee.units;

import abilityadditions.melee.classes.*;
import abilityadditions.melee.core.*;
import abilityadditions.melee.core.MeleeType.*;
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
import mindustry.game.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.ui.*;

public class Ixen{

    public static UnitType ixen;
    public static final Seq<UnitType> payloadVariants = new Seq<>();

    public static StatusEffect sprintBuff;
    public static StatusEffect kickStun;

    public static Effect trailSmokeEffect;
    public static Effect punchStrikeEffect;
    public static Effect rightKickStrikeEffect;

    public static TextureRegion armRegion;
    public static TextureRegion armOutlineRegion;
    public static TextureRegion classFlagTeamRegion;
    public static TextureRegion classFlagClassRegion;
    public static TextureRegion punchRegion;
    public static TextureRegion rightKickRegion;

    public static Sound punchSound = Sounds.none;
    public static Sound heavyPunchSound = Sounds.none;

    public static MeleeCommandAI.Profile unarmedAI;

    private static final IntMap<IxenState> states = new IntMap<>();
    private static boolean eventsHooked = false;
    private static boolean soundsLoaded = false;

    private static final int KICK_HITS_REQUIRED = 9;
    private static final float KICK_STUN_TICKS = 90f;

    public static void load(){
        sprintBuff = new StatusEffect("ixen-sprint"){{
            speedMultiplier = 1.28f;
            show = false;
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

        MeleeType jabStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 25f;
            halfWidth = 6.5f;
            damage = 38f;
            buildingDamageMultiplier = 1.15f;
            maxTargets = 2;
            hitGround = true;
            hitAir = false;
            knockback = 0.5f;
            hitEffect = Fx.hitBulletColor;
        }};

        MeleeType crossStrike = new MeleeType(){{
            shape = MeleeShape.THRUST;
            reach = 27f;
            halfWidth = 7.5f;
            damage = 54f;
            buildingDamageMultiplier = 1.25f;
            maxTargets = 3;
            hitGround = true;
            hitAir = false;
            knockback = 2.2f;
            hitEffect = Fx.hitBulletColor;
        }};

        MeleeType rightKickStrike = new MeleeType(){{
            shape = MeleeShape.ARC;
            reach = 29f;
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

        unarmedAI = new MeleeCommandAI.Profile(){{
            viewRange = 160f;
            meleeEdgeReach = 17f;
            desiredEdgeDist = 4.5f;
            tooCloseEdgeDist = 2.5f;
            walkStartEdgeDist = 86f;
            sprintResumeEdgeDist = 102f;
            lungeMinEdgeDist = 34f;
            lungeMaxEdgeDist = 66f;
            lungeBurstSpeed = 4.2f;
            lungeBurstTicks = 8f;
            lungeCooldownDuration = 240f;
            canZigzag = true;
            zigzagSpeed = 0.24f;
            spacingImperfection = 1.4f;
            onLungeStart = u -> emitTrailSmoke(u);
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
                if(st.weaponClass != null){
                    st.weaponClass.onStrike(unit, mount, ox, oy, angle, weapon);
                    return;
                }

                Color teamCol = unit.team.color;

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
            public TextureRegion legOutlineRegion;
            private boolean extraLookedUp = false;

            {
                localizedName = "Ixen";
                description = "Tier 1 agile melee brawler. Faster than ranged infantry, sprints across long gaps, unleashes a 1.5s-stun Right Kick every 9 hits, and equips Weapon Classes & Armors.";
                constructor = MechUnit::create;
                aiController = () -> new MeleeEnemyAI(unarmedAI);
                controller = u -> u.team.isAI() ? new MeleeEnemyAI(unarmedAI) : new MeleeCommandAI(unarmedAI);

                playerControllable = false;

                flying = false;
                speed = 0.72f;
                rotateSpeed = 11f;
                baseRotateSpeed = 11f;
                hitSize = 9f;
                range = 24f;
                health = 340f;
                armor = 8f;
                drag = 0.35f;
                accel = 0.55f;

                immunities.add(StatusEffects.burning);

                targetAir = false;
                targetGround = true;
                autoFindTarget = false;
                faceTarget = true;
                omniMovement = true;
                mechStepParticles = false;

                stepSound = UnitTypes.dagger != null ? UnitTypes.dagger.stepSound : Sounds.mechStepSmall;
                stepSoundVolume = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundVolume : 0.35f;
                stepSoundPitch = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundPitch : 1f;
                stepSoundPitchRange = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundPitchRange : 0.1f;

                allowedInPayloads = true;

                weapons.add(ixenWeapon);
                abilities.add(new IxenClassAbility());
            }

            @Override
            public boolean targetable(Unit unit, Team targeter){
                IxenState st = states.get(unit.id);
                if(st != null && st.weaponClass != null && !st.weaponClass.isTargetable(unit, targeter)){
                    return false;
                }
                return super.targetable(unit, targeter);
            }

            @Override
            public void load(){
                super.load();
                armRegion = findFirstRegion(name + "-arm", "ability-additions-ixen-arm", "ixen-arm");
                armOutlineRegion = findFirstRegion(name + "-arm-outline", "ability-additions-ixen-arm-outline", "ixen-arm-outline");
                legOutlineRegion = findFirstRegion(name + "-leg-outline", "ability-additions-ixen-leg-outline", "ixen-leg-outline");
                classFlagTeamRegion = Core.atlas.find(name + "-classFlag-team");
                classFlagClassRegion = Core.atlas.find(name + "-classFlag-class");
                extraLookedUp = false;

                punchRegion = findFirstRegion("ability-additions-punch", "punch");
                rightKickRegion = findFirstRegion("ability-additions-right-kick", "right-kick");

                SwordClass.INSTANCE.loadRegions(name);
                SpearClass.INSTANCE.loadRegions(name);
                DaggerClass.INSTANCE.loadRegions(name);
                HammerClass.INSTANCE.loadRegions(name);
            }

            @Override
            public void createIcons(MultiPacker packer){
                super.createIcons(packer);
                try{
                    TextureRegion flagReg = findFirstRegion(name + "-classFlag", "ability-additions-ixen-classFlag", "ixen-classFlag");
                    if(flagReg != null && flagReg.found()){
                        PixmapRegion src = Core.atlas.getPixmap(flagReg);
                        Pixmap teamPix = new Pixmap(src.width, src.height);
                        Pixmap classPix = new Pixmap(src.width, src.height);

                        for(int y = 0; y < src.height; y++){
                            for(int x = 0; x < src.width; x++){
                                int raw = src.get(x, y);
                                Tmp.c1.set(raw);
                                if(Tmp.c1.a <= 0.55f || !hasSolidNeighbor(src, x, y, 0.45f)) continue;

                                float r = Tmp.c1.r;
                                float g = Tmp.c1.g;
                                float b = Tmp.c1.b;
                                float maxDiff = Math.max(Math.abs(r - g), Math.max(Math.abs(r - b), Math.abs(g - b)));
                                float lum = (r + g + b) / 3f;

                                if(r >= 0.85f && g >= 0.85f && b >= 0.85f && maxDiff <= 0.10f){
                                    teamPix.setRaw(x, y, Color.rgba8888(1f, 1f, 1f, Tmp.c1.a));
                                }else if(lum >= 0.16f){
                                    float bright = Mathf.clamp(lum / 0.80f, 0f, 1f);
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
                SwordClass.INSTANCE.collectRegionsToOutline(out);
                SpearClass.INSTANCE.collectRegionsToOutline(out);
                DaggerClass.INSTANCE.collectRegionsToOutline(out);
                HammerClass.INSTANCE.collectRegionsToOutline(out);
            }

            @Override
            public void update(Unit unit){
                super.update(unit);

                IxenState st = getState(unit.id);
                if(!(unit.controller() instanceof MeleeCommandAI) && !unit.isPlayer()){
                    UnitController prev = unit.controller();
                    MeleeCommandAI.Profile prof = st.weaponClass != null ? st.weaponClass.aiProfile : unarmedAI;
                    MeleeCommandAI next = unit.team.isAI() ? new MeleeEnemyAI(prof) : new MeleeCommandAI(prof);
                    if(prev instanceof CommandAI old){
                        next.command = old.command;
                        next.targetPos = old.targetPos;
                        if(!(old.attackTarget instanceof Unit u && u.isFlying())){
                            next.attackTarget = old.attackTarget;
                        }
                    }
                    unit.controller(next);
                }

                if(st.weaponClass != null){
                    if(st.weaponClass.classBuff != null){
                        unit.apply(st.weaponClass.classBuff, 10f);
                    }
                    st.weaponClass.onUpdate(unit);
                }
                if(st.armor != null){
                    if(st.armor.armorBuff != null){
                        unit.apply(st.armor.armorBuff, 10f);
                    }
                    st.armor.onUpdate(unit);
                }

                if(unit.controller() instanceof MeleeCommandAI ai){
                    ai.combatPaused = st.weaponClass != null && st.weaponClass.pausesMovement(unit);
                }

                boolean invisNow = st.weaponClass != null && st.weaponClass.isInvisible(unit);
                st.invisBlend = Mathf.lerpDelta(st.invisBlend, invisNow ? 1f : 0f, 0.16f);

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
                    float speedMul = sprinting ? 1.32f : 1.0f;
                    st.gaitPhase += Math.max(stepDist, moveSpeed * Time.delta * 0.5f) * 0.14f * speedMul;
                    float curSin = Mathf.sin(st.gaitPhase);

                    if((prevSin < 0f && curSin >= 0f) || (prevSin > 0f && curSin <= 0f)){
                        if(!Vars.headless && stepSound != null && stepSound != Sounds.none){
                            stepSound.at(unit.x, unit.y, stepSoundPitch + Mathf.range(stepSoundPitchRange), stepSoundVolume);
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

                float gaitWave = Mathf.sin(st.gaitPhase) * st.moveBlend;
                float targetTwist = 0f;
                if(st.weaponClass != null){
                    targetTwist = st.weaponClass.bodyTwistDeg(unit, gaitWave);
                }else{
                    if(st.kickAnim > 0f){
                        targetTwist = -22f * Mathf.sin(st.kickAnim * Mathf.PI);
                    }else if(st.rightPunchAnim > 0f){
                        targetTwist = 18f * Mathf.sin(st.rightPunchAnim * Mathf.PI);
                    }else if(st.leftPunchAnim > 0f){
                        targetTwist = -11f * Mathf.sin(st.leftPunchAnim * Mathf.PI);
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
            public void drawShadow(Unit unit){
                IxenState st = states.get(unit.id);
                float invis = st != null ? st.invisBlend : 0f;
                if(invis > 0.5f) return;
                super.drawShadow(unit);
            }

            @Override
            public void drawOutline(Unit unit){
                IxenState st = states.get(unit.id);
                float invis = st != null ? st.invisBlend : 0f;
                if(invis <= 0.01f){
                    float twist = st != null ? st.bodyTwistDeg : 0f;
                    unit.rotation += twist;
                    super.drawOutline(unit);
                    unit.rotation -= twist;
                    return;
                }
                if(outlineRegion != null && outlineRegion.found()){
                    float twist = st.bodyTwistDeg;
                    float curlScale = 1f - 0.08f * invis;
                    float hunchFwd = 0.9f * invis;
                    float bx = unit.x + Angles.trnsx(unit.rotation, hunchFwd);
                    float by = unit.y + Angles.trnsy(unit.rotation, hunchFwd);
                    applyOutlineColor(unit);
                    Draw.alpha(Mathf.lerp(1f, 0.28f, invis));
                    Draw.rect(outlineRegion, bx, by,
                        outlineRegion.width * outlineRegion.scl() * curlScale,
                        outlineRegion.height * outlineRegion.scl() * curlScale,
                        unit.rotation + twist - 90f);
                    Draw.color();
                }
            }

            @Override
            public void drawMech(Mechc mech){
                Unit unit = (Unit)mech;

                if(!extraLookedUp){
                    armOutlineRegion = findFirstRegion(name + "-arm-outline", "ability-additions-ixen-arm-outline", "ixen-arm-outline");
                    legOutlineRegion = findFirstRegion(name + "-leg-outline", "ability-additions-ixen-leg-outline", "ixen-leg-outline");
                    if(classFlagTeamRegion == null || !classFlagTeamRegion.found()){
                        classFlagTeamRegion = Core.atlas.find(name + "-classFlag-team");
                    }
                    if(classFlagClassRegion == null || !classFlagClassRegion.found()){
                        classFlagClassRegion = Core.atlas.find(name + "-classFlag-class");
                    }
                    extraLookedUp = true;
                }

                IxenState st = states.get(unit.id);
                float invis = st != null ? st.invisBlend : 0f;
                float spriteAlpha = Mathf.lerp(1f, 0.28f, invis);
                float curlScale = 1f - 0.08f * invis;

                float gaitWave = st != null ? Mathf.sin(st.gaitPhase) * st.moveBlend : 0f;
                float moveBlend = st != null ? st.moveBlend : 0f;
                float sprintBlend = st != null ? st.sprintBlend : 0f;
                float lungeBlend = st != null ? st.lungeBlend : 0f;
                float idleSway = st != null ? Mathf.sin(st.idlePhase) * (1f - moveBlend * 0.8f) : 0f;

                float legStride = Mathf.lerp(1.55f, 2.05f, sprintBlend) * (1f - 0.28f * invis);
                float kickVal = st != null ? st.kickAnim : 0f;
                float kickCurve = kickVal > 0f ? Mathf.sin(kickVal * Mathf.PI) : 0f;
                float legRot = unit.rotation - 90f;

                if(legRegion != null && legRegion.found()){
                    float lw = legRegion.width * legRegion.scl() * curlScale;
                    float lh = legRegion.height * legRegion.scl() * curlScale;

                    for(int i : Mathf.signs){
                        float legShift = (i * gaitWave) * legStride - 0.7f * invis;
                        float legAng = i * 9f * invis;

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
                            if(invis > 0.01f) Draw.alpha(spriteAlpha);
                            Draw.rect(legOutlineRegion, lx, ly,
                                legOutlineRegion.width * legOutlineRegion.scl() * i * curlScale,
                                legOutlineRegion.height * legOutlineRegion.scl() * curlScale,
                                legRot + legAng);
                        }
                        applyColor(unit);
                        if(invis > 0.01f) Draw.alpha(spriteAlpha);
                        Draw.rect(legRegion, lx, ly, lw * i, lh, legRot + legAng);
                    }
                }

                if(baseRegion != null && baseRegion.found()){
                    float bx = unit.x + Angles.trnsx(unit.rotation, 0.6f * invis);
                    float by = unit.y + Angles.trnsy(unit.rotation, 0.6f * invis);
                    applyColor(unit);
                    if(invis > 0.01f) Draw.alpha(spriteAlpha);
                    Draw.rect(baseRegion, bx, by,
                        baseRegion.width * baseRegion.scl() * curlScale,
                        baseRegion.height * baseRegion.scl() * curlScale,
                        legRot);
                }

                if(st != null && st.weaponClass != null){
                    st.weaponClass.onDrawArms(unit, this, gaitWave, sprintBlend, idleSway);
                }else if(armRegion != null && armRegion.found()){
                    drawUnarmedArms(unit, st, gaitWave, sprintBlend, lungeBlend, idleSway, kickCurve);
                }

                Draw.color();
            }

            private void drawUnarmedArms(Unit unit, @Nullable IxenState st, float gaitWave, float sprintBlend, float lungeBlend, float idleSway, float kickCurve){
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

            @Override
            public void drawBody(Unit unit){
                IxenState st = states.get(unit.id);
                float twist = st != null ? st.bodyTwistDeg : 0f;
                float invis = st != null ? st.invisBlend : 0f;
                unit.rotation += twist;
                if(invis <= 0.01f){
                    super.drawBody(unit);
                }else if(region != null && region.found()){
                    float curlScale = 1f - 0.08f * invis;
                    float hunchFwd = 0.9f * invis;
                    float bx = unit.x + Angles.trnsx(unit.rotation - twist, hunchFwd);
                    float by = unit.y + Angles.trnsy(unit.rotation - twist, hunchFwd);
                    applyColor(unit);
                    Draw.alpha(Mathf.lerp(1f, 0.28f, invis));
                    Draw.rect(region, bx, by,
                        region.width * region.scl() * curlScale,
                        region.height * region.scl() * curlScale,
                        unit.rotation - 90f);
                    Draw.color();
                }
                unit.rotation -= twist;
            }

            @Override
            public void drawCell(Unit unit){
                IxenState st = states.get(unit.id);
                float twist = st != null ? st.bodyTwistDeg : 0f;
                float invis = st != null ? st.invisBlend : 0f;
                float spriteAlpha = Mathf.lerp(1f, 0.28f, invis);
                float curlScale = 1f - 0.08f * invis;
                float hunchFwd = 0.9f * invis;
                float bx = unit.x + Angles.trnsx(unit.rotation, hunchFwd);
                float by = unit.y + Angles.trnsy(unit.rotation, hunchFwd);

                unit.rotation += twist;
                if(invis <= 0.01f){
                    super.drawCell(unit);
                }else if(cellRegion != null && cellRegion.found()){
                    Draw.color(cellColor(unit));
                    Draw.alpha(spriteAlpha);
                    Draw.rect(cellRegion, bx, by,
                        cellRegion.width * cellRegion.scl() * curlScale,
                        cellRegion.height * cellRegion.scl() * curlScale,
                        unit.rotation - 90f);
                    Draw.color();
                }

                if(st != null && st.weaponClass != null){
                    float rot = unit.rotation - 90f;
                    if(classFlagClassRegion != null && classFlagClassRegion.found()){
                        Draw.color(st.weaponClass.themeColor);
                        if(invis > 0.01f) Draw.alpha(spriteAlpha);
                        Draw.rect(classFlagClassRegion, bx, by,
                            classFlagClassRegion.width * classFlagClassRegion.scl() * curlScale,
                            classFlagClassRegion.height * classFlagClassRegion.scl() * curlScale,
                            rot);
                    }
                    if(classFlagTeamRegion != null && classFlagTeamRegion.found()){
                        Draw.color(unit.team.color);
                        if(invis > 0.01f) Draw.alpha(spriteAlpha);
                        Draw.rect(classFlagTeamRegion, bx, by,
                            classFlagTeamRegion.width * classFlagTeamRegion.scl() * curlScale,
                            classFlagTeamRegion.height * classFlagTeamRegion.scl() * curlScale,
                            rot);
                    }
                    Draw.color();
                }

                unit.rotation -= twist;
            }

            @Override
            public void draw(Unit unit){
                super.draw(unit);
                if(Vars.headless) return;
                IxenState st = states.get(unit.id);
                if(st != null){
                    if(st.weaponClass != null){
                        st.weaponClass.onDrawOverlay(unit);
                    }
                    if(st.armor != null){
                        st.armor.onDraw(unit, this);
                    }
                }
                if(MeleeEnemyAI.debugStrike && unit.controller() instanceof MeleeEnemyAI ai){
                    Font font = Fonts.outline;
                    boolean ints = font.usesIntegerPositions();
                    font.getData().setScale(0.22f / Scl.scl(1f));
                    font.setUseIntegerPositions(false);
                    font.draw(ai.getDebugStrikeInfo(), unit.x - 60f, unit.y + 15f, 120f, Align.center, false);
                    font.setUseIntegerPositions(ints);
                    font.getData().setScale(1f);
                }
            }
        };

        payloadVariants.clear();
        Seq<MeleeWeaponClass> classes = MeleeWeaponClass.all();
        for(int i = 0; i < classes.size; i++){
            MeleeWeaponClass cls = classes.get(i);
            payloadVariants.add(createClassVariant("ixen-payload-" + cls.id, "Ixen (" + cls.displayName + ")", cls));
        }
    }

    private static UnitType createClassVariant(String variantName, String title, MeleeWeaponClass cls){
        return new UnitType(variantName){
            {
                localizedName = title;
                description = "Sandbox / Payload spawn variant of Ixen pre-equipped with " + cls.displayName + ".";
                constructor = MechUnit::create;
                aiController = () -> new MeleeEnemyAI(cls.aiProfile);
                controller = u -> u.team.isAI() ? new MeleeEnemyAI(cls.aiProfile) : new MeleeCommandAI(cls.aiProfile);
                playerControllable = false;
                flying = false;
                speed = 0.72f;
                hitSize = 9f;
                health = 340f * cls.healthMultiplier;
                armor = 8f;
                targetAir = false;
                targetGround = true;
                allowedInPayloads = true;
                generateIcons = true;
            }

            @Override
            public void createIcons(MultiPacker packer){
                try{
                    TextureRegion bodyReg = findFirstRegion("ability-additions-ixen", "ixen");
                    TextureRegion flagReg = findFirstRegion("ability-additions-ixen-classFlag", "ixen-classFlag");
                    if(bodyReg != null && bodyReg.found()){
                        PixmapRegion bodySrc = Core.atlas.getPixmap(bodyReg);
                        Pixmap iconPix = new Pixmap(bodySrc.width, bodySrc.height);
                        for(int y = 0; y < bodySrc.height; y++){
                            for(int x = 0; x < bodySrc.width; x++){
                                iconPix.setRaw(x, y, bodySrc.get(x, y));
                            }
                        }

                        if(flagReg != null && flagReg.found()){
                            PixmapRegion flagSrc = Core.atlas.getPixmap(flagReg);
                            int offX = (iconPix.width - flagSrc.width) / 2;
                            int offY = (iconPix.height - flagSrc.height) / 2;
                            for(int y = 0; y < flagSrc.height; y++){
                                for(int x = 0; x < flagSrc.width; x++){
                                    int dx = x + offX, dy = y + offY;
                                    if(dx < 0 || dy < 0 || dx >= iconPix.width || dy >= iconPix.height) continue;

                                    Tmp.c1.set(flagSrc.get(x, y));
                                    if(Tmp.c1.a <= 0.55f || !hasSolidNeighbor(flagSrc, x, y, 0.45f)) continue;

                                    float maxDiff = Math.max(Math.abs(Tmp.c1.r - Tmp.c1.g),
                                        Math.max(Math.abs(Tmp.c1.r - Tmp.c1.b), Math.abs(Tmp.c1.g - Tmp.c1.b)));
                                    float lum = (Tmp.c1.r + Tmp.c1.g + Tmp.c1.b) / 3f;

                                    if(Tmp.c1.r >= 0.85f && Tmp.c1.g >= 0.85f && Tmp.c1.b >= 0.85f && maxDiff <= 0.10f){
                                        iconPix.setRaw(dx, dy, Color.rgba8888(1f, 1f, 1f, 1f));
                                    }else if(lum >= 0.16f){
                                        float bright = Mathf.clamp(lum / 0.80f, 0f, 1f);
                                        iconPix.setRaw(dx, dy, Color.rgba8888(
                                            cls.themeColor.r * bright,
                                            cls.themeColor.g * bright,
                                            cls.themeColor.b * bright, 1f));
                                    }
                                }
                            }
                        }

                        packer.add(MultiPacker.PageType.main, name + "-full", iconPix);
                        packer.add(MultiPacker.PageType.main, name + "-preview", iconPix);
                        packer.add(MultiPacker.PageType.ui, name, iconPix);
                        iconPix.dispose();
                    }
                }catch(Throwable t){
                    Log.err("[AbilityAdditions] Failed creating variant icon " + name, t);
                }
            }

            @Override
            public void loadIcon(){
                TextureRegion custom = Core.atlas.find(name + "-full");
                if(custom != null && custom.found()){
                    fullIcon = custom;
                    uiIcon = custom;
                    previewRegion = Core.atlas.find(name + "-preview", custom);
                }else{
                    super.loadIcon();
                }
            }

            @Override
            public void load(){
                super.load();
                if(ixen != null){
                    region = ixen.region;
                    legRegion = ixen.legRegion;
                    baseRegion = ixen.baseRegion;
                    cellRegion = ixen.cellRegion;
                    outlineRegion = ixen.outlineRegion;
                    shadowRegion = ixen.shadowRegion;
                    softShadowRegion = ixen.softShadowRegion;
                    if(fullIcon == null || !fullIcon.found()){
                        fullIcon = ixen.fullIcon;
                        uiIcon = ixen.uiIcon;
                        previewRegion = ixen.previewRegion;
                    }
                }
            }

            @Override
            public void drawCell(Unit unit){
                super.drawCell(unit);
                float rot = unit.rotation - 90f;
                if(classFlagClassRegion != null && classFlagClassRegion.found()){
                    Draw.color(cls.themeColor);
                    Draw.rect(classFlagClassRegion, unit.x, unit.y, rot);
                }
                if(classFlagTeamRegion != null && classFlagTeamRegion.found()){
                    Draw.color(unit.team.color);
                    Draw.rect(classFlagTeamRegion, unit.x, unit.y, rot);
                }
                Draw.color();
            }

            @Override
            public void update(Unit unit){
                if(Vars.net.client() || unit.dead) return;
                Unit real = ixen.spawn(unit.team, unit.x, unit.y);
                real.rotation = unit.rotation;
                real.vel.set(unit.vel);
                if(unit.controller() instanceof CommandAI old && real.controller() instanceof MeleeCommandAI next){
                    next.command = old.command;
                    next.targetPos = old.targetPos;
                    next.attackTarget = old.attackTarget;
                }
                equipClass(real, cls);
                unit.remove();
            }
        };
    }

    private static TextureRegion findFirstRegion(String... names){
        for(String n : names){
            TextureRegion r = Core.atlas.find(n);
            if(r != null && r.found()) return r;
        }
        return Core.atlas.find(names[0]);
    }

    private static boolean hasSolidNeighbor(PixmapRegion src, int x, int y, float minAlpha){
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for(int[] d : dirs){
            int nx = x + d[0], ny = y + d[1];
            if(nx >= 0 && ny >= 0 && nx < src.width && ny < src.height){
                Tmp.c2.set(src.get(nx, ny));
                if(Tmp.c2.a > minAlpha) return true;
            }
        }
        return false;
    }

    public static void init(){
        resolveSounds();
        if(eventsHooked) return;
        eventsHooked = true;

        Events.on(UnitDamageEvent.class, e -> {
            if(e.unit != null && e.unit.type == ixen){
                if(e.unit.controller() instanceof MeleeCommandAI ai){
                    ai.notifyThreatened();
                }
                IxenState st = states.get(e.unit.id);
                if(st != null && st.weaponClass != null){
                    st.weaponClass.onDirectHit(e.unit, e.bullet);
                }
            }
        });

        Events.on(ResetEvent.class, e -> states.clear());
    }

    public static void emitTrailSmoke(Unit unit){
        float bx = unit.x - Angles.trnsx(unit.rotation, 5.5f) + Mathf.range(2.2f);
        float by = unit.y - Angles.trnsy(unit.rotation, 5.5f) + Mathf.range(2.2f);
        trailSmokeEffect.at(bx, by);
    }

    public static @Nullable MeleeWeaponClass getWeaponClass(Unit unit){
        IxenState st = states.get(unit.id);
        return st != null ? st.weaponClass : null;
    }

    public static @Nullable MeleeArmor getArmor(Unit unit){
        IxenState st = states.get(unit.id);
        return st != null ? st.armor : null;
    }

    public static boolean equipClass(Unit unit, MeleeWeaponClass cls){
        if(unit == null || unit.dead || unit.type != ixen || cls == null) return false;
        IxenState st = getState(unit.id);
        if(st.weaponClass != null) return false;

        float hpFrac = Mathf.clamp(unit.healthf(), 0f, 1f);
        st.weaponClass = cls;
        st.kickHits = 0;
        st.kickAnim = 0f;
        cls.onEquip(unit);
        if(cls.classBuff != null){
            unit.apply(cls.classBuff, 10f);
        }
        recalcHealth(unit, st, hpFrac);
        if(unit.controller() instanceof MeleeCommandAI ai){
            ai.applyProfile(cls.aiProfile);
        }
        return true;
    }

    public static @Nullable MeleeWeaponClass unequipClass(Unit unit){
        if(unit == null || unit.dead || unit.type != ixen) return null;
        IxenState st = getState(unit.id);
        if(st.weaponClass == null) return null;

        float hpFrac = Mathf.clamp(unit.healthf(), 0f, 1f);
        MeleeWeaponClass old = st.weaponClass;
        st.weaponClass = null;
        old.onUnequip(unit);
        if(old.classBuff != null){
            unit.unapply(old.classBuff);
        }
        recalcHealth(unit, st, hpFrac);
        if(unit.controller() instanceof MeleeCommandAI ai){
            ai.applyProfile(unarmedAI);
        }
        return old;
    }

    public static boolean equipArmor(Unit unit, MeleeArmor armor){
        if(unit == null || unit.dead || unit.type != ixen || armor == null) return false;
        IxenState st = getState(unit.id);
        if(st.armor != null) return false;

        float hpFrac = Mathf.clamp(unit.healthf(), 0f, 1f);
        st.armor = armor;
        armor.onEquip(unit);
        if(armor.armorBuff != null){
            unit.apply(armor.armorBuff, 10f);
        }
        recalcHealth(unit, st, hpFrac);
        return true;
    }

    public static @Nullable MeleeArmor unequipArmor(Unit unit){
        if(unit == null || unit.dead || unit.type != ixen) return null;
        IxenState st = getState(unit.id);
        if(st.armor == null) return null;

        float hpFrac = Mathf.clamp(unit.healthf(), 0f, 1f);
        MeleeArmor old = st.armor;
        st.armor = null;
        old.onUnequip(unit);
        if(old.armorBuff != null){
            unit.unapply(old.armorBuff);
        }
        recalcHealth(unit, st, hpFrac);
        return old;
    }

    private static void recalcHealth(Unit unit, IxenState st, float hpFrac){
        float clsMult = st.weaponClass != null ? st.weaponClass.healthMultiplier : 1f;
        float armorMult = st.armor != null ? st.armor.healthMultiplier : 1f;
        unit.maxHealth = unit.type.health * clsMult * armorMult;
        unit.health = Math.max(1f, unit.maxHealth * hpFrac);
    }

    public static class IxenClassAbility extends Ability{
        @Override
        public String localized(){
            return "Combat Style / Class Ability";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Unarmed: every 9 hits unleashes a 2x-damage 1.5s-stun Right Kick. Equipping a Weapon Class swaps fighting style, range, and class ability.[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            IxenState st = getState(unit.id);
            if(st.weaponClass != null){
                Bar custom = st.weaponClass.createBar(unit);
                if(custom != null){
                    bars.add(custom).row();
                }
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
        float prevX = 0f, prevY = 0f, gaitPhase = 0f, moveBlend = 0f, sprintBlend = 0f, lungeBlend = 0f, invisBlend = 0f, idlePhase = 0f;
        boolean isCross = false;
        float leftPunchAnim = 0f, rightPunchAnim = 0f;
        boolean leftCrossStyle = false, rightCrossStyle = false;
        float bodyTwistDeg = 0f;
        int kickHits = 0;
        float kickAnim = 0f;
        @Nullable MeleeWeaponClass weaponClass;
        @Nullable MeleeArmor armor;
    }
                              }
