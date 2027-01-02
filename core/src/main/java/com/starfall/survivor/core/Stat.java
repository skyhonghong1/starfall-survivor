package com.starfall.survivor.core;

/** 可被强化、道具、英雄修改的属性。cap / floor 在任何加成后立即夹取。 */
public enum Stat {
    MAX_HP("生命上限", 20, Float.MAX_VALUE, false),
    DAMAGE("伤害", -Float.MAX_VALUE, Float.MAX_VALUE, true),
    ATTACK_SPEED("攻速", -0.5f, Float.MAX_VALUE, true),
    RANGE("射程", -0.5f, Float.MAX_VALUE, true),
    SPEED("移速", -0.5f, Float.MAX_VALUE, true),
    ARMOR("护甲", -Float.MAX_VALUE, Float.MAX_VALUE, false),
    DODGE("闪避", -Float.MAX_VALUE, 0.6f, true),
    CRIT("暴击", -Float.MAX_VALUE, 0.8f, true),
    REGEN("每秒回复", -Float.MAX_VALUE, Float.MAX_VALUE, false),
    LIFESTEAL("吸血", -Float.MAX_VALUE, 0.5f, true),
    LUCK("幸运", -Float.MAX_VALUE, 75f, false),
    PICKUP("拾取范围", -Float.MAX_VALUE, Float.MAX_VALUE, true),
    XP_GAIN("经验", -Float.MAX_VALUE, Float.MAX_VALUE, true),
    ECONOMY("经济", -Float.MAX_VALUE, Float.MAX_VALUE, true),
    HARVEST("收获", -Float.MAX_VALUE, Float.MAX_VALUE, false),
    EXTRA_PROJECTILES("额外弹丸", 0, Float.MAX_VALUE, false),
    PIERCE("穿透", 0, Float.MAX_VALUE, false),
    CHAIN("连锁", 0, Float.MAX_VALUE, false),
    ORBIT("环绕体", 0, Float.MAX_VALUE, false),
    SHIELD("每波护盾", 0, Float.MAX_VALUE, false),
    BOSS_DAMAGE("Boss 伤害", -Float.MAX_VALUE, Float.MAX_VALUE, true),
    EXECUTE("处决阈值", -Float.MAX_VALUE, 0.3f, true),
    INTEREST("利息", -Float.MAX_VALUE, Float.MAX_VALUE, true),
    DAMAGE_TAKEN("承受伤害", -Float.MAX_VALUE, Float.MAX_VALUE, true);

    public final String label;
    public final float floor, cap;
    public final boolean percent;

    Stat(String label, float floor, float cap, boolean percent) {
        this.label = label;
        this.floor = floor;
        this.cap = cap;
        this.percent = percent;
    }

    /** 上限属性：闪避 / 暴击 / 吸血 / 处决 / 幸运。 */
    public boolean hasCap() {
        return cap != Float.MAX_VALUE;
    }
}
