package com.niqzaz.lazykingdoms.content;

/** The spring campaign redistributes, rather than removes, the initial mana budget. */
public final class CampaignPacing {
    public static final int SPRING_OPENING_CAP = 120;
    private CampaignPacing() {}

    public record Setup(LevelLayout layout, WaveSource waves) {}

    public static Setup prepare(Era era, LevelLayout base, WaveSource original) {
        var layout = era.layout(base);
        var source = era.waves(layout, original);
        if (era != Era.SPRING || CampaignLevel.byId(base.id()).number() < 4
                || source.endless() || source.count() < 3 || layout.startingMana() <= SPRING_OPENING_CAP)
            return new Setup(layout, source);

        int withheld = layout.startingMana() - SPRING_OPENING_CAP;
        var paced = new LevelLayout(layout.id(), layout.grid(), SPRING_OPENING_CAP,
                layout.heartHP(), layout.waveIds());
        return new Setup(paced, new WaveSource() {
            @Override public int count() { return source.count(); }
            @Override public double hpMultiplier(int i) { return source.hpMultiplier(i); }
            @Override public WaveCatalog.Wave wave(int i) {
                var w = source.wave(i);
                int extra = i == 0 ? withheld / 2 : i == 1 ? withheld - withheld / 2 : 0;
                return extra == 0 ? w : new WaveCatalog.Wave(w.id(), w.groups(), w.manaReward() + extra);
            }
        });
    }
}
