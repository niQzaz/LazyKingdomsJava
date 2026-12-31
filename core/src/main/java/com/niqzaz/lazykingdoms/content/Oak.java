package com.niqzaz.lazykingdoms.content;

import com.niqzaz.lazykingdoms.profile.Profile;
import java.util.*;

/** Stable save keys. Dependencies can only point to earlier nodes. */
public enum Oak {
    COMBAT("Стражи",3,"+5 маны в начале боя"),
    DMG1("Колючки",5,"+5% к урону",COMBAT),
    DMG2("Шипы",8,"Ещё +5% к урону",DMG1),
    HEART("Кора",5,"+2 здоровья сердца",COMBAT),
    MANA("Исток",8,"Ещё +15 стартовой маны",HEART),

    ECONOMY("Запасы",3,"+25 золота сейчас и при каждом новом старте"),
    GOLD1("Янтарь",5,"+5% золота за уровни кампании",ECONOMY),
    GOLD2("Самоцвет",8,"Ещё +5% золота за уровни кампании",GOLD1),
    HARVEST("Урожай",5,"+1 биомасса при первой победе на каждом уровне",ECONOMY),
    NURSERY("Питомник",8,"Коконы дешевле на 10%",HARVEST),

    MAGIC("Роса",3,"+1 здоровья сердца"),
    AURA("Сияние",5,"Ауры цветов сильнее на 5%",MAGIC),
    ALCHEMY("Алхимия",5,"Открывает рецепт эликсира «Резонанс»",MAGIC),
    LAB("Гумус",8,"Компост стоит 15 биомассы вместо 20",ALCHEMY),
    MASTERY("Мастерство",12,"Уровни видов дешевле на 5%",AURA,ALCHEMY);

    public final String id,title,effect;
    public final int cost;
    public final List<Oak> parents;
    Oak(String title,int cost,String effect,Oak... parents){
        this.title=title;this.effect=effect;this.cost=cost;this.parents=List.of(parents);
        id=name().toLowerCase(Locale.ROOT);
    }
    public boolean owned(Profile p){return p.meta().legacyRanks().getOrDefault(id,0)>0;}
    public boolean available(Profile p){return !owned(p)&&parents.stream().allMatch(n->n.owned(p));}
    private int value(Profile p,int amount){return owned(p)?amount:0;}
    public static int mana(Profile p){return COMBAT.value(p,5)+MANA.value(p,15);}
    public static int heart(Profile p){return MAGIC.value(p,1)+HEART.value(p,2);}
    public static double damage(Profile p){return (100+DMG1.value(p,5)+DMG2.value(p,5))/100.0;}
    public static double aura(Profile p){return AURA.owned(p)?1.05:1;}
    public static int gold(Profile p,CampaignLevel level,boolean first){
        return level.gold(first)*(100+GOLD1.value(p,5)+GOLD2.value(p,5))/100;
    }
    public static int biomass(Profile p,CampaignLevel level,boolean first){
        return level.biomass(first)+(first?HARVEST.value(p,1):0);
    }
    public static int upgrade(Profile p,int rank){return DevelopmentRules.upgradeCost(rank)*(100-MASTERY.value(p,5))/100;}
    public static int cocoon(Profile p,Cocoon kind){return kind.cost*(100-NURSERY.value(p,10))/100;}
    public static int compost(Profile p){return DevelopmentRules.introCompost(p)?10:Recipe.COMPOST.cost-LAB.value(p,5);}
    public static String price(Profile p,Recipe r){return r==Recipe.COMPOST?compost(p)+" биомассы":r.price();}
    public static boolean finished(Profile p){return p.progress().rebirthEarnedAt()!=null;}
    public static int initialGold(Profile p){return 150+ECONOMY.value(p,25);}
    public static int developedSpecies(Profile p){
        return (int)p.progress().slimeLevels().values().stream()
            .filter(rank->rank>=DevelopmentRules.rankForForm(2)).count();
    }
    public static int diversityBonus(Profile p){
        return Math.min(3,Math.max(0,developedSpecies(p)-1));
    }
    public static long seeds(Profile p){return Math.min(20+diversityBonus(p),com.niqzaz.lazykingdoms.profile.Wallet.SEEDS_CAP-p.wallet().wisdomSeeds());}
}
