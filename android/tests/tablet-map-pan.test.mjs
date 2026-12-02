import {Window} from 'happy-dom';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const script=fs.readFileSync(new URL('../app/src/main/assets/tablet-map-pan.js',import.meta.url),'utf8');
function fixture(reduced=false) {
 const w=new Window(),callbacks=new Map();let time=0,next=0;
 w.performance.now=()=>time;w.matchMedia=()=>({matches:reduced});
 w.requestAnimationFrame=callback=>{callbacks.set(++next,callback);return next;};
 w.document.body.innerHTML='<div id="mapgrid"><svg><g class="mapworld" style="transform:translate(0px,0)"><image href="map.webp"/></g><g class="mapfar" style="transform:translate(0px,0)"></g><g class="mapworld" style="transform:translate(0px,0)"></g></svg></div>';
 w.eval(script);
 const groups=()=>[...w.document.querySelectorAll('.mapworld,.mapfar')];
 const positions=()=>groups().map(g=>Number(g.getAttribute('transform').match(/translate\(([-\d.]+)/)[1]));
 const flush=()=>w.happyDOM.waitUntilComplete();
 return {w,callbacks,groups,positions,flush,
  async pan(x){groups().forEach(g=>{g.style.transform=`translate(${g.classList.contains('mapfar')?x*.35:x}px,0)`;});await flush();},
  advance(ms){time+=ms;const pending=[...callbacks.values()];callbacks.clear();pending.forEach(f=>f(time));},
  close(){w.close();}};
}
test('map layers pan together, retarget smoothly and stop at either edge',async()=>{
 const f=fixture(),image=f.w.document.querySelector('image');await f.flush();
 assert.deepEqual(f.positions(),[0,0,0]);
 await f.pan(-600);f.advance(130);let [front,far,trail]=f.positions();
 assert(front<0&&front>-600);assert.equal(front,trail);assert(Math.abs(far-front*.35)<.002);
 const halfway=front;await f.pan(-1200);assert.equal(f.positions()[0],halfway,'Repeat must continue from current displayed position');
 f.advance(130);assert(f.positions()[0]<halfway);f.advance(130);
 assert.deepEqual(f.positions(),[-1200,-420,-1200]);assert.equal(f.callbacks.size,0);
 await f.pan(0);f.advance(130);assert(f.positions()[0]>-1200&&f.positions()[0]<0);f.advance(130);
 assert.deepEqual(f.positions(),[0,0,0]);assert.equal(f.callbacks.size,0);
 assert(f.groups().every(g=>g.style.transform===''),'CSS must not animate masked SVG layers');
 assert.equal(f.w.document.querySelector('image'),image,'Panning keeps artwork nodes intact');f.close();
});
test('changing map regions during motion initializes new layers and retires old ones',async()=>{
 const f=fixture();await f.flush();await f.pan(-600);f.advance(100);
 const old=f.groups()[0],before=old.getAttribute('transform');
 f.w.document.querySelector('svg').innerHTML='<g class="mapworld" style="transform:translate(-800px,0)"></g>';
 await f.flush();f.advance(300);
 assert.deepEqual(f.positions(),[-800]);assert.equal(old.getAttribute('transform'),before);assert.equal(f.callbacks.size,0);f.close();
});
test('reduced motion moves directly without starting animation frames',async()=>{
 const f=fixture(true);await f.flush();await f.pan(-1460);
 assert.deepEqual(f.positions(),[-1460,-511,-1460]);assert.equal(f.callbacks.size,0);f.close();
});
