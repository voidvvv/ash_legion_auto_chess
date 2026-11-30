package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.math.Rectangle;
import com.voidvvv.kz_auto_chess_n.command.PlacementTarget;
import com.voidvvv.kz_auto_chess_n.entities.Unit;
import com.voidvvv.kz_auto_chess_n.command.RunContext;
import com.voidvvv.kz_auto_chess_n.data.GameData;
import com.voidvvv.kz_auto_chess_n.data.UnitData;
import com.voidvvv.kz_auto_chess_n.entities.GamePhase;
import com.voidvvv.kz_auto_chess_n.input.HoverCandidate;
import com.voidvvv.kz_auto_chess_n.render.Assets;
import com.voidvvv.kz_auto_chess_n.render.PlaceholderKeys;
import com.voidvvv.kz_auto_chess_n.render.board.BoardGeometry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/** Input-transparent character preview and separate deployment forecast. */
public final class HoverPreviewCard extends Actor {

    /** 卡内行高（正文楷体 8.5px；9px 行距保住既有容量锚点：27 行 ≤ 252） */
    static final float LINE_HEIGHT = 9f;
    private static final float PADDING_X = 4f;
    private static final float PADDING_TOP = 4f;
    private static final float PADDING_BOTTOM = 4f;
    /** 折行列宽（§5.3-5 口径 (W - 8) / 卡内字号宽 取整：(94-8)/9 = 9；(112-8)/9 = 11） */
    static final int BOARD_MAX_COLUMNS = 9;
    static final int SHOP_MAX_COLUMNS = 11;
    /** 敌方候选首行标记（feedback04 视觉区分：廉价文案行方案，红描边弃用——见交付报告） */
    private static final String ENEMY_MARKER_LINE = "（敌方）";

    private static final Color CARD_TINT = new Color(0.07f, 0.06f, 0.11f, 0.92f);

    private final Assets assets;
    private final Supplier<RunContext> context;
    private final HoverStateMachine boardHover = new HoverStateMachine();
    private final HoverStateMachine shopHover = new HoverStateMachine();
    private List<String> lines = Collections.emptyList();
    private CharacterCard card;
    private boolean ribbon;
    private float drawerOpening;
    private boolean largeNotice;
    private float drawX;
    private float drawY;
    private float drawW;
    private float drawH;
    /** 可见卡矩形缓存（零分配；品质改造 §1.5b 展开通知重叠闸数据源） */
    private final int[] cardRect = new int[4];

    public HoverPreviewCard(Assets assets, Supplier<RunContext> context) {
        this.assets = assets;
        this.context = context;
        setTouchable(Touchable.disabled);
    }

    /** 是否有可见卡（品质改造 §1.5b：展开通知与其重叠时暂停绘制通知） */
    public boolean hasVisibleCard() {
        return card != null || !lines.isEmpty();
    }

    /** 可见卡矩形（缓存数组零分配，{x, y, w, h} 取整像素；无可见卡时内容无意义） */
    public int[] visibleCardRect() {
        cardRect[0] = Math.round(drawX);
        cardRect[1] = Math.round(drawY);
        cardRect[2] = Math.round(drawW);
        cardRect[3] = Math.round(drawH);
        return cardRect;
    }

    /**
     * 每帧推进（BattleScreen.render 显式调用，delta 显式传入——不依赖 act）。
     *
     * @param boardCandidate 棋盘域悬停候选（§6.CP6 getHoverCandidate，抑制已在查询侧施加；
     *                       SHOPPING 玩家/虚影、BATTLE 敌我战斗单位，候选键即状态机驻留键）
     * @param shopSlot       商店悬停槽位（§6.CP7 getHoveredSlot；空槽/非 SHOPPING 在此归一为 -1）
     * @param suppressed     frozen（paused || 弹窗模态）——两源共用抑制位（§5.3-8）
     * @param delta          帧间隔秒（冻结时调用方传 0）
     */
    public void refresh(HoverCandidate boardCandidate, int shopSlot, boolean suppressed, float delta) {
        RunContext ctx = context.get();
        boolean shopping = ctx.getRunState().getPhase() == GamePhase.SHOPPING;
        int shop = shopping && shopSlot >= 0 && ctx.getShop().slotAt(shopSlot) != null ? shopSlot : -1;
        boardHover.update(boardCandidate.key(), suppressed, delta);
        shopHover.update(shop, suppressed, delta);
        recompute(ctx, boardCandidate);
    }

    public void fit(float drawerProgress, boolean noticeOpen) {
        drawerOpening = drawerProgress;
        largeNotice = noticeOpen;
    }

    public void reset() {
        boardHover.update(-1, true, 0);
        shopHover.update(-1, true, 0);
        card = null;
        lines = Collections.emptyList();
    }

    private void recompute(RunContext ctx, HoverCandidate candidate) {
        lines = Collections.emptyList();
        int slot = shopHover.visibleId();
        boolean board = boardHover.visibleId() >= 0;
        UnitData template = board ? candidate.template() : slot < 0 ? null : ctx.getShop().slotAt(slot);
        if (template == null) {
            card = null;
            return;
        }
        int star = board ? candidate.star() : 1;
        boolean enemy = board && candidate.isEnemy();
        float scale = enemy ? candidate.waveScale() : 1f;
        if (card == null || card.unit != template || card.star != star || card.enemy != enemy || card.waveScale != scale) {
            card = new CharacterCard(template, star, enemy, scale, ctx.getGameData());
        }
        Rectangle safe = ReferenceViewport.usable(getStage().getViewport());
        Rectangle primary = new Rectangle(20, 87, CharacterCard.COMPACT_WIDTH, CharacterCard.COMPACT_HEIGHT);
        Rectangle secondary = new Rectangle(20, 8, CharacterCard.COMPACT_WIDTH, CharacterCard.RIBBON_HEIGHT);
        boolean drawerOverlap = drawerOpening * DrawerGeometry.SLIDE_PX > 18;
        ribbon = drawerOverlap || largeNotice || !ReferenceViewport.fits(safe, primary);
        Rectangle chosen = ribbon ? secondary : primary;
        if (!ReferenceViewport.fits(safe, chosen)) {
            card = null;
            return;
        }
        place((int) chosen.x, (int) chosen.y, (int) chosen.width, (int) chosen.height);
    }

    /** 棋盘域卡行集（纯静态，headless 可测）：previewLines 折行 → 敌方加首行标记——全量不截断
     *  （容量由 UnitInfoTextSeedDataTest 锁定 ≤ 锚区高度） */
    static List<String> boardCardLines(UnitData template, boolean enemy, GameData data) {
        List<String> body = UnitInfoText.previewLines(template, data, BOARD_MAX_COLUMNS);
        if (!enemy) {
            return body;
        }
        List<String> marked = new ArrayList<String>(body.size() + 1);
        marked.add(ENEMY_MARKER_LINE);
        marked.addAll(body);
        return marked;
    }

    /** 商店卡行集（纯静态，headless 可测）：previewLines 折行——全量不截断（容量同上锁定） */
    static List<String> shopCardLines(UnitData template, GameData data) {
        return UnitInfoText.previewLines(template, data, SHOP_MAX_COLUMNS);
    }

    public void showDropPreview(int unitId, PlacementTarget target) {
        if (!(target instanceof PlacementTarget.Cell)) return;
        RunContext ctx = context.get();
        Unit unit = ctx.getPlayer().getUnitById(unitId);
        if (unit == null) return;
        card = null;
        lines = RosterPreviewText.drop(ctx, unit, (PlacementTarget.Cell) target);
        placeAdaptive(432, 93, 166, 91);
    }

    private void place(int x, int y, int w, int h) {
        this.drawX = x;
        this.drawY = y;
        this.drawW = w;
        this.drawH = h;
    }

    /** 自适应落位（2026-11-21 整改）：卡高 = 行数 × 行高 + 上下留白，封顶锚区高（容量断言保证不触顶） */
    private void placeAdaptive(int x, int y, int w, int zoneH) {
        place(x, y, w, (int) Math.min(zoneH, cardHeightFor(lines.size())));
    }

    /** 卡高纯函数（headless 可测）：顶留白 + 行数×行高 + 底留白 */
    static float cardHeightFor(int lineCount) {
        return PADDING_TOP + lineCount * LINE_HEIGHT + PADDING_BOTTOM;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (card != null) {
            card.compact(assets, batch, drawX, drawY, ribbon);
            return;
        }
        if (lines.isEmpty()) {
            return;
        }
        Color old = batch.getColor();
        batch.setColor(CARD_TINT.r, CARD_TINT.g, CARD_TINT.b, CARD_TINT.a * parentAlpha);
        batch.draw(assets.region(PlaceholderKeys.PANEL_9SLICE), drawX, drawY, drawW, drawH);
        batch.setColor(old);
        float y = drawY + drawH - PADDING_TOP;
        for (int i = 0; i < lines.size() && y > drawY; i++) {
            assets.bodyFont().draw(batch, lines.get(i), drawX + PADDING_X, y);
            y -= LINE_HEIGHT;
        }
    }
}
