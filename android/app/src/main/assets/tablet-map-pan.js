(function () {
  'use strict';
  const grid = document.getElementById('mapgrid');
  if (!grid || grid.dataset.cravanPan) return;
  grid.dataset.cravanPan = 'true';
  const style = document.createElement('style');
  style.textContent = '#mapgrid .mapworld, #mapgrid .mapfar { transition: none !important; }'
    + '#mapgrid .mapsvg { touch-action: none; user-select: none; -webkit-user-select: none; cursor: grab; }'
    + '#mapgrid.dragging .mapsvg { cursor: grabbing; }';
  document.head.append(style);

  // Android WebView can drop masked SVG layers while compositing CSS transforms.
  // Keep the scenery, masks and trails in SVG's coordinate system, and move all
  // layers in the same animation frame. Retarget from the displayed position
  // when a held arrow sends another step before the previous one has finished.
  const layers = new Map();
  const duration = matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 260;
  let frame = 0;
  let drag = null, suppressClick = false;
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
      if (!duration || drag) state.current = state.target;
      paint(layer, state);
      if (state.current !== state.target) moving = true;
    }
    if (moving && !frame) frame = requestAnimationFrame(animate);
  }
  new MutationObserver(collect).observe(grid, {
    childList: true, subtree: true, attributes: true, attributeFilter: ['style']
  });
  function moveFinger(event) {
    if (!drag || event.pointerId !== drag.pointerId) return;
    const dx = event.clientX - drag.x, dy = event.clientY - drag.y;
    if (!drag.moved && Math.hypot(dx, dy) < 6) return;
    drag.moved = true;
    suppressClick = true;
    // Update the original game's position too, so its arrow buttons continue
    // from the finger's final position and keep the correct edge indicators.
    window.cravanMapPan.moveTo(drag.offset - dx / drag.scale);
    collect();
    event.preventDefault();
    event.stopPropagation();
  }
  function endDrag(event) {
    if (!drag || event.pointerId !== drag.pointerId) return;
    if (event.type === 'pointerup') moveFinger(event);
    suppressClick = drag.moved || event.type === 'pointercancel';
    const pointerId = drag.pointerId;
    drag = null;
    grid.classList.remove('dragging');
    if (grid.hasPointerCapture?.(pointerId)) grid.releasePointerCapture(pointerId);
    event.stopPropagation();
  }
  grid.addEventListener('pointerdown', event => {
    const bridge = window.cravanMapPan, svg = grid.querySelector('.mapsvg');
    if (!bridge || !svg || event.button !== 0 || event.isPrimary === false || drag
        || document.getElementById('map')?.hidden || event.target.closest('#mapL, #mapR')) return;
    const width = svg.getBoundingClientRect().width;
    if (!width) return;
    const front = layers.get(grid.querySelector('.mapworld'));
    suppressClick = false;
    drag = {pointerId:event.pointerId,x:event.clientX,y:event.clientY,
      offset:front ? -front.current : bridge.offset,
      scale:width / (svg.viewBox?.baseVal?.width || 1600),moved:false};
    grid.classList.add('dragging');
    try { grid.setPointerCapture(event.pointerId); } catch (_) { }
    // The stage's swipe-to-walk handler must not receive map gestures.
    event.stopPropagation();
  });
  grid.addEventListener('pointermove', moveFinger, {passive:false});
  grid.addEventListener('pointerup', endDrag);
  grid.addEventListener('pointercancel', endDrag);
  grid.addEventListener('lostpointercapture', endDrag);
  grid.addEventListener('click', event => {
    if (!suppressClick) return;
    suppressClick = false;
    event.preventDefault();
    event.stopImmediatePropagation();
  }, true);
  collect();
})();
