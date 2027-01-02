package com.starfall.survivor.core;

import com.starfall.survivor.core.Entities.Action;
import com.starfall.survivor.core.Entities.Bullet;
import com.starfall.survivor.core.Entities.Drop;
import com.starfall.survivor.core.Entities.DropType;
import com.starfall.survivor.core.Entities.Elite;
import com.starfall.survivor.core.Entities.Enemy;
import com.starfall.survivor.core.Entities.EnemyBullet;
import com.starfall.survivor.core.Entities.Fx;
import com.starfall.survivor.core.Entities.FxType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 一局游戏：状态机与战斗模拟。不依赖 Android。 */
public final class Game {
    public static final float W = 1600, H = 900;
    public static final int MAX_ENEMIES = 260, MAX_BULLETS = 700, MAX_ENEMY_BULLETS = 320, MAX_DROPS = 400;
    /** 规格未给出 Boss 技能冷却，本实现取 4 秒。 */
    public static final float BOSS_SKILL_CD = 4f;

    public enum Phase { PLAYING, PAUSED, UPGRADE, SHOP, RESULT }

    public enum Source { BATTLE, SHOP, VICTORY }

    public final int difficulty;
    public final Data.Difficulty diff;
    public final Player player;
    public final Shop shop;
    public final Feed feed = new Feed();
    public final Settings settings;
    public final Random random;

    public final List<Enemy> enemies = new ArrayList<>();
    public final List<Bullet> bullets = new ArrayList<>();
    public final List<EnemyBullet> enemyBullets = new ArrayList<>();
    public final List<Drop> drops = new ArrayList<>();
    public final List<Fx> fx = new ArrayList<>();
    public final ArrayDeque<Sfx> sounds = new ArrayDeque<>();
    private final List<Enemy> spawned = new ArrayList<>();

    public Phase phase = Phase.PLAYING;
    public Source upgradeSource = Source.BATTLE;
    public final List<Integer> choices = new ArrayList<>();
    public int wave, kills;
    public int speed = 1;
    public float waveTime, spawnTimer, time, dealt, taken;
    public boolean endless, bossDead, enraged, skipShop, skipUpgrade, won;
    public float shake, hurtFlash, hitStop, clock;
    private float lastHitStop = -1;
    private int lastTick;
    public int vibrations;
    private boolean endRequested;

    public Game(int heroIndex, int difficulty, Settings settings, Random random) {
        this.difficulty = difficulty;
        this.diff = Data.DIFFICULTIES[difficulty];
        this.settings = settings;
        this.random = random;
        this.player = new Player(Data.HEROES[heroIndex]);
        this.shop = new Shop(random);
        sound(Sfx.START);
        startWave(1);
    }

    public void sound(Sfx s) {
        if (sounds.size() < 32) sounds.add(s);
    }

    // ---------------------------------------------------------------- 波次

    public void startWave(int n) {
        wave = n;
        waveTime = Rules.waveDuration(n);
        spawnTimer = .65f;
        bossDead = false;
        enraged = false;
        endRequested = false;
        lastTick = 0;
        enemies.clear();
        spawned.clear();
        bullets.clear();
        enemyBullets.clear();
        fx.clear();
        player.x = W / 2;
        player.y = H / 2;
        player.hp = player.maxHp();
        player.shield = player.shieldMax();
        player.invuln = 1;
        for (WeaponSlot w : player.weapons) w.cooldown = 0;
        phase = Phase.PLAYING;
        String banner = "第 " + n + " 波" + (endless ? " ∞" : "");
        if (!drops.isEmpty()) banner += " · 场上遗留 " + drops.size() + " 个掉落";
        feed.toast(banner);
        sound(Sfx.WAVE);
        if (Rules.isBossWave(n)) {
            spawnBoss(Rules.bossKind(n));
            feed.toast("Boss 降临：" + Rules.bossKind(n).label);
            sound(Sfx.BOSS_IN);
        } else if (Rules.isMiniBossWave(n)) {
            spawnMiniBoss(Rules.miniBossKind(n));
            feed.toast("小 Boss 出现：" + Rules.miniBossKind(n).label);
        }
    }

    public Enemy boss() {
        for (Enemy e : enemies) if (!e.dead && e.boss()) return e;
        return null;
    }

    /** Boss 波且 Boss 未死时，任何跳过都不能结束本波。 */
    public boolean bossBlocksSkip() {
        return Rules.isBossWave(wave) && !bossDead;
    }

    /** 开关：本波照常打完，结束后不进商店。开启后持续生效，直到再次点击关闭。 */
    public void toggleSkipShop() {
        if (phase != Phase.PLAYING) return;
        skipShop = !skipShop;
        sound(Sfx.TOGGLE);
        feed.toast(skipShop ? "已开启跳过商店 · 打完本波直接进下一波" : "已关闭跳过商店");
    }

    /** 倍速 1 → 2 → 3 → 1；本局内保持，新开一局回到 1。 */
    public void cycleSpeed() {
        if (phase != Phase.PLAYING) return;
        speed = speed % 3 + 1;
        sound(Sfx.TOGGLE);
    }

    public void toggleSkipUpgrade() {
        if (phase != Phase.PLAYING) return;
        skipUpgrade = !skipUpgrade;
        sound(Sfx.TOGGLE);
        feed.toast(skipUpgrade ? "已开启跳过升级 · 次数保留" : "已关闭跳过升级");
        if (!skipUpgrade && player.pending > 0) openUpgrade(Source.BATTLE);
    }

    void endWave() {
        endRequested = false;
        player.hp = player.maxHp();
        enemies.clear();
        spawned.clear();
        bullets.clear();
        enemyBullets.clear();
        fx.clear();
        int supply = Rules.waveSupply(player.get(Stat.HARVEST), player.get(Stat.ECONOMY));
        if (supply > 0) {
            player.coins += supply;
            feed.toast("波次补给 +" + supply + " 星屑");
        }
        player.coins += Rules.interest(player.coins, player.get(Stat.INTEREST));
        boolean skip = skipShop;
        boolean wantUpgrade = player.pending > 0 && !skipUpgrade;
        if (wave == 20 && !endless) {
            if (wantUpgrade) openUpgrade(Source.VICTORY);
            else finish(true);
        } else if (skip) {
            startWave(wave + 1);
            if (wantUpgrade) openUpgrade(Source.BATTLE);
        } else {
            shop.restock(player, wave);
            if (wantUpgrade) openUpgrade(Source.SHOP);
            else phase = Phase.SHOP;
        }
    }

    public void nextWave() {
        if (phase == Phase.SHOP) startWave(wave + 1);
    }

    private void finish(boolean win) {
        won = win;
        phase = Phase.RESULT;
    }

    public boolean continueEndless() {
        if (phase != Phase.RESULT || !won || endless) return false;
        endless = true;
        won = false;
        startWave(21);
        if (player.pending > 0 && !skipUpgrade) openUpgrade(Source.BATTLE);
        return true;
    }

    public void pause() {
        if (phase != Phase.PLAYING) return;
        phase = Phase.PAUSED;
        sound(Sfx.PAUSE);
    }

    public void resume() {
        if (phase != Phase.PAUSED) return;
        phase = Phase.PLAYING;
        sound(Sfx.RESUME);
    }

    // ---------------------------------------------------------------- 升级

    void openUpgrade(Source source) {
        upgradeSource = source;
        phase = Phase.UPGRADE;
        rollChoices();
        sound(Sfx.LEVELUP);
    }

    void rollChoices() {
        choices.clear();
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < Data.UPGRADES.length; i++) {
            if (!Shop.allCapped(player, Data.UPGRADES[i].mods)) pool.add(i);
        }
        if (pool.isEmpty()) for (int i = 0; i < Data.UPGRADES.length; i++) pool.add(i);
        while (choices.size() < 3 && !pool.isEmpty()) {
            int rarity = Rules.rollRarity(random, player.get(Stat.LUCK) * .35f);
            List<Integer> same = new ArrayList<>();
            for (int i : pool) if (Data.UPGRADES[i].rarity == rarity) same.add(i);
            List<Integer> from = same.isEmpty() ? pool : same;
            Integer pick = from.get(random.nextInt(from.size()));
            choices.add(pick);
            pool.remove(pick);
        }
    }

    public void choose(int index) {
        if (phase != Phase.UPGRADE || index < 0 || index >= choices.size() || player.pending <= 0) return;
        Data.Item u = Data.UPGRADES[choices.get(index)];
        player.apply(u.mods);
        player.pending--;
        feed.acquired(u.name + "　" + Mod.describe(u.mods));
        sound(Sfx.PICK);
        if (player.pending > 0) {
            rollChoices();
            return;
        }
        choices.clear();
        if (upgradeSource == Source.VICTORY) finish(true);
        else if (upgradeSource == Source.SHOP) phase = Phase.SHOP;
        else phase = Phase.PLAYING;
    }

    // ---------------------------------------------------------------- 主循环

    /** 固定步长推进。moveX/moveY 为摇杆向量，长度不超过 1。 */
    public void update(float dt, float moveX, float moveY) {
        if (phase != Phase.PLAYING) return;
        clock += dt;
        if (hitStop > 0) {
            hitStop -= dt;
            return;
        }
        time += dt;
        waveTime = Math.max(0, waveTime - dt);
        shake = Math.max(0, shake - dt);
        hurtFlash = Math.max(0, hurtFlash - dt);
        Player p = player;
        p.invuln = Math.max(0, p.invuln - dt);
        if (p.get(Stat.REGEN) > 0) p.heal(p.get(Stat.REGEN) * dt);
        float len = (float) Math.hypot(moveX, moveY);
        if (len > 1) {
            moveX /= len;
            moveY /= len;
        }
        p.x = clamp(p.x + moveX * p.moveSpeed() * dt, Player.RADIUS, W - Player.RADIUS);
        p.y = clamp(p.y + moveY * p.moveSpeed() * dt, Player.RADIUS, H - Player.RADIUS);

        spawnTimer -= dt;
        if (spawnTimer <= 0) {
            spawnBatch();
            spawnTimer += Rules.spawnInterval(wave, diff, enraged);
        }
        updateWeapons(dt);
        updateBullets(dt);
        updateEnemies(dt);
        if (phase != Phase.PLAYING) return;
        updateEnemyBullets(dt);
        if (phase != Phase.PLAYING) return;
        updateDrops(dt);
        enemies.removeIf(e -> e.dead);
        enemies.addAll(spawned);
        spawned.clear();
        updateFx(dt);

        int left = (int) Math.ceil(waveTime);
        if (left <= 5 && left > 0 && left != lastTick) {
            lastTick = left;
            sound(Sfx.TICK);
        }
        if (waveTime <= 0) {
            if (!Rules.isBossWave(wave)) endRequested = true;
            else if (!enraged && !bossDead) {
                enraged = true;
                feed.toast("Boss 进入狂暴状态！");
                sound(Sfx.BOSS_SKILL);
            }
        }
        if (endRequested) endWave();
        else if (p.pending > 0 && !skipUpgrade) openUpgrade(Source.BATTLE);
    }

    private void updateFx(float dt) {
        for (int i = fx.size() - 1; i >= 0; i--) {
            Fx f = fx.get(i);
            f.life -= dt;
            if (f.life <= 0) fx.remove(i);
        }
    }

    private Fx addFx(FxType type, float x, float y, float radius, float life, int color) {
        Fx f = new Fx();
        f.type = type;
        f.x = x;
        f.y = y;
        f.radius = radius;
        f.life = f.max = life;
        f.color = color;
        if (fx.size() < 160) fx.add(f);
        return f;
    }

    // ---------------------------------------------------------------- 生成

    Enemy create(Data.Kind kind, float x, float y, Elite elite) {
        Enemy e = new Enemy();
        e.kind = kind;
        e.elite = elite;
        e.x = x;
        e.y = y;
        float hp = 1, dmg = 1, speed = 1, size = 1;
        int xp = 1;
        if (elite == Elite.FRENZY) {
            speed = 1.35f;
            dmg = 1.2f;
            size = 1.12f;
            hp = 1.35f;
            xp = 2;
        } else if (elite == Elite.ARMORED) {
            hp = 1.9f;
            dmg = 1.15f;
            size = 1.18f;
            xp = 2;
        }
        e.radius = kind.radius * size;
        e.hp = e.maxHp = kind.hp * Rules.waveHp(wave) * diff.hp * hp;
        e.damage = kind.damage * Rules.waveDamage(wave) * diff.damage * dmg;
        e.speed = kind.speed * Rules.speedMultiplier(wave) * speed;
        e.xp = kind.xp * xp;
        e.shootCd = 1 + random.nextFloat();
        e.actionCd = kind == Data.Kind.SUPPORT ? 3.5f : 0;
        return e;
    }

    void spawnBatch() {
        List<Data.Kind> kinds = Rules.availableKinds(wave);
        int n = Rules.batchSize(wave, random);
        for (int i = 0; i < n && enemies.size() < MAX_ENEMIES; i++) {
            float[] at = edgePoint();
            Elite elite = Elite.NONE;
            if (random.nextFloat() < Rules.eliteChance(wave)) {
                elite = random.nextBoolean() ? Elite.FRENZY : Elite.ARMORED;
            }
            enemies.add(create(kinds.get(random.nextInt(kinds.size())), at[0], at[1], elite));
        }
    }

    /** 场地四边贴边点，尽量避开玩家 300 范围。 */
    float[] edgePoint() {
        float x = 0, y = 0;
        for (int tries = 0; tries < 16; tries++) {
            int side = random.nextInt(4);
            x = side == 0 ? 12 : side == 1 ? W - 12 : random.nextFloat() * W;
            y = side == 2 ? 12 : side == 3 ? H - 12 : random.nextFloat() * H;
            if (Math.hypot(x - player.x, y - player.y) >= 300) break;
        }
        return new float[] {x, y};
    }

    Enemy spawnBoss(Data.Kind kind) {
        Enemy e = new Enemy();
        e.kind = kind;
        e.x = W / 2;
        e.y = 120;
        e.radius = kind.radius;
        float hpScale = wave > 20 ? (float) Math.pow(1.18, wave - 20) : 1;
        float dmgScale = wave > 20 ? (float) Math.pow(1.1, wave - 20) : 1;
        e.hp = e.maxHp = kind.hp * diff.hp * hpScale;
        e.damage = kind.damage * diff.damage * dmgScale;
        e.speed = kind.speed;
        e.xp = kind.xp;
        e.actionCd = 2.5f;
        e.shootCd = 3.2f;
        enemies.add(e);
        return e;
    }

    Enemy spawnMiniBoss(Data.Kind kind) {
        Enemy e = create(kind, W / 2, 120, Elite.NONE);
        e.mini = true;
        e.hp = e.maxHp = e.maxHp * 7.5f;
        e.damage *= 1.45f;
        e.radius *= 1.45f;
        e.speed *= .92f;
        e.xp *= 8;
        enemies.add(e);
        return e;
    }

    // ---------------------------------------------------------------- 武器

    Enemy nearest(float x, float y, float range, java.util.Set<Enemy> exclude) {
        Enemy best = null;
        float bestD = Float.MAX_VALUE;
        for (Enemy e : enemies) {
            if (e.dead || exclude != null && exclude.contains(e)) continue;
            float d = (float) Math.hypot(e.x - x, e.y - y) - e.radius;
            if (d <= range && d < bestD) {
                best = e;
                bestD = d;
            }
        }
        return best;
    }

    private void updateWeapons(float dt) {
        Player p = player;
        for (WeaponSlot w : p.weapons) {
            Data.Weapon d = w.def();
            if (d.type == Data.WeaponType.ORBIT) {
                w.angle += dt * (2.8f + w.tier * .35f);
                orbit(w);
                continue;
            }
            w.cooldown = Math.max(0, w.cooldown - dt);
            if (w.cooldown > 0) continue;
            Enemy target = nearest(p.x, p.y, w.range(p), null);
            if (target == null) continue;
            p.aim = (float) Math.atan2(target.y - p.y, target.x - p.x);
            if (d.type == Data.WeaponType.TESLA) tesla(w, target);
            else if (d.type == Data.WeaponType.MELEE) melee(w, p.aim);
            else shoot(w, p.aim);
            w.cooldown = w.cooldownTime(p);
        }
    }

    private void shoot(WeaponSlot w, float angle) {
        Player p = player;
        Data.Weapon d = w.def();
        int n = w.projectiles(p);
        float spread = d.spread;
        if (n > 1 && spread == 0) spread = .12f;
        for (int i = 0; i < n && bullets.size() < MAX_BULLETS; i++) {
            float offset;
            if (n == 1) offset = (random.nextFloat() * 2 - 1) * spread;
            else offset = -spread + 2 * spread * i / (n - 1) + (random.nextFloat() - .5f) * .03f;
            Bullet b = new Bullet();
            b.x = p.x;
            b.y = p.y;
            b.vx = (float) Math.cos(angle + offset) * d.speed;
            b.vy = (float) Math.sin(angle + offset) * d.speed;
            b.radius = d.bulletRadius;
            b.damage = w.damage(p);
            b.life = w.range(p) / d.speed;
            b.pierce = w.pierce(p);
            b.aoe = d.aoe;
            b.burn = d.burn;
            b.homing = d.homing;
            b.weapon = w.weapon;
            bullets.add(b);
        }
    }

    private void tesla(WeaponSlot w, Enemy first) {
        java.util.Set<Enemy> hit = new java.util.HashSet<>();
        Enemy current = first;
        float damage = w.damage(player), x = player.x, y = player.y;
        int total = w.chain(player);
        for (int i = 0; i < total && current != null; i++) {
            Fx beam = addFx(FxType.BEAM, x, y, 0, .14f, 0xFF63E6E2);
            beam.x2 = current.x;
            beam.y2 = current.y;
            x = current.x;
            y = current.y;
            hit.add(current);
            damageEnemy(current, damage, true, true, true);
            damage *= .78f;
            current = nearest(x, y, 230, hit);
        }
    }

    private void melee(WeaponSlot w, float angle) {
        Player p = player;
        Data.Weapon d = w.def();
        float range = w.range(p);
        Fx f = addFx(FxType.ARC, p.x, p.y, range, .18f, d.knock > 50 ? 0xFFFFC857 : 0xFF63E6E2);
        f.angle = angle;
        f.arc = d.arc;
        for (Enemy e : enemies) {
            if (e.dead) continue;
            float dist = (float) Math.hypot(e.x - p.x, e.y - p.y);
            float a = (float) Math.atan2(e.y - p.y, e.x - p.x);
            if (dist - e.radius <= range && Math.abs(angleDiff(a, angle)) <= d.arc / 2) {
                damageEnemy(e, w.damage(p), true, true, true);
                e.x = clamp(e.x + (float) Math.cos(a) * d.knock, e.radius, W - e.radius);
                e.y = clamp(e.y + (float) Math.sin(a) * d.knock, e.radius, H - e.radius);
            }
        }
    }

    private void orbit(WeaponSlot w) {
        Player p = player;
        int count = w.orbitCount(p);
        float range = w.range(p);
        for (int n = 0; n < count; n++) {
            float a = w.angle + n * (float) (Math.PI * 2) / count;
            float x = p.x + (float) Math.cos(a) * range, y = p.y + (float) Math.sin(a) * range;
            for (Enemy e : enemies) {
                if (e.dead || e.orbitCd.containsKey(w.uid)) continue;
                if (Math.hypot(e.x - x, e.y - y) < e.radius + 13) {
                    e.orbitCd.put(w.uid, w.cooldownTime(p));
                    damageEnemy(e, w.damage(p), true, true, true);
                }
            }
        }
    }

    private void updateBullets(float dt) {
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.life -= dt;
            if (b.homing) {
                Enemy t = nearest(b.x, b.y, 330, b.hit);
                if (t != null) {
                    float speed = (float) Math.hypot(b.vx, b.vy);
                    float cur = (float) Math.atan2(b.vy, b.vx);
                    float want = (float) Math.atan2(t.y - b.y, t.x - b.x);
                    float na = cur + clamp(angleDiff(want, cur), -5 * dt, 5 * dt);
                    b.vx = (float) Math.cos(na) * speed;
                    b.vy = (float) Math.sin(na) * speed;
                }
            }
            float ox = b.x, oy = b.y;
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            boolean gone = b.life < -dt || b.x < -40 || b.y < -40 || b.x > W + 40 || b.y > H + 40;
            if (!gone) {
                for (Enemy e : enemies) {
                    if (e.dead || b.hit.contains(e)) continue;
                    if (segmentDistance(ox, oy, b.x, b.y, e.x, e.y) >= e.radius + b.radius) continue;
                    b.hit.add(e);
                    damageEnemy(e, b.damage, true, true, true);
                    if (b.burn > 0 && !e.dead) {
                        if (e.burnTime <= 0) e.burnTick = .5f;
                        e.burnTime = 2.2f;
                        e.burnDps = b.burn;
                    }
                    if (b.aoe > 0) explode(b, e);
                    if (b.pierce-- <= 0) {
                        gone = true;
                        break;
                    }
                }
            }
            if (gone || b.life <= 0) bullets.remove(i);
        }
    }

    private void explode(Bullet b, Enemy direct) {
        addFx(FxType.RING, direct.x, direct.y, b.aoe, .3f, 0xFFFF8A3D);
        sound(Sfx.ROCKET);
        for (Enemy e : enemies) {
            if (e.dead || e == direct) continue;
            if (Math.hypot(e.x - direct.x, e.y - direct.y) <= b.aoe + e.radius) {
                damageEnemy(e, b.damage * .7f, false, true, true);
            }
        }
    }

    // ---------------------------------------------------------------- 对敌伤害

    /**
     * 顺序：暴击 → Boss 加成 → 重甲 ×0.78 → 处决 → 扣血统计 → 吸血 → 顿帧 → 死亡。
     *
     * @param weaponHit 直接武器命中（可吸血）
     * @param canCrit   灼烧为 false
     */
    void damageEnemy(Enemy e, float amount, boolean weaponHit, boolean canCrit, boolean showText) {
        if (e.dead) return;
        Player p = player;
        boolean crit = canCrit && random.nextFloat() < p.get(Stat.CRIT);
        float dmg = amount;
        if (crit) dmg *= 2;
        if (e.boss()) dmg *= 1 + p.get(Stat.BOSS_DAMAGE);
        if (e.elite == Elite.ARMORED) dmg *= .78f;
        float execute = p.get(Stat.EXECUTE);
        if (!e.boss() && execute > 0 && e.hp / e.maxHp < execute) dmg = e.hp + 1;
        e.hp -= dmg;
        dealt += dmg;
        e.hitFlash = .08f;
        if (weaponHit && p.get(Stat.LIFESTEAL) > 0 && p.hp < p.maxHp()
                && random.nextFloat() < p.get(Stat.LIFESTEAL)) {
            p.heal(1);
            feed.text(p.x, p.y - 34, "+1", Feed.Tone.HEAL);
        }
        if (showText) {
            feed.text(e.x, e.y - e.radius, Fmt.number(Math.round(dmg)) + (crit ? "!" : ""),
                    crit ? Feed.Tone.CRIT : Feed.Tone.DAMAGE);
        }
        if (crit && dmg >= 20) freeze(.03f);
        if (e.hp <= 0) kill(e);
    }

    private void freeze(float seconds) {
        if (!settings.hitStopAllowed() || lastHitStop >= 0 && clock - lastHitStop < .09f) return;
        lastHitStop = clock;
        hitStop = seconds;
    }

    private void kill(Enemy e) {
        e.dead = true;
        kills++;
        addFx(FxType.BURST, e.x, e.y, e.radius, e.boss() ? .7f : .35f, 0xFFFF8A3D);
        if (e.boss()) freeze(.05f);
        else if (e.mini || e.elite != Elite.NONE) freeze(.04f);
        boolean sure = e.boss() || e.mini || e.elite != Elite.NONE;
        if (sure || random.nextFloat() < .9f) {
            addDrop(DropType.SHARD, e.x, e.y, Rules.shardValue(e.xp, diff.reward));
        }
        if (random.nextFloat() < .08f) addDrop(DropType.HEAL, e.x + 14, e.y + 10, 20);
        if (e.boss() || e.mini || e.elite != Elite.NONE && random.nextFloat() < .3f) {
            addDrop(DropType.CHEST, e.x - 14, e.y - 8, 0);
        }
        if (e.kind == Data.Kind.SPLITTER) {
            for (int side = -1; side <= 1; side += 2) {
                Enemy child = create(Data.Kind.SWARM, clamp(e.x + side * 16, 11, W - 11), e.y, Elite.NONE);
                child.hp = child.maxHp = child.maxHp * .7f;
                spawned.add(child);
            }
        }
        if (e.boss()) {
            bossDead = true;
            endRequested = true;
            sound(Sfx.BOSS_DIE);
        } else {
            sound(Sfx.ENEMY_DIE);
        }
    }

    // ---------------------------------------------------------------- 玩家受伤

    public void hurt(float raw) {
        Player p = player;
        if (phase != Phase.PLAYING || p.invuln > 0) return;
        if (random.nextFloat() < p.get(Stat.DODGE)) {
            p.invuln = .25f;
            feed.text(p.x, p.y - 40, "闪避", Feed.Tone.DODGE);
            return;
        }
        if (p.shield > 0) {
            p.shield--;
            p.invuln = .45f;
            feed.toast("护盾抵挡了一次伤害");
            return;
        }
        float dmg = Math.max(1, raw * Rules.armorFactor(p.get(Stat.ARMOR)) * (1 + p.get(Stat.DAMAGE_TAKEN)));
        p.hp -= dmg;
        p.invuln = .5f;
        taken += dmg;
        feed.text(p.x, p.y - 40, "-" + Math.round(dmg), Feed.Tone.HURT);
        if (settings.shake && !settings.reducedMotion) shake = .22f;
        hurtFlash = .35f;
        if (settings.vibrate) vibrations++;
        sound(Sfx.HURT);
        if (p.hp <= 0) {
            p.hp = 0;
            finish(false);
        }
    }

    // ---------------------------------------------------------------- 敌人

    private void updateEnemies(float dt) {
        Player p = player;
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            e.hitFlash = Math.max(0, e.hitFlash - dt);
            e.contactCd = Math.max(0, e.contactCd - dt);
            if (!e.orbitCd.isEmpty()) {
                e.orbitCd.replaceAll((k, v) -> v - dt);
                e.orbitCd.values().removeIf(v -> v <= 0);
            }
            if (e.burnTime > 0) {
                e.burnTime -= dt;
                e.burnTick -= dt;
                if (e.burnTick <= 1e-4f) {
                    e.burnTick += .5f;
                    damageEnemy(e, e.burnDps * (1 + p.get(Stat.DAMAGE)) * .5f, false, false, true);
                    if (e.dead) continue;
                }
            }
            float dx = p.x - e.x, dy = p.y - e.y;
            float dist = Math.max(1, (float) Math.hypot(dx, dy));
            float nx = dx / dist, ny = dy / dist;
            if (e.boss()) updateBoss(e, dt, nx, ny);
            else updateMob(e, dt, nx, ny, dist);
            if (e.dead) continue;
            e.x = clamp(e.x, e.radius, W - e.radius);
            e.y = clamp(e.y, e.radius, H - e.radius);
            float cx = e.x - p.x, cy = e.y - p.y;
            float cd = (float) Math.hypot(cx, cy);
            if (cd < e.radius + Player.RADIUS && e.contactCd <= 0) {
                hurt(e.damage);
                if (phase != Phase.PLAYING) return;
                e.contactCd = e.boss() ? .75f : e.mini ? 1.5f : .9f;
                float ux = cd < .01f ? 1 : cx / cd, uy = cd < .01f ? 0 : cy / cd;
                e.x = clamp(e.x + ux * 18, e.radius, W - e.radius);
                e.y = clamp(e.y + uy * 18, e.radius, H - e.radius);
            }
        }
    }

    private void updateMob(Enemy e, float dt, float nx, float ny, float dist) {
        float mx = nx, my = ny;
        switch (e.kind) {
            case SHOOTER:
            case SNIPER: {
                boolean sniper = e.kind == Data.Kind.SNIPER;
                float keep = sniper ? 430 : 300;
                float dir = dist < keep - 30 ? -1 : dist > keep + 30 ? 1 : 0;
                mx = nx * dir;
                my = ny * dir;
                e.shootCd -= dt;
                if (e.shootCd <= 0) {
                    e.shootCd = sniper ? 2.8f : 2.1f;
                    enemyShot(e, sniper ? 560 : 310, sniper ? e.damage : 8 * diff.damage, 0);
                }
                break;
            }
            case ORBITER: {
                float dir = dist > 260 ? 1 : dist < 180 ? -1 : 0;
                mx = nx * dir - ny * .75f;
                my = ny * dir + nx * .75f;
                e.shootCd -= dt;
                if (e.shootCd <= 0) {
                    e.shootCd = 2.4f;
                    enemyShot(e, 340, e.damage * .7f, 0);
                }
                break;
            }
            case CHARGER:
                if (charge(e, dt, nx, ny, dist, .72f, .55f, 430, 520, 3.2f)) return;
                break;
            case BOMBER:
                if (e.action == Action.FUSE) {
                    e.actionTime -= dt;
                    if (e.actionTime <= 0) selfDestruct(e);
                    return;
                }
                if (dist <= 95) {
                    e.action = Action.FUSE;
                    e.actionTime = .65f;
                    return;
                }
                break;
            case SUPPORT:
                e.actionCd -= dt;
                if (e.actionCd <= 0) {
                    e.actionCd = 3.5f;
                    healNearby(e);
                }
                if (dist < 230) {
                    mx = -nx;
                    my = -ny;
                }
                break;
            default:
                break;
        }
        e.x += mx * e.speed * dt;
        e.y += my * e.speed * dt;
    }

    /** 前摇锁定方向，再直线冲刺。返回 true 表示本帧移动已处理。 */
    private boolean charge(Enemy e, float dt, float nx, float ny, float dist, float windup, float dash,
                           float speed, float trigger, float cooldown) {
        if (e.action == Action.WINDUP) {
            e.actionTime -= dt;
            if (e.actionTime <= 0) {
                e.action = Action.DASH;
                e.actionTime = dash;
                sound(Sfx.DASH);
            }
            return true;
        }
        if (e.action == Action.DASH) {
            e.actionTime -= dt;
            e.x += e.dirX * speed * dt;
            e.y += e.dirY * speed * dt;
            if (e.actionTime <= 0) {
                e.action = Action.CHASE;
                e.actionCd = cooldown;
            }
            return true;
        }
        e.actionCd -= dt;
        if (e.actionCd <= 0 && dist < trigger) {
            e.action = Action.WINDUP;
            e.actionTime = windup;
            e.dirX = nx;
            e.dirY = ny;
            sound(Sfx.CHARGE);
            return true;
        }
        return false;
    }

    private void selfDestruct(Enemy e) {
        e.dead = true;
        addFx(FxType.RING, e.x, e.y, 110, .45f, 0xFFFF5D6C);
        sound(Sfx.BOMB);
        if (Math.hypot(player.x - e.x, player.y - e.y) <= 110 + Player.RADIUS) hurt(e.damage);
    }

    private void healNearby(Enemy healer) {
        boolean any = false;
        for (Enemy o : enemies) {
            if (o == healer || o.dead || o.hp >= o.maxHp) continue;
            if (Math.hypot(o.x - healer.x, o.y - healer.y) <= 190) {
                o.hp = Math.min(o.maxHp, o.hp + o.maxHp * .045f);
                any = true;
            }
        }
        if (any) addFx(FxType.RING, healer.x, healer.y, 190, .4f, 0xFF7EE0A0);
    }

    private void updateBoss(Enemy e, float dt, float nx, float ny) {
        if (!e.phase2 && e.hp < e.maxHp * .5f) {
            e.phase2 = true;
            feed.toast(e.kind.label + " 进入二阶段");
        }
        float fast = enraged ? 1.3f : 1;
        float cdScale = enraged ? .77f : 1;
        e.shootCd -= dt;
        if (e.shootCd <= 0) {
            e.shootCd = (e.phase2 ? 2.1f : 3.2f) * cdScale;
            if (e.phase2 && e.kind == Data.Kind.MOTHER) {
                summon();
            } else {
                for (int k = -1; k <= 1; k++) enemyShot(e, 300, e.damage * .55f, k * .22f);
            }
        }
        if (e.action == Action.WINDUP) {
            e.actionTime -= dt;
            if (e.actionTime <= 0) {
                e.action = Action.DASH;
                e.actionTime = .75f;
                sound(Sfx.DASH);
            }
            return;
        }
        if (e.action == Action.DASH) {
            e.actionTime -= dt;
            float speed = (e.phase2 ? 560 : 450) * fast;
            e.x += e.dirX * speed * dt;
            e.y += e.dirY * speed * dt;
            if (e.actionTime <= 0) {
                e.action = Action.CHASE;
                e.actionCd = BOSS_SKILL_CD * cdScale;
            }
            return;
        }
        e.actionCd -= dt;
        if (e.actionCd <= 0) {
            sound(Sfx.BOSS_SKILL);
            if (random.nextFloat() < .45f) {
                e.action = Action.WINDUP;
                e.actionTime = .85f;
                e.dirX = nx;
                e.dirY = ny;
                sound(Sfx.CHARGE);
            } else {
                ring(e);
                e.actionCd = BOSS_SKILL_CD * cdScale;
            }
            return;
        }
        e.x += nx * e.speed * fast * dt;
        e.y += ny * e.speed * fast * dt;
    }

    private void ring(Enemy e) {
        int n = e.kind == Data.Kind.MOTHER ? 16 : 12;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            addEnemyBullet(e.x, e.y, (float) Math.cos(a) * 250, (float) Math.sin(a) * 250, e.damage * .55f);
        }
    }

    private void summon() {
        Data.Kind[] kinds = {Data.Kind.SWARM, Data.Kind.CHASER, Data.Kind.SHOOTER};
        for (int i = 0; i < 3 && enemies.size() + spawned.size() < MAX_ENEMIES; i++) {
            float[] at = edgePoint();
            spawned.add(create(kinds[random.nextInt(3)], at[0], at[1], Elite.NONE));
        }
    }

    private void enemyShot(Enemy e, float speed, float damage, float offset) {
        double a = Math.atan2(player.y - e.y, player.x - e.x) + offset;
        addEnemyBullet(e.x, e.y, (float) Math.cos(a) * speed, (float) Math.sin(a) * speed, damage);
    }

    private void addEnemyBullet(float x, float y, float vx, float vy, float damage) {
        if (enemyBullets.size() >= MAX_ENEMY_BULLETS) return;
        EnemyBullet b = new EnemyBullet();
        b.x = x;
        b.y = y;
        b.vx = vx;
        b.vy = vy;
        b.damage = damage;
        enemyBullets.add(b);
    }

    private void updateEnemyBullets(float dt) {
        for (int i = enemyBullets.size() - 1; i >= 0; i--) {
            EnemyBullet b = enemyBullets.get(i);
            float ox = b.x, oy = b.y;
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            b.life -= dt;
            if (b.life <= 0 || b.x < 0 || b.y < 0 || b.x > W || b.y > H) {
                enemyBullets.remove(i);
            } else if (segmentDistance(ox, oy, b.x, b.y, player.x, player.y) < Player.RADIUS + 7) {
                enemyBullets.remove(i);
                hurt(b.damage);
                if (phase != Phase.PLAYING) return;
            }
        }
    }

    // ---------------------------------------------------------------- 掉落

    void addDrop(DropType type, float x, float y, int value) {
        if (drops.size() >= MAX_DROPS) {
            if (type == DropType.SHARD) {
                for (Drop d : drops) {
                    if (d.type == DropType.SHARD) {
                        d.value += value;
                        return;
                    }
                }
            }
            return;
        }
        drops.add(new Drop(type, clamp(x, 8, W - 8), clamp(y, 8, H - 8), value));
    }

    private void updateDrops(float dt) {
        Player p = player;
        float radius = p.pickupRadius();
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            float dx = p.x - d.x, dy = p.y - d.y;
            float dist = (float) Math.hypot(dx, dy);
            if (dist < radius && dist > 0) {
                float step = Math.min(dist, (420 + (radius - dist) * 4) * dt);
                d.x += dx / dist * step;
                d.y += dy / dist * step;
                dist -= step;
            }
            if (dist < Player.RADIUS + 11) {
                drops.remove(i);
                collect(d);
            }
        }
    }

    void collect(Drop d) {
        Player p = player;
        if (d.type == DropType.SHARD) {
            p.coins += d.value;
            if (p.gainXp(d.value) > 0 && skipUpgrade) sound(Sfx.LEVELUP);
            sound(Sfx.PICKUP);
        } else if (d.type == DropType.HEAL) {
            p.heal(d.value);
            feed.text(p.x, p.y - 40, "+" + d.value, Feed.Tone.HEAL);
            sound(Sfx.HEAL);
        } else {
            openChest();
        }
    }

    private void openChest() {
        int rarity = Rules.rollRarity(random, player.get(Stat.LUCK) + 15);
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < Data.ITEMS.length; i++) if (Data.ITEMS[i].rarity == rarity) pool.add(i);
        Data.Item it = Data.ITEMS[pool.get(random.nextInt(pool.size()))];
        player.apply(it.mods);
        player.itemCount++;
        feed.toast("宝箱：" + it.name + " · " + Mod.describe(it.mods));
        sound(Sfx.CHEST);
    }

    // ---------------------------------------------------------------- 工具

    static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static float angleDiff(float a, float b) {
        return (float) Math.atan2(Math.sin(a - b), Math.cos(a - b));
    }

    static float segmentDistance(float ax, float ay, float bx, float by, float px, float py) {
        float dx = bx - ax, dy = by - ay;
        float len = dx * dx + dy * dy;
        float t = len == 0 ? 0 : clamp(((px - ax) * dx + (py - ay) * dy) / len, 0, 1);
        return (float) Math.hypot(px - ax - t * dx, py - ay - t * dy);
    }
}
