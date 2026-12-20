package com.niqzaz.lazykingdoms.content;

/** The four first-level/next-level definitions; combat statistics are added at LK-03. */
public enum DefenderType {
    FIRE_SLIME("fire_slime", "Огонь", 40, 2.5, false),
    NATURE_FLOWER("nature_flower", "Цветок природы", 25, 1, true),
    WATER_SLIME("water_slime", "Вода", 40, 2.7, false),
    ELECTRIC_FLOWER("electric_flower", "Цветок электричества", 25, 1, true);
    private final String id, title;
    private final int cost;
    private final double radius;
    private final boolean flower;
    DefenderType(String id, String title, int cost, double radius, boolean flower) {
        this.id=id; this.title=title; this.cost=cost; this.radius=radius; this.flower=flower;
    }
    public String id() { return id; }
    public String title() { return title; }
    public int cost() { return cost; }
    public double radius() { return radius; }
    public boolean flower() { return flower; }
}
