package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.BattleLoadout;
import com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import com.niqzaz.lazykingdoms.content.*;
import java.util.*;

/** Sole authority for profile commands and reward settlement; UI cannot set balances. */
public final class ProfileService {
    public static final class SaveFailure extends IllegalStateException {
        public SaveFailure(String message){super(message);}
    }
    private final SaveRepository repository;
    private Profile profile;
    private String notice="";
    private final java.util.function.LongSupplier clock;
    public ProfileService(SaveRepository repository){this(repository,System::currentTimeMillis);}
    public long now(){return clock.getAsLong();}
    public ProfileService(SaveRepository repository,java.util.function.LongSupplier clock){
        this.repository=Objects.requireNonNull(repository);this.clock=Objects.requireNonNull(clock);
    }
    public SaveRepository.Loaded open(boolean legacyLargeText,boolean reset){
        profile=null;notice="";
        var loaded=reset?repository.resetCorrupt(legacyLargeText):repository.open(legacyLargeText);
        if(!loaded.ready())return loaded;
        profile=loaded.profile();notice=loaded.notice();
        if(profile.activeRun()!=null){
            try{abandon(profile.activeRun());notice+=(notice.isEmpty()?"":"\n")+"Незавершённый бой отменён без награды.";}
            catch(SaveFailure e){profile=null;return new SaveRepository.Loaded(SaveRepository.LoadStatus.IO,null,"Не удалось закрыть незавершённый бой. Повторите сохранение.");}
        }
        try{background(false);}
        catch(SaveFailure e){profile=null;return new SaveRepository.Loaded(SaveRepository.LoadStatus.IO,null,"Не удалось обновить доход. Повторите загрузку.");}
        return new SaveRepository.Loaded(loaded.status(),profile,notice);
    }
    public Profile snapshot(){if(profile==null)throw new SaveFailure("Профиль не загружен.");return profile;}
    public String notice(){return notice;}
    public void clearNotice(){notice="";}
    private void commit(Profile next){
        var result=repository.commit(snapshot(),next);
        if(result!=SaveRepository.CommitStatus.SUCCESS)throw new SaveFailure(result==SaveRepository.CommitStatus.CONFLICT?"Сохранение изменилось. Перезапустите игру.":"Не удалось записать сохранение. Повторите попытку.");
        profile=next;
    }
    public void setLargeText(boolean value){var p=snapshot();if(p.largeText()!=value)commit(p.settings(value,p.reducedMotion()));}
    public void setReducedMotion(boolean value){var p=snapshot();if(p.reducedMotion()!=value)commit(p.settings(p.largeText(),value));}
    /** Playable modes share this guard before an attempt ID or consumable is committed. */
    public Profile.Run beginSelected(Profile.Mode mode,String map,long seed,boolean elixir,BattleLoadout loadout){return beginSelected(mode,map,seed,Recipe.legacy(elixir),loadout);}
    public Profile.Run beginSelected(Profile.Mode mode,String map,long seed,Recipe elixir,BattleLoadout loadout){
        if(loadout==null||!loadout.availableTo(snapshot().progress().unlocked()))
            throw new SaveFailure("В отряде есть недоступные виды. Выберите состав заново.");
        return switch(mode){
            case CAMPAIGN -> beginCampaign(map,elixir);
            case ENDLESS -> beginEndless(map,elixir);
            case CHALLENGE -> beginChallenge(seed,elixir);
            case ORDER -> {
                var job=RoyalOrder.find(map);
                var p=snapshot();
                if(p.epoch()<1||elixir!=null||seed!=job.road().seed)
                    throw new SaveFailure("Заказы доступны после перерождения, без эликсиров.");
                var flags=p.meta().tutorialFlags();
                int needed=(job.won(flags)?0:1)+(job.clean(flags)?0:1);
                if(flags.size()+needed>128)throw new SaveFailure("Нет места для отметки заказа.");
                if(job.second()&&!job.road().first().won(flags))
                    throw new SaveFailure("Сначала защити дорогу в первом бою.");
                yield begin(mode,map,seed,null);
            }
        };
    }
    public Profile.Run beginCampaign(String levelId){return beginCampaign(levelId,false);}
    public Profile.Run beginCampaign(String levelId,boolean useElixir){return beginCampaign(levelId,Recipe.legacy(useElixir));}
    public Profile.Run beginCampaign(String levelId,Recipe useElixir){
        var p=snapshot();
        var level=CampaignLevel.byId(levelId);
        if(!level.available(p.progress().clearedLevelIds()))throw new SaveFailure("Сначала пройдите предыдущий уровень.");
        return begin(Profile.Mode.CAMPAIGN,levelId,UUID.randomUUID().getLeastSignificantBits(),useElixir);
    }
    public static boolean endlessUnlocked(Profile p){return p.epoch()>0||p.progress().clearedLevelIds().contains(CampaignLevel.TWILIGHT_GARDEN.id);}
    public static boolean challengeUnlocked(Profile p){return p.epoch()>0||p.progress().clearedLevelIds().contains(CampaignLevel.GROVE_DEPTHS.id);}
    public Profile.Run beginEndless(String mapId,boolean useElixir){return beginEndless(mapId,Recipe.legacy(useElixir));}
    public Profile.Run beginEndless(String mapId,Recipe useElixir){
        if(!endlessUnlocked(snapshot())||!endlessMap(snapshot(),CampaignLevel.byId(mapId)))
            throw new SaveFailure("Бесконечный режим или карта ещё закрыты.");
        return begin(Profile.Mode.ENDLESS,mapId,UUID.randomUUID().getLeastSignificantBits(),useElixir);
    }
    public Profile.Run beginChallenge(long seed,boolean useElixir){return beginChallenge(seed,Recipe.legacy(useElixir));}
    public Profile.Run beginChallenge(long seed,Recipe useElixir){
        ChallengeGenerator.check(seed);
        if(!challengeUnlocked(snapshot()))throw new SaveFailure("Сначала пройдите уровень 6.");
        return begin(Profile.Mode.CHALLENGE,ChallengeGenerator.LEVEL_ID,seed,useElixir);
    }
    private Profile.Run begin(Profile.Mode mode,String levelId,long seed,Recipe useElixir){
        var p=snapshot();
        if(useElixir!=null&&(!DevelopmentRules.elixir(p)||p.laboratory().count(useElixir)==0))throw new SaveFailure("Нет готового эликсира.");
        if(p.activeRun()!=null)throw new SaveFailure("Предыдущий бой ещё не закрыт.");
        var run=new Profile.Run(p.nextRunSeq(),mode,levelId,seed,p.epoch(),useElixir);
        commit(p.start(run));return run;
    }
    public Profile.Receipt finishCampaign(Profile.Run run,BattleSimulation battle){
        if(battle.phase()!=Phase.VICTORY&&battle.phase()!=Phase.DEFEAT)throw new IllegalArgumentException("Battle not terminal");
        return settle(run,battle.phase()==Phase.VICTORY?Profile.Status.VICTORY:Profile.Status.DEFEAT,battle.rewardGold(),CampaignLevel.stars(battle.snapshot().leaks()));
    }
    public Profile.Receipt finishRun(Profile.Run run,BattleSimulation battle){
        if(run.mode()==Profile.Mode.CAMPAIGN)return finishCampaign(run,battle);
        if(battle.phase()!=Phase.VICTORY&&battle.phase()!=Phase.DEFEAT)throw new IllegalArgumentException("Battle not terminal");
        if(battle.endless()!=(run.mode()==Profile.Mode.ENDLESS))throw new IllegalArgumentException("Mode mismatch");
        if(run.mode()==Profile.Mode.ORDER){
            var job=RoyalOrder.find(run.levelId());
            if(!job.equals(battle.order()))throw new IllegalArgumentException("Order mismatch");
            return settleOrder(run,job,battle.phase()==Phase.VICTORY,battle.snapshot().leaks()==0);
        }
        return settleSpecial(run,battle.phase()==Phase.VICTORY?Profile.Status.VICTORY:Profile.Status.DEFEAT,
                battle.clearedWaves(),battle.snapshot().heart(),battle.rewardGold());
    }
    // One atomic revision records best marks, the unique payout and the attempt receipt.
    private Profile.Receipt settleOrder(Profile.Run run,RoyalOrder.Mission job,boolean won,boolean clean){
        var p=snapshot();
        if(p.lastSettlement()!=null&&p.lastSettlement().run().equals(run))return p.lastSettlement();
        if(!run.equals(p.activeRun()))throw new SaveFailure("Этот заказ уже закрыт.");
        var meta=p.meta();
        boolean pay=won&&job.second()&&!job.won(meta.tutorialFlags());
        if(won){
            if(!job.won(meta.tutorialFlags()))meta=Garden.flag(meta,job.id(),true);
            if(clean&&!job.clean(meta.tutorialFlags()))meta=Garden.flag(meta,job.id()+"_clean",true);
        }
        var grant=p.wallet().grant(new Wallet(pay?RoyalOrder.REWARD:0,0,0));
        var receipt=new Profile.Receipt(run,won?Profile.Status.VICTORY:Profile.Status.DEFEAT,
                grant.credited(),grant.overflow(),false,Set.of(),0);
        commit(p.settle(receipt,grant.balance(),p.progress(),meta));return receipt;
    }
    public Profile.Receipt abandon(Profile.Run run){
        return run.mode()==Profile.Mode.CAMPAIGN?settle(run,Profile.Status.ABANDONED,0):settleSpecial(run,Profile.Status.ABANDONED,0,0,0);
    }
    Profile.Receipt settleSpecial(Profile.Run run,Profile.Status status,int cleared,int heart,int bonus){
        var p=snapshot();
        if(p.lastSettlement()!=null&&p.lastSettlement().run().equals(run))return p.lastSettlement();
        if(!run.equals(p.activeRun())||run.epoch()!=p.epoch()||run.mode()==Profile.Mode.CAMPAIGN)
            throw new SaveFailure("Устаревший или неизвестный бой.");
        if(run.mode()==Profile.Mode.ORDER&&status!=Profile.Status.ABANDONED)throw new IllegalArgumentException("Order requires a battle");
        if(cleared<0||cleared>EndlessWaves.MAX_WAVES||heart<0||heart>20+Oak.heart(p)+Recipe.heartBonus(run.elixir())||bonus<0||bonus>50||
                status!=Profile.Status.VICTORY&&bonus!=0||status==Profile.Status.ABANDONED&&(cleared!=0||heart!=0))
            throw new IllegalArgumentException("Invalid result");
        long gold=0;var meta=p.meta();
        if(status!=Profile.Status.ABANDONED){
            if(run.mode()==Profile.Mode.ENDLESS){
                if(status==Profile.Status.VICTORY&&(cleared<EndlessWaves.MIN_FINISH||heart==0)||status==Profile.Status.DEFEAT&&heart!=0)
                    throw new IllegalArgumentException("Invalid endless result");
                if(cleared>=EndlessWaves.MIN_FINISH){
                    gold=EndlessWaves.award(cleared)+bonus;meta=meta.recordEndless(run.levelId(),cleared);
                }
            }else{
                if(cleared>ChallengeGenerator.WAVE_COUNT||status==Profile.Status.VICTORY&&(cleared!=ChallengeGenerator.WAVE_COUNT||heart==0)||
                        status==Profile.Status.DEFEAT&&(heart!=0||cleared==ChallengeGenerator.WAVE_COUNT))
                    throw new IllegalArgumentException("Invalid challenge result");
                if(status==Profile.Status.VICTORY){gold=45+bonus;meta=meta.recordChallenge(ChallengeGenerator.key(run.seed()),heart);}
            }
        }
        var grant=p.wallet().grant(new Wallet(gold,0,0));
        var receipt=new Profile.Receipt(run,status,grant.credited(),grant.overflow(),false,Set.of(),bonus);
        commit(p.settle(receipt,grant.balance(),p.progress(),meta));return receipt;
    }
    // Package-private deterministic command boundary for tests; UI must pass actual terminal battle.
    Profile.Receipt settle(Profile.Run run,Profile.Status status,int bonus){return settle(run,status,bonus,1);}
    private Profile.Receipt settle(Profile.Run run,Profile.Status status,int bonus,int stars){
        var p=snapshot();Objects.requireNonNull(run);Objects.requireNonNull(status);
        if(p.lastSettlement()!=null&&p.lastSettlement().run().equals(run))return p.lastSettlement();
        if(!run.equals(p.activeRun())||run.epoch()!=p.epoch()||run.mode()!=Profile.Mode.CAMPAIGN)
            throw new SaveFailure("Устаревший или неизвестный бой.");
        if(bonus<0||bonus>50||status!=Profile.Status.VICTORY&&bonus!=0)throw new IllegalArgumentException("Invalid reward");
        var level=CampaignLevel.byId(run.levelId());var progression=p.progress();boolean first=false;Set<DefenderType> newly=Set.of();Wallet award=Wallet.ZERO;
        if(status==Profile.Status.VICTORY){
            first=!progression.clearedLevelIds().contains(run.levelId());
            award=new Wallet(Oak.gold(p,level,first)+bonus,Oak.biomass(p,level,first),0);
            if(first){
                var unlock=Set.copyOf(level.unlocks);
                var delta=EnumSet.noneOf(DefenderType.class);delta.addAll(unlock);delta.removeAll(progression.unlocked());newly=Set.copyOf(delta);
                progression=progression.clear(run.levelId(),unlock);
            }
            progression=progression.rate(run.levelId(),stars);
        }
        var grant=p.wallet().grant(award);
        var receipt=new Profile.Receipt(run,status,grant.credited(),grant.overflow(),first,newly,bonus);
        commit(p.settle(receipt,grant.balance(),progression));return receipt;
    }

    private Profile development(long revision){
        var p=snapshot();
        if(p.activeRun()!=null||p.revision()!=revision)throw new SaveFailure("Действие устарело. Откройте развитие заново.");
        return p;
    }
    private Wallet debit(Profile p,Wallet amount){
        return p.wallet().debit(amount).orElseThrow(()->new SaveFailure("Недостаточно ресурсов."));
    }
    public static boolean endlessMap(Profile p,CampaignLevel level){
        return p.epoch()>0||p.progress().clearedLevelIds().contains(level.id);
    }
    public void tips(long revision,boolean enabled){
        var p=development(revision);
        commit(p.develop(p.wallet(),p.progress(),Garden.flag(p.meta(),Garden.SKIP,!enabled)));
    }
    public void claimGoal(long revision,Garden.Goal goal){
        var p=development(revision);
        if(goal==null||!goal.ready(p))throw new SaveFailure("Награда пока недоступна.");
        var grant=p.wallet().grant(new Wallet(goal.gold,0,0));
        if(grant.overflow().gold()!=0)throw new SaveFailure("Сначала потратьте часть золота.");
        commit(p.develop(grant.balance(),p.progress(),Garden.flag(p.meta(),goal.key,true)));
    }
    public void claimReadyGoals(long revision){
        var p=development(revision);
        int gold=Garden.readyGold(p);
        var grant=p.wallet().grant(new Wallet(gold,0,0));
        if(gold==0||grant.overflow().gold()!=0)throw new SaveFailure("Нет наград или сначала потратьте часть золота.");
        commit(p.develop(grant.balance(),p.progress(),Garden.settleBeforeRebirth(p)));
    }
    public void claimIdle(long revision){
        var p=development(revision);var m=p.meta();
        var grant=p.wallet().grant(new Wallet(m.pendingIdleGold(),0,0));
        if(grant.credited().gold()==0)throw new SaveFailure("Нет дохода или кошелёк заполнен.");
        var next=Garden.update(m,null,false,m.lastIdleHighWater(),m.backgroundIntervalStart(),
                grant.overflow().gold(),m.idleRemainder());
        commit(p.develop(grant.balance(),p.progress(),next));
    }
    public void background(boolean leaving){
        if(profile==null)return;
        var p=profile;var m=Garden.interval(p,clock.getAsLong(),leaving);
        if(m!=p.meta())commit(p.develop(p.wallet(),p.progress(),m));
    }
    public void learn(long revision,Oak node){
        var p=development(revision);
        if(node==null||!node.available(p))throw new SaveFailure("Узел уже открыт или недоступен.");
        var funds=debit(p,new Wallet(0,0,node.cost));
        if(node==Oak.ECONOMY)funds=funds.grant(new Wallet(25,0,0)).balance();
        commit(p.develop(funds,p.progress(),p.meta().learn(node.id)));
    }
    // Compare-and-swap on the displayed profile revision. Replays cannot grant seeds twice.
    public void rebirth(long revision){
        var p=development(revision);
        if(!Oak.finished(p)||p.epoch()==Long.MAX_VALUE)throw new SaveFailure("Сначала завершите кампанию.");
        var levels=new EnumMap<DefenderType,Integer>(DefenderType.class);
        p.progress().slimeLevels().keySet().forEach(t->levels.put(t,1));
        var reset=new Profile.Progress(p.progress().unlocked(),levels,Set.of());
        var wallet=new Wallet(Oak.initialGold(p),0,p.wallet().wisdomSeeds()+Oak.seeds(p));
        commit(new Profile(p.profileId(),Math.addExact(revision,1),p.epoch()+1,p.nextRunSeq(),null,
                p.lastSettlement(),wallet,reset,p.largeText(),p.reducedMotion(),Garden.settleBeforeRebirth(p).reborn(),Incubator.empty()));
    }
    public void upgrade(long revision,DefenderType type){upgrade(revision,type,false);}
    public void upgradeWithBiomass(long revision,DefenderType type){upgrade(revision,type,true);}
    private void upgrade(long revision,DefenderType type,boolean biomass){
        var p=development(revision);Integer rank=p.progress().slimeLevels().get(type);
        if(!DevelopmentRules.upgrades(p)||rank==null||rank>=DevelopmentRules.MAX_RANK)throw new SaveFailure("Улучшение недоступно.");
        if(biomass&&rank>=DevelopmentRules.rankForForm(2))throw new SaveFailure("С ранга 5 нужно золото.");
        Wallet cost=biomass?new Wallet(0,DevelopmentRules.biomassCost(rank),0):new Wallet(Oak.upgrade(p,rank),0,0);
        commit(p.develop(debit(p,cost),p.progress().upgrade(type),p.meta()));
    }
    public void claimSpecies(long revision,DefenderType type){
        var p=development(revision);
        if(!DevelopmentRules.claimable(p,type))throw new SaveFailure("Награда недоступна или уже получена.");
        commit(p.develop(p.wallet(),p.progress().unlock(Set.of(type)),p.meta()));
    }
    public void buyCocoon(long revision,Cocoon kind){
        var p=development(revision);
        if(!DevelopmentRules.incubator(p)||kind==null||!kind.available())
            throw new SaveFailure("Кокон недоступен.");
        var inventory=p.incubator();
        var funds=debit(p,new Wallet(Oak.cocoon(p,kind),0,0));
        commit(p.transact(funds,p.progress(),p.meta(),inventory.change(kind,1,inventory.slot())));
    }
    public void startCocoon(long revision,Cocoon kind){
        var p=development(revision);var inventory=p.incubator();
        if(inventory.slot()!=null)throw new SaveFailure("Ячейка занята.");
        if(kind==null||inventory.count(kind)==0||!kind.available())throw new SaveFailure("Нет доступного кокона.");
        long counter=p.meta().incubatorCounter();
        long now=clock.getAsLong(),duration=DevelopmentRules.cocoonMinutes(p,kind)*60000L;
        if(now<0||now>Long.MAX_VALUE-duration||counter==Long.MAX_VALUE)throw new SaveFailure("Проверьте часы устройства.");
        // The same profile and counter give the same roll even after a failed disk write.
        long seed=UUID.fromString(p.profileId()).getMostSignificantBits() ^ (counter*0x9E3779B97F4A7C15L);
        var slot=new Incubator.Slot(1,kind,kind.roll(new Random(seed)),now+duration);
        commit(p.transact(p.wallet(),p.progress(),p.meta().inventory(p.meta().elixirCount(),counter+1),
                inventory.change(kind,-1,slot)));
    }
    public record Hatch(DefenderType type,boolean duplicate,long creditedBiomass,long overflow){}
    public Hatch claimCocoon(long revision){
        var p=development(revision);var slot=p.incubator().slot();
        if(slot==null||!slot.ready(clock.getAsLong()))throw new SaveFailure("Кокон ещё не готов.");
        var type=slot.result();
        boolean duplicate=p.progress().unlocked().contains(type);
        var grant=p.wallet().grant(new Wallet(0,duplicate?Cocoon.biomass(type.rarity()):0,0));
        var progress=duplicate?p.progress():p.progress().unlock(Set.of(type));
        commit(p.transact(grant.balance(),progress,p.meta(),new Incubator(p.incubator().stock(),null)));
        return new Hatch(type,duplicate,grant.credited().biomass(),grant.overflow().biomass());
    }
    public void startRecipe(long revision,Recipe recipe){
        var p=development(revision);var lab=p.laboratory();
        if(recipe==null||!DevelopmentRules.elixir(p))throw new SaveFailure("Лаборатория откроется после уровня 3.");
        if(recipe==Recipe.RESONANCE&&!DevelopmentRules.alchemy(p))throw new SaveFailure("Нужен узел Алхимия.");
        if(lab.job()!=null)throw new SaveFailure("Лаборатория занята.");
        if(lab.full(recipe))throw new SaveFailure("Запас заполнен.");
        if(recipe!=Recipe.COMPOST&&lab.essence()<recipe.cost)throw new SaveFailure("Не хватает эссенции.");
        var wallet=recipe==Recipe.COMPOST?debit(p,new Wallet(0,Oak.compost(p),0)):p.wallet();
        long now=clock.getAsLong(),duration=DevelopmentRules.recipeMinutes(p,recipe)*60000L;
        if(now<0||now>Long.MAX_VALUE-duration)throw new SaveFailure("Проверьте часы устройства.");
        var job=new Laboratory.Job(Math.addExact(revision,1),recipe,now+duration);
        var meta=p.meta();
        if(recipe==Recipe.COMPOST&&DevelopmentRules.introCompost(p))meta=Garden.flag(meta,DevelopmentRules.FIRST_COMPOST,true);
        if(DevelopmentRules.introElixir(p,recipe))meta=Garden.flag(meta,DevelopmentRules.FIRST_ELIXIR,true);
        commit(p.labChange(wallet,lab.start(job),meta));
    }
    public void claimRecipe(long revision,long jobId){
        var p=development(revision);var lab=p.laboratory();var job=lab.job();
        if(job==null||job.id()!=jobId||job.secondsLeft(clock.getAsLong())!=0)
            throw new SaveFailure("Заказ не готов или уже получен.");
        commit(p.labChange(p.wallet(),lab.collect()));
    }
}
