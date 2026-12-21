import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const source = fs.readFileSync(new URL('../app/src/main/assets/audio-guard.js', import.meta.url), 'utf8');
function page() {
  class HTMLMediaElement extends EventTarget {
    paused = true; ended = false; error = null;
    play() { this.paused = false; return Promise.resolve(); }
    pause() { if (!this.paused) { this.paused = true; this.dispatchEvent(new Event('pause')); } }
  }
  class AudioContext { state = 'running'; suspend() { this.state = 'suspended'; return Promise.resolve(); } resume() { this.state = 'running'; return Promise.resolve(); } close() { this.state = 'closed'; return Promise.resolve(); } }
  const w = {HTMLMediaElement, AudioContext, DOMException, Promise, Set, Map}; w.window = w;
  vm.runInNewContext(source, w);
  return w;
}
test('sounds never added to the page stop in the background and return', async () => {
  const w = page(), music = new w.HTMLMediaElement(), off = new w.HTMLMediaElement(), context = new w.AudioContext();
  await music.play(); await off.play(); off.pause();
  w.cravanAudio.background(); w.cravanAudio.background();
  assert.equal(music.paused, true); assert.equal(context.state, 'suspended');
  w.cravanAudio.foreground();
  assert.equal(music.paused, false); assert.equal(off.paused, true); assert.equal(context.state, 'running');
});
test('a sound started while away waits, and its promise settles on return', async () => {
  const w = page(), voice = new w.HTMLMediaElement(); let started = false;
  w.cravanAudio.background();
  const promise = voice.play().then(() => { started = true; });
  await Promise.resolve();
  assert.equal(voice.paused, true); assert.equal(started, false);
  w.cravanAudio.foreground(); await promise;
  assert.equal(voice.paused, false);
});
test('a sound the game cancels while away does not come back', async () => {
  const w = page(), music = new w.HTMLMediaElement(); await music.play();
  w.cravanAudio.background(); music.pause(); w.cravanAudio.foreground();
  assert.equal(music.paused, true);
});
test('a context created or resumed while away stays silent until return', () => {
  const w = page(); w.cravanAudio.background();
  const context = new w.AudioContext(); context.resume();
  assert.equal(context.state, 'suspended');
  w.cravanAudio.foreground(); assert.equal(context.state, 'running');
});
