package abilityadditions.melee.core;

import arc.func.*;
import arc.math.*;
import arc.math.geom.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.ai.*;
import mindustry.entities.*;
import mindustry.game.*;
import mindustry.gen.*;
import mindustry.world.*;
import mindustry.world.blocks.defense.*;

/**
 * Purpose-built GroundAI-style melee AI for Crux / AI teams.
 * Extends MeleeCommandAI only to preserve Profile, sprint, dash, retreat, and Dagger/Sword/Spear hooks.
 */
public class MeleeEnemyAI extends MeleeCommandAI{

    public static boolean debugStrike = false;

    protected final MeleeEnemyPath pathHelper = new MeleeEnemyPath();
    protected float coreScanTimer = 0f;
    protected @Nullable Building cachedEnemyCore;
    protected int scanCycle = 0;

    private @Nullable Building enemyBestBuild;
    private float enemyBestScore;
    private float enemyScanMaxEdge;
    private boolean enemyScanDeprioWalls;

    private final Boolf<Building> enemyBuildCheck = b -> b.block.targetable && !b.dead;
    private final Cons<Building> enemyBuildPick = b -> {
        float edgeDst = edgeDistTo(b);
        if(edgeDst > enemyScanMaxEdge) return;
        float score = edgeDst;
        if(b.block instanceof Wall){
            score += (enemyScanDeprioWalls ? 95f : 0f) + b.health * 0.05f;
        }
        if(score < enemyBestScore){
            enemyBestScore = score;
            enemyBestBuild = b;
        }
    };

    public MeleeEnemyAI(){
        super();
        coreScanTimer = Mathf.random(20f);
    }

    public MeleeEnemyAI(Profile p){
        super(p);
        coreScanTimer = Mathf.random(20f);
    }

    public String getDebugStrikeInfo(){
        boolean holdFire = hasStance(UnitStance.holdFire);
        Teamc st = findMeleeStrikeTarget(holdFire);
        float reload = (unit.mounts != null && unit.mounts.length > 0) ? unit.mounts[0].reload : -1f;
        boolean mShoot = (unit.mounts != null && unit.mounts.length > 0) && unit.mounts[0].shoot;
        float coneErr = -1f;
        if(st != null && unit.mounts != null && unit.mounts.length > 0){
            coneErr = Angles.angleDist(unit.rotation, unit.angleTo(unit.mounts[0].aimX, unit.mounts[0].aimY));
        }
        int ed = attackTarget != null ? Mathf.round(edgeDistTo(attackTarget)) : -1;
        return "T:" + (attackTarget == null ? "null" : attackTarget.getClass().getSimpleName())
            + " E:" + ed + "/" + Mathf.round(meleeEdgeReach)
            + " S:" + (st == null ? "null" : st.getClass().getSimpleName())
            + " HF:" + holdFire
            + " CS:" + unit.canShoot()
            + " MS:" + mShoot
            + " R:" + Mathf.round(reload)
            + " C:" + Mathf.round(coneErr);
    }

    @Override
    protected @Nullable Building findBestEnemyBuilding(float maxEdgeDist, boolean deprioritizeWalls){
        if(Vars.world == null) return null;

        // Direct world tile scan for melee/close range; weights walls by remaining HP so thinner/damaged walls break first
        if(maxEdgeDist <= 48f){
            Tile center = unit.tileOn();
            if(center == null) return null;
            int r = Mathf.ceil((maxEdgeDist + unit.hitSize * 0.5f + 20f) / Vars.tilesize);
            Building best = null;
            float bestScore = Float.MAX_VALUE;

            int minX = Math.max(0, center.x - r);
            int maxX = Math.min(Vars.world.width() - 1, center.x + r);
            int minY = Math.max(0, center.y - r);
            int maxY = Math.min(Vars.world.height() - 1, center.y + r);

            for(int ty = minY; ty <= maxY; ty++){
                for(int tx = minX; tx <= maxX; tx++){
                    Tile t = Vars.world.tile(tx, ty);
                    if(t == null) continue;
                    Building b = t.build;
                    if(b == null || b.team == unit.team || !b.block.targetable || b.dead) continue;
                    float edgeDst = edgeDistTo(b);
                    if(edgeDst > maxEdgeDist) continue;
                    float score = edgeDst;
                    if(b.block instanceof Wall){
                        score += (deprioritizeWalls ? 95f : 0f) + b.health * 0.05f;
                    }
                    if(score < bestScore){
                        bestScore = score;
                        best = b;
                    }
                }
            }
            return best;
        }

        if(Vars.indexer == null || Vars.state == null) return null;
        enemyBestBuild = null;
        enemyBestScore = Float.MAX_VALUE;
        enemyScanMaxEdge = maxEdgeDist;
        enemyScanDeprioWalls = deprioritizeWalls;
        float scanR = maxEdgeDist + unit.hitSize * 0.5f + 24f;
        Seq<Teams.TeamData> teams = Vars.state.teams.present;
        for(int i = 0; i < teams.size; i++){
            Team team = teams.get(i).team;
            if(team == unit.team) continue;
            Vars.indexer.eachBlock(team, unit.x, unit.y, scanR, enemyBuildCheck, enemyBuildPick);
        }
        return enemyBestBuild;
    }

    @Override
    protected @Nullable Teamc findMeleeStrikeTarget(boolean holdFire){
        if(holdFire){
            cachedContactTarget = null;
            return null;
        }

        boolean walkingOpenGap = pathHelper.stuckTime < 8f && pathHelper.isFieldNextPassable(unit);

        if(contactScanTimer <= 0f){
            contactScanTimer = 3f;
            cachedContactTarget = null;

            Unit closeUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 12f,
                meleeContactPred);
            Building closeBuild = findBestEnemyBuilding(meleeEdgeReach + 2f, true);
            if(closeBuild != null && closeBuild.block instanceof Wall && walkingOpenGap && attackTarget != closeBuild){
                closeBuild = null;
            }

            if(closeUnit != null && closeBuild != null){
                cachedContactTarget = edgeDistTo(closeUnit) <= edgeDistTo(closeBuild) + 2f ? closeUnit : closeBuild;
            }else if(closeUnit != null){
                cachedContactTarget = closeUnit;
            }else if(closeBuild != null){
                cachedContactTarget = closeBuild;
            }
        }

        if(cachedContactTarget != null && !isTargetInvalid(cachedContactTarget) && edgeDistTo(cachedContactTarget) <= meleeEdgeReach + 2f){
            if(cachedContactTarget instanceof Building bw && bw.block instanceof Wall && walkingOpenGap && attackTarget != bw){
                cachedContactTarget = null;
            }else{
                return cachedContactTarget;
            }
        }

        if(!isTargetInvalid(attackTarget) && edgeDistTo(attackTarget) <= meleeEdgeReach){
            return attackTarget;
        }

        return null;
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

        // Fast check: the moment a gap opens in Pathfinder.fieldCore, stop attacking walls and rush through
        if(attackTarget instanceof Building bw && bw.block instanceof Wall
            && pathHelper.stuckTime < 8f && pathHelper.isFieldNextPassable(unit)){
            attackTarget = null;
            cachedContactTarget = null;
        }

        retargetTimer -= Time.delta;
        if(retargetTimer > 0f) return;
        retargetTimer = 10f;

        boolean openPath = pathHelper.stuckTime < 8f && pathHelper.isFieldNextPassable(unit);

        // 1. Immediate melee contact: units and non-wall structures always take priority; walls only when sealed/wedged
        Unit touchUnit = Units.closestEnemy(unit.team, unit.x, unit.y, meleeEdgeReach + unit.hitSize * 0.5f + 8f, meleeContactPred);
        Building touchBuild = findBestEnemyBuilding(meleeEdgeReach + 6f, true);
        if(touchUnit != null && touchBuild != null){
            if(touchBuild.block instanceof Wall && openPath){
                attackTarget = touchUnit;
            }else{
                attackTarget = edgeDistTo(touchUnit) <= edgeDistTo(touchBuild) + 2f ? touchUnit : touchBuild;
            }
            return;
        }
        if(touchUnit != null){
            attackTarget = touchUnit;
            return;
        }
        if(touchBuild != null && (!(touchBuild.block instanceof Wall) || !openPath)){
            attackTarget = touchBuild;
            return;
        }

        // Throttle full viewRange scans when holding a valid target
        if(attackTarget != null && (++scanCycle % 3) != 0) return;

        // 2. Scan viewRange for enemy units or non-wall buildings (let fieldCore route around gaps & pick 1-stack walls)
        Unit closestUnit = Units.closestEnemy(unit.team, unit.x, unit.y, viewRange, validTargetPred);
        Building closestBuild = findBestEnemyBuilding(viewRange, true);
        if(closestBuild != null && closestBuild.block instanceof Wall && openPath){
            closestBuild = null;
        }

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
            pathHelper.resetStuck();
            unit.vel.scl(0.6f);
            if(attackTarget != null) unit.lookAt(attackTarget);
            stopAttacking();
            return;
        }

        if(updateDash(holdFire)){
            pathHelper.resetStuck();
            return;
        }

        if(updateRetreat(false)){
            pathHelper.resetStuck();
            return;
        }

        if(sightEvasion && trySightEvasion()){
            return;
        }

        Teamc strikeTarget = findMeleeStrikeTarget(holdFire);

        // No active target: follow Pathfinder.fieldCore (open gaps first, 1-stack / lowest-HP walls second)
        if(attackTarget == null){
            sprinting = canSprintRightNow();
            Building core = getCachedEnemyCore();
            if(core != null && !holdFire && edgeDistTo(core) <= viewRange
                && !pathHelper.isPathBlockedWideTo(unit, core, unit.angleTo(core), unit.dst(core))){
                attackTarget = core;
                pathHelper.resetStuck();
            }else{
                pathHelper.updateStuck(unit);
                Building wallBlocker = pathHelper.stepFieldCore(unit, unit.speed());
                if(wallBlocker != null){
                    attackTarget = wallBlocker;
                    float ang = unit.angleTo(wallBlocker);
                    unit.movePref(Tmp.v1.trns(ang, unit.speed()));
                    if(strikeTarget == null) unit.lookAt(ang);
                }else if(strikeTarget == null){
                    faceSmoothMovement();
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
            if(!pathHelper.isPathBlockedWideTo(unit, attackTarget, aimAngle, Math.min(centerDst, lungeBurstSpeed * lungeBurstTicks))){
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
            pathHelper.updateStuck(unit);

            if(clearPathTimer <= 0f){
                clearPathTimer = 6f;
                cachedClearPath = !pathHelper.isPathBlockedWideTo(unit, attackTarget, aimAngle, centerDst);
            }

            if(cachedClearPath){
                if(pathHelper.stuckTime >= 10f){
                    Tile tile = unit.tileOn();
                    Building adj = tile != null ? pathHelper.findAdjacentEnemyBuilding(unit, tile, null) : null;
                    if(adj != null && adj != attackTarget){
                        attackTarget = adj;
                        aimAngle = unit.angleTo(adj);
                        pathHelper.resetStuck();
                    }
                }
                unit.movePref(Tmp.v1.trns(aimAngle, unit.speed()));
                if(strikeTarget == null) unit.lookAt(aimAngle);
            }else{
                // Blocked by walls: let Pathfinder.fieldCore pick open gap, 1-stack wall, or lowest-HP wall
                Building wallBlocker = pathHelper.stepFieldCore(unit, unit.speed());
                if(wallBlocker != null){
                    attackTarget = wallBlocker;
                    float bang = unit.angleTo(wallBlocker);
                    unit.movePref(Tmp.v1.trns(bang, unit.speed()));
                    if(strikeTarget == null) unit.lookAt(bang);
                }else if(strikeTarget == null){
                    faceSmoothMovement();
                }
            }
        }else{
            pathHelper.resetStuck();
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
                boolean canStep = cachedRadialPush > 0f
                    ? !pathHelper.isPathBlockedWideTo(unit, attackTarget, radAng, 10f)
                    : !isPathBlocked(radAng, 10f);
                if(canStep) Tmp.v1.add(Tmp.v2.trns(radAng, Math.abs(cachedRadialPush) * unit.speed()));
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
