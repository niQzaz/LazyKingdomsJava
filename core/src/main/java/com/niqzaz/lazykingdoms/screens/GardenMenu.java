package com.niqzaz.lazykingdoms.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.niqzaz.lazykingdoms.battle.Synergies;
import com.niqzaz.lazykingdoms.content.*;
import com.niqzaz.lazykingdoms.profile.*;
import com.niqzaz.lazykingdoms.ui.*;
import java.util.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Journal, replayable lesson and reference cards share the same menu stage and assets. */
final class GardenMenu {
    private final FoundationScreen ui;
    private final MenuStyle style;
    private final ProfileService service;
    private final Navigation nav;
    private int lesson,element;
    private boolean enemies;
    private Synergies catalog;
    private String message="";
    GardenMenu(FoundationScreen ui,MenuStyle style,ProfileService service,Navigation nav){
        this.ui=ui;this.style=style;this.service=service;this.nav=nav;
    }
    private void change(){message="";ui.refresh();}
    void journal(){message="";nav.journal();}
    void tutorial(){lesson=0;message="";nav.lesson();}
    private void claim(Runnable action,String result){
        try{action.run();message=result;}catch(ProfileService.SaveFailure ex){message=ex.getMessage();}
        ui.refresh();
    }
    void goals(Table root){
        var p=service.snapshot();
        ui.navTitle(root,"Задания","Золото: "+p.wallet().gold());
        for(var q:Garden.Goal.values()){
            Table row=new Table();
            row.add(ui.named(q.key,q.title,.62f,false)).width(596).padRight(29).left();
            row.add(style.label(q.progress(p)+" / "+q.target,.59f,true)).width(130);
            if(q.ready(p))row.add(ui.compact("take-"+q.key,"Забрать +"+q.gold,true,()->
                claim(()->service.claimGoal(p.revision(),q),"Получено золота: "+q.gold))).size(340,71);
            else row.add(ui.named("state-"+q.key,q.claimed(p)?"Получено":"Награда: "+q.gold+" золота",.58f,true)).size(340,71);
            root.add(row).width(1160).height(78).row();
        }
        root.add(ui.named("quest-status",message.isEmpty()?"Без срока. Награда за каждую цель выдаётся один раз.":message,.56f,false)).width(1100).height(60);
    }
    private static final String[][] HELP={
        {"Огневик у дороги","Выберите «Огонь» и коснитесь травы у поворота. Можно перетащить карточку прямо на клетку. Оставьте соседнее место для цветка."},
        {"Поджог","Поставьте цветок природы рядом с Огневиком, можно по диагонали. Под слаймом появится кольцо. Снаряды теперь поджигают врагов."},
        {"Защитите сердце","Добавьте второго Огневика и начните волну. Во время боя слаймы стреляют сами. Между волнами тратьте ману на усиление обороны."},
        {"После победы","Заберите награду в заданиях. Улучшайте вид в развитии. На 5-м уровне вида можно объединить двух одинаковых слаймов прямо на поле."}
    };
    void steps(Table root){
        var p=service.snapshot();
        ui.navTitle(root,"Первые шаги",(lesson+1)+" / "+HELP.length);
        Table row=new Table();
        row.add(style.defenderIcon(lesson==1?NATURE_FLOWER:FIRE_SLIME)).size(176).padRight(54);
        Table text=new Table();
        text.add(ui.named("step-title",HELP[lesson][0],.88f,false)).width(800).height(88).row();
        text.add(ui.named("step-body",HELP[lesson][1],p.largeText()?.78f:.69f,true)).width(800).height(242);
        row.add(text);root.add(row).height(355).row();
        Table actions=new Table();
        if(Garden.teach(p))actions.add(ui.compact("skip","Пропустить",false,()->claim(()->{
            service.tips(p.revision(),false);nav.back();
        },""))).size(316,96).padRight(18);
        if(lesson>0)actions.add(ui.compact("earlier","Ранее",false,()->{lesson--;change();})).size(260,96).padRight(18);
        actions.add(ui.compact("advance",lesson==3?"В сад":"Далее",true,()->{
            if(lesson==3)nav.back();else lesson++;change();
        })).size(410,96);
        root.add(actions).row();root.add(ui.named("help-status",message,.56f,true)).width(1100).height(60);
    }
    private static final DefenderType[] ELEMENTS={FIRE_SLIME,WATER_SLIME,NATURE_SLIME,ELECTRIC_SLIME,LIGHT_SLIME,DARK_SLIME};
    private static String enemy(EnemyType e){
        return switch(e){
            case ORDINARY -> "Обычный. Ставьте слаймов у поворотов.";
            case FAST -> "Быстрый. Перекройте выход второй линией.";
            case HEAVY -> "Тяжёлый. Призматик наносит больше урона.";
            case SPECIALIST -> "Специалист. Усильте атаки цветками.";
            case ELITE -> "Элита. Сосредоточьте огонь на общей дороге.";
            case BOSS -> "Корень-исполин. Щит 4 секунды, затем открыт 4 секунды.";
            case GOLEM -> "Терновый голем. После 3 секунд щита ускоряется на 3 секунды.";
            case WARDEN -> "Хрустальный страж. Щит -65% на 4 с, открыт 4 с.";
        };
    }
    void guide(Table root){
        ui.navTitle(root,"Справочник","Базовые параметры");
        Table tabs=new Table();
        tabs.add(ui.compact("pairs","Стихии и синергии",!enemies,()->{enemies=false;change();})).size(520,78).padRight(16);
        tabs.add(ui.compact("enemies","Враги",enemies,()->{enemies=true;change();})).size(400,78);
        root.add(tabs).padBottom(12).row();
        if(enemies){
            for(var e:EnemyType.values()){
                Table line=new Table();
                line.add(ui.named("enemy-"+e.name(),enemy(e),.55f,false)).width(800);
                line.add(style.label(e.hp+" HP  /  прорыв "+e.heartDamage,.53f,true)).width(324);
                root.add(line).height(62).row();
            }
            return;
        }
        if(catalog==null)catalog=SynergyCatalog.parse(Gdx.files.internal("content/synergies-v2.json").readString("UTF-8"));
        Table choices=new Table();
        for(int i=0;i<ELEMENTS.length;i++){
            int index=i;var t=ELEMENTS[i];
            var choice=ui.compact("guide-"+t.id(),t.title(),i==element,()->{element=index;change();});
            choice.getLabel().setFontScale(.54f);
            choices.add(choice).size(178,75).padRight(7);
        }
        root.add(choices).padBottom(10).row();
        var type=ELEMENTS[element];
        for(var rule:catalog.rules())if(rule.slime()==type){
            var effect=rule.effect();Table row=new Table();
            row.add(style.defenderIcon(rule.flower())).size(62).padRight(14);
            row.add(ui.named("flower-"+rule.id(),rule.flower().title(),.55f,false)).width(310);
            row.add(ui.named("pair-"+rule.id(),effect.title()+"  /  "+effect.description(),.55f,true)).width(740);
            root.add(row).height(74).row();
        }
        root.add(ui.named("pair-hint","Цветок влияет на 8 соседних клеток. До двух аур. Цепь и Взрыв несовместимы.",.51f,true)).width(1140).height(70);
    }
}
