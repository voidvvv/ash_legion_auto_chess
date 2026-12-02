package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.voidvvv.kz_auto_chess_n.systems.ShopSystem;
import com.voidvvv.kz_auto_chess_n.command.ToggleShopLockCommand;
import com.voidvvv.kz_auto_chess_n.command.BuyExpCommand;
import com.voidvvv.kz_auto_chess_n.command.BuyUnitCommand;
import com.voidvvv.kz_auto_chess_n.command.CommandManager;
import com.voidvvv.kz_auto_chess_n.command.RefreshShopCommand;
import com.voidvvv.kz_auto_chess_n.command.RunContext;
import com.voidvvv.kz_auto_chess_n.config.GameBalance;
import com.voidvvv.kz_auto_chess_n.data.UnitData;
import com.voidvvv.kz_auto_chess_n.render.Assets;
import com.voidvvv.kz_auto_chess_n.render.PlaceholderKeys;
import com.voidvvv.kz_auto_chess_n.render.StarColors;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * ⑧ 商店栏（render §九；仅 SHOPPING）：5 卡 + 刷新（2 金起，Lv.5 折扣动态价签——Phase 6）+ 买经验（4 金）。
 * 点击卡片入队 BuyUnit(slot)——查价不信任载荷（input §6.3）；灰置 = 表现层预校验
 * （金币不足/席满不立即合成/空槽/Lv.7 封顶），最终防线在 ShopSystem handler。
 *
 * <p>按钮沿商店右侧单行排列，按钮与说明均位于羁绊面板下方。
 */
public final class ShopBar extends Group {

    private static final float CARD_W = 84f;
    private static final float CARD_H = 56f;
    private static final float CARD_GAP = 8f;
    private static final float CARD_X0 = 12f;
    private static final float ACTION_Y = 3f;
    private static final float ACTION_H = 42f;

    private final CommandManager commandManager;
    private final Assets assets;
    private final Supplier<RunContext> context;
    private final boolean[] affordable = new boolean[GameBalance.SHOP_SLOTS];
    /** 悬停中的商店槽位（Phase 5.1 R1：ShopCard enter/exit 维护；-1 = 无；原始暴露，归一见 HoverPreviewCard） */
    private int hoveredSlot = -1;
    /** 刷新钮持有引用（Phase 6：价签每帧按局外折扣刷新——裁决 D4） */
    private final ActionButton refreshButton;
    private final ActionButton lockButton;

    public ShopBar(CommandManager commandManager, Assets assets, Supplier<RunContext> context) {
        this.commandManager = commandManager;
        this.assets = assets;
        this.context = context;
        for (int i = 0; i < GameBalance.SHOP_SLOTS; i++) {
            addActor(new ShopCard(i));
        }
        this.refreshButton = new ActionButton("刷新 2金") {
            @Override
            protected void onClicked() {
                commandManager.addCommand(RefreshShopCommand.INSTANCE);
            }
        };
        refreshButton.setBounds(472f, ACTION_Y, 51f, ACTION_H);
        addActor(refreshButton);
        Actor exp = new ActionButton("经验 4金") {
            @Override
            protected void onClicked() {
                commandManager.addCommand(BuyExpCommand.INSTANCE);
            }
        };
        exp.setBounds(526f, ACTION_Y, 51f, ACTION_H);
        addActor(exp);
        lockButton = new ActionButton("锁店") {
            @Override protected void onClicked() {
                commandManager.addCommand(ToggleShopLockCommand.INSTANCE);
            }
        };
        lockButton.setCaption("下轮不刷新");
        lockButton.setBounds(580f, ACTION_Y, 56f, ACTION_H);
        addActor(lockButton);
    }

    /** 悬停中的商店槽位（R1）；无悬停 = -1（空槽/非 SHOPPING 的归一在 HoverPreviewCard.refresh） */
    public int slotAtScreen(int screenX, int screenY) {
        if (!isVisible() || getStage() == null) return -1;
        com.badlogic.gdx.math.Vector2 p = getStage().screenToStageCoordinates(
                new com.badlogic.gdx.math.Vector2(screenX, screenY));
        getStage().getRoot().stageToLocalCoordinates(p);
        com.badlogic.gdx.math.Vector2 local = parentToLocalCoordinates(p);
        Actor target = hit(local.x, local.y, true);
        return target instanceof ShopCard ? ((ShopCard) target).slot : -1;
    }

    public int focusedSlot(Actor actor) {
        return actor instanceof ShopCard ? ((ShopCard) actor).slot : -1;
    }

    public void focusSlot(int slot) {
        int index = Math.max(0, Math.min(GameBalance.SHOP_SLOTS - 1, slot));
        getStage().setKeyboardFocus(getChildren().get(index));
    }

    public void buyFromKeyboard(int slot) {
        if (canBuy(context.get(), slot)) commandManager.addCommand(new BuyUnitCommand(slot));
    }

    public int getHoveredSlot() {
        return hoveredSlot;
    }

    /** 每帧刷新预校验态（只读；SHOPPING 期 Screen 调用）+ 刷新钮价签（Lv.5 折扣——裁决 D4） */
    public void refresh(RunContext ctx) {
        for (int i = 0; i < affordable.length; i++) {
            affordable[i] = canBuy(ctx, i);
        }
        lockButton.setVisible(ctx.getShop().canToggleLock(ctx));
        boolean locked = ctx.getShop().isLocked();
        lockButton.setText(locked ? "取消锁店" : "锁店");
        refreshButton.setText(refreshPriceText(ctx.getRunState().getModifiers()));
        refreshButton.setCaption(locked ? "同时解锁" : "");
    }

    /** 刷新钮价签文案（纯函数，JUnit 可测；口径同 ShopSystem.refreshCost——Lv.5 折扣实付下限 1 金） */
    static String refreshPriceText(com.voidvvv.kz_auto_chess_n.entities.RunModifiers modifiers) {
        int cost = Math.max(1, GameBalance.SHOP_REFRESH_COST - modifiers.getRefreshCostDiscount());
        return "刷新 " + cost + "金";
    }

    /**
     * 预校验（input §4.3 只读）：空槽/金币不足/席满不立即合成 → 灰置；
     * 席满例外 = 名单已有同名一星 ×2（购买即 3 合 1，不占席）。不改状态不产生命令。
     */
    static boolean canBuy(RunContext ctx, int slot) {
        UnitData template = ctx.getShop().slotAt(slot);
        return template != null
                && ctx.getPlayer().canAfford(template.getCost())
                && (ctx.getPlayer().getBench().size() < GameBalance.BENCH_SIZE
                    || countSameTemplateStar1(ctx, template.getId()) >= 2);
    }

    private static int countSameTemplateStar1(RunContext ctx, String templateId) {
        return ShopSystem.countSameTemplateStar(ctx.getPlayer(), templateId, 1);
    }

    /** 商店卡（占位帧 + 费价 + 灰置态） */
    private final class ShopCard extends Actor {
        private final int slot;

        ShopCard(int slot) {
            this.slot = slot;
            setSize(CARD_W, CARD_H);
            setPosition(CARD_X0 + slot * (CARD_W + CARD_GAP), 4f);
            addListener(new ClickListener(com.badlogic.gdx.Input.Buttons.LEFT) {
                private long pressedAt;
                @Override
                public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                    pressedAt = com.badlogic.gdx.utils.TimeUtils.nanoTime();
                    hoveredSlot = slot;
                    return super.touchDown(event, x, y, pointer, button);
                }
                @Override
                public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                    super.touchUp(event, x, y, pointer, button);
                    if (hoveredSlot == slot && heldForPreview()) hoveredSlot = -1;
                }
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    if (!heldForPreview()) commandManager.addCommand(new BuyUnitCommand(slot));
                }
                private boolean heldForPreview() {
                    return com.badlogic.gdx.utils.TimeUtils.timeSinceNanos(pressedAt)
                            >= 450_000_000L;
                }
            });
            addListener(new InputListener() { // R1 悬停槽位轨迹（Scene2D enter/exit）
                @Override
                public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                    hoveredSlot = slot;
                }

                @Override
                public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                    if (hoveredSlot == slot) {
                        hoveredSlot = -1;
                    }
                }
            });
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            RunContext ctx = context.get();
            UnitData template = ctx.getShop().slotAt(slot);
            if (template == null) {
                return; // 已购空槽：不绘制（点击预校验在 handler 拒绝）
            }
            boolean can = affordable[slot];
            Color old = batch.getColor();
            batch.setColor(can ? 0.3f : 0.18f, can ? 0.32f : 0.18f, can ? 0.38f : 0.2f, parentAlpha);
            batch.draw(assets.region(PlaceholderKeys.PANEL_9SLICE), getX(), getY(), getWidth(), getHeight());
            // 原创头像优先（32×32；缺素材回退单位帧 + 1★ 骨白 tint 旧口径）
            TextureRegion face = assets.regionOrNull("portrait_" + template.getId());
            if (face != null) {
                batch.setColor(1f, 1f, 1f, parentAlpha);
                batch.draw(face, getX() + 4f, getY() + 18f, 32f, 32f);
            } else {
                Color star = StarColors.of(1); // 商店预览恒 1★（骨白，CP11）
                batch.setColor(star.r, star.g, star.b, parentAlpha);
                batch.draw(assets.region(PlaceholderKeys.unitFrame(template.getId(), PlaceholderKeys.ANIM_IDLE, 0)),
                        getX() + 4f, getY() + 18f, 32f, 32f);
            }
            if (getStage() != null && getStage().getKeyboardFocus() == this) {
                batch.setColor(Color.GOLD);
                batch.draw(assets.region(PlaceholderKeys.WHITE), getX() + 4, getY() + 2, getWidth() - 8, 2);
            }
            batch.setColor(old);
            int copies = countSameTemplateStar1(ctx, template.getId());
            assets.bodyFont().draw(batch, template.getCost() + "金 " + copies + "/3", getX() + 39f, getY() + 51f);
            assets.bodyFont().draw(batch, template.getRace(), getX() + 41f, getY() + 39f);
            assets.bodyFont().draw(batch, template.getUnitClass(), getX() + 41f, getY() + 27f);
            assets.uiFont().draw(batch, template.getName(), getX() + 6f, getY() + 13f);
        }
    }

    /** 矩形动作按钮（刷新/买经验共用壳；原创四态按钮壳） */
    private abstract class ActionButton extends Actor {
        private String text;
        private String caption = "";
        private final ClickListener listener;

        ActionButton(String text) {
            this.text = text;
            setSize(80f, 36f);
            this.listener = new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    onClicked();
                }
            };
            addListener(listener);
        }

        protected abstract void onClicked();

        /** 价签更新（刷新钮动态价——Phase 6） */
        void setText(String text) {
            this.text = Objects.requireNonNull(text, "text 不能为 null");
        }

        void setCaption(String caption) {
            this.caption = caption;
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            com.voidvvv.kz_auto_chess_n.render.ButtonArt.drawShell(batch, assets, listener,
                    getX(), getY(), getWidth(), getHeight(), parentAlpha, false);
            float labelY = getY() + getHeight() / 2f + (caption.isEmpty() ? 5f : 11f);
            assets.uiFont().draw(batch, text, getX(), labelY, getWidth(), com.badlogic.gdx.utils.Align.center, false);
            if (!caption.isEmpty()) {
                assets.bodyFont().draw(batch, caption, getX(), labelY - 15f, getWidth(),
                        com.badlogic.gdx.utils.Align.center, false);
            }
        }
    }
}
