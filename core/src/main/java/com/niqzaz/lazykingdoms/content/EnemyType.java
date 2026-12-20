package com.niqzaz.lazykingdoms.content;

/** First four enemy archetypes. Speed is measured in cells per second. */
public enum EnemyType {
    ORDINARY(60,1,1,4), FAST(35,1.7,1,3), HEAVY(180,.65,3,8), SPECIALIST(100,.9,2,6);
    public final int hp, heartDamage, rewardGold;
    public final double speed;
    EnemyType(int hp,double speed,int heartDamage,int rewardGold) {
        this.hp=hp;this.speed=speed;this.heartDamage=heartDamage;this.rewardGold=rewardGold;
    }
}
