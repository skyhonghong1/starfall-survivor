(() => {
  const LG = window.LiquidGlass;
  if (!LG || !LG.webgl2 || !LG.webgl2()) { document.documentElement.dataset.lg = 'off'; return; }
  document.documentElement.dataset.lg = 'on';

  // 深色：近黑烟熏玻璃，边缘弯折最明显
  const DARK = [
    ['.panel',      { radius: 32, tintColor: '#060a10', tint: 0.36, blur: 18, saturation: 1.50, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.hero',       { radius: 22, tintColor: '#070b12', tint: 0.26, blur: 16, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.shopitem',   { radius: 22, tintColor: '#070b12', tint: 0.24, blur: 15, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.choice',     { radius: 22, tintColor: '#070b12', tint: 0.24, blur: 15, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.gaincard',   { radius: 24, tintColor: '#070b12', tint: 0.24, blur: 16, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.statpanel',  { radius: 20, tintColor: '#070b12', tint: 0.20, blur: 13, saturation: 1.40, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.invitem',    { radius: 16, tintColor: '#070b12', tint: 0.18, blur: 12, saturation: 1.40, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.tmsg',       { radius: 999, tintColor: '#060a10', tint: 0.36, blur: 14, saturation: 1.40, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.btn:not(.primary):not(.danger)', { radius: 999, tintColor: '#070b12', tint: 0.18, blur: 12, saturation: 1.40, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.chromebtn',  { radius: 999, tintColor: '#070b12', tint: 0.18, blur: 12, saturation: 1.40, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.lockbtn',    { radius: 12, tintColor: '#070b12', tint: 0.22, blur: 12, saturation: 1.40, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['#hud .iconbtn', { radius: 14, tintColor: '#060a10', tint: 0.30, blur: 12, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.gl-sw',      { radius: 999, tintColor: '#0b1220', tint: 0.22, blur: 8, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.gl-seg',     { radius: 999, tintColor: '#0b1220', tint: 0.20, blur: 8, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['#themePick',  { radius: 999, tintColor: '#0b1220', tint: 0.20, blur: 8, saturation: 1.45, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
  ];

  // 浅色：白霜玻璃，靠浅色底与高饱和边缘
  const LIGHT = [
    ['.panel',      { radius: 32, tintColor: '#ffffff', tint: 0.34, blur: 18, saturation: 1.20, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.hero',       { radius: 22, tintColor: '#ffffff', tint: 0.24, blur: 16, saturation: 1.18, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.shopitem',   { radius: 22, tintColor: '#ffffff', tint: 0.24, blur: 15, saturation: 1.18, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.choice',     { radius: 22, tintColor: '#ffffff', tint: 0.24, blur: 15, saturation: 1.18, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.gaincard',   { radius: 24, tintColor: '#ffffff', tint: 0.24, blur: 16, saturation: 1.18, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.statpanel',  { radius: 20, tintColor: '#ffffff', tint: 0.16, blur: 13, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.invitem',    { radius: 16, tintColor: '#ffffff', tint: 0.16, blur: 12, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.tmsg',       { radius: 999, tintColor: '#ffffff', tint: 0.22, blur: 14, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.btn:not(.primary):not(.danger)', { radius: 999, tintColor: '#ffffff', tint: 0.16, blur: 12, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.chromebtn',  { radius: 999, tintColor: '#ffffff', tint: 0.16, blur: 12, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.lockbtn',    { radius: 12, tintColor: '#ffffff', tint: 0.16, blur: 12, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['#hud .iconbtn', { radius: 14, tintColor: '#ffffff', tint: 0.26, blur: 12, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.gl-sw',      { radius: 999, tintColor: '#ffffff', tint: 0.22, blur: 8, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['.gl-seg',     { radius: 999, tintColor: '#ffffff', tint: 0.20, blur: 8, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
    ['#themePick',  { radius: 999, tintColor: '#ffffff', tint: 0.20, blur: 8, saturation: 1.15, borderAlpha: 0, borderColor: '#ffffff', outlineAlpha: 0, outlineColor: '#000000' }],
  ];

  let KINDS = document.documentElement.dataset.theme === 'light' ? LIGHT : DARK;
  let attached = new WeakSet();

  function visible(el) {
    const r = el.getBoundingClientRect();
    if (r.width < 24 || r.height < 14) return false;
    const cs = getComputedStyle(el);
    return cs.display !== 'none' && cs.visibility !== 'hidden' && el.getClientRects().length > 0;
  }

  // 每帧最多挂 2 块玻璃：整屏一次挂 20 个会把主线程按住 300ms+，
  // 导致点击「下一波」这类状态切换被拖到下一帧之后，手感发滞。
  const BUDGET = 2;

  function sync() {
    // 低特效模式（弱机自动降级 / 手动关）整体不挂玻璃，靠 CSS 兜底底色
    if (document.body.dataset.fx === 'low') {
      if (document.querySelector('.lg-glass-shell')) {
        for (const el of [...document.querySelectorAll('.lg-has-glass')]) { try { LG.detach(el); } catch (e) {} }
        document.querySelectorAll('.lg-glass-shell').forEach((s) => s.remove());
        attached = new WeakSet();
      }
      return;
    }
    document.querySelectorAll('.lg-glass-shell').forEach((s) => { if (!s.parentElement || !s.parentElement.classList.contains('lg-has-glass')) s.remove() });
    let big = BUDGET, small = 6;
    for (const [sel, o] of KINDS) {
      for (const el of document.querySelectorAll(sel)) {
        if (attached.has(el)) {
          if (!visible(el)) { LG.detach(el); attached.delete(el); }
          continue;
        }
        if (!visible(el)) continue;
        const r = el.getBoundingClientRect();
        const tiny = r.width * r.height < 16000;
        if (tiny ? small <= 0 : big <= 0) { schedule(); continue; }
        if (LG.attach(el, o)) { attached.add(el); if (tiny) small--; else big--; }
      }
    }
  }

  let queued = false;
  function schedule() {
    if (queued) return;
    queued = true;
    requestAnimationFrame(() => { queued = false; try { sync(); } catch (e) {} });
  }

  window.__LG_RETHEME__ = (theme) => {
    KINDS = theme === 'light' ? LIGHT : DARK;
    // 换主题必须整块重拍快照：卸载 → 清干净残留壳 → 重新挂载
    for (const el of [...document.querySelectorAll('.lg-has-glass')]) {
      try { LG.detach(el); } catch (e) {}
    }
    document.querySelectorAll('.lg-glass-shell').forEach((s) => s.remove());
    attached = new WeakSet();
    setTimeout(() => { schedule(); setTimeout(schedule, 320); }, 120);
  };

  new MutationObserver(schedule).observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['class', 'style'] });
  window.addEventListener('resize', schedule);
  document.addEventListener('click', schedule, true);
  setInterval(schedule, 700);
  schedule();
  window.__LG_SYNC__ = sync;
})();
