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
    @media (max-height: 600px) {
      .cravan-tablet .title h1 { font-size: 2.5em; }
      .cravan-tablet .puzzle-wrap { inset: 3% 4%; }
      .cravan-tablet .puzzle-info { font-size: .85em; }
      .cravan-tablet .puzzle-info button { min-height: 40px; }
      .cravan-tablet #panel.title-panel { padding-top: 2vh; padding-bottom: 2vh; }
    }
  `;
  document.head.append(style);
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
