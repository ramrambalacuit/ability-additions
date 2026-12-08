package abilityadditions.content;

import abilityadditions.core.TimeStopWarpShader;
import arc.*;
import arc.audio.*;
import arc.files.*;
import arc.func.*;
import arc.graphics.*;
import arc.graphics.g2d.*;
import arc.math.*;
import arc.math.geom.*;
import arc.scene.ui.layout.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.ai.*;
import mindustry.ai.types.*;
import mindustry.content.*;
import mindustry.entities.*;
import mindustry.entities.abilities.*;
import mindustry.entities.bullet.*;
import mindustry.entities.units.*;
import mindustry.game.*;
import mindustry.game.EventType.*;
import mindustry.gen.*;
import mindustry.graphics.*;
import mindustry.mod.*;
import mindustry.type.*;
import mindustry.ui.*;
import mindustry.world.*;
import mindustry.world.blocks.environment.*;
import mindustry.world.meta.*;

public class JotaroContent{

    public static UnitType jotaro;
    public static StatusEffect punchSlow;
    public static StatusEffect heavyStun;
    public static StatusEffect standHeavyStun;
    public static StatusEffect oraStun;
    public static StatusEffect entranceStun;
    public static StatusEffect sprintBuff;
    public static StatusEffect resolveBuff;
    public static StatusEffect timeStopFreeze;
    public static StatusEffect cutsceneLock;

    public static TextureRegion starPlatinumRegion;
    public static TextureRegion menacingRegion;

    public static Sound punchSound = Sounds.none;
    public static Sound heavyPunchSound = Sounds.none;
    public static Sound oraRushSound = Sounds.none;
    public static Sound oraRush2Sound = Sounds.none;
    public static Sound oraFinisherSound = Sounds.none;
    public static Sound standAppearSound = Sounds.none;
    public static Sound standVanishSound = Sounds.none;
    public static Sound dashSound = Sounds.none;
    public static Sound yareYareSound = Sounds.none;
    public static Sound standSummonSound = Sounds.none;
    public static Sound teleportSound = Sounds.none;
    public static Sound timeStopSound = Sounds.none;
    public static Sound timeStopTickSound = Sounds.none;
    public static Sound timeStopResumeSound = Sounds.none;
    public static Sound inhaleSound = Sounds.none;
    public static Sound ultimateSound = Sounds.none;

    private static final IntMap<JotaroRuntime> runtimes = new IntMap<>();
    private static final Seq<TimeStopZone> timeStopZones = new Seq<>();
    private static final IntMap<FrozenUnit> frozenUnits = new IntMap<>();
    private static final IntMap<FrozenBullet> frozenBullets = new IntMap<>();
    private static final IntFloatMap unitFlowMap = new IntFloatMap();
    private static final IntSet seenBulletIds = new IntSet();
    private static final IntSeq deadUnitKeys = new IntSeq();
    private static final IntSeq releasedBullets = new IntSeq();
    private static final IntIntMap jotaroKeepers = new IntIntMap();
    private static final Seq<Unit> extraJotaros = new Seq<>();
    private static final Seq<Sound> vanillaSounds = new Seq<>();
    private static float singleJotaroTimer = 0f;
    private static final Seq<CutsceneDuel> activeCutscenes = new Seq<>();
    private static final Seq<ShakenUnit> shakenUnits = new Seq<>();
    private static boolean eventsHooked = false;
    private static boolean soundsLoaded = false;

    private static final Color JOTARO_PURPLE = Color.valueOf("9c6bff");
    private static final Color JOTARO_GOLD = Color.valueOf("ffcf5c");
    private static final Color STAND_CYAN = Color.valueOf("7cf7ff");
    private static final Color JJBA_MAGENTA = Color.valueOf("e066ff");

    private static final float STAND_FORWARD_DIST = 22f;
    private static final float ORA_RETREAT_DIST = 0f;
    private static final float ORA_DURATION_TICKS = 210f;
    private static final float ORA_COOLDOWN_TICKS = 600f;
    private static final float ORA_VANISH_DELAY_TICKS = 21f;
    private static final float COMBO_RECOVERY_TICKS = 48f;
    private static final float YARE_INVULN_TICKS = 120f;
    private static final float JJS_HEAL_AMOUNT = 1000f;

    private static final float ENTRANCE_ROAR_TICKS = 300f;
    private static final float ENTRANCE_STUN_TICKS = 300f;
    private static final float ENTRANCE_STUN_RADIUS = 128f;

    private static final float INHALE_HOLD_TICKS = 732f;
    private static final float INHALE_TOTAL_TICKS = 936f;
    private static final float INHALE_COOLDOWN_TICKS = 720f;
    private static final float INHALE_RANGE = 240f;

    private static final float TS_PAUSE = 102f;
    private static final float TS_START_LEN = 156f;
    private static final float TS_TICK_LEN = 1560f;
    private static final float TS_RESUME_LEN = 132f;
    private static final float TS_TICK_START = TS_START_LEN + TS_PAUSE;
    private static final float TS_RESUME_START = TS_TICK_START + TS_TICK_LEN + TS_PAUSE;
    private static final float[] TS_SOUND_STARTS = {0f, TS_TICK_START, TS_RESUME_START};
    private static final boolean TIME_STOP_GLOBAL = true;
    private static final float TIME_STOP_DURATION = TS_RESUME_START + TS_RESUME_LEN;
    private static final float TIME_STOP_INTRO_EXPAND = TS_START_LEN;
    private static final float TIME_STOP_INTRO_SHRINK = 175f;
    private static final float TIME_STOP_RESUME_DURATION = TS_RESUME_LEN;
    private static final float TIME_STOP_COOLDOWN = 1800f;
    private static final float DOME_MAX_DRAW_R = 2200f;
    private static final float TIME_STOP_RADIUS = 320f;
    private static final int TIME_STOP_HITS_REQUIRED = 50;

    private static final float TIME_STOP_STAMINA_MAX = 3600f;
    private static final float TIME_STOP_STAMINA_DECAY = 1.0f;
    private static final float TIME_STOP_STAMINA_REGEN = 0.45f;

    private static final int ULTIMATE_M1_REQUIREMENT = 200;

    private static Effect circleFistEffect;
    private static Effect heavyCircleFistEffect;
    private static Effect dashAfterimageEffect;
    private static Effect sprintDustEffect;
    private static Effect oraFistEffect;
    private static Effect hardOraFistEffect;
    private static Effect oraWindStreakEffect;
    private static Effect clashImpactEffect;
    private static Effect downwashSmokeEffect;
    private static Effect downwashStreakEffect;
    private static Effect roarRingEffect;
    private static Effect bulletDeflectEffect;
    private static Effect teleportClockEffect;
    private static Effect inhaleWindStreakEffect;
    private static Effect swallowPopEffect;
    private static Effect menacingEffect;
    private static Effect goldenAuraArcEffect;
    private static Effect goldenAuraSparkEffect;
    private static Effect goldenAuraFlameEffect;

    public static void load(){
        loadEffectsAndStatuses();

        JotaroMeleeType normalPunch = new JotaroMeleeType(){{
            shape = JotaroMeleeShape.ARC;
            reach = 28f;
            arcAngle = 120f;
            damage = 1300f;
            buildingDamageMultiplier = 1.5f;
            maxTargets = 5;
            hitGround = true;
            hitAir = false;
            knockback = 2.8f;
            lungeSpeed = 0.65f;
            hitStatus = punchSlow;
            hitStatusDuration = 14f;
            accentColor = JOTARO_PURPLE;
            swingEffect = circleFistEffect;
            hitEffect = Fx.hitBulletColor;
        }};

        JotaroMeleeType standNormalPunch = new JotaroMeleeType(){{
            shape = JotaroMeleeShape.ARC;
            reach = 32f;
            arcAngle = 135f;
            damage = 1450f;
            buildingDamageMultiplier = 1.6f;
            maxTargets = 6;
            hitGround = true;
            hitAir = false;
            knockback = 3.4f;
            lungeSpeed = 0f;
            hitStatus = punchSlow;
            hitStatusDuration = 18f;
            accentColor = STAND_CYAN;
            swingEffect = circleFistEffect;
            hitEffect = Fx.hitBulletColor;
        }};

        JotaroMeleeType heavyFinisher = new JotaroMeleeType(){{
            shape = JotaroMeleeShape.ARC;
            reach = 34f;
            arcAngle = 145f;
            damage = 1820f;
            buildingDamageMultiplier = 1.9f;
            pierceArmor = true;
            maxTargets = 7;
            hitGround = true;
            hitAir = false;
            knockback = 8.4f;
            lungeSpeed = 1.6f;
            shake = 2.4f;
            hitStatus = heavyStun;
            hitStatusDuration = 30f;
            accentColor = JOTARO_GOLD;
            swingEffect = heavyCircleFistEffect;
            hitEffect = Fx.flakExplosion;
        }};

        JotaroMeleeType standHeavyFinisher = new JotaroMeleeType(){{
            shape = JotaroMeleeShape.ARC;
            reach = 36f;
            arcAngle = 155f;
            damage = 2150f;
            buildingDamageMultiplier = 2.0f;
            pierceArmor = true;
            maxTargets = 8;
            hitGround = true;
            hitAir = false;
            knockback = 9.8f;
            lungeSpeed = 0f;
            shake = 3.0f;
            hitStatus = standHeavyStun;
            hitStatusDuration = 42f;
            accentColor = JOTARO_GOLD;
            swingEffect = heavyCircleFistEffect;
            hitEffect = Fx.flakExplosion;
        }};

        JotaroMeleeType oraFlurryPunch = new JotaroMeleeType(){{
            shape = JotaroMeleeShape.ARC;
            reach = 32f;
            arcAngle = 135f;
            damage = 1180f;
            buildingDamageMultiplier = 1.7f;
            pierceArmor = true;
            maxTargets = 6;
            hitGround = true;
            hitAir = false;
            knockback = 0.15f;
            hitStatus = oraStun;
            hitStatusDuration = 14f;
            accentColor = JOTARO_PURPLE;
            swingEffect = oraFistEffect;
            hitEffect = Fx.hitBulletColor;
        }};

        JotaroMeleeType oraFinalFinisher = new JotaroMeleeType(){{
            shape = JotaroMeleeShape.ARC;
            reach = 36f;
            arcAngle = 155f;
            damage = 2400f;
            buildingDamageMultiplier = 2.1f;
            pierceArmor = true;
            maxTargets = 8;
            hitGround = true;
            hitAir = false;
            knockback = 18.5f;
            lungeSpeed = 0f;
            shake = 3.6f;
            hitStatus = standHeavyStun;
            hitStatusDuration = 48f;
            accentColor = JOTARO_GOLD;
            swingEffect = heavyCircleFistEffect;
            hitEffect = Fx.flakExplosion;
        }};

        JotaroMeleeWeapon jotaroFist = new JotaroMeleeWeapon("", normalPunch){{
            x = 4.5f;
            y = 1.5f;
            shootX = 0f;
            shootY = 5f;
            reload = 22f;
            mirror = true;
            alternate = true;
            rotate = false;
            recoil = 2.2f;
            shootCone = 85f;
            shootSound = Sounds.none;

            strikeHandler = (unit, mount, ox, oy, angle, weapon) -> {
                JotaroRuntime rt = getRuntime(unit);
                if(rt.entranceTimer > 0f || rt.cutsceneActive || rt.oraActive || rt.comboRecoveryTimer > 0f){
                    return;
                }

                rt.comboIdleTimer = 70f;
                rt.comboStep = (rt.comboStep + 1) % 6;

                boolean standOut = rt.standAwakened || rt.oraActive;
                float strikeX = ox;
                float strikeY = oy;
                if(standOut){
                    Vec2 spPos = getStandWorldPos(unit, rt, true);
                    strikeX = spPos.x;
                    strikeY = spPos.y;
                    rt.standPunchBob = 1f;
                }

                int hits;
                if(rt.comboStep == 0){
                    JotaroMeleeType finisher = standOut ? standHeavyFinisher : heavyFinisher;
                    hits = finisher.execute(unit, strikeX, strikeY, angle);
                    playSound(heavyPunchSound, strikeX, strikeY, 1f, 0.9f);
                    rt.comboRecoveryTimer = COMBO_RECOVERY_TICKS;
                }else{
                    JotaroMeleeType light = standOut ? standNormalPunch : normalPunch;
                    hits = light.execute(unit, strikeX, strikeY, angle);
                    playSound(punchSound, strikeX, strikeY, Mathf.random(0.95f, 1.06f), 0.78f);
                }

                if(hits > 0){
                    registerCombatHit(rt, false);
                }
            };
        }};

        jotaro = new UnitType("jotaro-kujo"){
            {
                localizedName = "Jotaro Kujo";
                description = "Heavy melee Stand powerhouse. Regenerates 1000 HP/s, inhales flyers & bullets, awakens Star Platinum at <=85% HP, deflects bullets, time-skip teleports, stops time across the whole map for 34.2s, clashes with enemy Jotaros, and unlocks a 31.7s Beatdown Ultimate.";
                constructor = MechUnit::create;
                aiController = () -> createJotaroController();
                controller = u -> createJotaroController();

                flying = false;
                speed = 1.06f;
                rotateSpeed = 6.5f;
                baseRotateSpeed = 6.5f;
                hitSize = 11f;
                health = 32000f;
                armor = 50f;
                drag = 0.35f;
                accel = 0.55f;
                healFlash = false;
                mechStepParticles = false;

                stepSound = UnitTypes.dagger != null ? UnitTypes.dagger.stepSound : Sounds.mechStepSmall;
                stepSoundVolume = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundVolume : 0.5f;
                stepSoundPitch = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundPitch : 1f;
                stepSoundPitchRange = UnitTypes.dagger != null ? UnitTypes.dagger.stepSoundPitchRange : 0.1f;

                targetAir = false;
                targetGround = true;
                autoFindTarget = false;
                faceTarget = true;
                omniMovement = true;
                useUnitCap = true;

                hidden = false;
                allowedInPayloads = true;
                outlines = false;

                weapons.add(jotaroFist);
                abilities.addAll(
                    new LungeOrTeleportAbility(),
                    new CombatFlankDodgeAbility(),
                    new VacuumInhaleAbility(),
                    new StandOraRushAbility(oraFlurryPunch, oraFinalFinisher),
                    new StarPlatinumAbility(),
                    new TheWorldAbility(),
                    new UltimateBeatdownAbility(),
                    new YareResolveAbility()
                );
            }

            @Override
            public void init(){
                super.init();
                for(Weapon w : weapons){
                    if(w.bullet != null){
                        w.bullet.rangeOverride = 58f;
                    }
                }
            }

            @Override
            public void createIcons(MultiPacker packer){
            }

            @Override
            public void load(){
                super.load();
                UnitType d = UnitTypes.dagger;
                if(d != null){
                    if(d.region == null || !d.region.found()) d.load();
                    region = d.region;
                    previewRegion = d.previewRegion;
                    legRegion = d.legRegion;
                    legBaseRegion = d.legBaseRegion;
                    baseRegion = d.baseRegion;
                    cellRegion = d.cellRegion;
                    outlineRegion = d.outlineRegion;
                    shadowRegion = d.shadowRegion;
                    softShadowRegion = d.softShadowRegion;
                    uiIcon = d.uiIcon;
                    fullIcon = d.fullIcon;
                    stepSound = d.stepSound;
                    stepSoundVolume = d.stepSoundVolume;
                    stepSoundPitch = d.stepSoundPitch;
                    stepSoundPitchRange = d.stepSoundPitchRange;
                }

                starPlatinumRegion = Core.atlas.find("ability-additions-star-platinum");
                if(!starPlatinumRegion.found()){
                    starPlatinumRegion = Core.atlas.find("star-platinum");
                }

                menacingRegion = Core.atlas.find("ability-additions-menacing");
                if(!menacingRegion.found()){
                    menacingRegion = Core.atlas.find("menacing");
                }
            }

            @Override
            public boolean targetable(Unit unit, Team targeter){
                JotaroRuntime rt = runtimes.get(unit.id);
                if(rt != null && (rt.invulnTimer > 0f || rt.entranceTimer > 0f || rt.cutsceneActive)) return false;
                return super.targetable(unit, targeter);
            }

            @Override
            public boolean hittable(Unit unit){
                JotaroRuntime rt = runtimes.get(unit.id);
                if(rt != null && (rt.invulnTimer > 0f || rt.entranceTimer > 0f || rt.cutsceneActive)) return false;
                return super.hittable(unit);
            }

            @Override
            public boolean killable(Unit unit){
                JotaroRuntime rt = runtimes.get(unit.id);
                if(rt != null && (rt.invulnTimer > 0f || rt.entranceTimer > 0f || rt.cutsceneActive)) return false;
                return super.killable(unit);
            }

            @Override
            public void killed(Unit unit){
                JotaroRuntime rt = runtimes.get(unit.id);
                if(rt != null && rt.inhaleActive){
                    stopInhaleAudio();
                    rt.inhaleActive = false;
                }
                super.killed(unit);
            }

            @Override
            public void update(Unit unit){
                super.update(unit);

                if(!(unit.controller() instanceof JotaroCommandAI) && !unit.isPlayer()){
                    UnitController prev = unit.controller();
                    JotaroCommandAI next = createJotaroController();
                    if(prev instanceof CommandAI old){
                        next.command = old.command;
                        next.targetPos = old.targetPos;
                        next.commandQueue.set(old.commandQueue);
                        if(!(old.attackTarget instanceof Unit u && u.isFlying())){
                            next.attackTarget = old.attackTarget;
                        }
                    }
                    unit.controller(next);
                }

                JotaroRuntime rt = getRuntime(unit);
                updateTimeStopStamina(unit, rt);

                rt.healTimer += Time.delta;
                if(rt.healTimer >= 60f){
                    rt.healTimer -= 60f;
                    if(!unit.dead && unit.health < unit.maxHealth){
                        unit.heal(JJS_HEAL_AMOUNT);
                    }
                }

                if(rt.entranceTimer > 0f){
                    rt.entranceTimer = Math.max(0f, rt.entranceTimer - Time.delta);
                }
                if(unit.controller() instanceof JotaroCommandAI ai){
                    ai.standAwakened = rt.standAwakened;
                    ai.standActiveOut = rt.standAwakened || rt.oraActive || rt.oraVanishDelay > 0f || rt.inhaleActive;
                    ai.entrancePaused = rt.entranceTimer > 0f || rt.cutsceneActive;
                    rt.oraRetreat = Mathf.approachDelta(rt.oraRetreat, (rt.oraActive && !rt.cutsceneActive) ? 1f : 0f, rt.oraActive ? 0.03f : 0.05f);
                    ai.retreatAmount = rt.oraRetreat * ORA_RETREAT_DIST;
                }

                if(rt.invulnTimer > 0f){
                    rt.invulnTimer = Math.max(0f, rt.invulnTimer - Time.delta);
                    unit.dead = false;
                    if(unit.health < 1f) unit.health = 1f;
                }
                if(rt.standPunchBob > 0f){
                    rt.standPunchBob = Math.max(0f, rt.standPunchBob - Time.delta * 0.14f);
                }
                if(rt.comboRecoveryTimer > 0f){
                    rt.comboRecoveryTimer = Math.max(0f, rt.comboRecoveryTimer - Time.delta);
                }
                if(rt.comboIdleTimer > 0f){
                    rt.comboIdleTimer = Math.max(0f, rt.comboIdleTimer - Time.delta);
                    if(rt.comboIdleTimer <= 0f){
                        rt.comboStep = 0;
                    }
                }
            }

            @Override
            public void draw(Unit unit){
                super.draw(unit);
                if(Vars.headless) return;

                JotaroRuntime rt = runtimes.get(unit.id);
                if(rt == null) return;

                drawTimeStopClockVisual(rt);
                drawStandManifestation(unit, rt);

                if(rt.invulnTimer > 0f || rt.entranceTimer > 0f){
                    float z = Draw.z();
                    Draw.z(Layer.effect);
                    Color c1 = rt.entranceTimer > 0f ? STAND_CYAN : JOTARO_GOLD;
                    float pulse = Mathf.absin(Time.time, 2.5f, 1.8f);
                    Draw.blend(Blending.additive);
                    Draw.color(c1, JOTARO_PURPLE, Mathf.absin(Time.time, 3f, 1f));
                    Draw.alpha(0.35f);
                    Fill.circle(unit.x, unit.y, unit.hitSize + 4f + pulse);
                    Draw.alpha(0.85f);
                    Lines.stroke(2.4f);
                    Lines.circle(unit.x, unit.y, unit.hitSize + 5.5f + pulse);
                    Draw.color(Color.white, c1, 0.5f);
                    Draw.alpha(0.65f);
                    Lines.stroke(1.2f);
                    Lines.arc(unit.x, unit.y, unit.hitSize + 8.5f + pulse, 0.35f, Time.time * 4f);
                    Lines.arc(unit.x, unit.y, unit.hitSize + 8.5f + pulse, 0.35f, Time.time * 4f + 180f);
                    Draw.blend();
                    Draw.color();
                    Draw.z(z);
                }
            }
        };
    }

    private static void registerCombatHit(JotaroRuntime rt, boolean fromBarrage){
        if(rt.oraCooldown <= 0f && !rt.oraActive){
            rt.oraCharge = Math.min(6, rt.oraCharge + 1);
        }
        if(rt.standAwakened && rt.timeStopCooldown <= 0f && rt.timeStopActiveTimer <= 0f){
            rt.timeStopHits = Math.min(TIME_STOP_HITS_REQUIRED, rt.timeStopHits + 1);
        }
        if(!rt.ultimateReady && !rt.cutsceneActive){
            if(fromBarrage){
                rt.barrageUltTick++;
                if(rt.barrageUltTick >= 3){
                    rt.barrageUltTick = 0;
                    rt.ultimateM1Count = Math.min(ULTIMATE_M1_REQUIREMENT, rt.ultimateM1Count + 1);
                }
            }else{
                rt.ultimateM1Count = Math.min(ULTIMATE_M1_REQUIREMENT, rt.ultimateM1Count + 1);
            }
            if(rt.ultimateM1Count >= ULTIMATE_M1_REQUIREMENT){
                rt.ultimateReady = true;
            }
        }
    }

    private static boolean hasEnemyJotaro(Unit unit){
        for(Unit other : Groups.unit){
            if(other != null && !other.dead && other.isAdded() && other.type == jotaro && other.team != unit.team){
                return true;
            }
        }
        return false;
    }

    private static boolean hasActiveZoneOwnedBy(Unit owner){
        for(int i = 0; i < timeStopZones.size; i++){
            TimeStopZone z = timeStopZones.get(i);
            if(z.timer > 0f && z.owner == owner) return true;
        }
        return false;
    }

    private static boolean hasActiveEnemyTimeStopFor(Unit unit){
        for(int i = 0; i < timeStopZones.size; i++){
            TimeStopZone z = timeStopZones.get(i);
            if(z.timer <= 0f || z.team == unit.team) continue;
            float activeR = getZoneActiveRadius(z);
            if(unit.within(z.x, z.y, Math.max(24f, activeR) + unit.hitSize * 0.5f) && getZoneTimeFlow(z) <= 0.35f){
                return true;
            }
        }
        return false;
    }

    private static void updateTimeStopStamina(Unit unit, JotaroRuntime rt){
        if(unit == null || unit.dead) return;
        boolean enemyJotaroPresent = hasEnemyJotaro(unit);
        boolean myZone = hasActiveZoneOwnedBy(unit);
        boolean enemyZone = hasActiveEnemyTimeStopFor(unit);

        if(!enemyJotaroPresent){
            rt.tsStamina = Math.min(TIME_STOP_STAMINA_MAX, rt.tsStamina + TIME_STOP_STAMINA_REGEN * Time.delta);
            return;
        }

        if(enemyZone){
            float decayMult = myZone ? 0.5f : 1.0f;
            rt.tsStamina = Math.max(0f, rt.tsStamina - TIME_STOP_STAMINA_DECAY * decayMult * Time.delta);
        }else if(!myZone){
            rt.tsStamina = Math.min(TIME_STOP_STAMINA_MAX, rt.tsStamina + TIME_STOP_STAMINA_REGEN * Time.delta);
        }
    }

    private static boolean isExemptFromZone(Unit u, TimeStopZone zone){
        if(u.type != jotaro) return false;
        if(zone.owner == u) return true;
        if(u.team == zone.team) return false;
        JotaroRuntime rt = runtimes.get(u.id);
        return rt == null || rt.tsStamina > 0f;
    }

    private static void addBarrageShake(Unit target, float intensity, float duration){
        if(target == null || target.dead) return;
        for(int i = 0; i < shakenUnits.size; i++){
            ShakenUnit su = shakenUnits.get(i);
            if(su.unit == target){
                su.timer = Math.max(su.timer, duration);
                su.intensity = Math.max(su.intensity, intensity);
                return;
            }
        }
        ShakenUnit su = new ShakenUnit();
        su.unit = target;
        su.timer = duration;
        su.intensity = intensity;
        shakenUnits.add(su);
    }

    private static @Nullable Building findClosestEnemyBuilding(Team team, float x, float y, float range){
        Building best = null;
        float bestDst2 = range * range;
        for(Team t : Team.all){
            if(t == team || t.data().buildings.isEmpty()) continue;
            for(Building b : t.data().buildings){
                if(b == null || !b.isAdded() || b.dead || !b.block.targetable) continue;
                float edge = b.hitSize() * 0.5f;
                float dst = Mathf.dst(x, y, b.x, b.y) - edge;
                if(dst <= range && dst * dst < bestDst2){
                    bestDst2 = dst * dst;
                    best = b;
                }
            }
        }
        return best;
    }

    private static @Nullable TimeStopZone findFrozenZoneForUnit(Unit u){
        for(int i = 0; i < timeStopZones.size; i++){
            TimeStopZone zone = timeStopZones.get(i);
            if(zone.timer <= 0f || zone.damageReleased) continue;
            if(isExemptFromZone(u, zone)) continue;
            float activeR = getZoneActiveRadius(zone);
            if(u.within(zone.x, zone.y, Math.max(24f, activeR) + u.hitSize * 0.5f) && getZoneTimeFlow(zone) <= 0.35f){
                return zone;
            }
        }
        return null;
    }

    private static @Nullable TimeStopZone findFrozenZoneForBuilding(Building b){
        for(int i = 0; i < timeStopZones.size; i++){
            TimeStopZone zone = timeStopZones.get(i);
            if(zone.timer <= 0f || zone.damageReleased) continue;
            float activeR = getZoneActiveRadius(zone);
            if(b.within(zone.x, zone.y, Math.max(24f, activeR) + b.hitSize() * 0.5f) && getZoneTimeFlow(zone) <= 0.35f){
                return zone;
            }
        }
        return null;
    }

    private static JotaroCommandAI createJotaroController(){
        JotaroCommandAI ai = new JotaroCommandAI();
        ai.onDashAudio = u -> playSound(dashSound, u.x, u.y, Mathf.random(0.95f, 1.1f), 0.95f);
        ai.onTeleportBlink = (u, oldPos) -> {
            teleportClockEffect.at(oldPos.x, oldPos.y, u.rotation, JOTARO_PURPLE);
            teleportClockEffect.at(u.x, u.y, u.rotation, JOTARO_GOLD);
            playSound(teleportSound != Sounds.none ? teleportSound : dashSound, u.x, u.y, 1.1f, 0.95f);
        };
        return ai;
    }

    private static Vec2 getStandWorldPos(Unit unit, JotaroRuntime rt, boolean combatForward){
        if(rt.cutsceneActive && rt.cutsceneShowStand){
            float bob = Mathf.sin(Time.time, 7f, 1.0f);
            float push = rt.standPunchBob * 3.5f;
            return Tmp.v2.set(
                rt.cutsceneStandX + Angles.trnsx(rt.cutsceneStandRot, push),
                rt.cutsceneStandY + Angles.trnsy(rt.cutsceneStandRot, push) + bob
            );
        }
        float bob = Mathf.sin(Time.time, 7f, 1.4f);
        float roarJitter = rt.entranceTimer > 0f ? Mathf.range(0.6f) : 0f;
        float forward = combatForward ? (STAND_FORWARD_DIST + rt.standPunchBob * 5f + rt.oraRetreat * ORA_RETREAT_DIST) : -6f;
        float side = combatForward ? 0f : 7f;
        float sx = unit.x + Angles.trnsx(unit.rotation, forward) + Angles.trnsx(unit.rotation - 90f, side) + roarJitter;
        float sy = unit.y + Angles.trnsy(unit.rotation, forward) + Angles.trnsy(unit.rotation - 90f, side) + bob + roarJitter;
        return Tmp.v2.set(sx, sy);
    }

    private static void drawStandManifestation(Unit unit, JotaroRuntime rt){
        boolean showStand = rt.standAwakened || rt.oraActive || rt.oraVanishDelay > 0f || rt.inhaleActive || rt.cutsceneShowStand;
        if(!showStand) return;

        boolean fighting = rt.oraActive || rt.oraVanishDelay > 0f || rt.inhaleActive || rt.cutsceneShowStand || rt.standPunchBob > 0.01f
            || (unit.controller() instanceof JotaroCommandAI ai && (ai.attackTarget != null || ai.combatEngaged));

        float appear = rt.cutsceneShowStand ? 1f : (rt.standAwakened ? Mathf.clamp(rt.standEntranceAnim) : 1f);
        Vec2 spPos = getStandWorldPos(unit, rt, fighting);
        float sx = spPos.x;
        float sy = spPos.y;
        float drawRot = rt.cutsceneShowStand ? rt.cutsceneStandRot : (rt.inhaleActive ? rt.inhaleAngle : unit.rotation);

        float z = Draw.z();
        Draw.z(Layer.groundUnit + 0.08f);

        float pulse = 1f + Mathf.absin(Time.time, 4f, 0.1f);
        Draw.blend(Blending.additive);
        Draw.color(JOTARO_PURPLE, STAND_CYAN, Mathf.absin(Time.time, 8f, 0.5f));
        Draw.alpha((rt.entranceTimer > 0f ? 0.45f : 0.28f) * appear);
        Fill.circle(sx, sy, (rt.entranceTimer > 0f ? 17f : 12.5f) * appear * pulse);
        Draw.color(STAND_CYAN, Color.white, 0.35f);
        Draw.alpha((rt.entranceTimer > 0f ? 0.55f : 0.32f) * appear);
        Lines.stroke(1.4f);
        Lines.circle(sx, sy, (rt.entranceTimer > 0f ? 19f : 13.5f) * appear * pulse);
        Draw.blend();

        if(starPlatinumRegion != null && starPlatinumRegion.found()){
            float roarPulse = rt.entranceTimer > 0f ? (1f + Mathf.absin(Time.time, 4f, 0.08f)) : 1f;
            float scl = (0.72f + 0.28f * appear) * roarPulse;
            float w = starPlatinumRegion.width * starPlatinumRegion.scl() * scl;
            float h = starPlatinumRegion.height * starPlatinumRegion.scl() * scl;
            Draw.color(Color.white, JOTARO_PURPLE, 0.16f);
            Draw.alpha(0.94f * appear);
            Draw.rect(starPlatinumRegion, sx, sy, w, h, drawRot - 90f);
        }else{
            Draw.color(JOTARO_PURPLE, STAND_CYAN, 0.4f);
            Draw.alpha(0.78f * appear);
            Drawf.tri(sx, sy, 13f * appear, 20f * appear, drawRot);
            Fill.circle(sx, sy, 7f * appear);
        }

        Draw.color();
        Draw.z(z);
    }

    private static void drawTimeStopClockVisual(JotaroRuntime rt){
        if(rt.clockVisualTimer <= 0f) return;

        float total = TIME_STOP_INTRO_EXPAND;
        float frac = 1f - (rt.clockVisualTimer / total);
        float alpha = Mathf.clamp(1f - frac * frac);
        float radius = Mathf.lerp(22f, TIME_STOP_RADIUS * 0.92f, Interp.pow2Out.apply(frac));

        float z = Draw.z();
        Draw.z(Layer.flyingUnit + 0.5f);

        Draw.blend(Blending.additive);
        Draw.color(JOTARO_GOLD, Color.white, 0.3f);
        Draw.alpha(alpha * 0.95f);
        Lines.stroke(4.6f * alpha + 0.9f);
        Lines.circle(rt.clockOriginX, rt.clockOriginY, radius);

        Draw.color(JOTARO_PURPLE, JOTARO_GOLD, 0.4f);
        Draw.alpha(alpha * 0.85f);
        Lines.stroke(2.8f * alpha + 0.6f);
        Lines.circle(rt.clockOriginX, rt.clockOriginY, radius * 0.82f);
        Lines.stroke(1.4f * alpha + 0.3f);
        Lines.circle(rt.clockOriginX, rt.clockOriginY, radius * 0.24f);

        for(int i = 0; i < 12; i++){
            float a = i * 30f;
            boolean cardinal = (i % 3 == 0);
            float len = cardinal ? radius * 0.22f : radius * 0.14f;
            Lines.stroke((cardinal ? 3.2f : 1.8f) * alpha + 0.4f);
            float ix = rt.clockOriginX + Angles.trnsx(a, radius - len);
            float iy = rt.clockOriginY + Angles.trnsy(a, radius - len);
            Lines.lineAngle(ix, iy, a, len);
        }

        float minuteAng = 90f - rt.clockHandAngle;
        float hourAng = 90f - rt.clockHandAngle * 0.16f;
        Draw.color(Color.white, JOTARO_GOLD, 0.45f);
        Draw.alpha(alpha * 0.98f);
        Lines.stroke(3.4f * alpha + 0.9f);
        Lines.lineAngle(rt.clockOriginX, rt.clockOriginY, minuteAng, radius * 0.74f);
        Lines.stroke(4.4f * alpha + 1.1f);
        Lines.lineAngle(rt.clockOriginX, rt.clockOriginY, hourAng, radius * 0.50f);
        Fill.circle(rt.clockOriginX, rt.clockOriginY, 4.5f * alpha + 1.5f);
        Draw.blend();

        Draw.color();
        Draw.z(z);
    }

    private static void triggerYareYare(Unit unit, JotaroRuntime rt){
        if(rt.resolveTriggeredBelow || rt.resolveCooldown > 0f) return;
        rt.resolveTriggeredBelow = true;
        rt.resolveCooldown = 1200f;
        rt.invulnTimer = YARE_INVULN_TICKS;

        unit.apply(resolveBuff, 12f);
        unit.unapply(StatusEffects.slow);
        unit.unapply(StatusEffects.freezing);
        unit.unapply(StatusEffects.tarred);
        unit.unapply(StatusEffects.burning);
        unit.unapply(StatusEffects.melting);
        unit.unapply(StatusEffects.shocked);
        unit.unapply(StatusEffects.sapped);

        Fx.healWave.at(unit.x, unit.y, JOTARO_GOLD);
        playSound(yareYareSound, unit.x, unit.y, 1f, 0.95f);
    }

    private static void stopInhaleAudio(){
        if(!Vars.headless && inhaleSound != null && inhaleSound != Sounds.none){
            inhaleSound.stop();
        }
    }

    private static void stopAllLongSounds(){
        if(Vars.headless) return;
        Sound[] all = {inhaleSound, oraRushSound, oraRush2Sound, standSummonSound, timeStopSound, timeStopTickSound, timeStopResumeSound, ultimateSound};
        for(Sound s : all){
            if(s != null && s != Sounds.none){
                s.stop();
            }
        }
    }

    private static void silenceWorldAudio(boolean firstFreezeTick){
        if(Vars.headless) return;
        if(Vars.control != null && Vars.control.sound != null){
            if(firstFreezeTick){
                Vars.control.sound.stop();
            }
            Vars.control.sound.keepSilent();
        }
        for(int i = 0; i < vanillaSounds.size; i++){
            vanillaSounds.get(i).stop();
        }
    }

    public static void init(){
        resolveModSounds();
        TimeStopWarpShader.init();
        if(eventsHooked) return;
        eventsHooked = true;

        Events.run(Trigger.update, () -> {
            enforceSingleJotaro();
            updateTimeStopWorld();
            updateCutscenes();
            updateShakenUnits();
        });
        Events.run(Trigger.draw, () -> {
            drawTimeStopDomes();
            drawCutsceneOverlays();
        });

        Events.on(UnitDamageEvent.class, e -> {
            if(e.unit == null) return;
            if(e.unit.type == jotaro){
                if(e.unit.controller() instanceof JotaroCommandAI ai){
                    ai.notifyThreatened();
                }
                if(e.unit.healthf() <= 0.45f){
                    JotaroRuntime rt = getRuntime(e.unit);
                    triggerYareYare(e.unit, rt);
                }
            }

            if(timeStopZones.size > 0 && (e.unit.hasEffect(timeStopFreeze) || frozenUnits.containsKey(e.unit.id))){
                TimeStopZone zone = findFrozenZoneForUnit(e.unit);
                if(zone != null){
                    FrozenUnit fu = frozenUnits.get(e.unit.id);
                    float dmg = fu != null ? Math.max(0f, fu.lockedHealth - e.unit.health) : 0f;
                    if(dmg <= 0.01f && e.bullet != null){
                        dmg = Math.max(25f, e.bullet.damage * 0.65f);
                    }
                    if(dmg > 0.01f){
                        zone.queuedDamage.put(e.unit.id, zone.queuedDamage.get(e.unit.id, 0f) + dmg);
                    }
                    if(fu != null && fu.lockedHealth > 0f){
                        e.unit.health = fu.lockedHealth;
                        e.unit.dead = false;
                        e.unit.vel.setZero();
                    }
                }
            }
        });

        Events.on(ResetEvent.class, e -> {
            stopAllLongSounds();
            TimeStopWarpShader.clear();
            runtimes.clear();
            timeStopZones.clear();
            frozenUnits.clear();
            frozenBullets.clear();
            unitFlowMap.clear();
            seenBulletIds.clear();
            deadUnitKeys.clear();
            releasedBullets.clear();
            jotaroKeepers.clear();
            extraJotaros.clear();
            singleJotaroTimer = 0f;
            activeCutscenes.clear();
            shakenUnits.clear();
        });
    }

    private static void updateShakenUnits(){
        if(Vars.state.isPaused() || shakenUnits.size == 0) return;
        for(int i = shakenUnits.size - 1; i >= 0; i--){
            ShakenUnit su = shakenUnits.get(i);
            su.timer -= Time.delta;
            if(su.unit == null || su.unit.dead || !su.unit.isAdded()){
                shakenUnits.remove(i);
                continue;
            }
            su.unit.set(su.unit.x - su.lastOffX, su.unit.y - su.lastOffY);
            su.lastOffX = 0f;
            su.lastOffY = 0f;

            if(su.timer <= 0f){
                shakenUnits.remove(i);
                continue;
            }

            float ox = Mathf.range(su.intensity);
            float oy = Mathf.range(su.intensity);
            Tile t = Vars.world.tileWorld(su.unit.x + ox, su.unit.y + oy);
            if(t != null && !t.solid()){
                su.lastOffX = ox;
                su.lastOffY = oy;
                su.unit.set(su.unit.x + ox, su.unit.y + oy);
            }
        }
    }

    private static void updateCutscenes(){
        if(activeCutscenes.size == 0) return;

        if(Vars.state.isPaused()){
            long now = System.nanoTime();
            for(int i = 0; i < activeCutscenes.size; i++){
                activeCutscenes.get(i).lastNano = now;
            }
            return;
        }

        long now = System.nanoTime();
        for(int i = activeCutscenes.size - 1; i >= 0; i--){
            CutsceneDuel duel = activeCutscenes.get(i);
            Unit jotaroUnit = duel.jotaro;
            Unit victim = duel.victim;
            JotaroRuntime rt = duel.rt;

            if(jotaroUnit == null || jotaroUnit.dead || !jotaroUnit.isAdded() || victim == null || victim.dead || !victim.isAdded()){
                if(rt != null){
                    rt.cutsceneActive = false;
                    rt.cutsceneShowStand = false;
                    rt.cutsceneGoldenAura = false;
                }
                activeCutscenes.remove(i);
                continue;
            }

            float dtSec = Math.min(0.1f, Math.max(0f, (now - duel.lastNano) / 1_000_000_000f));
            duel.lastNano = now;

            float prevSec = duel.realSec;
            duel.realSec += dtSec;
            float sec = duel.realSec;

            float faceAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
            jotaroUnit.rotation = faceAng;

            victim.health = Math.max(1f, duel.lockedVictimHealth);
            victim.dead = false;
            victim.apply(cutsceneLock, 12f);

            for(Bullet b : Groups.bullet){
                if(b == null || !b.isAdded()) continue;
                if(b.within(jotaroUnit, 72f) || b.within(victim, 72f)){
                    b.remove();
                }
            }

            if(sec < 30.6f){
                victim.vel.setZero();
            }

            float spStandDist = victim.hitSize * 0.5f + 16f;
            rt.cutsceneGoldenAura = sec >= 5.3f && sec < 31.7f;

            if(rt.cutsceneGoldenAura && sec < 30.6f){
                if(Mathf.chanceDelta(0.45f)){
                    goldenAuraFlameEffect.at(jotaroUnit.x + Mathf.range(8f), jotaroUnit.y + Mathf.range(4f), 90f + Mathf.range(10f), JOTARO_GOLD);
                }
                if(Mathf.chanceDelta(0.38f)){
                    goldenAuraArcEffect.at(jotaroUnit.x, jotaroUnit.y, Mathf.random(360f), JOTARO_GOLD);
                }
                if(Mathf.chanceDelta(0.65f)){
                    goldenAuraSparkEffect.at(jotaroUnit.x + Mathf.range(11f), jotaroUnit.y + Mathf.range(8f), 90f + Mathf.range(22f), JOTARO_GOLD);
                }
                if(rt.cutsceneShowStand){
                    if(Mathf.chanceDelta(0.40f)){
                        goldenAuraFlameEffect.at(rt.cutsceneStandX + Mathf.range(8f), rt.cutsceneStandY + Mathf.range(4f), 90f + Mathf.range(10f), JOTARO_GOLD);
                    }
                    if(Mathf.chanceDelta(0.34f)){
                        goldenAuraArcEffect.at(rt.cutsceneStandX, rt.cutsceneStandY, Mathf.random(360f), JOTARO_GOLD);
                    }
                    if(Mathf.chanceDelta(0.55f)){
                        goldenAuraSparkEffect.at(rt.cutsceneStandX + Mathf.range(11f), rt.cutsceneStandY + Mathf.range(8f), 90f + Mathf.range(22f), JOTARO_GOLD);
                    }
                }
            }

            boolean jotaroMovingThisTick = false;

            if(sec < 1.9f){
                rt.cutsceneShowStand = false;
                if(prevSec <= 0.05f){
                    duel.knockSpeed = 3.6f;
                    heavyCircleFistEffect.at(victim.x, victim.y, duel.initialPushAngle, JOTARO_PURPLE);
                }
                if(sec < 1.6f){
                    duel.knockSpeed *= Mathf.pow(0.95f, Time.delta);
                    moveUnitWallSafe(victim, duel.initialPushAngle, duel.knockSpeed * Time.delta);
                }
            }else if(sec < 5.3f){
                rt.cutsceneShowStand = false;
                float dist = jotaroUnit.dst(victim);
                float walkGoal = victim.hitSize * 0.5f + 42f;
                if(dist > walkGoal && sec >= 2.0f){
                    float remTicks = Math.max(12f, (5.2f - sec) * 60f);
                    float walkSpd = Mathf.clamp((dist - walkGoal) / remTicks, 0.45f, 1.35f);
                    jotaroUnit.moveAt(Tmp.v1.trns(faceAng, walkSpd));
                    jotaroMovingThisTick = true;
                }
                if(Mathf.chanceDelta(0.09f)){
                    spawnMenacingBehind(jotaroUnit, faceAng);
                }
            }else if(sec < 9.0f){
                rt.cutsceneShowStand = false;
                if(prevSec < 5.3f){
                    roarRingEffect.at(jotaroUnit.x, jotaroUnit.y, 0f, JOTARO_GOLD);
                    Effect.shake(3.2f, 14f, jotaroUnit);
                }
                if(Mathf.chanceDelta(0.09f)){
                    spawnMenacingBehind(jotaroUnit, faceAng);
                }
            }else if(sec < 10.7f){
                if(prevSec < 9.0f){
                    roarRingEffect.at(jotaroUnit.x, jotaroUnit.y, 0f, JOTARO_GOLD);
                }
                rt.cutsceneShowStand = true;
                float t = Mathf.clamp((sec - 9.0f) / 1.7f);
                float tx = victim.x - Angles.trnsx(faceAng, spStandDist);
                float ty = victim.y - Angles.trnsy(faceAng, spStandDist);
                rt.cutsceneStandX = Mathf.lerp(jotaroUnit.x + Angles.trnsx(faceAng, 14f), tx, Interp.pow2Out.apply(t));
                rt.cutsceneStandY = Mathf.lerp(jotaroUnit.y + Angles.trnsy(faceAng, 14f), ty, Interp.pow2Out.apply(t));
                rt.cutsceneStandRot = faceAng;
            }else if(sec < 11.0f){
                if(prevSec < 10.7f){
                    rt.standPunchBob = 1.2f;
                    duel.knockSpeed = 3.8f;
                    duel.pushAngle = faceAng;
                    heavyCircleFistEffect.at(victim.x, victim.y, faceAng, JOTARO_GOLD);
                    Effect.shake(4.0f, 12f, victim);
                }
                if(!duel.teleportedBehind && sec >= 10.8f){
                    duel.teleportedBehind = true;
                    duel.knockSpeed = 0f;
                    teleportBothRelative(jotaroUnit, rt, victim, duel.pushAngle, spStandDist, true);
                }else if(!duel.teleportedBehind){
                    duel.knockSpeed *= Mathf.pow(0.92f, Time.delta);
                    moveUnitWallSafe(victim, duel.pushAngle, duel.knockSpeed * Time.delta);
                }else{
                    float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                    positionStandInFront(rt, victim, atkAng, spStandDist);
                }
            }else if(sec < 14.3f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                jotaroMovingThisTick = runDynamicBarrageStep(duel, jotaroUnit, rt, victim, atkAng, 4.0f, 0.55f, false);
            }else if(sec < 15.0f){
                float liveAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                if(!duel.teleportedFront && sec >= 14.6f){
                    duel.teleportedFront = true;
                    teleportBothRelative(jotaroUnit, rt, victim, liveAng, spStandDist, false);
                }
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                positionStandInFront(rt, victim, atkAng, spStandDist);
            }else if(sec < 20.6f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                jotaroMovingThisTick = runDynamicBarrageStep(duel, jotaroUnit, rt, victim, atkAng, 3.0f, 0.72f, true);
            }else if(sec < 22.0f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                if(!isSolidAhead(jotaroUnit, atkAng + 180f, 14f)){
                    jotaroUnit.moveAt(Tmp.v1.trns(atkAng + 180f, 1.05f));
                    jotaroMovingThisTick = true;
                }
                rt.cutsceneStandX = jotaroUnit.x + Angles.trnsx(atkAng, 16f);
                rt.cutsceneStandY = jotaroUnit.y + Angles.trnsy(atkAng, 16f);
                rt.cutsceneStandRot = atkAng;
            }else if(sec < 23.2f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                float t = Mathf.clamp((sec - 22.0f) / 1.1f);
                float sx = victim.x - Angles.trnsx(atkAng, spStandDist);
                float sy = victim.y - Angles.trnsy(atkAng, spStandDist);
                rt.cutsceneStandX = Mathf.lerp(jotaroUnit.x + Angles.trnsx(atkAng, 16f), sx, Interp.pow2In.apply(t));
                rt.cutsceneStandY = Mathf.lerp(jotaroUnit.y + Angles.trnsy(atkAng, 16f), sy, Interp.pow2In.apply(t));
                rt.cutsceneStandRot = atkAng;
            }else if(sec < 24.0f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                positionStandInFront(rt, victim, atkAng, spStandDist);
                if(prevSec < 23.2f){
                    rt.standPunchBob = 1.3f;
                    duel.knockSpeed = 3.2f;
                    heavyCircleFistEffect.at(victim.x, victim.y, atkAng, JOTARO_GOLD);
                    Effect.shake(5.0f, 14f, victim);
                }
                duel.knockSpeed *= Mathf.pow(0.90f, Time.delta);
                moveUnitWallSafe(victim, atkAng, duel.knockSpeed * Time.delta);
            }else if(sec < 29.5f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                if(prevSec < 24.9f && sec >= 24.9f){
                    duel.knockSpeed = 4.6f;
                    heavyCircleFistEffect.at(victim.x, victim.y, atkAng, JOTARO_GOLD);
                    roarRingEffect.at(victim.x, victim.y, atkAng, JOTARO_GOLD);
                    Effect.shake(5.5f, 14f, victim);
                }
                if(duel.knockSpeed > 0.1f){
                    duel.knockSpeed *= Mathf.pow(0.90f, Time.delta);
                    moveUnitWallSafe(victim, atkAng, duel.knockSpeed * Time.delta);
                }
                jotaroMovingThisTick = runDynamicBarrageStep(duel, jotaroUnit, rt, victim, atkAng, 2.2f, 0.95f, true);
            }else if(sec < 30.6f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                float backFrac = Mathf.clamp((sec - 29.5f) / 1.0f);
                positionStandInFront(rt, victim, atkAng, Mathf.lerp(spStandDist, spStandDist + 22f, backFrac));
            }else if(sec < 31.70f){
                float atkAng = Angles.angle(jotaroUnit.x, jotaroUnit.y, victim.x, victim.y);
                if(prevSec < 30.6f){
                    positionStandInFront(rt, victim, atkAng, spStandDist);
                    rt.standPunchBob = 1.9f;
                    heavyCircleFistEffect.at(victim.x, victim.y, atkAng, JOTARO_GOLD);
                    roarRingEffect.at(victim.x, victim.y, atkAng, JOTARO_GOLD);
                    Effect.shake(13.0f, 36f, victim);
                    duel.launchAngle = atkAng;
                    duel.launchSpeed = 48f;
                }
                duel.launchSpeed *= Mathf.pow(0.90f, Time.delta);
                moveUnitWallSafe(victim, duel.launchAngle, duel.launchSpeed * Time.delta);
                if(Mathf.chanceDelta(0.85f)){
                    downwashSmokeEffect.at(victim.x, victim.y, duel.launchAngle + 180f, Color.gray);
                }
            }else{
                victim.unapply(cutsceneLock);
                if(victim.type.killable(victim)){
                    victim.health = 0f;
                    victim.kill();
                    if(!victim.dead){
                        victim.damagePierce(victim.maxHealth * 100f);
                    }
                }
                Fx.massiveExplosion.at(victim.x, victim.y);
                rt.cutsceneActive = false;
                rt.cutsceneShowStand = false;
                rt.cutsceneGoldenAura = false;
                activeCutscenes.remove(i);
                continue;
            }

            if(!jotaroMovingThisTick){
                jotaroUnit.vel.setZero();
            }
        }
    }

    private static boolean isSolidAhead(Unit u, float angle, float dist){
        float nx = u.x + Angles.trnsx(angle, dist);
        float ny = u.y + Angles.trnsy(angle, dist);
        Tile t = Vars.world.tileWorld(nx, ny);
        return t == null || t.solid();
    }

    private static void spawnMenacingBehind(Unit jotaroUnit, float faceAng){
        float backAng = faceAng + 180f + Mathf.range(40f);
        float dist = Mathf.random(12f, 24f);
        Color tint = Mathf.chance(0.55f) ? JOTARO_PURPLE : JOTARO_GOLD;
        menacingEffect.at(jotaroUnit.x + Angles.trnsx(backAng, dist), jotaroUnit.y + Angles.trnsy(backAng, dist), 0f, tint);
    }

    private static void teleportBothRelative(Unit jotaroUnit, JotaroRuntime rt, Unit victim, float refAng, float spDist, boolean behindSide){
        float standOff = victim.hitSize * 0.5f + jotaroUnit.hitSize * 0.5f + 26f;
        float baseDir = behindSide ? refAng : (refAng + 180f);
        float[] offsets = {0f, 35f, -35f, 70f, -70f, 110f, -110f};
        for(float off : offsets){
            float dir = baseDir + off;
            float jx = victim.x + Angles.trnsx(dir, standOff);
            float jy = victim.y + Angles.trnsy(dir, standOff);
            Tile t = Vars.world.tileWorld(jx, jy);
            if(t != null && !t.solid()){
                teleportClockEffect.at(jotaroUnit.x, jotaroUnit.y, refAng, JOTARO_PURPLE);
                jotaroUnit.set(jx, jy);
                float newAtkAng = Angles.angle(jx, jy, victim.x, victim.y);
                jotaroUnit.rotation = newAtkAng;
                teleportClockEffect.at(jx, jy, newAtkAng, JOTARO_GOLD);
                positionStandInFront(rt, victim, newAtkAng, spDist);
                return;
            }
        }
    }

    private static void positionStandInFront(JotaroRuntime rt, Unit victim, float faceAng, float dist){
        rt.cutsceneStandX = victim.x - Angles.trnsx(faceAng, dist);
        rt.cutsceneStandY = victim.y - Angles.trnsy(faceAng, dist);
        rt.cutsceneStandRot = faceAng;
    }

    private static boolean runDynamicBarrageStep(CutsceneDuel duel, Unit jotaroUnit, JotaroRuntime rt, Unit victim, float atkAng, float interval, float pushPerTick, boolean heavy){
        boolean victimPushed = moveUnitWallSafe(victim, atkAng, pushPerTick * Time.delta);
        float targetDist = victim.hitSize * 0.5f + jotaroUnit.hitSize * 0.5f + 28f;
        float dist = jotaroUnit.dst(victim);
        boolean jotaroWalked = false;
        if((victimPushed || dist > targetDist + 6f) && dist > targetDist && !isSolidAhead(jotaroUnit, atkAng, 14f)){
            float advSpd = Math.max(pushPerTick * 1.25f, (dist - targetDist) * 0.22f);
            jotaroUnit.moveAt(Tmp.v1.trns(atkAng, advSpd));
            jotaroWalked = true;
        }
        positionStandInFront(rt, victim, atkAng, victim.hitSize * 0.5f + 16f);

        addBarrageShake(victim, heavy ? 2.4f : 1.5f, 8f);

        duel.barrageTick -= Time.delta;
        if(duel.barrageTick <= 0f){
            duel.barrageTick = interval;
            rt.standPunchBob = heavy ? 1.15f : 0.85f;
            Vec2 spPos = getStandWorldPos(jotaroUnit, rt, true);
            if(heavy){
                hardOraFistEffect.at(spPos.x, spPos.y, atkAng);
                oraWindStreakEffect.at(spPos.x, spPos.y, atkAng, JOTARO_GOLD);
                Fx.hitBulletColor.at(victim.x + Mathf.range(victim.hitSize * 0.35f), victim.y + Mathf.range(victim.hitSize * 0.35f), atkAng, JOTARO_GOLD);
                Effect.shake(2.2f, 5f, victim);
            }else{
                oraFistEffect.at(spPos.x, spPos.y, atkAng);
                oraWindStreakEffect.at(spPos.x, spPos.y, atkAng, STAND_CYAN);
                Fx.hitBulletColor.at(victim.x + Mathf.range(victim.hitSize * 0.35f), victim.y + Mathf.range(victim.hitSize * 0.35f), atkAng, JOTARO_PURPLE);
                Effect.shake(1.1f, 4f, victim);
            }
        }
        return jotaroWalked;
    }

    private static boolean moveUnitWallSafe(Unit u, float angle, float dist){
        if(dist <= 0.01f) return false;
        float nx = u.x + Angles.trnsx(angle, dist);
        float ny = u.y + Angles.trnsy(angle, dist);
        Tile t = Vars.world.tileWorld(nx, ny);
        if(t != null && !t.solid()){
            u.set(nx, ny);
            return true;
        }
        return false;
    }

    private static void drawCutsceneOverlays(){
        if(Vars.headless || activeCutscenes.size == 0) return;

        float oldZ = Draw.z();
        for(int i = 0; i < activeCutscenes.size; i++){
            CutsceneDuel duel = activeCutscenes.get(i);
            if(duel.jotaro == null || duel.victim == null || duel.rt == null) continue;

            if(duel.rt.cutsceneGoldenAura){
                Draw.z(Layer.groundUnit + 0.02f);
                Draw.blend(Blending.additive);
                float pulse = 1f + Mathf.absin(Time.time, 2.8f, 0.16f);
                float rot = Time.time * 3.4f;

                drawGoldenAuraBody(duel.jotaro.x, duel.jotaro.y, pulse, rot, 1.0f);
                if(duel.rt.cutsceneShowStand){
                    drawGoldenAuraBody(duel.rt.cutsceneStandX, duel.rt.cutsceneStandY, pulse, -rot * 1.15f, 0.94f);
                }
                Draw.blend();
            }else{
                Draw.z(Layer.groundUnit - 0.08f);
                float cx = (duel.jotaro.x + duel.victim.x) * 0.5f;
                float cy = (duel.jotaro.y + duel.victim.y) * 0.5f;
                Fill.light(cx, cy, 42, 160f, Tmp.c1.set(0.06f, 0.02f, 0.16f, 0.34f), Color.clear);
            }
        }
        Draw.color();
        Draw.z(oldZ);
    }

    private static void drawGoldenAuraBody(float x, float y, float pulse, float rot, float scl){
        Draw.color(JOTARO_GOLD, Color.orange, 0.22f);
        Draw.alpha(0.24f);
        Fill.circle(x, y, 22f * pulse * scl);

        Draw.color(JOTARO_GOLD);
        Draw.alpha(0.42f);
        Fill.circle(x, y, 15.5f * pulse * scl);

        Draw.color(Color.white, JOTARO_GOLD, 0.45f);
        Draw.alpha(0.55f);
        Lines.stroke(2.4f * scl);
        Lines.circle(x, y, 13.5f * pulse * scl);

        Lines.stroke(1.8f * scl);
        Lines.arc(x, y, 18.5f * pulse * scl, 0.32f, rot);
        Lines.arc(x, y, 18.5f * pulse * scl, 0.32f, rot + 180f);

        Draw.color(Color.white, JOTARO_GOLD, 0.25f);
        Draw.alpha(0.45f);
        for(int k = 0; k < 4; k++){
            float a = 90f + Mathf.sin(Time.time + k * 14f, 6f, 22f);
            float ox = Mathf.sin(Time.time + k * 21f, 5f, 7f * scl);
            Drawf.tri(x + ox, y, 5.2f * scl, (15f + Mathf.absin(Time.time + k * 9f, 3f, 7f)) * scl, a);
        }
    }

    private static float getZoneTimeFlow(TimeStopZone zone){
        float elapsed = Math.max(0f, TIME_STOP_DURATION - zone.timer);
        if(elapsed < TIME_STOP_INTRO_EXPAND){
            float f = Mathf.clamp(elapsed / TIME_STOP_INTRO_EXPAND);
            return Interp.pow2In.apply(1f - f);
        }
        if(zone.timer < TIME_STOP_RESUME_DURATION){
            float f = Mathf.clamp(1f - (zone.timer / TIME_STOP_RESUME_DURATION));
            return Interp.pow2In.apply(f);
        }
        return 0f;
    }

    private static float getZoneActiveRadius(TimeStopZone zone){
        float elapsed = Math.max(0f, TIME_STOP_DURATION - zone.timer);
        if(elapsed <= TIME_STOP_INTRO_EXPAND){
            return zone.radius * Interp.pow3Out.apply(elapsed / TIME_STOP_INTRO_EXPAND);
        }
        return zone.radius;
    }

    private static void enforceSingleJotaro(){
        if(Vars.net.client() || Vars.state.isPaused()) return;
        singleJotaroTimer += Time.delta;
        if(singleJotaroTimer < 15f) return;
        singleJotaroTimer = 0f;

        jotaroKeepers.clear();
        extraJotaros.clear();
        Groups.unit.each(u -> {
            if(u.type != jotaro || u.dead) return;
            int keeper = jotaroKeepers.get(u.team.id, -1);
            if(keeper == -1){
                jotaroKeepers.put(u.team.id, u.id);
            }else if(u.id < keeper){
                Unit old = Groups.unit.getByID(keeper);
                if(old != null) extraJotaros.add(old);
                jotaroKeepers.put(u.team.id, u.id);
            }else{
                extraJotaros.add(u);
            }
        });
        for(int i = 0; i < extraJotaros.size; i++){
            extraJotaros.get(i).remove();
        }
        extraJotaros.clear();
    }

    private static void updateTimeStopSounds(TimeStopZone zone){
        if(Vars.headless) return;
        float elapsed = TIME_STOP_DURATION - zone.timer;
        while(zone.soundStage < TS_SOUND_STARTS.length && elapsed >= TS_SOUND_STARTS[zone.soundStage]){
            Sound snd = zone.soundStage == 0 ? timeStopSound : zone.soundStage == 1 ? timeStopTickSound : timeStopResumeSound;
            playSound(snd, Core.camera.position.x, Core.camera.position.y, 1f, 0.92f);
            zone.soundStage++;
        }
    }

    private static float timeStopRadius(){
        if(!TIME_STOP_GLOBAL || Vars.world == null || Vars.world.width() <= 0) return TIME_STOP_RADIUS;
        float w = Vars.world.width(), h = Vars.world.height();
        return Mathf.sqrt(w * w + h * h) * Vars.tilesize;
    }

    private static void updateTimeStopWorld(){
        if(timeStopZones.size == 0){
            TimeStopWarpShader.clear();
            if(frozenUnits.size > 0){
                for(IntMap.Entry<FrozenUnit> entry : frozenUnits){
                    FrozenUnit fu = entry.value;
                    if(fu.unit != null && !fu.unit.dead){
                        fu.unit.unapply(timeStopFreeze);
                    }
                }
                frozenUnits.clear();
            }
            if(frozenBullets.size > 0){
                releaseAllFrozenBullets();
            }
            return;
        }
        if(Vars.state.isPaused()) return;

        TimeStopWarpShader.beginSync();

        for(int i = 0; i < timeStopZones.size; i++){
            timeStopZones.get(i).timer -= Time.delta;
        }

        boolean anyFrozenActive = false;
        boolean firstFreezeTick = false;

        unitFlowMap.clear();
        for(int i = 0; i < timeStopZones.size; i++){
            TimeStopZone zone = timeStopZones.get(i);
            if(zone.timer <= 0f) continue;
            updateTimeStopSounds(zone);

            float flow = getZoneTimeFlow(zone);
            float activeR = getZoneActiveRadius(zone);

            if(flow <= 0.35f){
                anyFrozenActive = true;
                if(!zone.audioSilencedOnce){
                    zone.audioSilencedOnce = true;
                    firstFreezeTick = true;
                }
            }

            if(!zone.damageReleased && zone.timer <= TIME_STOP_RESUME_DURATION * 0.72f){
                zone.damageReleased = true;
                releaseZoneQueuedDamage(zone);
            }

            for(Unit u : Groups.unit){
                if(u == null || u.dead || !u.isAdded()) continue;
                JotaroRuntime urt = u.type == jotaro ? runtimes.get(u.id) : null;
                if(urt != null && urt.cutsceneActive) continue;
                if(isExemptFromZone(u, zone)) continue;
                if(u.within(zone.x, zone.y, Math.max(24f, activeR) + u.hitSize * 0.5f)){
                    float prev = unitFlowMap.get(u.id, 1f);
                    if(flow < prev){
                        unitFlowMap.put(u.id, flow);
                    }
                }
            }
        }

        if(anyFrozenActive){
            silenceWorldAudio(firstFreezeTick);
        }

        deadUnitKeys.clear();
        for(IntMap.Entry<FrozenUnit> entry : frozenUnits){
            FrozenUnit fu = entry.value;
            if(fu.unit == null || fu.unit.dead || !fu.unit.isAdded() || !unitFlowMap.containsKey(entry.key)){
                if(fu.unit != null && !fu.unit.dead){
                    fu.unit.unapply(timeStopFreeze);
                }
                deadUnitKeys.add(entry.key);
            }
        }
        for(int i = 0; i < deadUnitKeys.size; i++){
            frozenUnits.remove(deadUnitKeys.get(i));
        }

        IntFloatMap.Entries uEntries = unitFlowMap.entries();
        while(uEntries.hasNext()){
            IntFloatMap.Entry entry = uEntries.next();
            Unit u = Groups.unit.getByID(entry.key);
            if(u == null || u.dead) continue;
            float flow = entry.value;

            FrozenUnit fu = frozenUnits.get(u.id);
            if(fu == null){
                fu = new FrozenUnit();
                fu.unit = u;
                fu.lastX = u.x;
                fu.lastY = u.y;
                fu.lastRot = u.rotation;
                fu.lockedHealth = u.health;
                frozenUnits.put(u.id, fu);
            }

            if(flow <= 0.35f){
                TimeStopZone lockZone = findFrozenZoneForUnit(u);
                if(lockZone != null){
                    if(u.health < fu.lockedHealth){
                        float lost = fu.lockedHealth - u.health;
                        lockZone.queuedDamage.put(u.id, lockZone.queuedDamage.get(u.id, 0f) + lost);
                        u.health = fu.lockedHealth;
                        u.dead = false;
                    }else if(u.health > fu.lockedHealth){
                        fu.lockedHealth = u.health;
                    }
                }else{
                    fu.lockedHealth = u.health;
                }
            }else{
                fu.lockedHealth = u.health;
            }

            float dx = u.x - fu.lastX;
            float dy = u.y - fu.lastY;
            if(dx * dx + dy * dy > 34f * 34f){
                fu.lastX = u.x;
                fu.lastY = u.y;
                fu.lastRot = u.rotation;
            }else if(flow <= 0.01f){
                u.set(fu.lastX, fu.lastY);
                u.rotation = fu.lastRot;
                u.vel.setZero();
            }else{
                float nx = fu.lastX + dx * flow;
                float ny = fu.lastY + dy * flow;
                Tile t = Vars.world.tileWorld(nx, ny);
                if(u.isFlying() || (t != null && !t.solid())){
                    u.set(nx, ny);
                }
                float dRot = Mathf.mod(u.rotation - fu.lastRot + 540f, 360f) - 180f;
                u.rotation = fu.lastRot + dRot * flow;
                if(u.vel.len2() > 0.0001f){
                    float maxSpd = Math.max(0.02f, u.type.speed * flow * 1.35f);
                    if(u.vel.len() > maxSpd){
                        u.vel.setLength(maxSpd);
                    }
                }
                fu.lastX = u.x;
                fu.lastY = u.y;
                fu.lastRot = u.rotation;
            }

            if(u.mounts != null){
                if(fu.savedReloads == null || fu.savedReloads.length != u.mounts.length){
                    fu.savedReloads = new float[u.mounts.length];
                    for(int m = 0; m < u.mounts.length; m++){
                        fu.savedReloads[m] = u.mounts[m].reload;
                    }
                }
                for(int m = 0; m < u.mounts.length; m++){
                    WeaponMount wm = u.mounts[m];
                    if(flow <= 0.25f){
                        wm.shoot = false;
                        wm.reload = fu.savedReloads[m];
                    }else{
                        float dr = fu.savedReloads[m] - wm.reload;
                        if(dr > 0f){
                            wm.reload = fu.savedReloads[m] - dr * flow;
                        }
                        fu.savedReloads[m] = wm.reload;
                    }
                }
            }

            if(flow <= 0.05f){
                u.apply(timeStopFreeze, 8f);
            }else if(u.hasEffect(timeStopFreeze)){
                u.unapply(timeStopFreeze);
            }
        }

        seenBulletIds.clear();
        for(Bullet b : Groups.bullet){
            if(b == null || !b.isAdded()) continue;
            if(b.type instanceof ContinuousBulletType || b.type instanceof LaserBulletType || b.type instanceof PointLaserBulletType) continue;

            float bestFlow = 1f;
            boolean insideAny = false;
            for(int i = 0; i < timeStopZones.size; i++){
                TimeStopZone zone = timeStopZones.get(i);
                if(zone.timer <= 0f) continue;
                float activeR = getZoneActiveRadius(zone);
                if(b.within(zone.x, zone.y, Math.max(24f, activeR))){
                    insideAny = true;
                    bestFlow = Math.min(bestFlow, getZoneTimeFlow(zone));
                }
            }
            if(!insideAny) continue;

            seenBulletIds.add(b.id);
            FrozenBullet fb = frozenBullets.get(b.id);
            if(fb == null){
                fb = new FrozenBullet();
                fb.bullet = b;
                fb.savedVel.set(b.vel);
                fb.lastX = b.x;
                fb.lastY = b.y;
                fb.lastTime = b.time;
                frozenBullets.put(b.id, fb);
            }

            if(bestFlow <= 0.01f){
                b.set(fb.lastX, fb.lastY);
                b.vel.setZero();
                b.time = fb.lastTime;
            }else{
                float dx = b.x - fb.lastX;
                float dy = b.y - fb.lastY;
                b.set(fb.lastX + dx * bestFlow, fb.lastY + dy * bestFlow);
                float dt = Math.max(0f, b.time - fb.lastTime);
                b.time = fb.lastTime + dt * bestFlow;
                b.vel.set(fb.savedVel).scl(bestFlow);
                fb.lastX = b.x;
                fb.lastY = b.y;
                fb.lastTime = b.time;
            }
        }

        releasedBullets.clear();
        for(IntMap.Entry<FrozenBullet> entry : frozenBullets){
            FrozenBullet fb = entry.value;
            if(fb.bullet == null || !fb.bullet.isAdded()){
                releasedBullets.add(entry.key);
            }else if(!seenBulletIds.contains(entry.key)){
                fb.bullet.vel.set(fb.savedVel);
                releasedBullets.add(entry.key);
            }
        }
        for(int i = 0; i < releasedBullets.size; i++){
            frozenBullets.remove(releasedBullets.get(i));
        }

        for(int i = timeStopZones.size - 1; i >= 0; i--){
            TimeStopZone zone = timeStopZones.get(i);
            if(zone.timer <= 0f){
                if(!zone.damageReleased){
                    zone.damageReleased = true;
                    releaseZoneQueuedDamage(zone);
                }
                timeStopZones.remove(i);
            }else{
                TimeStopWarpShader.addZone(zone.x, zone.y, zone.radius, zone.timer, TIME_STOP_DURATION, TIME_STOP_INTRO_EXPAND, TIME_STOP_INTRO_SHRINK);
            }
        }

        if(timeStopZones.size == 0){
            TimeStopWarpShader.clear();
            for(IntMap.Entry<FrozenUnit> entry : frozenUnits){
                FrozenUnit fu = entry.value;
                if(fu.unit != null && !fu.unit.dead){
                    fu.unit.unapply(timeStopFreeze);
                }
            }
            frozenUnits.clear();
            releaseAllFrozenBullets();
        }
    }

    private static void releaseZoneQueuedDamage(TimeStopZone zone){
        IntFloatMap.Entries entries = zone.queuedDamage.entries();
        while(entries.hasNext()){
            IntFloatMap.Entry entry = entries.next();
            Unit tgt = Groups.unit.getByID(entry.key);
            if(tgt != null && !tgt.dead){
                tgt.unapply(timeStopFreeze);
                tgt.damagePierce(entry.value);
                float ix = zone.queuedImpulseX.get(entry.key, 0f);
                float iy = zone.queuedImpulseY.get(entry.key, 0f);
                float pushAng = Angles.angle(zone.x, zone.y, tgt.x, tgt.y);
                if(ix * ix + iy * iy > 0.01f){
                    tgt.impulse(ix, iy);
                    pushAng = Angles.angle(0f, 0f, ix, iy);
                }else{
                    tgt.impulse(Angles.trnsx(pushAng, 160f), Angles.trnsy(pushAng, 160f));
                }
                heavyCircleFistEffect.at(tgt.x, tgt.y, pushAng, JOTARO_GOLD);
            }
        }
        zone.queuedDamage.clear();
        zone.queuedImpulseX.clear();
        zone.queuedImpulseY.clear();

        ObjectFloatMap.Entries<Building> bEntries = zone.queuedBuildings.entries();
        while(bEntries.hasNext()){
            ObjectFloatMap.Entry<Building> entry = bEntries.next();
            Building b = entry.key;
            if(b != null && b.isAdded() && !b.dead){
                b.damage(zone.team, entry.value);
                float ang = Angles.angle(zone.x, zone.y, b.x, b.y);
                heavyCircleFistEffect.at(b.x, b.y, ang, JOTARO_GOLD);
            }
        }
        zone.queuedBuildings.clear();
    }

    private static void releaseAllFrozenBullets(){
        for(IntMap.Entry<FrozenBullet> entry : frozenBullets){
            FrozenBullet fb = entry.value;
            if(fb.bullet != null && fb.bullet.isAdded()){
                fb.bullet.vel.set(fb.savedVel);
            }
        }
        frozenBullets.clear();
    }

    private static void drawTimeStopDomes(){
        if(Vars.headless || timeStopZones.size == 0) return;

        float oldZ = Draw.z();
        Draw.z(Layer.effect - 0.1f);
        for(int i = 0; i < timeStopZones.size; i++){
            TimeStopZone zone = timeStopZones.get(i);
            float elapsed = TIME_STOP_DURATION - zone.timer;
            float tailFade = zone.timer < TIME_STOP_RESUME_DURATION
                ? Interp.pow2Out.apply(Mathf.clamp(zone.timer / TIME_STOP_RESUME_DURATION))
                : 1f;

            float fieldScale = elapsed <= TIME_STOP_INTRO_EXPAND
                ? Interp.pow3Out.apply(elapsed / TIME_STOP_INTRO_EXPAND)
                : 1f;
            float fieldR = zone.radius * fieldScale;
            if(fieldR > 1f && tailFade > 0.005f){
                Draw.color(0.08f, 0.03f, 0.20f, 0.20f * tailFade);
                if(fieldR > DOME_MAX_DRAW_R){
                    Fill.rect(Core.camera.position.x, Core.camera.position.y, Core.camera.width, Core.camera.height);
                }else{
                    Fill.circle(zone.x, zone.y, fieldR);
                    Draw.color(JOTARO_PURPLE, JOTARO_GOLD, 0.35f);
                    Draw.alpha(0.55f * tailFade);
                    Lines.stroke(2.2f * tailFade + 0.4f);
                    Lines.circle(zone.x, zone.y, fieldR);
                }
            }

            if(elapsed <= TIME_STOP_INTRO_SHRINK){
                float waveScale = elapsed <= TIME_STOP_INTRO_EXPAND
                    ? Interp.pow3Out.apply(elapsed / TIME_STOP_INTRO_EXPAND)
                    : Interp.pow4In.apply(Math.max(0f, 1f - (elapsed - TIME_STOP_INTRO_EXPAND) / (TIME_STOP_INTRO_SHRINK - TIME_STOP_INTRO_EXPAND)));

                float r = zone.radius * waveScale;
                if(r > 1f && r < DOME_MAX_DRAW_R){
                    Draw.blend(Blending.additive);
                    Draw.color(STAND_CYAN);
                    Draw.alpha(0.56f);
                    Lines.stroke(4.2f);
                    Lines.circle(zone.x, zone.y, r);

                    Draw.color(JJBA_MAGENTA);
                    Draw.alpha(0.48f);
                    Lines.stroke(2.8f);
                    Lines.circle(zone.x, zone.y, r * 0.96f);

                    Draw.color(JOTARO_GOLD);
                    Draw.alpha(0.42f);
                    Lines.stroke(2.1f);
                    Lines.circle(zone.x, zone.y, r * 0.88f);
                    Draw.blend();
                }
            }else if(zone.timer < TIME_STOP_RESUME_DURATION && tailFade > 0.01f){
                float retractFrac = 1f - (zone.timer / TIME_STOP_RESUME_DURATION);
                float retractR = zone.radius * (1f - Interp.pow2In.apply(retractFrac));
                if(retractR > 2f && retractR < DOME_MAX_DRAW_R){
                    Draw.blend(Blending.additive);
                    Draw.color(STAND_CYAN, JOTARO_GOLD, retractFrac);
                    Draw.alpha(0.46f * tailFade);
                    Lines.stroke(3.2f * tailFade + 0.5f);
                    Lines.circle(zone.x, zone.y, retractR);
                    Draw.blend();
                }
            }
        }
        Draw.color();
        Draw.z(oldZ);
    }

    private static void resolveModSounds(){
        if(soundsLoaded || Vars.headless) return;
        soundsLoaded = true;

        try{
            for(java.lang.reflect.Field f : Sounds.class.getFields()){
                if(f.getType() == Sound.class){
                    Sound s = (Sound)f.get(null);
                    if(s != null && s != Sounds.none){
                        vanillaSounds.add(s);
                    }
                }
            }
        }catch(Throwable ignored){}

        punchSound = loadSoundOgg("punch", true);
        heavyPunchSound = loadSoundOgg("heavy-punch", true);
        oraRushSound = loadSoundOgg("ora-rush", true);
        oraRush2Sound = loadSoundOgg("ora-rush-2", false);
        oraFinisherSound = loadSoundOgg("ora-finisher", false);
        standAppearSound = loadSoundOgg("stand-appear", false);
        standVanishSound = loadSoundOgg("stand-vanish", true);
        dashSound = loadSoundOgg("dash", true);
        yareYareSound = loadSoundOgg("yare-yare", true);

        standSummonSound = loadSoundOgg("stand-summon", false);
        teleportSound = loadSoundOgg("teleport", false);
        timeStopSound = loadSoundOgg("time-stop", false);
        timeStopTickSound = loadSoundOgg("time-ticking", true);
        timeStopResumeSound = loadSoundOgg("time-resume", true);
        inhaleSound = loadSoundOgg("inhale", false);
        ultimateSound = loadSoundOgg("ultimate", false);
    }

    private static Sound loadSoundOgg(String baseName, boolean warnIfMissing){
        try{
            String[] assetKeys = {baseName + ".ogg", "sounds/" + baseName + ".ogg"};
            for(String key : assetKeys){
                Sound existing = Core.assets.getOrNull(key, Sound.class);
                if(existing != null){
                    Log.info("[AbilityAdditions] Sound cached: @", key);
                    return existing;
                }
            }

            Fi targetFi = null;
            if(Vars.tree.get("sounds/" + baseName + ".ogg").exists()){
                targetFi = Vars.tree.get("sounds/" + baseName + ".ogg");
            }else{
                Mods.LoadedMod mod = Vars.mods.locateMod("ability-additions");
                if(mod != null && mod.root != null){
                    String[] rels = {"sounds/" + baseName + ".ogg", "assets/sounds/" + baseName + ".ogg"};
                    for(String rel : rels){
                        Fi fi = mod.root.child(rel);
                        if(fi.exists()){
                            targetFi = fi;
                            break;
                        }
                    }
                }
            }

            if(targetFi != null && targetFi.exists()){
                Sound s = new Sound(targetFi);
                Log.info("[AbilityAdditions] Sound decoded OK: @", targetFi.path());
                return s;
            }

            if(warnIfMissing){
                Log.warn("[AbilityAdditions] Missing .ogg sound: @", baseName);
            }
            return Sounds.none;
        }catch(Throwable t){
            Log.err("[AbilityAdditions] Sound DECODE FAILED for " + baseName + ".ogg", t);
            return Sounds.none;
        }
    }

    private static void playSound(Sound sound, float x, float y, float pitch, float volume){
        if(Vars.headless || sound == null || sound == Sounds.none) return;
        sound.at(x, y, pitch, Math.min(0.95f, volume));
    }

    private static JotaroRuntime getRuntime(Unit unit){
        JotaroRuntime rt = runtimes.get(unit.id);
        if(rt == null){
            rt = new JotaroRuntime();
            runtimes.put(unit.id, rt);
        }
        return rt;
    }

    private static void drawCircleFist(float x, float y, float angle, float radius, Color outerCol, float alpha){
        Draw.blend(Blending.additive);
        Draw.color(outerCol, Color.white, 0.35f);
        Draw.alpha(alpha * 0.48f);
        Drawf.tri(x - Angles.trnsx(angle, radius * 0.6f), y - Angles.trnsy(angle, radius * 0.6f), radius * 1.75f, radius * 4.8f, angle + 180f);
        Draw.blend();

        Draw.color(outerCol);
        Draw.alpha(alpha * 0.94f);
        Fill.circle(x, y, radius);

        for(int k = -1; k <= 1; k++){
            float kx = x + Angles.trnsx(angle, radius * 0.74f) + Angles.trnsx(angle + 90f, k * radius * 0.48f);
            float ky = y + Angles.trnsy(angle, radius * 0.74f) + Angles.trnsy(angle + 90f, k * radius * 0.48f);
            Fill.circle(kx, ky, radius * 0.44f);
        }

        Draw.color(Color.white);
        Draw.alpha(alpha * 0.90f);
        Fill.circle(x + Angles.trnsx(angle, radius * 0.28f), y + Angles.trnsy(angle, radius * 0.28f), radius * 0.50f);
    }

    private static void loadEffectsAndStatuses(){
        punchSlow = new StatusEffect("jotaro-punch-slow"){{
            disarm = false;
            speedMultiplier = 0.40f;
            reloadMultiplier = 0.75f;
            show = false;
        }};

        oraStun = new StatusEffect("jotaro-ora-stun"){{
            disarm = true;
            speedMultiplier = 0.05f;
            reloadMultiplier = 0.05f;
            show = false;
        }};

        entranceStun = new StatusEffect("jotaro-entrance-stun"){{
            disarm = true;
            speedMultiplier = 0f;
            reloadMultiplier = 0f;
            color = STAND_CYAN;
            show = true;
        }};

        heavyStun = new StatusEffect("jotaro-heavy-stun"){{
            disarm = true;
            speedMultiplier = 0.12f;
            reloadMultiplier = 0.15f;
            show = false;
        }};

        standHeavyStun = new StatusEffect("jotaro-stand-heavy-stun"){{
            disarm = true;
            speedMultiplier = 0.05f;
            reloadMultiplier = 0.08f;
            show = false;
        }};

        sprintBuff = new StatusEffect("jotaro-sprint"){{
            speedMultiplier = 1.65f;
            show = false;
        }};

        resolveBuff = new StatusEffect("jotaro-resolve"){{
            healthMultiplier = 1.65f;
            reloadMultiplier = 1.50f;
            speedMultiplier = 1.25f;
            damageMultiplier = 1.40f;
            color = JOTARO_GOLD;
            show = true;
        }};

        timeStopFreeze = new StatusEffect("jotaro-timestop-freeze"){{
            disarm = true;
            speedMultiplier = 0f;
            reloadMultiplier = 0f;
            dragMultiplier = 10f;
            color = JOTARO_PURPLE;
            show = true;
        }};

        cutsceneLock = new StatusEffect("jotaro-cutscene-lock"){{
            disarm = true;
            speedMultiplier = 0f;
            reloadMultiplier = 0f;
            dragMultiplier = 99f;
            color = JOTARO_GOLD;
            show = false;
        }};

        circleFistEffect = new Effect(16f, e -> {
            float dist = 6f + Interp.pow2Out.apply(e.fin()) * 18f;
            float fx = e.x + Angles.trnsx(e.rotation, dist);
            float fy = e.y + Angles.trnsy(e.rotation, dist);
            drawCircleFist(fx, fy, e.rotation, 3.8f * (1f - e.fin() * 0.35f), e.color, e.fout());
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.white, 0.45f);
            Lines.stroke(2.4f * e.fout());
            Lines.arc(e.x, e.y, 11f + e.fin() * 14f, 0.34f, e.rotation - 60f);
            Lines.stroke(1.4f * e.fout());
            Lines.lineAngle(fx, fy, e.rotation, 10f * e.fout());
            Draw.blend();
        });

        heavyCircleFistEffect = new Effect(26f, e -> {
            float dist = 8f + Interp.pow2Out.apply(e.fin()) * 22f;
            float fx = e.x + Angles.trnsx(e.rotation, dist);
            float fy = e.y + Angles.trnsy(e.rotation, dist);
            drawCircleFist(fx, fy, e.rotation, 6.6f * (1f - e.fin() * 0.25f), e.color, e.fout());
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.white, 0.4f);
            Lines.stroke(3.6f * e.fout());
            Lines.circle(fx, fy, 6f + e.fin() * 22f);
            Draw.color(Color.white);
            Draw.alpha(0.75f * e.fout());
            Lines.stroke(1.8f * e.fout());
            Lines.circle(fx, fy, 3f + e.fin() * 14f);
            for(int i = 0; i < 4; i++){
                float a = e.rotation + i * 90f + 45f;
                Drawf.tri(fx + Angles.trnsx(a, 5f + e.fin() * 14f), fy + Angles.trnsy(a, 5f + e.fin() * 14f), 2.8f * e.fout(), 12f * e.fout(), a);
            }
            Draw.blend();
        });

        dashAfterimageEffect = new Effect(20f, e -> {
            Draw.blend(Blending.additive);
            Draw.color(JOTARO_PURPLE, STAND_CYAN, 0.35f);
            Draw.alpha(0.65f * e.fout());
            Lines.stroke(2.4f * e.fout());
            Lines.circle(e.x, e.y, 5f + e.fin() * 10f);
            Drawf.tri(e.x, e.y, 7f * e.fout(), 16f, e.rotation);
            Drawf.tri(e.x, e.y, 4f * e.fout(), 10f, e.rotation + 180f);
            Draw.blend();
        }).layer(Layer.groundUnit - 0.1f);

        sprintDustEffect = new Effect(18f, e -> {
            float drift = e.fin() * 5f;
            Draw.color(Color.lightGray);
            Draw.alpha(0.42f * e.fout());
            Fill.circle(e.x - Angles.trnsx(e.rotation, drift), e.y - Angles.trnsy(e.rotation, drift), 2.1f * e.fout() + 0.6f);
            Fill.circle(e.x + Mathf.range(2.5f), e.y + Mathf.range(2.5f), 1.4f * e.fout() + 0.4f);
        }).layer(Layer.debris);

        oraFistEffect = new Effect(14f, e -> {
            float off = Mathf.range(10f);
            float spread = Mathf.range(15f);
            float ang = e.rotation + spread;
            float fx = e.x + Angles.trnsx(e.rotation + 90f, off) + Angles.trnsx(ang, 6f + e.fin() * 22f);
            float fy = e.y + Angles.trnsy(e.rotation + 90f, off) + Angles.trnsy(ang, 6f + e.fin() * 22f);
            Color col = Mathf.chance(0.5f) ? JOTARO_PURPLE : STAND_CYAN;
            drawCircleFist(fx, fy, ang, 3.5f * (1f - e.fin() * 0.3f), col, e.fout());
        });

        hardOraFistEffect = new Effect(15f, e -> {
            float off = Mathf.range(12f);
            float spread = Mathf.range(18f);
            float ang = e.rotation + spread;
            float fx = e.x + Angles.trnsx(e.rotation + 90f, off) + Angles.trnsx(ang, 7f + e.fin() * 26f);
            float fy = e.y + Angles.trnsy(e.rotation + 90f, off) + Angles.trnsy(ang, 7f + e.fin() * 26f);
            Color col = Mathf.chance(0.6f) ? JOTARO_GOLD : JJBA_MAGENTA;
            drawCircleFist(fx, fy, ang, 4.6f * (1f - e.fin() * 0.28f), col, e.fout());
        });

        oraWindStreakEffect = new Effect(16f, e -> {
            float off = Mathf.range(16f);
            float ang = e.rotation + Mathf.range(10f);
            float dist = 4f + Interp.pow2Out.apply(e.fin()) * 36f;
            float wx = e.x + Angles.trnsx(e.rotation + 90f, off) + Angles.trnsx(ang, dist);
            float wy = e.y + Angles.trnsy(e.rotation + 90f, off) + Angles.trnsy(ang, dist);
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.white, 0.5f);
            Draw.alpha(0.72f * e.fout());
            Drawf.tri(wx, wy, 2.5f * e.fout(), 18f, ang);
            Lines.stroke(1.1f * e.fout());
            Lines.lineAngle(wx, wy, ang, 10f);
            Draw.blend();
        });

        clashImpactEffect = new Effect(16f, e -> {
            Draw.blend(Blending.additive);
            Draw.color(STAND_CYAN, JOTARO_GOLD, 0.45f);
            Draw.alpha(0.85f * e.fout());
            Lines.stroke(3.2f * e.fout());
            Lines.circle(e.x, e.y, 5f + e.fin() * 26f);
            Draw.color(JOTARO_PURPLE, Color.white, 0.4f);
            Lines.stroke(2.0f * e.fout());
            Lines.circle(e.x, e.y, 2f + e.fin() * 16f);
            for(int i = 0; i < 6; i++){
                float a = e.rotation + i * 60f + Mathf.range(12f);
                float d = 4f + e.fin() * 20f;
                Drawf.tri(e.x + Angles.trnsx(a, d), e.y + Angles.trnsy(a, d), 2.4f * e.fout(), 11f * e.fout(), a);
            }
            Draw.blend();
        }).layer(Layer.effect);

        downwashSmokeEffect = new Effect(64f, e -> {
            float dist = Interp.pow2Out.apply(e.fin()) * 62f;
            float px = e.x + Angles.trnsx(e.rotation, dist);
            float py = e.y + Angles.trnsy(e.rotation, dist);
            float rad = Mathf.lerp(2.8f, 13f, Interp.pow2Out.apply(e.fin()));
            Draw.color(e.color, Color.lightGray, 0.35f);
            Draw.alpha(0.45f * e.fout() * Mathf.clamp(e.fin() * 4f));
            Fill.circle(px, py, rad);
        }).layer(Layer.debris);

        downwashStreakEffect = new Effect(46f, e -> {
            float dist = 10f + Interp.pow2Out.apply(e.fin()) * 76f;
            float px = e.x + Angles.trnsx(e.rotation, dist);
            float py = e.y + Angles.trnsy(e.rotation, dist);
            Draw.color(e.color, Color.white, 0.35f);
            Draw.alpha(0.50f * e.fout());
            Drawf.tri(px, py, 2.8f * e.fout(), 15f * (0.5f + e.fin() * 0.6f), e.rotation);
        }).layer(Layer.debris + 0.02f);

        roarRingEffect = new Effect(58f, e -> {
            float r = Mathf.lerp(14f, 142f, Interp.pow2Out.apply(e.fin()));
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.white, 0.25f);
            Draw.alpha(0.82f * e.fout());
            Lines.stroke(4.2f * e.fout() + 0.6f);
            Lines.circle(e.x, e.y, r);
            Draw.color(Color.white, STAND_CYAN, 0.4f);
            Draw.alpha(0.55f * e.fout());
            Lines.stroke(1.8f * e.fout());
            Lines.circle(e.x, e.y, r * 0.86f);
            Draw.blend();
        }).layer(Layer.groundUnit - 0.04f);

        bulletDeflectEffect = new Effect(18f, e -> {
            Draw.blend(Blending.additive);
            Draw.color(JOTARO_GOLD, STAND_CYAN, 0.5f);
            Lines.stroke(2.8f * e.fout());
            Lines.arc(e.x, e.y, 7f + e.fin() * 12f, 0.48f, e.rotation - 86f);
            Draw.color(Color.white);
            Fill.circle(e.x, e.y, 2.6f * e.fout());
            for(int i = -1; i <= 1; i++){
                float a = e.rotation + i * 28f;
                Drawf.tri(e.x + Angles.trnsx(a, e.fin() * 10f), e.y + Angles.trnsy(a, e.fin() * 10f), 1.8f * e.fout(), 7f * e.fout(), a);
            }
            Draw.blend();
        });

        teleportClockEffect = new Effect(28f, e -> {
            float r = 16f + e.fin() * 10f;
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.white, 0.35f);
            Draw.alpha(0.90f * e.fout());
            Lines.stroke(2.4f * e.fout());
            Lines.circle(e.x, e.y, r);
            Lines.stroke(1.2f * e.fout());
            Lines.circle(e.x, e.y, r * 0.72f);
            for(int i = 0; i < 12; i++){
                float a = i * 30f;
                Lines.lineAngle(e.x + Angles.trnsx(a, r * 0.74f), e.y + Angles.trnsy(a, r * 0.74f), a, r * 0.24f);
            }
            Lines.stroke(2.2f * e.fout());
            Lines.lineAngle(e.x, e.y, 90f - e.fin() * 150f, r * 0.70f);
            Lines.lineAngle(e.x, e.y, 90f - e.fin() * 32f, r * 0.46f);
            Fill.circle(e.x, e.y, 2.2f * e.fout());
            Draw.blend();
        }).layer(Layer.effect);

        inhaleWindStreakEffect = new Effect(20f, e -> {
            float startDist = 115f + Mathf.range(25f);
            float dist = Mathf.lerp(startDist, 7f, Interp.pow2In.apply(e.fin()));
            float px = e.x + Angles.trnsx(e.rotation, dist);
            float py = e.y + Angles.trnsy(e.rotation, dist);
            Draw.blend(Blending.additive);
            Draw.color(STAND_CYAN, Color.white, 0.5f);
            Draw.alpha(0.75f * e.fin() * e.fout() * 2.5f);
            Drawf.tri(px, py, 3.0f * e.fout(), 16f, e.rotation + 180f);
            Draw.blend();
        }).layer(Layer.flyingUnit + 0.1f);

        swallowPopEffect = new Effect(16f, e -> {
            Draw.blend(Blending.additive);
            Draw.color(JOTARO_PURPLE, STAND_CYAN, 0.5f);
            Lines.stroke(2.5f * e.fout());
            Lines.circle(e.x, e.y, 13f * e.fout());
            Draw.color(Color.white);
            Fill.circle(e.x, e.y, 3.2f * e.fout());
            Draw.blend();
        });

        menacingEffect = new Effect(76f, e -> {
            float rise = e.fin() * 22f;
            float sway = Mathf.sin(e.time, 8f, 2.8f);
            float alpha = Mathf.clamp(e.fin() * 4f) * e.fout();
            Draw.color(e.color);
            Draw.alpha(alpha * 0.92f);
            if(menacingRegion != null && menacingRegion.found()){
                float s = (0.78f + 0.28f * e.fin());
                float w = menacingRegion.width * menacingRegion.scl() * s;
                float h = menacingRegion.height * menacingRegion.scl() * s;
                Draw.rect(menacingRegion, e.x + sway, e.y + rise, w, h, -12f + sway * 2f);
            }else{
                Lines.stroke(2.2f * alpha);
                Lines.poly(e.x + sway, e.y + rise, 4, 5.5f, 45f);
            }
            Draw.color();
        }).layer(Layer.flyingUnit + 0.3f);

        goldenAuraArcEffect = new Effect(24f, e -> {
            float rise = e.fin() * 18f;
            float rad = 12f + e.fin() * 9f;
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.white, 0.4f);
            Draw.alpha(0.75f * e.fout());
            Lines.stroke(2.4f * e.fout());
            Lines.arc(e.x, e.y + rise, rad, 0.32f, e.rotation);
            Draw.blend();
        }).layer(Layer.groundUnit + 0.04f);

        goldenAuraSparkEffect = new Effect(28f, e -> {
            float dist = e.fin() * 28f;
            float sway = Mathf.sin(e.time, 4f, 3.2f);
            float px = e.x + Angles.trnsx(e.rotation, dist) + sway;
            float py = e.y + Angles.trnsy(e.rotation, dist);
            Draw.blend(Blending.additive);
            Draw.color(Color.white, e.color, 0.45f);
            Draw.alpha(0.88f * e.fout());
            Fill.circle(px, py, 2.0f * e.fout() + 0.4f);
            Drawf.tri(px, py, 1.8f * e.fout(), 8f * e.fout(), e.rotation);
            Draw.blend();
        }).layer(Layer.groundUnit + 0.05f);

        goldenAuraFlameEffect = new Effect(22f, e -> {
            float rise = e.fin() * 20f;
            float px = e.x + Mathf.sin(e.time, 3f, 2f);
            float py = e.y + rise;
            Draw.blend(Blending.additive);
            Draw.color(e.color, Color.orange, 0.25f);
            Draw.alpha(0.70f * e.fout());
            Drawf.tri(px, py, 5.5f * e.fout(), 18f * (0.6f + 0.4f * e.fin()), e.rotation);
            Draw.color(Color.white, e.color, 0.4f);
            Draw.alpha(0.75f * e.fout());
            Drawf.tri(px, py, 2.8f * e.fout(), 11f * e.fout(), e.rotation);
            Draw.blend();
        }).layer(Layer.groundUnit + 0.03f);
    }

    public static class LungeOrTeleportAbility extends Ability{
        @Override
        public String localized(){
            return "Lunge / Time-Skip Teleport";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Sprints toward far enemies and lunges across gaps (6s CD). With Star Platinum awakened, lunges become instant Time-Skip Teleports with clock flashes.[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            if(!(unit.controller() instanceof JotaroCommandAI ai)) return;
            bars.add(new Bar(
                () -> (ai.standAwakened ? "Time-Skip: " : "Lunge: ") + (ai.lungeCooldown <= 0f ? "Ready" : Strings.fixed(ai.lungeCooldown / 60f, 1) + "s"),
                () -> ai.lungeCooldown <= 0f ? (ai.standAwakened ? STAND_CYAN : JOTARO_GOLD) : Color.gray,
                () -> 1f - Mathf.clamp(ai.lungeCooldown / ai.lungeCooldownDuration)
            )).row();
        }

        @Override
        public void update(Unit unit){
            if(!(unit.controller() instanceof JotaroCommandAI ai)) return;

            if(ai.dashTimer > 0f && Mathf.chanceDelta(0.75f)){
                dashAfterimageEffect.at(unit.x - Angles.trnsx(ai.dashAngle, 5f), unit.y - Angles.trnsy(ai.dashAngle, 5f), ai.dashAngle);
            }

            if(ai.sprinting){
                unit.apply(sprintBuff, 10f);
                if(Mathf.chanceDelta(0.35f)){
                    float bx = unit.x - Angles.trnsx(unit.rotation, 6f) + Mathf.range(2.5f);
                    float by = unit.y - Angles.trnsy(unit.rotation, 6f) + Mathf.range(2.5f);
                    sprintDustEffect.at(bx, by, unit.rotation);
                }
            }else if(unit.hasEffect(sprintBuff)){
                unit.unapply(sprintBuff);
            }
        }
    }

    public static class CombatFlankDodgeAbility extends Ability{
        @Override
        public String localized(){
            return "Combat Flank Dodge & Weave";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Weaves around bullets while advancing and dashes behind nearby combat enemies (3s CD), scaling dash speed & curve with target size.[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            if(!(unit.controller() instanceof JotaroCommandAI ai)) return;
            bars.add(new Bar(
                () -> ai.dodgeCooldown <= 0f ? "Flank Dodge Ready" : "Flank Dodge: " + Strings.fixed(ai.dodgeCooldown / 60f, 1) + "s",
                () -> ai.dodgeCooldown <= 0f ? JOTARO_PURPLE : Color.gray,
                () -> 1f - Mathf.clamp(ai.dodgeCooldown / ai.dodgeCooldownDuration)
            )).row();
        }
    }

    public static class VacuumInhaleAbility extends Ability{
        @Override
        public String localized(){
            return "Star Platinum: Vacuum Inhale";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Kills close ground enemies first, then inhales flyers & incoming bullets in a 30-tile wide cone for 15.6s (ramping down after 12.2s). Stops sound and resets cooldown if cancelled early when no flyers remain.[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            JotaroRuntime rt = getRuntime(unit);
            bars.add(new Bar(
                () -> rt.inhaleActive ? "INHALE! " + Strings.fixed(rt.inhaleTimer / 60f, 1) + "s"
                    : rt.inhaleCooldown > 0f ? "Inhale CD: " + Strings.fixed(rt.inhaleCooldown / 60f, 1) + "s"
                    : "Inhale Ready",
                () -> rt.inhaleActive ? STAND_CYAN : (rt.inhaleCooldown > 0f ? Color.gray : JOTARO_PURPLE),
                () -> rt.inhaleActive ? Mathf.clamp(rt.inhaleTimer / INHALE_TOTAL_TICKS)
                    : 1f - Mathf.clamp(rt.inhaleCooldown / INHALE_COOLDOWN_TICKS)
            )).row();
        }

        @Override
        public void update(Unit unit){
            JotaroRuntime rt = getRuntime(unit);
            if(rt.entranceTimer > 0f || rt.cutsceneActive || unit.hasEffect(timeStopFreeze)){
                if(rt.inhaleActive){
                    stopInhaleAudio();
                    rt.inhaleActive = false;
                    rt.inhaleCooldown = 0f;
                    if(!rt.standAwakened){
                        playSound(standVanishSound, unit.x, unit.y, 1f, 0.9f);
                    }
                }
                return;
            }

            if(rt.inhaleCooldown > 0f){
                rt.inhaleCooldown = Math.max(0f, rt.inhaleCooldown - Time.delta);
            }

            if(!rt.inhaleActive){
                if(rt.inhaleCooldown > 0f) return;

                Unit closeGround = Units.closestEnemy(unit.team, unit.x, unit.y, 82f, u -> !u.dead && !u.isFlying() && u.hittable());
                if(closeGround != null) return;

                Unit flyer = Units.closestEnemy(unit.team, unit.x, unit.y, INHALE_RANGE, u -> !u.dead && u.isFlying() && u.hittable());
                if(flyer == null) return;

                rt.inhaleActive = true;
                rt.inhaleTimer = INHALE_TOTAL_TICKS;
                rt.inhaleAngle = Angles.angle(unit.x, unit.y, flyer.x, flyer.y);
                if(!rt.standAwakened){
                    playSound(standAppearSound, unit.x, unit.y, 1f, 0.9f);
                }
                stopInhaleAudio();
                playSound(inhaleSound, unit.x, unit.y, 1f, 0.92f);
                return;
            }

            rt.inhaleTimer -= Time.delta;
            float elapsed = INHALE_TOTAL_TICKS - rt.inhaleTimer;
            float power = elapsed <= INHALE_HOLD_TICKS ? 1f : Mathf.clamp(rt.inhaleTimer / (INHALE_TOTAL_TICKS - INHALE_HOLD_TICKS));

            Unit nearestFlyer = Units.closestEnemy(unit.team, unit.x, unit.y, INHALE_RANGE + 16f, u -> !u.dead && u.isFlying() && u.hittable());
            boolean finishedNaturally = rt.inhaleTimer <= 0f;
            if(nearestFlyer == null || finishedNaturally){
                stopInhaleAudio();
                rt.inhaleActive = false;
                rt.inhaleCooldown = finishedNaturally ? INHALE_COOLDOWN_TICKS : 0f;
                if(!rt.standAwakened){
                    playSound(standVanishSound, unit.x, unit.y, 1f, 0.9f);
                }
                return;
            }

            rt.inhaleAngle = Angles.moveToward(rt.inhaleAngle, Angles.angle(unit.x, unit.y, nearestFlyer.x, nearestFlyer.y), 4f * Time.delta);
            Vec2 mouth = getStandWorldPos(unit, rt, true);

            if(Mathf.chanceDelta(0.85f * power)){
                inhaleWindStreakEffect.at(mouth.x, mouth.y, rt.inhaleAngle + Mathf.range(62f));
            }

            for(Bullet b : Groups.bullet){
                if(b == null || !b.isAdded() || b.team == unit.team || !b.type.hittable) continue;
                if(b.type instanceof ContinuousBulletType || b.type instanceof LaserBulletType || b.type instanceof PointLaserBulletType) continue;
                if(!b.within(mouth.x, mouth.y, INHALE_RANGE * 0.9f)) continue;
                float angToB = Angles.angle(mouth.x, mouth.y, b.x, b.y);
                if(b.within(mouth.x, mouth.y, 38f) || Math.abs(Angles.angleDist(rt.inhaleAngle, angToB)) <= 70f){
                    float dst = Mathf.dst(mouth.x, mouth.y, b.x, b.y);
                    float pull = Mathf.lerp(7.5f, 1.8f, dst / INHALE_RANGE) * power;
                    float pullAng = Angles.angle(b.x, b.y, mouth.x, mouth.y);
                    b.vel.approachDelta(Tmp.v1.trns(pullAng, Math.max(b.vel.len(), 4f) + pull), 1.4f);
                    if(dst <= 16f){
                        swallowPopEffect.at(b.x, b.y);
                        b.remove();
                    }
                }
            }

            Units.nearbyEnemies(unit.team, mouth.x, mouth.y, INHALE_RANGE, flyer -> {
                if(flyer == null || flyer.dead || !flyer.isFlying() || !flyer.hittable()) return;
                float dst = Mathf.dst(mouth.x, mouth.y, flyer.x, flyer.y);
                float angFromMouth = Angles.angle(mouth.x, mouth.y, flyer.x, flyer.y);
                if(dst > 48f && Math.abs(Angles.angleDist(rt.inhaleAngle, angFromMouth)) > 75f) return;

                float proximity = 1f - Mathf.clamp(dst / INHALE_RANGE);
                boolean isT1 = flyer.hitSize <= 11.5f && flyer.maxHealth <= 450f;
                float tierSlow = isT1 ? 1.55f : Mathf.clamp(15f / Math.max(10f, flyer.hitSize), 0.32f, 0.95f);
                float pullSpeed = (1.6f + proximity * proximity * 6.8f) * tierSlow * power;
                float pullAng = Angles.angle(flyer.x, flyer.y, mouth.x, mouth.y);

                flyer.vel.add(Angles.trnsx(pullAng, pullSpeed * Time.delta * 0.42f), Angles.trnsy(pullAng, pullSpeed * Time.delta * 0.42f));

                if(dst <= 18f){
                    if(isT1){
                        swallowPopEffect.at(flyer.x, flyer.y);
                        flyer.remove();
                    }else{
                        float crushDmg = (18f + flyer.maxHealth * 0.008f) * power * Time.delta;
                        if(flyer.health <= crushDmg){
                            swallowPopEffect.at(flyer.x, flyer.y);
                            flyer.remove();
                        }else{
                            flyer.damagePierce(crushDmg);
                        }
                    }
                }
            });
        }
    }

    public static class StandOraRushAbility extends Ability{
        private final JotaroMeleeType flurryType;
        private final JotaroMeleeType finisherType;

        public StandOraRushAbility(JotaroMeleeType flurryType, JotaroMeleeType finisherType){
            this.flurryType = flurryType;
            this.finisherType = finisherType;
        }

        @Override
        public String localized(){
            return "Star Platinum: ORA ORA Rush";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]6 confirmed hits unleash a 3.5s Stand ORA flurry (can Clash against an enemy Jotaro), ending in a heavy 2400-damage ORA Finisher with strong launch knockback (10s CD).[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            JotaroRuntime rt = getRuntime(unit);
            bars.add(new Bar(
                () -> rt.clashPartnerId != -1 ? "ORA CLASH! " + Strings.fixed(rt.oraTimer / 60f, 1) + "s"
                    : rt.oraActive ? "ORA ORA RUSH! " + Strings.fixed(rt.oraTimer / 60f, 1) + "s"
                    : rt.oraCooldown > 0f ? "ORA Cooldown: " + Strings.fixed(rt.oraCooldown / 60f, 1) + "s"
                    : "ORA Charge: " + rt.oraCharge + "/6",
                () -> rt.clashPartnerId != -1 ? STAND_CYAN : rt.oraActive ? JOTARO_GOLD : (rt.oraCooldown > 0f ? Color.scarlet : JOTARO_PURPLE),
                () -> rt.oraActive ? Mathf.clamp(rt.oraTimer / ORA_DURATION_TICKS)
                    : rt.oraCooldown > 0f ? Mathf.clamp(rt.oraCooldown / ORA_COOLDOWN_TICKS)
                    : Mathf.clamp(rt.oraCharge / 6f)
            )).row();
        }

        @Override
        public void update(Unit unit){
            JotaroRuntime rt = getRuntime(unit);
            if(rt.entranceTimer > 0f || rt.cutsceneActive || unit.hasEffect(timeStopFreeze)){
                rt.clashPartnerId = -1;
                return;
            }

            if(rt.oraVanishDelay > 0f){
                rt.oraVanishDelay = Math.max(0f, rt.oraVanishDelay - Time.delta);
                if(rt.oraVanishDelay <= 0f && !rt.standAwakened){
                    playSound(standVanishSound, unit.x, unit.y, 1f, 0.9f);
                }
            }

            if(rt.oraCooldown > 0f){
                rt.oraCooldown = Math.max(0f, rt.oraCooldown - Time.delta);
            }

            if(!rt.oraActive){
                rt.clashPartnerId = -1;
                if(rt.oraCooldown <= 0f && rt.oraCharge >= 6){
                    Unit nearbyUnit = Units.closestEnemy(unit.team, unit.x, unit.y, 64f, u -> !u.dead && !u.isFlying() && u.hittable());
                    Building nearbyBuild = nearbyUnit == null ? findClosestEnemyBuilding(unit.team, unit.x, unit.y, 64f) : null;
                    if(nearbyUnit != null || nearbyBuild != null){
                        rt.oraCharge = 0;
                        rt.oraActive = true;
                        rt.oraTimer = ORA_DURATION_TICKS;
                        rt.oraTickTimer = 0f;
                        Effect.shake(2.0f, 10f, unit);

                        if(!rt.standAwakened){
                            playSound(standAppearSound, unit.x, unit.y, 1f, 0.9f);
                        }

                        Sound chosenOra = (rt.oraSoundToggle && oraRush2Sound != Sounds.none) ? oraRush2Sound : oraRushSound;
                        rt.oraSoundToggle = !rt.oraSoundToggle;
                        playSound(chosenOra, unit.x, unit.y, 1f, 0.92f);
                    }
                }
                return;
            }

            // Try to enter or maintain a Barrage Clash with a facing enemy Jotaro
            if(rt.clashPartnerId != -1){
                Unit partner = Groups.unit.getByID(rt.clashPartnerId);
                JotaroRuntime prt = partner != null ? runtimes.get(partner.id) : null;
                if(partner == null || partner.dead || !partner.isAdded() || partner.hasEffect(timeStopFreeze)
                    || prt == null || !prt.oraActive || !unit.within(partner, 110f)){
                    rt.clashPartnerId = -1;
                }
            }

            if(rt.clashPartnerId == -1){
                for(Unit other : Groups.unit){
                    if(other == null || other == unit || other.dead || other.type != jotaro || other.team == unit.team) continue;
                    if(other.hasEffect(timeStopFreeze) || !unit.within(other, 84f)) continue;
                    JotaroRuntime ort = getRuntime(other);
                    if(ort.cutsceneActive || ort.entranceTimer > 0f) continue;

                    float angToOther = Angles.angle(unit.x, unit.y, other.x, other.y);
                    float angFromOther = Angles.angle(other.x, other.y, unit.x, unit.y);
                    if(Math.abs(Angles.angleDist(unit.rotation, angToOther)) > 105f) continue;
                    if(Math.abs(Angles.angleDist(other.rotation, angFromOther)) > 105f) continue;

                    if(ort.oraActive || (ort.oraCooldown <= 0f && (ort.oraCharge >= 3 || ort.standAwakened))){
                        if(!ort.oraActive){
                            ort.oraCharge = 0;
                            ort.oraActive = true;
                            ort.oraTimer = Math.max(rt.oraTimer, ORA_DURATION_TICKS * 0.85f);
                            ort.oraTickTimer = 0f;
                            if(!ort.standAwakened){
                                playSound(standAppearSound, other.x, other.y, 1f, 0.9f);
                            }
                            Sound chosenOra = (ort.oraSoundToggle && oraRush2Sound != Sounds.none) ? oraRush2Sound : oraRushSound;
                            ort.oraSoundToggle = !ort.oraSoundToggle;
                            playSound(chosenOra, other.x, other.y, 1f, 0.92f);
                        }
                        rt.clashPartnerId = other.id;
                        ort.clashPartnerId = unit.id;
                        break;
                    }
                }
            }

            if(rt.clashPartnerId != -1){
                Unit partner = Groups.unit.getByID(rt.clashPartnerId);
                if(partner != null){
                    float ang = Angles.angle(unit.x, unit.y, partner.x, partner.y);
                    unit.rotation = ang;
                    float dst = unit.dst(partner);
                    float idealDst = 56f;
                    if(Math.abs(dst - idealDst) > 4f){
                        float moveDir = dst > idealDst ? ang : ang + 180f;
                        unit.moveAt(Tmp.v1.trns(moveDir, Math.min(1.4f, Math.abs(dst - idealDst) * 0.08f)));
                    }else{
                        unit.vel.scl(0.6f);
                    }

                    rt.oraTimer -= Time.delta;
                    rt.oraTickTimer -= Time.delta;
                    if(rt.oraTickTimer <= 0f){
                        rt.oraTickTimer = 4f;
                        rt.standPunchBob = 1.0f;
                        Vec2 spPos = getStandWorldPos(unit, rt, true);
                        oraFistEffect.at(spPos.x, spPos.y, ang, STAND_CYAN);
                        oraWindStreakEffect.at(spPos.x, spPos.y, ang, JOTARO_GOLD);
                        if(unit.id < partner.id){
                            Vec2 pSpPos = getStandWorldPos(partner, getRuntime(partner), true);
                            float mx = (spPos.x + pSpPos.x) * 0.5f;
                            float my = (spPos.y + pSpPos.y) * 0.5f;
                            clashImpactEffect.at(mx, my, ang);
                            Effect.shake(2.2f, 6f, mx, my);
                        }
                        TimeStopZone fz = findFrozenZoneForUnit(partner);
                        if(fz != null){
                            fz.queuedDamage.put(partner.id, fz.queuedDamage.get(partner.id, 0f) + 420f);
                        }else{
                            partner.damagePierce(420f);
                        }
                        registerCombatHit(rt, true);
                    }

                    if(rt.oraTimer <= 0f){
                        rt.oraActive = false;
                        rt.oraCooldown = ORA_COOLDOWN_TICKS;
                        rt.clashPartnerId = -1;
                        Vec2 spPos = getStandWorldPos(unit, rt, true);
                        rt.standPunchBob = 1.4f;
                        heavyCircleFistEffect.at(spPos.x, spPos.y, ang, JOTARO_GOLD);
                        roarRingEffect.at(spPos.x, spPos.y, ang, STAND_CYAN);
                        Effect.shake(5.0f, 16f, spPos.x, spPos.y);
                        partner.impulse(Angles.trnsx(ang, 18.5f * 38f * 0.85f), Angles.trnsy(ang, 18.5f * 38f * 0.85f));
                        partner.damagePierce(finisherType.damage);
                        registerCombatHit(rt, true);
                        Sound finSound = oraFinisherSound != Sounds.none ? oraFinisherSound : heavyPunchSound;
                        playSound(finSound, spPos.x, spPos.y, 1f, 0.95f);
                        if(!rt.standAwakened){
                            rt.oraVanishDelay = ORA_VANISH_DELAY_TICKS;
                        }
                    }
                    return;
                }
            }

            rt.oraTimer -= Time.delta;
            rt.oraTickTimer -= Time.delta;

            if(rt.oraTickTimer <= 0f){
                rt.oraTickTimer = 4f;
                Vec2 spPos = getStandWorldPos(unit, rt, true);
                rt.standPunchBob = 0.8f;
                oraWindStreakEffect.at(spPos.x, spPos.y, unit.rotation, STAND_CYAN);
                int hits = flurryType.execute(unit, spPos.x, spPos.y, unit.rotation);
                if(hits > 0){
                    registerCombatHit(rt, true);
                    Units.nearbyEnemies(unit.team, spPos.x, spPos.y, 44f, enemy -> {
                        if(enemy != null && !enemy.dead && !enemy.isFlying() && findFrozenZoneForUnit(enemy) == null){
                            addBarrageShake(enemy, 1.4f, 6f);
                        }
                    });
                }
            }

            if(rt.oraTimer <= 0f){
                rt.oraActive = false;
                rt.oraCooldown = ORA_COOLDOWN_TICKS;
                Vec2 spPos = getStandWorldPos(unit, rt, true);
                rt.standPunchBob = 1.2f;
                int hits = finisherType.execute(unit, spPos.x, spPos.y, unit.rotation);
                if(hits > 0){
                    registerCombatHit(rt, true);
                }
                Sound finSound = oraFinisherSound != Sounds.none ? oraFinisherSound : heavyPunchSound;
                playSound(finSound, spPos.x, spPos.y, 1f, 0.95f);

                if(!rt.standAwakened){
                    rt.oraVanishDelay = ORA_VANISH_DELAY_TICKS;
                }
            }
        }
    }

    public static class StarPlatinumAbility extends Ability{
        @Override
        public String localized(){
            return "Star Platinum (Stand Awakening)";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Awakens at <=85% HP, stopping untargetable for a slow 5s roar with ground downwash smoke that pushes and stuns nearby enemies for 5s. Deflects ~88% of incoming projectiles back as friendly bullets.[]").wrap().width(320f);
        }

        @Override
        public void update(Unit unit){
            JotaroRuntime rt = getRuntime(unit);

            if(!rt.standAwakened && !rt.cutsceneActive && unit.healthf() <= 0.85f){
                rt.standAwakened = true;
                rt.standEntranceAnim = 0f;
                rt.entranceTimer = ENTRANCE_ROAR_TICKS;
                rt.entranceRingTimer = 0f;

                roarRingEffect.at(unit.x, unit.y, 0f, JOTARO_PURPLE);
                Effect.shake(7.0f, 36f, unit);
                playSound(standSummonSound, unit.x, unit.y, 1f, 0.95f);

                Units.nearbyEnemies(unit.team, unit.x, unit.y, ENTRANCE_STUN_RADIUS, enemy -> {
                    if(enemy != null && !enemy.dead){
                        enemy.apply(entranceStun, ENTRANCE_STUN_TICKS);
                        float ang = enemy.within(unit, 2f) ? Mathf.random(360f) : Angles.angle(unit.x, unit.y, enemy.x, enemy.y);
                        float sizeScale = Mathf.clamp(16f / Math.max(8f, enemy.hitSize), 0.35f, 1.4f);
                        enemy.impulse(Angles.trnsx(ang, 185f * sizeScale), Angles.trnsy(ang, 185f * sizeScale));
                    }
                });
            }

            if(!rt.standAwakened) return;

            if(rt.standEntranceAnim < 1f){
                rt.standEntranceAnim = Math.min(1f, rt.standEntranceAnim + Time.delta / 15f);
            }

            if(rt.entranceTimer > 0f){
                Floor floor = unit.floorOn();
                Color terrainDust = floor != null ? Tmp.c1.set(floor.mapColor).lerp(Color.lightGray, 0.35f).cpy() : Color.lightGray;

                if(Mathf.chanceDelta(0.75f)){
                    float a = Mathf.random(360f);
                    downwashSmokeEffect.at(unit.x + Angles.trnsx(a, 5f), unit.y + Angles.trnsy(a, 5f), a, terrainDust);
                }
                if(Mathf.chanceDelta(0.55f)){
                    float a = Mathf.random(360f);
                    downwashStreakEffect.at(unit.x, unit.y, a, terrainDust);
                }

                rt.entranceRingTimer -= Time.delta;
                if(rt.entranceRingTimer <= 0f){
                    rt.entranceRingTimer = 28f;
                    roarRingEffect.at(unit.x, unit.y, 0f, Mathf.chance(0.5f) ? JOTARO_PURPLE : JOTARO_GOLD);
                    Effect.shake(2.6f, 14f, unit);
                }

                Units.nearbyEnemies(unit.team, unit.x, unit.y, ENTRANCE_STUN_RADIUS, enemy -> {
                    if(enemy != null && !enemy.dead){
                        float ang = enemy.within(unit, 2f) ? Mathf.random(360f) : Angles.angle(unit.x, unit.y, enemy.x, enemy.y);
                        float sizeScale = Mathf.clamp(14f / Math.max(8f, enemy.hitSize), 0.3f, 1.2f);
                        enemy.impulse(Angles.trnsx(ang, 6.5f * sizeScale * Time.delta), Angles.trnsy(ang, 6.5f * sizeScale * Time.delta));
                    }
                });
                return;
            }

            if(rt.cutsceneActive || unit.hasEffect(timeStopFreeze)) return;

            if(rt.bulletCatchGrace > 0f){
                rt.bulletCatchGrace = Math.max(0f, rt.bulletCatchGrace - Time.delta);
                return;
            }

            for(Bullet b : Groups.bullet){
                if(b == null || !b.isAdded() || b.team == unit.team || !b.type.hittable) continue;
                if(b.type instanceof ContinuousBulletType || b.type instanceof LaserBulletType || b.type instanceof PointLaserBulletType) continue;
                if(b.within(unit, 30f)){
                    if(Mathf.chance(0.88f)){
                        Entityc shooter = b.owner;
                        b.team = unit.team;
                        b.owner = unit;
                        b.time = 0f;

                        float reflectAng = b.vel.angle() + 180f;
                        if(shooter instanceof Position p && !(shooter instanceof Healthc h && h.dead())){
                            reflectAng = Angles.angle(b.x, b.y, p.getX(), p.getY());
                        }else{
                            Unit nearest = Units.closestEnemy(unit.team, b.x, b.y, 200f, u -> !u.dead && u.hittable());
                            if(nearest != null){
                                reflectAng = Angles.angle(b.x, b.y, nearest.x, nearest.y);
                            }
                        }
                        b.vel.setAngle(reflectAng);
                        bulletDeflectEffect.at(b.x, b.y, reflectAng);
                        rt.bulletCatchGrace = 2f;
                    }else{
                        rt.bulletCatchGrace = 8f;
                    }
                    break;
                }
            }
        }
    }

    public static class TheWorldAbility extends Ability{
        @Override
        public String localized(){
            return "Star Platinum: The World";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Once awakened, every 50 combat hits unleashes a 34.2s map-wide Time Stop (30s CD) freezing allies, enemies, bullets, & map sounds, deferring damage & knockback until time resumes. Enemy Jotaros move using a 60s Time-Stop Stamina bar (half decay when both stop time).[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            JotaroRuntime rt = getRuntime(unit);
            if(!rt.standAwakened) return;
            bars.add(new Bar(
                () -> rt.timeStopActiveTimer > 0f ? "THE WORLD! " + Strings.fixed(rt.timeStopActiveTimer / 60f, 1) + "s"
                    : rt.timeStopCooldown > 0f ? "Time Stop CD: " + Strings.fixed(rt.timeStopCooldown / 60f, 1) + "s"
                    : "The World: " + rt.timeStopHits + "/" + TIME_STOP_HITS_REQUIRED + " Hits",
                () -> rt.timeStopActiveTimer > 0f ? STAND_CYAN : (rt.timeStopCooldown > 0f ? Color.gray : JOTARO_GOLD),
                () -> rt.timeStopActiveTimer > 0f ? Mathf.clamp(rt.timeStopActiveTimer / TIME_STOP_DURATION)
                    : rt.timeStopCooldown > 0f ? 1f - Mathf.clamp(rt.timeStopCooldown / TIME_STOP_COOLDOWN)
                    : Mathf.clamp((float)rt.timeStopHits / TIME_STOP_HITS_REQUIRED)
            )).row();

            if(hasEnemyJotaro(unit) || rt.tsStamina < TIME_STOP_STAMINA_MAX - 1f){
                bars.add(new Bar(
                    () -> "TS Stamina: " + Strings.fixed(rt.tsStamina / 60f, 1) + "s",
                    () -> rt.tsStamina <= 0f ? Color.scarlet : STAND_CYAN,
                    () -> Mathf.clamp(rt.tsStamina / TIME_STOP_STAMINA_MAX)
                )).row();
            }
        }

        @Override
        public void update(Unit unit){
            JotaroRuntime rt = getRuntime(unit);

            if(rt.clockVisualTimer > 0f){
                rt.clockVisualTimer = Math.max(0f, rt.clockVisualTimer - Time.delta);
                float remainingFrac = rt.clockVisualTimer / TIME_STOP_INTRO_EXPAND;
                float spinSpeed = 12f * Interp.pow2Out.apply(remainingFrac);
                rt.clockHandAngle += spinSpeed * Time.delta;
            }
            if(rt.timeStopActiveTimer > 0f){
                rt.timeStopActiveTimer = Math.max(0f, rt.timeStopActiveTimer - Time.delta);
            }else if(rt.timeStopCooldown > 0f){
                rt.timeStopCooldown = Math.max(0f, rt.timeStopCooldown - Time.delta);
            }

            if(!rt.standAwakened || rt.entranceTimer > 0f || rt.cutsceneActive || rt.timeStopCooldown > 0f || rt.timeStopActiveTimer > 0f) return;
            if(rt.timeStopHits < TIME_STOP_HITS_REQUIRED) return;

            boolean enemyStoppedTime = hasActiveEnemyTimeStopFor(unit);
            Unit threatUnit = enemyStoppedTime ? null : Units.closestEnemy(unit.team, unit.x, unit.y, 140f, u -> !u.dead && !u.isFlying() && u.hittable());
            Building threatBuild = (!enemyStoppedTime && threatUnit == null) ? findClosestEnemyBuilding(unit.team, unit.x, unit.y, 140f) : null;
            if(!enemyStoppedTime && threatUnit == null && threatBuild == null) return;

            rt.timeStopHits = 0;
            rt.timeStopCooldown = TIME_STOP_COOLDOWN;
            rt.timeStopActiveTimer = TIME_STOP_DURATION;
            rt.clockVisualTimer = TIME_STOP_INTRO_EXPAND;
            rt.clockHandAngle = 0f;
            rt.clockOriginX = unit.x;
            rt.clockOriginY = unit.y;

            TimeStopZone zone = new TimeStopZone();
            zone.owner = unit;
            zone.team = unit.team;
            zone.x = unit.x;
            zone.y = unit.y;
            zone.radius = timeStopRadius();
            zone.timer = TIME_STOP_DURATION;
            timeStopZones.add(zone);

            Effect.shake(4.5f, 18f, unit);
        }
    }

    public static class UltimateBeatdownAbility extends Ability{
        @Override
        public String localized(){
            return "Ultimate: 31.7s Deserved Beatdown";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Reaching 200 hits unlocks a real-time 31.7s Cutscene Ultimate with blazing golden DIO aura, multi-stage advancing barrages, and a 55-tile rocket punch instant-kill.[]").wrap().width(320f);
        }

        @Override
        public void displayBars(Unit unit, Table bars){
            JotaroRuntime rt = getRuntime(unit);
            bars.add(new Bar(
                () -> rt.cutsceneActive ? "BEATDOWN ULTIMATE!"
                    : rt.ultimateReady ? "ULTIMATE READY!"
                    : "Ultimate: " + rt.ultimateM1Count + "/" + ULTIMATE_M1_REQUIREMENT,
                () -> rt.cutsceneActive || rt.ultimateReady ? JOTARO_GOLD : JOTARO_PURPLE,
                () -> rt.cutsceneActive ? 1f : Mathf.clamp((float)rt.ultimateM1Count / ULTIMATE_M1_REQUIREMENT)
            )).row();
        }

        @Override
        public void update(Unit unit){
            JotaroRuntime rt = getRuntime(unit);
            if(!rt.ultimateReady || rt.cutsceneActive || rt.entranceTimer > 0f || unit.hasEffect(timeStopFreeze)) return;

            Unit victim = Units.closestEnemy(unit.team, unit.x, unit.y, 80f, u -> !u.dead && !u.isFlying() && u.hittable());
            if(victim == null) return;

            rt.ultimateReady = false;
            rt.ultimateM1Count = 0;
            rt.oraActive = false;
            rt.clashPartnerId = -1;
            rt.oraVanishDelay = 0f;
            if(rt.inhaleActive){
                stopInhaleAudio();
                rt.inhaleActive = false;
                rt.inhaleCooldown = 0f;
            }
            rt.cutsceneActive = true;
            rt.cutsceneShowStand = false;
            rt.cutsceneGoldenAura = false;
            rt.cutsceneStandX = unit.x;
            rt.cutsceneStandY = unit.y;
            float ang = Angles.angle(unit.x, unit.y, victim.x, victim.y);
            rt.cutsceneStandRot = ang;

            CutsceneDuel duel = new CutsceneDuel();
            duel.jotaro = unit;
            duel.victim = victim;
            duel.rt = rt;
            duel.initialPushAngle = ang;
            duel.pushAngle = ang;
            duel.lockedVictimHealth = Math.max(1f, victim.health);
            duel.realSec = 0f;
            duel.lastNano = System.nanoTime();
            activeCutscenes.add(duel);

            playSound(ultimateSound, unit.x, unit.y, 1f, 0.92f);
        }
    }

    public static class YareResolveAbility extends Ability{
        @Override
        public String localized(){
            return "Yare Yare Daze";
        }

        @Override
        public void addStats(Table t){
            t.add("[lightgray]Dropping to <=45% HP triggers 2s of untargetable bullet-passthrough invulnerability (20s CD) and permanent Resolve until healed above 45% HP.[]").wrap().width(320f);
        }

        @Override
        public void update(Unit unit){
            JotaroRuntime rt = getRuntime(unit);
            if(rt.resolveCooldown > 0f){
                rt.resolveCooldown = Math.max(0f, rt.resolveCooldown - Time.delta);
            }

            if(unit.healthf() <= 0.45f){
                unit.apply(resolveBuff, 12f);
                triggerYareYare(unit, rt);
            }else{
                rt.resolveTriggeredBelow = false;
                if(unit.hasEffect(resolveBuff)){
                    unit.unapply(resolveBuff);
                }
            }
        }
    }

    private enum JotaroMeleeShape{
        ARC,
        THRUST,
        SLAM
    }

    private static class JotaroMeleeType{
        public JotaroMeleeShape shape = JotaroMeleeShape.ARC;
        public float reach = 26f;
        public float arcAngle = 110f;
        public float halfWidth = 10f;
        public float damage = 32f;
        public float buildingDamageMultiplier = 1f;
        public boolean pierceArmor = false;
        public int maxTargets = 5;
        public boolean hitGround = true;
        public boolean hitAir = false;
        public float knockback = 2.5f;
        public float lungeSpeed = 0f;
        public float shake = 0f;

        public @Nullable StatusEffect hitStatus = null;
        public float hitStatusDuration = 24f;

        public Color accentColor = Color.valueOf("b58cff");
        public Effect swingEffect = Fx.none;
        public Effect hitEffect = Fx.hitBulletSmall;
        public Sound swingSound = Sounds.none;
        public Sound hitSound = Sounds.none;

        private static final Seq<Unit> tmpUnits = new Seq<>();
        private static final Seq<Building> tmpBuilds = new Seq<>();

        public int execute(Unit attacker, float originX, float originY, float angle){
            if(attacker == null || attacker.dead) return 0;

            if(swingEffect != null && swingEffect != Fx.none){
                swingEffect.at(originX, originY, angle, accentColor);
            }
            if(swingSound != null && swingSound != Sounds.none){
                swingSound.at(originX, originY);
            }

            if(lungeSpeed > 0.01f){
                attacker.impulse(Angles.trnsx(angle, lungeSpeed * 60f), Angles.trnsy(angle, lungeSpeed * 60f));
            }

            float dmgMult = attacker.damageMultiplier;
            float baseDmg = damage * dmgMult;
            int hits = 0;

            tmpUnits.clear();
            float scanRange = reach + 32f;
            Units.nearbyEnemies(attacker.team, originX, originY, scanRange, u -> {
                if(u == null || u.dead || !u.hittable() || !u.targetable(attacker.team)) return;
                if(u.isFlying() && !hitAir) return;
                if(!u.isFlying() && !hitGround) return;
                if(matchesShape(originX, originY, angle, u.x, u.y, u.hitSize * 0.5f)){
                    tmpUnits.add(u);
                }
            });

            if(tmpUnits.size > 1){
                tmpUnits.sort(u -> u.dst2(originX, originY));
            }

            for(int i = 0; i < tmpUnits.size && hits < maxTargets; i++){
                Unit u = tmpUnits.get(i);
                TimeStopZone frozenZone = findFrozenZoneForUnit(u);

                if(frozenZone != null){
                    float effDmg = pierceArmor ? baseDmg : Math.max(1f, baseDmg - u.armor);
                    frozenZone.queuedDamage.put(u.id, frozenZone.queuedDamage.get(u.id, 0f) + effDmg);
                    if(knockback > 0.01f){
                        float pushAng = shape == JotaroMeleeShape.SLAM ? Angles.angle(originX, originY, u.x, u.y) : angle;
                        float sizeScale = Mathf.clamp(12f / Math.max(8f, u.hitSize), 0.35f, 1.3f);
                        float imp = knockback * 38f * sizeScale;
                        frozenZone.queuedImpulseX.put(u.id, frozenZone.queuedImpulseX.get(u.id, 0f) + Angles.trnsx(pushAng, imp));
                        frozenZone.queuedImpulseY.put(u.id, frozenZone.queuedImpulseY.get(u.id, 0f) + Angles.trnsy(pushAng, imp));
                    }
                }else{
                    if(pierceArmor){
                        u.damagePierce(baseDmg);
                    }else{
                        u.damage(baseDmg);
                    }

                    if(hitStatus != null){
                        u.apply(hitStatus, hitStatusDuration);
                    }

                    if(knockback > 0.01f){
                        float pushAng = shape == JotaroMeleeShape.SLAM ? Angles.angle(originX, originY, u.x, u.y) : angle;
                        float sizeScale = Mathf.clamp(12f / Math.max(8f, u.hitSize), 0.35f, 1.3f);
                        u.impulse(Angles.trnsx(pushAng, knockback * 38f * sizeScale), Angles.trnsy(pushAng, knockback * 38f * sizeScale));
                    }
                }

                if(hitEffect != null && hitEffect != Fx.none){
                    hitEffect.at(u.x, u.y, angle, accentColor);
                }
                hits++;
            }

            if(hitGround && hits < maxTargets && buildingDamageMultiplier > 0f){
                tmpBuilds.clear();
                for(Team t : Team.all){
                    if(t == attacker.team || t.data().buildings.isEmpty()) continue;
                    for(Building b : t.data().buildings){
                        if(b == null || !b.isAdded() || b.dead || !b.block.targetable) continue;
                        if(Mathf.dst2(originX, originY, b.x, b.y) > (scanRange + b.hitSize()) * (scanRange + b.hitSize())) continue;
                        if(matchesShape(originX, originY, angle, b.x, b.y, b.hitSize() * 0.5f)){
                            tmpBuilds.add(b);
                        }
                    }
                }

                if(tmpBuilds.size > 1){
                    tmpBuilds.sort(b -> Mathf.dst2(originX, originY, b.x, b.y));
                }

                float bDmg = baseDmg * buildingDamageMultiplier;
                for(int i = 0; i < tmpBuilds.size && hits < maxTargets; i++){
                    Building b = tmpBuilds.get(i);
                    TimeStopZone frozenZone = findFrozenZoneForBuilding(b);
                    if(frozenZone != null){
                        frozenZone.queuedBuildings.put(b, frozenZone.queuedBuildings.get(b, 0f) + bDmg);
                    }else{
                        b.damage(attacker.team, bDmg);
                    }
                    if(hitEffect != null && hitEffect != Fx.none){
                        hitEffect.at(b.x, b.y, angle, accentColor);
                    }
                    hits++;
                }
            }

            if(hits > 0){
                if(hitSound != null && hitSound != Sounds.none){
                    hitSound.at(originX, originY);
                }
                if(shake > 0.01f){
                    Effect.shake(shake, shake * 4f, originX, originY);
                }
            }

            return hits;
        }

        private boolean matchesShape(float ox, float oy, float angle, float tx, float ty, float targetRadius){
            float dx = tx - ox;
            float dy = ty - oy;
            float dist = Mathf.len(dx, dy);

            if(shape == JotaroMeleeShape.SLAM){
                return dist <= reach + targetRadius;
            }

            if(dist > reach + targetRadius){
                return false;
            }

            if(dist <= Math.max(6f, targetRadius + 2f)){
                return true;
            }

            float targetAng = Angles.angle(ox, oy, tx, ty);
            float angDiff = Math.abs(Angles.angleDist(angle, targetAng));

            if(shape == JotaroMeleeShape.ARC){
                float angPad = Mathf.radiansToDegrees * Math.min(0.65f, targetRadius / Math.max(dist, 8f));
                return angDiff <= (arcAngle * 0.5f) + angPad;
            }else{
                float rad = angDiff * Mathf.degreesToRadians;
                float forward = dist * Mathf.cos(rad);
                float lateral = dist * Mathf.sin(rad);
                return forward >= -targetRadius * 0.5f && forward <= reach + targetRadius && lateral <= halfWidth + targetRadius;
            }
        }
    }

    private static class JotaroMeleeWeapon extends Weapon{
        public final JotaroMeleeType melee;
        public @Nullable JotaroStrikeHandler strikeHandler;

        public JotaroMeleeWeapon(String name, JotaroMeleeType melee){
            super(name);
            this.melee = melee;
            this.shootSound = Sounds.none;
            this.ejectEffect = Fx.none;
            this.bullet = createRangeMarker(melee);
        }

        public JotaroMeleeWeapon(JotaroMeleeType melee){
            this("", melee);
        }

        private static BulletType createRangeMarker(JotaroMeleeType m){
            return new BulletType(0f, 0f){{
                rangeOverride = m.reach;
                lifetime = 1f;
                speed = 0f;
                collides = false;
                collidesAir = m.hitAir;
                collidesGround = m.hitGround;
                hittable = false;
                absorbable = false;
                reflectable = false;
                shootEffect = Fx.none;
                smokeEffect = Fx.none;
                hitEffect = Fx.none;
                despawnEffect = Fx.none;
            }};
        }

        @Override
        public void addStats(UnitType u, Table t){
            if(inaccuracy > 0){
                t.row();
                t.add("[lightgray]" + Stat.inaccuracy.localized() + ": [white]" + (int)inaccuracy + " " + StatUnit.degrees.localized());
            }
            if(!alwaysContinuous && reload > 0 && !bullet.killShooter){
                t.row();
                t.add("[lightgray]" + Stat.reload.localized() + ": " + (mirror ? "2x " : "") + "[white]" + Strings.autoFixed(60f / reload, 2) + " " + StatUnit.perSecond.localized());
            }

            t.row();
            t.add("[lightgray]Melee Damage: [white]" + Strings.autoFixed(melee.damage, 1) + (melee.pierceArmor ? " [accent](Armor Pierce)" : ""));
            t.row();
            t.add("[lightgray]Reach: [white]" + Strings.autoFixed(melee.reach / Vars.tilesize, 1) + " tiles");
            t.row();
            if(melee.shape == JotaroMeleeShape.ARC){
                t.add("[lightgray]Arc: [white]" + (int)melee.arcAngle + "° (Max " + melee.maxTargets + " targets)");
            }else if(melee.shape == JotaroMeleeShape.THRUST){
                t.add("[lightgray]Thrust Width: [white]" + Strings.autoFixed((melee.halfWidth * 2f) / Vars.tilesize, 1) + " tiles");
            }else{
                t.add("[lightgray]360° Slam AoE (Max " + melee.maxTargets + " targets)");
            }
            if(melee.buildingDamageMultiplier != 1f){
                t.row();
                t.add("[lightgray]Building Multiplier: [white]" + Strings.autoFixed(melee.buildingDamageMultiplier * 100f, 0) + "%");
            }
            if(melee.hitStatus != null && melee.hitStatus.show){
                t.row();
                t.add("[lightgray]Applies: [white]" + melee.hitStatus.localizedName + " (" + Strings.autoFixed(melee.hitStatusDuration / 60f, 1) + "s)");
            }
        }

        @Override
        public float dps(){
            return reload > 0f ? (melee.damage * (60f / reload)) : 0f;
        }

        @Override
        protected void bullet(Unit unit, WeaponMount mount, float xOffset, float yOffset, float angleOffset, Mover mover){
            if(!unit.isAdded() || unit.dead) return;

            float weaponRotation = unit.rotation - 90f + (rotate ? mount.rotation : baseRotation);
            float mountX = unit.x + Angles.trnsx(unit.rotation - 90f, x, y);
            float mountY = unit.y + Angles.trnsy(unit.rotation - 90f, x, y);
            float originX = mountX + Angles.trnsx(weaponRotation, shootX, shootY) + xOffset;
            float originY = mountY + Angles.trnsy(weaponRotation, shootX, shootY) + yOffset;
            float strikeAngle = weaponRotation + angleOffset + 90f;

            if(strikeHandler != null){
                strikeHandler.onStrike(unit, mount, originX, originY, strikeAngle, this);
            }else{
                melee.execute(unit, originX, originY, strikeAngle);
            }
        }

        public interface JotaroStrikeHandler{
            void onStrike(Unit unit, WeaponMount mount, float originX, float originY, float angle, JotaroMeleeWeapon weapon);
        }
    }

    private static class JotaroCommandAI extends CommandAI{
        public float detectThreatRange = 136f;
        public float sprintStartEdgeDist = 36f;
        public float sprintStopEdgeDist = 24f;
        public float baseDesiredEdgeDist = 6f;
        public float standDesiredEdgeDist = 38f;
        public float lungeMinEdgeDist = 60f;
        public float lungeMaxEdgeDist = 148f;
        public float lungeCooldownDuration = 360f;
        public float lungeBurstTicks = 9f;
        public float lungeBurstSpeed = 7.4f;

        public float flankCombatMaxEdgeDist = 76f;
        public float dodgeCooldownDuration = 180f;
        public float baseDodgeTicks = 6f;
        public float baseDodgeSpeed = 6.4f;

        public boolean sprinting = false;
        public boolean standAwakened = false;
        public boolean standActiveOut = false;
        public boolean entrancePaused = false;
        public float lungeCooldown = 0f;
        public float dodgeCooldown = 0f;
        public float dashTimer = 0f;
        public float dashAngle = 0f;
        public float dashSpeed = 0f;
        public boolean activeFlankDash = false;
        public @Nullable Teamc flankTarget = null;
        public float threatAlertTimer = 0f;

        public float engageEdgeDist = 150f;
        public float bulletDodgeCooldown = 0f;
        public float retreatAmount = 0f;
        public boolean combatEngaged = false;
        private final Vec2 moveVec = new Vec2();
        private final Vec2 tmpVec = new Vec2();

        public @Nullable Cons<Unit> onDashAudio;
        public @Nullable Cons2<Unit, Vec2> onTeleportBlink;

        public void notifyThreatened(){
            threatAlertTimer = 240f;
        }

        @Override
        public void hit(Bullet bullet){
            super.hit(bullet);
            notifyThreatened();
        }

        @Override
        public Teamc findMainTarget(float x, float y, float range, boolean air, boolean ground){
            if(!unit.type.autoFindTarget && !hasStance(UnitStance.patrol) && !(targetPos == null || nearAttackTarget(unit.x, unit.y, unit.range()))){
                return null;
            }
            float scanRange = Math.max(range, threatAlertTimer > 0f ? detectThreatRange * 1.35f : detectThreatRange);
            Unit closeThreat = Units.closestEnemy(unit.team, x, y, scanRange, u -> !u.dead && !u.isFlying() && u.hittable());
            if(closeThreat != null){
                return closeThreat;
            }
            return super.findMainTarget(x, y, scanRange, false, ground);
        }

        @Override
        public Teamc findTarget(float x, float y, float range, boolean air, boolean ground){
            return !nearAttackTarget(x, y, range) ? super.findTarget(x, y, range, false, ground) : Units.isHittable(attackTarget, false, ground) ? attackTarget : null;
        }

        @Override
        public void updateTargeting(){
            if(attackTarget != null && Units.invalidateTarget(attackTarget, unit.team, unit.x, unit.y, Float.MAX_VALUE)){
                attackTarget = null;
            }
            if(attackTarget instanceof Unit u && u.isFlying() && !unit.type.targetAir){
                attackTarget = null;
            }

            if(attackTarget == null && !hasStance(UnitStance.holdFire)){
                float scanRange = threatAlertTimer > 0f ? detectThreatRange * 1.35f : detectThreatRange;
                if(targetPos == null){
                    Unit closeThreat = Units.closestEnemy(unit.team, unit.x, unit.y, scanRange, u -> !u.dead && !u.isFlying() && u.hittable());
                    if(closeThreat != null){
                        attackTarget = closeThreat;
                    }else{
                        float bScan = threatAlertTimer > 0f ? scanRange : 64f;
                        Building closeBuild = findClosestEnemyBuilding(bScan);
                        if(closeBuild != null){
                            attackTarget = closeBuild;
                        }
                    }
                }else{
                    Unit destThreat = Units.closestEnemy(unit.team, targetPos.x, targetPos.y, 96f, u -> !u.dead && !u.isFlying() && u.hittable());
                    if(destThreat != null && unit.within(destThreat, engageEdgeDist + 40f)){
                        attackTarget = destThreat;
                    }else{
                        Building destBuild = findClosestEnemyBuildingAt(targetPos.x, targetPos.y, 64f);
                        if(destBuild != null && unit.within(destBuild, engageEdgeDist + 40f)){
                            attackTarget = destBuild;
                        }
                    }
                }
            }

            super.updateTargeting();

            if(target instanceof Unit u && u.isFlying() && !unit.type.targetAir){
                target = null;
            }
        }

        @Override
        public void updateUnit(){
            lungeCooldown = Math.max(0f, lungeCooldown - Time.delta);
            dodgeCooldown = Math.max(0f, dodgeCooldown - Time.delta);
            bulletDodgeCooldown = Math.max(0f, bulletDodgeCooldown - Time.delta);
            threatAlertTimer = Math.max(0f, threatAlertTimer - Time.delta);

            if(entrancePaused || unit.hasEffect(timeStopFreeze)){
                dashTimer = 0f;
                activeFlankDash = false;
                flankTarget = null;
                sprinting = false;
                combatEngaged = false;
                unit.vel.setZero();
                stopAttacking();
                return;
            }

            JotaroRuntime rt = runtimes.get(unit.id);
            if(rt != null && rt.clashPartnerId != -1){
                sprinting = false;
                combatEngaged = true;
                stopAttacking();
                return;
            }

            boolean holdFire = hasStance(UnitStance.holdFire);
            float punchReach = (standActiveOut ? 54f : 28f) + retreatAmount;

            boolean nonCombatOrder = dashTimer <= 0f && (commandController != null
                || command == UnitCommand.enterPayloadCommand
                || command == UnitCommand.loadUnitsCommand
                || command == UnitCommand.loadBlocksCommand
                || command == UnitCommand.unloadPayloadCommand
                || isExplicitRetreatMove());

            if(nonCombatOrder || !ownsCombat()){
                combatEngaged = false;
                updateSprintFlag();
                super.updateUnit();
                applyMeleeWeaponControl(punchReach, holdFire);
                return;
            }

            combatEngaged = true;
            if(hasStance(UnitStance.pursueTarget) && attackTarget != null){
                if(targetPos == null){
                    targetPos = new Vec2(attackTarget.x(), attackTarget.y());
                }else{
                    targetPos.set(attackTarget);
                }
            }

            updateVisuals();
            boolean hadAttackTarget = attackTarget != null;
            updateTargeting();

            if(attackTarget != null && Units.invalidateTarget(attackTarget, unit.team, unit.x, unit.y, Float.MAX_VALUE)){
                attackTarget = null;
                targetPos = null;
            }else if(hadAttackTarget && attackTarget == null){
                targetPos = null;
            }

            stepDash();

            Teamc activeTarget = getCombatTarget();
            if(activeTarget == null || Units.invalidateTarget(activeTarget, unit.team, unit.x, unit.y, Float.MAX_VALUE)){
                updateSprintFlag();
                applyMeleeWeaponControl(punchReach, holdFire);
                return;
            }

            float targetRad = activeTarget instanceof Sized s ? s.hitSize() * 0.5f : 0f;
            float centerDst = unit.dst(activeTarget);
            float edgeDst = centerDst - unit.hitSize * 0.5f - targetRad;
            boolean retreating = retreatAmount > 1f;

            updateSprintFlag();

            if(dashTimer <= 0f && bulletDodgeCooldown <= 0f && !retreating){
                Bullet threat = findIncomingBullet(70f, 14f, unit.hitSize + 6f);
                if(threat != null && triggerBulletDash(threat)){
                    bulletDodgeCooldown = 70f;
                }
            }

            if(dashTimer <= 0f && dodgeCooldown <= 0f && !retreating && activeTarget instanceof Unit tu && edgeDst <= flankCombatMaxEdgeDist){
                float bearing = Angles.angle(tu.x, tu.y, unit.x, unit.y);
                float diff = signedAngleDiff(bearing, tu.rotation + 180f);
                if(Math.abs(diff) > 100f){
                    boolean ok = standAwakened ? tryTimeSkipTeleport(tu, targetRad) : triggerCombatFlankDash(tu, targetRad, Math.signum(diff));
                    if(ok) dodgeCooldown = dodgeCooldownDuration;
                }
            }

            if(dashTimer <= 0f && lungeCooldown <= 0f && !retreating && edgeDst >= lungeMinEdgeDist && edgeDst <= lungeMaxEdgeDist){
                if(standAwakened){
                    if(tryTimeSkipTeleport(activeTarget, targetRad)){
                        lungeCooldown = lungeCooldownDuration;
                    }
                }else{
                    float ang = Angles.angle(unit.x, unit.y, activeTarget.x(), activeTarget.y());
                    if(!isPathBlocked(ang, Math.min(centerDst - targetRad, 72f))){
                        dashAngle = ang;
                        dashSpeed = lungeBurstSpeed;
                        dashTimer = lungeBurstTicks;
                        activeFlankDash = false;
                        flankTarget = activeTarget;
                        lungeCooldown = lungeCooldownDuration;
                        unit.vel.trns(dashAngle, dashSpeed);
                        if(onDashAudio != null) onDashAudio.get(unit);
                    }
                }
            }

            if(dashTimer <= 0f){
                steerMagnetic(activeTarget, edgeDst);
            }
            if(dashTimer <= 0f || !activeFlankDash){
                unit.aimLook(activeTarget);
            }

            applyMeleeWeaponControl(punchReach, holdFire);
        }

        private boolean isExplicitRetreatMove(){
            if(attackTarget != null || targetPos == null || hasStance(UnitStance.patrol)) return false;
            Teamc combat = getCombatTarget();
            if(combat == null) return true;
            return !targetPos.within(combat, engageEdgeDist);
        }

        private @Nullable Teamc getCombatTarget(){
            if(attackTarget != null && !Units.invalidateTarget(attackTarget, unit.team, unit.x, unit.y, Float.MAX_VALUE)){
                return attackTarget;
            }
            if(target != null && !Units.invalidateTarget(target, unit.team, unit.x, unit.y, Float.MAX_VALUE)){
                return target;
            }
            return null;
        }

        private void applyMeleeWeaponControl(float punchReach, boolean holdFire){
            if(holdFire){
                stopAttacking();
                return;
            }

            Teamc fireTarget = null;
            Teamc active = getCombatTarget();
            if(active != null){
                float rad = active instanceof Sized s ? s.hitSize() * 0.5f : 0f;
                float edge = unit.dst(active) - unit.hitSize * 0.5f - rad;
                if(edge <= punchReach){
                    fireTarget = active;
                }
            }

            if(fireTarget == null){
                Unit close = Units.closestEnemy(unit.team, unit.x, unit.y, punchReach + 12f, u -> !u.dead && !u.isFlying() && u.hittable());
                if(close != null && unit.dst(close) - unit.hitSize * 0.5f - close.hitSize * 0.5f <= punchReach){
                    fireTarget = close;
                }else{
                    Building blocker = findClosestEnemyBuilding(punchReach);
                    if(blocker != null){
                        fireTarget = blocker;
                    }
                }
            }

            if(fireTarget != null){
                aimAndShoot(fireTarget);
            }else{
                stopAttacking();
            }
        }

        private void aimAndShoot(Teamc fireTarget){
            float tx = fireTarget.x();
            float ty = fireTarget.y();
            target = fireTarget;
            unit.aimLook(fireTarget);
            unit.controlWeapons(true, true);
            if(unit.mounts != null){
                for(WeaponMount mount : unit.mounts){
                    mount.target = fireTarget;
                    mount.aimX = tx;
                    mount.aimY = ty;
                    mount.rotate = true;
                    mount.shoot = true;
                }
            }
        }

        private static float signedAngleDiff(float from, float to){
            return Mathf.mod(to - from + 540f, 360f) - 180f;
        }

        private boolean ownsCombat(){
            if(dashTimer > 0f) return true;
            Teamc combat = getCombatTarget();
            if(combat == null) return false;
            float rad = combat instanceof Sized s ? s.hitSize() * 0.5f : 0f;
            float centerDst = unit.dst(combat);
            float edge = centerDst - unit.hitSize * 0.5f - rad;
            if(edge > (combatEngaged ? engageEdgeDist + 40f : engageEdgeDist)) return false;
            float ang = Angles.angle(unit.x, unit.y, combat.x(), combat.y());
            return !isPathBlocked(ang, Math.max(0f, Math.min(centerDst - rad, 160f)));
        }

        private void updateSprintFlag(){
            Teamc combat = getCombatTarget();
            if(combat == null){
                sprinting = false;
                return;
            }
            float rad = combat instanceof Sized s ? s.hitSize() * 0.5f : 0f;
            float edge = unit.dst(combat) - unit.hitSize * 0.5f - rad;
            float sprintStart = standActiveOut ? 56f : sprintStartEdgeDist;
            float sprintStop = standActiveOut ? 44f : sprintStopEdgeDist;
            if(!sprinting && edge >= sprintStart){
                sprinting = true;
            }else if(sprinting && edge <= sprintStop){
                sprinting = false;
            }
        }

        private void stepDash(){
            if(dashTimer <= 0f) return;
            dashTimer -= Time.delta;
            if(isPathBlocked(dashAngle, Math.max(18f, dashSpeed * 2.8f))){
                dashTimer = 0f;
                activeFlankDash = false;
                flankTarget = null;
                return;
            }
            boolean validFlank = flankTarget != null && !Units.invalidateTarget(flankTarget, unit.team, unit.x, unit.y, Float.MAX_VALUE);
            if(activeFlankDash && validFlank){
                float dirToTgt = Angles.angle(unit.x, unit.y, flankTarget.x(), flankTarget.y());
                float curveSign = signedAngleDiff(dirToTgt, dashAngle) >= 0f ? 1f : -1f;
                float tgtRad = flankTarget instanceof Sized s ? s.hitSize() * 0.5f : 0f;
                float edge = unit.dst(flankTarget) - unit.hitSize * 0.5f - tgtRad;
                if(edge < 16f){
                    dashAngle = Angles.moveToward(dashAngle, dirToTgt + curveSign * 66f, 18f * Time.delta);
                }
            }
            unit.vel.trns(dashAngle, dashSpeed);
            if(validFlank){
                unit.aimLook(flankTarget);
            }else{
                unit.rotation = dashAngle;
            }
            if(dashTimer <= 0f){
                activeFlankDash = false;
                flankTarget = null;
            }
        }

        private void steerMagnetic(Teamc target, float edgeDst){
            float toTarget = Angles.angle(unit.x, unit.y, target.x(), target.y());
            boolean standVsUnit = standActiveOut && !(target instanceof Building);
            boolean retreating = retreatAmount > 1f;
            float desiredEdge = (standVsUnit ? standDesiredEdgeDist : baseDesiredEdgeDist) + retreatAmount;
            float spd = Math.max(unit.speed(), 0.6f);

            float err = edgeDst - desiredEdge;
            float radial = 0f;
            if(Math.abs(err) > 3f){
                radial = Mathf.clamp((err - Math.signum(err) * 3f) / 36f, retreating ? -1.1f : -0.75f, 1.4f);
            }
            moveVec.trns(toTarget, radial * spd);

            if(!retreating && target instanceof Unit tu && edgeDst <= flankCombatMaxEdgeDist){
                float bearing = Angles.angle(tu.x, tu.y, unit.x, unit.y);
                float diff = signedAngleDiff(bearing, tu.rotation + 180f);
                float mag = Mathf.clamp((Math.abs(diff) - 12f) / 70f, 0f, 1f);
                if(mag > 0.01f){
                    moveVec.add(tmpVec.trns(bearing + 90f * Math.signum(diff), mag * spd * 0.85f));
                }
            }

            if(!retreating){
                Bullet threat = findIncomingBullet(110f, 20f, unit.hitSize + 10f);
                if(threat != null){
                    float bAng = threat.vel.angle();
                    float cross = Angles.trnsx(bAng, 1f) * (unit.y - threat.y) - Angles.trnsy(bAng, 1f) * (unit.x - threat.x);
                    float side = cross >= 0f ? 1f : -1f;
                    float urgency = 1f - Mathf.clamp(unit.dst(threat) / 110f);
                    moveVec.add(tmpVec.trns(bAng + side * 90f, spd * (0.6f + urgency * 0.9f)));
                }
            }

            float len = moveVec.len();
            if(len > 0.02f){
                float ang = moveVec.angle();
                float look = Math.max(18f, len * 10f);
                if(isPathBlocked(ang, look)){
                    boolean found = false;
                    float[] offs = {45f, -45f, 90f, -90f};
                    for(float off : offs){
                        if(!isPathBlocked(ang + off, look)){
                            moveVec.rotate(off).scl(0.8f);
                            found = true;
                            break;
                        }
                    }
                    if(!found) moveVec.setZero();
                }
            }

            if(moveVec.len2() < 0.0004f){
                unit.vel.scl(0.8f);
            }else{
                unit.moveAt(moveVec);
            }
        }

        private boolean triggerBulletDash(Bullet threat){
            float bAng = threat.vel.angle();
            float cross = Angles.trnsx(bAng, 1f) * (unit.y - threat.y) - Angles.trnsy(bAng, 1f) * (unit.x - threat.x);
            float side = cross >= 0f ? 1f : -1f;
            float[] angs = {bAng + side * 90f, bAng - side * 90f, bAng + side * 60f, bAng - side * 60f};
            for(float ang : angs){
                if(!isPathBlocked(ang, 30f)){
                    dashAngle = ang;
                    dashSpeed = 5.8f;
                    dashTimer = 6f;
                    activeFlankDash = false;
                    flankTarget = getCombatTarget();
                    unit.vel.trns(dashAngle, dashSpeed);
                    if(onDashAudio != null) onDashAudio.get(unit);
                    return true;
                }
            }
            return false;
        }

        private @Nullable Building findClosestEnemyBuilding(float maxEdgeDist){
            return findClosestEnemyBuildingAt(unit.x, unit.y, maxEdgeDist + unit.hitSize * 0.5f);
        }

        private @Nullable Building findClosestEnemyBuildingAt(float px, float py, float maxDist){
            Building best = null;
            float bestDst = maxDist;
            for(Team t : Team.all){
                if(t == unit.team || t.data().buildings.isEmpty()) continue;
                for(Building b : t.data().buildings){
                    if(b == null || !b.isAdded() || b.dead || !b.block.targetable) continue;
                    float dst = Mathf.dst(px, py, b.x, b.y) - b.hitSize() * 0.5f;
                    if(dst <= bestDst){
                        bestDst = dst;
                        best = b;
                    }
                }
            }
            return best;
        }

        private boolean tryTimeSkipTeleport(Teamc target, float targetRad){
            float tx = target.x();
            float ty = target.y();
            float standDist = standDesiredEdgeDist + unit.hitSize * 0.5f + targetRad;
            float targetFacing = target instanceof Unit u ? u.rotation : Angles.angle(unit.x, unit.y, tx, ty);

            float[] candidateAngles = {
                targetFacing + 180f,
                targetFacing + 145f,
                targetFacing - 145f,
                Angles.angle(tx, ty, unit.x, unit.y)
            };

            for(float ang : candidateAngles){
                float nx = tx + Angles.trnsx(ang, standDist);
                float ny = ty + Angles.trnsy(ang, standDist);
                Tile tile = Vars.world.tileWorld(nx, ny);
                if(tile != null && !tile.solid()){
                    Vec2 oldPos = new Vec2(unit.x, unit.y);
                    unit.set(nx, ny);
                    unit.vel.setZero();
                    unit.aimLook(target);
                    if(onTeleportBlink != null){
                        onTeleportBlink.get(unit, oldPos);
                    }
                    return true;
                }
            }
            return false;
        }

        private boolean triggerCombatFlankDash(Teamc target, float targetRad, float preferSign){
            float baseAng = Angles.angle(unit.x, unit.y, target.x(), target.y());
            float sizeScale = Mathf.clamp((targetRad + 10f) / 16f, 0.95f, 2.25f);
            float chosenSpeed = baseDodgeSpeed * Mathf.lerp(1f, sizeScale, 0.45f);
            float chosenTicks = baseDodgeTicks * Mathf.lerp(1f, sizeScale, 0.55f);
            float checkLen = Math.max(24f, chosenSpeed * chosenTicks * 0.9f);

            float sg = preferSign >= 0f ? 1f : -1f;
            float[] offsets = {56f * sg, -56f * sg, 78f * sg, -78f * sg, 40f * sg, -40f * sg, 96f * sg};
            for(float off : offsets){
                float ang = baseAng + off;
                if(!isPathBlocked(ang, checkLen)){
                    dashAngle = ang;
                    dashSpeed = chosenSpeed;
                    dashTimer = chosenTicks;
                    activeFlankDash = true;
                    flankTarget = target;
                    unit.vel.trns(dashAngle, dashSpeed);
                    if(onDashAudio != null) onDashAudio.get(unit);
                    return true;
                }
            }
            return false;
        }

        private void stopAttacking(){
            unit.controlWeapons(false, false);
            if(unit.mounts != null){
                for(WeaponMount mount : unit.mounts){
                    mount.shoot = false;
                }
            }
        }

        private @Nullable Bullet findIncomingBullet(float maxDist, float maxTicksAhead, float corridorHalfWidth){
            Bullet closest = null;
            float bestDist2 = maxDist * maxDist;

            for(Bullet b : Groups.bullet){
                if(b == null || !b.isAdded() || b.team == unit.team) continue;
                if(b.type.damage + b.type.splashDamage < 5f) continue;

                float spd2 = b.vel.len2();
                if(spd2 < 0.64f) continue;

                float dst2 = unit.dst2(b);
                if(dst2 > bestDist2) continue;

                if(b.type.homingPower > 0.01f && dst2 > 44f * 44f) continue;

                float spd = Mathf.sqrt(spd2);
                float maxTravel = Math.min(maxDist, spd * maxTicksAhead);
                float dirX = b.vel.x / spd;
                float dirY = b.vel.y / spd;
                float relX = unit.x - b.x;
                float relY = unit.y - b.y;
                float proj = relX * dirX + relY * dirY;
                if(proj < -8f || proj > maxTravel) continue;

                float perp = Math.abs(relX * dirY - relY * dirX);
                float hitCorridor = corridorHalfWidth + b.hitSize * 0.5f;
                if(perp <= hitCorridor){
                    bestDist2 = dst2;
                    closest = b;
                }
            }
            return closest;
        }

        private boolean isPathBlocked(float angle, float checkDist){
            for(float d = 10f; d <= checkDist; d += 8f){
                Tile tile = Vars.world.tileWorld(unit.x + Angles.trnsx(angle, d), unit.y + Angles.trnsy(angle, d));
                if(tile == null || tile.solid()) return true;
            }
            return false;
        }
    }

    private static class TimeStopZone{
        Unit owner;
        Team team;
        float x, y, radius, timer;
        boolean damageReleased = false;
        boolean audioSilencedOnce = false;
        int soundStage = 0;
        final IntFloatMap queuedDamage = new IntFloatMap();
        final IntFloatMap queuedImpulseX = new IntFloatMap();
        final IntFloatMap queuedImpulseY = new IntFloatMap();
        final ObjectFloatMap<Building> queuedBuildings = new ObjectFloatMap<>();
    }

    private static class FrozenUnit{
        Unit unit;
        float lastX, lastY, lastRot, lockedHealth;
        float[] savedReloads;
    }

    private static class FrozenBullet{
        Bullet bullet;
        final Vec2 savedVel = new Vec2();
        float lastX, lastY, lastTime;
    }

    private static class ShakenUnit{
        Unit unit;
        float timer;
        float intensity;
        float lastOffX = 0f;
        float lastOffY = 0f;
    }

    private static class CutsceneDuel{
        Unit jotaro;
        Unit victim;
        JotaroRuntime rt;
        float initialPushAngle;
        float pushAngle;
        float lockedVictimHealth;
        float realSec = 0f;
        long lastNano = 0L;
        float barrageTick = 0f;
        float knockSpeed = 0f;
        float launchAngle = 0f;
        float launchSpeed = 0f;
        boolean teleportedBehind = false;
        boolean teleportedFront = false;
    }

    private static class JotaroRuntime{
        int comboStep = 0;
        float comboIdleTimer = 0f;
        float comboRecoveryTimer = 0f;
        float healTimer = 0f;

        boolean inhaleActive = false;
        float inhaleTimer = 0f;
        float inhaleCooldown = 0f;
        float inhaleAngle = 0f;

        int oraCharge = 0;
        boolean oraActive = false;
        int clashPartnerId = -1;
        float oraRetreat = 0f;
        boolean oraSoundToggle = false;
        float oraTimer = 0f;
        float oraTickTimer = 0f;
        float oraCooldown = 0f;
        float oraVanishDelay = 0f;

        boolean standAwakened = false;
        float standEntranceAnim = 0f;
        float entranceTimer = 0f;
        float entranceRingTimer = 0f;
        float standPunchBob = 0f;
        float bulletCatchGrace = 0f;

        int timeStopHits = 0;
        float timeStopCooldown = 0f;
        float timeStopActiveTimer = 0f;
        float tsStamina = TIME_STOP_STAMINA_MAX;
        float clockVisualTimer = 0f;
        float clockHandAngle = 0f;
        float clockOriginX = 0f;
        float clockOriginY = 0f;

        int ultimateM1Count = 0;
        int barrageUltTick = 0;
        boolean ultimateReady = false;
        boolean cutsceneActive = false;
        boolean cutsceneShowStand = false;
        boolean cutsceneGoldenAura = false;
        float cutsceneStandX = 0f;
        float cutsceneStandY = 0f;
        float cutsceneStandRot = 0f;

        float resolveCooldown = 0f;
        float invulnTimer = 0f;
        boolean resolveTriggeredBelow = false;
    }
}
