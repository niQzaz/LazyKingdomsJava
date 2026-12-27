package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

public class BattleLoadoutTest {
    @Test public void starterAndFullCollectionDefaults(){
        var starter=Set.of(FIRE_SLIME,NATURE_FLOWER);
        assertEquals(starter,BattleLoadout.defaults(starter).types());
        var full=BattleLoadout.defaults(Set.of(DefenderType.values()));
        assertEquals(9,full.types().size());
        assertEquals(6,full.types().stream().filter(t->!t.flower()).count());
        assertEquals(Set.of(NATURE_FLOWER,ELECTRIC_FLOWER,LIGHT_FLOWER),
                full.types().stream().filter(DefenderType::flower).collect(java.util.stream.Collectors.toSet()));
    }
    @Test public void everyPossibleSubsetMatchesLimits(){
        var all=DefenderType.values();
        for(int mask=0;mask<(1<<all.length);mask++){
            var choice=EnumSet.noneOf(DefenderType.class);
            for(int i=0;i<all.length;i++)if((mask&(1<<i))!=0)choice.add(all[i]);
            long slimes=choice.stream().filter(t->!t.flower()).count();
            boolean valid=slimes>=1&&slimes<=BattleLoadout.MAX_SLIMES&&choice.size()-slimes<=BattleLoadout.MAX_FLOWERS;
            if(valid)assertEquals(choice,new BattleLoadout(choice).types());
            else assertThrows(IllegalArgumentException.class,()->new BattleLoadout(choice));
        }
    }
    @Test public void choiceIsImmutableAndMustBeOwned(){
        var draft=EnumSet.of(FIRE_SLIME,NATURE_FLOWER);
        var loadout=new BattleLoadout(draft);
        draft.add(DARK_FLOWER);draft.remove(FIRE_SLIME);
        assertEquals(Set.of(FIRE_SLIME,NATURE_FLOWER),loadout.types());
        assertThrows(UnsupportedOperationException.class,()->loadout.types().clear());
        assertFalse(loadout.availableTo(Set.of(FIRE_SLIME)));
        assertTrue(loadout.availableTo(Set.of(FIRE_SLIME,NATURE_FLOWER,WATER_SLIME)));
    }
}
