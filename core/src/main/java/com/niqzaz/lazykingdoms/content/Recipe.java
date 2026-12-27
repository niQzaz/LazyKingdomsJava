package com.niqzaz.lazykingdoms.content;

/** Version 1 lab recipes. Compost uses biomass, elixirs use essence. */
public enum Recipe {
    COMPOST("Компост",20,20,"5 эссенции"),
    POWER("Сила",3,30,"+10% урона"),
    HEART("Сердце",3,30,"+2 здоровья сердца"),
    ABUNDANCE("Изобилие",4,45,"+20 стартовой маны"),
    RESONANCE("Резонанс",4,45,"+25% к эффектам аур");

    public final String title,effect;
    public final int cost,minutes;
    Recipe(String title,int cost,int minutes,String effect){
        this.title=title;this.cost=cost;this.minutes=minutes;this.effect=effect;
    }
    public long duration(){return minutes*60000L;}
    public String price(){return cost+(this==COMPOST?" биомассы":" эссенции");}
    public static int heartBonus(Recipe active){return active==HEART?2:0;}
    public static Recipe legacy(boolean used){return used?ABUNDANCE:null;}
}
