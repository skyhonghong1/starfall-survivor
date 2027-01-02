package com.starfall.survivor.core;

import java.util.ArrayList;
import java.util.List;

/** 属性面板 23 行：生存 6 / 输出 11 / 收益 6。 */
public final class StatPanel {
    private StatPanel() {}

    public enum Grade { ZERO, POSITIVE, NEGATIVE, CAPPED }

    public static final String[] GROUPS = {"生存", "输出", "收益"};

    public static final class Row {
        public final int group;
        public final String label, value;
        public final Grade grade;

        Row(int group, String label, String value, Grade grade) {
            this.group = group;
            this.label = label;
            this.value = value;
            this.grade = grade;
        }
    }

    private static Grade sign(float v) {
        return v > 1e-5f ? Grade.POSITIVE : v < -1e-5f ? Grade.NEGATIVE : Grade.ZERO;
    }

    public static List<Row> rows(Player p) {
        List<Row> r = new ArrayList<>();
        String hp = Fmt.number(p.maxHp());
        if (p.get(Stat.REGEN) > 0) hp += " +" + Fmt.number(p.get(Stat.REGEN)) + "/秒";
        r.add(new Row(0, "最大生命", hp, Grade.POSITIVE));
        r.add(new Row(0, "护盾", Integer.toString(p.shieldMax()), sign(p.shieldMax())));
        plain(r, p, 0, "护甲", Stat.ARMOR);
        percent(r, p, 0, "闪避", Stat.DODGE);
        percent(r, p, 0, "生命偷取", Stat.LIFESTEAL);
        r.add(new Row(0, "移动速度", Integer.toString(Math.round(p.moveSpeed())), sign(p.get(Stat.SPEED))));
        signed(r, p, 1, "伤害", Stat.DAMAGE);
        signed(r, p, 1, "攻击速度", Stat.ATTACK_SPEED);
        percent(r, p, 1, "暴击率", Stat.CRIT);
        signed(r, p, 1, "攻击范围", Stat.RANGE);
        plain(r, p, 1, "额外弹丸", Stat.EXTRA_PROJECTILES);
        plain(r, p, 1, "穿透", Stat.PIERCE);
        plain(r, p, 1, "连锁", Stat.CHAIN);
        plain(r, p, 1, "环绕体", Stat.ORBIT);
        percent(r, p, 1, "处决阈值", Stat.EXECUTE);
        signed(r, p, 1, "首领伤害", Stat.BOSS_DAMAGE);
        // 承受伤害越高越不利，等级与符号相反
        float taken = p.get(Stat.DAMAGE_TAKEN);
        r.add(new Row(1, "承受伤害", signedPercent(taken), sign(-taken)));
        float luck = p.get(Stat.LUCK);
        r.add(cappedOr(2, "幸运", Fmt.number(luck) + "%", p, Stat.LUCK));
        plain(r, p, 2, "收获", Stat.HARVEST);
        signed(r, p, 2, "利息", Stat.INTEREST);
        signed(r, p, 2, "星屑收益", Stat.ECONOMY);
        signed(r, p, 2, "经验加成", Stat.XP_GAIN);
        signed(r, p, 2, "拾取范围", Stat.PICKUP);
        return r;
    }

    private static Row cappedOr(int group, String label, String value, Player p, Stat s) {
        if (p.capped(s)) return new Row(group, label, value + "（已达上限）", Grade.CAPPED);
        return new Row(group, label, value, sign(p.get(s)));
    }

    private static String signedPercent(float v) {
        return (v > 1e-5f ? "+" : "") + Fmt.number(v * 100) + "%";
    }

    private static void plain(List<Row> r, Player p, int g, String label, Stat s) {
        r.add(new Row(g, label, Fmt.number(p.get(s)), sign(p.get(s))));
    }

    private static void percent(List<Row> r, Player p, int g, String label, Stat s) {
        r.add(cappedOr(g, label, Fmt.number(p.get(s) * 100) + "%", p, s));
    }

    private static void signed(List<Row> r, Player p, int g, String label, Stat s) {
        r.add(new Row(g, label, signedPercent(p.get(s)), sign(p.get(s))));
    }
}
