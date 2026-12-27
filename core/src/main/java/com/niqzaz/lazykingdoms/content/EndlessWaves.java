package com.niqzaz.lazykingdoms.content;

import java.util.*;

/** Bounded difficulty curve; no 1000-wave preallocation. Same combat and rules as campaign. */
public final class EndlessWaves implements WaveSource {
    public static final int MAX_WAVES=1000, MIN_FINISH=3, MAX_GROUP_COUNT=40;
    private final int entries;
    public EndlessWaves(){this(1);}
    public EndlessWaves(int entries){
        if(entries<1||entries>com.niqzaz.lazykingdoms.world.Grid.MAX_ROUTES)throw new IllegalArgumentException("Bad entries");
        this.entries=entries;
    }
    public static int award(int cleared){
        if(cleared<0||cleared>MAX_WAVES)throw new IllegalArgumentException("Invalid cleared count");
        return cleared<MIN_FINISH?0:Math.min(100,5*cleared);
    }
    private static void check(int i){if(i<0||i>=MAX_WAVES)throw new IllegalArgumentException("Wave index");}
    @Override public int count(){return MAX_WAVES;}
    @Override public boolean endless(){return true;}
    @Override public double hpMultiplier(int i){check(i);return Math.min(8,1+.08*i);}
    @Override public WaveCatalog.Wave wave(int i){
        check(i);
        int n=i+1;
        int ordinary=Math.min(MAX_GROUP_COUNT,5+i/2);
        int fast=n>=2?Math.min(MAX_GROUP_COUNT,2+i/3):0;
        int special=n>=4?Math.min(MAX_GROUP_COUNT,1+i/4):0;
        int interval=Math.max(12,54-i/2),start=0;
        List<WaveCatalog.Group> groups=new ArrayList<>();
        groups.add(new WaveCatalog.Group(EnemyType.ORDINARY,ordinary,start,interval));
        start+=(ordinary-1)*interval+1;
        if(fast>0){groups.add(new WaveCatalog.Group(EnemyType.FAST,fast,start,Math.max(10,interval-8)));start+=(fast-1)*Math.max(10,interval-8)+1;}
        if(special>0)groups.add(new WaveCatalog.Group(n%2==0?EnemyType.HEAVY:EnemyType.SPECIALIST,special,start,interval));
        if(entries>1){
            // Split each pack across entrances, rotating the extra spawns every wave.
            List<WaveCatalog.Group> lanes=new ArrayList<>();
            for(var group:groups)for(int j=0;j<entries;j++){
                int amount=group.count()/entries+(j<group.count()%entries?1:0);
                if(amount>0)lanes.add(new WaveCatalog.Group(group.type(),amount,group.startTick(),
                        group.intervalTicks()*entries,(j+i)%entries));
            }
            if(n%10==0){
                int last=lanes.stream().mapToInt(g->g.startTick()+(g.count()-1)*g.intervalTicks()).max().orElseThrow();
                lanes.add(new WaveCatalog.Group(n%20==0?EnemyType.GOLEM:EnemyType.BOSS,1,last+30,1,i%entries));
            }
            groups=lanes;
        }
        return new WaveCatalog.Wave("endless_"+n,groups,n==MAX_WAVES?0:35);
    }
}
