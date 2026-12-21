package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;

/** UI interaction state. Choosing cards and cancelling never changes the board. */
public final class PlacementSelection {
    public enum Mode { IDLE, SELECTED, INSPECT, MOVING }
    private final PreparationBoard board;
    private Mode mode=Mode.IDLE;
    private DefenderType type;
    private long id=-1;
    private Cell target;
    private PreparationBoard.Snapshot forecast;
    public PlacementSelection(PreparationBoard board) { this.board=board; }
    public Mode mode() { return mode; }
    public DefenderType type() { return type; }
    public long unitId() { return id; }
    public void select(DefenderType type) { clearTarget(); this.type=type; id=-1; mode=Mode.SELECTED; }
    public void cancel() { clearTarget(); mode=Mode.IDLE; type=null; id=-1; }
    public boolean moveSelected() {
        if (mode!=Mode.INSPECT || board.byId(id)==null || board.snapshot().firstWaveStarted() || board.snapshot().phase()!=PreparationBoard.Phase.PREP) return false;
        clearTarget(); mode=Mode.MOVING; return true;
    }
    public PreparationBoard.Outcome tap(Cell cell) {
        if (mode==Mode.SELECTED || mode==Mode.MOVING) {
            clearTarget();
            var result=mode==Mode.SELECTED ? board.canPlace(type,cell) : board.canMove(id,cell);
            if(result==PreparationBoard.Outcome.OK){target=cell;forecast=board.snapshot();}
            return result;
        }
        if (!board.grid().contains(cell)) return PreparationBoard.Outcome.OUTSIDE;
        var unit=board.at(cell);
        if (unit==null) cancel();
        else { id=unit.id(); type=unit.type(); mode=Mode.INSPECT; }
        return PreparationBoard.Outcome.OK;
    }
    public Cell target(){return target;}
    public void clearTarget(){target=null;forecast=null;}
    public PreparationBoard.Outcome confirm(){
        if(target==null)return PreparationBoard.Outcome.NOT_FOUND;
        if(!board.snapshot().equals(forecast)){clearTarget();return PreparationBoard.Outcome.NOT_FOUND;}
        var result=mode==Mode.SELECTED?board.place(type,target):mode==Mode.MOVING?board.move(id,target):PreparationBoard.Outcome.NOT_FOUND;
        if(result==PreparationBoard.Outcome.OK)cancel();else clearTarget();
        return result;
    }
    public PreparationBoard.Outcome removeSelected() {
        if (mode!=Mode.INSPECT) return PreparationBoard.Outcome.NOT_FOUND;
        var result=board.remove(id);
        if (result==PreparationBoard.Outcome.OK) cancel();
        return result;
    }
}

