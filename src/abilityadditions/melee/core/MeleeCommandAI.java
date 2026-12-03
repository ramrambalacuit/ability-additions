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
    protected float cachedRadialPush = 0f;
    protected int zigzagDir = 1;
    protected float zigzagSwitchTimer = 0f;
    protected float wobblePhase = 0f;
    protected boolean lungeStrikeFired = false;
    protected boolean playerMoveOrder = false;
    protected boolean playerAttackOrder = false;
    protected @Nullable Cons2<Unit, Float> activeDashArrive;

    public @Nullable Cons<Unit> onLungeStart;
    public @Nullable Cons2<Unit, Float> onLungeStrike;
    public @Nullable Boolf<Unit> canDashCheck;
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
        public @Nullable Boolf<Unit> retreatCheck;
    }

    public MeleeCommandAI(){
        zigzagDir = Mathf.chance(0.5f) ? 1 : -1;
        zigzagSwitchTimer = pickRandomZigzagTime();
        wobblePhase = Mathf.random(Mathf.PI2);
        retargetTimer = Mathf.random(12f);
        reactionTimer = Mathf.random(8f);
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

        if(targetPos == null || (playerMoveOrder && unit.within(targetPos, 10f))){
            playerMoveOrder = false;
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

        retargetTimer -= Time.delta;

        if(attackTarget == null && !playerMoveOrder && !hasStance(UnitStance.holdFire)){
            if(retargetTimer > 0f) return;
            retargetTimer = 14f;

            float scanRange = threatAlertTimer > 0f ? viewRange * 1.25f : viewRange;
            Unit closest = Units.closestEnemy(unit.team, unit.x, unit.y, scanRange,
                u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable());
            if(closest != null){
                attackTarget = closest;
                return;
            }

            Building build = findClosestEnemyBuilding(scanRange);
            if(build != null){
                attackTarget = build;
            }
            return;
        }

        if(attackTarget != null && !playerAttackOrder && !hasStance(UnitStance.holdFire) && retargetTimer <= 0f){
            retargetTimer = 22f;
            float curRad = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
            float curEdge = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - curRad);
            if(curEdge > meleeEdgeReach + 12f){
                Unit closer = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange * 0.7f,
                    u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable());
                if(closer != null && closer != attackTarget){
                    float newEdge = Math.max(0f, unit.dst(closer) - unit.hitSize * 0.5f - closer.hitSize * 0.5f);
                    if(newEdge <= meleeEdgeReach + 4f || newEdge < curEdge * 0.55f){
                        attackTarget = closer;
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
        wobblePhase += Time.delta * 0.045f;

        if(attackTarget != null && isTargetInvalid(attackTarget)){
            attackTarget = null;
            playerAttackOrder = false;
            stopAttacking();
        }

        boolean holdFire = hasStance(UnitStance.holdFire);
        boolean aiMarching = marchEnemyCore && !unit.isPlayer() && unit.team != Vars.state.rules.defaultTeam;

        if(targetPos == null || (playerMoveOrder && unit.within(targetPos, 10f))){
            playerMoveOrder = false;
        }

        if(playerMoveOrder && targetPos != null){
            attackTarget = null;
            dashTimer = 0f;
            activeDashArrive = null;
            super.updateUnit();
            sprinting = canSprint && unit.vel.len() > unit.type.speed * 0.35f;
            stopAttacking();
            return;
        }

        if(combatPaused){
            dashTimer = 0f;
            activeDashArrive = null;
            sprinting = false;
            unit.vel.scl(0.6f);
            if(attackTarget != null){
                unit.lookAt(attackTarget);
            }
            stopAttacking();
            return;
        }

        if(dashTimer > 0f){
            dashTimer = Math.max(0f, dashTimer - Time.delta);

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
                boolean hitRange = dashTimer <= 0.5f || reachedDesired;
                if(!hitRange && attackTarget != null){
                    float tr = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
                    float ed = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - tr);
                    hitRange = ed <= meleeEdgeReach + 2f;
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
            stopAttacking();
            updateVisuals();

            Unit danger = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange * 1.15f,
                u -> !u.dead && u.hittable());
            if(danger != null){
                float awayAng = danger.angleTo(unit);
                if(isPathBlocked(awayAng, 14f)){
                    awayAng = !isPathBlocked(awayAng + 65f, 14f) ? awayAng + 65f : awayAng - 65f;
                }
                if(!isPathBlocked(awayAng, 10f)){
                    unit.movePref(Tmp.v1.trns(awayAng, unit.speed()));
                    unit.lookAt(awayAng);
                }else{
                    unit.movePref(Vec2.ZERO);
                }
            }else{
                Building core = unit.closestCore();
                if(core != null && !unit.within(core, 48f)){
                    moveTo(core, 32f);
                    faceMovement();
                }else{
                    unit.movePref(Vec2.ZERO);
                }
            }
            return;
        }

        if(sightEvasion && trySightEvasion()){
            return;
        }

        if(attackTarget == null){
            super.updateUnit();

            if(aiMarching && targetPos == null && attackTarget == null){
                Building core = unit.closestEnemyCore();
                if(core != null){
                    float coreEdge = Math.max(0f, unit.dst(core) - unit.hitSize * 0.5f - core.hitSize() * 0.5f);
                    if(coreEdge <= viewRange){
                        attackTarget = core;
                    }else{
                        pathfind(Pathfinder.fieldCore);
                        faceMovement();
                    }
                }else{
                    pathfind(Pathfinder.fieldCore);
                    faceMovement();
                }
            }

            boolean hasMoveGoal = (targetPos != null && !unit.within(targetPos, 12f)) || aiMarching;
            sprinting = canSprint && (hasMoveGoal || unit.vel.len() > unit.type.speed * 0.45f);

            if(!holdFire){
                Unit closeUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 10f,
                    u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable()
                        && (unit.dst(u) - unit.hitSize * 0.5f - u.hitSize * 0.5f) <= meleeEdgeReach);
                if(closeUnit != null){
                    aimAndStrike(closeUnit);
                    return;
                }
                Building closeBuild = findClosestEnemyBuilding(meleeEdgeReach);
                if(closeBuild != null){
                    aimAndStrike(closeBuild);
                    return;
                }
            }
            stopAttacking();
            return;
        }

        float targetRad = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
        float centerDst = unit.dst(attackTarget);
        float edgeDst = Math.max(0f, centerDst - unit.hitSize * 0.5f - targetRad);
        float aimAngle = unit.angleTo(attackTarget);

        if(canSprint){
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

        if(canLunge && canDashRightNow() && lungeCooldown <= 0f && edgeDst >= lungeMinEdgeDist && edgeDst <= lungeMaxEdgeDist){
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
            super.updateUnit();
            if(!isTargetInvalid(attackTarget) && unit.vel.len() < unit.type.speed * 0.25f && !isPathBlocked(aimAngle, 12f)){
                unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                unit.lookAt(aimAngle);
            }
        }else{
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
            Building blocker = findClosestEnemyBuilding(meleeEdgeReach);
            if(blocker != null){
                aimAndStrike(blocker);
            }else{
                stopAttacking();
            }
        }else{
            stopAttacking();
        }
    }

    protected boolean trySightEvasion(){
        if(evadeCooldown > 0f) return false;

        // Only detect incoming bullets inside forward sight cone (~150 deg); blind behind
        Bullet[] danger = {null};
        float[] bestDst = {68f};
        Groups.bullet.intersect(unit.x - 68f, unit.y - 68f, 136f, 136f, b -> {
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
            float evadeAng = !isPathBlocked(left, 16f) ? left : (!isPathBlocked(right, 16f) ? right : unit.rotation + 180f);

            if(canDashRightNow() && !isPathBlocked(evadeAng, 14f)){
                evadeCooldown = 85f;
                triggerCustomDash(evadeAng, 4.7f, 5f, null);
                return true;
            }else if(!isPathBlocked(evadeAng, 10f)){
                evadeCooldown = 25f;
                unit.movePref(Tmp.v1.trns(evadeAng, unit.speed()));
                return true;
            }
        }

        // Also step clear of other armed enemies seen in front if not currently committed inside melee reach
        Unit watcher = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange * 0.85f, u ->
            !u.dead && u.hittable() && u != attackTarget
                && Angles.angleDist(unit.rotation, unit.angleTo(u)) <= 75f
                && unit.within(u, Math.max(48f, u.range() + 8f)));
        if(watcher != null){
            float awayAng = watcher.angleTo(unit);
            float flankAng = awayAng + (zigzagDir > 0 ? 48f : -48f);
            if(!isPathBlocked(flankAng, 12f)){
                unit.movePref(Tmp.v1.trns(flankAng, unit.speed()));
                return false;
            }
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

    protected @Nullable Building findClosestEnemyBuilding(float maxEdgeDist){
        if(Vars.indexer == null) return null;
        Building[] best = {null};
        float[] bestDst = {maxEdgeDist};
        float scanR = maxEdgeDist + unit.hitSize * 0.5f + 24f;
        Vars.indexer.eachBlock(null, unit.x, unit.y, scanR,
            b -> b.team != unit.team && b.block.targetable && !b.dead,
            b -> {
                float edgeDst = Math.max(0f, unit.dst(b) - unit.hitSize * 0.5f - b.hitSize() * 0.5f);
                if(edgeDst <= bestDst[0]){
                    bestDst[0] = edgeDst;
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
