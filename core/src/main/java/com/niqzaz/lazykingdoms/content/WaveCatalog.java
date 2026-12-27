package com.niqzaz.lazykingdoms.content;
import com.badlogic.gdx.utils.JsonReader;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.*;

public final class WaveCatalog {
    public record Group(EnemyType type,int count,int startTick,int intervalTicks,int routeIndex) {
        public Group(EnemyType type,int count,int startTick,int intervalTicks){this(type,count,startTick,intervalTicks,0);}
        public Group { if(type==null||count<1||count>80||startTick<0||startTick>18000||intervalTicks<1||intervalTicks>1800||routeIndex<0||routeIndex>=Grid.MAX_ROUTES) throw new IllegalArgumentException("Invalid group"); }
    }
    public record Spawn(EnemyType type,int tick,int routeIndex) {
        public Spawn(EnemyType type,int tick){this(type,tick,0);}
    }
    public record Wave(String id,List<Group> groups,int manaReward) {
        public Wave {
            groups=List.copyOf(groups);
            if(id==null||!id.matches("[a-z][a-z0-9_]*")||groups.isEmpty()||manaReward<0||manaReward>999||groups.stream().mapToInt(Group::count).sum()>160)
                throw new IllegalArgumentException("Invalid wave");
            int[] end=new int[Grid.MAX_ROUTES];Arrays.fill(end,-1);
            for(var g:groups) {
                int route=g.routeIndex();
                if(g.startTick()<=end[route]) throw new IllegalArgumentException("Overlapping or unordered groups on route "+route);
                end[route]=g.startTick()+(g.count()-1)*g.intervalTicks();
            }
        }
        public List<Spawn> schedule() {
            var result=new ArrayList<Spawn>();
            for(var group:groups)
                for(int i=0;i<group.count();i++) result.add(new Spawn(group.type(),group.startTick()+i*group.intervalTicks(),group.routeIndex()));
            // Fixed tie-break across simultaneous entrances; old single-route schedules keep their order.
            result.sort(Comparator.comparingInt(Spawn::tick).thenComparingInt(Spawn::routeIndex));
            return List.copyOf(result);
        }
    }
    private WaveCatalog() {}
    public static List<Wave> parse(String json,List<String> ids) {
        var root=new JsonReader().parse(json);
        int version=root.getInt("schemaVersion");
        if(version!=1&&version!=2)throw new IllegalArgumentException("Unsupported wave schema");
        Map<String,Wave> waves=new HashMap<>();
        for(var value:root.get("waves")) {
            var groups=new ArrayList<Group>();
            for(var g:value.get("groups")){
                if(version==1&&g.has("routeIndex"))throw new IllegalArgumentException("routeIndex requires wave schema v2");
                int route=version==1?0:g.getInt("routeIndex");
                groups.add(new Group(EnemyType.valueOf(g.getString("enemyId").toUpperCase(Locale.ROOT)),g.getInt("count"),g.getInt("startTick"),g.getInt("intervalTicks"),route));
            }
            var wave=new Wave(value.getString("id"),groups,value.getInt("manaReward"));
            if(waves.putIfAbsent(wave.id(),wave)!=null) throw new IllegalArgumentException("Duplicate wave");
        }
        return ids.stream().map(id->{var wave=waves.get(id);if(wave==null) throw new IllegalArgumentException("Unknown wave "+id);return wave;}).toList();
    }
}
