/* Runs before a game's own scripts. The games play music, ambience, voices and effects through
 * new Audio() objects that are never added to the page, plus an AudioContext, so the app cannot find
 * them with querySelectorAll('audio'). This keeps track of what is playing, so that everything can
 * stop when the app leaves the screen and carry on when it returns. */
(function () {
  'use strict';
  if (window.cravanAudio) return;
  const media = HTMLMediaElement.prototype, realPlay = media.play, realPause = media.pause;
  const playing = new Set(), held = new Map(), contexts = new Set(), wantResume = new Set();
  let background = false;
  function watch(el) {
    playing.add(el);
    if (el.__cravanWatched) return;
    el.__cravanWatched = true;
    ['ended', 'error', 'pause'].forEach(type => el.addEventListener(type, () => { if (!background && (type !== 'pause' || el.paused)) playing.delete(el); }));
  }
  media.play = function () {
    if (!background) { watch(this); return realPlay.call(this); }
    // Asked to start while away: wait. The game's promise settles once the sound really starts.
    return new Promise((resolve, reject) => {
      const waiting = held.get(this) || [];
      waiting.push({resolve, reject});
      held.set(this, waiting);
    });
  };
  media.pause = function () {
    playing.delete(this);
    const waiting = held.get(this);
    if (waiting) { held.delete(this); waiting.forEach(w => w.reject(new DOMException('Paused before playback started.', 'AbortError'))); }
    return realPause.call(this);
  };
  ['AudioContext', 'webkitAudioContext'].forEach(name => {
    const Real = window[name];
    if (!Real || Real.__cravan) return;
    const Tracked = class extends Real {
      constructor(...args) { super(...args); contexts.add(this); if (background) { wantResume.add(this); super.suspend(); } }
      resume() { if (background) { wantResume.add(this); return Promise.resolve(); } return super.resume(); }
      suspend() { wantResume.delete(this); return super.suspend(); }
      close() { contexts.delete(this); wantResume.delete(this); return super.close(); }
    };
    Tracked.__cravan = true;
    window[name] = Tracked;
  });
  window.cravanAudio = {
    background() {
      if (background) return;
      background = true;
      playing.forEach(el => { if (!el.ended && !el.error) { held.set(el, []); realPause.call(el); } });
      playing.clear();
      contexts.forEach(c => {
        if (c.state === 'closed') return;
        if (c.state === 'running') wantResume.add(c);
        AudioContext.prototype.__proto__.suspend.call(c).catch(() => {});
      });
    },
    foreground() {
      if (!background) return;
      background = false;
      wantResume.forEach(c => { if (c.state !== 'closed') c.resume().catch(() => {}); });
      wantResume.clear();
      const list = [...held];
      held.clear();
      list.forEach(([el, waiting]) => {
        watch(el);
        realPlay.call(el).then(() => waiting.forEach(w => w.resolve()), e => { playing.delete(el); waiting.forEach(w => w.reject(e)); });
      });
    }
  };
})();
