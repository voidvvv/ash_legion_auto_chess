package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.voidvvv.kz_auto_chess_n.data.GameData;
import com.voidvvv.kz_auto_chess_n.data.SkillData;
import com.voidvvv.kz_auto_chess_n.data.SynergyData;
import com.voidvvv.kz_auto_chess_n.data.UnitData;
import com.voidvvv.kz_auto_chess_n.entities.BattleStats;
import com.voidvvv.kz_auto_chess_n.render.Assets;
import com.voidvvv.kz_auto_chess_n.render.PlaceholderKeys;
import com.voidvvv.kz_auto_chess_n.render.StarColors;

import java.util.List;

final class CharacterCard {
    static final int COMPACT_WIDTH = 208;
    static final int COMPACT_HEIGHT = 114;
    static final int RIBBON_HEIGHT = 28;
    static final int CROWN = 7;
    private static final String[] TRAIT_KEYS = {"syn_orc", "syn_beast", "syn_undead", "syn_giant",
            "syn_warrior", "syn_mage", "syn_assassin", "syn_ranger"};
    private static final String[] TRAIT_COLORS = {"6B403C", "395639", "493664", "345A72",
            "69503A", "364975", "683856", "2F5D59"};

    final UnitData unit;
    final int star;
    final boolean enemy;
    final float waveScale;
    private final BattleStats stats;
    private final SkillData skill;
    private final List<SynergyData> traits;
    private final String cost;
    private final String source;
    private final String compactSkill;
    private final GlyphLayout measure = new GlyphLayout();

    CharacterCard(UnitData unit, int star, boolean enemy, float waveScale, GameData data) {
        this.unit = unit;
        this.star = star;
        this.enemy = enemy;
        this.waveScale = waveScale;
        this.stats = CharacterSheet.baseline(unit, star);
        this.skill = data.getSkill(unit.getSkillId());
        this.traits = CharacterSheet.traits(unit, data);
        cost = unit.isBoss() ? "首领" : unit.getCost() + " 费";
        source = enemy ? "敌方 · 本轮 ×" + scaleText(waveScale) : "";
        compactSkill = CharacterSheet.compact(skill, star);
    }

    static String frameKey(UnitData unit) {
        return "ui_character_frame_" + (unit.isBoss() ? "boss" : "cost_" + unit.getCost());
    }

    private static String scaleText(float value) {
        String number = CharacterSheet.n(value);
        return number.contains(".") ? number : number + ".0";
    }

    String heading() {
        return unit.getName() + " · " + cost + " · " + star + " 星";
    }

    String source() { return source; }

    TextureRegion portrait(Assets assets) {
        TextureRegion face = assets.regionOrNull("portrait_" + unit.getId());
        return face == null ? assets.region(PlaceholderKeys.unitFrame(unit.getId(), PlaceholderKeys.ANIM_IDLE, 0)) : face;
    }

    void shell(Assets assets, Batch batch, float x, float y, float w, float h) {
        float stored = batch.getPackedColor();
        batch.setColor(ReferenceWidgets.PANEL);
        batch.draw(assets.region(PlaceholderKeys.WHITE), x + 2, y + 2, w - 4, h - 4);
        batch.setColor(Color.WHITE);
        assets.uiPatch(frameKey(unit)).draw(batch, x, y, w, h);
        batch.setColor(StarColors.of(star));
        TextureRegion badge = assets.region("ui_character_star");
        float start = x + (w - (star * 14 - 2)) / 2;
        for (int i = 0; i < star; i++) {
            batch.draw(badge, start + i * 14, y + h - 5, 12, 12);
        }
        batch.setPackedColor(stored);
    }

    void compact(Assets assets, Batch batch, float x, float y, boolean ribbon) {
        float width = COMPACT_WIDTH;
        float height = (ribbon ? RIBBON_HEIGHT : COMPACT_HEIGHT) - CROWN;
        shell(assets, batch, x, y, width, height);
        BitmapFont ui = assets.uiFont();
        String text = unit.getName() + " · " + cost + (enemy ? " · " + source : "");
        float titleX = x + 6;
        measure.setText(ui, text);
        if (!ribbon && measure.width <= width - 32) {
            batch.draw(portrait(assets), titleX, y + height - 23, 16, 16);
            titleX += 20;
        }
        ui.draw(batch, text, titleX, y + height - 6);
        if (ribbon) {
            if (!enemy) ui.draw(batch, "右键展开阅读", x + 132, y + 15);
            return;
        }
        for (int i = 0; i < CharacterSheet.STATS.length; i++) {
            float iconX = x + 6 + i % 4 * 50;
            float iconY = y + height - 38 - i / 4 * 13;
            batch.draw(assets.region("ui_character_stat_" + CharacterSheet.ICONS[i]), iconX, iconY, 12, 12);
            ui.draw(batch, CharacterSheet.stat(stats, i, false), iconX + 14, iconY + 10);
        }
        assets.bodyFont().draw(batch, skill.getName() + " · " + compactSkill, x + 6, y + 39,
                width - 12, Align.left, true);
        float tx = x + 6;
        for (SynergyData trait : traits) {
            drawCapsule(assets, batch, trait, tx, y + 5, 33, 14);
            tx += 37;
        }
        ui.draw(batch, "右键展开阅读", x + width - 68, y + 16);
    }

    Table description(Assets assets, boolean singleColumn, List<String> purchase) {
        Table body = new Table().top().pad(5, 7, 6, 7);
        ReferenceWidgets.paragraph(body, assets, "基础属性 · 当前星级", ReferenceWidgets.INK);
        if (enemy) {
            ReferenceWidgets.paragraph(body, assets,
                    source + "。开局属性乘波次倍率；暴击率与暴击伤害除外。阵容和战斗状态另计。",
                    ReferenceWidgets.SUBTLE);
        }
        Table numbers = new Table().left();
        for (int i = 0; i < CharacterSheet.STATS.length; i++) {
            if (i > 0 && (singleColumn || i % 2 == 0)) numbers.row();
            Table cell = new Table().left();
            cell.add(new Image(assets.region("ui_character_stat_" + CharacterSheet.ICONS[i])))
                    .size(16).padRight(4);
            cell.add(ReferenceWidgets.label(assets.uiFont(),
                    CharacterSheet.LABELS[i] + " " + CharacterSheet.stat(stats, i, true),
                    ReferenceWidgets.INK, 1f, false)).left().growX();
            numbers.add(cell).expandX().fillX().height(20).padRight(4);
        }
        body.add(numbers).growX().padBottom(7).row();
        for (String paragraph : CharacterSheet.full(unit, skill, star)) {
            ReferenceWidgets.paragraph(body, assets, paragraph, ReferenceWidgets.INK);
        }
        if (!traits.isEmpty()) {
            Table capsules = new Table().left();
            for (SynergyData trait : traits) {
                Actor pill = new Actor() {
                    @Override public void draw(Batch batch, float alpha) {
                        drawCapsule(assets, batch, trait, getX(), getY(), getWidth(), getHeight());
                    }
                };
                pill.setTouchable(Touchable.disabled);
                capsules.add(pill).size(38, 20).padRight(4);
            }
            body.add(capsules).growX().padTop(4).padBottom(5).row();
        }
        if (!purchase.isEmpty()) {
            ReferenceWidgets.paragraph(body, assets, "购买与上阵预演", ReferenceWidgets.INK);
            for (String line : purchase) ReferenceWidgets.paragraph(body, assets, line, ReferenceWidgets.SUBTLE);
        }
        return body;
    }

    private static void drawCapsule(Assets assets, Batch batch, SynergyData trait,
                                    float x, float y, float w, float h) {
        int index = 0;
        while (index < TRAIT_KEYS.length - 1 && !TRAIT_KEYS[index].equals(trait.getId())) index++;
        TextureRegion white = assets.region(PlaceholderKeys.WHITE);
        float saved = batch.getPackedColor();
        batch.setColor(Color.valueOf(TRAIT_COLORS[index]));
        batch.draw(white, x + 2, y, w - 4, h);
        batch.draw(white, x, y + 2, w, h - 4);
        batch.setColor(ReferenceWidgets.SUBTLE);
        int notch = 2 + index % 4;
        batch.draw(white, x + 3, y + 1, notch, 1);
        if (index >= 4) batch.draw(white, x + w - notch - 3, y + h - 2, notch, 1);
        batch.setPackedColor(saved);
        assets.uiFont().draw(batch, trait.getName(), x, y + h / 2 + 4, w, Align.center, false);
    }
}
