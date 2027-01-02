package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.CampaignLevel;
import java.util.*;
import com.niqzaz.lazykingdoms.content.Recipe;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Immutable, versioned save state. Only ProfileService creates game revisions. */
public record Profile(String profileId,long revision,long epoch,long nextRunSeq,Run activeRun,
                      Receipt lastSettlement,Wallet wallet,Progress progress,boolean largeText,
                      boolean reducedMotion,Meta meta,Incubator incubator,Laboratory laboratory) {
    public Profile(String profileId,long revision,long epoch,long nextRunSeq,Run activeRun,
                   Receipt lastSettlement,Wallet wallet,Progress progress,boolean largeText,boolean reducedMotion,Meta meta,Incubator incubator){
        this(profileId,revision,epoch,nextRunSeq,activeRun,lastSettlement,wallet,progress,largeText,reducedMotion,
             meta,incubator,Laboratory.legacy(meta.elixirCount()));
    }
    Profile labChange(Wallet funds,Laboratory lab){
        return labChange(funds,lab,meta);
    }
    Profile labChange(Wallet funds,Laboratory lab,Meta updated){
        var next=updated.inventory(lab.count(Recipe.ABUNDANCE),updated.incubatorCounter());
        return new Profile(profileId,Math.addExact(revision,1),epoch,nextRunSeq,activeRun,lastSettlement,
                funds,progress,largeText,reducedMotion,next,incubator,lab);
    }
    public Profile(String profileId,long revision,long epoch,long nextRunSeq,Run activeRun,
                   Receipt lastSettlement,Wallet wallet,Progress progress,boolean largeText,boolean reducedMotion,Meta meta){
        this(profileId,revision,epoch,nextRunSeq,activeRun,lastSettlement,wallet,progress,largeText,reducedMotion,meta,Incubator.empty());
    }
    Profile transact(Wallet funds,Progress next,Meta updated,Incubator inventory){
        return new Profile(profileId,Math.addExact(revision,1),epoch,nextRunSeq,activeRun,lastSettlement,
                funds,next,largeText,reducedMotion,updated,inventory,laboratory);
    }
    /** Compatibility constructor for saves created before the persisted reduced-motion setting. */
    public Profile(String profileId,long revision,long epoch,long nextRunSeq,Run activeRun,
                   Receipt lastSettlement,Wallet wallet,Progress progress,boolean largeText,Meta meta) {
        this(profileId,revision,epoch,nextRunSeq,activeRun,lastSettlement,wallet,progress,largeText,false,meta);
    }
    public static final int SCHEMA_VERSION=5;
    public enum Mode { CAMPAIGN, ENDLESS, CHALLENGE, ORDER }
    public enum Status { VICTORY, DEFEAT, ABANDONED }
    public record Run(long runSeq,Mode mode,String levelId,long seed,long epoch,Recipe elixir) {
        public Run(long runSeq,Mode mode,String levelId,long seed,long epoch,boolean used){
            this(runSeq,mode,levelId,seed,epoch,Recipe.legacy(used));
        }
        public boolean consumableUsed(){return elixir!=null;}
        public Run {
            if(elixir==Recipe.COMPOST||runSeq<1||epoch<0||mode==null||!validId(levelId))throw new IllegalArgumentException("Invalid run");
        }
    }
    public record Receipt(Run run,Status status,Wallet credited,Wallet overflow,boolean firstClear,
                          Set<DefenderType> newlyUnlocked,int goldVein) {
        public Receipt {
            Objects.requireNonNull(run);Objects.requireNonNull(status);Objects.requireNonNull(credited);Objects.requireNonNull(overflow);
            newlyUnlocked=Set.copyOf(newlyUnlocked);
            boolean endlessDefeat=run.mode()==Mode.ENDLESS&&status==Status.DEFEAT;
            boolean nonWin=status!=Status.VICTORY;
            if(goldVein<0||goldVein>50||
                    nonWin&&(firstClear||!newlyUnlocked.isEmpty()||goldVein!=0)||
                    nonWin&&!endlessDefeat&&(!credited.equals(Wallet.ZERO)||!overflow.equals(Wallet.ZERO))||
                    endlessDefeat&&(credited.gold()+overflow.gold()>100||credited.biomass()!=0||overflow.biomass()!=0||credited.wisdomSeeds()!=0||overflow.wisdomSeeds()!=0)||
                    run.mode()!=Mode.CAMPAIGN&&(firstClear||!newlyUnlocked.isEmpty()||credited.biomass()!=0||overflow.biomass()!=0||credited.wisdomSeeds()!=0||overflow.wisdomSeeds()!=0))
                throw new IllegalArgumentException("Invalid receipt");
        }
    }
    public record Progress(Set<DefenderType> unlocked,Map<DefenderType,Integer> slimeLevels,Set<String> clearedLevelIds,Map<String,Integer> bestStars,String rebirthEarnedAt) {
        public Progress(Set<DefenderType> unlocked,Map<DefenderType,Integer> slimeLevels,Set<String> clearedLevelIds,Map<String,Integer> bestStars){
            this(unlocked,slimeLevels,clearedLevelIds,bestStars,null);
        }
        public Progress(Set<DefenderType> unlocked,Map<DefenderType,Integer> slimeLevels,Set<String> clearedLevelIds){
            this(unlocked,slimeLevels,clearedLevelIds,Map.of());
        }
        public int stars(String id){return bestStars.getOrDefault(id,clearedLevelIds.contains(id)?1:0);}
        Progress rate(String id,int score){
            if(score<=stars(id))return this;
            var next=new HashMap<>(bestStars);next.put(id,score);
            return new Progress(unlocked,slimeLevels,clearedLevelIds,next,rebirthEarnedAt);
        }
        public Progress {
            unlocked=Set.copyOf(unlocked);slimeLevels=Map.copyOf(slimeLevels);clearedLevelIds=ids(clearedLevelIds,256);
            bestStars=boundedMap(bestStars,256,3);
            if(!clearedLevelIds.containsAll(bestStars.keySet())||bestStars.containsValue(0))
                throw new IllegalArgumentException("Invalid campaign rating");
            if(rebirthEarnedAt!=null&&(!clearedLevelIds.contains(rebirthEarnedAt)||!CampaignLevel.byId(rebirthEarnedAt).rebirthMilestone()))
                throw new IllegalArgumentException("Invalid rebirth entitlement");
            if(!unlocked.containsAll(Set.of(FIRE_SLIME,NATURE_FLOWER))||
                    !slimeLevels.keySet().equals(unlocked.stream().filter(t->!t.flower()).collect(java.util.stream.Collectors.toSet()))||
                    slimeLevels.values().stream().anyMatch(v->v<1||v>10))throw new IllegalArgumentException("Invalid unlocked/rank set");
            for(var level:com.niqzaz.lazykingdoms.content.CampaignLevel.values())
                if(clearedLevelIds.contains(level.id)&&(!level.available(clearedLevelIds)||!unlocked.containsAll(level.unlocks)))
                    throw new IllegalArgumentException("First-clear unlocks or prerequisite missing");
        }
        public static Progress initial(){return new Progress(Set.of(FIRE_SLIME,NATURE_FLOWER),Map.of(FIRE_SLIME,1),Set.of());}
        Progress unlock(Set<DefenderType> award){
            var next=EnumSet.copyOf(unlocked);next.addAll(award);
            var levels=new EnumMap<DefenderType,Integer>(DefenderType.class);levels.putAll(slimeLevels);
            for(var t:next)if(!t.flower())levels.putIfAbsent(t,1);
            return new Progress(next,levels,clearedLevelIds,bestStars,rebirthEarnedAt);
        }
        Progress upgrade(DefenderType t){
            var levels=new EnumMap<DefenderType,Integer>(DefenderType.class);levels.putAll(slimeLevels);
            levels.put(t,levels.get(t)+1);return new Progress(unlocked,levels,clearedLevelIds,bestStars,rebirthEarnedAt);
        }
        Progress clear(String level,Set<DefenderType> award){
            var next=EnumSet.copyOf(unlocked);next.addAll(award);
            var levels=new EnumMap<DefenderType,Integer>(DefenderType.class);levels.putAll(slimeLevels);
            for(var t:next)if(!t.flower())levels.putIfAbsent(t,1);
            var cleared=new HashSet<>(clearedLevelIds);cleared.add(level);
            // Award only on a newly cleared current finale; keep previously earned rights.
            String earned=rebirthEarnedAt;
            if(earned==null&&!clearedLevelIds.contains(level)&&CampaignLevel.finale().id.equals(level))earned=level;
            return new Progress(next,levels,cleared,bestStars,earned);
        }
    }
    /** Persistent records and oak purchases. Existing v4 saves use the same fields. */
    public record Meta(Map<String,Integer> bestEndless,Map<String,Integer> challengeBest,Map<String,Integer> legacyRanks,
                       Set<String> artifactUnlocks,Set<String> tutorialFlags,int elixirCount,long incubatorCounter,
                       long lastIdleHighWater,Long backgroundIntervalStart,int backgroundRateSnapshot,long pendingIdleGold,long idleRemainder) {
        public Meta {
            bestEndless=boundedMap(bestEndless,256,1000);challengeBest=boundedMap(challengeBest,256,1_000_000);
            legacyRanks=boundedMap(legacyRanks,96,3);artifactUnlocks=ids(artifactUnlocks,64);tutorialFlags=ids(tutorialFlags,128);
            if(elixirCount<0||elixirCount>3||incubatorCounter<0||lastIdleHighWater<0||
                    (backgroundIntervalStart!=null&&(backgroundIntervalStart<0||backgroundRateSnapshot<=0))||
                    (backgroundIntervalStart==null&&backgroundRateSnapshot!=0)||backgroundRateSnapshot<0||backgroundRateSnapshot>100_000||
                    pendingIdleGold<0||pendingIdleGold>1000||idleRemainder<0||idleRemainder>=3_600_000)
                throw new IllegalArgumentException("Invalid meta state");
        }
        Meta learn(String id){
            var ranks=new HashMap<>(legacyRanks);ranks.put(id,1);
            return new Meta(bestEndless,challengeBest,ranks,artifactUnlocks,tutorialFlags,elixirCount,incubatorCounter,
                    lastIdleHighWater,backgroundIntervalStart,backgroundRateSnapshot,pendingIdleGold,idleRemainder);
        }
        Meta reborn(){
            return new Meta(bestEndless,challengeBest,legacyRanks,artifactUnlocks,tutorialFlags,0,incubatorCounter,
                    lastIdleHighWater,null,0,0,0);
        }
        Meta inventory(int elixirs,long counter){
            return new Meta(bestEndless,challengeBest,legacyRanks,artifactUnlocks,tutorialFlags,elixirs,counter,lastIdleHighWater,backgroundIntervalStart,backgroundRateSnapshot,pendingIdleGold,idleRemainder);
        }
        Meta recordEndless(String level,int score){
            var next=new HashMap<>(bestEndless);next.merge(level,score,Math::max);
            return records(next,challengeBest);
        }
        Meta recordChallenge(String key,int score){
            var next=new TreeMap<>(challengeBest);
            if(!next.containsKey(key)&&next.size()>=256){
                // Keep stronger records; deterministic tie break by key. Bounded storage.
                var weakest=next.entrySet().stream().min(Comparator.<Map.Entry<String,Integer>>comparingInt(Map.Entry::getValue).thenComparing(Map.Entry::getKey)).orElseThrow();
                if(weakest.getValue()>score)return this;
                next.remove(weakest.getKey());
            }
            next.merge(key,score,Math::max);
            return records(bestEndless,next);
        }
        private Meta records(Map<String,Integer> endless,Map<String,Integer> challenges){
            return new Meta(endless,challenges,legacyRanks,artifactUnlocks,tutorialFlags,elixirCount,incubatorCounter,lastIdleHighWater,backgroundIntervalStart,backgroundRateSnapshot,pendingIdleGold,idleRemainder);
        }
        public static Meta initial(){return new Meta(Map.of(),Map.of(),Map.of(),Set.of(),Set.of(),0,0,0,null,0,0,0);}
    }
    public Profile {
        try{if(!UUID.fromString(profileId).toString().equals(profileId))throw new IllegalArgumentException("Invalid profile ID");}
        catch(RuntimeException e){throw new IllegalArgumentException("Invalid profile ID",e);}
        Objects.requireNonNull(incubator);Objects.requireNonNull(wallet);Objects.requireNonNull(progress);Objects.requireNonNull(meta);
        Objects.requireNonNull(laboratory);
        if(laboratory.count(Recipe.ABUNDANCE)!=meta.elixirCount()||
                laboratory.job()!=null&&laboratory.job().id()>revision)throw new IllegalArgumentException("Invalid laboratory state");
        long settled=lastSettlement==null?0:lastSettlement.run.runSeq;
        if(revision<0||epoch<0||nextRunSeq<1||settled>=nextRunSeq||
                (lastSettlement!=null&&lastSettlement.run.epoch>epoch)||
                (activeRun!=null&&(activeRun.epoch!=epoch||activeRun.runSeq!=nextRunSeq-1||activeRun.runSeq<=settled))||
                (activeRun==null&&settled!=nextRunSeq-1))
            throw new IllegalArgumentException("Inconsistent run/revision state");
    }
    public static Profile fresh(boolean largeText){
        return new Profile(UUID.randomUUID().toString(),0,0,1,null,null,new Wallet(150,0,0),Progress.initial(),largeText,false,Meta.initial());
    }
    public long lastSettledRunSeq(){return lastSettlement==null?0:lastSettlement.run.runSeq;}
    Profile start(Run run){
        var lab=laboratory.consume(run.elixir());
        var updated=meta.inventory(lab.count(Recipe.ABUNDANCE),meta.incubatorCounter());
        return new Profile(profileId,Math.addExact(revision,1),epoch,Math.addExact(nextRunSeq,1),run,lastSettlement,wallet,progress,largeText,reducedMotion,updated,incubator,lab);
    }
    Profile develop(Wallet funds,Progress progress,Meta meta){return new Profile(profileId,Math.addExact(revision,1),epoch,nextRunSeq,activeRun,lastSettlement,funds,progress,largeText,reducedMotion,meta,incubator,laboratory);}
    Profile settle(Receipt receipt,Wallet newWallet,Progress newProgress){
        return settle(receipt,newWallet,newProgress,meta);
    }
    Profile settle(Receipt receipt,Wallet newWallet,Progress newProgress,Meta newMeta){
        return new Profile(profileId,Math.addExact(revision,1),epoch,nextRunSeq,null,receipt,newWallet,newProgress,largeText,reducedMotion,newMeta,incubator,laboratory);
    }
    Profile settings(boolean value){return settings(value,reducedMotion);}
    Profile settings(boolean largeText,boolean reducedMotion){
        return new Profile(profileId,Math.addExact(revision,1),epoch,nextRunSeq,activeRun,lastSettlement,wallet,progress,largeText,reducedMotion,meta,incubator,laboratory);
    }
    Profile migrated(){return new Profile(profileId,Math.addExact(revision,1),epoch,nextRunSeq,activeRun,lastSettlement,wallet,progress,largeText,reducedMotion,meta,incubator,laboratory);}
    private static boolean validId(String s){return s!=null&&s.matches("[a-z][a-z0-9_]{0,63}");}
    private static Set<String> ids(Set<String> values,int cap){
        var result=Set.copyOf(values);
        if(result.size()>cap||result.stream().anyMatch(v->!validId(v)))throw new IllegalArgumentException("Invalid ID set");
        return result;
    }
    private static Map<String,Integer> boundedMap(Map<String,Integer> values,int cap,int max){
        var result=Map.copyOf(values);
        if(result.size()>cap||result.entrySet().stream().anyMatch(e->!validId(e.getKey())||e.getValue()<0||e.getValue()>max))
            throw new IllegalArgumentException("Invalid record map");
        return result;
    }
}
