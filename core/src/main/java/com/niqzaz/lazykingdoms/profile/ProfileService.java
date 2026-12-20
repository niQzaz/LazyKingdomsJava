package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.battle.BattleSimulation;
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
    public ProfileService(SaveRepository repository){this.repository=Objects.requireNonNull(repository);}
    public SaveRepository.Loaded open(boolean legacyLargeText,boolean reset){
        profile=null;notice="";
        var loaded=reset?repository.resetCorrupt(legacyLargeText):repository.open(legacyLargeText);
        if(!loaded.ready())return loaded;
        profile=loaded.profile();notice=loaded.notice();
        if(profile.activeRun()!=null){
            try{abandon(profile.activeRun());notice+=(notice.isEmpty()?"":"\n")+"Незавершённый бой отменён без награды.";}
            catch(SaveFailure e){profile=null;return new SaveRepository.Loaded(SaveRepository.LoadStatus.IO,null,"Не удалось закрыть незавершённый бой. Повторите сохранение.");}
        }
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
    public void setLargeText(boolean value){if(snapshot().largeText()!=value)commit(profile.settings(value));}
    public Profile.Run beginCampaign(String levelId){return beginCampaign(levelId,false);}
    public Profile.Run beginCampaign(String levelId,boolean useElixir){
        var p=snapshot();
        var level=CampaignLevel.byId(levelId);
        if(!level.available(p.progress().clearedLevelIds()))throw new SaveFailure("Сначала пройдите предыдущий уровень.");
        if(useElixir&&(!DevelopmentRules.elixir(p)||p.meta().elixirCount()==0))throw new SaveFailure("Нет готового эликсира.");
        if(p.activeRun()!=null)throw new SaveFailure("Предыдущий бой ещё не закрыт.");
        long seed=UUID.randomUUID().getLeastSignificantBits();
        var run=new Profile.Run(p.nextRunSeq(),Profile.Mode.CAMPAIGN,levelId,seed,p.epoch(),useElixir);
        commit(p.start(run));return run;
    }
    public Profile.Receipt finishCampaign(Profile.Run run,BattleSimulation battle){
        if(battle.phase()!=Phase.VICTORY&&battle.phase()!=Phase.DEFEAT)throw new IllegalArgumentException("Battle not terminal");
        return settle(run,battle.phase()==Phase.VICTORY?Profile.Status.VICTORY:Profile.Status.DEFEAT,battle.rewardGold());
    }
    public Profile.Receipt abandon(Profile.Run run){return settle(run,Profile.Status.ABANDONED,0);}
    // Package-private deterministic command boundary for tests; UI must pass actual terminal battle.
    Profile.Receipt settle(Profile.Run run,Profile.Status status,int bonus){
        var p=snapshot();Objects.requireNonNull(run);Objects.requireNonNull(status);
        if(p.lastSettlement()!=null&&p.lastSettlement().run().equals(run))return p.lastSettlement();
        if(!run.equals(p.activeRun())||run.epoch()!=p.epoch()||run.mode()!=Profile.Mode.CAMPAIGN)
            throw new SaveFailure("Устаревший или неизвестный бой.");
        if(bonus<0||bonus>50||status!=Profile.Status.VICTORY&&bonus!=0)throw new IllegalArgumentException("Invalid reward");
        var level=CampaignLevel.byId(run.levelId());var progression=p.progress();boolean first=false;Set<DefenderType> newly=Set.of();Wallet award=Wallet.ZERO;
        if(status==Profile.Status.VICTORY){
            first=!progression.clearedLevelIds().contains(run.levelId());
            award=new Wallet(level.gold(first)+bonus,level.biomass(first),0);
            if(first){
                var unlock=Set.copyOf(level.unlocks);
                var delta=EnumSet.copyOf(unlock);delta.removeAll(progression.unlocked());newly=Set.copyOf(delta);
                progression=progression.clear(run.levelId(),unlock);
            }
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
    public void upgrade(long revision,DefenderType type){
        var p=development(revision);Integer rank=p.progress().slimeLevels().get(type);
        if(!DevelopmentRules.upgrades(p)||rank==null||rank>=DevelopmentRules.MAX_RANK)throw new SaveFailure("Улучшение недоступно.");
        commit(p.develop(debit(p,new Wallet(DevelopmentRules.upgradeCost(rank),0,0)),p.progress().upgrade(type),p.meta()));
    }
    public void unlock(long revision,DefenderType type){
        var p=development(revision);
        if(!DevelopmentRules.purchasable(p,type))throw new SaveFailure("Вид недоступен для покупки.");
        commit(p.develop(debit(p,new Wallet(DevelopmentRules.UNLOCK_COST,0,0)),p.progress().unlock(Set.of(type)),p.meta()));
    }
    public record Hatch(DefenderType type,boolean duplicate,long creditedBiomass,long overflow){}
    public Hatch incubate(long revision){
        var p=development(revision);
        if(!DevelopmentRules.incubator(p))throw new SaveFailure("Инкубатор откроется на уровне 3.");
        var funds=debit(p,new Wallet(DevelopmentRules.INCUBATOR_COST,0,0));var pool=DevelopmentRules.pool(p);
        long counter=p.meta().incubatorCounter();
        // Stable RNG for the same pre-command profile; result and counter commit together.
        var rng=new Random(UUID.fromString(p.profileId()).getMostSignificantBits() ^ Long.rotateLeft(counter,23));
        var type=pool.get(rng.nextInt(pool.size()));boolean duplicate=p.progress().unlocked().contains(type);
        var grant=funds.grant(new Wallet(0,duplicate?DevelopmentRules.DUPLICATE_BIOMASS:0,0));
        var progress=duplicate?p.progress():p.progress().unlock(Set.of(type));
        commit(p.develop(grant.balance(),progress,p.meta().inventory(p.meta().elixirCount(),Math.addExact(counter,1))));
        return new Hatch(type,duplicate,grant.credited().biomass(),grant.overflow().biomass());
    }
    public void craftElixir(long revision){
        var p=development(revision);
        if(!DevelopmentRules.elixir(p)||p.meta().elixirCount()>=DevelopmentRules.ELIXIR_CAP)throw new SaveFailure("Эликсир недоступен или запас полон.");
        commit(p.develop(debit(p,new Wallet(0,DevelopmentRules.ELIXIR_COST,0)),p.progress(),p.meta().inventory(p.meta().elixirCount()+1,p.meta().incubatorCounter())));
    }
}
