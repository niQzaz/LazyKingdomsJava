package com.niqzaz.lazykingdoms.content;

/** Stable element definitions; flowers have Chebyshev radius one and never attack. */
public enum DefenderType {
    FIRE_SLIME("fire_slime","Огонь",40,2.5,24,1),
    WATER_SLIME("water_slime","Вода",40,2.7,15,1.2),
    NATURE_SLIME("nature_slime","Природа",40,2.4,18,.9),
    ELECTRIC_SLIME("electric_slime","Молния",45,2,12,1.8),
    LIGHT_SLIME("light_slime","Свет",45,3,20,.8),
    DARK_SLIME("dark_slime","Тьма",55,2.3,38,.55),
    NATURE_FLOWER("nature_flower","Цветок природы",25,1,0,0),
    ELECTRIC_FLOWER("electric_flower","Цветок молнии",25,1,0,0),
    LIGHT_FLOWER("light_flower","Цветок света",25,1,0,0),
    WATER_FLOWER("water_flower","Цветок воды",25,1,0,0),
    FIRE_FLOWER("fire_flower","Цветок огня",25,1,0,0),
    DARK_FLOWER("dark_flower","Цветок тьмы",25,1,0,0),
    EMBER("ember","Искрик",40,2.1,10,2.4,FIRE_SLIME,Rarity.UNCOMMON,1,"Быстрые выстрелы по одной цели"),
    BUBBLE("bubble","Пузырник",50,2.4,13,1,WATER_SLIME,Rarity.UNCOMMON,2,"Замедляет цель на 25% на 1 с"),
    THORN("thorn","Терн",50,2.5,19,1,NATURE_SLIME,Rarity.RARE,3,"Шип задевает врага позади за 60% урона"),
    THUNDER("thunder","Громик",55,2.2,15,1.3,ELECTRIC_SLIME,Rarity.EPIC,4,"Каждый третий выстрел наносит двойной урон"),
    PRISM("prism","Призматик",55,3,18,1,LIGHT_SLIME,Rarity.EPIC,5,"На 75% больше урона тяжёлым, элите и боссам"),
    ECLIPSE("eclipse","Затмение",65,2.4,22,.8,DARK_SLIME,Rarity.LEGENDARY,6,"Каждое 3-е попадание: зона +15% урона на 2 с");

    public enum Rarity {
        COMMON("Обычная"),UNCOMMON("Необычная"),RARE("Редкая"),EPIC("Эпическая"),LEGENDARY("Легендарная");
        public final String title;
        Rarity(String title){this.title=title;}
    }
    private final DefenderType element;
    private final Rarity rarity;
    private final int rewardLevel;
    private final String skill;
    private final String id,title;
    private final int cost;
    private final double radius,damage,rate;
    DefenderType(String id,String title,int cost,double radius,double damage,double rate) {
        this(id,title,cost,radius,damage,rate,null,Rarity.COMMON,0,"");
    }
    DefenderType(String id,String title,int cost,double radius,double damage,double rate,
                 DefenderType element,Rarity rarity,int rewardLevel,String skill){
        this.element=element;this.rarity=rarity;this.rewardLevel=rewardLevel;this.skill=skill;
        this.id=id;this.title=title;this.cost=cost;this.radius=radius;this.damage=damage;this.rate=rate;
    }
    public DefenderType element(){return element==null?this:element;}
    public boolean specialist(){return element!=null;}
    public Rarity rarity(){return rarity;}
    public int rewardLevel(){return rewardLevel;}
    public String speciesName(){
        return switch(this){
            case FIRE_SLIME -> "Огневик";case WATER_SLIME -> "Капелька";case NATURE_SLIME -> "Листик";
            case ELECTRIC_SLIME -> "Искровик";case LIGHT_SLIME -> "Светлячок";case DARK_SLIME -> "Уголёк";
            default -> title;
        };
    }
    public String ability(){
        return switch(this){
            case FIRE_SLIME -> "Одиночный огненный выстрел";case WATER_SLIME -> "Равномерный обстрел водой";
            case NATURE_SLIME -> "Бросает острый шип";case ELECTRIC_SLIME -> "Частые разряды вблизи";
            case LIGHT_SLIME -> "Дальнобойный луч";case DARK_SLIME -> "Мощный теневой снаряд";
            default -> skill;
        };
    }
    public String id(){return id;}
    public String title(){return title;}
    public int cost(){return cost;}
    public double radius(){return radius;}
    public double damage(){return damage;}
    public int periodTicks(){return flower()?0:Math.max(1,(int)Math.round(30/rate));}
    public boolean flower(){return damage==0;}
    /** Homing projectile speed in cells per second (LK-07A baseline hypotheses). */
    public double projectileSpeed(){
        return switch(element()){
            case FIRE_SLIME -> 9;
            case WATER_SLIME -> 8;
            case NATURE_SLIME -> 7;
            case ELECTRIC_SLIME -> 15;
            case LIGHT_SLIME -> 13;
            case DARK_SLIME -> 6;
            default -> 0;
        };
    }
    public static DefenderType fromId(String id) {
        for(var t:values())if(t.id.equals(id))return t;
        throw new IllegalArgumentException("Unknown defender "+id);
    }
}
