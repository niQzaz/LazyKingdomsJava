package com.niqzaz.lazykingdoms.content;

import java.util.*;
import com.niqzaz.lazykingdoms.content.DefenderType.Rarity;

/** Recipe 1. Shop preview and actual rolls share the same table. */
public enum Cocoon {
    MEADOW("Луговой",100,30,60,25,10,4,1),
    MAGIC("Магический",250,120,30,35,23,10,2),
    ROYAL("Королевский",600,360,10,20,35,25,10);

    public final String title;
    public final int cost,minutes;
    private final int[] weights;
    Cocoon(String title,int cost,int minutes,int... weights){
        this.title=title;this.cost=cost;this.minutes=minutes;this.weights=weights;
        if(weights.length!=Rarity.values().length||Arrays.stream(weights).sum()!=100)
            throw new IllegalArgumentException("Invalid odds");
    }
    public int percent(Rarity tier){return weights[tier.ordinal()];}
    public static List<DefenderType> pool(Rarity tier){
        return Arrays.stream(DefenderType.values()).filter(t->!t.flower()&&t.rarity()==tier).toList();
    }
    public static int biomass(Rarity tier){
        return switch(tier){
            case COMMON->10;case UNCOMMON->20;case RARE->35;case EPIC->60;case LEGENDARY->100;
        };
    }
    public boolean available(){
        for(var tier:Rarity.values())if(percent(tier)>0&&pool(tier).isEmpty())return false;
        return true;
    }
    public DefenderType roll(Random random){
        int ticket=random.nextInt(100);
        for(var tier:Rarity.values()){
            ticket-=percent(tier);
            if(ticket<0){
                var candidates=pool(tier);
                return candidates.get(random.nextInt(candidates.size()));
            }
        }
        throw new IllegalStateException("Incomplete recipe");
    }
}
