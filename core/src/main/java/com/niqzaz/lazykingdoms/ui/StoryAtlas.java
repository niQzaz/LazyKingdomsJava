package com.niqzaz.lazykingdoms.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.niqzaz.lazykingdoms.content.DefenderType;
import com.niqzaz.lazykingdoms.content.EnemyType;

/** Shared across menu, previews and battle. No model IDs depend on sheet positions. */
public final class StoryAtlas implements Disposable {
    private final Texture heroes=texture("heroes.png"), starters=texture("starters.png"), enemies=texture("enemies.png");
    public final Texture turf=texture("turf.jpg");
    private final TextureRegion[][] allies=TextureRegion.split(heroes,160,160);
    private final TextureRegion[] firstPair=TextureRegion.split(starters,160,160)[0];
    private final TextureRegion[][] foes=TextureRegion.split(enemies,192,192);
    private static Texture texture(String name){
        Texture t=new Texture(Gdx.files.internal("story/"+name));
        t.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        return t;
    }
    public TextureRegion hero(DefenderType type){
        int i=switch(type){
            case FIRE_SLIME -> 16; case NATURE_FLOWER -> 17;
            case WATER_SLIME -> 0; case NATURE_SLIME -> 1; case ELECTRIC_SLIME -> 2; case LIGHT_SLIME -> 3;
            case DARK_SLIME -> 4; case ELECTRIC_FLOWER -> 5; case LIGHT_FLOWER -> 6; case WATER_FLOWER -> 7;
            case FIRE_FLOWER -> 8; case DARK_FLOWER -> 9; case EMBER -> 10; case BUBBLE -> 11;
            case THORN -> 12; case THUNDER -> 13; case PRISM -> 14; case ECLIPSE -> 15;
        };
        return i>=16?firstPair[i-16]:allies[i/4][i%4];
    }
    public TextureRegion enemy(EnemyType type){
        return switch(type){
            case ORDINARY -> foes[0][0]; case FAST -> foes[0][1]; case HEAVY -> foes[0][2];
            case SPECIALIST -> foes[1][0]; case BOSS -> foes[1][1]; case ELITE -> foes[1][2];
            case GOLEM -> foes[2][0]; case WARDEN -> foes[2][1];
        };
    }
    public boolean isHero(TextureRegion region){return region.getTexture()==heroes || region.getTexture()==starters;}
    public TextureRegion rocks(){return foes[2][2];}
    @Override public void dispose(){heroes.dispose();starters.dispose();enemies.dispose();turf.dispose();}
}
