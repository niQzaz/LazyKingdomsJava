package com.niqzaz.lazykingdoms.content;

import java.util.*;
import com.niqzaz.lazykingdoms.profile.Profile;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Central progression tunables shared by service, UI and fixed-step combat. */
public final class DevelopmentRules {
    public static final int MAX_RANK=10, UNLOCK_COST=100, INCUBATOR_COST=80, DUPLICATE_BIOMASS=10,
            ELIXIR_COST=10, ELIXIR_MANA=20, ELIXIR_CAP=3;
    private DevelopmentRules(){}
    public static int upgradeCost(int rank){
        if(rank<1||rank>=MAX_RANK)throw new IllegalArgumentException("Invalid rank");
        // Integer ceil of exactly 60*(5/4)^(rank-1), avoiding floating-point rounding.
        long a=60,b=1;for(int i=1;i<rank;i++){a*=5;b*=4;}return (int)((a+b-1)/b);
    }
    public static double damage(DefenderType type,int rank){
        if(rank<1||rank>MAX_RANK)throw new IllegalArgumentException("Invalid rank");
        return type.damage()*(1+.08*(rank-1));
    }
    public static boolean upgrades(Profile p){return CampaignLevel.TWO_TURNS.available(p.progress().clearedLevelIds());}
    public static boolean incubator(Profile p){return CampaignLevel.HILL_ROOTS.available(p.progress().clearedLevelIds());}
    public static boolean elixir(Profile p){return CampaignLevel.STONE_STREAM.available(p.progress().clearedLevelIds());}
    public static List<DefenderType> nextPair(Profile p){
        var cleared=p.progress().clearedLevelIds();var next=CampaignLevel.next(cleared);
        return cleared.contains(next.id)?List.of():next.unlocks;
    }
    public static boolean purchasable(Profile p,DefenderType t){
        return upgrades(p)&&!p.progress().unlocked().contains(t)&&nextPair(p).contains(t);
    }
    public static List<DefenderType> pool(Profile p){
        // Up to four known types in fixed chronological order plus the next guaranteed pair.
        List<DefenderType> ordered=new ArrayList<>(List.of(FIRE_SLIME,NATURE_FLOWER));
        for(var l:CampaignLevel.values())ordered.addAll(l.unlocks);
        var future=nextPair(p);
        var known=ordered.stream().filter(t->p.progress().unlocked().contains(t)&&!future.contains(t)).toList();
        List<DefenderType> result=new ArrayList<>(known.subList(Math.max(0,known.size()-(6-future.size())),known.size()));
        result.addAll(future);
        return List.copyOf(result);
    }
}
