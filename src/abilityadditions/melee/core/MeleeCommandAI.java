package abilityadditions.melee.core;

import arc.func.*;
import arc.math.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.*;
import mindustry.ai.*;
import mindustry.ai.types.*;
import mindustry.entities.*;
import mindustry.entities.units.*;
import mindustry.game.*;
import mindustry.gen.*;
import mindustry.world.*;
import mindustry.world.blocks.defense.*;

public class MeleeCommandAI extends CommandAI{

    public float viewRange = 160f;
    public float meleeEdgeReach = 14f;
    public float desiredEdgeDist = 4.5f;
    public float tooCloseEdgeDist = 2.5f;

    public float walkStartEdgeDist = 86f;
    public float sprintResumeEdgeDist = 102f;

    public float lungeMinEdgeDist = 34f;
    public float lungeMaxEdgeDist = 66f;
    public float lungeCooldownDuration = 240f;
    public float lungeBurstTicks = 8f;
    public float lungeBurstSpeed = 4.2f;

    public float zigzagSpeed = 0.22f;
    public float spacingImperfection = 1.4f;

    public boolean canSprint = true;
    public boolean canLunge = true;
    public boolean canZigzag = false;
    public boolean marchEnemyCore = true;
    public boolean combatPaused = false;
    public boolean sightEvasion = false;

    public boolean sprinting = false;
    public float lungeCooldown = 0f;
    public float dashTimer = 0f;
    public float dashSpeed = 0f;
    public float dashAngle = 0f;

    protected float threatAlertTimer = 0f;
    protected float retargetTimer = 0f;
    protected float reactionTimer = 0f;
    protected float evadeCooldown = 0f;
    protected float evadeReactTimer = 0f;
    protected float bulletScanTimer = 0f;
    protected float pendingEvadeAngle = 0f;
    protected boolean hasPendingEvade = false;
    protected float moveStuckTimer = 0f;
    protected float contactScanTimer = 0f;
    protected @Nullable Teamc cachedContactTarget;
    protected float clearPathTimer = 0f;
    protected boolean cachedClearPath = false;
    protected float blockerScanTimer = 0f;
    protected float retreatScanTimer = 0f;
    protected boolean retreatHasDanger = false;
    protected float smoothRetreatAngle = 0f;
    protected boolean retreatInit = false;

    /** Building the unit committed to because it was in the way (survives retargeting for a short time). */
    protected @Nullable Building lockedBlocker;
    protected float blockerLockUntil = 0f;
    protected float stuckBlockerTimer = 0f;
    /** A locked building that could not be reached in time is ignored for a while so the unit does not retry it forever. */
    protected @Nullable Building ignoredBlocker;
    protected float ignoreUntil = 0f;

    /** Enemy buildings within this EDGE distance are attacked first (before returning to the main target). Melee reach is much smaller than viewRange. */
    public float nearBuildingEdgeDist = 40f;
    public boolean debugBlockers = false;

    protected float cachedRadialPush = 0f;
    protected int zigzagDir = 1;
    protected float zigzagSwitchTimer = 0f;
    protected float wobblePhase = 0f;
    protected boolean lungeStrikeFired = false;
    protected boolean playerMoveOrder = false;
    protected boolean playerAttackOrder = false;
    protected @Nullable Cons2<Unit, Float> activeDashArrive;

    // Reusable scratch fields to avoid per-tick heap allocations on mobile
    private @Nullable Building tmpBestBuild;
    private float tmpBestBuildScore;
    private @Nullable Bullet tmpDangerBullet;
    private float tmpDangerDist;
    private float tmpScanMaxEdge;
    private boolean tmpScanDeprioWalls;

    // Predicates/consumers created once instead of a new lambda on every scan.
    private final Boolf<Building> enemyBuildPred = b -> b.team != unit.team && b.block.targetable && !b.dead;
    private final Cons<Building> bestBuildCons = b -> {
        float edgeDst = edgeDistTo(b);
        if(edgeDst > tmpScanMaxEdge) return;
        float score = edgeDst;
        if(tmpScanDeprioWalls && b.block instanceof Wall) score += 95f;
        if(score < tmpBestBuildScore){
            tmpBestBuildScore = score;
            tmpBestBuild = b;
        }
    };
    protected final Boolf<Unit> validTargetPred = u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable();
    protected final Boolf<Unit> meleeContactPred = u -> validTargetPred.get(u) && edgeDistTo(u) <= meleeEdgeReach;

    public @Nullable Cons<Unit> onLungeStart;
    public @Nullable Cons2<Unit, Float> onLungeStrike;
    public @Nullable Boolf<Unit> canDashCheck;
    public @Nullable Boolf<Unit> canSprintCheck;
    public @Nullable Boolf<Unit> retreatCheck;

    public static class Profile{
        public float viewRange = 160f;
        public float meleeEdgeReach = 14f;
        public float desiredEdgeDist = 4.5f;
        public float tooCloseEdgeDist = 2.5f;
        public float walkStartEdgeDist = 86f;
        public float sprintResumeEdgeDist = 102f;
        public float lungeMinEdgeDist = 34f;
        public float lungeMaxEdgeDist = 66f;
        public float lungeCooldownDuration = 240f;
        public float lungeBurstTicks = 8f;
        public float lungeBurstSpeed = 4.2f;
        public float zigzagSpeed = 0.22f;
        public float spacingImperfection = 1.4f;
        public boolean canSprint = true;
        public boolean canLunge = true;
        public boolean canZigzag = false;
        public boolean marchEnemyCore = true;
        public boolean sightEvasion = false;
        public @Nullable Cons<Unit> onLungeStart;
        public @Nullable Cons2<Unit, Float> onLungeStrike;
        public @Nullable Boolf<Unit> canDashCheck;
        public @Nullable Boolf<Unit> canSprintCheck;
        public @Nullable Boolf<Unit> retreatCheck;
    }

    public MeleeCommandAI(){
        zigzagDir = Mathf.chance(0.5f) ? 1 : -1;
        zigzagSwitchTimer = pickRandomZigzagTime();
        wobblePhase = Mathf.random(Mathf.PI2);
        retargetTimer = Mathf.random(14f);
        reactionTimer = Mathf.random(8f);
        bulletScanTimer = Mathf.random(4f);
        contactScanTimer = Mathf.random(4f);
        clearPathTimer = Mathf.random(6f);
        blockerScanTimer = Mathf.random(5f);
        retreatScanTimer = Mathf.random(6f);
    }

    public MeleeCommandAI(Profile p){
        this();
        applyProfile(p);
    }

    public void applyProfile(Profile p){
        if(p == null) return;
        this.viewRange = p.viewRange;
        this.meleeEdgeReach = p.meleeEdgeReach;
        this.desiredEdgeDist = p.desiredEdgeDist;
        this.tooCloseEdgeDist = p.tooCloseEdgeDist;
        this.walkStartEdgeDist = p.walkStartEdgeDist;
        this.sprintResumeEdgeDist = p.sprintResumeEdgeDist;
        this.lungeMinEdgeDist = p.lungeMinEdgeDist;
        this.lungeMaxEdgeDist = p.lungeMaxEdgeDist;
        this.lungeCooldownDuration = p.lungeCooldownDuration;
        this.lungeBurstTicks = p.lungeBurstTicks;
        this.lungeBurstSpeed = p.lungeBurstSpeed;
        this.zigzagSpeed = p.zigzagSpeed;
        this.spacingImperfection = p.spacingImperfection;
        this.canSprint = p.canSprint;
        this.canLunge = p.canLunge;
        this.canZigzag = p.canZigzag;
        this.marchEnemyCore = p.marchEnemyCore;
        this.sightEvasion = p.sightEvasion;
        this.onLungeStart = p.onLungeStart;
        this.onLungeStrike = p.onLungeStrike;
        this.canDashCheck = p.canDashCheck;
        this.canSprintCheck = p.canSprintCheck;
        this.retreatCheck = p.retreatCheck;
    }

    public void triggerCustomDash(float angle, float speed, float ticks, @Nullable Cons2<Unit, Float> onArrive){
        if(isPathBlocked(angle, 10f)){
            if(onArrive != null) onArrive.get(unit, angle);
            return;
        }
        this.dashAngle = angle;
        this.dashSpeed = speed;
        this.dashTimer = ticks;
        this.lungeStrikeFired = false;
        this.activeDashArrive = onArrive;
        this.sprinting = false;
        unit.vel.trns(angle, speed);
        unit.lookAt(angle);
    }

    private float pickRandomZigzagTime(){
        int pick = Mathf.random(2);
        return pick == 0 ? 150f : (pick == 1 ? 210f : 270f);
    }

    public void notifyThreatened(){
        threatAlertTimer = 240f;
    }

    protected boolean canDashRightNow(){
        return canDashCheck == null || canDashCheck.get(unit);
    }

    protected boolean canSprintRightNow(){
        return canSprint && (canSprintCheck == null || canSprintCheck.get(unit));
    }

    protected boolean isStunned(){
        float minSpd = unit.type.speed * 0.15f;
        return unit.speed() < minSpd;
    }

    protected boolean isTargetInvalid(Teamc target){
        return target == null
            || !target.isAdded()
            || (target instanceof Healthc h && h.dead())
            || (target instanceof Unit u && u.isFlying() && !unit.type.targetAir);
    }

    protected float edgeDistTo(Teamc target){
        if(target instanceof Building b){
            float hs = b.block.size * Vars.tilesize * 0.5f;
            float dx = Math.max(0f, Math.abs(unit.x - b.x) - hs);
            float dy = Math.max(0f, Math.abs(unit.y - b.y) - hs);
            return Math.max(0f, Mathf.sqrt(dx * dx + dy * dy) - unit.hitSize * 0.5f);
        }
        float tr = target instanceof Sized s ? s.hitSize() * 0.5f : 4f;
        return Math.max(0f, unit.dst(target) - unit.hitSize * 0.5f - tr);
    }

    /** Commit to a building that is in the way. updateTargeting keeps it for ~1.5 s so the view-range scan cannot flip back to the far target. */
    protected void lockBlocker(Building b){
        lockedBlocker = b;
        blockerLockUntil = Time.time + 90f;
        attackTarget = b;
        if(debugBlockers) Log.info("[MeleeAI] lock @ at edge @", b.block.name, edgeDistTo(b));
    }

    protected boolean keepBlockerLock(){
        if(lockedBlocker == null) return false;
        if(isTargetInvalid(lockedBlocker)){
            lockedBlocker = null;
            return false;
        }
        float e = edgeDistTo(lockedBlocker);
        if(e <= meleeEdgeReach + 2f){
            //in contact and hitting it: stay on it until it is destroyed (big walls take longer than the timer)
            blockerLockUntil = Time.time + 90f;
        }else if(Time.time > blockerLockUntil || e > Math.max(nearBuildingEdgeDist, meleeEdgeReach + 28f) + 14f){
            if(debugBlockers) Log.info("[MeleeAI] gave up @ at edge @", lockedBlocker.block.name, e);
            ignoredBlocker = lockedBlocker;
            ignoreUntil = Time.time + 240f;
            lockedBlocker = null;
            return false;
        }
        attackTarget = lockedBlocker;
        return true;
    }

    /** Building in the way: first along the line of travel, then anything within melee reach, then a wider ring (view range is NOT used here). */
    protected @Nullable Building findStuckBlocker(float angle, float centerDst){
        Building b = findBlockingEnemyBuilding(angle, Math.min(centerDst, meleeEdgeReach + 24f));
        if(b == null) b = findBestEnemyBuilding(meleeEdgeReach + 12f, false);
        if(b == null) b = findBestEnemyBuilding(meleeEdgeReach + 28f, false);
        return b;
    }

    /** While moving toward a target: if barely moving for ~10 ticks, lock onto whatever is blocking. */
    protected void trackStuckBlocker(float angle, float centerDst){
        float slowSpd = unit.type.speed * 0.28f;
        if(unit.vel.len2() >= slowSpd * slowSpd){
            stuckBlockerTimer = 0f;
            return;
        }
        stuckBlockerTimer += Time.delta;
        if(stuckBlockerTimer < 10f) return;
        stuckBlockerTimer = 0f;
        Building blocker = findStuckBlocker(angle, centerDst);
        if(blocker != null && blocker != attackTarget){
            lockBlocker(blocker);
            cachedClearPath = !isPathBlockedTo(blocker, unit.angleTo(blocker), unit.dst(blocker));
        }
    }

    @Override
    public void commandPosition(Vec2 pos){
        playerMoveOrder = true;
        playerAttackOrder = false;
        moveStuckTimer = 0f;
        super.commandPosition(pos);
    }

    @Override
    public void commandTarget(Teamc moveTo, boolean stopAtTarget){
        playerMoveOrder = false;
        playerAttackOrder = moveTo != null;
        super.commandTarget(moveTo, stopAtTarget);
    }

    @Override
    public void updateTargeting(){
        super.updateTargeting();

        if(targetPos == null){
            playerMoveOrder = false;
            moveStuckTimer = 0f;
        }else if(playerMoveOrder){
            if(unit.within(targetPos, 12f)){
                playerMoveOrder = false;
                moveStuckTimer = 0f;
            }else{
                float slowSpd = unit.type.speed * 0.25f;
                if(unit.vel.len2() < slowSpd * slowSpd){
                    moveStuckTimer += Time.delta;
                    if(moveStuckTimer >= 12f){
                        Building blocker = findBlockingEnemyBuilding(unit.angleTo(targetPos), meleeEdgeReach + 24f);
                        if(blocker == null) blocker = findBestEnemyBuilding(meleeEdgeReach + 8f, false);
                        if(blocker != null){
                            playerMoveOrder = false;
                            lockBlocker(blocker);
                            moveStuckTimer = 0f;
                        }else if(unit.within(targetPos, 36f) && moveStuckTimer >= 28f){
                            playerMoveOrder = false;
                            targetPos = null;
                            moveStuckTimer = 0f;
                        }
                    }
                }else{
                    moveStuckTimer = 0f;
                }
            }
        }

        if(playerMoveOrder && targetPos != null){
            attackTarget = null;
            return;
        }

        if(retreatCheck != null && retreatCheck.get(unit)){
            attackTarget = null;
            return;
        }

        if(isTargetInvalid(attackTarget)){
            attackTarget = null;
            playerAttackOrder = false;
        }

        if(attackTarget != null && !playerAttackOrder){
            float maxChase = threatAlertTimer > 0f ? viewRange * 1.65f : viewRange * 1.45f;
            if(!unit.within(attackTarget, maxChase)){
                attackTarget = null;
            }
        }

        if(!playerAttackOrder && keepBlockerLock()) return;

        retargetTimer -= Time.delta;
        if(retargetTimer > 0f || hasStance(UnitStance.holdFire)) return;
        retargetTimer = 12f;

        if(attackTarget == null){
            float scanRange = threatAlertTimer > 0f ? viewRange * 1.25f : viewRange;
            Building touching = findBestEnemyBuilding(meleeEdgeReach + 6f, false);
            Unit closest = Units.closestEnemy(unit.team, unit.x, unit.y, scanRange, validTargetPred);

            if(closest != null && touching != null){
                attackTarget = edgeDistTo(closest) <= edgeDistTo(touching) + 4f ? closest : touching;
                return;
            }
            if(closest != null){
                attackTarget = closest;
                return;
            }
            if(touching != null){
                attackTarget = touching;
                return;
            }

            Building build = findBestEnemyBuilding(scanRange, true);
            if(build != null){
                Building blocker = findBlockingEnemyBuilding(unit.angleTo(build), Math.min(unit.dst(build), 96f));
                attackTarget = blocker != null ? blocker : build;
            }
            return;
        }

        if(!playerAttackOrder){
            float curEdge = edgeDistTo(attackTarget);
            if(curEdge > meleeEdgeReach + 4f && !(attackTarget instanceof Building b && b.block instanceof Wall)){
                Building blocker = findBlockingEnemyBuilding(unit.angleTo(attackTarget), Math.min(unit.dst(attackTarget), 96f));
                if(blocker != null && blocker != attackTarget){
                    lockBlocker(blocker);
                    return;
                }
            }
            if(curEdge > meleeEdgeReach + 16f){
                Unit closerUnit = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange * 0.7f, validTargetPred);
                if(closerUnit != null && closerUnit != attackTarget){
                    float newEdge = edgeDistTo(closerUnit);
                    if(newEdge <= meleeEdgeReach + 16f || newEdge < curEdge * 0.55f){
                        attackTarget = closerUnit;
                    }
                }
            }
        }
    }

    @Override
    public void updateUnit(){
        lungeCooldown = Math.max(0f, lungeCooldown - Time.delta);
        evadeCooldown = Math.max(0f, evadeCooldown - Time.delta);
        threatAlertTimer = Math.max(0f, threatAlertTimer - Time.delta);
        contactScanTimer -= Time.delta;
        clearPathTimer -= Time.delta;
        blockerScanTimer -= Time.delta;
        wobblePhase += Time.delta * 0.045f;

        if(attackTarget != null && isTargetInvalid(attackTarget)){
            attackTarget = null;
            playerAttackOrder = false;
            stopAttacking();
        }

        boolean holdFire = hasStance(UnitStance.holdFire);
        boolean aiMarching = marchEnemyCore && !unit.isPlayer() && unit.team.isAI();

        if(targetPos == null){
            playerMoveOrder = false;
        }else if(playerMoveOrder && unit.within(targetPos, 12f)){
            playerMoveOrder = false;
        }

        if(playerMoveOrder && targetPos != null){
            attackTarget = null;
            dashTimer = 0f;
            activeDashArrive = null;
            hasPendingEvade = false;
            super.updateUnit();
            float sprintSpd = unit.type.speed * 0.35f;
            sprinting = canSprintRightNow() && unit.vel.len2() > sprintSpd * sprintSpd;
            stopAttacking();
            return;
        }

        if(combatPaused){
            dashTimer = 0f;
            activeDashArrive = null;
            hasPendingEvade = false;
            sprinting = false;
            unit.vel.scl(0.6f);
            if(attackTarget != null) unit.lookAt(attackTarget);
            stopAttacking();
            return;
        }

        if(updateDash(holdFire)) return;

        if(updateRetreat(true)) return;

        if(sightEvasion && trySightEvasion()){
            return;
        }

        Teamc strikeTarget = findMeleeStrikeTarget(holdFire);

        if(attackTarget == null){
            if(aiMarching && targetPos == null){
                updateVisuals();
                updateTargeting();

                if(attackTarget == null){
                    Building core = unit.closestEnemyCore();
                    if(core != null && !holdFire && edgeDistTo(core) <= viewRange){
                        Building blocker = findBlockingEnemyBuilding(unit.angleTo(core), Math.min(unit.dst(core), 96f));
                        attackTarget = blocker != null ? blocker : core;
                    }else{
                        pathfind(Pathfinder.fieldCore);
                        if(strikeTarget == null) faceSmoothMovement();
                    }
                }
            }else{
                super.updateUnit();
            }

            boolean hasMoveGoal = (targetPos != null && !unit.within(targetPos, 12f)) || aiMarching;
            float sprintSpd = unit.type.speed * 0.45f;
            sprinting = canSprintRightNow() && (hasMoveGoal || unit.vel.len2() > sprintSpd * sprintSpd);
            if(strikeTarget != null) aimAndStrike(strikeTarget);
            else stopAttacking();
            return;
        }

        float centerDst = unit.dst(attackTarget);
        float edgeDst = edgeDistTo(attackTarget);
        float aimAngle = unit.angleTo(attackTarget);

        if(canSprintRightNow()){
            if(sprinting){
                if(edgeDst <= walkStartEdgeDist) sprinting = false;
            }else if(edgeDst >= sprintResumeEdgeDist){
                sprinting = true;
            }
        }else{
            sprinting = false;
        }

        float minLunge = attackTarget instanceof Building ? Math.min(lungeMinEdgeDist, 22f) : lungeMinEdgeDist;
        if(canLunge && canDashRightNow() && !isStunned() && lungeCooldown <= 0f && edgeDst >= minLunge && edgeDst <= lungeMaxEdgeDist){
            if(!isPathBlockedTo(attackTarget, aimAngle, Math.min(centerDst, lungeBurstSpeed * lungeBurstTicks))){
                dashAngle = aimAngle;
                dashSpeed = lungeBurstSpeed;
                dashTimer = lungeBurstTicks;
                lungeCooldown = lungeCooldownDuration;
                lungeStrikeFired = false;
                activeDashArrive = null;
                sprinting = false;
                unit.vel.trns(dashAngle, dashSpeed);
                unit.lookAt(dashAngle);
                if(onLungeStart != null) onLungeStart.get(unit);
                updateMeleeStrike(holdFire, false);
                return;
            }
        }

        if(edgeDst > meleeEdgeReach + 4f){
            if(clearPathTimer <= 0f){
                clearPathTimer = 6f;
                cachedClearPath = centerDst <= 110f && !isPathBlockedTo(attackTarget, aimAngle, centerDst);
            }

            if(cachedClearPath || (lockedBlocker != null && attackTarget == lockedBlocker)){
                updateVisuals();
                updateTargeting();
                if(attackTarget != null){
                    unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                    if(strikeTarget == null) unit.lookAt(aimAngle);
                    trackStuckBlocker(aimAngle, centerDst);
                }
            }else{
                super.updateUnit();
                if(!isTargetInvalid(attackTarget)){
                    float slowSpd = unit.type.speed * 0.28f;
                    if(unit.vel.len2() < slowSpd * slowSpd){
                        if(blockerScanTimer <= 0f){
                            blockerScanTimer = 5f;
                            Building blocker = findBlockingEnemyBuilding(aimAngle, Math.min(centerDst, meleeEdgeReach + 30f));
                            if(blocker == null) blocker = findBestEnemyBuilding(meleeEdgeReach + 10f, false);
                            if(blocker != null && blocker != attackTarget){
                                lockBlocker(blocker);
                                cachedClearPath = !isPathBlockedTo(blocker, unit.angleTo(blocker), unit.dst(blocker));
                            }
                        }
                        if(!isPathBlockedTo(attackTarget, aimAngle, 12f)){
                            unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                            if(strikeTarget == null) unit.lookAt(aimAngle);
                        }
                    }
                }
            }
        }else{
            updateVisuals();
            updateTargeting();

            if(attackTarget == null){
                if(strikeTarget != null) aimAndStrike(strikeTarget);
                else stopAttacking();
                return;
            }

            float organicHold = Math.max(2.5f, desiredEdgeDist + Mathf.sin(wobblePhase) * spacingImperfection);
            float comfortLow = Math.max(2f, tooCloseEdgeDist);
            float comfortHigh = organicHold + 3.5f;

            reactionTimer -= Time.delta;
            if(reactionTimer <= 0f){
                reactionTimer = Mathf.random(9f, 14f);
                if(edgeDst < comfortLow) cachedRadialPush = -Mathf.clamp((comfortLow - edgeDst) / 4f + 0.30f, 0.30f, 0.75f);
                else if(edgeDst > comfortHigh) cachedRadialPush = Mathf.clamp((edgeDst - comfortHigh) / 7f + 0.25f, 0.25f, 0.85f);
                else cachedRadialPush = 0f;
            }

            if(strikeTarget == null) unit.lookAt(aimAngle);
            Tmp.v1.setZero();

            if(attackTarget instanceof Unit && canZigzag && zigzagSpeed > 0.01f){
                zigzagSwitchTimer -= Time.delta;
                if(zigzagSwitchTimer <= 0f){
                    zigzagDir = -zigzagDir;
                    zigzagSwitchTimer = pickRandomZigzagTime();
                }

                float sideAng = aimAngle + 90f * zigzagDir;
                if(isPathBlocked(sideAng, 12f)){
                    zigzagDir = -zigzagDir;
                    sideAng = aimAngle + 90f * zigzagDir;
                }
                if(!isPathBlocked(sideAng, 10f)) Tmp.v1.add(Tmp.v2.trns(sideAng, zigzagSpeed * unit.speed()));
            }

            if(Math.abs(cachedRadialPush) > 0.01f){
                float radAng = cachedRadialPush > 0f ? aimAngle : aimAngle + 180f;
                if(!isPathBlocked(radAng, 10f)) Tmp.v1.add(Tmp.v2.trns(radAng, Math.abs(cachedRadialPush) * unit.speed()));
            }

            unit.movePref(Tmp.v1.len2() > 0.0001f ? Tmp.v1.limit(unit.speed()) : Vec2.ZERO);
        }

        if(strikeTarget != null) aimAndStrike(strikeTarget);
        else stopAttacking();
    }

    /** Lunge/dash step. Returns true while a dash is running (caller must stop its own update). */
    protected boolean updateDash(boolean holdFire){
        if(dashTimer > 0f){
            if(isStunned()){
                dashTimer = 0f;
                activeDashArrive = null;
                unit.vel.scl(0.2f);
                stopAttacking();
                return true;
            }

            dashTimer = Math.max(0f, dashTimer - Time.delta);
            if(activeDashArrive == null && !isTargetInvalid(attackTarget)){
                dashAngle = Angles.moveToward(dashAngle, unit.angleTo(attackTarget), 3.2f * Time.delta);
            }

            boolean reachedDesired = attackTarget != null && edgeDistTo(attackTarget) <= desiredEdgeDist + 2f;
            if(reachedDesired || isPathBlockedTo(attackTarget, dashAngle, 10f)){
                dashTimer = 0f;
                unit.vel.scl(0.30f);
            }else{
                unit.vel.trns(dashAngle, dashSpeed);
                unit.lookAt(dashAngle);
            }

            if(!lungeStrikeFired){
                boolean hitRange = attackTarget != null
                    ? (edgeDistTo(attackTarget) <= meleeEdgeReach || (dashTimer <= 0.5f && edgeDistTo(attackTarget) <= meleeEdgeReach + 6f))
                    : dashTimer <= 0.5f;
                if(hitRange){
                    lungeStrikeFired = true;
                    if(activeDashArrive != null){
                        Cons2<Unit, Float> cb = activeDashArrive;
                        activeDashArrive = null;
                        cb.get(unit, dashAngle);
                    }else if(onLungeStrike != null){
                        onLungeStrike.get(unit, dashAngle);
                    }
                }
            }

            updateMeleeStrike(holdFire, false);
            return true;
        }
        return false;
    }

    /** Retreat step. Returns true while retreating (caller must stop its own update). */
    protected boolean updateRetreat(boolean refreshVisuals){
        if(retreatCheck != null && retreatCheck.get(unit)){
            attackTarget = null;
            sprinting = false;
            hasPendingEvade = false;
            stopAttacking();
            if(refreshVisuals) updateVisuals();

            retreatScanTimer -= Time.delta;
            if(retreatScanTimer <= 0f){
                retreatScanTimer = 6f;
                Tmp.v2.setZero();
                Units.nearbyEnemies(unit.team, unit.x - viewRange, unit.y - viewRange, viewRange * 2f, viewRange * 2f, u -> {
                    if(u.dead || !u.hittable()) return;
                    float d = Math.max(12f, unit.dst(u));
                    float away = u.angleTo(unit);
                    Tmp.v2.add(Angles.trnsx(away, viewRange / d), Angles.trnsy(away, viewRange / d));
                });

                retreatHasDanger = Tmp.v2.len2() > 0.001f;
                if(retreatHasDanger){
                    float desiredAway = Tmp.v2.angle();
                    smoothRetreatAngle = !retreatInit ? desiredAway : Angles.moveToward(smoothRetreatAngle, desiredAway, 24f);
                    retreatInit = true;
                }else{
                    retreatInit = false;
                }
            }

            if(retreatHasDanger){
                float moveAng = smoothRetreatAngle;
                if(isPathBlocked(moveAng, 14f)){
                    moveAng = !isPathBlocked(moveAng + 55f, 14f) ? moveAng + 55f : moveAng - 55f;
                }
                if(!isPathBlocked(moveAng, 10f)){
                    unit.movePref(Tmp.v1.trns(moveAng, unit.speed()));
                    unit.lookAt(Angles.moveToward(unit.rotation, moveAng, 6f * Time.delta));
                }else{
                    unit.movePref(Vec2.ZERO);
                }
            }else{
                Building core = unit.closestCore();
                if(core != null && !unit.within(core, 56f)){
                    moveTo(core, 40f);
                    faceSmoothMovement();
                }else{
                    unit.movePref(Vec2.ZERO);
                }
            }
            return true;
        }
        retreatInit = false;
        return false;
    }

    protected @Nullable Teamc findMeleeStrikeTarget(boolean holdFire){
        if(holdFire){
            cachedContactTarget = null;
            return null;
        }

        if(contactScanTimer <= 0f){
            contactScanTimer = 3f;
            cachedContactTarget = null;

            Unit closeUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 12f,
                meleeContactPred);
            Building closeBuild = findBestEnemyBuilding(meleeEdgeReach + 2f, false);

            if(closeUnit != null && closeBuild != null){
                cachedContactTarget = edgeDistTo(closeUnit) <= edgeDistTo(closeBuild) + 2f ? closeUnit : closeBuild;
            }else if(closeUnit != null){
                cachedContactTarget = closeUnit;
            }else if(closeBuild != null){
                cachedContactTarget = closeBuild;
            }
        }

        if(cachedContactTarget != null && !isTargetInvalid(cachedContactTarget) && edgeDistTo(cachedContactTarget) <= meleeEdgeReach + 2f){
            return cachedContactTarget;
        }

        if(!isTargetInvalid(attackTarget) && edgeDistTo(attackTarget) <= meleeEdgeReach){
            return attackTarget;
        }

        return null;
    }

    protected @Nullable Teamc updateMeleeStrike(boolean holdFire, boolean applyNow){
        Teamc target = findMeleeStrikeTarget(holdFire);
        if(target != null){
            if(applyNow) aimAndStrike(target);
            return target;
        }
        if(applyNow) stopAttacking();
        return null;
    }

    protected void faceSmoothMovement(){
        float turnMin = unit.type.speed * 0.28f;
        if(unit.vel.len2() > turnMin * turnMin){
            float velAng = unit.vel.angle();
            if(Angles.angleDist(unit.rotation, velAng) > 6f){
                unit.lookAt(Angles.moveToward(unit.rotation, velAng, 4.5f * Time.delta));
            }
        }
    }

    protected boolean trySightEvasion(){
        if(hasPendingEvade){
            evadeReactTimer -= Time.delta;
            if(evadeReactTimer <= 0f){
                hasPendingEvade = false;
                if(canDashRightNow() && !isStunned() && !isPathBlocked(pendingEvadeAngle, 14f)){
                    evadeCooldown = 108f;
                    triggerCustomDash(pendingEvadeAngle, 4.7f, 5f, null);
                    return true;
                }else if(!isPathBlocked(pendingEvadeAngle, 10f)){
                    evadeCooldown = 42f;
                    unit.movePref(Tmp.v1.trns(pendingEvadeAngle, unit.speed()));
                    return true;
                }
            }
            return false;
        }

        if(evadeCooldown > 0f) return false;

        bulletScanTimer -= Time.delta;
        if(bulletScanTimer > 0f) return false;
        bulletScanTimer = 4f;

        tmpDangerBullet = null;
        tmpDangerDist = 66f;
        Groups.bullet.intersect(unit.x - 66f, unit.y - 66f, 132f, 132f, b -> {
            if(b.team == unit.team || b.type == null || b.type.damage <= 0f) return;
            if(Angles.angleDist(unit.rotation, unit.angleTo(b)) > 75f) return;
            if(Angles.angleDist(b.vel.angle(), b.angleTo(unit)) > 34f) return;
            float d = unit.dst(b);
            if(d < tmpDangerDist){
                tmpDangerDist = d;
                tmpDangerBullet = b;
            }
        });

        if(tmpDangerBullet != null){
            float bVelAng = tmpDangerBullet.vel.angle();
            float left = bVelAng + 90f, right = bVelAng - 90f;
            float chosen = !isPathBlocked(left, 16f) ? left : (!isPathBlocked(right, 16f) ? right : unit.rotation + 180f);
            pendingEvadeAngle = chosen + Mathf.range(18f);
            evadeReactTimer = Mathf.random(10f, 16f);
            hasPendingEvade = true;
        }
        return false;
    }

    protected void aimAndStrike(Teamc target){
        if(isTargetInvalid(target)){
            stopAttacking();
            return;
        }
        unit.lookAt(target);
        unit.aim(target.getX(), target.getY());
        unit.controlWeapons(true, true);
        if(unit.mounts != null){
            for(WeaponMount m : unit.mounts){
                m.aimX = target.getX();
                m.aimY = target.getY();
                m.shoot = true;
            }
        }
    }

    protected void stopAttacking(){
        unit.controlWeapons(false, false);
        if(unit.mounts != null){
            for(WeaponMount m : unit.mounts){
                m.shoot = false;
            }
        }
    }

    protected @Nullable Building findBestEnemyBuilding(float maxEdgeDist, boolean deprioritizeWalls){
        if(Vars.indexer == null) return null;
        tmpBestBuild = null;
        tmpBestBuildScore = Float.MAX_VALUE;
        tmpScanMaxEdge = maxEdgeDist;
        tmpScanDeprioWalls = deprioritizeWalls;
        float scanR = maxEdgeDist + unit.hitSize * 0.5f + 24f;
        Vars.indexer.eachBlock(null, unit.x, unit.y, scanR, enemyBuildPred, bestBuildCons);
        return tmpBestBuild;
    }

    protected @Nullable Building findBlockingEnemyBuilding(float angle, float checkDist){
        if(Vars.world == null) return null;
        float cos = Mathf.cosDeg(angle);
        float sin = Mathf.sinDeg(angle);
        for(float d = 8f; d <= checkDist; d += 8f){
            Tile t = Vars.world.tileWorld(unit.x + cos * d, unit.y + sin * d);
            if(t == null) return null;
            if(t.solid()){
                Building b = t.build;
                if(b != null && b.team != unit.team && b.block.targetable && !b.dead){
                    return b;
                }
                return null;
            }
        }
        return null;
    }

    protected boolean isPathBlockedTo(@Nullable Teamc target, float angle, float checkDist){
        if(Vars.world == null) return false;
        float maxD = target instanceof Building ? Math.max(0f, checkDist - 2f) : checkDist;
        float cos = Mathf.cosDeg(angle);
        float sin = Mathf.sinDeg(angle);
        for(float d = 8f; d <= maxD; d += 8f){
            Tile t = Vars.world.tileWorld(unit.x + cos * d, unit.y + sin * d);
            if(t == null) return true;
            if(t.solid()){
                if(target instanceof Building b && t.build == b) return false;
                return true;
            }
        }
        return false;
    }

    protected boolean isPathBlocked(float angle, float checkDist){
        if(Vars.world == null) return false;
        float cos = Mathf.cosDeg(angle);
        float sin = Mathf.sinDeg(angle);
        for(float d = 8f; d <= checkDist; d += 8f){
            Tile t = Vars.world.tileWorld(unit.x + cos * d, unit.y + sin * d);
            if(t == null || t.solid()) return true;
        }
        return false;
    }
    }
