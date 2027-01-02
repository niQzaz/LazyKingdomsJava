package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.battle.*;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.world.Cell;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.content.RoyalOrder.DEW;

public class RoyalOrderTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    private ProfileService service;
    private final BattleLoadout squad=new BattleLoadout(Set.of(FIRE_SLIME,ELECTRIC_FLOWER));
    private void reopen(){
        service=new ProfileService(new SaveRepository(folder.getRoot().toPath()),()->0L);
        assertTrue(service.open(false,false).ready());
    }
    private Profile.Run begin(RoyalOrder.Mission job){
        return service.beginSelected(Profile.Mode.ORDER,job.id(),job.road().seed,false,squad);
    }
    private void autumn(){
        for(var level:CampaignLevel.values()){
            var run=service.beginCampaign(level.id);
            service.settle(run,Profile.Status.VICTORY,0);
        }
        service.rebirth(service.snapshot().revision());
    }
    private void fight(RoyalOrder.Mission job,boolean chain,int hp,int paid)throws Exception{
        var run=begin(job);var old=service.snapshot();
        var board=new PreparationBoard(job.layout().grid(),165,squad.types(),old.progress().slimeLevels());
        var battle=new BattleSimulation(board,20,job,SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json"))),
                run.seed(),RoyalOrder.power(old.progress().slimeLevels()));
        var targets=chain?List.of(new Cell(5,1),new Cell(4,1),new Cell(3,1),new Cell(3,0),new Cell(5,0)):
                List.of(new Cell(5,1),new Cell(4,1),new Cell(3,1),new Cell(2,1),new Cell(2,3));
        if(chain)assertEquals(PreparationBoard.Outcome.OK,board.place(ELECTRIC_FLOWER,new Cell(4,0)));
        int next=0;
        for(int i=0;i<3;i++){
            while(board.mana()>=40&&next<targets.size())
                assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,targets.get(next++)));
            assertTrue(battle.start());
            for(int t=0;t<18000&&battle.phase()==PreparationBoard.Phase.RUNNING;t++)battle.step();
            if(battle.phase()==PreparationBoard.Phase.DEFEAT)break;
        }
        assertEquals(hp,battle.snapshot().heart());
        var receipt=service.finishRun(run,battle);
        assertEquals(paid,receipt.credited().gold());
        assertEquals(receipt,service.finishRun(run,battle));
        assertEquals(old.wallet().gold()+paid,service.snapshot().wallet().gold());
        assertEquals(old.progress(),service.snapshot().progress());
        assertEquals(old.meta().challengeBest(),service.snapshot().meta().challengeBest());
        var saved=service.snapshot();reopen();assertEquals(saved,service.snapshot());
    }

    @Test public void controlFromResetAndRepeatAcrossEpochs()throws Exception{
        reopen();autumn();
        var classic=service.beginChallenge(240602,false);
        service.settleSpecial(classic,Profile.Status.VICTORY,3,17,0);
        assertThrows(ProfileService.SaveFailure.class,()->begin(DEW.second()));
        fight(DEW.first(),false,7,0);
        assertFalse(DEW.first().clean(service.snapshot().meta().tutorialFlags()));
        begin(DEW.second());reopen();assertNull(service.snapshot().activeRun());
        fight(DEW.second(),true,0,0);
        fight(DEW.second(),false,20,90);
        fight(DEW.first(),true,20,0);
        autumn();reopen();
        assertTrue(DEW.first().clean(service.snapshot().meta().tutorialFlags()));
        assertTrue(DEW.second().clean(service.snapshot().meta().tutorialFlags()));
        fight(DEW.second(),false,20,0);
        assertEquals(Integer.valueOf(17),service.snapshot().meta().challengeBest().get(ChallengeGenerator.key(240602)));
    }
    @Test public void legacyProfileAndGate()throws Exception{
        try(var in=getClass().getResourceAsStream("/saves/v4-12.json")){
            Files.copy(in,folder.getRoot().toPath().resolve("profile.json"));
        }
        reopen();var p=service.snapshot();
        assertThrows(ProfileService.SaveFailure.class,()->begin(DEW.first()));
        assertEquals(p,service.snapshot());service.rebirth(p.revision());
        for(var road:RoyalOrder.values()){
            for(var job:List.of(road.first(),road.second()))
                assertTrue(service.snapshot().progress().unlocked().containsAll(job.suggested()));
            var run=begin(road.first());
            assertThrows(ProfileService.SaveFailure.class,()->begin(road.first()));
            service.abandon(run);reopen();
            assertFalse(road.first().won(service.snapshot().meta().tutorialFlags()));
        }
    }
}
