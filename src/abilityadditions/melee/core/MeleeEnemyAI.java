package abilityadditions.melee.core;

import arc.math.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.ai.*;
import mindustry.entities.*;
import mindustry.gen.*;
import mindustry.world.blocks.defense.*;

public class MeleeEnemyAI extends MeleeCommandAI{

    protected float wallStuckTimer = 0f;

    public MeleeEnemyAI(){
        super();
    }

    public MeleeEnemyAI(Profile p){
        super(p);
    }

    @Override
    public void updateTargeting(){
        if(retreatCheck != null && retreatCheck.get(unit)){
            attackTarget = null;
            return;
        }

        if(isTargetInvalid(attackTarget)){
            attackTarget = null;
        }

        if(attackTarget != null && !unit.within(attackTarget, viewRange * 1.45f)){
            attackTarget = null;
        }

        retargetTimer -= Time.delta;
        if(retargetTimer > 0f) return;
        retargetTimer = 10f;

        // 1. If touching or nearly touching ANY enemy wall/building, lock onto the closest one immediately
        Building touching = findBestEnemyBuilding(meleeEdgeReach + 6f, false);
        if(touching != null){
            Unit closeUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 8f,
                u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable() && edgeDistTo(u) <= meleeEdgeReach);
            if(closeUnit != null && edgeDistTo(closeUnit) <= edgeDistTo(touching) + 2f){
                attackTarget = closeUnit;
            }else{
                attackTarget = touching;
            }
            return;
        }

        // 2. If current target sits behind an enemy wall, intercept the blocking wall directly
        if(attackTarget != null && !(attackTarget instanceof Building b && b.block instanceof Wall)){
            Building blocker = findBlockingEnemyBuilding(unit.angleTo(attackTarget), Math.min(unit.dst(attackTarget), 96f));
            if(blocker != null && blocker != attackTarget){
                attackTarget = blocker;
                return;
            }
        }

        // 3. Otherwise scan viewRange for closest unit or structure (and intercept blocking walls)
        Unit closestUnit = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange,
            u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable());
        Building closestBuild = findBestEnemyBuilding(viewRange, true);

        Teamc picked = null;
        if(closestUnit != null && closestBuild != null){
            picked = edgeDistTo(closestUnit) <= edgeDistTo(closestBuild) + 18f ? closestUnit : closestBuild;
        }else if(closestUnit != null){
            picked = closestUnit;
        }else if(closestBuild != null){
            picked = closestBuild;
        }

        if(picked != null){
            Building blocker = findBlockingEnemyBuilding(unit.angleTo(picked), Math.min(unit.dst(picked), 96f));
            attackTarget = blocker != null ? blocker : picked;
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

        updateVisuals();
        updateTargeting();

        if(attackTarget != null && isTargetInvalid(attackTarget)){
            attackTarget = null;
            stopAttacking();
        }

        boolean holdFire = hasStance(UnitStance.holdFire);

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
                        var cb = activeDashArrive;
                        activeDashArrive = null;
                        cb.get(unit, dashAngle);
                    }else if(onLungeStrike != null){
                        onLungeStrike.get(unit, dashAngle);
                    }
                }
            }

            updateMeleeStrike(holdFire, false);
            return;
        }

        if(retreatCheck != null && retreatCheck.get(unit)){
            attackTarget = null;
            sprinting = false;
            hasPendingEvade = false;
            stopAttacking();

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
            return;
        }else{
            retreatInit = false;
        }

        if(sightEvasion && trySightEvasion()){
            return;
        }

        Teamc strikeTarget = findMeleeStrikeTarget(holdFire);

        if(attackTarget == null){
            sprinting = canSprintRightNow();
            Building core = unit.closestEnemyCore();
            if(core != null && !holdFire && edgeDistTo(core) <= viewRange){
                Building blocker = findBlockingEnemyBuilding(unit.angleTo(core), Math.min(unit.dst(core), 96f));
                attackTarget = blocker != null ? blocker : core;
                wallStuckTimer = 0f;
            }else{
                float slowSpd = unit.type.speed * 0.30f;
                if(unit.vel.len2() < slowSpd * slowSpd){
                    wallStuckTimer += Time.delta;
                    if(wallStuckTimer >= 10f){
                        wallStuckTimer = 0f;
                        Building blocker = findBlockingEnemyBuilding(unit.rotation, meleeEdgeReach + 24f);
                        if(blocker == null) blocker = findBestEnemyBuilding(meleeEdgeReach + 12f, false);
                        if(blocker != null){
                            attackTarget = blocker;
                        }
                    }
                }else{
                    wallStuckTimer = 0f;
                }

                if(attackTarget == null){
                    pathfind(Pathfinder.fieldCore);
                    if(strikeTarget == null){
                        faceSmoothMovement();
                    }
                }
            }
            if(strikeTarget != null){
                aimAndStrike(strikeTarget);
            }else{
                stopAttacking();
            }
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
            if(blockerScanTimer <= 0f){
                blockerScanTimer = 5f;
                if(!(attackTarget instanceof Building b && b.block instanceof Wall)){
                    Building blocker = findBlockingEnemyBuilding(aimAngle, Math.min(centerDst, 84f));
                    if(blocker != null && blocker != attackTarget){
                        attackTarget = blocker;
                        centerDst = unit.dst(blocker);
                        aimAngle = unit.angleTo(blocker);
                        cachedClearPath = !isPathBlockedTo(blocker, aimAngle, centerDst);
                    }
                }
            }

            float slowSpd = unit.type.speed * 0.30f;
            if(unit.vel.len2() < slowSpd * slowSpd){
                wallStuckTimer += Time.delta;
                if(wallStuckTimer >= 10f){
                    wallStuckTimer = 0f;
                    Building blocker = findBlockingEnemyBuilding(aimAngle, meleeEdgeReach + 24f);
                    if(blocker == null) blocker = findBestEnemyBuilding(meleeEdgeReach + 12f, false);
                    if(blocker != null && blocker != attackTarget){
                        attackTarget = blocker;
                        centerDst = unit.dst(blocker);
                        aimAngle = unit.angleTo(blocker);
                        cachedClearPath = !isPathBlockedTo(blocker, aimAngle, centerDst);
                    }
                }
            }else{
                wallStuckTimer = 0f;
            }

            if(clearPathTimer <= 0f){
                clearPathTimer = 6f;
                cachedClearPath = !isPathBlockedTo(attackTarget, aimAngle, centerDst);
            }

            if(cachedClearPath){
                unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                if(strikeTarget == null) unit.lookAt(aimAngle);
            }else{
                pathfind(Pathfinder.fieldCore);
                if(strikeTarget == null) faceSmoothMovement();
            }
        }else{
            wallStuckTimer = 0f;
            if(strikeTarget == null) unit.lookAt(aimAngle);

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

            Tmp.v1.setZero();
            if(attackTarget instanceof Unit && canZigzag && zigzagSpeed > 0.01f){
                zigzagSwitchTimer -= Time.delta;
                if(zigzagSwitchTimer <= 0f){
                    zigzagDir = -zigzagDir;
                    zigzagSwitchTimer = 180f;
                }
                float sideAng = aimAngle + 90f * zigzagDir;
                if(!isPathBlocked(sideAng, 10f)) Tmp.v1.add(Tmp.v2.trns(sideAng, zigzagSpeed * unit.speed()));
            }
            if(Math.abs(cachedRadialPush) > 0.01f){
                float radAng = cachedRadialPush > 0f ? aimAngle : aimAngle + 180f;
                if(!isPathBlocked(radAng, 10f)) Tmp.v1.add(Tmp.v2.trns(radAng, Math.abs(cachedRadialPush) * unit.speed()));
            }
            unit.movePref(Tmp.v1.len2() > 0.0001f ? Tmp.v1.limit(unit.speed()) : Vec2.ZERO);
        }

        if(strikeTarget != null){
            aimAndStrike(strikeTarget);
        }else{
            stopAttacking();
        }
    }
                }
