package com.niqzaz.lazykingdoms.content;
import com.badlogic.gdx.utils.JsonReader;
import java.util.*;

public final class WaveCatalog {
    public record Group(EnemyType type,int count,int intervalTicks) {
        public Group { if(type==null||count<1||count>80||intervalTicks<1||intervalTicks>1800) throw new IllegalArgumentException("Invalid group"); }
    }
    public record Spawn(EnemyType type,int tick) {}
    public record Wave(String id,List<Group> groups) {
        public Wave {
            groups=List.copyOf(groups);
            if(id==null||!id.matches("[a-z][a-z0-9_]*")||groups.isEmpty()||groups.stream().mapToInt(Group::count).sum()>160)
                throw new IllegalArgumentException("Invalid wave");
        }
        public List<Spawn> schedule() {
            var result=new ArrayList<Spawn>();int tick=0;
            for(var group:groups) {
                for(int i=0;i<group.count();i++) {result.add(new Spawn(group.type(),tick));if(i+1<group.count()) tick+=group.intervalTicks();}
                tick++;
            }
            return List.copyOf(result);
        }
    }
    private WaveCatalog() {}
    public static List<Wave> parse(String json,List<String> ids) {
        var root=new JsonReader().parse(json);
        if(root.getInt("schemaVersion")!=1) throw new IllegalArgumentException("Unsupported wave schema");
        Map<String,Wave> waves=new HashMap<>();
        for(var value:root.get("waves")) {
            var groups=new ArrayList<Group>();
            for(var g:value.get("groups"))
                groups.add(new Group(EnemyType.valueOf(g.getString("type")),g.getInt("count"),g.getInt("intervalTicks")));
            var wave=new Wave(value.getString("id"),groups);
            if(waves.putIfAbsent(wave.id(),wave)!=null) throw new IllegalArgumentException("Duplicate wave");
        }
        return ids.stream().map(id->{var wave=waves.get(id);if(wave==null) throw new IllegalArgumentException("Unknown wave "+id);return wave;}).toList();
    }
}
