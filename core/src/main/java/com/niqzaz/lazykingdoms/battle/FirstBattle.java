package com.niqzaz.lazykingdoms.battle;

import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.world.Cell;
import java.util.Map;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Read-only suggestion. Never reserves mana or a tile. */
public final class FirstBattle {
    private FirstBattle() {}
    public record Hint(DefenderType card, Cell cell, String text) {}

    public static Hint suggest(PreparationBoard board, Map<Long,Synergies.ActiveAuras> links) {
        var units=board.snapshot().units();
        long shooters=units.stream().filter(u->!u.type().flower()).count();
        boolean fire=units.stream().anyMatch(u->u.type()==FIRE_SLIME);
        boolean burn=links.values().stream().anyMatch(a->a.has(Synergies.Effect.IGNITE));
        var grid=board.grid();
        Cell flower=null, slime=null;
        int best=0;
        for(int y=0;y<grid.height();y++)for(int x=0;x<grid.width();x++){
            var c=new Cell(x,y);
            if(!grid.buildable(c)||board.at(c)!=null)continue;
            int score=0;
            for(var r:grid.roadCells())
                if(Math.hypot(r.col()-x,r.row()-y)<=FIRE_SLIME.radius())score++;
            for(var u:units){
                if(Math.max(Math.abs(u.cell().col()-x),Math.abs(u.cell().row()-y))>1)continue;
                if(u.type()==FIRE_SLIME && flower==null)flower=c;
                if(u.type()==NATURE_FLOWER && score>0)score+=grid.roadCells().size();
            }
            if(score>best){slime=c;best=score;}
        }
        if(fire&&!burn&&flower!=null&&board.unlocked(NATURE_FLOWER)&&board.mana()>=NATURE_FLOWER.cost())
            return new Hint(NATURE_FLOWER,flower,"Поставьте цветок природы рядом с Огневиком для поджога.");
        if(shooters<2&&slime!=null&&board.unlocked(FIRE_SLIME)&&board.mana()>=FIRE_SLIME.cost())
            return new Hint(FIRE_SLIME,slime,shooters==0?"Выберите «Огонь». Поставьте Огневика у поворота.":
                    "Добавьте второго слайма. Выберите «Огонь».");
        if(shooters==0)return new Hint(null,null,units.isEmpty()?"Выберите слайма и поставьте у дороги.":
                "Цветы не стреляют. Добавьте слайма или уберите лишний цветок.");
        return new Hint(null,null,"Начните волну. Слаймы стреляют сами.");
    }

    public static String loss(BattleSimulation.Breach breach, PreparationBoard board) {
        String enemy=switch(breach.type()){
            case ORDINARY -> "Обычный"; case FAST -> "Быстрый"; case HEAVY -> "Тяжёлый";
            case SPECIALIST -> "Специалист"; case ELITE -> "Элита"; case BOSS -> "Корень-исполин";
            case GOLEM -> "Терновый голем"; case WARDEN -> "Хрустальный страж";
        };
        String advice;
        if(board.snapshot().units().stream().noneMatch(u->!u.type().flower()))
            advice="Сначала поставьте слайма у дороги. Цветы не стреляют.";
        else if(breach.type().boss())advice="Сосредоточьте огонь у поворота, пока щит опущен.";
        else if(breach.type()==com.niqzaz.lazykingdoms.content.EnemyType.FAST)
            advice="Поставьте слайма ближе к сердцу, чтобы добить быстрых.";
        else if(board.grid().routeCount()>1)advice="При повторе прикройте путь от входа "+(breach.routeIndex()+1)+".";
        else advice="Поставьте слайма у поворота, чтобы он стрелял дольше.";
        return "Последний прорыв — "+enemy+" · вход "+(breach.routeIndex()+1)+" · урон "+breach.damage()+"\n"+advice;
    }
}
