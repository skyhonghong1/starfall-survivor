package com.starfall.survivor.core;

/** 全部数值表（GAME_SPEC 第五、六、八、九、十、十一、十二节）。 */
public final class Data {
    private Data() {}

    public enum WeaponType { SHOT, TESLA, MELEE, ORBIT }

    public static final class Hero {
        public final String id, name;
        public final int weapon;
        public final int tint;
        public final Mod[] mods;

        Hero(String id, String name, int weapon, int tint, Mod... mods) {
            this.id = id;
            this.name = name;
            this.weapon = weapon;
            this.tint = tint;
            this.mods = mods;
        }
    }

    public static final class Difficulty {
        public final String name;
        public final float hp, damage, spawn, reward;

        Difficulty(String name, float hp, float damage, float spawn, float reward) {
            this.name = name;
            this.hp = hp;
            this.damage = damage;
            this.spawn = spawn;
            this.reward = reward;
        }
    }

    public static final class Weapon {
        public final String id, name;
        public final WeaponType type;
        public final float damage, cooldown, range;
        public final int price;
        public float speed, spread, arc, knock, aoe, burn, bulletRadius = 4;
        public int pellets = 1, pierce, chain, orbit;
        public boolean homing;

        Weapon(String id, String name, WeaponType type, float damage, float cooldown, float range, int price) {
            this.id = id;
            this.name = name;
            this.type = type;
            this.damage = damage;
            this.cooldown = cooldown;
            this.range = range;
            this.price = price;
        }

        Weapon shot(float speed, float spread, int pellets, int pierce) {
            this.speed = speed;
            this.spread = spread;
            this.pellets = pellets;
            this.pierce = pierce;
            return this;
        }
    }

    public static final class Item {
        public final String name;
        public final int rarity;
        public final Mod[] mods;

        Item(String name, int rarity, Mod... mods) {
            this.name = name;
            this.rarity = rarity;
            this.mods = mods;
        }
    }

    public enum Kind {
        CHASER("追猎者", 18, 32, 88, 9, 2, 1),
        SWARM("群虫", 11, 16, 135, 6, 1, 1),
        TANK("重壳", 31, 160, 48, 18, 5, 4),
        SHOOTER("孢子弹手", 20, 58, 66, 9, 4, 2),
        CHARGER("突击兽", 23, 82, 72, 16, 5, 3),
        SPLITTER("裂殖体", 24, 92, 78, 11, 5, 5),
        BOMBER("熔爆囊", 19, 48, 118, 24, 4, 6),
        SUPPORT("修复祭司", 21, 76, 62, 8, 6, 7),
        SNIPER("虚空狙击体", 18, 55, 56, 15, 6, 8),
        ORBITER("环流卫士", 20, 68, 96, 10, 5, 9),
        WARLORD("星骸督军", 62, 1700, 66, 20, 45, 10),
        MOTHER("虚空母体", 72, 5200, 58, 26, 100, 20);

        public final String label;
        public final float radius, hp, speed, damage;
        public final int xp, firstWave;

        Kind(String label, float radius, float hp, float speed, float damage, int xp, int firstWave) {
            this.label = label;
            this.radius = radius;
            this.hp = hp;
            this.speed = speed;
            this.damage = damage;
            this.xp = xp;
            this.firstWave = firstWave;
        }

        public boolean isBoss() {
            return this == WARLORD || this == MOTHER;
        }
    }

    public static final float[] TIER_DAMAGE = {1f, 1.55f, 2.25f, 3.2f};
    public static final float[] TIER_COOLDOWN = {1f, 0.94f, 0.87f, 0.78f};
    public static final float[] TIER_PRICE = {1f, 1.8f, 2.8f, 4f};
    public static final float[] TIER_RECYCLE = {0.35f, 0.65f, 1.1f, 1.8f};
    public static final String[] RARITY = {"普通", "稀有", "史诗", "传说"};

    private static Mod m(Stat s, float v) {
        return new Mod(s, v);
    }

    public static final Hero[] HEROES = {
        new Hero("voyager", "远航者", 0, 0xFF8FBEDC, m(Stat.MAX_HP, 15), m(Stat.XP_GAIN, .10f)),
        new Hero("bastion", "堡垒", 9, 0xFFE4BE82, m(Stat.MAX_HP, 45), m(Stat.ARMOR, 4), m(Stat.SPEED, -.12f)),
        new Hero("swift", "流光", 1, 0xFFEDF3F7, m(Stat.SPEED, .18f), m(Stat.ATTACK_SPEED, .10f), m(Stat.MAX_HP, -15)),
        new Hero("lucky", "拾星者", 7, 0xFFC1B3D2, m(Stat.LUCK, 40), m(Stat.ECONOMY, .15f), m(Stat.MAX_HP, -10)),
        new Hero("berserker", "赤潮", 8, 0xFFD5A7B1, m(Stat.DAMAGE, .25f), m(Stat.LIFESTEAL, .04f), m(Stat.MAX_HP, -10)),
        new Hero("engineer", "织光者", 6, 0xFF7EA396, m(Stat.RANGE, .15f), m(Stat.ARMOR, 1), m(Stat.SPEED, -.05f)),
    };

    public static final Difficulty[] DIFFICULTIES = {
        new Difficulty("轻松", .65f, .45f, .75f, 1.10f),
        new Difficulty("标准", 1.10f, .95f, 1.00f, 1.05f),
        new Difficulty("困难", 1.55f, 1.45f, 1.30f, 1.20f),
    };

    public static final Weapon[] WEAPONS = {
        new Weapon("pistol", "脉冲手枪", WeaponType.SHOT, 18, .68f, 560, 22).shot(760, 0, 1, 0),
        new Weapon("smg", "蜂群冲锋枪", WeaponType.SHOT, 6, .21f, 470, 28).shot(820, .11f, 1, 0),
        new Weapon("shotgun", "星散霰弹枪", WeaponType.SHOT, 8, 1.25f, 390, 36).shot(720, .52f, 5, 0),
        new Weapon("rail", "磁轨98K", WeaponType.SHOT, 44, 1.70f, 850, 45).shot(1200, 0, 1, 4),
        rocket(),
        flame(),
        tesla(),
        staff(),
        melee("spear", "量子长矛", 29, .92f, 150, 26, .8f, 35),
        melee("axe", "重力战斧", 42, 1.42f, 155, 32, 2.25f, 95),
        orbit("blade", "回旋刃", 15, .34f, 92, 34, 2),
        orbit("saw", "星环锯", 11, .25f, 126, 40, 1),
    };

    private static Weapon rocket() {
        Weapon w = new Weapon("rocket", "陨星火箭", WeaponType.SHOT, 34, 1.85f, 650, 48).shot(470, 0, 1, 0);
        w.aoe = 100;
        w.bulletRadius = 8;
        return w;
    }

    private static Weapon flame() {
        Weapon w = new Weapon("flame", "离子火焰", WeaponType.SHOT, 6, .14f, 270, 38).shot(430, .22f, 1, 2);
        w.burn = 5;
        w.bulletRadius = 7;
        return w;
    }

    private static Weapon tesla() {
        Weapon w = new Weapon("coil", "电弧线圈", WeaponType.TESLA, 21, 1.15f, 450, 44);
        w.chain = 3;
        return w;
    }

    private static Weapon staff() {
        Weapon w = new Weapon("staff", "异光法杖", WeaponType.SHOT, 22, 1.02f, 590, 35).shot(440, 0, 1, 0);
        w.homing = true;
        return w;
    }

    private static Weapon melee(String id, String name, float dmg, float cd, float range, int price, float arc, float knock) {
        Weapon w = new Weapon(id, name, WeaponType.MELEE, dmg, cd, range, price);
        w.arc = arc;
        w.knock = knock;
        return w;
    }

    private static Weapon orbit(String id, String name, float dmg, float cd, float range, int price, int count) {
        Weapon w = new Weapon(id, name, WeaponType.ORBIT, dmg, cd, range, price);
        w.orbit = count;
        return w;
    }

    public static final Item[] ITEMS = {
        new Item("复合装甲", 0, m(Stat.MAX_HP, 15), m(Stat.ARMOR, 1)),
        new Item("星光瞄镜", 0, m(Stat.RANGE, .12f), m(Stat.DAMAGE, .04f)),
        new Item("浓缩燃料", 0, m(Stat.SPEED, .08f)),
        new Item("轻量扳机", 0, m(Stat.ATTACK_SPEED, .08f)),
        new Item("幸运芯片", 0, m(Stat.LUCK, 12)),
        new Item("磁性核心", 0, m(Stat.PICKUP, .30f)),
        new Item("修复纳米", 0, m(Stat.REGEN, .7f)),
        new Item("弱点透镜", 0, m(Stat.CRIT, .06f)),
        new Item("回收手册", 0, m(Stat.ECONOMY, .10f)),
        new Item("学习模组", 0, m(Stat.XP_GAIN, .12f)),
        new Item("相位靴", 1, m(Stat.DODGE, .05f), m(Stat.SPEED, .04f)),
        new Item("血色导管", 1, m(Stat.LIFESTEAL, .025f)),
        new Item("战后回收", 1, m(Stat.HARVEST, 9)),
        new Item("穿透弹头", 1, m(Stat.PIERCE, 1)),
        new Item("连锁模块", 1, m(Stat.CHAIN, 1)),
        new Item("玻璃核心", 1, m(Stat.DAMAGE, .25f), m(Stat.ARMOR, -2)),
        new Item("坚毅外壳", 1, m(Stat.ARMOR, 4), m(Stat.SPEED, -.08f)),
        new Item("猎头协议", 1, m(Stat.CRIT, .14f), m(Stat.ATTACK_SPEED, -.05f)),
        new Item("微型反应堆", 1, m(Stat.ATTACK_SPEED, .16f), m(Stat.MAX_HP, -8)),
        new Item("血色齿轮", 1, m(Stat.DAMAGE, .14f), m(Stat.MAX_HP, -6)),
        new Item("应急护盾", 1, m(Stat.SHIELD, 1)),
        new Item("储蓄晶体", 1, m(Stat.INTEREST, .08f)),
        new Item("巨物猎手", 1, m(Stat.BOSS_DAMAGE, .22f)),
        new Item("轨道扩增", 2, m(Stat.ORBIT, 1)),
        new Item("扩容弹仓", 2, m(Stat.EXTRA_PROJECTILES, 1), m(Stat.DAMAGE, -.08f)),
        new Item("终结芯片", 2, m(Stat.EXECUTE, .06f), m(Stat.DAMAGE, .08f)),
        new Item("不动核心", 2, m(Stat.MAX_HP, 40), m(Stat.ARMOR, 3), m(Stat.SPEED, -.10f)),
        new Item("风暴线圈", 2, m(Stat.ATTACK_SPEED, .22f), m(Stat.CHAIN, 1)),
        new Item("超视距模组", 2, m(Stat.RANGE, .28f), m(Stat.CRIT, .08f)),
        new Item("危险合约", 2, m(Stat.DAMAGE, .32f), m(Stat.DAMAGE_TAKEN, .12f)),
        new Item("复苏星核", 2, m(Stat.REGEN, 2), m(Stat.MAX_HP, 20)),
        new Item("黄金蜂巢", 2, m(Stat.ECONOMY, .25f), m(Stat.LUCK, 20)),
        new Item("影袭模组", 2, m(Stat.CRIT, .18f), m(Stat.SPEED, .10f)),
        new Item("星域要塞", 3, m(Stat.ARMOR, 7), m(Stat.MAX_HP, 55)),
        new Item("奇点弹芯", 3, m(Stat.DAMAGE, .20f)),
        new Item("超频矩阵", 3, m(Stat.ATTACK_SPEED, .35f)),
        new Item("生命熔炉", 3, m(Stat.MAX_HP, 65), m(Stat.REGEN, 1.5f)),
        new Item("命运罗盘", 3, m(Stat.LUCK, 55), m(Stat.CRIT, .12f)),
        new Item("全能武装", 3, m(Stat.DAMAGE, .25f), m(Stat.RANGE, .18f)),
        new Item("幽灵协议", 3, m(Stat.DODGE, .14f), m(Stat.SPEED, .16f)),
        new Item("血月核心", 3, m(Stat.LIFESTEAL, .07f), m(Stat.DAMAGE, .18f)),
        new Item("星际金库", 3, m(Stat.ECONOMY, .35f), m(Stat.HARVEST, 15), m(Stat.INTEREST, .08f)),
    };

    /** 强化与道具结构相同（名称、稀有度、属性）。没有传说档。 */
    public static final Item[] UPGRADES = {
        new Item("生命强化", 0, m(Stat.MAX_HP, 12)),
        new Item("火力校准", 0, m(Stat.DAMAGE, .08f)),
        new Item("快速装填", 0, m(Stat.ATTACK_SPEED, .07f)),
        new Item("轻量推进", 0, m(Stat.SPEED, .06f)),
        new Item("护甲拼接", 0, m(Stat.ARMOR, 1)),
        new Item("精准瞄准", 0, m(Stat.RANGE, .09f)),
        new Item("幸运信号", 0, m(Stat.LUCK, 9)),
        new Item("牵引力场", 0, m(Stat.PICKUP, .20f)),
        new Item("战斗分析", 0, m(Stat.XP_GAIN, .10f)),
        new Item("资源回收", 0, m(Stat.ECONOMY, .08f)),
        new Item("弱点扫描", 1, m(Stat.CRIT, .07f)),
        new Item("相位闪避", 1, m(Stat.DODGE, .04f)),
        new Item("纳米修复", 1, m(Stat.REGEN, .6f)),
        new Item("汲能弹头", 1, m(Stat.LIFESTEAL, .02f)),
        new Item("轨道采集", 1, m(Stat.HARVEST, 7)),
        new Item("贯穿校准", 1, m(Stat.PIERCE, 1)),
        new Item("电弧分流", 1, m(Stat.CHAIN, 1)),
        new Item("伴飞刀刃", 2, m(Stat.ORBIT, 1)),
        new Item("护盾重启", 2, m(Stat.SHIELD, 1)),
        new Item("重型猎杀", 2, m(Stat.BOSS_DAMAGE, .18f)),
        new Item("并联火控", 2, m(Stat.EXTRA_PROJECTILES, 1)),
        new Item("终结演算", 2, m(Stat.EXECUTE, .05f)),
        new Item("星屑增殖", 2, m(Stat.INTEREST, .06f)),
    };
}
