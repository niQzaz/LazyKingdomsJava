package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Authoritative placement model. All commands validate before any mutation.
 * No libGDX or rendering dependencies. Future battle engine owns wave transitions.
 */
public final class PreparationBoard {
    public enum Phase { PREP, RUNNING, PAUSED, VICTORY, DEFEAT }
    public enum Outcome { OK, OUTSIDE, ROAD, BLOCKED, OCCUPIED, LOCKED, NOT_ENOUGH_MANA, NOT_PREP, MOVE_LOCKED, NOT_FOUND }
    public record Unit(long id, DefenderType type, Cell cell, int paidMana) {}
    public record Snapshot(int mana, Phase phase, boolean firstWaveStarted, List<Unit> units) {
        public Snapshot { units=List.copyOf(units); }
    }
    private final Grid grid;
    private final Set<DefenderType> unlocked;
    private final Map<Long,Unit> units = new LinkedHashMap<>();
    private int mana;
    private long nextId=1;
    private boolean firstWaveStarted;
    private Phase phase=Phase.PREP, previousPhase=Phase.PREP;

    public PreparationBoard(Grid grid, int startingMana, Set<DefenderType> unlocked) {
        if (grid==null || startingMana<0 || startingMana>999) throw new IllegalArgumentException("Invalid preparation");
        this.grid=grid; mana=startingMana; this.unlocked=Set.copyOf(unlocked);
    }
    public Grid grid() { return grid; }
    public Snapshot snapshot() { return new Snapshot(mana,phase,firstWaveStarted,List.copyOf(units.values())); }
    public Unit at(Cell cell) {
        for (Unit unit: units.values()) if (unit.cell().equals(cell)) return unit;
        return null;
    }
    public Unit byId(long id) { return units.get(id); }
    public int mana() { return mana; }
    public boolean unlocked(DefenderType type){return unlocked.contains(type);}
    private Outcome cellGuard(Cell cell, long allowedId) {
        if (!grid.contains(cell)) return Outcome.OUTSIDE;
        if (grid.road(cell)) return Outcome.ROAD;
        if (grid.blocked().contains(cell)) return Outcome.BLOCKED;
        Unit current=at(cell);
        return current!=null && current.id()!=allowedId ? Outcome.OCCUPIED : Outcome.OK;
    }
    public Outcome canPlace(DefenderType type, Cell cell) {
        if (phase!=Phase.PREP) return Outcome.NOT_PREP;
        if (type==null || !unlocked.contains(type)) return Outcome.LOCKED;
        Outcome check=cellGuard(cell,-1);
        if (check!=Outcome.OK) return check;
        return mana<type.cost()?Outcome.NOT_ENOUGH_MANA:Outcome.OK;
    }
    public Outcome place(DefenderType type, Cell cell) {
        Outcome check=canPlace(type,cell);
        if (check!=Outcome.OK) return check;
        Unit unit=new Unit(nextId++,type,cell,type.cost());
        units.put(unit.id(),unit);
        mana-=unit.paidMana();
        return Outcome.OK;
    }
    public Outcome canMove(long id, Cell cell) {
        if (phase!=Phase.PREP) return Outcome.NOT_PREP;
        if (firstWaveStarted) return Outcome.MOVE_LOCKED;
        if (!units.containsKey(id)) return Outcome.NOT_FOUND;
        return cellGuard(cell,id);
    }
    public Outcome move(long id, Cell cell) {
        Outcome check=canMove(id,cell);
        if (check!=Outcome.OK) return check;
        Unit old=units.get(id);
        units.put(id,new Unit(id,old.type(),cell,old.paidMana()));
        return Outcome.OK;
    }
    public int refund(long id) {
        Unit unit=units.get(id);
        return unit==null?0:Math.min(999-mana,firstWaveStarted?unit.paidMana()/2:unit.paidMana());
    }
    public Outcome remove(long id) {
        if (phase!=Phase.PREP) return Outcome.NOT_PREP;
        if (!units.containsKey(id)) return Outcome.NOT_FOUND;
        mana+=refund(id);
        units.remove(id);
        return Outcome.OK;
    }
    /** Guarded boundaries used by LK-03; not exposed as a playable wave in LK-02. */
    public boolean beginWave() {
        if (phase!=Phase.PREP || units.isEmpty()) return false;
        firstWaveStarted=true; phase=Phase.RUNNING; return true;
    }
    public boolean finishNonFinalWave() {return finishNonFinalWave(35);}
    public boolean finishNonFinalWave(int reward) {
        if (phase!=Phase.RUNNING || reward<0 || reward>999) return false;
        mana=Math.min(999,mana+reward); phase=Phase.PREP; return true;
    }
    boolean finishFromPrep(){if(phase!=Phase.PREP||!firstWaveStarted)return false;phase=Phase.VICTORY;return true;}
    public boolean endBattle(boolean won) {
        if (phase!=Phase.RUNNING) return false;
        phase=won?Phase.VICTORY:Phase.DEFEAT; return true;
    }
    public boolean pause() {
        if (phase!=Phase.RUNNING && phase!=Phase.PREP) return false;
        previousPhase=phase; phase=Phase.PAUSED; return true;
    }
    public boolean resume() {
        if (phase!=Phase.PAUSED) return false;
        phase=previousPhase; return true;
    }
}

