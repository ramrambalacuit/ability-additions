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
    protected float progressTimer = 0f;
    protected float lastProgressDist = Float.MAX_VALUE;
    protected float unstickTimer = 0f;
    protected float blockerScanTimer = 0f;
    protected @Nullable Building cachedBlockerAhead;
    protected float clearPathTimer = 0f;
    protected boolean cachedClearPath = false;
    protected float retreatScanTimer = 0f;
    protected boolean retreatHasDanger = false;
    protected float smoothRetreatAngle = 0f;
    protected boolean retreatInit = false;

    protected float cachedRadialPush = 0f;
    protected int zigzagDir = 1;
    protected float zigzagSwitchTimer = 0f;
    protected float wobblePhase = 0f;
    protected boolean lungeStrikeFired = false;
    protected boolean playerMoveOrder = false;
    protected boolean playerAttackOrder = false;
    protected @Nullable Teamc savedOrderTarget;
    protected @Nullable Cons2<Unit, Float> activeDashArrive;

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
        progressTimer = Mathf.random(18f);
        blockerScanTimer = Mathf.random(6f);
        clearPathTimer = Mathf.random(6f);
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

    private boolean canDashRightNow(){
        return canDashCheck == null || canDashCheck.get(unit);
    }

    private boolean canSprintRightNow(){
        return canSprint && (canSprintCheck == null || canSprintCheck.get(unit));
    }

    private boolean isStunned(){
        return unit.speed() < unit.type.speed * 0.15f;
    }

    private boolean isTargetInvalid(Teamc target){
        return target == null
            || !target.isAdded()
            || (target instanceof Healthc h && h.dead())
            || (target instanceof Unit u && u.isFlying() && !unit.type.targetAir);
    }

    @Override
    public void commandPosition(Vec2 pos){
        playerMoveOrder = true;
        playerAttackOrder = false;
        savedOrderTarget = null;
        moveStuckTimer = 0f;
        super.commandPosition(pos);
    }

    @Override
    public void commandTarget(Teamc moveTo, boolean stopAtTarget){
        playerMoveOrder = false;
        playerAttackOrder = moveTo != null;
        savedOrderTarget = moveTo;
        lastProgressDist = Float.MAX_VALUE;
        progressTimer = 24f;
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
            }else if(unit.within(targetPos, 36f) && unit.vel.len() < unit.type.speed * 0.25f){
                moveStuckTimer += Time.delta;
                if(moveStuckTimer >= 28f){
                    playerMoveOrder = false;
                    targetPos = null;
                    moveStuckTimer = 0f;
                }
            }else{
                moveStuckTimer = 0f;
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

        if(isTargetInvalid(savedOrderTarget)){
            savedOrderTarget = null;
            playerAttackOrder = false;
        }

        if(isTargetInvalid(attackTarget)){
            attackTarget = null;
            lastProgressDist = Float.MAX_VALUE;
        }

        if(attackTarget != null && attackTarget != savedOrderTarget){
            float maxChase = threatAlertTimer > 0f ? viewRange * 1.65f : viewRange * 1.45f;
            if(!unit.within(attackTarget, maxChase)){
                attackTarget = null;
            }
        }

        if(attackTarget == null && savedOrderTarget != null && !hasStance(UnitStance.holdFire)){
            attackTarget = savedOrderTarget;
            lastProgressDist = Float.MAX_VALUE;
        }

        retargetTimer -= Time.delta;
        if(retargetTimer > 0f || hasStance(UnitStance.holdFire)) return;
        retargetTimer = 14f;

        if(attackTarget == null){
            float scanRange = threatAlertTimer > 0f ? viewRange * 1.25f : viewRange;
            Unit closest = Units.closestEnemy(unit.team, unit.x, unit.y, scanRange,
                u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable());
            if(closest != null){
                attackTarget = closest;
                return;
            }

            Building ahead = findBlockingEnemyBuildingAhead(unit.rotation, meleeEdgeReach + 10f);
            if(ahead != null){
                attackTarget = ahead;
                return;
            }

            Building build = findBestEnemyBuilding(scanRange, true);
            if(build != null){
                attackTarget = build;
            }
            return;
        }

        float curRad = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
        float curEdge = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - curRad);

        // Once locked onto a close building/wall in melee reach, break it before retargeting behind it
        if(attackTarget instanceof Building && curEdge <= meleeEdgeReach + 6f){
            return;
        }

        if(curEdge > meleeEdgeReach + 16f){
            float interceptRange = attackTarget == savedOrderTarget ? Math.min(viewRange, 88f) : viewRange * 0.7f;
            Unit closerUnit = Units.closestEnemy(unit.team, unit.x, unit.y, interceptRange,
                u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable());
            if(closerUnit != null && closerUnit != attackTarget){
                float newEdge = Math.max(0f, unit.dst(closerUnit) - unit.hitSize * 0.5f - closerUnit.hitSize * 0.5f);
                if(newEdge <= meleeEdgeReach + 16f || newEdge < curEdge * 0.55f){
                    attackTarget = closerUnit;
                    lastProgressDist = Float.MAX_VALUE;
                    return;
                }
            }

            if(attackTarget == savedOrderTarget){
                Building ahead = findBlockingEnemyBuildingAhead(unit.angleTo(attackTarget), meleeEdgeReach + 12f);
                if(ahead != null && ahead != attackTarget){
                    attackTarget = ahead;
                    lastProgressDist = Float.MAX_VALUE;
                    return;
                }
                Building interceptBuild = findBestEnemyBuilding(Math.min(82f, curEdge * 0.75f), false);
                if(interceptBuild != null && interceptBuild != attackTarget){
                    attackTarget = interceptBuild;
                    lastProgressDist = Float.MAX_VALUE;
                }
            }
        }
    }

    @Override
    public void updateUnit(){
        lungeCooldown = Math.max(0f, lungeCooldown - Time.delta);
        evadeCooldown = Math.max(0f, evadeCooldown - Time.delta);
        threatAlertTimer = Math.max(0f, threatAlertTimer - Time.delta);
        unstickTimer = Math.max(0f, unstickTimer - Time.delta);
        blockerScanTimer -= Time.delta;
        clearPathTimer -= Time.delta;
        wobblePhase += Time.delta * 0.045f;

        if(attackTarget != null && isTargetInvalid(attackTarget)){
            attackTarget = null;
            lastProgressDist = Float.MAX_VALUE;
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
            sprinting = canSprintRightNow() && unit.vel.len() > unit.type.speed * 0.35f;
            stopAttacking();
            return;
        }

        if(combatPaused){
            dashTimer = 0f;
            activeDashArrive = null;
            hasPendingEvade = false;
            sprinting = false;
            unit.vel.scl(0.6f);
            if(attackTarget != null){
                unit.lookAt(attackTarget);
            }
            stopAttacking();
            return;
        }

        if(dashTimer > 0f){
            if(isStunned()){
                dashTimer = 0f;
                activeDashArrive = null;
                unit.vel.scl(0.2f);
                stopAttacking();
                return;
            }

            dashTimer = Math.max(0f, dashTimer - Time.delta);

            if(activeDashArrive == null && !isTargetInvalid(attackTarget)){
                dashAngle = Angles.moveToward(dashAngle, unit.angleTo(attackTarget), 3.2f * Time.delta);
            }

            boolean reachedDesired = false;
            if(attackTarget != null){
                float tr = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
                float ed = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - tr);
                if(ed <= desiredEdgeDist + 2f){
                    reachedDesired = true;
                }
            }

            if(reachedDesired || isPathBlocked(dashAngle, 10f)){
                dashTimer = 0f;
                unit.vel.scl(0.30f);
            }else{
                unit.vel.trns(dashAngle, dashSpeed);
                unit.lookAt(dashAngle);
            }

            if(!lungeStrikeFired){
                boolean hitRange = false;
                if(attackTarget != null){
                    float tr = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
                    float ed = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - tr);
                    hitRange = ed <= meleeEdgeReach || (dashTimer <= 0.5f && ed <= meleeEdgeReach + 6f);
                }else if(dashTimer <= 0.5f){
                    hitRange = true;
                }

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

            attackWithinReach(holdFire);
            return;
        }

        if(retreatCheck != null && retreatCheck.get(unit)){
            attackTarget = null;
            sprinting = false;
            hasPendingEvade = false;
            stopAttacking();
            updateVisuals();

            retreatScanTimer -= Time.delta;
            if(retreatScanTimer <= 0f){
                retreatScanTimer = 6f;
                Tmp.v2.setZero();
                Units.nearbyEnemies(unit.team, unit.x - viewRange, unit.y - viewRange, viewRange * 2f, viewRange * 2f, u -> {
                    if(u.dead || !u.hittable()) return;
                    float d = Math.max(12f, unit.dst(u));
                    float weight = viewRange / d;
                    float away = u.angleTo(unit);
                    Tmp.v2.add(Angles.trnsx(away, weight), Angles.trnsy(away, weight));
                });

                retreatHasDanger = Tmp.v2.len2() > 0.001f;
                if(retreatHasDanger){
                    float desiredAway = Tmp.v2.angle();
                    if(!retreatInit){
                        retreatInit = true;
                        smoothRetreatAngle = desiredAway;
                    }else{
                        smoothRetreatAngle = Angles.moveToward(smoothRetreatAngle, desiredAway, 24f);
                    }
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
            return;
        }else{
            retreatInit = false;
        }

        if(sightEvasion && trySightEvasion()){
            return;
        }

        if(attackTarget == null){
            if(aiMarching && targetPos == null){
                updateVisuals();
                updateTargeting();

                if(attackTarget == null){
                    if(!holdFire){
                        Building aheadWall = getCachedBlockerAhead(unit.rotation, meleeEdgeReach + 10f);
                        if(aheadWall != null){
                            attackTarget = aheadWall;
                            lastProgressDist = Float.MAX_VALUE;
                            aimAndStrike(aheadWall);
                            return;
                        }
                    }

                    Building core = unit.closestEnemyCore();
                    if(core != null && !holdFire){
                        float coreEdge = Math.max(0f, unit.dst(core) - unit.hitSize * 0.5f - core.hitSize() * 0.5f);
                        if(coreEdge <= viewRange){
                            attackTarget = core;
                        }else{
                            pathfind(Pathfinder.fieldCore);
                            faceSmoothMovement();
                        }
                    }else{
                        pathfind(Pathfinder.fieldCore);
                        faceSmoothMovement();
                    }
                }
            }else{
                super.updateUnit();
            }

            boolean hasMoveGoal = (targetPos != null && !unit.within(targetPos, 12f)) || aiMarching;
            sprinting = canSprintRightNow() && (hasMoveGoal || unit.vel.len() > unit.type.speed * 0.45f);
            stopAttacking();
            return;
        }

        float targetRad = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
        float centerDst = unit.dst(attackTarget);
        float edgeDst = Math.max(0f, centerDst - unit.hitSize * 0.5f - targetRad);
        float aimAngle = unit.angleTo(attackTarget);

        // Immediately switch onto any blocking enemy wall/building directly between us and target (fixes Mender-behind-wall ramming)
        if(!holdFire && edgeDst > tooCloseEdgeDist + 1f){
            Building blocker = getCachedBlockerAhead(aimAngle, meleeEdgeReach + 6f);
            if(blocker != null && blocker != attackTarget){
                attackTarget = blocker;
                lastProgressDist = Float.MAX_VALUE;
                targetRad = blocker.hitSize() * 0.5f;
                centerDst = unit.dst(blocker);
                edgeDst = Math.max(0f, centerDst - unit.hitSize * 0.5f - targetRad);
                aimAngle = unit.angleTo(blocker);
            }
        }

        if(canSprintRightNow()){
            if(sprinting){
                if(edgeDst <= walkStartEdgeDist){
                    sprinting = false;
                }
            }else if(edgeDst >= sprintResumeEdgeDist){
                sprinting = true;
            }
        }else{
            sprinting = false;
        }

        if(canLunge && canDashRightNow() && !isStunned() && lungeCooldown <= 0f && edgeDst >= lungeMinEdgeDist && edgeDst <= lungeMaxEdgeDist){
            if(!isPathBlocked(aimAngle, Math.min(edgeDst, lungeBurstSpeed * lungeBurstTicks))){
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
                attackWithinReach(holdFire);
                return;
            }
        }

        if(edgeDst > meleeEdgeReach + 6f){
            progressTimer -= Time.delta;
            if(progressTimer <= 0f){
                progressTimer = 24f;
                boolean stalled = (lastProgressDist - centerDst) < 3.5f;
                lastProgressDist = centerDst;

                if(stalled){
                    if(!holdFire){
                        Building wall = findBlockingEnemyBuildingAhead(aimAngle, meleeEdgeReach + 12f);
                        if(wall == null) wall = findBlockingEnemyBuildingAhead(unit.rotation, meleeEdgeReach + 12f);
                        if(wall == null) wall = findBestEnemyBuilding(meleeEdgeReach + 10f, false);
                        if(wall != null && wall != attackTarget){
                            attackTarget = wall;
                            lastProgressDist = Float.MAX_VALUE;
                            return;
                        }
                    }
                    // Stalled behind teammates or wall corner: brief side-step nudge
                    zigzagDir = -zigzagDir;
                    unstickTimer = 18f;
                }
            }

            if(unstickTimer > 0f){
                updateVisuals();
                updateTargeting();
                float nudgeAng = aimAngle + 48f * zigzagDir;
                if(isPathBlocked(nudgeAng, 10f)) nudgeAng = aimAngle - 48f * zigzagDir;
                unit.movePref(Tmp.v1.trns(nudgeAng, unit.speed()));
                unit.lookAt(Angles.moveToward(unit.rotation, nudgeAng, 6f * Time.delta));
            }else{
                if(clearPathTimer <= 0f){
                    clearPathTimer = 6f;
                    cachedClearPath = centerDst <= 110f && !isPathBlocked(aimAngle, centerDst);
                }

                if(cachedClearPath){
                    updateVisuals();
                    updateTargeting();
                    if(attackTarget != null){
                        unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                        unit.lookAt(aimAngle);
                    }
                }else{
                    super.updateUnit();
                    if(!isTargetInvalid(attackTarget) && unit.vel.len() < unit.type.speed * 0.25f && !isPathBlocked(aimAngle, 12f)){
                        unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                        unit.lookAt(aimAngle);
                    }
                }
            }
        }else{
            lastProgressDist = Float.MAX_VALUE;
            updateVisuals();
            updateTargeting();

            if(attackTarget == null){
                stopAttacking();
                return;
            }

            float organicHold = Math.max(2.5f, desiredEdgeDist + Mathf.sin(wobblePhase) * spacingImperfection);
            float comfortLow = Math.max(2f, tooCloseEdgeDist);
            float comfortHigh = organicHold + 3.5f;

            reactionTimer -= Time.delta;
            if(reactionTimer <= 0f){
                reactionTimer = Mathf.random(9f, 14f);
                if(edgeDst < comfortLow){
                    cachedRadialPush = -Mathf.clamp((comfortLow - edgeDst) / 4f + 0.30f, 0.30f, 0.75f);
                }else if(edgeDst > comfortHigh){
                    cachedRadialPush = Mathf.clamp((edgeDst - comfortHigh) / 7f + 0.25f, 0.25f, 0.85f);
                }else{
                    cachedRadialPush = 0f;
                }
            }

            unit.lookAt(aimAngle);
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
                if(!isPathBlocked(sideAng, 10f)){
                    Tmp.v1.add(Tmp.v2.trns(sideAng, zigzagSpeed * unit.speed()));
                }
            }

            if(Math.abs(cachedRadialPush) > 0.01f){
                float radAng = cachedRadialPush > 0f ? aimAngle : aimAngle + 180f;
                if(!isPathBlocked(radAng, 10f)){
                    Tmp.v1.add(Tmp.v2.trns(radAng, Math.abs(cachedRadialPush) * unit.speed()));
                }
            }

            if(Tmp.v1.len2() > 0.0001f){
                unit.movePref(Tmp.v1.limit(unit.speed()));
            }else{
                unit.movePref(Vec2.ZERO);
            }
        }

        if(!holdFire && !isTargetInvalid(attackTarget) && edgeDst <= meleeEdgeReach){
            aimAndStrike(attackTarget);
        }else if(!holdFire){
            Building blocker = getCachedBlockerAhead(unit.rotation, meleeEdgeReach + 4f);
            if(blocker != null){
                aimAndStrike(blocker);
            }else{
                stopAttacking();
            }
        }else{
            stopAttacking();
        }
    }

    protected void faceSmoothMovement(){
        if(unit.vel.len() > unit.type.speed * 0.28f){
            float velAng = unit.vel.angle();
            if(Angles.angleDist(unit.rotation, velAng) > 6f){
                unit.lookAt(Angles.moveToward(unit.rotation, velAng, 4.5f * Time.delta));
            }
        }
    }

    protected @Nullable Building getCachedBlockerAhead(float angle, float maxEdgeDist){
        if(blockerScanTimer <= 0f){
            blockerScanTimer = 6f;
            cachedBlockerAhead = findBlockingEnemyBuildingAhead(angle, maxEdgeDist);
        }else if(cachedBlockerAhead != null && (cachedBlockerAhead.dead || !cachedBlockerAhead.isAdded())){
            cachedBlockerAhead = null;
        }
        return cachedBlockerAhead;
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

        Bullet[] danger = {null};
        float[] bestDst = {66f};
        Groups.bullet.intersect(unit.x - 66f, unit.y - 66f, 132f, 132f, b -> {
            if(b.team == unit.team || b.type == null || b.type.damage <= 0f) return;
            float angToBullet = unit.angleTo(b);
            if(Angles.angleDist(unit.rotation, angToBullet) > 75f) return;
            float bToUnit = b.angleTo(unit);
            if(Angles.angleDist(b.vel.angle(), bToUnit) > 34f) return;
            float d = unit.dst(b);
            if(d < bestDst[0]){
                bestDst[0] = d;
                danger[0] = b;
            }
        });

        if(danger[0] != null){
            float bVelAng = danger[0].vel.angle();
            float left = bVelAng + 90f;
            float right = bVelAng - 90f;
            float chosen = !isPathBlocked(left, 16f) ? left : (!isPathBlocked(right, 16f) ? right : unit.rotation + 180f);
            pendingEvadeAngle = chosen + Mathf.range(18f);
            evadeReactTimer = Mathf.random(10f, 16f);
            hasPendingEvade = true;
        }
        return false;
    }

    protected void attackWithinReach(boolean holdFire){
        if(holdFire || isTargetInvalid(attackTarget)){
            stopAttacking();
            return;
        }
        float targetRad = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
        float edgeDst = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - targetRad);
        if(edgeDst <= meleeEdgeReach){
            aimAndStrike(attackTarget);
            return;
        }
        stopAttacking();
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

    protected @Nullable Building findBlockingEnemyBuildingAhead(float angle, float maxEdgeDist){
        float halfRad = unit.hitSize * 0.5f;
        for(float d = halfRad + 4f; d <= halfRad + maxEdgeDist + 8f; d += 8f){
            Building b = Vars.world.buildWorld(unit.x + Angles.trnsx(angle, d), unit.y + Angles.trnsy(angle, d));
            if(b != null && b.team != unit.team && b.block.targetable && !b.dead){
                float edgeDst = Math.max(0f, unit.dst(b) - halfRad - b.hitSize() * 0.5f);
                if(edgeDst <= maxEdgeDist) return b;
            }
        }
        return null;
    }

    protected @Nullable Building findBestEnemyBuilding(float maxEdgeDist, boolean deprioritizeWalls){
        if(Vars.indexer == null) return null;
        Building[] best = {null};
        float[] bestScore = {Float.MAX_VALUE};
        float scanR = maxEdgeDist + unit.hitSize * 0.5f + 24f;
        Vars.indexer.eachBlock(null, unit.x, unit.y, scanR,
            b -> b.team != unit.team && b.block.targetable && !b.dead,
            b -> {
                float edgeDst = Math.max(0f, unit.dst(b) - unit.hitSize * 0.5f - b.hitSize() * 0.5f);
                if(edgeDst > maxEdgeDist) return;
                float score = edgeDst;
                if(deprioritizeWalls && b.block instanceof Wall){
                    score += 95f;
                }
                if(score < bestScore[0]){
                    bestScore[0] = score;
                    best[0] = b;
                }
            });
        return best[0];
    }

    protected boolean isPathBlocked(float angle, float checkDist){
        for(float d = 8f; d <= checkDist; d += 8f){
            Tile t = Vars.world.tileWorld(unit.x + Angles.trnsx(angle, d), unit.y + Angles.trnsy(angle, d));
            if(t == null || t.solid()) return true;
        }
        return false;
    }
            }
