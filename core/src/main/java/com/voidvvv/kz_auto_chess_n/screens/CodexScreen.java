package com.voidvvv.kz_auto_chess_n.screens;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.voidvvv.kz_auto_chess_n.render.ui.ReferenceOverlay;
import com.voidvvv.kz_auto_chess_n.render.ui.ReferenceViewport;
import com.voidvvv.kz_auto_chess_n.render.ui.ReferenceWidgets;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.voidvvv.kz_auto_chess_n.config.GameBalance;
import com.voidvvv.kz_auto_chess_n.data.GameData;
import com.voidvvv.kz_auto_chess_n.data.HeroData;
import com.voidvvv.kz_auto_chess_n.data.SceneData;
import com.voidvvv.kz_auto_chess_n.data.UnitData;
import com.voidvvv.kz_auto_chess_n.render.Assets;
import com.voidvvv.kz_auto_chess_n.render.board.BoardGeometry;
import com.voidvvv.kz_auto_chess_n.save.HeroProgress;
import com.voidvvv.kz_auto_chess_n.save.MetaService;
import com.voidvvv.kz_auto_chess_n.save.Profile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 图鉴屏 MVP（architecture §七 CodexScreen，Phase 5 Q5 销账）：英雄熟练度 + 场景解锁只读。 */
public final class CodexScreen implements Screen {
    private final Game game;
    private final Assets assets;
    private final GameData data;
    private final MetaService metaService;
    private final Stage stage;
    private final ReferenceOverlay reference;
    private final ReferenceWidgets.Action traits;
    private final List<String> lines = new ArrayList<String>();

    public CodexScreen(Game game, Assets assets, GameData data, MetaService metaService) {
        this.game = game;
        this.assets = assets;
        this.data = data;
        this.metaService = metaService;
        this.stage = new Stage(new FitViewport(BoardGeometry.VIRTUAL_W, BoardGeometry.VIRTUAL_H));
        Actor back = new BackButton();
        back.setPosition(12f, 12f);
        stage.addActor(back);
        reference = new ReferenceOverlay(assets);
        traits = new ReferenceWidgets.Action(assets, "羁绊", () -> reference.showIndex(data, null));
        stage.addActor(traits);
        stage.addActor(reference);
        Set<String> unlocked = metaService.unlockedSceneIds(data);
        for (HeroData hero : data.getHeroes().values()) {
            lines.addAll(codexHeroLines(hero, metaService.getProfile(), data));
        }
        for (SceneData scene : data.getScenes().values()) {
            lines.addAll(codexSceneLines(scene, unlocked, metaService.getProfile()));
        }
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputMultiplexer(new InputAdapter() {
            @Override public boolean keyDown(int key) {
                if (reference.key(key, false)) return true;
                if (key == Input.Keys.BACK || key == Input.Keys.ESCAPE) {
                    leave();
                    return true;
                }
                if (key == Input.Keys.ENTER || key == Input.Keys.SPACE) {
                    traits.activate();
                    return true;
                }
                return false;
            }
        }, stage));
    }

    @Override
    public void render(float delta) {
        ScreenUtils.clear(0.05f, 0.04f, 0.08f, 1f);
        stage.getBatch().begin();
        assets.titleFont().draw(stage.getBatch(), "图鉴", 0f, 342f,
                BoardGeometry.VIRTUAL_W, com.badlogic.gdx.utils.Align.center, false);
        float y = BoardGeometry.VIRTUAL_H - 64f;
        for (int i = 0; i < lines.size() && y > 44f; i++) {
            assets.bodyFont().draw(stage.getBatch(), lines.get(i), 16f, y);
            y -= 14f;
        }
        stage.getBatch().end();
        reference.fit();
        com.badlogic.gdx.math.Rectangle safe = ReferenceViewport.usable(stage.getViewport());
        float target = ReferenceViewport.target(stage.getViewport());
        float top = Math.min(346, safe.y + safe.height);
        traits.setBounds(safe.x + safe.width - Math.max(104, target), top - target, Math.max(104, target), target);
        traits.setVisible(!reference.isOpen());
        stage.act(delta);
        stage.draw();
    }

    @Override
    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    @Override
    public void pause() {
    }

    @Override
    public void resume() {
    }

    @Override
    public void hide() {
    }

    @Override
    public void dispose() {
        stage.dispose();
    }

    private void leave() {
        game.setScreen(new MainMenuScreen(game, assets, data, metaService));
    }

    private final class BackButton extends Actor {
        private final ClickListener listener;

        BackButton() {
            setSize(96f, 44f);
            this.listener = new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    leave();
                }
            };
            addListener(listener);
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            com.voidvvv.kz_auto_chess_n.render.ButtonArt.drawShell(batch, assets, listener,
                    getX(), getY(), getWidth(), getHeight(), parentAlpha, false);
            assets.uiFont().draw(batch, "返回", getX(), getY() + 26f, getWidth(),
                    com.badlogic.gdx.utils.Align.center, false);
        }
    }

    /** 英雄块文案（包级静态可测） */
    static List<String> codexHeroLines(HeroData hero, Profile profile, GameData data) {
        List<String> result = new ArrayList<String>(2);
        HeroProgress progress = profile.getHeroProgress().get(hero.getId());
        int level = progress == null ? 1 : progress.getLevel();
        int exp = progress == null ? 0 : progress.getExp();
        int need = GameBalance.masteryExpToNext(level);
        String mastery = need > 0
                ? "Lv." + level + "（经验 " + exp + "/" + need + "）"
                : "Lv." + level + "（满级）";
        result.add("【" + hero.getName() + "】" + RunSetupScreen.passiveText(hero) + " · " + mastery);
        UnitData legendary = hero.getLegendaryUnitId() == null
                ? null : data.getUnit(hero.getLegendaryUnitId());
        String legendaryText = legendary == null ? "" : " · 专属传奇：" + legendary.getName()
                + (level >= 3 ? "（已解锁）" : "（Lv.3 解锁）");
        result.add("   " + hero.getDesc() + legendaryText);
        return result;
    }

    /** 场景块文案（包级静态可测） */
    static List<String> codexSceneLines(SceneData scene, Set<String> unlocked, Profile profile) {
        List<String> result = new ArrayList<String>(1);
        boolean isUnlocked = unlocked.contains(scene.getId());
        boolean completed = profile.getCompletedScenes().contains(scene.getId());
        String status = completed ? "已通关" : (isUnlocked ? "已解锁" : "未解锁");
        result.add("【" + scene.getName() + "】" + status);
        return result;
    }
}
