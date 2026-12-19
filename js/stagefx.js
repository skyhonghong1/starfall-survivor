(() => {
  const ids = ['menu','select','shop','levelup','paused','result'];
  for (const id of ids) {
    const el = document.getElementById(id);
    if (!el || el.querySelector(':scope > .stagefx')) continue;
    const box = document.createElement('div');
    box.className = 'stagefx';
    box.setAttribute('aria-hidden', 'true');
    box.innerHTML = '<i class="g1"></i><i class="g2"></i><i class="g3"></i><i class="g4"></i><i class="g5"></i><i class="g6"></i>';
    el.insertBefore(box, el.firstChild);
  }
})();
