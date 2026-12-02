package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.voidvvv.kz_auto_chess_n.command.RunContext;
import com.voidvvv.kz_auto_chess_n.config.GameBalance;
import com.voidvvv.kz_auto_chess_n.data.EffectData;
import com.voidvvv.kz_auto_chess_n.data.GameData;
import com.voidvvv.kz_auto_chess_n.data.StatKey;
import com.voidvvv.kz_auto_chess_n.data.StatusType;
import com.voidvvv.kz_auto_chess_n.data.SynergyData;
import com.voidvvv.kz_auto_chess_n.data.SynergySource;
import com.voidvvv.kz_auto_chess_n.data.UnitData;
import com.voidvvv.kz_auto_chess_n.entities.BattleState;
import com.voidvvv.kz_auto_chess_n.entities.BattleUnit;
import com.voidvvv.kz_auto_chess_n.entities.GamePhase;
import com.voidvvv.kz_auto_chess_n.entities.Side;
import com.voidvvv.kz_auto_chess_n.entities.Unit;
import com.voidvvv.kz_auto_chess_n.entities.WaveSpec;
import com.voidvvv.kz_auto_chess_n.render.Assets;
import com.voidvvv.kz_auto_chess_n.render.PlaceholderKeys;
import com.voidvvv.kz_auto_chess_n.systems.SynergySnapshot;
import com.voidvvv.kz_auto_chess_n.systems.SynergySystem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class TraitReference {
    private TraitReference() {}

    static Table current(Assets assets, RunContext ctx, boolean enemy) {
        Table body = new Table().top().pad(8);
        BattleState battle = ctx.getRunState().getPhase() == GamePhase.BATTLE ? ctx.getBattleState() : null;
        List<UnitData> deployed = new ArrayList<>();
        Side side = enemy ? Side.ENEMY : Side.PLAYER;
        int cap = enemy ? GameBalance.enemySynergyCountCap(ctx.getRunState().getRound()) : Integer.MAX_VALUE;
        SynergySnapshot snapshot;
        if (battle != null) {
            // The battle list retains cleaned units. Count the original roster, not the survivors.
            for (BattleUnit unit : battle.getUnits()) {
                if (unit.getSide() == side) deployed.add(unit.getTemplate());
            }
            snapshot = enemy ? battle.getEnemySynergies() : battle.getPlayerSynergies();
        } else {
            if (enemy) {
                for (WaveSpec spec : ctx.getRunState().getEnemyWave()) deployed.add(spec.getTemplate());
            } else {
                for (Unit unit : ctx.getPlayer().getDeployedUnits()) deployed.add(unit.getTemplate());
            }
            snapshot = new SynergySystem().resolve(deployed, ctx.getGameData(),
                    enemy ? Collections.emptyMap() : ctx.getRunState().getModifiers().getSynergyAmp(), cap);
        }
        int rows = 0;
        for (boolean activeFirst : new boolean[] {true, false}) {
            for (SynergyData synergy : ctx.getGameData().getSynergies().values()) {
                int count = 0;
                for (UnitData unit : deployed) if (CharacterSheet.matches(unit, synergy)) count++;
                SynergySnapshot.ActiveSynergy active = active(snapshot, synergy.getId());
                if (count == 0 || (active != null) != activeFirst) continue;
                rows++;
                int effective = Math.min(count, cap);
                String countLabel = " · " + count + " 人"
                        + (enemy ? " · 本轮有效 " + effective + "（封顶 " + cap + "）" : "");
                title(body, assets, synergy, countLabel);
                overview(body, assets, synergy, effective, active);
                tiers(body, assets, synergy, effective, active);
            }
        }
        if (rows == 0) ReferenceWidgets.paragraph(body, assets, "上阵棋子后查看羁绊。", ReferenceWidgets.SUBTLE);
        else ReferenceWidgets.paragraph(body, assets, "高亮表示档位已生效。命中、死亡等机制仍须满足各自条件。",
                ReferenceWidgets.SUBTLE);
        return body;
    }

    static Table codex(Assets assets, GameData data, SynergyData synergy) {
        Table body = new Table().top().pad(8);
        title(body, assets, synergy, synergy.getSource() == SynergySource.RACE ? " · 种族" : " · 职业");
        ReferenceWidgets.paragraph(body, assets, synergy.getDesc(), ReferenceWidgets.INK);
        tiers(body, assets, synergy, -1, null);
        ReferenceWidgets.paragraph(body, assets, "同名上阵棋子分别计数；同一羁绊只取最高达成档。", ReferenceWidgets.SUBTLE);
        ReferenceWidgets.paragraph(body, assets, "关联棋子", ReferenceWidgets.INK);
        for (UnitData unit : data.getUnits().values()) {
            if (!CharacterSheet.matches(unit, synergy)) continue;
            Table row = new Table().left();
            if (assets.regionOrNull("portrait_" + unit.getId()) != null) {
                row.add(new Image(assets.region("portrait_" + unit.getId()))).size(24).padRight(6);
            }
            row.add(ReferenceWidgets.label(assets.uiFont(), unit.getName() + " · "
                    + (unit.isBoss() ? "首领" : unit.getCost() + " 费"), ReferenceWidgets.INK, 1f, false));
            body.add(row).growX().height(28).row();
        }
        return body;
    }

    private static SynergySnapshot.ActiveSynergy active(SynergySnapshot snapshot, String id) {
        for (SynergySnapshot.ActiveSynergy entry : snapshot.getActives()) {
            if (entry.getSynergyId().equals(id)) return entry;
        }
        return null;
    }

    private static void title(Table table, Assets assets, SynergyData synergy, String suffix) {
        Table title = new Table().left();
        title.add(new Image(assets.region("icon_" + synergy.getId()))).size(21).padRight(5);
        title.add(ReferenceWidgets.label(assets.uiFont(), synergy.getName() + suffix,
                ReferenceWidgets.INK, 1.1f, true)).growX();
        table.add(title).growX().padBottom(4).row();
    }

    enum TierState { STANDARD, ACTIVE, REPLACED, MISSING }

    static TierState state(int effective, int threshold, int active) {
        if (effective < 0) return TierState.STANDARD;
        if (active == threshold) return TierState.ACTIVE;
        return effective >= threshold ? TierState.REPLACED : TierState.MISSING;
    }

    private static void overview(Table table, Assets assets, SynergyData synergy, int effective,
                                 SynergySnapshot.ActiveSynergy active) {
        Table row = new Table().left();
        for (SynergyData.Threshold tier : synergy.getThresholds()) {
            int need = tier.getCount();
            TierState state = state(effective, need, active == null ? 0 : active.getThresholdCount());
            Color ink = state == TierState.ACTIVE ? ReferenceWidgets.INK : ReferenceWidgets.SUBTLE;
            String name = state == TierState.ACTIVE ? "生效" : state == TierState.REPLACED ? "已替换" : "未达";
            row.add(mark(assets, state, ink)).size(10).padRight(2);
            row.add(ReferenceWidgets.label(assets.uiFont(), need + " " + name, ink, 1f, false)).padRight(8);
        }
        table.add(row).growX().padBottom(6).row();
    }

    private static void tiers(Table table, Assets assets, SynergyData synergy, int effective,
                              SynergySnapshot.ActiveSynergy active) {
        for (SynergyData.Threshold tier : synergy.getThresholds()) {
            int need = tier.getCount();
            TierState state = state(effective, need, active == null ? 0 : active.getThresholdCount());
            String suffix;
            switch (state) {
                case ACTIVE: suffix = " · 生效"; break;
                case REPLACED: suffix = " · 已替换"; break;
                case MISSING: suffix = " · 未达（差 " + (need - effective) + "）"; break;
                default: suffix = "";
            }
            boolean on = state == TierState.ACTIVE;
            Color ink = on || state == TierState.STANDARD ? ReferenceWidgets.INK : ReferenceWidgets.SUBTLE;
            Table block = new Table().top().pad(6);
            block.setBackground(ReferenceWidgets.tint(assets, on ? Color.valueOf("394D61") : ReferenceWidgets.SECTION));
            Table header = new Table().left();
            header.add(mark(assets, state, ink)).size(12).padRight(5);
            header.add(ReferenceWidgets.label(assets.uiFont(), "需 " + need + " 人" + suffix, ink, 1f, false)).left();
            block.add(header).growX().padBottom(4).row();
            List<EffectData> effects = on && !active.getEffects().isEmpty() ? active.getEffects() : tier.getEffects();
            for (EffectData effect : effects) ReferenceWidgets.paragraph(block, assets, effectText(effect), ink);
            table.add(block).growX().padBottom(6).row();
        }
    }

    private static Actor mark(Assets assets, TierState state, Color color) {
        return new Actor() {
            @Override public void draw(Batch batch, float alpha) {
                float old = batch.getPackedColor();
                batch.setColor(color);
                for (int y = 0; y < 9; y++) {
                    int half = state == TierState.MISSING ? 4 : 4 - Math.abs(4 - y);
                    for (int x = -half; x <= half; x++) {
                        int distanceSquared = x * x + (4 - y) * (4 - y);
                        boolean draw = state == TierState.MISSING ? distanceSquared >= 8 && distanceSquared <= 16
                                : state == TierState.ACTIVE || Math.abs(x) == half
                                || state == TierState.REPLACED && (x + y) % 3 == 0;
                        if (draw) batch.draw(assets.region(PlaceholderKeys.WHITE), getX() + x + 5, getY() + y + 1, 1, 1);
                    }
                }
                batch.setPackedColor(old);
            }
        };
    }

    private static String effectText(EffectData effect) {
        String value = CharacterSheet.n(effect.getValue());
        String second = effect.getValue2() == null ? "" : CharacterSheet.n(effect.getValue2());
        String duration = effect.getDuration() == null ? "" : CharacterSheet.n(effect.getDuration());
        if (effect.isStatChannel()) {
            String line = "全队" + UnitInfoText.effectText(effect);
            if (effect.getStat() == StatKey.LIFESTEAL) return line + "，按普攻穿盾后的生命伤害回复。";
            if (effect.getStat() == StatKey.RANGE) return line + " 格。";
            if (effect.getStat() == StatKey.MOVE_SPEED) return line + " 格/秒。";
            return line + "。";
        }
        if (!effect.isMechanicChannel()) return "开战时全队获得各自最大生命 " + CharacterSheet.n(effect.getValue() * 100) + "% 的护盾。";
        String who = effect.getTrait() == null ? "" : effect.getTrait();
        switch (effect.getMechanic()) {
            case BASIC_ATTACK_STATUS:
                return who + "普攻造成生命伤害时，使目标" + (effect.getStatus() == StatusType.BURN
                        ? "灼烧 " + duration + " 秒，每秒受到本次攻击力 " + value + "% 的真伤。"
                        : "移速降低 " + value + "%，持续 " + duration + " 秒。");
            case SCAR: return who + "每承受 " + value + " 次造成生命伤害的普攻获 1 层旧疤，最多 " + second
                    + " 层；每层攻击 +" + CharacterSheet.n(GameBalance.SCAR_ATK_PCT_PER_STACK)
                    + "%、护甲 +" + CharacterSheet.n(GameBalance.SCAR_ARMOR_ADD_PER_STACK) + "。";
            case DEATH_TAX: return "友方真正阵亡时，距尸体最近的可行动" + who + "获得攻击 +" + value
                    + "、生命上限 +" + second + "，立即回复 " + second + " 点生命；同距取先生成者。";
            case DOUBLE_DEATHRATTLE: return who + "亡语结算两次。同类状态取较强者；空弦射手第二箭锁定生命比例最低的合格敌人。";
            case DEATH_AUDIT: return "友方真正阵亡且仍有点算持有者时，放逐当前生命低于 " + value
                    + "%、生命比例最低的一名敌人。首领也可被放逐。";
            case ENEMY_DEATH_SURGE: return "敌人真正阵亡时，所有可行动" + who + "攻速 +" + value + "%，持续 " + duration + " 秒。";
            case REFLECT: return who + "受到直伤后，将穿盾扣血量的 " + value + "% 作为真伤反给合格来源。";
            case DAMAGE_REDUCTION: return who + "受到的直伤降低 " + value + "%。";
            case KNOCKBACK_IMMUNE: return who + "免疫击退。";
            case WARCRY_TAUNT: return "战斗时钟 " + value + " 秒时，最前的可行动" + who + "嘲讽周围 "
                    + GameBalance.WARCRY_TAUNT_RADIUS + " 格敌人 " + second + " 秒；同排取左，不计开战转场。";
            case SHIELD_WALL: return who + "可拦向身后友方发射的远程普攻弹。距目标最近者优先，伤害不转移。";
            case SPELL_PEN: return who + "技能直伤无视 " + value + "% 护甲。";
            case OPENING_ENERGY: return who + "开战获得 " + value + " 基础能量，按回能速率加权。";
            case AFTER_CAST_ENERGY: return who + "施法后获得 " + value + " 基础能量，按回能速率加权。";
            case EXECUTE: return who + "对当前生命低于 " + second + "% 的目标造成的直伤提高 " + value + "%。";
            case KILL_ENERGY_REFUND: return who + "获得真死归因后回满至 " + GameBalance.ENERGY_MAX + " 能量，下次可行动时尝试施法。";
            case CRIT_RHYTHM: return who + "每第 " + value + " 次普攻出手必暴，该次暴击伤害额外 +" + second + " 个百分点。";
            default: return UnitInfoText.effectText(effect);
        }
    }
}
