package abilityadditions.melee.core;

import arc.math.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.*;
import mindustry.ai.*;
import mindustry.entities.*;
import mindustry.game.*;
import mindustry.gen.*;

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

        // 2. Otherwise scan viewRange for closest unit or structure
        Unit closestUnit = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange,
            u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable());
        Building closestBuild = findBestEnemyBuilding(viewRange, true);

        if(closestUnit != null && closestBuild != null){
            attackTarget = edgeDistTo(closestUnit) <= edgeDistTo(closestBuild) + 18f ? closestUnit : closestBuild;
        }else if(closestUnit != null){
            attackTarget = closestUnit;
        }else if(closestBuild != null){
            attackTarget = closestBuild;
        }
    }

    @Override
    public void updateUnit(){
        lungeCooldown = Math.max(0f, lungeCooldown - Time.delta);
        evadeCooldown = Math.max(0f, evadeCooldown - Time.delta);
        threatAlertTimer = Math.max(0f, threatAlertTimer - Time.delta);
        contactScanTimer -= Time.delta;
        clearPathTimer -= Time.delta;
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
            if(reachedDesired || isPathBlocked(dashAngle, 10f)){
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

        Teamc strikeTarget = updateMeleeStrike(holdFire, true);

        if(attackTarget == null){
            wallStuckTimer = 0f;
            sprinting = canSprintRightNow();
            Building core = unit.closestEnemyCore();
            if(core != null && !holdFire && edgeDistTo(core) <= viewRange){
                attackTarget = core;
            }else{
                pathfind(Pathfinder.fieldCore);
                if(strikeTarget == null){
                    faceSmoothMovement();
                }
            }
            if(strikeTarget != null){
                aimAndStrike(strikeTarget);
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
                updateMeleeStrike(holdFire, false);
                return;
            }
        }

        if(edgeDst > meleeEdgeReach + 4f){
            // If slow/blocked against an enemy structure, immediately switch to hitting the nearest block
            if(unit.vel.len() < unit.type.speed * 0.25f){
                wallStuckTimer += Time.delta;
                if(wallStuckTimer >= 16f){
                    wallStuckTimer = 0f;
                    Building blocker = findBestEnemyBuilding(meleeEdgeReach + 12f, false);
                    if(blocker != null && blocker != attackTarget){
                        attackTarget = blocker;
                        return;
                    }
                }
            }else{
                wallStuckTimer = 0f;
            }

            if(clearPathTimer <= 0f){
                clearPathTimer = 6f;
                cachedClearPath = !isPathBlocked(aimAngle, centerDst);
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
