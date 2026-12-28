package com.niqzaz.lazykingdoms.content;

import java.util.List;

/** The spring campaign redistributes, rather than removes, the initial mana budget. */
public final class CampaignPacing {
    public static final int SPRING_OPENING_CAP = 120;
    private CampaignPacing() {}

    public record Setup(LevelLayout layout, WaveSource waves) {}

    // One readable opening per lesson. Later waves retain the authored routes and rewards.
    private record Opening(EnemyType type, int count, int interval, double hp) {}
    private static Opening opening(CampaignLevel level) {
        return switch (level) {
            case GROVE_DEPTHS -> new Opening(EnemyType.FAST, 18, 9, 1);
            case THREE_BROOKS -> new Opening(EnemyType.ELITE, 4, 90, 1);
            case MIST_GLADE -> new Opening(EnemyType.FAST, 24, 8, 1);
            case ECHO_GARDENS -> new Opening(EnemyType.ELITE, 5, 90, 1);
            case MOON_TERRACES -> new Opening(EnemyType.ELITE, 5, 90, 1.1);
            default -> null;
        };
    }

    public static Setup prepare(Era era, LevelLayout base, WaveSource original) {
        var layout = era.layout(base);
        var source = era.waves(layout, original);
        if (era != Era.SPRING || CampaignLevel.byId(base.id()).number() < 4
                || source.endless() || source.count() < 3 || layout.startingMana() <= SPRING_OPENING_CAP)
            return new Setup(layout, source);

        var first = opening(CampaignLevel.byId(base.id()));
        int withheld = layout.startingMana() - SPRING_OPENING_CAP;
        var paced = new LevelLayout(layout.id(), layout.grid(), SPRING_OPENING_CAP,
                layout.heartHP(), layout.waveIds());
        return new Setup(paced, new WaveSource() {
            @Override public int count() { return source.count(); }
            @Override public double hpMultiplier(int i) { return source.hpMultiplier(i) * (i == 0 && first != null ? first.hp() : 1); }
            @Override public WaveCatalog.Wave wave(int i) {
                var w = source.wave(i);
                int extra = i == 0 ? withheld / 2 : i == 1 ? withheld - withheld / 2 : 0;
                if (i == 0 && first != null) {
                    var group = new WaveCatalog.Group(first.type(), first.count(), 0, first.interval(), 0);
                    return new WaveCatalog.Wave(w.id(), List.of(group), w.manaReward() + extra);
                }
                return extra == 0 ? w : new WaveCatalog.Wave(w.id(), w.groups(), w.manaReward() + extra);
            }
        });
    }
}
