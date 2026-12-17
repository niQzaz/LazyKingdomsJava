package com.niqzaz.lazykingdoms.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;

/** Temporary lifecycle/viewport smoke screen. Not a playable battle or final menu. */
public final class FoundationScreen extends ScreenAdapter {
    private final FitViewport viewport = new FitViewport(1280, 720);
    private final ShapeRenderer shapes = new ShapeRenderer();
    @Override
    public void show() {
        viewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
    }
    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }
    @Override
    public void render(float delta) {
        ScreenUtils.clear(Color.valueOf("263B2D"));
        viewport.apply();
        shapes.setProjectionMatrix(viewport.getCamera().combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(Color.valueOf("63864D"));
        shapes.rect(120, 100, 1040, 520);
        shapes.setColor(Color.valueOf("D9BB85"));
        shapes.rect(120, 330, 1040, 60);
        shapes.setColor(Color.valueOf("D5A64D"));
        shapes.circle(640, 470, 56);
        shapes.end();
    }
    @Override
    public void dispose() {
        shapes.dispose();
    }
}
