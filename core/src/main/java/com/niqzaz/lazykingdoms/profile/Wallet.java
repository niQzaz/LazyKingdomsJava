package com.niqzaz.lazykingdoms.profile;

import java.util.Optional;

/** Persistent currencies only. Mana belongs to PreparationBoard and is never persisted. */
public record Wallet(long gold,long biomass,long wisdomSeeds) {
    public static final long GOLD_CAP=1_000_000, BIOMASS_CAP=10_000, SEEDS_CAP=1_000;
    public static final Wallet ZERO=new Wallet(0,0,0);
    public Wallet {
        if(gold<0||gold>GOLD_CAP||biomass<0||biomass>BIOMASS_CAP||wisdomSeeds<0||wisdomSeeds>SEEDS_CAP)
            throw new IllegalArgumentException("Wallet outside limits");
    }
    public record Grant(Wallet balance,Wallet credited,Wallet overflow){}
    public Grant grant(Wallet amount){
        var credited=new Wallet(Math.min(GOLD_CAP-gold,amount.gold),Math.min(BIOMASS_CAP-biomass,amount.biomass),Math.min(SEEDS_CAP-wisdomSeeds,amount.wisdomSeeds));
        return new Grant(new Wallet(gold+credited.gold,biomass+credited.biomass,wisdomSeeds+credited.wisdomSeeds),credited,
                new Wallet(amount.gold-credited.gold,amount.biomass-credited.biomass,amount.wisdomSeeds-credited.wisdomSeeds));
    }
    public Optional<Wallet> debit(Wallet amount){
        if(gold<amount.gold||biomass<amount.biomass||wisdomSeeds<amount.wisdomSeeds)return Optional.empty();
        return Optional.of(new Wallet(gold-amount.gold,biomass-amount.biomass,wisdomSeeds-amount.wisdomSeeds));
    }
}
