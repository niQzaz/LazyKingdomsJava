package com.niqzaz.lazykingdoms.content;

import org.junit.Test;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.content.EnemyType.*;

public class MultiRouteContentTest {
    @Test public void authoredMapsPreserveV1AndNewLevelLoadsAllEntries()throws Exception{
        for(var level:CampaignLevel.values()){
            var old=LevelLayout.parse(Files.readString(Path.of("../assets/levels/"+level.id+".json")));
            int entries=switch(level.number()){case 8,9,11,13,14,15,17,18->2;case 10,12,16->3;default->1;};
            assertEquals(entries,old.grid().routeCount());
            var waves=WaveCatalog.parse(Files.readString(Path.of("../assets/levels/waves.json")),old.waveIds());
            for(var wave:waves){
                assertEquals(entries,wave.schedule().stream().map(WaveCatalog.Spawn::routeIndex).distinct().count());
                for(var spawn:wave.schedule())assertTrue(spawn.routeIndex()<entries);
            }
        }
        var level=LevelLayout.parse(Files.readString(Path.of("../assets/levels/junction_garden.json")));
        var waves=WaveCatalog.parse(Files.readString(Path.of("../assets/levels/junction_waves.json")),level.waveIds());
        assertEquals(3,level.grid().routeCount());assertEquals(3,waves.size());
        assertEquals(List.of(0,1),waves.get(0).schedule().stream().filter(s->s.tick()==0).map(WaveCatalog.Spawn::routeIndex).toList());
        assertEquals(List.of(0,1,2),waves.get(1).schedule().stream().filter(s->s.tick()==0).map(WaveCatalog.Spawn::routeIndex).toList());
        assertTrue(waves.stream().flatMap(w->w.schedule().stream()).allMatch(s->s.routeIndex()<level.grid().routeCount()));
    }
    @Test public void independentLanesScheduleSimultaneouslyInStableOrder(){
        var wave=new WaveCatalog.Wave("fixture",List.of(
                new WaveCatalog.Group(FAST,2,0,2,2),new WaveCatalog.Group(HEAVY,2,0,1,0),
                new WaveCatalog.Group(ORDINARY,2,0,3,1)),0);
        var schedule=wave.schedule();
        assertEquals(List.of(0,0,0,1,2,3),schedule.stream().map(WaveCatalog.Spawn::tick).toList());
        assertEquals(List.of(0,1,2,0,2,1),schedule.stream().map(WaveCatalog.Spawn::routeIndex).toList());
        assertEquals(schedule,wave.schedule());
    }
    @Test public void rejectsOverlappingGroupsOnSameRouteAndOutOfBoundsIndex(){
        assertThrows(IllegalArgumentException.class,()->new WaveCatalog.Group(FAST,1,0,1,-1));
        assertThrows(IllegalArgumentException.class,()->new WaveCatalog.Group(FAST,1,0,1,3));
        assertThrows(IllegalArgumentException.class,()->new WaveCatalog.Wave("fixture",List.of(
                new WaveCatalog.Group(FAST,3,0,3,1),new WaveCatalog.Group(HEAVY,1,6,1,1)),0));
        assertThrows(IllegalArgumentException.class,()->new WaveCatalog.Wave("fixture",List.of(
                new WaveCatalog.Group(FAST,3,0,3,1),new WaveCatalog.Group(HEAVY,1,7,1,0),
                new WaveCatalog.Group(ORDINARY,1,2,1,1)),0));
    }
    @Test public void schemaDisallowsAmbiguousRouteData(){
        assertThrows(IllegalArgumentException.class,()->LevelLayout.parse("{\"schemaVersion\":2,\"route\":[],\"routes\":[]}"));
        assertThrows(IllegalArgumentException.class,()->LevelLayout.parse("{\"schemaVersion\":1,\"route\":[],\"routes\":[]}"));
        String input="{\"schemaVersion\":1,\"waves\":[{\"id\":\"test\",\"manaReward\":0,\"groups\":[{\"enemyId\":\"fast\",\"count\":1,\"startTick\":0,\"intervalTicks\":1,\"routeIndex\":1}]}]}";
        assertThrows(IllegalArgumentException.class,()->WaveCatalog.parse(input,List.of("test")));
    }
}
