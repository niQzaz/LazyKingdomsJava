package com.niqzaz.lazykingdoms.content;

/** Enemy archetypes; BOSS is the first regional boss prototype. Speed is measured in cells per second. */
public enum EnemyType {
    ORDINARY(60,1,1,4), FAST(35,1.7,1,3), HEAVY(180,.65,3,8), SPECIALIST(100,.9,2,6), BOSS(600,.55,8,20);
    public final int hp, heartDamage, rewardGold;
    public final double speed;
    EnemyType(int hp,double speed,int heartDamage,int rewardGold) {
        this.hp=hp;this.speed=speed;this.heartDamage=heartDamage;this.rewardGold=rewardGold;
    }
}
