/* 液态玻璃小组件层：把设置面板里的原生开关 / 滑杆 / 下拉，换成可点可拖的玻璃控件。
   原生控件保留在 DOM 里（隐藏）并继续派发 change/input，所以游戏逻辑与测试断言完全不动。 */
(() => {
  const D = (el, type) => el.dispatchEvent(new Event(type, { bubbles: true }));
  const spring = () => '';

  function glass(el, o) {
    const LG = window.LiquidGlass;
    if (!LG || !LG.webgl2 || !LG.webgl2()) return;
    try { LG.attach(el, o); } catch (e) {}
  }

  /* ---------- 开关：点一下切换，横向拖动也能切换 ---------- */
  function upgradeSwitch(label) {
    const input = label.querySelector('input[type="checkbox"]');
    if (!input || label.dataset.gl) return;
    label.dataset.gl = 'switch';
    label.classList.remove('sw');
    label.classList.add('gl-sw');
    label.querySelectorAll('i').forEach((n) => n.remove());
    const knob = document.createElement('span');
    knob.className = 'gl-knob';
    label.appendChild(knob);
    label.setAttribute('role', 'switch');
    label.setAttribute('aria-checked', input.checked ? 'true' : 'false');
    label.tabIndex = 0;
    const paint = () => {
      label.dataset.on = input.checked ? '1' : '0';
      label.setAttribute('aria-checked', input.checked ? 'true' : 'false');
    };
    const set = (on) => {
      if (input.checked === on) return;
      input.checked = on;
      paint();
      D(input, 'change');
    };
    paint();
    glass(label, { radius: 999, tintColor: '#e8f1ff', tint: 0.10, blur: 8, saturation: 1.4, borderAlpha: 0, outlineAlpha: 0 });
    input.addEventListener('change', paint);
    let x0 = 0, moved = false, down = false;
    label.addEventListener('pointerdown', (e) => {
      if (e.button) return;
      down = true; moved = false; x0 = e.clientX;
      label.classList.add('dragging');
      try { label.setPointerCapture(e.pointerId); } catch (_) {}
    });
    label.addEventListener('pointermove', (e) => {
      if (!down) return;
      const dx = e.clientX - x0;
      if (Math.abs(dx) > 10) { moved = true; set(dx > 0); x0 = e.clientX; }
    });
    const up = () => { if (!down) return; down = false; label.classList.remove('dragging'); };
    label.addEventListener('pointerup', (e) => { const wasMoved = moved; up(); if (!wasMoved) { e.preventDefault(); set(!input.checked); } });
    label.addEventListener('pointercancel', up);
    label.addEventListener('keydown', (e) => {
      if (e.key === ' ' || e.key === 'Enter') { e.preventDefault(); set(!input.checked); }
      if (e.key === 'ArrowRight') set(true);
      if (e.key === 'ArrowLeft') set(false);
    });
    label.addEventListener('click', (e) => e.preventDefault());
  }

  /* ---------- 滑杆：拖动 / 点击轨道 / 方向键 ---------- */
  function upgradeRange(input) {
    if (input.dataset.gl || input.type !== 'range') return;
    input.dataset.gl = 'range';
    const min = +input.min || 0, max = input.max === '' ? 1 : +input.max, step = +input.step || 0.01;
    const host = document.createElement('div');
    host.className = 'gl-range';
    host.tabIndex = 0;
    host.setAttribute('role', 'slider');
    host.innerHTML = '<div class="gl-track"><div class="gl-fill"></div></div><span class="gl-knob"></span>';
    input.parentNode.insertBefore(host, input);
    host.appendChild(input);
    const fill = host.querySelector('.gl-fill');
    const knob = host.querySelector('.gl-knob');
    const paint = () => {
      const p = max > min ? (+input.value - min) / (max - min) : 0;
      fill.style.width = (p * 100).toFixed(2) + '%';
      knob.style.left = (p * 100).toFixed(2) + '%';
      host.setAttribute('aria-valuenow', input.value);
    };
    paint();
    glass(host.querySelector('.gl-track'), { radius: 999, tintColor: '#dbe9ff', tint: 0.10, blur: 6, saturation: 1.3, borderAlpha: 0, outlineAlpha: 0 });
    const setFromX = (clientX) => {
      const r = host.getBoundingClientRect();
      let p = (clientX - r.left) / Math.max(1, r.width);
      p = Math.min(1, Math.max(0, p));
      let v = min + p * (max - min);
      v = Math.round(v / step) * step;
      const fixed = Math.min(max, Math.max(min, +v.toFixed(4)));
      if (+input.value === fixed) return;
      input.value = fixed;
      paint();
      D(input, 'input');
    };
    let down = false;
    host.addEventListener('pointerdown', (e) => {
      down = true;
      host.classList.add('dragging');
      try { host.setPointerCapture(e.pointerId); } catch (_) {}
      setFromX(e.clientX);
      e.preventDefault();
    });
    host.addEventListener('pointermove', (e) => { if (down) setFromX(e.clientX); });
    const up = () => { down = false; host.classList.remove('dragging'); };
    host.addEventListener('pointerup', up);
    host.addEventListener('pointercancel', up);
    host.addEventListener('keydown', (e) => {
      const k = step;
      if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') { input.value = Math.max(min, +input.value - k); paint(); D(input, 'input'); e.preventDefault(); }
      if (e.key === 'ArrowRight' || e.key === 'ArrowUp') { input.value = Math.min(max, +input.value + k); paint(); D(input, 'input'); e.preventDefault(); }
    });
    input.addEventListener('input', paint);
    input.addEventListener('change', paint);
  }

  /* ---------- 下拉：换成玻璃分段控件（保留原生 select 供逻辑与测试使用） ---------- */
  function upgradeSelect(sel) {
    if (sel.dataset.gl || sel.tagName !== 'SELECT') return;
    sel.dataset.gl = 'seg';
    const opts = [...sel.options];
    const seg = document.createElement('div');
    seg.className = 'gl-seg';
    seg.setAttribute('role', 'tablist');
    seg.tabIndex = 0;
    const thumb = document.createElement('span');
    thumb.className = 'gl-thumb';
    seg.appendChild(thumb);
    const btns = opts.map((o) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'gl-opt';
      b.dataset.v = o.value;
      b.textContent = o.textContent.replace(/（.*?）/g, '').trim();
      b.title = o.textContent;
      b.setAttribute('role', 'tab');
      seg.appendChild(b);
      return b;
    });
    sel.parentNode.insertBefore(seg, sel.nextSibling);
    sel.classList.add('lg-native');
    let idx = Math.max(0, opts.findIndex((o) => o.value === sel.value));
    const paint = (animate) => {
      idx = Math.max(0, opts.findIndex((o) => o.value === sel.value));
      btns.forEach((b, i) => b.setAttribute('aria-selected', i === idx ? 'true' : 'false'));
      const b = btns[idx];
      if (!b) return;
      thumb.style.width = b.offsetWidth + 'px';
      thumb.style.transform = 'translateX(' + (b.offsetLeft - 4) + 'px)';
      thumb.style.transitionDuration = animate === false ? '0s' : '';
    };
    const set = (v, silent) => {
      if (sel.value === v) return;
      sel.value = v;
      paint();
      if (!silent) D(sel, 'change');
    };
    paint(false);
    requestAnimationFrame(() => paint(false));
    glass(seg, { radius: 999, tintColor: '#e8f1ff', tint: 0.10, blur: 8, saturation: 1.4, borderAlpha: 0, outlineAlpha: 0 });
    btns.forEach((b) => b.addEventListener('click', (e) => { e.preventDefault(); e.stopPropagation(); set(b.dataset.v); }));
    sel.addEventListener('change', () => paint());
    seg.addEventListener('pointerdown', (e) => {
      if (e.target.closest('.gl-opt')) return;
      seg.classList.add('dragging');
      const r = seg.getBoundingClientRect();
      const step = r.width / opts.length;
      const i = Math.min(opts.length - 1, Math.max(0, Math.floor((e.clientX - r.left) / step)));
      set(opts[i].value);
    });
    const stop = () => seg.classList.remove('dragging');
    seg.addEventListener('pointerup', stop);
    seg.addEventListener('pointercancel', stop);
    seg.addEventListener('pointerleave', stop);
    seg.addEventListener('keydown', (e) => {
      if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return;
      e.preventDefault();
      const i = Math.min(opts.length - 1, Math.max(0, idx + (e.key === 'ArrowRight' ? 1 : -1)));
      set(opts[i].value);
    });
    window.addEventListener('resize', () => paint(false));
  }

  /* ---------- 主题胶囊：让滑块有玻璃高光（拖拽逻辑仍在 game.js） ---------- */
  function upgradeThemePick(pick) {
    if (pick.dataset.gl) return;
    pick.dataset.gl = 'theme';
    glass(pick, { radius: 999, tintColor: '#e8f1ff', tint: 0.08, blur: 8, saturation: 1.35, borderAlpha: 0, outlineAlpha: 0 });
  }

  const enhance = (root) => {
    const scope = root || document;
    scope.querySelectorAll('label.sw, label.gl-sw').forEach(upgradeSwitch);
    scope.querySelectorAll('input[type="range"]').forEach(upgradeRange);
    scope.querySelectorAll('select').forEach(upgradeSelect);
    const pick = scope.querySelector('#themePick');
    if (pick) upgradeThemePick(pick);
    if (window.__LG_SYNC__) window.__LG_SYNC__();
  };

  window.LGUI = { enhance };
})();
