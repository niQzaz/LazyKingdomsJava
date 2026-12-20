package com.niqzaz.lazykingdoms.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.niqzaz.lazykingdoms.ui.MenuStyle;
import com.niqzaz.lazykingdoms.ui.Navigation;
import com.niqzaz.lazykingdoms.ui.SafeBounds;

/** Menu navigation and settings; preparation is a separate screen. */
public final class FoundationScreen extends ScreenAdapter {
    private final FitViewport viewport = new FitViewport(1280, 720);
    private final Stage stage = new Stage(viewport);
    private final Navigation navigation = new Navigation();
    private final MenuStyle style;
    private final Preferences preferences;
    private final Runnable openPreparation,openSynergyTest;
    private final InputMultiplexer input;
    private Navigation.Destination displayed;
    private SafeBounds bounds;
    private boolean largeText;
    private boolean dirty = true;

    public FoundationScreen(MenuStyle style, Runnable openPreparation,Runnable openSynergyTest) {
        this.style = style;
        this.openPreparation = openPreparation;this.openSynergyTest=openSynergyTest;
        preferences = Gdx.app.getPreferences("lazykingdoms-ui");
        largeText = preferences.getBoolean("largeText", false);
        input = new InputMultiplexer(new InputAdapter() {
            @Override public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                    navigation.back();
                    return true;
                }
                return false;
            }
        }, stage);
    }

    @Override public void show() {
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(input);
        updateViewport();
        rebuild();
    }
    @Override public void hide() {
        stage.cancelTouchFocus();
        if (Gdx.input.getInputProcessor() == input) {
            Gdx.input.setInputProcessor(null);
            Gdx.input.setCatchKey(Input.Keys.BACK, false);
        }
    }
    @Override public void pause() { stage.cancelTouchFocus(); }
    @Override public void resume() { bounds = null; updateViewport(); }
    @Override public void resize(int width, int height) { updateViewport(); }

    private void updateViewport() {
        int w = Gdx.graphics.getWidth(), h = Gdx.graphics.getHeight();
        if (w <= 0 || h <= 0) return;
        SafeBounds next = SafeBounds.of(w, h, Gdx.graphics.getSafeInsetLeft(),
                Gdx.graphics.getSafeInsetTop(), Gdx.graphics.getSafeInsetRight(),
                Gdx.graphics.getSafeInsetBottom());
        if (next.equals(bounds)) return;
        stage.cancelTouchFocus();
        bounds = next;
        viewport.update(next.width(), next.height(), true);
        viewport.setScreenPosition(viewport.getScreenX()+next.x(), viewport.getScreenY()+next.y());
        viewport.apply(true);
    }

    private void rebuild() {
        displayed = navigation.destination();
        dirty = false;
        stage.clear();
        Table root = new Table();
        root.setFillParent(true);
        root.pad(36);
        stage.addActor(root);
        switch (displayed) {
            case HOME -> {
                Table content = new Table();
                Label title = style.label("LazyKingdoms", 1.48f, false);
                content.add(title).left().padBottom(14).row();
                Label intro = body("Вырастите свой сад защитников.");
                content.add(intro).width(850).left().padBottom(42).row();
                content.add(action("Начать", true, () -> { navigation.start(); openPreparation.run(); })).width(456).height(132).left().padBottom(18).row();
                content.add(action("Тест синергий", false, openSynergyTest)).width(456).height(112).left().padBottom(18).row();
                content.add(action("Настройки", false, navigation::settings)).width(456).height(112).left();
                root.add(content).expand().center();
            }
            case LEVEL_PREVIEW -> throw new IllegalStateException("Preparation uses its own screen");
            case SETTINGS -> {
                heading(root, "Настройки");
                root.add(body("Увеличивает пояснения в меню.")).width(880).padBottom(26).row();
                root.add(action(largeText ? "Крупный текст: вкл." : "Крупный текст: выкл.", true, () -> {
                    largeText = !largeText;
                    preferences.putBoolean("largeText", largeText).flush();
                    dirty = true;
                })).width(650).height(132).padBottom(20).row();
                root.add(action("Назад", false, navigation::back)).width(456).height(132);
            }
            case EXIT_CONFIRM -> {
                heading(root, "Выйти из игры?");
                root.add(action("Остаться", true, navigation::back)).width(456).height(132).padBottom(20).row();
                root.add(action("Выйти", false, () -> { if (navigation.canExit()) Gdx.app.exit(); })).width(456).height(132);
            }
        }
    }
    private void heading(Table root, String title) {
        root.add(style.label(title, 1.18f, false)).padBottom(30).row();
    }
    private Label body(String value) {
        Label label = style.label(value, largeText ? 0.86f : 0.70f, true);
        label.setWrap(true);
        label.setAlignment(Align.left);
        return label;
    }
    private TextButton action(String value, boolean primary, Runnable callback) {
        TextButton button = style.button(value, primary);
        button.setName(value);
        button.addListener(new ClickListener() {
            @Override public void clicked(InputEvent event, float x, float y) {
                // Ignore stale actors after an earlier event requested a route change.
                if (!dirty && displayed == navigation.destination()) callback.run();
            }
        });
        return button;
    }
    @Override public void render(float delta) {
        updateViewport();
        if (dirty || displayed != navigation.destination()) rebuild();
        ScreenUtils.clear(MenuStyle.BACKGROUND);
        viewport.apply();
        stage.act(Math.min(delta, 1f/15f));
        stage.draw();
    }
    @Override public void dispose() { stage.dispose(); }
}
