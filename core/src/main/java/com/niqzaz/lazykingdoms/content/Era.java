package com.niqzaz.lazykingdoms.content;

import com.niqzaz.lazykingdoms.world.Cell;
import com.niqzaz.lazykingdoms.world.Grid;
import java.util.*;
import static com.niqzaz.lazykingdoms.content.WaveCatalog.*;

/** Immutable rules captured when the campaign battle is built. Other modes keep their own schedules. */
public enum Era {
    SPRING("I","Расцвет","Обычные волны и пути."),
    AUTUMN("II","Осеннее пробуждение","Враги крепче на 20%. От двух входов, +1 враг в волне."),
    DUSK("III","Искажение","Враги крепче на 30%, +2 в волне. С уровня 4 три входа и элита."),
    MAGIC("IV","Зачарованное царство","Враги крепче на 50%, +3 в волне. Три входа, элита с уровня 4. Прорыв наносит ещё 1 урон.");

    public final String numeral,title,rules;
    Era(String numeral,String title,String rules){this.numeral=numeral;this.title=title;this.rules=rules;}
    public static Era of(long epoch){return values()[(int)Math.min(3,epoch)];}

    // Each branch joins a specified cell on the first road and follows its existing suffix.
    private static List<Cell> fork(Grid g,int col,int start,int join){
        var cells=new ArrayList<Cell>();
        for(int y=start;y!=join;y+=Integer.signum(join-start))cells.add(new Cell(col,y));
        int index=g.route().indexOf(new Cell(col,join));
        if(index<1)throw new IllegalArgumentException("Invalid junction");
        cells.addAll(g.route().subList(index,g.route().size()));
        return cells;
    }
    private static List<Cell> across(Grid g,int row,int start,int join){
        var cells=new ArrayList<Cell>();
        for(int x=start;x!=join;x+=Integer.signum(join-start))cells.add(new Cell(x,row));
        int index=g.route().indexOf(new Cell(join,row));
        if(index<1)throw new IllegalArgumentException("Invalid junction");
        cells.addAll(g.route().subList(index,g.route().size()));
        return cells;
    }
    public LevelLayout layout(LevelLayout base){
        if(this==SPRING)return base;
        var level=CampaignLevel.byId(base.id());
        int target=this==MAGIC||this==DUSK&&level.number()>=4?3:2;
        Grid g=base.grid();
        if(g.routeCount()>=target)return base;
        var paths=new ArrayList<>(g.routes());
        if(paths.size()==1)paths.add(switch(level){
            case QUIET_PATH -> fork(g,2,3,1);
            case TWILIGHT_GARDEN -> fork(g,2,3,2);
            case TWO_TURNS -> fork(g,3,3,1);
            case HILL_ROOTS,STONE_STREAM -> fork(g,2,0,2);
            case GROVE_DEPTHS -> fork(g,2,3,1);
            case ANCIENT_GATE -> fork(g,2,5,1);
            default -> throw new IllegalArgumentException("Missing second gate");
        });
        if(target==3)paths.add(switch(level){
            case QUIET_PATH,TWILIGHT_GARDEN -> fork(g,4,0,2);
            case TWO_TURNS -> fork(g,4,0,1);
            case HILL_ROOTS -> fork(g,4,3,2);
            case STONE_STREAM -> fork(g,4,3,2);
            case GROVE_DEPTHS -> fork(g,4,0,2);
            case ANCIENT_GATE -> fork(g,6,0,2);
            case GROVE_HEART,FOREST_POST -> fork(g,7,0,3);
            case MIST_GLADE -> fork(g,6,0,1);
            case CROSSWIND -> across(g,1,9,7);
            case CONFLUENCE -> fork(g,3,0,1);
            case ECHO_GARDENS -> fork(g,7,0,2);
            case MOON_TERRACES -> fork(g,5,0,4);
            case SHIELD_GORGE -> fork(g,5,0,1);
            default -> throw new IllegalArgumentException("Missing third gate");
        });
        return new LevelLayout(base.id(),Grid.withRoutes(g.width(),g.height(),paths,g.blocked()),
                base.startingMana(),base.heartHP(),base.waveIds());
    }
    public WaveSource waves(LevelLayout layout,WaveSource source){
        if(this==SPRING)return source;
        int routes=layout.grid().routeCount();
        boolean elite=this.ordinal()>=2&&CampaignLevel.byId(layout.id()).number()>=4;
        return new WaveSource(){
            public int count(){return source.count();}
            public double hpMultiplier(int i){return switch(Era.this){case AUTUMN -> 1.2;case DUSK -> 1.3;case MAGIC -> 1.5;default -> 1;};}
            public Wave wave(int i){
                var base=source.wave(i);
                var groups=new ArrayList<>(base.groups());
                int[] free=new int[routes];
                for(var g:groups)free[g.routeIndex()]=g.startTick()+(g.count()-1)*g.intervalTicks()+30;
                for(int j=0;j<Era.this.ordinal();j++){
                    int route=(j+1)%routes;
                    groups.add(new Group(elite&&j==1?EnemyType.ELITE:EnemyType.ORDINARY,1,free[route],30,route));
                    free[route]+=30;
                }
                return new Wave(base.id(),groups,base.manaReward());
            }
        };
    }
}
