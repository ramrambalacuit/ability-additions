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
        contactScanTimer = Mathf.random(4f);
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

    private float edgeDistTo(Teamc target){
        float tr = target instanceof Sized s ? s.hitSize() * 0.5f : 4f;
        return Math.max(0f, unit.dst(target) - unit.hitSize * 0.5f - tr);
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

            Building build = findBestEnemyBuilding(scanRange, true);
            if(build != null){
                attackTarget = build;
            }
            return;
        }

        if(!playerAttackOrder){
            float curEdge = edgeDistTo(attackTarget);
            if(curEdge > meleeEdgeReach + 16f){
                Unit closerUnit = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange * 0.7f,
                    u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable());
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

            boolean reachedDesired = attackTarget != null && edgeDistTo(attackTarget) <= desiredEdgeDist + 2f;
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
                    float ed = edgeDistTo(attackTarget);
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

            updateMeleeStrike(holdFire, false);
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

        // Decoupled pass-by / contact strike check (runs independently like vanilla updateWeapons)
        Teamc strikeTarget = updateMeleeStrike(holdFire, true);

        if(attackTarget == null){
            if(aiMarching && targetPos == null){
                updateVisuals();
                updateTargeting();

                if(attackTarget == null){
                    Building core = unit.closestEnemyCore();
                    if(core != null && !holdFire && edgeDistTo(core) <= viewRange){
                        attackTarget = core;
                    }else{
                        pathfind(Pathfinder.fieldCore);
                        if(strikeTarget == null){
                            faceSmoothMovement();
                        }
                    }
                }
            }else{
                super.updateUnit();
            }

            boolean hasMoveGoal = (targetPos != null && !unit.within(targetPos, 12f)) || aiMarching;
            sprinting = canSprintRightNow() && (hasMoveGoal || unit.vel.len() > unit.type.speed * 0.45f);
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
                updateMeleeStrike(holdFire, false);
                return;
            }
        }

        if(edgeDst > meleeEdgeReach + 4f){
            if(clearPathTimer <= 0f){
                clearPathTimer = 6f;
                cachedClearPath = centerDst <= 110f && !isPathBlocked(aimAngle, centerDst);
            }

            if(cachedClearPath){
                updateVisuals();
                updateTargeting();
                if(attackTarget != null){
                    unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                    if(strikeTarget == null){
                        unit.lookAt(aimAngle);
                    }
                }
            }else{
                super.updateUnit();
                if(!isTargetInvalid(attackTarget) && unit.vel.len() < unit.type.speed * 0.25f && !isPathBlocked(aimAngle, 12f)){
                    unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                    if(strikeTarget == null){
                        unit.lookAt(aimAngle);
                    }
                }
            }
        }else{
            updateVisuals();
            updateTargeting();

            if(attackTarget == null){
                if(strikeTarget == null) stopAttacking();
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

            if(strikeTarget == null){
                unit.lookAt(aimAngle);
            }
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

        if(strikeTarget != null){
            aimAndStrike(strikeTarget);
        }else{
            stopAttacking();
        }
    }

    protected @Nullable Teamc updateMeleeStrike(boolean holdFire, boolean applyNow){
        if(holdFire){
            cachedContactTarget = null;
            stopAttacking();
            return null;
        }

        if(!isTargetInvalid(attackTarget) && edgeDistTo(attackTarget) <= meleeEdgeReach){
            if(applyNow) aimAndStrike(attackTarget);
            return attackTarget;
        }

        if(cachedContactTarget != null && !isTargetInvalid(cachedContactTarget) && edgeDistTo(cachedContactTarget) <= meleeEdgeReach){
            if(applyNow) aimAndStrike(cachedContactTarget);
            return cachedContactTarget;
        }

        if(contactScanTimer <= 0f){
            contactScanTimer = 4f;
            cachedContactTarget = null;

            Unit closeUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 12f,
                u -> !u.dead && (unit.type.targetAir || !u.isFlying()) && u.hittable() && edgeDistTo(u) <= meleeEdgeReach);
            if(closeUnit != null){
                cachedContactTarget = closeUnit;
            }else{
                Building closeBuild = findBestEnemyBuilding(meleeEdgeReach + 2f, true);
                if(closeBuild != null){
                    cachedContactTarget = closeBuild;
                }
            }
        }

        if(cachedContactTarget != null && !isTargetInvalid(cachedContactTarget) && edgeDistTo(cachedContactTarget) <= meleeEdgeReach){
            if(applyNow) aimAndStrike(cachedContactTarget);
            return cachedContactTarget;
        }

        if(applyNow) stopAttacking();
        return null;
    }

    protected void faceSmoothMovement(){
        if(unit.vel.len() > unit.type.speed * 0.28f){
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
        Building[] best = {null};
        float[] bestScore = {Float.MAX_VALUE};
        float scanR = maxEdgeDist + unit.hitSize * 0.5f + 24f;
        Vars.indexer.eachBlock(null, unit.x, unit.y, scanR,
            b -> b.team != unit.team && b.block.targetable && !b.dead,
            b -> {
                float edgeDst = edgeDistTo(b);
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
