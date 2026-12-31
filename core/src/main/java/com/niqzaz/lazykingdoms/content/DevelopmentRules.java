package com.niqzaz.lazykingdoms.content;

import java.util.*;
import com.niqzaz.lazykingdoms.profile.Profile;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Central progression tunables shared by service, UI and fixed-step combat. */
public final class DevelopmentRules {
    public static final int MAX_RANK=10,
            ELIXIR_MANA=20, ELIXIR_CAP=3;
    public static final int MIN_BATTLE_LEVEL=1, MAX_BATTLE_LEVEL=3;
    private static final double[] BATTLE_LEVEL_MULTIPLIER={0,1.0,1.65,2.25};
    /** Provisional V4 playtest thresholds, independent of the battle damage table. */
    public static int rankForForm(int form){
        return switch(form){
            case 1 -> 1;
            case 2 -> 5;
            case 3 -> 10;
            default -> throw new IllegalArgumentException("Unknown form");
        };
    }
    private DevelopmentRules(){}
    public static final String FIRST_COMPOST = "intro_compost_started", FIRST_ELIXIR = "intro_elixir_started";
    public static boolean introCompost(Profile p){return p.epoch()==0&&!p.meta().tutorialFlags().contains(FIRST_COMPOST);}
    public static boolean introElixir(Profile p,Recipe r){return r!=Recipe.COMPOST&&r!=Recipe.RESONANCE&&p.epoch()==0&&!p.meta().tutorialFlags().contains(FIRST_ELIXIR);}
    public static int recipeMinutes(Profile p,Recipe r){
        if(r==Recipe.COMPOST&&introCompost(p))return 1;
        return introElixir(p,r)?2:r.minutes;
    }
    public static int cocoonMinutes(Profile p,Cocoon c){
        return p.epoch()==0&&p.meta().incubatorCounter()==0&&c==Cocoon.MEADOW?3:c.minutes;
    }
    /** Alternative payment only for the four steps towards form II. */
    public static int biomassCost(int rank){
        if(rank<1||rank>=rankForForm(2))throw new IllegalArgumentException("Only early ranks");
        return 5*(rank+1);
    }
    public static int upgradeCost(int rank){
        if(rank<1||rank>=MAX_RANK)throw new IllegalArgumentException("Invalid rank");
        // Integer ceil of exactly 60*(5/4)^(rank-1), avoiding floating-point rounding.
        long a=60,b=1;for(int i=1;i<rank;i++){a*=5;b*=4;}return (int)((a+b-1)/b);
    }
    public static double damage(DefenderType type,int rank){
        return damage(type,rank,MIN_BATTLE_LEVEL);
    }
    public static double damage(DefenderType type,int rank,int battleLevel){
        if(type==null)throw new IllegalArgumentException("Invalid defender");
        if(rank<1||rank>MAX_RANK)throw new IllegalArgumentException("Invalid rank");
        if(battleLevel<MIN_BATTLE_LEVEL||battleLevel>MAX_BATTLE_LEVEL)throw new IllegalArgumentException("Invalid battle level");
        // Rank is permanent profile progression; battleLevel is a local copy in this battle only.
        return type.damage()*(1+.08*(rank-1))*BATTLE_LEVEL_MULTIPLIER[battleLevel];
    }
    public static boolean upgrades(Profile p){return p.epoch()>0||CampaignLevel.TWO_TURNS.available(p.progress().clearedLevelIds());}
    public static boolean incubator(Profile p){return p.epoch()>0||CampaignLevel.TWO_TURNS.available(p.progress().clearedLevelIds());}
    public static boolean alchemy(Profile p){return p.meta().legacyRanks().getOrDefault("alchemy",0)>0;}
    public static boolean elixir(Profile p){return p.epoch()>0||CampaignLevel.STONE_STREAM.available(p.progress().clearedLevelIds());}
    public static List<DefenderType> nextPair(Profile p){
        var cleared=p.progress().clearedLevelIds();var next=CampaignLevel.next(cleared);
        return cleared.contains(next.id)?List.of():next.unlocks;
    }
    /** Optional story rewards work retroactively without changing old save invariants. */
    public static boolean claimable(Profile p,DefenderType type){
        return type!=null&&type.specialist()&&!p.progress().unlocked().contains(type)
                &&(p.epoch()>0||p.progress().clearedLevelIds().contains(CampaignLevel.values()[type.rewardLevel()-1].id));
    }
}
