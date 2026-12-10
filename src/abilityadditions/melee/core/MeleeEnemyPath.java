package abilityadditions.melee.core;

import arc.math.*;
import arc.math.geom.*;
import arc.util.*;
import mindustry.*;
import mindustry.ai.*;
import mindustry.ai.Pathfinder.*;
import mindustry.async.*;
import mindustry.gen.*;
import mindustry.world.*;
import mindustry.world.blocks.defense.*;

/**
 * GroundAI-style Pathfinder.fieldCore stepper & shoulder-width wall-breach helper for Crux melee units.
 * Lets Pathfinder.fieldCore natively choose open gaps first and 1-stack / lower-HP walls second.
 */
public class MeleeEnemyPath{

    private float lastX = Float.NaN;
    private float lastY = Float.NaN;
    public float stuckTime = 0f;

    public void resetStuck(){
        stuckTime = 0f;
        lastX = Float.NaN;
        lastY = Float.NaN;
    }

    public void updateStuck(Unit unit){
        if(Float.isNaN(lastX)){
            lastX = unit.x;
            lastY = unit.y;
            stuckTime = 0f;
            return;
        }

        float expected = Math.max(0.08f, unit.speed() * 0.30f * Time.delta);
        float dx = unit.x - lastX;
        float dy = unit.y - lastY;
        if(dx * dx + dy * dy < expected * expected){
            stuckTime += Time.delta;
        }else{
            stuckTime = Math.max(0f, stuckTime - Time.delta * 2f);
        }
        lastX = unit.x;
        lastY = unit.y;
    }

    public boolean isFieldNextPassable(Unit unit){
        if(Vars.pathfinder == null) return false;
        Tile tile = unit.tileOn();
        if(tile == null) return false;
        Flowfield field = Vars.pathfinder.getField(unit.team, unit.type.flowfieldPathType, Pathfinder.fieldCore);
        if(field == null) return false;
        Tile next = field.getNextTile(tile, 0);
        return next != null && next != tile && unit.canPass(next.x, next.y);
    }

    /**
     * Advances along Pathfinder.fieldCore.
     * Returns an enemy Building/Wall if Pathfinder routes into a wall or a narrow gap wedges the unit;
     * returns null when walking cleanly along an open tile.
     */
    public @Nullable Building stepFieldCore(Unit unit, float moveSpeed){
        if(Vars.pathfinder == null || Vars.world == null) return null;
        Tile tile = unit.tileOn();
        if(tile == null) return null;

        Flowfield field = Vars.pathfinder.getField(unit.team, unit.type.flowfieldPathType, Pathfinder.fieldCore);
        if(field == null) return null;

        boolean useAvoid = unit.collisionLayer() == PhysicsProcess.layerGround && stuckTime >= 20f;
        Tile next = field.getNextTile(tile, useAvoid ? unit.id : 0);
        if(next == null) return null;

        if(!unit.canPass(next.x, next.y)){
            Building b = next.build;
            if(isValidEnemyBuild(unit, b)){
                return b;
            }
            Building adj = findAdjacentEnemyBuilding(unit, tile, next);
            if(adj != null) return adj;
            return null;
        }

        // If wedged (e.g., 9px Ixen trying to squeeze an 8px 1-tile opening), break the lowest-HP pinching wall
        if(stuckTime >= 8f){
            Building pinch = findAdjacentEnemyBuilding(unit, tile, next);
            if(pinch != null) return pinch;
        }

        if(next != tile){
            unit.movePref(Tmp.v1.trns(unit.angleTo(next.worldx(), next.worldy()), moveSpeed));
        }
        return null;
    }

    /** Shoulder-width raycast: detects enemy walls blocking a direct path or pinching a 1-tile opening. */
    public @Nullable Building findFirstEnemyBlocker(Unit unit, float angle, float checkDist){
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
                return isValidEnemyBuild(unit, tc.build) ? tc.build : null;
            }

            Tile tl = Vars.world.tileWorld(cx + px, cy + py);
            if(tl != null && tl.solid() && isValidEnemyBuild(unit, tl.build)){
                return tl.build;
            }

            Tile tr = Vars.world.tileWorld(cx - px, cy - py);
            if(tr != null && tr.solid() && isValidEnemyBuild(unit, tr.build)){
                return tr.build;
            }
        }
        return null;
    }

    public boolean isPathBlockedWideTo(Unit unit, @Nullable Teamc target, float angle, float checkDist){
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
            if(tc == null || (tc.solid() && !(target instanceof Building b && tc.build == b))) return true;

            Tile tl = Vars.world.tileWorld(cx + px, cy + py);
            if(tl == null || (tl.solid() && !(target instanceof Building b && tl.build == b))) return true;

            Tile tr = Vars.world.tileWorld(cx - px, cy - py);
            if(tr == null || (tr.solid() && !(target instanceof Building b && tr.build == b))) return true;
        }
        return false;
    }

    public @Nullable Building findAdjacentEnemyBuilding(Unit unit, Tile tile, @Nullable Tile next){
        Building best = null;
        float bestScore = Float.MAX_VALUE;

        if(next != null){
            for(int i = 0; i < Geometry.d8.length; i++){
                Point2 p = Geometry.d8[i];
                Tile t = Vars.world.tile(next.x + p.x, next.y + p.y);
                if(t != null && isValidEnemyBuild(unit, t.build)){
                    float sc = scoreAdjacent(unit, t.build);
                    if(sc < bestScore){
                        bestScore = sc;
                        best = t.build;
                    }
                }
            }
        }
        for(int i = 0; i < Geometry.d8.length; i++){
            Point2 p = Geometry.d8[i];
            Tile t = Vars.world.tile(tile.x + p.x, tile.y + p.y);
            if(t != null && isValidEnemyBuild(unit, t.build)){
                float sc = scoreAdjacent(unit, t.build);
                if(sc < bestScore){
                    bestScore = sc;
                    best = t.build;
                }
            }
        }
        return best;
    }

    private float scoreAdjacent(Unit unit, Building b){
        float d = Mathf.dst(unit.x, unit.y, b.x, b.y);
        return b.block instanceof Wall ? d + b.health * 0.05f : d - 12f;
    }

    public static boolean isValidEnemyBuild(Unit unit, @Nullable Building b){
        return b != null && b.team != unit.team && b.block.targetable && !b.dead;
    }
    }
