import { useEffect, useRef } from 'react'
import './legacy/legacy.css'
import markup from './legacy/markup'
import { bootGame } from './engine/game'
import { SPRITE_SOURCES } from './assets/sprites'

// 阶段 2 的过渡外壳：把 legacy 的 DOM 结构原样挂上，再启动同一个引擎。
// 界面仍是旧 DOM（阶段 4 才会逐屏换成 React + 液态玻璃组件）。
export default function App() {
  const host = useRef<HTMLDivElement>(null)
  const booted = useRef(false)
  useEffect(() => {
    if (booted.current) return
    booted.current = true
    bootGame({ sprites: SPRITE_SOURCES })
  }, [])
  return <div ref={host} id="legacy-root" dangerouslySetInnerHTML={{ __html: markup }} />
}
