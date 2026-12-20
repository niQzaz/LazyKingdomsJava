package com.niqzaz.lazykingdoms.content;

/** First four enemy archetypes. Speed is measured in cells per second. */
public enum EnemyType {
    ORDINARY(60,1,1), FAST(35,1.7,1), HEAVY(180,.65,3), SPECIALIST(100,.9,2);
    public final int hp, heartDamage;
    public final double speed;
    EnemyType(int hp,double speed,int heartDamage) {
        this.hp=hp;this.speed=speed;this.heartDamage=heartDamage;
    }
}
