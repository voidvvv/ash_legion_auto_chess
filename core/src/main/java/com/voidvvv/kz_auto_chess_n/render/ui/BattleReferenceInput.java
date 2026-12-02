package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.TimeUtils;
import com.voidvvv.kz_auto_chess_n.command.RunContext;
import com.voidvvv.kz_auto_chess_n.input.BoardInputProcessor;
import com.voidvvv.kz_auto_chess_n.input.HoverCandidate;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Runs before the drawer observer. Once captured, a pointer never reaches gameplay on release. */
public final class BattleReferenceInput extends InputAdapter {
    private static final long HOLD_NANOS = 450_000_000L;
    private final Stage stage;
    private final ReferenceOverlay overlay;
    private final ShopBar shop;
    private final Supplier<BoardInputProcessor> board;
    private final Supplier<RunContext> session;
    private final BooleanSupplier enabled;
    private final Actor roster;
    private final Actor traits;
    private final IntSet captured = new IntSet();
    private Press pending;

    private static final class Press {
        final int x, y, pointer, slot;
        final HoverCandidate unit;
        final long started = TimeUtils.nanoTime();

        Press(int x, int y, int pointer, int slot, HoverCandidate unit) {
            this.x = x;
            this.y = y;
            this.pointer = pointer;
            this.slot = slot;
            this.unit = unit;
        }
    }

    public BattleReferenceInput(Stage stage, ReferenceOverlay overlay, ShopBar shop,
                                Supplier<BoardInputProcessor> board, Supplier<RunContext> session,
                                BooleanSupplier enabled, Actor roster, Actor traits) {
        this.stage = stage;
        this.overlay = overlay;
        this.shop = shop;
        this.board = board;
        this.session = session;
        this.enabled = enabled;
        this.roster = roster;
        this.traits = traits;
    }

    @Override public boolean touchDown(int x, int y, int pointer, int button) {
        if (overlay.isOpen()) {
            captured.add(pointer);
            stage.touchDown(x, y, pointer, button);
            return true;
        }
        if (!enabled.getAsBoolean()) return false;
        int slot = shop.slotAtScreen(x, y);
        if (slot >= 0 && session.get().getShop().slotAt(slot) == null) slot = -1;
        HoverCandidate unit = slot < 0 && !uiActionAt(x, y) ? board.get().inspectAt(x, y) : HoverCandidate.NONE;
        if (slot < 0 && unit.isNone()) return false;
        if (button == Input.Buttons.RIGHT) {
            captured.add(pointer);
            overlay.showCard(session.get(), unit, slot);
            return true;
        }
        if (button == Input.Buttons.LEFT && pending == null
                && (slot >= 0 || Gdx.app.getType() == Application.ApplicationType.Android)) {
            pending = new Press(x, y, pointer, slot, unit);
        }
        return false;
    }

    private boolean uiActionAt(int x, int y) {
        com.badlogic.gdx.math.Vector2 point = stage.screenToStageCoordinates(new com.badlogic.gdx.math.Vector2(x, y));
        Actor hit = stage.hit(point.x, point.y, true);
        return hit == roster || hit == traits;
    }

    public void tick() {
        if (pending == null) return;
        if (!enabled.getAsBoolean() || overlay.isOpen() || board.get().isDragging()) {
            pending = null;
            return;
        }
        if (TimeUtils.timeSinceNanos(pending.started) < HOLD_NANOS) return;
        Press ready = pending;
        pending = null;
        if (ready.slot >= 0 ? session.get().getShop().slotAt(ready.slot) == null
                : board.get().inspectAt(ready.x, ready.y).key() != ready.unit.key()) return;
        stage.cancelTouchFocus();
        board.get().touchCancelled(ready.x, ready.y, ready.pointer, Input.Buttons.LEFT);
        captured.add(ready.pointer);
        overlay.showCard(session.get(), ready.unit, ready.slot);
    }

    public int holdPercent() {
        return pending == null ? 0 : (int) Math.min(99, 100 * TimeUtils.timeSinceNanos(pending.started) / HOLD_NANOS);
    }

    @Override public boolean touchDragged(int x, int y, int pointer) {
        if (captured.contains(pointer)) {
            if (overlay.isOpen()) stage.touchDragged(x, y, pointer);
            return true;
        }
        if (pending != null && pending.pointer == pointer) {
            float limit = 10 * Gdx.graphics.getDensity();
            if (Math.hypot(x - pending.x, y - pending.y) > limit) {
                boolean wasShop = pending.slot >= 0;
                pending = null;
                if (!wasShop) board.get().cancelTap(pointer);
                if (wasShop) {
                    stage.cancelTouchFocus();
                    captured.add(pointer);
                    return true;
                }
            }
        }
        return false;
    }

    @Override public boolean touchUp(int x, int y, int pointer, int button) {
        if (pending != null && pending.pointer == pointer) {
            tick();
            pending = null;
        }
        if (captured.remove(pointer)) {
            stage.touchUp(x, y, pointer, button);
            return true;
        }
        return false;
    }

    @Override public boolean touchCancelled(int x, int y, int pointer, int button) {
        if (pending != null && pending.pointer == pointer) pending = null;
        if (captured.remove(pointer)) {
            stage.touchCancelled(x, y, pointer, button);
            return true;
        }
        return false;
    }

    @Override public boolean scrolled(float x, float y) {
        if (!overlay.isOpen()) return false;
        stage.scrolled(x, y);
        return true;
    }

    @Override public boolean keyDown(int key) {
        boolean reverse = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        if (overlay.key(key, reverse)) return true;
        if (!enabled.getAsBoolean()) return false;
        Actor focused = stage.getKeyboardFocus();
        int slot = shop.focusedSlot(focused);
        if (key == Input.Keys.TAB) {
            if (reverse) {
                if (focused == traits) stage.setKeyboardFocus(roster);
                else if (focused == roster) focusShopOr(traits);
                else stage.setKeyboardFocus(traits);
            } else {
                if (focused == roster) stage.setKeyboardFocus(traits);
                else if (focused == traits) focusShopOr(roster);
                else stage.setKeyboardFocus(roster);
            }
            return true;
        }
        if (slot >= 0) {
            if (key == Input.Keys.LEFT || key == Input.Keys.RIGHT) {
                shop.focusSlot(slot + (key == Input.Keys.LEFT ? -1 : 1));
                return true;
            }
            if (key == Input.Keys.SPACE) {
                shop.buyFromKeyboard(slot);
                return true;
            }
            if (key == Input.Keys.ENTER) {
                overlay.showCard(session.get(), HoverCandidate.NONE, slot);
                return true;
            }
        }
        if ((key == Input.Keys.ENTER || key == Input.Keys.SPACE)
                && (focused == roster || focused == traits)) {
            ((ReferenceWidgets.Action) focused).activate();
            return true;
        }
        return false;
    }

    private void focusShopOr(Actor alternative) {
        if (!shop.isVisible()) stage.setKeyboardFocus(alternative);
        else shop.focusSlot(0);
    }
}
