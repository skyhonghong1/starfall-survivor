// 由 scripts/extract-sprites.mjs 从 legacy/index.html 的 SPRITE_SOURCES 拆出；构建时由 Vite 内联回单文件
import player from './sprites/player.webp'
import chaser from './sprites/chaser.webp'
import swarm from './sprites/swarm.webp'
import shooter from './sprites/shooter.webp'
import tank from './sprites/tank.webp'
import special from './sprites/special.webp'
import boss1 from './sprites/boss1.webp'
import boss2 from './sprites/boss2.webp'

export const SPRITE_SOURCES: Record<string, string> = { player, chaser, swarm, shooter, tank, special, boss1, boss2 }
