package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.DevelopmentRules;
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
    public enum Outcome { OK, OUTSIDE, ROAD, BLOCKED, OCCUPIED, LOCKED, NOT_ENOUGH_MANA, NOT_PREP, MOVE_LOCKED, NOT_FOUND, DIFFERENT_TYPE, MAX_LEVEL, DIFFERENT_FORM, FORM_LOCKED }
    public record Unit(long id, DefenderType type, Cell cell, int paidMana, int battleLevel) {
        public Unit {
            if(type==null||cell==null||paidMana<0||battleLevel<DevelopmentRules.MIN_BATTLE_LEVEL||battleLevel>DevelopmentRules.MAX_BATTLE_LEVEL)
                throw new IllegalArgumentException("Invalid unit");
            if(type.flower()&&battleLevel!=1)throw new IllegalArgumentException("Flowers do not have battle levels");
        }
        /** Compatibility constructor for level-one units. */
        public Unit(long id, DefenderType type, Cell cell, int paidMana) { this(id,type,cell,paidMana,1); }
    }
    /** Immutable, side-effect-free result of evaluating a placement or same-type copy upgrade. */
    public record Quote(Outcome outcome, DefenderType type, Cell cell, long targetId, int fromLevel, int toLevel, int price, int manaAfter) {
        public boolean merge() { return outcome==Outcome.OK&&targetId>0; }
    }
    public record Snapshot(int mana, Phase phase, boolean firstWaveStarted, List<Unit> units) {
        public Snapshot { units=List.copyOf(units); }
    }
    private final Grid grid;
    private final Set<DefenderType> unlocked;
    private final Map<Long,Unit> units = new LinkedHashMap<>();
    private int mana;
    private long nextId=1,boardRevision,layoutRevision;
    private boolean firstWaveStarted;
    private Phase phase=Phase.PREP, previousPhase=Phase.PREP;

    private final Map<DefenderType,Integer> ranks;

    /** Historical balance replays only. Playable screens must supply a rank snapshot. */
    @Deprecated
    public PreparationBoard(Grid grid, int startingMana, Set<DefenderType> unlocked) {
        this(grid,startingMana,unlocked,Map.of(),true);
    }
    public PreparationBoard(Grid grid,int startingMana,Set<DefenderType> unlocked,Map<DefenderType,Integer> ranks) {
        this(grid,startingMana,unlocked,Map.copyOf(ranks),false);
    }
    private PreparationBoard(Grid grid,int startingMana,Set<DefenderType> unlocked,Map<DefenderType,Integer> ranks,boolean replay) {
        this.ranks=replay?null:ranks;
        if (grid==null || startingMana<0 || startingMana>999) throw new IllegalArgumentException("Invalid preparation");
        this.grid=grid; mana=startingMana; this.unlocked=Set.copyOf(unlocked);
    }
    public Grid grid() { return grid; }
    public Phase phase() { return phase; }
    public long boardRevision() { return boardRevision; }
    public long layoutRevision() { return layoutRevision; }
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
    private Quote rejected(Outcome outcome,DefenderType type,Cell cell) {
        return new Quote(outcome,type,cell,0,0,0,0,mana);
    }
    /** Evaluates a card tap without spending mana, consuming an ID or changing the board. */
    public Quote quote(DefenderType type,Cell cell) {
        if(phase!=Phase.PREP) return rejected(Outcome.NOT_PREP,type,cell);
        if(type==null||!unlocked.contains(type)) return rejected(Outcome.LOCKED,type,cell);
        if(cell==null) return rejected(Outcome.OUTSIDE,type,cell);
        Outcome guard=cellGuard(cell,-1);
        if(guard==Outcome.OCCUPIED&&!type.flower()){
            Unit current=at(cell);
            if(current.type()!=type) return rejected(Outcome.DIFFERENT_TYPE,type,cell);
            if(current.battleLevel()>=DevelopmentRules.MAX_BATTLE_LEVEL) return rejected(Outcome.MAX_LEVEL,type,cell);
            if(fieldMerges()){
                if(current.battleLevel()!=1)return rejected(Outcome.DIFFERENT_FORM,type,cell);
                if(!formOpen(current))return rejected(Outcome.FORM_LOCKED,type,cell);
            }
            if(mana<type.cost()) return rejected(Outcome.NOT_ENOUGH_MANA,type,cell);
            return new Quote(Outcome.OK,type,cell,current.id(),current.battleLevel(),current.battleLevel()+1,type.cost(),mana-type.cost());
        }
        if(guard!=Outcome.OK) return rejected(guard,type,cell);
        if(mana<type.cost()) return rejected(Outcome.NOT_ENOUGH_MANA,type,cell);
        return new Quote(Outcome.OK,type,cell,0,0,1,type.cost(),mana-type.cost());
    }
    public boolean fieldMerges(){return ranks!=null;}
    private boolean formOpen(Unit u){
        return !fieldMerges() || ranks.getOrDefault(u.type(),1)>=DevelopmentRules.rankForForm(u.battleLevel()+1);
    }
    /** A missing or stale source cannot turn a merge into a purchase. */
    public Outcome canCombine(long sourceId,long targetId){
        if(phase!=Phase.PREP)return Outcome.NOT_PREP;
        Unit from=byId(sourceId), to=byId(targetId);
        if(from==null||to==null||sourceId==targetId)return Outcome.NOT_FOUND;
        if(from.type().flower()||from.type()!=to.type())return Outcome.DIFFERENT_TYPE;
        if(from.battleLevel()!=to.battleLevel())return Outcome.DIFFERENT_FORM;
        if(to.battleLevel()>=DevelopmentRules.MAX_BATTLE_LEVEL)return Outcome.MAX_LEVEL;
        return formOpen(to)?Outcome.OK:Outcome.FORM_LOCKED;
    }
    public Outcome combine(long sourceId,long targetId){
        Outcome result=canCombine(sourceId,targetId);
        if(result!=Outcome.OK)return result;
        Unit from=byId(sourceId),to=byId(targetId);
        var next=new Unit(to.id(),to.type(),to.cell(),Math.addExact(from.paidMana(),to.paidMana()),to.battleLevel()+1);
        units.remove(sourceId);
        units.put(targetId,next);
        layoutRevision++;boardRevision++;
        return Outcome.OK;
    }
    public Outcome canDrop(long id,Cell cell){
        if(!fieldMerges())return canMove(id,cell);
        if(phase!=Phase.PREP)return Outcome.NOT_PREP;
        var target=at(cell);
        if(target!=null)return canCombine(id,target.id());
        var guard=cellGuard(cell,-1);
        return guard==Outcome.OK?Outcome.MOVE_LOCKED:guard;
    }
    public Outcome drop(long id,Cell cell){
        if(!fieldMerges())return move(id,cell);
        var result=canDrop(id,cell);
        return result==Outcome.OK?combine(id,at(cell).id()):result;
    }
    /** Capability check: a slime below level 3 during preparation; mana is checked by {@link #quote}. */
    public boolean canMerge(long id) {
        Unit unit=units.get(id);
        return phase==Phase.PREP&&unit!=null&&!unit.type().flower()&&unit.battleLevel()<DevelopmentRules.MAX_BATTLE_LEVEL&&formOpen(unit);
    }
    public Outcome canPlace(DefenderType type, Cell cell) {
        return quote(type,cell).outcome();
    }
    public Outcome place(DefenderType type, Cell cell) {
        Quote quote=quote(type,cell);
        if(quote.outcome()!=Outcome.OK) return quote.outcome();
        if(quote.merge()){
            Unit old=units.get(quote.targetId());
            if(old==null)return Outcome.NOT_FOUND;
            Unit merged=new Unit(old.id(),old.type(),old.cell(),old.paidMana()+quote.price(),quote.toLevel());
            units.put(old.id(),merged);
        }else{
            long id=nextId++;
            units.put(id,new Unit(id,type,cell,quote.price(),1));
        }
        mana=quote.manaAfter();
        layoutRevision++;boardRevision++;
        return Outcome.OK;
    }
    public Outcome canMove(long id, Cell cell) {
        if (phase!=Phase.PREP) return Outcome.NOT_PREP;
        if (fieldMerges()||firstWaveStarted) return Outcome.MOVE_LOCKED;
        if (!units.containsKey(id)) return Outcome.NOT_FOUND;
        return cellGuard(cell,id);
    }
    public Outcome move(long id, Cell cell) {
        Outcome check=canMove(id,cell);
        if (check!=Outcome.OK) return check;
        Unit old=units.get(id);
        if(old.cell().equals(cell)) return Outcome.OK;
        units.put(id,new Unit(id,old.type(),cell,old.paidMana(),old.battleLevel()));
        layoutRevision++;boardRevision++;
        return Outcome.OK;
    }
    public int refund(long id) {
        Unit unit=units.get(id);
        return unit==null?0:Math.min(999-mana,(fieldMerges()||firstWaveStarted)?unit.paidMana()/2:unit.paidMana());
    }
    public Outcome remove(long id) {
        if (phase!=Phase.PREP) return Outcome.NOT_PREP;
        if (!units.containsKey(id)) return Outcome.NOT_FOUND;
        mana+=refund(id);
        units.remove(id);
        layoutRevision++;boardRevision++;
        return Outcome.OK;
    }
    /** Guarded boundaries used by LK-03; not exposed as a playable wave in LK-02. */
    public boolean beginWave() {
        if (phase!=Phase.PREP || units.isEmpty()) return false;
        firstWaveStarted=true; phase=Phase.RUNNING; boardRevision++; return true;
    }
    public boolean finishNonFinalWave() {return finishNonFinalWave(35);}
    public boolean finishNonFinalWave(int reward) {
        if (phase!=Phase.RUNNING || reward<0 || reward>999) return false;
        mana=Math.min(999,mana+reward); phase=Phase.PREP; boardRevision++; return true;
    }
    boolean finishFromPrep(){if(phase!=Phase.PREP||!firstWaveStarted)return false;phase=Phase.VICTORY;boardRevision++;return true;}
    public boolean endBattle(boolean won) {
        if (phase!=Phase.RUNNING) return false;
        phase=won?Phase.VICTORY:Phase.DEFEAT; boardRevision++; return true;
    }
    public boolean pause() {
        if (phase!=Phase.RUNNING && phase!=Phase.PREP) return false;
        previousPhase=phase; phase=Phase.PAUSED; boardRevision++; return true;
    }
    public boolean resume() {
        if (phase!=Phase.PAUSED) return false;
        phase=previousPhase; boardRevision++; return true;
    }
}

