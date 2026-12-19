import { useEffect, useRef } from 'react'
import { GlassButton, GlassCard } from '@/components/liquid-glass'
import { drawSpikePattern } from './spike-canvas'

// 阶段 0 验证页：canvas 内容能否被玻璃折射
export function SpikeScreen() {
  const ref = useRef<HTMLCanvasElement>(null)
  const anim = new URLSearchParams(location.search).has('anim')
  useEffect(() => {
    const draw = () => ref.current && drawSpikePattern(ref.current)
    draw()
    window.addEventListener('resize', draw)
    if (!anim) return () => window.removeEventListener('resize', draw)
    // 运动背景模式：每帧画一条横向移动的亮条，用于测试玻璃是否跟随重绘
    let raf = 0
    let t = 0
    const loop = () => {
      const c = ref.current
      if (c) {
        drawSpikePattern(c)
        const g = c.getContext('2d')!
        const dpr = devicePixelRatio
        t += 6
        const x = (t % (c.width + 200)) - 100
        g.fillStyle = '#ff2d55'
        g.fillRect(x, 0, 90 * dpr, c.height)
      }
      raf = requestAnimationFrame(loop)
    }
    loop()
    return () => { cancelAnimationFrame(raf); window.removeEventListener('resize', draw) }
  }, [anim])

  return (
    <div className="relative h-screen w-screen overflow-hidden">
      <canvas ref={ref} className="absolute inset-0" />
      {/* A: 组件玻璃卡（透明、不磨砂） */}
      <GlassCard
        data-spike-hide
        tint={0.05}
        blur={0}
        className="absolute left-[40px] top-[80px] h-[260px] w-[340px] rounded-[28px] p-4 text-neutral-900"
      >
        <div className="text-sm font-semibold">GlassCard 透明</div>
      </GlassCard>
      {/* B: CSS 磨砂对照（backdrop-filter） */}
      <div
        data-spike-hide
        className="absolute left-[400px] top-[80px] h-[260px] w-[340px] rounded-[28px] border border-black/10 bg-white/40 p-4 text-neutral-900 backdrop-blur-md"
      >
        <div className="text-sm font-semibold">CSS 磨砂对照</div>
      </div>
      {anim && (
        <GlassCard
          data-spike-hide
          live
          tint={0.05}
          blur={0}
          className="absolute left-[40px] top-[400px] h-[200px] w-[340px] rounded-[28px] p-4 text-neutral-900"
        >
          <div className="text-sm font-semibold">live</div>
        </GlassCard>
      )}
      {/* D: 无文字透明药丸（排除文字对像素统计的干扰） */}
      <GlassButton data-spike-hide aria-label="pill" className="absolute left-[800px] top-[180px] h-[64px] w-[240px]" />
      {/* C: GlassButton 透明 */}
      <GlassButton data-spike-hide className="absolute left-[800px] top-[470px] w-[220px]" size="xl">
        GlassButton
      </GlassButton>
    </div>
  )
}
