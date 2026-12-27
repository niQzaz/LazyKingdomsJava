package com.niqzaz.lazykingdoms.content;

import com.niqzaz.lazykingdoms.world.*;
import java.util.*;

/** Original seeded route and waves; versioned deterministic algorithm, bounded search, authored fallback. */
public final class ChallengeGenerator {
    public static final int VERSION=1, MAX_ATTEMPTS=100, WIDTH=8, HEIGHT=4, WAVE_COUNT=3;
    public static final String LEVEL_ID="seeded_challenge";
    public static final long MAX_SEED=999_999_999L;
    private ChallengeGenerator(){}
    public record Plan(long seed,Grid grid,List<WaveCatalog.Wave> waves,boolean fallback){
        public Plan{waves=List.copyOf(waves);if(!valid(grid)||waves.size()!=WAVE_COUNT)throw new IllegalArgumentException("Invalid generated plan");}
        public LevelLayout layout(){return new LevelLayout(LEVEL_ID,grid,140,20,waves.stream().map(WaveCatalog.Wave::id).toList());}
        public String recordKey(){return key(seed);}
    }
    public static String key(long seed){check(seed);return "v"+VERSION+"_seed_"+seed;}
    public static void check(long seed){if(seed<0||seed>MAX_SEED)throw new IllegalArgumentException("Seed должен быть от 0 до 999999999.");}
    public static Plan generate(long seed){return generate(seed,MAX_ATTEMPTS);}
    // Explicit bounded attempt parameter enables deterministic fallback test.
    public static Plan generate(long seed,int attempts){
        check(seed);if(attempts<0||attempts>MAX_ATTEMPTS)throw new IllegalArgumentException("Invalid attempt limit");
        Random rng=new Random(seed^0x6b27e5a914f31b1L);
        Grid grid=null;
        for(int attempt=0;attempt<attempts;attempt++){
            try{
                List<Cell> route=new ArrayList<>();int row=rng.nextInt(HEIGHT);
                boolean mirror=rng.nextBoolean();
                for(int col=0;col<WIDTH;col++){
                    int x=mirror?WIDTH-1-col:col;
                    route.add(new Cell(x,row));
                    if(col>0&&col<WIDTH-1&&rng.nextInt(3)==0){
                        int delta=rng.nextBoolean()?1:-1;
                        if(row+delta>=0&&row+delta<HEIGHT){row+=delta;route.add(new Cell(x,row));}
                    }
                }
                Set<Cell> blocks=new HashSet<>();
                for(int i=0;i<4;i++){
                    var cell=new Cell(rng.nextInt(WIDTH),rng.nextInt(HEIGHT));
                    if(!route.contains(cell))blocks.add(cell);
                }
                Grid candidate=new Grid(WIDTH,HEIGHT,route,blocks);
                // Reject straight paths: at least two turns, to make route planning meaningful.
                if(valid(candidate)&&route.size()>=10){grid=candidate;break;}
            }catch(IllegalArgumentException ignored){}
        }
        boolean fallback=grid==null;
        if(fallback)grid=new Grid(WIDTH,HEIGHT,List.of(new Cell(0,1),new Cell(1,1),new Cell(2,1),new Cell(3,1),
            new Cell(3,2),new Cell(4,2),new Cell(5,2),new Cell(6,2),new Cell(7,2)),Set.of(new Cell(0,3),new Cell(7,0)));
        Random waveRng=new Random(seed^0x49af201b65c12f3L);
        List<WaveCatalog.Wave> waves=new ArrayList<>();
        for(int i=0;i<WAVE_COUNT;i++){
            int count=5+i*2+waveRng.nextInt(3),interval=40-i*5+waveRng.nextInt(10);
            int start=(count-1)*interval+1;
            var types=i==0?List.of(EnemyType.FAST):i==1?List.of(EnemyType.FAST,EnemyType.HEAVY):List.of(EnemyType.HEAVY,EnemyType.SPECIALIST);
            var enemy=types.get(waveRng.nextInt(types.size()));
            int extra=2+i+waveRng.nextInt(2);
            waves.add(new WaveCatalog.Wave("challenge_"+(i+1),List.of(
                    new WaveCatalog.Group(EnemyType.ORDINARY,count,0,interval),
                    new WaveCatalog.Group(enemy,extra,start,interval+5)),i==WAVE_COUNT-1?0:35));
        }
        return new Plan(seed,grid,waves,fallback);
    }
    public static boolean valid(Grid g){
        if(g==null||g.routeCount()!=1||g.width()!=WIDTH||g.height()!=HEIGHT||g.route().size()<8||g.route().size()>16)return false;
        int buildable=0,near=0;
        for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++){
            var c=new Cell(x,y);if(!g.buildable(c))continue;buildable++;
            if(g.route().stream().anyMatch(r->Math.abs(r.col()-c.col())+Math.abs(r.row()-c.row())==1))near++;
        }
        return buildable>=8&&near>=3;
    }
}
