package com.niqzaz.lazykingdoms.content;

import java.util.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

/** Sequential authored campaign slice; IDs are also the filenames and save identifiers. */
public enum CampaignLevel {
    QUIET_PATH("quiet_path","Тихая тропа",WATER_SLIME,ELECTRIC_FLOWER),
    TWO_TURNS("two_turns","Два поворота",ELECTRIC_SLIME,LIGHT_FLOWER),
    HILL_ROOTS("hill_roots","Корни холма",NATURE_SLIME,WATER_FLOWER),
    STONE_STREAM("stone_stream","Каменный ручей",DARK_SLIME,FIRE_FLOWER),
    TWILIGHT_GARDEN("twilight_garden","Сад сумерек",LIGHT_SLIME,DARK_FLOWER),
    GROVE_DEPTHS("grove_depths","Глубина рощи"),
    ANCIENT_GATE("ancient_gate","Древние ворота"),
    GROVE_HEART("grove_heart","Сердце рощи"),
    FOREST_POST("forest_post","Лесная застава"),
    THREE_BROOKS("three_brooks","Три ручья"),
    MIST_GLADE("mist_glade","Туманная просека"),
    THORN_FRONT("thorn_front","Терновый рубеж"),
    CROSSWIND("crosswind","Встречный ветер"),
    CONFLUENCE("confluence","Слияние ручьёв"),
    ECHO_GARDENS("echo_gardens","Сады эха"),
    CRYSTAL_CASCADE("crystal_cascade","Хрустальный каскад"),
    MOON_TERRACES("moon_terraces","Лунные террасы"),
    SHIELD_GORGE("shield_gorge","Щитовое ущелье");
    public final String id,title;
    public final List<DefenderType> unlocks;
    CampaignLevel(String id,String title,DefenderType... unlocks){this.id=id;this.title=title;this.unlocks=List.of(unlocks);}
    public int number(){return ordinal()+1;}
    public boolean forest(){return ordinal()>=FOREST_POST.ordinal();}
    public boolean crystal(){return ordinal()>=CROSSWIND.ordinal();}
    public String region(){return crystal()?"Хрустальные земли":forest()?"Зачарованный лес":"Луговая долина";}
    public String objective(){
        return switch(this){
            case GROVE_DEPTHS -> "Откроются испытания по коду.";
            case ANCIENT_GATE -> "Элита отнимает 4 здоровья при прорыве.";
            case GROVE_HEART -> "Корень-исполин. Щит на 4 с, затем 4 с без щита.";
            case FOREST_POST -> "Два входа. Защитите общее слияние дорог.";
            case THREE_BROOKS -> "Три входа. Нижний путь короче других.";
            case MIST_GLADE -> "Два входа. Оставьте место для цветов у развилки.";
            case THORN_FRONT -> "Терновый голем. Щит на 3 с, затем рывок на 3 с.";
            case CROSSWIND -> "Быстрые стаи. Цепная молния у слияния.";
            case CONFLUENCE -> "Длинный общий путь. Замедляйте тяжёлых.";
            case ECHO_GARDENS -> "Особые и элита с разных входов. Усильте обе линии.";
            case CRYSTAL_CASCADE -> "Три входа с разным темпом. Контролируйте слияние.";
            case MOON_TERRACES -> "Короткий путь для быстрых, длинный для тяжёлых.";
            case SHIELD_GORGE -> "Страж: щит -65% на 4 с, затем открыт 4 с.";
            default -> "";
        };
    }
    public static CampaignLevel finale(){
        var all=values();return all[all.length-1];
    }
    /** Keep all historical finale IDs here when appending levels. Never renumber or rename them. */
    public boolean rebirthMilestone(){return this==THORN_FRONT||this==SHIELD_GORGE||this==finale();}
    /** Completion of today's campaign is distinct from an earned right from an earlier finale. */
    public static boolean completed(Set<String> cleared){return Arrays.stream(values()).allMatch(l->cleared.contains(l.id));}
    public static int stars(int leaks){return leaks==0?3:leaks<=2?2:1;}
    public boolean available(Set<String> cleared){return ordinal()==0||cleared.contains(values()[ordinal()-1].id);}
    public int gold(boolean first){return first?80+10*ordinal()+((this==GROVE_HEART||this==THORN_FRONT||this==SHIELD_GORGE)?50:0):20+5*ordinal();}
    public int biomass(boolean first){return first&&number()>=4?5:0;}
    public static CampaignLevel byId(String id){for(var l:values())if(l.id.equals(id))return l;throw new IllegalArgumentException("Unknown campaign level "+id);}
    public static CampaignLevel next(Set<String> cleared){
        for(var l:values())if(l.available(cleared)&&!cleared.contains(l.id))return l;
        return finale();
    }
}
