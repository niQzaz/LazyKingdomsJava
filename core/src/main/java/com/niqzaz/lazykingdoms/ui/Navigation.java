package com.niqzaz.lazykingdoms.ui;

/** Pure Java routes. No platform input, rendering, or persistence. */
public final class Navigation {
    public enum Destination { HOME, JOURNAL, GUIDE, LESSON, TESTS, OAK, REBIRTH, LEVEL_PREVIEW, LOADOUT, MAP, COLLECTION, WORKSHOP, MODES, ORDERS, SETTINGS, EXIT_CONFIRM }
    private Destination destination = Destination.HOME;
    private Destination loadoutOrigin = Destination.HOME;
    public Destination destination() { return destination; }
    public void start() {
        if (destination == Destination.HOME) destination = Destination.LEVEL_PREVIEW;
    }
    public void loadout(){
        if(destination==Destination.HOME||destination==Destination.MAP||destination==Destination.MODES||destination==Destination.ORDERS){
            loadoutOrigin=destination;destination=Destination.LOADOUT;
        }
    }
    public void journal(){destination=Destination.JOURNAL;}
    public void guide(){destination=Destination.GUIDE;}
    public void lesson(){destination=Destination.LESSON;}
    public void tests(){destination=Destination.TESTS;}
    public void oak(){destination=Destination.OAK;}
    public void rebirth(){if(destination==Destination.OAK)destination=Destination.REBIRTH;}
    public void map(){destination=Destination.MAP;}
    public void collection(){destination=Destination.COLLECTION;}
    public void workshop(){destination=Destination.WORKSHOP;}
    public void orders(){destination=Destination.ORDERS;}
    public void modes(){destination=Destination.MODES;}
    public void settings() {
        if (destination == Destination.HOME) destination = Destination.SETTINGS;
    }
    public void back() {
        destination = destination == Destination.ORDERS ? Destination.MODES : destination == Destination.REBIRTH ? Destination.OAK : destination == Destination.LOADOUT ? loadoutOrigin : destination == Destination.HOME ? Destination.EXIT_CONFIRM : Destination.HOME;
    }
    public boolean canExit() { return destination == Destination.EXIT_CONFIRM; }
}
