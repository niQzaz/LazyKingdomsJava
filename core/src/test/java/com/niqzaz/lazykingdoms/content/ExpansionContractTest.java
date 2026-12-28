package com.niqzaz.lazykingdoms.content;

import com.niqzaz.lazykingdoms.battle.BattleLoadout;
import com.niqzaz.lazykingdoms.profile.*;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.Test;
import static org.junit.Assert.*;

/** Gates for the next authored batch. Test page boundaries even when the catalog is short. */
public class ExpansionContractTest {
    @Test public void specialistPagesDoNotLoseOrRepeatCards(){
        for(int n:new int[]{1,5,6,7,12,13,24,34,40,75}){
            var simulated=IntStream.range(0,n).boxed().toList();
            var seen=new ArrayList<Integer>();
            for(int page=0;seen.size()<n;page++){
                var cards=RosterPages.slice(simulated,page);
                assertTrue(cards.size()>0&&cards.size()<=BattleLoadout.MAX_SLIMES);
                seen.addAll(cards);
            }
            assertEquals(simulated,seen);
        }
        var ids=new HashSet<String>();
        for(int i=0;i<RosterPages.count();i++){
            assertTrue(RosterPages.slimes(i).size()<=BattleLoadout.MAX_SLIMES);
            for(var t:RosterPages.slimes(i)){
                assertTrue(ids.add(t.id()));assertEquals(i,RosterPages.index(t));
            }
        }
        for(var t:DefenderType.values()){
            if(!t.flower())assertTrue(ids.contains(t.id()));
            assertEquals(t,DefenderType.fromId(t.id()));
            if(t.specialist()){
                assertTrue(t.rewardLevel()>=1&&t.rewardLevel()<=CampaignLevel.values().length);
                assertFalse(t.element().specialist());assertFalse(t.element().flower());
            }
        }
    }
    @Test public void progressionIsSequentialAndOwnsAllStoryUnlocks(){
        var cleared=new HashSet<String>();
        var types=EnumSet.copyOf(Profile.Progress.initial().unlocked());
        for(var level:CampaignLevel.values()){
            assertEquals(level,CampaignLevel.next(cleared));
            assertTrue(level.available(cleared));assertTrue(cleared.add(level.id));
            assertTrue(level.gold(true)>level.gold(false));
            for(var t:level.unlocks)assertTrue(types.add(t));
        }
        assertTrue(cleared.contains(CampaignLevel.finale().id));
        for(var t:DefenderType.values())if(!t.specialist())assertTrue(types.contains(t));
    }
    @Test public void allOakPurchasesCanBeStoredTogether(){
        var ranks=new HashMap<String,Integer>();
        for(var node:Oak.values()){
            assertTrue(node.cost>0&&node.cost<=Wallet.SEEDS_CAP);
            assertTrue(node.parents.stream().allMatch(parent->ranks.containsKey(parent.id)));
            assertNull(ranks.put(node.id,1));
        }
        var m=new Profile.Meta(Map.of(),Map.of(),ranks,Set.of(),Set.of(),0,0,0,null,0,0,0);
        assertEquals(ranks,m.legacyRanks());
    }
}
