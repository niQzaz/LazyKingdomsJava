package com.niqzaz.lazykingdoms.lwjgl3;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.ScreenUtils;
import com.niqzaz.lazykingdoms.LazyKingdomsGame;

/** Opt-in actual GL, Scene2D touch and navigation smoke; not used in normal play. */
final class FoundationSmoke extends ApplicationAdapter {
    private final LazyKingdomsGame game = new LazyKingdomsGame();
    private int step;
    @Override public void create() { game.create(); }
    @Override public void resize(int width, int height) { game.resize(width, height); }
    @Override public void pause() { game.pause(); }
    @Override public void resume() { game.resume(); }
    @Override public void dispose() { game.dispose(); }

    @Override public void render() {
        game.render();
        switch (step++) {
            case 0 -> { screenshot("home"); click("Начать"); }
            case 1 -> { screenshot("preview"); click("Назад"); }
            case 2 -> { require("Начать"); Gdx.graphics.setWindowedMode(1000, 650); }
            case 3 -> click("Настройки");
            case 4 -> {
                screenshot("settings-resized");
                Actor toggle = stage().getRoot().findActor("Крупный текст: выкл.");
                click(toggle != null ? "Крупный текст: выкл." : "Крупный текст: вкл.");
            }
            case 5 -> {
                // Toggle back to leave the UI preference in its prior state.
                Actor toggle = stage().getRoot().findActor("Крупный текст: выкл.");
                click(toggle != null ? "Крупный текст: выкл." : "Крупный текст: вкл.");
            }
            case 6 -> Gdx.input.getInputProcessor().keyDown(Input.Keys.ESCAPE);
            case 7 -> { require("Начать"); Gdx.input.getInputProcessor().keyDown(Input.Keys.ESCAPE); }
            case 8 -> { require("Выйти"); click("Остаться"); }
            case 9 -> {
                require("Начать");
                Gdx.app.log("LK-01", "Smoke PASS: rendered home, preview, settings, resize, touch, Back, exit cancel");
                Gdx.app.exit();
            }
            default -> throw new IllegalStateException("Unexpected smoke state");
        }
    }
    private Stage stage() { return (Stage) ((InputMultiplexer) Gdx.input.getInputProcessor()).getProcessors().get(1); }
    private Actor require(String name) {
        Actor actor = stage().getRoot().findActor(name);
        if (actor == null || !actor.isVisible()) throw new IllegalStateException("Missing actor: " + name);
        return actor;
    }
    private void click(String name) {
        Actor actor = require(name);
        Vector2 p = stage().stageToScreenCoordinates(actor.localToStageCoordinates(new Vector2(actor.getWidth()/2, actor.getHeight()/2)));
        var input = Gdx.input.getInputProcessor();
        if (!input.touchDown(Math.round(p.x), Math.round(p.y), 0, Input.Buttons.LEFT))
            throw new IllegalStateException("Touch not handled: " + name);
        input.touchUp(Math.round(p.x), Math.round(p.y), 0, Input.Buttons.LEFT);
    }
    private void screenshot(String name) {
        var path = Gdx.files.local("../lwjgl3/build/lk01-smoke/" + name + ".png");
        path.parent().mkdirs();
        Pixmap pixels = ScreenUtils.getFrameBufferPixmap(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        try { PixmapIO.writePNG(path, pixels, -1, true); }
        finally { pixels.dispose(); }
    }
}
