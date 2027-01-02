package com.niqzaz.lazykingdoms.content;

import java.util.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;
import static com.niqzaz.lazykingdoms.content.EnemyType.*;
import static com.niqzaz.lazykingdoms.content.WaveCatalog.*;

/** Authored pairs. Only geometry is borrowed from v1 challenges. Never use a seed as a save key. */
public enum RoyalOrder {
    DEW("dew","Роса над лугом",240602),
    ASH("ash","Пепельная роща",240604),
    PASS("pass","Звонкая теснина",240629);

    public static final int REWARD=90;
    public final String key,title;
    public final long seed;
    RoyalOrder(String key,String title,long seed){
        this.key="royal_v1_"+key;this.title=title;this.seed=seed;
    }
    public Mission first(){return new Mission(this,false);}
    public Mission second(){return new Mission(this,true);}
    public static Mission find(String id){
        for(var road:values()){
            if(road.first().id().equals(id))return road.first();
            if(road.second().id().equals(id))return road.second();
        }
        throw new IllegalArgumentException("Unknown order "+id);
    }

    /** The crown lends attack power after rebirth. Form unlocks still use the real ranks. */
    public static Map<DefenderType,Integer> power(Map<DefenderType,Integer> ranks){
        var result=new EnumMap<DefenderType,Integer>(DefenderType.class);
        ranks.forEach((type,rank)->result.put(type,Math.max(5,rank)));
        return result;
    }

    public record Mission(RoyalOrder road,boolean second) implements WaveSource {
        public Mission {Objects.requireNonNull(road);}
        public String id(){return road.key+(second?"_b":"_a");}
        public boolean won(Set<String> flags){return flags.contains(id());}
        public boolean clean(Set<String> flags){return flags.contains(id()+"_clean");}
        public boolean swarm(){return !second&&road!=ASH;}
        public boolean marked(DefenderType type){
            return !type.flower()&&(ward()==Ward.SMALL||ward()==Ward.ASH&&type.element()==FIRE_SLIME);
        }
        public String threat(){
            return switch(ward()){
                case ASH -> "Пепельный страж";
                case SMALL -> "Хранитель малых";
                case NORMAL -> swarm()?(road==PASS?"Тесные ряды":"Быстрая стая"):"Три босса";
            };
        }
        public String rule(){
            return switch(ward()){
                case ASH -> "Стая, босс и ещё 8 бегунов. Огонь наносит боссу 40% урона 4 с, затем 100% на 4 с. По кругу.";
                case SMALL -> "Под щитом босс учитывает ранг до 3. Формы и связи остаются. В открытой фазе урон полный.";
                case NORMAL -> !swarm()?"Один босс в каждой волне. Щит снижает весь урон. Цепи некуда перескочить.":
                    road==PASS?"До 26 бегунов идут вплотную. Взрыв достанет сразу нескольких.":
                    "Бегуны опережают пехоту. Удары по группе сдержат стаю.";
            };
        }
        public String hint(){
            return switch(ward()){
                case ASH -> "Цепь Огневика тоже огненная. Попробуй Капельку с молнией.";
                case SMALL -> "Предел ранга 3 под щитом. Усиль огонь цветком той же стихии.";
                case NORMAL -> !swarm()?"Вместо цепи поставь ещё одного стрелка.":road==PASS?
                    "Для взрыва поставь Искровика у цветка огня.":"Попробуй Огневика у цветка молнии.";
            };
        }
        public Set<DefenderType> suggested(){
            if(ward()==Ward.ASH)return Set.of(WATER_SLIME,NATURE_SLIME,ELECTRIC_SLIME,ELECTRIC_FLOWER,FIRE_FLOWER);
            if(!swarm())return Set.of(FIRE_SLIME,WATER_SLIME,LIGHT_SLIME,FIRE_FLOWER,LIGHT_FLOWER,NATURE_FLOWER);
            return Set.of(FIRE_SLIME,ELECTRIC_SLIME,NATURE_SLIME,ELECTRIC_FLOWER,FIRE_FLOWER);
        }
        public Ward ward(){return !second||road==DEW?Ward.NORMAL:road==ASH?Ward.ASH:Ward.SMALL;}
        public double hpMultiplier(int i){return second&&road==PASS?(i==0?2.50:1.35):1;}
        public int count(){return 3;}
        public Wave wave(int i){
            Objects.checkIndex(i,count());
            var boss=new Group(i==0?BOSS:i==1?GOLEM:WARDEN,1,0,1);
            List<Group> groups;
            if(ward()==Ward.ASH)
                groups=List.of(new Group(FAST,24+2*i,0,9),new Group(i<2?BOSS:WARDEN,1,220+18*i,1),
                        new Group(FAST,8,356+18*i,7));
            else if(!swarm())groups=List.of(boss);
            else if(road==PASS)groups=List.of(new Group(FAST,20+i*3,0,5));
            else groups=List.of(new Group(FAST,14+4*i+(int)(road.seed%3),0,10),new Group(ORDINARY,3+i,200+i*50,18));
            return new Wave(id()+"_"+i,groups,i<2?35:0);
        }
        public LevelLayout layout(){
            return new LevelLayout(id(),ChallengeGenerator.generate(road.seed).grid(),165,20,
                List.of(wave(0).id(),wave(1).id(),wave(2).id()));
        }
    }
}
