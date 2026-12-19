// Spike 测试图案：黑白棋盘格 + 彩色圆 + 同心弧，便于肉眼与像素比对判断折射
export function drawSpikePattern(c: HTMLCanvasElement) {
  const w = (c.width = Math.floor(window.innerWidth * devicePixelRatio))
  const h = (c.height = Math.floor(window.innerHeight * devicePixelRatio))
  c.style.width = '100%'
  c.style.height = '100%'
  const g = c.getContext('2d')!
  g.fillStyle = '#ffffff'
  g.fillRect(0, 0, w, h)
  // 12px 棋盘格
  const s = 12 * devicePixelRatio
  g.fillStyle = '#15181d'
  for (let y = 0; y < h; y += s) {
    for (let x = 0; x < w; x += s) {
      if (((x / s) | 0) % 2 === ((y / s) | 0) % 2) g.fillRect(x, y, s, s)
    }
  }
  // 彩色圆
  const circles: [number, number, number, string][] = [
    [0.18, 0.28, 120, '#f2543f'],
    [0.52, 0.62, 150, '#2f7de1'],
    [0.78, 0.3, 100, '#f5c33b'],
    [0.88, 0.78, 130, '#38b48b'],
  ]
  for (const [fx, fy, r, col] of circles) {
    const cx = fx * w
    const cy = fy * h
    const rr = r * devicePixelRatio
    const grad = g.createRadialGradient(cx, cy, 0, cx, cy, rr)
    grad.addColorStop(0, col)
    grad.addColorStop(1, col + '00')
    g.fillStyle = grad
    g.beginPath()
    g.arc(cx, cy, rr, 0, Math.PI * 2)
    g.fill()
  }
  // 同心弧 + 放射线：细线最能看出弯折
  g.strokeStyle = '#0b0d10'
  g.lineWidth = 2 * devicePixelRatio
  const cx = 0.5 * w
  const cy = 0.5 * h
  for (let i = 1; i <= 6; i++) {
    g.beginPath()
    g.arc(cx, cy, i * 55 * devicePixelRatio, 0, Math.PI * 2)
    g.stroke()
  }
  for (let a = 0; a < 360; a += 15) {
    const rad = (a * Math.PI) / 180
    g.beginPath()
    g.moveTo(cx, cy)
    g.lineTo(cx + Math.cos(rad) * 900 * devicePixelRatio, cy + Math.sin(rad) * 900 * devicePixelRatio)
    g.stroke()
  }
}
