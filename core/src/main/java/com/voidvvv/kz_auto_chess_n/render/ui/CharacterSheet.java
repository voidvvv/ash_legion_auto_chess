package com.voidvvv.kz_auto_chess_n.render.ui;

import com.voidvvv.kz_auto_chess_n.config.GameBalance;
import com.voidvvv.kz_auto_chess_n.data.*;
import com.voidvvv.kz_auto_chess_n.entities.BattleStats;
import com.voidvvv.kz_auto_chess_n.systems.StatPipeline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A read-only, star-scaled character sheet. Equipment and current health belong to other views. */
final class CharacterSheet {
    private CharacterSheet() {}

    static final StatKey[] STATS = {StatKey.HP, StatKey.ATTACK, StatKey.ARMOR,
            StatKey.ATTACK_SPEED, StatKey.RANGE, StatKey.MOVE_SPEED, StatKey.LIFESTEAL,
            StatKey.ENERGY_GAIN_RATE, StatKey.SKILL_POWER, StatKey.CRIT_CHANCE, StatKey.CRIT_DAMAGE};
    static final String[] LABELS = {"生命上限", "攻击", "护甲", "攻速", "射程", "移速",
            "吸血", "回能速率", "技能强度", "暴击率", "暴击伤害"};
    static final String[] ICONS = {"hp", "attack", "armor", "attack_speed", "range", "move_speed",
            "lifesteal", "energy_gain_rate", "skill_power", "crit_chance", "crit_damage"};
    private static final String[] UNITS = {" 点", " 点", " 点", "", " 格", " 格/秒"};

    static BattleStats baseline(UnitData unit, int star) {
        return StatPipeline.deriveBaseline(unit, star, 1f, Collections.emptyList());
    }

    static List<SynergyData> traits(UnitData unit, GameData data) {
        List<SynergyData> matches = new ArrayList<>();
        for (SynergyData synergy : data.getSynergies().values()) {
            if (matches(unit, synergy)) matches.add(synergy);
        }
        return matches;
    }

    static boolean matches(UnitData unit, SynergyData synergy) {
        return synergy.getKey().equals(synergy.getSource() == SynergySource.RACE
                ? unit.getRace() : unit.getUnitClass());
    }

    static String stat(BattleStats stats, int index, boolean full) {
        return n(stats.get(STATS[index])) + (index >= UNITS.length ? "%" : full ? UNITS[index] : "");
    }

    static String n(float value) { return UnitInfoText.numberText(value); }

    static String compact(SkillData skill, int star) {
        List<String> pieces = new ArrayList<>();
        for (SkillEffect effect : skill.getEffects()) {
            pieces.add(effect(skill, effect, star, false, false));
        }
        return String.join(" · ", pieces);
    }

    static List<String> full(UnitData unit, SkillData skill, int star) {
        List<String> lines = new ArrayList<>();
        lines.add(skill.getName());
        if (skill.getCondition() == null) {
            lines.add("满 " + GameBalance.ENERGY_MAX + " 能量自动尝试施放，无独立冷却。");
        } else {
            lines.add("满 " + GameBalance.ENERGY_MAX + " 能量且目标符合条件时施放；未满足则保留能量。");
        }
        if (skill.getDelivery() == Delivery.HOMING) {
            lines.add("以 " + n(GameBalance.PROJECTILE_SPEED)
                    + " 格/秒追踪目标，目标清扫或倒地时弹道消失。以命中时的位置结算范围。");
        }
        lines.add("范围 · " + target(skill.getShape()));
        for (SkillEffect effect : skill.getEffects()) {
            lines.add(effect(skill, effect, star, true, !unit.isBoss()));
        }
        if (unit.getSpecialPriority() != null) {
            switch (unit.getSpecialPriority()) {
                case LOWEST_HP: lines.add("优先锁定生命比例最低的敌人。"); break;
                case HIGHEST_ATK: lines.add("优先锁定有效攻击最高的敌人。"); break;
                case BACKLINE: lines.add("优先锁定离棋盘中线最远的敌人。"); break;
                default: break;
            }
        }
        personal(unit, lines);
        lines.add("直伤以施放时有效攻击乘对应星级系数，再乘（1＋技能强度/100），随后结算护甲、减免和护盾；技能直伤不暴击。治疗、护盾使用各受益者的有效生命上限，受同样的技能强度倍率加成。");
        lines.add("直伤命中时来源回 " + GameBalance.ENERGY_PER_HIT + "、目标回 "
                + GameBalance.ENERGY_PER_HIT_TAKEN + " 基础能量，按各自回能速率加权。受控期间不回能、不施放。");
        lines.add("同类状态取较高强度与较长剩余时间；护盾取较大值。羁绊变化见图鉴或当前羁绊。");
        return lines;
    }

    private static String target(SkillShape shape) {
        switch (shape) {
            case SINGLE_TARGET: return "当前目标（1 名敌人）";
            case SELF: return "自身";
            case LOWEST_ALLY: return "生命比例最低的友军（1 名）";
            case ALL_ALLIES: return "全体友军（含自身）";
            case ALL_ENEMIES: return "全体敌人";
            case AOE_1: return "当前目标及周围 1 格（曼哈顿距离，最多 5 格）";
            case AOE_2: return "当前目标及周围 2 格（曼哈顿距离，最多 13 格）";
            default: throw new IllegalArgumentException(shape.name());
        }
    }

    private static String ratio(float ratio, int star, boolean allStars) {
        String actual = n(ratio * GameBalance.skillStarScale(star) * 100) + "%";
        if (!allStars) return actual;
        List<String> values = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            values.add(n(ratio * GameBalance.skillStarScale(i) * 100) + "%");
        }
        return actual + "（一至三星 " + String.join("/", values) + "）";
    }

    private static String effect(SkillData skill, SkillEffect effect, int star, boolean full, boolean allStars) {
        float value = effect.getValue() == null ? 0 : effect.getValue();
        switch (effect.getEffect()) {
            case DAMAGE: return ratio(value, star, allStars) + " 攻击力直伤";
            case HEAL: return "回复 " + ratio(value, star, allStars) + " 最大生命" + (full ? "，超额作废。" : "");
            case SHIELD: return ratio(value, star, allStars) + " 最大生命护盾" + (full ? "，直到耗尽或战斗结束。" : "");
            case GAIN_ENERGY: return "基础回能 " + n(value) + (full ? "，乘受益者回能速率；满能量可就地尝试施放。" : "");
            case KNOCKBACK: return "击退 " + n(value) + " 格" + (full ? "，沿远离施放者的主轴，斜距相同优先横向；占位、边界或免疫会阻挡。" : "");
            case BANISH: return "目标生命低于 " + n(100 * skill.getCondition().getValue()) + "% 时放逐"
                    + (full ? "。首领也可被放逐，跳过阵亡与首次倒地结算。" : "");
            case APPLY_STATUS: return status(effect.getStatus(), value, effect.getDuration(), full);
            default: throw new IllegalArgumentException(effect.getEffect().name());
        }
    }

    private static String status(StatusType type, float value, float seconds, boolean full) {
        String duration = " · " + n(seconds) + " 秒";
        switch (type) {
            case ATK_UP: return "攻击 +" + n(value) + "%" + duration;
            case ATK_DOWN: return "攻击 -" + n(value) + "%" + duration;
            case ASPD_UP: return "攻速 +" + n(value) + "%" + duration;
            case SLOW: return "移速 -" + n(value) + "%" + duration;
            case STUN: return "眩晕" + duration;
            case REGEN: return "每秒回复 " + n(value * 100) + "% 最大生命" + duration;
            case BURN:
            case POISON:
            case BLEED:
                String name = type == StatusType.BURN ? "灼烧" : type == StatusType.POISON ? "中毒" : "流血";
                return name + duration + (full ? "，每 " + n(GameBalance.DOT_TICK_INTERVAL)
                        + " 秒造成施放时攻击力 " + n(value * 100) + "% 的真伤，先扣护盾。"
                        : "，每秒 " + n(value * 100) + "% 攻击真伤");
            default: throw new IllegalArgumentException(type.name());
        }
    }

    private static void personal(UnitData unit, List<String> lines) {
        DeathrattleSpec death = unit.getDeathrattle();
        if (death != null) {
            lines.add("个人能力 · 亡语");
            String damage = n(death.getRatio() * 100) + "% 阵亡时攻击力的真伤，先扣护盾。";
            switch (death.getKind()) {
                case AREA_TRUE_DAMAGE:
                    lines.add("真正阵亡时，对尸体周围 " + death.getRadius() + " 格内敌人造成 " + damage);
                    if (death.getStatusType() != null) {
                        lines.add(status(death.getStatusType(), death.getStatusPower(), death.getStatusDuration(), true));
                    }
                    break;
                case KILLER_TRUE_DAMAGE:
                    lines.add("真正阵亡时，向仍可行动的敌方击杀者造成 " + damage
                            + "若击杀者失效，改打尸体格最近的一名可行动敌人，同距取先生成者。");
                    break;
                case ALLY_REGEN:
                    lines.add("真正阵亡时，使全体可行动友军每秒回复其最大生命的 "
                            + n(death.getRegenRatio() * 100) + "%，持续 " + n(death.getDuration()) + " 秒。");
                    break;
                case DEATH_VOLLEY:
                    lines.add("真正阵亡时，向当前有效攻击最高的一名敌人射出追踪箭，造成 " + damage
                            + "箭速 " + n(GameBalance.PROJECTILE_SPEED) + " 格/秒；目标失效时改锁生命比例最低敌人，同值取先生成者。");
                    break;
                default: throw new IllegalArgumentException(death.getKind().name());
            }
        }
        UndyingSpec undying = unit.getUndying();
        if (undying != null) {
            lines.add("个人能力 · 不死");
            lines.add("每场一次。首次生命耗尽时倒地，占格且冻结状态。"
                    + n(undying.getReviveDelaySeconds()) + " 秒后以最大生命的 "
                    + n(100 * undying.getReviveHpRatio()) + "% 复起，能量回满到 "
                    + GameBalance.ENERGY_MAX + "。首次倒地不触发阵亡。");
        }
    }
}
