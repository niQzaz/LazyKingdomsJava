package com.niqzaz.lazykingdoms.content;

import java.util.*;
import java.util.function.Function;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Reward-free authored experiments: deliberately not CampaignLevel IDs or profile runs. */
public enum PilotMap {
    CROSSWIND("pilot_crosswind","Встречный ветер","Стаи быстрых врагов. Цветок молнии даёт цепные атаки."),
    CONFLUENCE("pilot_confluence","Слияние ручьёв","Пузырник замедляет врагов перед общим участком."),
    SHIELD("pilot_shield","Щитовое ущелье","Щит 4 с, уязвим 4 с. Призматик силён против босса.");
    public final String id,title,hint;
    PilotMap(String id,String title,String hint){this.id=id;this.title=title;this.hint=hint;}
    public static PilotMap find(String id){
        for(var p:values())if(p.id.equals(id))return p;
        return null;
    }
    /** Commons and deterministic campaign gifts, not cocoon luck; rank 1, no legacy buffs. */
    public static final Set<DefenderType> ROSTER=Set.of(FIRE_SLIME,WATER_SLIME,NATURE_SLIME,ELECTRIC_SLIME,
            LIGHT_SLIME,DARK_SLIME,NATURE_FLOWER,ELECTRIC_FLOWER,LIGHT_FLOWER,WATER_FLOWER,FIRE_FLOWER,DARK_FLOWER,
            BUBBLE,THORN,PRISM);
    public static final long SEED=42L;
    public record Setup(LevelLayout layout,WaveSource waves){}
    public Setup load(Function<String,String> read){
        var layout=LevelLayout.parse(read.apply("levels/"+id+".json"));
        if(!layout.id().equals(id))throw new IllegalArgumentException("Wrong pilot layout "+layout.id());
        var waves=WaveSource.fixed(WaveCatalog.parse(read.apply("levels/pilot_waves.json"),layout.waveIds()));
        for(int i=0;i<waves.count();i++)for(var g:waves.wave(i).groups())
            if(g.routeIndex()>=layout.grid().routeCount())throw new IllegalArgumentException("Pilot wave references missing entry");
        return new Setup(layout,waves);
    }
}
