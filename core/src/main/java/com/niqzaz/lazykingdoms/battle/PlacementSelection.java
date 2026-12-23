package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;

/**
 * UI interaction state for two-tap placement.
 *
 * <p>A card tap selects a type. A subsequent valid touchUp places, merges or moves immediately.
 * Holding a cell can set an explicit {@link #preview(Cell)} forecast; {@link #commitPreview()}
 * revalidates it before committing so a stale or repeated pointer-up can never charge twice.
 * Choosing cards, previewing and cancelling never change the board.</p>
 */
public final class PlacementSelection {
    public enum Mode { IDLE, SELECTED, INSPECT, MOVING }
    private final PreparationBoard board;
    private Mode mode=Mode.IDLE;
    private DefenderType type;
    private long id=-1;
    private Cell target;
    private PreparationBoard.Snapshot forecast;
    private PreparationBoard.Quote quote;
    private long forecastBoard=-1,forecastLayout=-1;
    public PlacementSelection(PreparationBoard board) { this.board=board; }
    public Mode mode() { return mode; }
    public DefenderType type() { return type; }
    public long unitId() { return id; }
    /** Evaluated preview for the held target; null unless a card placement is previewed. */
    public PreparationBoard.Quote quote() { return quote; }
    /** Tapping the already selected card cancels; another card switches immediately. */
    public void select(DefenderType type) {
        if(mode==Mode.SELECTED&&this.type==type){cancel();return;}
        clearPreview();this.type=type;id=-1;mode=Mode.SELECTED;
    }
    public void cancel() { clearPreview(); mode=Mode.IDLE; type=null; id=-1; }
    public boolean moveSelected() {
        if (mode!=Mode.INSPECT || board.byId(id)==null || board.snapshot().firstWaveStarted() || board.phase()!=PreparationBoard.Phase.PREP) return false;
        clearPreview(); mode=Mode.MOVING; return true;
    }
    /** Immediate two-tap commit on touchUp. Invalid actions never mutate the board. */
    public PreparationBoard.Outcome tap(Cell cell) {
        clearPreview();
        if (mode==Mode.SELECTED) {
            if(cell==null)return PreparationBoard.Outcome.OUTSIDE;
            var evaluated=board.quote(type,cell);
            if(evaluated.outcome()!=PreparationBoard.Outcome.OK)return evaluated.outcome();
            var result=board.place(type,cell);
            if(result==PreparationBoard.Outcome.OK)cancel();
            return result;
        }
        if (mode==Mode.MOVING) {
            if(cell==null)return PreparationBoard.Outcome.OUTSIDE;
            var result=board.canMove(id,cell);
            if(result!=PreparationBoard.Outcome.OK)return result;
            result=board.move(id,cell);
            if(result==PreparationBoard.Outcome.OK)cancel();
            return result;
        }
        return inspect(cell);
    }
    /** Show a forecast for a held cell without spending mana or consuming an ID. */
    public PreparationBoard.Outcome preview(Cell cell) {
        clearPreview();
        if (mode!=Mode.SELECTED && mode!=Mode.MOVING) return PreparationBoard.Outcome.NOT_FOUND;
        if(cell==null)return PreparationBoard.Outcome.OUTSIDE;
        target=cell;
        forecast=board.snapshot();forecastBoard=board.boardRevision();forecastLayout=board.layoutRevision();
        if(mode==Mode.SELECTED){
            quote=board.quote(type,cell);
            return quote.outcome();
        }
        return board.canMove(id,cell);
    }
    /** Commit a held preview after revalidating revisions, price, target and level. */
    public PreparationBoard.Outcome commitPreview() {
        if(target==null)return PreparationBoard.Outcome.NOT_FOUND;
        boolean fresh=board.snapshot().equals(forecast)&&board.boardRevision()==forecastBoard&&board.layoutRevision()==forecastLayout;
        if(!fresh){clearPreview();return PreparationBoard.Outcome.NOT_FOUND;}
        if(mode==Mode.SELECTED){
            var current=board.quote(type,target);
            // A previewed upgrade/placement must not silently turn into another intent or price.
            if(quote==null||!current.equals(quote)){clearPreview();return PreparationBoard.Outcome.NOT_FOUND;}
        }
        Cell held=target;
        var result=mode==Mode.SELECTED?board.quote(type,held).outcome():mode==Mode.MOVING?board.canMove(id,held):PreparationBoard.Outcome.NOT_FOUND;
        if(result==PreparationBoard.Outcome.OK)
            result=mode==Mode.SELECTED?board.place(type,held):board.move(id,held);
        if(result==PreparationBoard.Outcome.OK)cancel();else clearPreview();
        return result;
    }
    /** Open inspection for a defender. Empty cells clear any stale inspection. */
    public PreparationBoard.Outcome inspect(Cell cell) {
        clearPreview();
        if(cell==null||!board.grid().contains(cell))return PreparationBoard.Outcome.OUTSIDE;
        var unit=board.at(cell);
        if(unit==null){cancel();return PreparationBoard.Outcome.OK;}
        id=unit.id();type=unit.type();mode=Mode.INSPECT;
        return PreparationBoard.Outcome.OK;
    }
    public Cell target(){return target;}
    public boolean hasPreview(){return target!=null;}
    public void clearPreview(){target=null;forecast=null;quote=null;forecastBoard=-1;forecastLayout=-1;}
    public PreparationBoard.Outcome removeSelected() {
        if (mode!=Mode.INSPECT) return PreparationBoard.Outcome.NOT_FOUND;
        var result=board.remove(id);
        if (result==PreparationBoard.Outcome.OK) cancel();
        return result;
    }
}
