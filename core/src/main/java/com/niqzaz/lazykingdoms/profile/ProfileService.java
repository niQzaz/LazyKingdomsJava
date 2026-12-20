package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.battle.BattleSimulation;
import com.niqzaz.lazykingdoms.battle.PreparationBoard.Phase;
import com.niqzaz.lazykingdoms.content.DefenderType;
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
    public Profile.Run beginCampaign(String levelId){
        var p=snapshot();
        if(!"quiet_path".equals(levelId))throw new IllegalArgumentException("Level not implemented");
        if(p.activeRun()!=null)throw new SaveFailure("Предыдущий бой ещё не закрыт.");
        long seed=UUID.randomUUID().getLeastSignificantBits();
        var run=new Profile.Run(p.nextRunSeq(),Profile.Mode.CAMPAIGN,levelId,seed,p.epoch(),false);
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
        if(!run.equals(p.activeRun())||run.epoch()!=p.epoch()||run.mode()!=Profile.Mode.CAMPAIGN||!"quiet_path".equals(run.levelId()))
            throw new SaveFailure("Устаревший или неизвестный бой.");
        if(bonus<0||bonus>50||status!=Profile.Status.VICTORY&&bonus!=0)throw new IllegalArgumentException("Invalid reward");
        var progression=p.progress();boolean first=false;Set<DefenderType> newly=Set.of();Wallet award=Wallet.ZERO;
        if(status==Profile.Status.VICTORY){
            first=!progression.clearedLevelIds().contains(run.levelId());
            award=new Wallet((first?80:20)+bonus,0,0);
            if(first){
                var unlock=Set.of(DefenderType.WATER_SLIME,DefenderType.ELECTRIC_FLOWER);
                var delta=EnumSet.copyOf(unlock);delta.removeAll(progression.unlocked());newly=Set.copyOf(delta);
                progression=progression.clear(run.levelId(),unlock);
            }
        }
        var grant=p.wallet().grant(award);
        var receipt=new Profile.Receipt(run,status,grant.credited(),grant.overflow(),first,newly,bonus);
        commit(p.settle(receipt,grant.balance(),progression));return receipt;
    }
}
