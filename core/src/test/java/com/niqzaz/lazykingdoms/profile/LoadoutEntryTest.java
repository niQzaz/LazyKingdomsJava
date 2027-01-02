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

public class LoadoutEntryTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    private Path dir;private ProfileService service;
    @Before public void setup()throws Exception{
        dir=folder.newFolder().toPath();service=new ProfileService(new SaveRepository(dir));
        assertTrue(service.open(false,false).ready());
    }
    private void unlock(int n){
        for(var l:CampaignLevel.values())if(l.number()<=n){
            var r=service.beginCampaign(l.id);service.settle(r,Profile.Status.VICTORY,0);
        }
    }
    @Test public void lockedLoadoutDoesNotWriteOrConsumeElixir()throws Exception{
        unlock(3);
        var old=service.snapshot();
        assertEquals(SaveRepository.CommitStatus.SUCCESS,new SaveRepository(dir).commit(old,
                old.labChange(new Wallet(100,20,0),new Laboratory(0,Map.of(Recipe.ABUNDANCE,1),null))));
        assertTrue(service.open(false,false).ready());
        old=service.snapshot();byte[] before=Files.readAllBytes(dir.resolve("profile.json"));
        var locked=new BattleLoadout(Set.of(DARK_SLIME));
        for(var mode:Profile.Mode.values()){
            assertThrows(ProfileService.SaveFailure.class,()->service.beginSelected(mode,"quiet_path",42,true,locked));
            assertThrows(ProfileService.SaveFailure.class,()->service.beginSelected(mode,"quiet_path",42,true,null));
            assertEquals(old,service.snapshot());
            assertArrayEquals(before,Files.readAllBytes(dir.resolve("profile.json")));
        }
        var run=service.beginSelected(Profile.Mode.CAMPAIGN,"quiet_path",0,true,new BattleLoadout(Set.of(FIRE_SLIME)));
        assertTrue(run.consumableUsed());assertEquals(0,service.snapshot().meta().elixirCount());
    }
    @Test public void selectedStartsEachModeAndPreventsDoubleStart(){
        unlock(6);
        var chosen=new BattleLoadout(Set.of(FIRE_SLIME,DARK_FLOWER));
        for(var mode:Profile.Mode.values()){
            boolean order=mode==Profile.Mode.ORDER;
            var mission=RoyalOrder.DEW.first();
            if(order){
                unlock(CampaignLevel.values().length);
                service.rebirth(service.snapshot().revision());
            }
            String map=order?mission.id():"quiet_path";
            long seed=order?mission.road().seed:42;
            var run=service.beginSelected(mode,map,seed,false,chosen);
            assertEquals(mode,run.mode());
            if(mode==Profile.Mode.CHALLENGE)assertEquals(42,run.seed());
            var old=service.snapshot();
            assertThrows(ProfileService.SaveFailure.class,()->service.beginSelected(mode,map,seed,false,chosen));
            assertEquals(old,service.snapshot());service.abandon(run);
        }
    }
    @Test public void boardRejectsUnselectedUnlockedDefenderWithoutSpending()throws Exception{
        unlock(1);
        var chosen=new BattleLoadout(Set.of(FIRE_SLIME));
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/quiet_path.json")));
        var board=new PreparationBoard(level.grid(),140,chosen.types(),service.snapshot().progress().slimeLevels());
        var cell=new Cell(2,0);var old=board.snapshot();
        assertTrue(service.snapshot().progress().unlocked().contains(WATER_SLIME));
        assertEquals(PreparationBoard.Outcome.LOCKED,board.place(WATER_SLIME,cell));
        assertEquals(PreparationBoard.Outcome.LOCKED,board.place(NATURE_FLOWER,cell));
        assertEquals(old,board.snapshot());
        assertEquals(PreparationBoard.Outcome.OK,board.place(FIRE_SLIME,cell));
        assertEquals(100,board.mana());
    }
}
