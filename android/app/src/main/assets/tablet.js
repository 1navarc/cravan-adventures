(function () {
  'use strict';
  if (document.getElementById('cravan-tablet-style')) return;
  document.documentElement.classList.add('cravan-tablet');
  const style = document.createElement('style');
  style.id = 'cravan-tablet-style';
  style.textContent = `
    html.cravan-tablet { -webkit-text-size-adjust: 100%; }
    .cravan-tablet button { touch-action: manipulation; }
    .cravan-tablet .menu, .cravan-tablet #panel { overscroll-behavior: contain; }
    .cravan-tablet #speech { cursor: pointer; }
    /* The native corner pad replaces the older packs' scattered movement buttons. */
    .cravan-tablet #hud > .arrow, .cravan-tablet #hud > #ok,
    .cravan-tablet #hud > #mapbtn { display: none !important; }
    /* Squarer phones keep the controls over the picture's bottom corners, so the pack label moves up
       and speech stays in the clear space between them. */
    .cravan-corners .pack { bottom: auto; top: calc(3% + 3em); }
    .cravan-corners .sub { max-width: calc(100vw - 344px); bottom: 4%; }
    @media (max-height: 600px) {
      .cravan-tablet .title h1 { font-size: 2.5em; }
      .cravan-tablet .puzzle-wrap { inset: 3% 4%; }
      .cravan-tablet .puzzle-info { font-size: .85em; }
      .cravan-tablet .puzzle-info button { min-height: 40px; }
      .cravan-tablet #panel.title-panel { padding-top: 2vh; padding-bottom: 2vh; }
    }
  `;
  document.head.append(style);
  // Open each adventure's actual map, without advancing dialogue or opening its general menu.
  window.cravanOpenMap = function () {
    const atlas = window.AtlasGame;
    if (atlas) {
      if (atlas.mode === 'title') return 'start';
      if (atlas.mode === 'map') return 'opened';
      if (atlas.busy || document.querySelector('#speech.show') ||
          !['explore', 'puzzle', 'menu', 'settings', 'journal'].includes(atlas.mode)) return 'busy';
      // Capture the game's own return mode so a map opened during a puzzle returns to that puzzle.
      if (atlas.mode === 'explore' || atlas.mode === 'puzzle') atlas.openMenu();
      atlas.openMap(Math.floor(atlas.state.room / 20));
      return atlas.mode === 'map' ? 'opened' : 'busy';
    }
    const moonglow = window.Moonglow;
    if (moonglow) {
      if (moonglow.mode === 'title') return 'start';
      if (moonglow.mode === 'map') return 'opened';
      if (!['explore', 'menu', 'mapRoom'].includes(moonglow.mode)) return 'busy';
      moonglow.action('map');
      return moonglow.mode === 'map' ? 'opened' : 'busy';
    }
    const map = document.getElementById('map'), button = document.getElementById('mapbtn');
    if (!map || !button) return 'loading';
    const start = document.getElementById('start');
    if (start && !start.hidden) return 'start';
    if (!map.hidden) return 'opened';
    if (button.disabled) return 'busy';
    // Wild Signal hides this legacy button even after its map is collected.
    // The game's click handler still enforces its own unlock and scene rules.
    button.click();
    return !map.hidden ? 'opened' : button.hidden ? 'locked' : 'busy';
  };
  // Atlas dialogue is keyboard-only in the original pack. Tapping it now continues too.
  const speech = document.getElementById('speech');
  if (speech && window.AtlasGame) speech.addEventListener('click', () => {
    document.dispatchEvent(new KeyboardEvent('keydown', {key:'Enter', bubbles:true, cancelable:true}));
  });
  // The original ratings are shared by the TV packs; keep their wording accurate on a tablet.
  const observer = new MutationObserver(() => {
    document.querySelectorAll('[role="dialog"] p').forEach(p => {
      if (p.textContent === 'Choose 1–5 stars. Your rating stays on this TV.')
        p.textContent = 'Choose 1–5 stars. Your rating stays on this device.';
    });
  });
  observer.observe(document.documentElement, {childList:true, subtree:true});
})();
