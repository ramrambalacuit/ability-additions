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
    public float meleeEdgeReach = 17f;
    public float desiredEdgeDist = 8.5f;
    public float tooCloseEdgeDist = 5f;

    public float walkStartEdgeDist = 92f;
    public float sprintResumeEdgeDist = 108f;

    public float lungeMinEdgeDist = 38f;
    public float lungeMaxEdgeDist = 72f;
    public float lungeCooldownDuration = 240f;
    public float lungeBurstTicks = 8f;
    public float lungeBurstSpeed = 4.2f;

    public float zigzagSpeed = 0.90f;
    public float spacingImperfection = 1.8f;

    public boolean canSprint = true;
    public boolean canLunge = true;
    public boolean canZigzag = true;
    public boolean marchEnemyCore = true;
    public boolean combatPaused = false;

    public boolean sprinting = false;
    public float lungeCooldown = 0f;
    public float dashTimer = 0f;
    public float dashSpeed = 0f;
    public float dashAngle = 0f;

    protected float threatAlertTimer = 0f;
    protected int zigzagDir = 1;
    protected float zigzagSwitchTimer = 0f;
    protected float zigzagRotOffset = 0f;
    protected float zigzagRotTimer = 0f;
    protected float wobblePhase = 0f;
    protected boolean lungeStrikeFired = false;
    protected boolean playerMoveOrder = false;

    public @Nullable Cons<Unit> onLungeStart;
    public @Nullable Cons2<Unit, Float> onLungeStrike;

    public static class Profile{
        public float viewRange = 160f;
        public float meleeEdgeReach = 17f;
        public float desiredEdgeDist = 8.5f;
        public float tooCloseEdgeDist = 5f;
        public float walkStartEdgeDist = 92f;
        public float sprintResumeEdgeDist = 108f;
        public float lungeMinEdgeDist = 38f;
        public float lungeMaxEdgeDist = 72f;
        public float lungeCooldownDuration = 240f;
        public float lungeBurstTicks = 8f;
        public float lungeBurstSpeed = 4.2f;
        public float zigzagSpeed = 0.90f;
        public float spacingImperfection = 1.8f;
        public boolean canSprint = true;
        public boolean canLunge = true;
        public boolean canZigzag = true;
        public boolean marchEnemyCore = true;
        public @Nullable Cons<Unit> onLungeStart;
        public @Nullable Cons2<Unit, Float> onLungeStrike;
    }

    public MeleeCommandAI(){
        zigzagDir = Mathf.chance(0.5f) ? 1 : -1;
        zigzagSwitchTimer = pickRandomZigzagTime();
        zigzagRotOffset = Mathf.range(16f);
        zigzagRotTimer = Mathf.random(24f, 46f);
        wobblePhase = Mathf.random(Mathf.PI2);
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
        this.onLungeStart = p.onLungeStart;
        this.onLungeStrike = p.onLungeStrike;
    }

    private float pickRandomZigzagTime(){
        int pick = Mathf.random(2);
        return pick == 0 ? 180f : (pick == 1 ? 240f : 300f);
    }

    public void notifyThreatened(){
        threatAlertTimer = 240f;
    }

    @Override
    public void commandPosition(Vec2 pos){
        playerMoveOrder = true;
        super.commandPosition(pos);
    }

    @Override
    public void commandTarget(Teamc moveTo, boolean stopAtTarget){
        playerMoveOrder = false;
        super.commandTarget(moveTo, stopAtTarget);
    }

    @Override
    public void updateTargeting(){
        if(targetPos == null || (playerMoveOrder && unit.within(targetPos, 10f))){
            playerMoveOrder = false;
        }

        if(playerMoveOrder && targetPos != null){
            attackTarget = null;
            return;
        }

        if(attackTarget != null){
            if(!attackTarget.isAdded()
                || (attackTarget instanceof Healthc h && h.dead())
                || (attackTarget instanceof Unit u && u.isFlying() && !unit.type.targetAir)){
                attackTarget = null;
            }
        }

        if(attackTarget == null && !playerMoveOrder && !hasStance(UnitStance.holdFire)){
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
        }
    }

    @Override
    public void updateUnit(){
        lungeCooldown = Math.max(0f, lungeCooldown - Time.delta);
        threatAlertTimer = Math.max(0f, threatAlertTimer - Time.delta);
        wobblePhase += Time.delta * 0.045f;

        boolean holdFire = hasStance(UnitStance.holdFire);
        boolean aiMarching = marchEnemyCore && !unit.isPlayer() && unit.team != Vars.state.rules.defaultTeam;

        if(targetPos == null || (playerMoveOrder && unit.within(targetPos, 10f))){
            playerMoveOrder = false;
        }

        if(playerMoveOrder && targetPos != null){
            attackTarget = null;
            super.updateUnit();
            dashTimer = 0f;
            sprinting = canSprint;
            stopAttacking();
            return;
        }

        if(combatPaused){
            dashTimer = 0f;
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

            if(reachedDesired || isPathBlocked(dashAngle, 12f)){
                dashTimer = 0f;
                unit.vel.scl(0.25f);
            }else{
                unit.vel.trns(dashAngle, dashSpeed);
                unit.lookAt(dashAngle);
            }

            if(!lungeStrikeFired && onLungeStrike != null){
                boolean hitRange = dashTimer <= 1f || reachedDesired;
                if(!hitRange && attackTarget != null){
                    float tr = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
                    float ed = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - tr);
                    hitRange = ed <= meleeEdgeReach + 3f;
                }
                if(hitRange){
                    lungeStrikeFired = true;
                    onLungeStrike.get(unit, dashAngle);
                }
            }

            attackWithinReach(holdFire);
            return;
        }

        if(attackTarget == null){
            super.updateUnit();

            if(aiMarching && targetPos == null){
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
                Unit closeUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 12f,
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

        if(edgeDst > meleeEdgeReach + 20f){
            super.updateUnit();
        }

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

        if(canLunge && lungeCooldown <= 0f && edgeDst >= lungeMinEdgeDist && edgeDst <= lungeMaxEdgeDist){
            if(!isPathBlocked(aimAngle, Math.min(edgeDst, lungeBurstSpeed * lungeBurstTicks))){
                dashAngle = aimAngle;
                dashSpeed = lungeBurstSpeed;
                dashTimer = lungeBurstTicks;
                lungeCooldown = lungeCooldownDuration;
                lungeStrikeFired = false;
                sprinting = false;
                unit.vel.trns(dashAngle, dashSpeed);
                unit.lookAt(dashAngle);
                if(onLungeStart != null) onLungeStart.get(unit);
                attackWithinReach(holdFire);
                return;
            }
        }

        float organicHold = Math.max(4f, desiredEdgeDist + Mathf.sin(wobblePhase) * spacingImperfection);
        float minDist = Math.max(3f, Math.min(organicHold - 2.5f, tooCloseEdgeDist));

        if(edgeDst <= minDist){
            float dirX = Angles.trnsx(aimAngle, 1f);
            float dirY = Angles.trnsy(aimAngle, 1f);
            float inwardVel = unit.vel.x * dirX + unit.vel.y * dirY;
            if(inwardVel > 0f){
                unit.vel.sub(dirX * inwardVel, dirY * inwardVel);
            }
        }

        if(edgeDst <= meleeEdgeReach + 20f){
            if(attackTarget instanceof Unit && canZigzag){
                zigzagSwitchTimer -= Time.delta;
                if(zigzagSwitchTimer <= 0f){
                    zigzagDir = -zigzagDir;
                    zigzagSwitchTimer = pickRandomZigzagTime();
                }

                zigzagRotTimer -= Time.delta;
                if(zigzagRotTimer <= 0f){
                    zigzagRotOffset = Mathf.range(16f);
                    zigzagRotTimer = Mathf.random(24f, 46f);
                }

                float orbitAng = aimAngle + 90f * zigzagDir;
                if(isPathBlocked(orbitAng, 16f)){
                    zigzagDir = -zigzagDir;
                    orbitAng = aimAngle + 90f * zigzagDir;
                }

                float radialPush = 0f;
                if(edgeDst < minDist){
                    radialPush = -Mathf.clamp((minDist - edgeDst) / 4.5f + 0.45f, 0.45f, 1.05f);
                }else if(edgeDst > organicHold + 2f){
                    radialPush = Mathf.clamp((edgeDst - organicHold) / 8f, 0.35f, 0.90f);
                }

                float stepLen = zigzagSpeed * unit.type.speed;
                Tmp.v1.trns(orbitAng, stepLen);
                if(Math.abs(radialPush) > 0.01f){
                    Tmp.v2.trns(aimAngle, radialPush * unit.type.speed);
                    Tmp.v1.add(Tmp.v2);
                }

                if(!isPathBlocked(Tmp.v1.angle(), 10f)){
                    unit.moveAt(Tmp.v1);
                }else{
                    unit.vel.scl(0.75f);
                }

                unit.lookAt(aimAngle + zigzagDir * 10f + zigzagRotOffset);
            }else{
                unit.lookAt(aimAngle);
                if(edgeDst < minDist){
                    float backAng = aimAngle + 180f;
                    if(!isPathBlocked(backAng, 10f)){
                        unit.moveAt(Tmp.v1.trns(backAng, unit.type.speed * 0.7f));
                    }
                }else if(edgeDst > organicHold + 1.5f && !isPathBlocked(aimAngle, 10f)){
                    unit.moveAt(Tmp.v1.trns(aimAngle, unit.type.speed));
                }else{
                    unit.vel.scl(0.65f);
                }
            }
        }else if(edgeDst > organicHold + 2f && unit.vel.len() < unit.type.speed * 0.35f && !isPathBlocked(aimAngle, 12f)){
            unit.moveAt(Tmp.v1.trns(aimAngle, unit.type.speed));
        }

        if(!holdFire && edgeDst <= meleeEdgeReach){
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

    protected void attackWithinReach(boolean holdFire){
        if(holdFire){
            stopAttacking();
            return;
        }
        if(attackTarget != null){
            float targetRad = attackTarget instanceof Sized s ? s.hitSize() * 0.5f : 4f;
            float edgeDst = Math.max(0f, unit.dst(attackTarget) - unit.hitSize * 0.5f - targetRad);
            if(edgeDst <= meleeEdgeReach){
                aimAndStrike(attackTarget);
                return;
            }
        }
        stopAttacking();
    }

    protected void aimAndStrike(Teamc target){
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
        Building best = null;
        float bestDst = maxEdgeDist;
        for(Team t : Team.all){
            if(t == unit.team || t.data().buildings.isEmpty()) continue;
            for(Building b : t.data().buildings){
                if(b == null || !b.isAdded() || b.dead || !b.block.targetable) continue;
                float edgeDst = Math.max(0f, unit.dst(b) - unit.hitSize * 0.5f - b.hitSize() * 0.5f);
                if(edgeDst <= bestDst){
                    bestDst = edgeDst;
                    best = b;
                }
            }
        }
        return best;
    }

    protected boolean isPathBlocked(float angle, float checkDist){
        for(float d = 8f; d <= checkDist; d += 8f){
            Tile t = Vars.world.tileWorld(unit.x + Angles.trnsx(angle, d), unit.y + Angles.trnsy(angle, d));
            if(t == null || t.solid()) return true;
        }
        return false;
    }
            }
