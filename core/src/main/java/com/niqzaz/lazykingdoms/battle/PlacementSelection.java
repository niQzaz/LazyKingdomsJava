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
    public PlacementSelection(PreparationBoard board) { this.board=board; }
    public Mode mode() { return mode; }
    public DefenderType type() { return type; }
    public long unitId() { return id; }
    public void select(DefenderType type) { this.type=type; id=-1; mode=Mode.SELECTED; }
    public void cancel() { mode=Mode.IDLE; type=null; id=-1; }
    public boolean moveSelected() {
        if (mode!=Mode.INSPECT || board.byId(id)==null || board.snapshot().firstWaveStarted() || board.snapshot().phase()!=PreparationBoard.Phase.PREP) return false;
        mode=Mode.MOVING; return true;
    }
    public PreparationBoard.Outcome tap(Cell cell) {
        if (mode==Mode.SELECTED) {
            var result=board.place(type,cell);
            if (result==PreparationBoard.Outcome.OK) cancel();
            return result;
        }
        if (mode==Mode.MOVING) {
            var result=board.move(id,cell);
            if (result==PreparationBoard.Outcome.OK) cancel();
            return result;
        }
        if (!board.grid().contains(cell)) return PreparationBoard.Outcome.OUTSIDE;
        var unit=board.at(cell);
        if (unit==null) cancel();
        else { id=unit.id(); type=unit.type(); mode=Mode.INSPECT; }
        return PreparationBoard.Outcome.OK;
    }
    public PreparationBoard.Outcome removeSelected() {
        if (mode!=Mode.INSPECT) return PreparationBoard.Outcome.NOT_FOUND;
        var result=board.remove(id);
        if (result==PreparationBoard.Outcome.OK) cancel();
        return result;
    }
}
