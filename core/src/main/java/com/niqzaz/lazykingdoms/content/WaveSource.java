package com.niqzaz.lazykingdoms.content;

import java.util.List;

/** Indexed deterministic wave source. Only current/next schedules are materialized. */
public interface WaveSource {
    int count();
    WaveCatalog.Wave wave(int index); // zero-based
    default double hpMultiplier(int index){return 1;}
    enum Ward { NORMAL, ASH, SMALL }
    default Ward ward(){return Ward.NORMAL;}
    default boolean endless(){return false;}
    static WaveSource fixed(List<WaveCatalog.Wave> waves){
        var copy=List.copyOf(waves);
        if(copy.isEmpty())throw new IllegalArgumentException("Empty waves");
        return new WaveSource(){
            @Override public int count(){return copy.size();}
            @Override public WaveCatalog.Wave wave(int i){return copy.get(i);}
        };
    }
}
