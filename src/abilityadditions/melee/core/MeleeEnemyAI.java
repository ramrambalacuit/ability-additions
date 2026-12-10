package abilityadditions.melee.core;

import arc.math.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.*;
import mindustry.ai.*;
import mindustry.entities.*;
import mindustry.gen.*;
import mindustry.world.*;
import mindustry.world.blocks.defense.*;

public class MeleeEnemyAI extends MeleeCommandAI{

    protected float wallStuckTimer = 0f;
    protected float coreScanTimer = 0f;
    protected @Nullable Building cachedEnemyCore;
    protected int scanCycle = 0;

    public MeleeEnemyAI(){
        super();
        coreScanTimer = Mathf.random(20f);
    }

    public MeleeEnemyAI(Profile p){
        super(p);
        coreScanTimer = Mathf.random(20f);
    }

    @Override
    protected boolean keepBlockerLock(){
        if(lockedBlocker == null) return false;
        if(isTargetInvalid(lockedBlocker)){
            lockedBlocker = null;
            return false;
        }
        float e = edgeDistTo(lockedBlocker);
        if(e <= meleeEdgeReach + 4f){
            // In melee contact: keep swinging until destroyed (big walls take longer than 1.5s)
            blockerLockUntil = Time.time + 90f;
            attackTarget = lockedBlocker;
            return true;
        }
        if(Time.time > blockerLockUntil || e > Math.max(nearBuildingEdgeDist, meleeEdgeReach + 28f) + 14f){
            // Release lock without blacklisting for 4s so Crux never stalls passively against walls
            lockedBlocker = null;
            return false;
        }
        attackTarget = lockedBlocker;
        return true;
    }

    /** Shoulder-width check: catches 1-tile (8px) gaps that look open to a 0px center ray but wedge 9px-wide units. */
    protected @Nullable Building findShoulderBlocker(float angle, float checkDist){
        if(Vars.world == null) return null;
        float cos = Mathf.cosDeg(angle);
        float sin = Mathf.sinDeg(angle);
        float side = Math.max(3f, unit.hitSize * 0.45f);
        float px = -sin * side;
        float py = cos * side;

        for(float d = 8f; d <= checkDist; d += 8f){
            float cx = unit.x + cos * d;
            float cy = unit.y + sin * d;

            Tile tc = Vars.world.tileWorld(cx, cy);
            if(tc == null) return null;
            if(tc.solid()){
                Building b = tc.build;
                return (b != null && b.team != unit.team && b.block.targetable && !b.dead) ? b : null;
            }

            Tile tl = Vars.world.tileWorld(cx + px, cy + py);
            if(tl != null && tl.solid()){
                Building b = tl.build;
                if(b != null && b.team != unit.team && b.block.targetable && !b.dead) return b;
            }

            Tile tr = Vars.world.tileWorld(cx - px, cy - py);
            if(tr != null && tr.solid()){
                Building b = tr.build;
                if(b != null && b.team != unit.team && b.block.targetable && !b.dead) return b;
            }
        }
        return null;
    }

    protected boolean isPathBlockedWideTo(@Nullable Teamc target, float angle, float checkDist){
        if(Vars.world == null) return false;
        float maxD = target instanceof Building ? Math.max(0f, checkDist - 2f) : checkDist;
        float cos = Mathf.cosDeg(angle);
        float sin = Mathf.sinDeg(angle);
        float side = Math.max(3f, unit.hitSize * 0.45f);
        float px = -sin * side;
        float py = cos * side;

        for(float d = 8f; d <= maxD; d += 8f){
            float cx = unit.x + cos * d;
            float cy = unit.y + sin * d;

            Tile tc = Vars.world.tileWorld(cx, cy);
            if(tc == null) return true;
            if(tc.solid() && !(target instanceof Building b && tc.build == b)) return true;

            Tile tl = Vars.world.tileWorld(cx + px, cy + py);
            if(tl == null || (tl.solid() && !(target instanceof Building b && tl.build == b))) return true;

            Tile tr = Vars.world.tileWorld(cx - px, cy - py);
            if(tr == null || (tr.solid() && !(target instanceof Building b && tr.build == b))) return true;
        }
        return false;
    }

    protected @Nullable Building findStuckBlockerWide(float angle, float centerDst){
        Building b = findShoulderBlocker(angle, Math.min(centerDst, meleeEdgeReach + 24f));
        if(b == null) b = findBestEnemyBuilding(meleeEdgeReach + 12f, false);
        if(b == null) b = findBestEnemyBuilding(meleeEdgeReach + 28f, false);
        return b;
    }

    protected @Nullable Building getCachedEnemyCore(){
        coreScanTimer -= Time.delta;
        if(coreScanTimer <= 0f || isTargetInvalid(cachedEnemyCore)){
            coreScanTimer = 24f;
            cachedEnemyCore = unit.closestEnemyCore();
        }
        return cachedEnemyCore;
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

        if(keepBlockerLock()) return;

        retargetTimer -= Time.delta;
        if(retargetTimer > 0f) return;
        retargetTimer = 10f;

        // 1. Engage nearby enemy units/buildings first before returning to the main Core path
        Building touching = findBestEnemyBuilding(nearBuildingEdgeDist, false);
        if(touching != null){
            Unit closeUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 8f, meleeContactPred);
            if(closeUnit != null && edgeDistTo(closeUnit) <= edgeDistTo(touching) + 2f){
                attackTarget = closeUnit;
            }else{
                lockBlocker(touching);
            }
            return;
        }

        // 2. If current target sits behind an enemy wall/narrow gap, break the blocking wall first
        if(attackTarget != null && !(attackTarget instanceof Building b && b.block instanceof Wall)){
            Building blocker = findShoulderBlocker(unit.angleTo(attackTarget), Math.min(unit.dst(attackTarget), 96f));
            if(blocker != null && blocker != attackTarget){
                lockBlocker(blocker);
                return;
            }
        }

        // Throttle full view-range scans when already holding a valid target
        if(attackTarget != null && (++scanCycle % 3) != 0) return;

        // 3. Scan viewRange for closest unit or structure (and intercept blocking walls)
        Unit closestUnit = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange, validTargetPred);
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
            Building blocker = findShoulderBlocker(unit.angleTo(picked), Math.min(unit.dst(picked), 96f));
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

        if(updateDash(holdFire)) return;

        if(updateRetreat(false)) return;

        if(sightEvasion && trySightEvasion()){
            return;
        }

        Teamc strikeTarget = findMeleeStrikeTarget(holdFire);

        if(attackTarget == null){
            sprinting = canSprintRightNow();
            Building core = getCachedEnemyCore();
            if(core != null && !holdFire && edgeDistTo(core) <= viewRange){
                Building blocker = findShoulderBlocker(unit.angleTo(core), Math.min(unit.dst(core), 96f));
                if(blocker != null){
                    lockBlocker(blocker);
                }else{
                    attackTarget = core;
                }
                wallStuckTimer = 0f;
            }else{
                float slowSpd = unit.type.speed * 0.34f;
                if(unit.vel.len2() < slowSpd * slowSpd){
                    wallStuckTimer += Time.delta;
                    if(wallStuckTimer >= 8f){
                        wallStuckTimer = 0f;
                        Building blocker = findStuckBlockerWide(unit.rotation, meleeEdgeReach + 24f);
                        if(blocker != null){
                            lockBlocker(blocker);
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
            if(!isPathBlockedWideTo(attackTarget, aimAngle, Math.min(centerDst, lungeBurstSpeed * lungeBurstTicks))){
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
                    Building blocker = findShoulderBlocker(aimAngle, Math.min(centerDst, 84f));
                    if(blocker != null && blocker != attackTarget){
                        lockBlocker(blocker);
                        centerDst = unit.dst(blocker);
                        aimAngle = unit.angleTo(blocker);
                        cachedClearPath = !isPathBlockedWideTo(blocker, aimAngle, centerDst);
                    }
                }
            }

            float slowSpd = unit.type.speed * 0.34f;
            if(unit.vel.len2() < slowSpd * slowSpd){
                wallStuckTimer += Time.delta;
                if(wallStuckTimer >= 8f){
                    wallStuckTimer = 0f;
                    Building blocker = findStuckBlockerWide(aimAngle, meleeEdgeReach + 24f);
                    if(blocker != null && blocker != attackTarget){
                        lockBlocker(blocker);
                        centerDst = unit.dst(blocker);
                        aimAngle = unit.angleTo(blocker);
                        cachedClearPath = !isPathBlockedWideTo(blocker, aimAngle, centerDst);
                    }
                }
            }else{
                wallStuckTimer = 0f;
            }

            if(clearPathTimer <= 0f){
                clearPathTimer = 6f;
                cachedClearPath = !isPathBlockedWideTo(attackTarget, aimAngle, centerDst);
            }

            if(cachedClearPath || (lockedBlocker != null && attackTarget == lockedBlocker)){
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
