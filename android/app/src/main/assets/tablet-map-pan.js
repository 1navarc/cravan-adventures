(function () {
  'use strict';
  const grid = document.getElementById('mapgrid');
  if (!grid || grid.dataset.cravanPan) return;
  grid.dataset.cravanPan = 'true';
  const style = document.createElement('style');
  style.textContent = '#mapgrid .mapworld, #mapgrid .mapfar { transition: none !important; }';
  document.head.append(style);

  // Android WebView can drop masked SVG layers while compositing CSS transforms.
  // Keep the scenery, masks and trails in SVG's coordinate system, and move all
  // layers in the same animation frame. Retarget from the displayed position
  // when a held arrow sends another step before the previous one has finished.
  const layers = new Map();
  const duration = matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 260;
  let frame = 0;
  function paint(layer, state) {
    layer.setAttribute('transform', 'translate(' + state.current.toFixed(3) + ' 0)');
  }
  function animate(now) {
    frame = 0;
    let moving = false;
    for (const [layer, state] of layers) {
      if (!grid.contains(layer)) { layers.delete(layer); continue; }
      if (state.current === state.target) continue;
      const progress = duration ? Math.min(1, Math.max(0, (now - state.start) / duration)) : 1;
      state.current = progress === 1 ? state.target
        : state.from + (state.target - state.from) * (1 - Math.pow(1 - progress, 3));
      paint(layer, state);
      if (progress < 1) moving = true;
    }
    if (moving) frame = requestAnimationFrame(animate);
  }
  function collect() {
    const now = performance.now();
    let moving = false;
    for (const layer of layers.keys()) if (!grid.contains(layer)) layers.delete(layer);
    for (const layer of grid.querySelectorAll('.mapworld, .mapfar')) {
      const match = layer.style.transform.match(/^translate\(\s*(-?[\d.]+)px\s*,\s*0(?:px)?\s*\)$/);
      if (!match) continue;
      const target = Number(match[1]);
      if (!Number.isFinite(target)) continue;
      let state = layers.get(layer);
      if (!state) {
        state = {current: target, from: target, target, start: now};
        layers.set(layer, state);
      } else if (state.target !== target) {
        state.from = state.current;
        state.target = target;
        state.start = now;
      }
      // Mutation observers run before paint, so CSS never moves these SVG groups.
      layer.style.removeProperty('transform');
      if (!duration) state.current = state.target;
      paint(layer, state);
      if (state.current !== state.target) moving = true;
    }
    if (moving && !frame) frame = requestAnimationFrame(animate);
  }
  new MutationObserver(collect).observe(grid, {
    childList: true, subtree: true, attributes: true, attributeFilter: ['style']
  });
  collect();
})();
