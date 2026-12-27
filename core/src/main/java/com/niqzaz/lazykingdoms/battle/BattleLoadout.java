package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import java.util.EnumSet;
import java.util.Set;

/** Immutable choice of defender types for one attempt. Collection ownership is checked at entry. */
public record BattleLoadout(Set<DefenderType> types) {
    public static final int MAX_SLIMES=6, MAX_FLOWERS=3;

    public BattleLoadout {
        types=Set.copyOf(types);
        long slimes=types.stream().filter(t->!t.flower()).count();
        if(slimes<1 || slimes>MAX_SLIMES || types.size()-slimes>MAX_FLOWERS)
            throw new IllegalArgumentException("Invalid loadout size");
    }
    public boolean availableTo(Set<DefenderType> owned){return owned.containsAll(types);}
    public static BattleLoadout defaults(Set<DefenderType> owned){
        var selected=EnumSet.noneOf(DefenderType.class);
        int slimes=0,flowers=0;
        for(var t:DefenderType.values()){
            if(!owned.contains(t))continue;
            if(t.flower()){
                if(flowers<MAX_FLOWERS){selected.add(t);flowers++;}
            }else if(slimes<MAX_SLIMES){selected.add(t);slimes++;}
        }
        return new BattleLoadout(selected);
    }
}
