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
    DARK_FLOWER("dark_flower","Цветок тьмы",25,1,0,0);
    private final String id,title;
    private final int cost;
    private final double radius,damage,rate;
    DefenderType(String id,String title,int cost,double radius,double damage,double rate) {
        this.id=id;this.title=title;this.cost=cost;this.radius=radius;this.damage=damage;this.rate=rate;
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
        return switch(this){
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
