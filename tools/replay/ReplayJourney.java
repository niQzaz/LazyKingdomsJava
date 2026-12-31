import com.niqzaz.lazykingdoms.battle.*;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.profile.*;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.content.Oak.*;

/** Real profile, real seeds and actual wins. No write outside the new temporary directory. */
public class ReplayJourney extends ReplayBench {
    final Path dir;
    long clock=1800000000000L;
    ProfileService service;
    Profile p(){return service.snapshot();}
    long rev(){return p().revision();}
    ReplayJourney()throws IOException{dir=Files.createTempDirectory("lk-replay-");reload();}
    void reload(){
        service=new ProfileService(new SaveRepository(dir),()->clock);
        require(service.open(false,false).ready(),"Profile did not open");
    }
    void rank(){
        while(DevelopmentRules.upgrades(p())){
            int n=p().progress().slimeLevels().get(FIRE_SLIME);
            if(n>=10||p().wallet().gold()<Oak.upgrade(p(),n))return;
            service.upgrade(rev(),FIRE_SLIME);
        }
    }
    void legacy(){
        for(var node:List.of(COMBAT,DMG1,DMG2,HEART,MANA,MAGIC,AURA,ECONOMY,GOLD1,GOLD2,
                             HARVEST,NURSERY,ALCHEMY,LAB,MASTERY))
            if(node.available(p())&&p().wallet().wisdomSeeds()>=node.cost)service.learn(rev(),node);
    }
    void settle(Profile.Run run,Result result){
        var receipt=service.finishRun(run,result.battle());
        var value=p();
        require(service.finishRun(run,result.battle()).equals(receipt)&&value.equals(p()),"Duplicate payout");
        clock+=result.ticks()*1000L/30;
        reload();
        require(value.equals(p()),"Reload mismatch");
    }
    void tour(PrintWriter log,PrintWriter special){
        log.println("cycle,era,map,try,seed,plan,rank,oak,seeds,startMana,goldAfter,win,cleared,hp,leaks,firstLeaks,ticks,spent,merges,buys,fatalTypeEntryWave,opening");
        special.println("cycle,mode,seed,cleared,hp,record,gold");
        for(int cycle=1;cycle<=6;cycle++){
            var era=Era.of(p().epoch());
            for(var level:CampaignLevel.values()){
                rank();
                var setup=campaign(level,era);
                int attempt=0;
                for(var plan:List.of(Plan.CHAIN,Plan.MERGE,Plan.FIRE,Plan.BURN,Plan.CHAIN,Plan.MERGE)){
                    if(!plan.roster.availableTo(p().progress().unlocked()))continue;
                    var run=service.beginSelected(Profile.Mode.CAMPAIGN,level.id,0,false,plan.roster);
                    var ranks=p().progress().slimeLevels();
                    var result=play(setup,era,plan,run.seed(),ranks,p(),0,999,null);
                    settle(run,result);
                    log.println(cycle+","+(era.ordinal()+1)+","+level.number()+","+(++attempt)+","+run.seed()+","+plan+","+ranks.get(FIRE_SLIME)+","+
                      p().meta().legacyRanks().size()+","+p().wallet().wisdomSeeds()+","+(setup.layout().startingMana()+Oak.mana(p()))+","+p().wallet().gold()+","+result.csv());
                    log.flush();
                    if(result.win())break;
                }
                require(p().progress().clearedLevelIds().contains(level.id),"Blocked "+cycle+" "+level);
            }
            require(Oak.finished(p()),"No reset after final");
            if(cycle==1){
                for(int i=0;i<2;i++){
                    var plan=ChallengeGenerator.generate(240600);
                    var run=service.beginSelected(Profile.Mode.CHALLENGE,ChallengeGenerator.LEVEL_ID,plan.seed(),false,Plan.CHAIN.roster);
                    var result=play(new CampaignPacing.Setup(plan.layout(),WaveSource.fixed(plan.waves())),Era.SPRING,Plan.CHAIN,run.seed(),p().progress().slimeLevels(),p(),0,3,null);
                    settle(run,result);
                    special.println("1,challenge,"+run.seed()+","+result.battle().clearedWaves()+","+result.battle().snapshot().heart()+","+p().meta().challengeBest().get(plan.recordKey())+","+p().lastSettlement().credited().gold());
                }
                var m=maps.get(CampaignLevel.QUIET_PATH);
                var run=service.beginSelected(Profile.Mode.ENDLESS,m.id(),0,false,Plan.CHAIN.roster);
                var result=play(new CampaignPacing.Setup(m,new EndlessWaves(m.grid().routeCount())),Era.SPRING,Plan.CHAIN,run.seed(),p().progress().slimeLevels(),p(),0,30,null);
                settle(run,result);
                special.println("1,endless,"+run.seed()+","+result.battle().clearedWaves()+","+result.battle().snapshot().heart()+","+p().meta().bestEndless().get(m.id())+","+p().lastSettlement().credited().gold());
                require(result.battle().clearedWaves()>=25,"Short endless");
            }
            var prev=p();var expected=prev.wallet().wisdomSeeds()+Oak.seeds(prev);
            service.rebirth(prev.revision());reload();
            require(p().epoch()==cycle&&!Oak.finished(p())&&p().wallet().wisdomSeeds()==expected&&
                p().progress().unlocked().equals(prev.progress().unlocked())&&p().progress().clearedLevelIds().isEmpty()&&
                p().progress().slimeLevels().values().stream().allMatch(v->v==1)&&
                p().meta().challengeBest().equals(prev.meta().challengeBest())&&p().meta().bestEndless().equals(prev.meta().bestEndless()),"Reset mismatch");
            try{service.rebirth(prev.revision());throw new AssertionError("Double reset");}
            catch(ProfileService.SaveFailure expectedFailure){require(p().wallet().wisdomSeeds()==expected,"Double grant");}
            legacy();reload();
            System.out.println("Cycle "+cycle+" reset verified, nodes="+p().meta().legacyRanks().size()+" seeds="+p().wallet().wisdomSeeds());
        }
    }
    public static void main(String[] args)throws Exception{
        load();
        try(var log=new PrintWriter(args[0]);var special=new PrintWriter(args[1])){
            new ReplayJourney().tour(log,special);
        }
    }
}
