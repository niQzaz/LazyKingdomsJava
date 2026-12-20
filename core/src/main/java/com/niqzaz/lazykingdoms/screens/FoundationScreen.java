package com.niqzaz.lazykingdoms.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.niqzaz.lazykingdoms.profile.ProfileService;
import com.niqzaz.lazykingdoms.profile.SaveRepository;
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
    private final ProfileService profiles;
    private final SaveRepository.Loaded loaded;
    private final Runnable retryLoad,resetProfile;
    private boolean resetConfirm;
    private String error="";
    private final Runnable openPreparation,openSynergyTest;
    private final InputMultiplexer input;
    private Navigation.Destination displayed;
    private SafeBounds bounds;
    private boolean largeText;
    private boolean dirty = true;

    public FoundationScreen(MenuStyle style,ProfileService profiles,SaveRepository.Loaded loaded,Runnable openPreparation,Runnable openSynergyTest,Runnable retryLoad,Runnable resetProfile) {
        this.style = style;
        this.openPreparation = openPreparation;this.openSynergyTest=openSynergyTest;
        this.profiles=profiles;this.loaded=loaded;this.retryLoad=retryLoad;this.resetProfile=resetProfile;
        largeText=loaded.ready()&&profiles.snapshot().largeText();
        input = new InputMultiplexer(new InputAdapter() {
            @Override public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
                    if(!loaded.ready()){
                        if(resetConfirm){resetConfirm=false;dirty=true;}else Gdx.app.exit();
                    }else{error="";navigation.back();}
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

    public void showError(String message){error=message;dirty=true;}
    private void rebuild() {
        displayed = navigation.destination();
        dirty = false;
        stage.clear();
        Table root = new Table();
        root.setFillParent(true);
        root.pad(36);
        stage.addActor(root);
        if(!loaded.ready()){
            heading(root,resetConfirm?"Создать новый профиль?":"Сохранение недоступно");
            Label reason=body(resetConfirm?"Старый прогресс не будет загружен. Исходные файлы останутся в папке восстановления.":loaded.notice());
            reason.setName("recoveryReason");root.add(reason).width(900).padBottom(24).row();
            if(resetConfirm){
                root.add(action("Создать новый",true,resetProfile)).width(580).height(112).padBottom(16).row();
                root.add(action("Отмена",false,()->{resetConfirm=false;dirty=true;})).width(580).height(112);
            }else{
                root.add(action("Повторить",true,retryLoad)).width(580).height(112).padBottom(16).row();
                if(loaded.status()==SaveRepository.LoadStatus.CORRUPT)
                    root.add(action("Новый профиль",false,()->{resetConfirm=true;dirty=true;})).width(580).height(112).padBottom(16).row();
                root.add(action("Выйти",false,()->Gdx.app.exit())).width(580).height(112);
            }
            return;
        }
        switch (displayed) {
            case HOME -> {
                Table content = new Table();
                var p=profiles.snapshot();var wallet=p.wallet();
                Label title=style.label("LazyKingdoms",1.25f,false);
                content.add(title).left().padBottom(8).row();
                Label funds=style.label("Золото: "+wallet.gold()+"   Биомасса: "+wallet.biomass()+"   Семена: "+wallet.wisdomSeeds(),.70f,false);
                funds.setName("wallet");funds.setWrap(true);content.add(funds).width(1060).left().padBottom(6).row();
                Label progress=body("Пройдено уровней: "+p.progress().clearedLevelIds().size()+"   Открыто видов: "+p.progress().unlocked().size());
                progress.setName("progress");content.add(progress).width(1060).left().padBottom(14).row();
                String message=!error.isEmpty()?error:profiles.notice();
                if(!message.isEmpty()){
                    Label note=style.label(message,.58f,false);note.setName("notice");note.setWrap(true);
                    content.add(note).width(1060).left().padBottom(10).row();
                }
                content.add(action("Начать",true,openPreparation)).width(456).height(104).left().padBottom(12).row();
                content.add(action("Тест синергий",false,openSynergyTest)).width(456).height(104).left().padBottom(12).row();
                content.add(action("Настройки",false,()->{error="";navigation.settings();})).width(456).height(104).left();
                root.add(content).expand().center();
            }
            case LEVEL_PREVIEW -> throw new IllegalStateException("Preparation uses its own screen");
            case SETTINGS -> {
                heading(root, "Настройки");
                root.add(body("Увеличивает пояснения в меню.")).width(880).padBottom(26).row();
                if(!error.isEmpty())root.add(body(error)).width(880).padBottom(12).row();
                root.add(action(largeText ? "Крупный текст: вкл." : "Крупный текст: выкл.", true, () -> {
                    try{profiles.setLargeText(!largeText);largeText=profiles.snapshot().largeText();error="";}
                    catch(ProfileService.SaveFailure e){error=e.getMessage();}
                    dirty=true;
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
