package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.content.*;
import java.util.*;

/** Pure projections used by both the hub and the command service. */
public final class Garden {
    private Garden(){}
    public static final int RATE=10, LIMIT=8*RATE;
    private static final long HOUR=3_600_000L;
    public static final String SKIP="garden_tips_off";
    public enum Goal {
        FIRST("Пройдите Тихую тропу",1,25),
        TEAM("Откройте 4 вида слаймов",4,35),
        HATCH("Запустите инкубатор",1,30),
        FOREST("Победите Корня-исполина",8,50),
        ENDLESS("Бесконечный сад · 3 волны",3,40),
        REBIRTH("Выполните перерождение",1,75);
        public final String title,key;
        public final int target,gold;
        Goal(String title,int target,int gold){
            this.title=title;this.target=target;this.gold=gold;key="quest_"+name().toLowerCase(Locale.ROOT);
        }
        public int progress(Profile p){
            return Math.min(target,switch(this){
                case FIRST,FOREST -> p.epoch()>0?target:(int)Arrays.stream(CampaignLevel.values())
                        .filter(l->p.progress().clearedLevelIds().contains(l.id)).count();
                case TEAM -> p.progress().slimeLevels().size();
                case HATCH -> p.meta().incubatorCounter()>0?1:0;
                case ENDLESS -> Collections.max(p.meta().bestEndless().isEmpty()?List.of(0):p.meta().bestEndless().values());
                case REBIRTH -> p.epoch()>0?1:0;
            });
        }
        public boolean claimed(Profile p){return p.meta().tutorialFlags().contains(key);}
        public boolean ready(Profile p){return !claimed(p)&&progress(p)==target;}
    }
    public static boolean teach(Profile p){
        return p.epoch()==0&&p.progress().clearedLevelIds().isEmpty()&&!p.meta().tutorialFlags().contains(SKIP);
    }
    public static int ready(Profile p){return (int)Arrays.stream(Goal.values()).filter(q->q.ready(p)).count();}
    /** Earned one-time gold belongs to the current epoch, including unclaimed goals. */
    public static int readyGold(Profile p){
        return Arrays.stream(Goal.values()).filter(g->g.ready(p)).mapToInt(g->g.gold).sum();
    }
    static Profile.Meta settleBeforeRebirth(Profile p){
        var meta=p.meta();
        for(var goal:Goal.values())if(goal.ready(p))meta=flag(meta,goal.key,true);
        return meta;
    }
    static Profile.Meta update(Profile.Meta m,String flag,boolean on,long high,Long start,long pending,long remainder){
        var flags=new HashSet<>(m.tutorialFlags());
        if(flag!=null){if(on)flags.add(flag);else flags.remove(flag);}
        return new Profile.Meta(m.bestEndless(),m.challengeBest(),m.legacyRanks(),m.artifactUnlocks(),flags,
                m.elixirCount(),m.incubatorCounter(),high,start,start==null?0:RATE,pending,remainder);
    }
    static Profile.Meta flag(Profile.Meta m,String id,boolean on){
        if(on&&m.tutorialFlags().size()>=128)throw new ProfileService.SaveFailure("Нет места для новой отметки.");
        return update(m,id,on,m.lastIdleHighWater(),m.backgroundIntervalStart(),m.pendingIdleGold(),m.idleRemainder());
    }
    static Profile.Meta interval(Profile p,long now,boolean leaving){
        var m=p.meta();Long start=m.backgroundIntervalStart();
        if(leaving){
            if(start!=null||now<0||!DevelopmentRules.upgrades(p))return m;
            long from=Math.max(now,m.lastIdleHighWater());
            return update(m,null,false,from,from,m.pendingIdleGold(),m.idleRemainder());
        }
        if(start==null)return m;
        long high=Math.max(start,m.lastIdleHighWater());
        long elapsed=now<=high?0:Math.min(8*HOUR,now-high);
        long units=elapsed*m.backgroundRateSnapshot()+m.idleRemainder();
        long pending=Math.min(LIMIT,m.pendingIdleGold()+units/HOUR);
        return update(m,null,false,Math.max(now,high),null,pending,pending==LIMIT?0:units%HOUR);
    }
}
