package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.voidvvv.kz_auto_chess_n.command.RunContext;
import com.voidvvv.kz_auto_chess_n.data.GameData;
import com.voidvvv.kz_auto_chess_n.data.SynergyData;
import com.voidvvv.kz_auto_chess_n.data.UnitData;
import com.voidvvv.kz_auto_chess_n.entities.BattleUnit;
import com.voidvvv.kz_auto_chess_n.entities.GamePhase;
import com.voidvvv.kz_auto_chess_n.entities.Side;
import com.voidvvv.kz_auto_chess_n.entities.Unit;
import com.voidvvv.kz_auto_chess_n.entities.WaveSpec;
import com.voidvvv.kz_auto_chess_n.input.HoverCandidate;
import com.voidvvv.kz_auto_chess_n.render.Assets;
import com.voidvvv.kz_auto_chess_n.render.PlaceholderKeys;
import com.voidvvv.kz_auto_chess_n.render.UiKeys;

import java.util.Collections;
import java.util.List;

public final class ReferenceOverlay extends Group {
    private enum Page { MENU, CARD, ROSTER, CURRENT, INDEX, TRAIT }
    private final Assets assets;
    private final Table shell = new Table();
    private final Array<ReferenceWidgets.Action> buttons = new Array<>();
    private Page page;
    private Runnable back;
    private Actor oldFocus;
    private Actor oldScroll;
    private ScrollPane scroll;
    private RunContext context;
    private CharacterCard card;
    private List<String> preview = Collections.emptyList();
    private int shopSlot = -1;
    private HoverCandidate source;
    private boolean enemy;
    private boolean fromCurrent;
    private SynergyData selected;
    private GameData library;
    private Rectangle safe = new Rectangle(8, 8, 624, 344);
    private float target = 44;
    private float currentScroll;
    private boolean fromRoster;
    private float rosterScroll;
    private float indexScroll;

    public ReferenceOverlay(Assets assets) {
        this.assets = assets;
        setSize(640, 360);
        setVisible(false);
        addActor(shell);
        addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent e, float x, float y, int pointer, int button) {
                if (e.getTarget() == ReferenceOverlay.this) back();
                return true;
            }
            @Override public boolean keyDown(InputEvent e, int keycode) {
                return key(keycode, com.badlogic.gdx.Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                        || com.badlogic.gdx.Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT));
            }
        });
    }

    public boolean isOpen() { return isVisible(); }

    public void fit() {
        if (getStage() == null) return;
        Rectangle updated = ReferenceViewport.usable(getStage().getViewport());
        float hit = ReferenceViewport.target(getStage().getViewport());
        if (updated.equals(safe) && hit == target) return;
        safe = updated;
        target = hit;
        if (isOpen()) build();
    }

    public void showCard(RunContext ctx, HoverCandidate unit, int slot) {
        UnitData template = slot < 0 ? unit.template() : ctx.getShop().slotAt(slot);
        if (template == null) return;
        fromRoster = page == Page.ROSTER && isOpen();
        if (fromRoster) rosterScroll = scroll.getScrollY();
        open(ctx);
        page = Page.CARD;
        shopSlot = slot;
        source = unit;
        card = new CharacterCard(template, unit.star(), unit.isEnemy(), unit.waveScale(), ctx.getGameData());
        preview = slot < 0 ? Collections.emptyList() : RosterPreviewText.purchase(ctx, slot);
        build();
    }

    public void showCurrent(RunContext ctx) {
        open(ctx);
        enemy = false;
        currentScroll = 0;
        page = Page.CURRENT;
        build();
    }

    public void showMenu(RunContext ctx) {
        open(ctx);
        page = Page.MENU;
        build();
    }

    public void showRoster(RunContext ctx) {
        open(ctx);
        page = Page.ROSTER;
        build();
    }

    public void showIndex(GameData data, Runnable onBack) {
        open(null);
        library = data;
        back = onBack;
        page = Page.INDEX;
        fromCurrent = false;
        build();
    }

    private void open(RunContext ctx) {
        if (!isOpen() && getStage() != null) {
            oldFocus = getStage().getKeyboardFocus();
            oldScroll = getStage().getScrollFocus();
        }
        context = ctx;
        setVisible(true);
    }

    public void close() {
        if (!isOpen()) return;
        setVisible(false);
        page = null;
        card = null;
        source = null;
        if (getStage() != null) {
            getStage().setKeyboardFocus(oldFocus != null && oldFocus.getStage() == getStage() ? oldFocus : null);
            getStage().setScrollFocus(oldScroll != null && oldScroll.getStage() == getStage() ? oldScroll : null);
        }
        shell.clearChildren();
    }

    private void back() {
        if (page == Page.TRAIT) {
            page = Page.INDEX;
            build();
            restoreScroll(indexScroll);
        } else if (page == Page.INDEX && fromCurrent) {
            page = Page.CURRENT;
            build();
            restoreScroll(currentScroll);
        } else if (page == Page.CARD && fromRoster) {
            showRoster(context);
            restoreScroll(rosterScroll);
        } else {
            Runnable callback = page == Page.INDEX ? back : null;
            close();
            if (callback != null) callback.run();
        }
    }

    private void restoreScroll(float position) {
        shell.validate();
        scroll.validate();
        scroll.setScrollY(position);
        scroll.updateVisualScroll();
    }

    public boolean key(int key, boolean reverse) {
        if (!isOpen()) return false;
        if (key == Input.Keys.ESCAPE || key == Input.Keys.BACK) {
            back();
        } else if (key == Input.Keys.TAB) {
            Actor focused = getStage().getKeyboardFocus();
            int index = focused instanceof ReferenceWidgets.Action
                    ? buttons.indexOf((ReferenceWidgets.Action) focused, true) : -1;
            int next = index < 0 ? (reverse ? buttons.size - 1 : 0)
                    : (index + (reverse ? -1 : 1) + buttons.size) % buttons.size;
            getStage().setKeyboardFocus(buttons.get(next));
        } else if (key == Input.Keys.ENTER || key == Input.Keys.SPACE) {
            Actor focused = getStage().getKeyboardFocus();
            if (focused instanceof ReferenceWidgets.Action) ((ReferenceWidgets.Action) focused).activate();
        } else if (scroll != null) {
            float delta;
            switch (key) {
                case Input.Keys.DOWN: delta = 22; break;
                case Input.Keys.UP: delta = -22; break;
                case Input.Keys.PAGE_DOWN: delta = 150; break;
                case Input.Keys.PAGE_UP: delta = -150; break;
                case Input.Keys.END: delta = scroll.getMaxY(); break;
                case Input.Keys.HOME: delta = -scroll.getMaxY(); break;
                default: return true;
            }
            scroll.setScrollY(Math.max(0, Math.min(scroll.getMaxY(), scroll.getScrollY() + delta)));
            scroll.updateVisualScroll();
        }
        return true;
    }

    public void tick(RunContext ctx, boolean suppressed) {
        if (!isOpen()) return;
        GamePhase phase = ctx.getRunState().getPhase();
        if (context != ctx || suppressed || phase != GamePhase.SHOPPING && phase != GamePhase.BATTLE
                || ((page == Page.INDEX || page == Page.TRAIT) && phase != GamePhase.SHOPPING)) {
            close();
        } else if (page == Page.CARD && shopSlot >= 0 && ctx.getShop().slotAt(shopSlot) != card.unit) {
            close();
        } else if (page == Page.CARD && source.kind() == HoverCandidate.Kind.BATTLE_UNIT) {
            BattleUnit unit = ctx.getBattleState() == null ? null : ctx.getBattleState().getUnitById(source.sourceId());
            if (unit == null || unit.isCleaned()) close();
        }
    }

    public void shopChanged() {
        if (page == Page.CARD && shopSlot >= 0) close();
        else if (page == Page.ROSTER && isOpen()) build();
    }

    private ReferenceWidgets.Action action(String text, Runnable runnable) {
        ReferenceWidgets.Action action = new ReferenceWidgets.Action(assets, text, runnable);
        buttons.add(action);
        return action;
    }

    private void build() {
        buttons.clear();
        shell.clear();
        shell.top().pad(8);
        float maxWidth = page == Page.CURRENT ? 270 : page == Page.INDEX || page == Page.TRAIT ? 616 : 344;
        float width = Math.min(safe.width, Math.max(maxWidth, target * 3 + 28));
        float height = Math.min(safe.height - (page == Page.CARD ? CharacterCard.CROWN : 0), 328);
        float x = page == Page.CURRENT ? safe.x + safe.width - width : safe.x + (safe.width - width) / 2;
        float y = safe.y + (safe.height - height - (page == Page.CARD ? CharacterCard.CROWN : 0)) / 2;
        shell.setBounds(x, y, width, height);
        shell.setBackground(page == Page.CARD ? null : new com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable(
                assets.uiPatch(UiKeys.PANEL_BODY.id())));

        Table header = new Table().left();
        String title;
        switch (page) {
            case CARD:
                title = card.heading() + (card.enemy ? "\n" + card.source() : "");
                if (width >= 250) header.add(new Image(card.portrait(assets))).size(32).padRight(6);
                break;
            case CURRENT: title = "当前羁绊"; break;
            case MENU: title = "资料与羁绊"; break;
            case ROSTER: title = "棋子资料"; break;
            case TRAIT: title = "羁绊图鉴 · " + selected.getName(); break;
            default: title = "羁绊图鉴"; break;
        }
        header.add(ReferenceWidgets.label(assets.referenceTitleFont(), title,
                ReferenceWidgets.INK, 1.2f, true)).growX().padRight(4);
        boolean codex = page == Page.INDEX || page == Page.TRAIT;
        if (!codex) header.add(action("关闭", this::back)).width(target).height(target);
        shell.add(header).growX().padBottom(5).row();

        Table content;
        switch (page) {
            case CARD:
                content = card.description(assets, width < 292, preview);
                break;
            case CURRENT:
                Table tabs = new Table();
                tabs.add(action("己方", () -> selectSide(false))).growX().height(target).padRight(3);
                tabs.add(action("敌方", () -> selectSide(true))).growX().height(target).padRight(3);
                if (context.getRunState().getPhase() == GamePhase.SHOPPING) {
                    tabs.add(action("羁绊图鉴", this::indexFromCurrent)).minWidth(Math.max(target, 58)).height(target);
                }
                shell.add(tabs).growX().padBottom(5).row();
                content = TraitReference.current(assets, context, enemy);
                if (context.getRunState().getPhase() == GamePhase.BATTLE) {
                    ReferenceWidgets.paragraph(content, assets, "羁绊图鉴在备战开放。", ReferenceWidgets.SUBTLE);
                }
                break;
            case ROSTER: content = roster(); break;
            case MENU:
                content = new Table().top().pad(8);
                content.add(action("当前羁绊", () -> showCurrent(context))).growX().height(target).padBottom(5).row();
                content.add(action("棋子资料", () -> showRoster(context))).growX().height(target).row();
                break;
            case TRAIT: content = TraitReference.codex(assets, library, selected); break;
            default: content = index(); break;
        }
        scroll = ReferenceWidgets.scroll(assets, content);
        shell.add(scroll).grow().row();
        if (codex) shell.add(action("返回", this::back)).width(Math.max(96, target)).height(target).left().padTop(4).row();
        if (getStage() != null) {
            getStage().setKeyboardFocus(codex ? buttons.peek() : buttons.first());
            getStage().setScrollFocus(scroll);
        }
    }

    private void selectSide(boolean value) {
        enemy = value;
        build();
    }

    private void indexFromCurrent() {
        library = context.getGameData();
        currentScroll = scroll.getScrollY();
        page = Page.INDEX;
        fromCurrent = true;
        build();
    }

    private Table index() {
        Table list = new Table().top().pad(6);
        for (SynergyData item : library.getSynergies().values()) {
            Table row = new Table();
            row.add(new Image(assets.region("icon_" + item.getId()))).size(24).padRight(8);
            row.add(action(item.getName(), () -> {
                selected = item;
                indexScroll = scroll.getScrollY();
                page = Page.TRAIT;
                build();
            })).growX().height(target);
            list.add(row).growX().padBottom(5).row();
        }
        return list;
    }

    private Table roster() {
        Table list = new Table().top().pad(5);
        if (context.getRunState().getPhase() == GamePhase.SHOPPING) {
            for (int i = 0; i < com.voidvvv.kz_auto_chess_n.config.GameBalance.SHOP_SLOTS; i++) {
                int slot = i;
                UnitData template = context.getShop().slotAt(i);
                if (template != null) rosterRow(list, "商店 " + (i + 1) + " · " + template.getName(),
                        HoverCandidate.NONE, slot);
            }
            for (Unit unit : context.getPlayer().getDeployedUnits()) rosterRow(list, "己方 · " + unit.getTemplate().getName(),
                    HoverCandidate.ofPlayerUnit(unit), -1);
            for (Unit unit : context.getPlayer().getBench()) rosterRow(list, "后备 · " + unit.getTemplate().getName(),
                    HoverCandidate.ofPlayerUnit(unit), -1);
            List<WaveSpec> wave = context.getRunState().getEnemyWave();
            for (int i = 0; i < wave.size(); i++) {
                WaveSpec spec = wave.get(i);
                rosterRow(list, "敌方 · " + spec.getTemplate().getName(),
                        HoverCandidate.ofEnemyPreview(i, spec.getTemplate(), spec.getStar(), spec.getScale()), -1);
            }
        } else if (context.getBattleState() != null) {
            for (BattleUnit unit : context.getBattleState().getUnits()) {
                if (!unit.isCleaned()) rosterRow(list, (unit.getSide() == Side.ENEMY ? "敌方 · " : "己方 · ")
                        + unit.getTemplate().getName(), HoverCandidate.ofBattleUnit(unit), -1);
            }
        }
        return list;
    }

    private void rosterRow(Table list, String text, HoverCandidate candidate, int slot) {
        list.add(action(text, () -> {
            if (candidate.kind() == HoverCandidate.Kind.BATTLE_UNIT) {
                BattleUnit current = context.getBattleState() == null ? null
                        : context.getBattleState().getUnitById(candidate.sourceId());
                if (current == null || current.isCleaned()) return;
            }
            showCard(context, candidate, slot);
        })).growX().height(target).padBottom(4).row();
    }

    @Override public void draw(Batch batch, float alpha) {
        float color = batch.getPackedColor();
        batch.setColor(0.045f, 0.048f, 0.071f, 0.73f);
        batch.draw(assets.region(PlaceholderKeys.WHITE), getX(), getY(), getWidth(), getHeight());
        batch.setPackedColor(color);
        if (card != null && page == Page.CARD) card.shell(assets, batch,
                shell.getX(), shell.getY(), shell.getWidth(), shell.getHeight());
        super.draw(batch, alpha);
    }
}
