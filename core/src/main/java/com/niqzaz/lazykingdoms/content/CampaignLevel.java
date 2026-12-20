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
    GROVE_DEPTHS("grove_depths","Глубина рощи");
    public final String id,title;
    public final List<DefenderType> unlocks;
    CampaignLevel(String id,String title,DefenderType... unlocks){this.id=id;this.title=title;this.unlocks=List.of(unlocks);}
    public int number(){return ordinal()+1;}
    public boolean available(Set<String> cleared){return ordinal()==0||cleared.contains(values()[ordinal()-1].id);}
    public int gold(boolean first){return first?80+10*ordinal():20+5*ordinal();}
    public int biomass(boolean first){return first&&number()>=4?5:0;}
    public static CampaignLevel byId(String id){for(var l:values())if(l.id.equals(id))return l;throw new IllegalArgumentException("Unknown campaign level "+id);}
    public static CampaignLevel next(Set<String> cleared){
        for(var l:values())if(l.available(cleared)&&!cleared.contains(l.id))return l;
        return values()[values().length-1];
    }
}
