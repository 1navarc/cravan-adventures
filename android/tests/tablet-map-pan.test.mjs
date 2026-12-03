import {Window} from 'happy-dom';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const script=fs.readFileSync(new URL('../app/src/main/assets/tablet-map-pan.js',import.meta.url),'utf8');
function fixture(reduced=false) {
 const w=new Window(),callbacks=new Map();let time=0,next=0,offset=0;
 w.performance.now=()=>time;w.matchMedia=()=>({matches:reduced});
 w.requestAnimationFrame=callback=>{callbacks.set(++next,callback);return next;};
 w.document.body.innerHTML='<div id="map"><div id="mapgrid"><svg class="mapsvg" viewBox="0 0 1600 860"><g class="mapworld" style="transform:translate(0px,0)"><image href="map.webp"/></g><g class="mapfar" style="transform:translate(0px,0)"></g><g class="mapworld" style="transform:translate(0px,0)"></g></svg></div></div>';
 w.document.querySelector('svg').getBoundingClientRect=()=>({width:800});
 w.eval(script);
 const groups=()=>[...w.document.querySelectorAll('.mapworld,.mapfar')];
 w.cravanMapPan={get offset(){return offset;},max:1460,moveTo(value){offset=Math.max(0,Math.min(1460,value));groups().forEach(g=>{g.style.transform=`translate(${-offset*(g.classList.contains('mapfar')?.35:1)}px,0)`;});return true;}};
 const positions=()=>groups().map(g=>Number(g.getAttribute('transform').match(/translate\(([-\d.]+)/)[1]));
 const flush=()=>w.happyDOM.waitUntilComplete();
 return {w,callbacks,groups,positions,flush,
  async pan(x){offset=-x;groups().forEach(g=>{g.style.transform=`translate(${g.classList.contains('mapfar')?x*.35:x}px,0)`;});await flush();},
  pointer(type,x,y=150){w.document.querySelector('svg').dispatchEvent(new w.PointerEvent(type,{pointerId:1,isPrimary:true,button:0,clientX:x,clientY:y,bubbles:true,cancelable:true}));},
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
test('finger dragging follows the pointer, keeps arrows in sync, and does not close or walk',async()=>{
 const f=fixture();await f.flush();let closed=0,walked=0;
 f.w.document.getElementById('map').addEventListener('click',()=>closed++);
 f.w.document.body.addEventListener('pointerup',()=>walked++);
 f.pointer('pointerdown',400);f.pointer('pointermove',200);
 assert.equal(f.w.cravanMapPan.offset,400);assert.deepEqual(f.positions(),[-400,-140,-400]);
 f.pointer('pointerup',200);f.w.document.querySelector('svg').dispatchEvent(new f.w.MouseEvent('click',{bubbles:true,cancelable:true}));
 assert.equal(closed,0);assert.equal(walked,0);
 f.w.cravanMapPan.moveTo(f.w.cravanMapPan.offset+600);await f.flush();f.advance(260);
 assert.deepEqual(f.positions(),[-1000,-350,-1000]);
 f.pointer('pointerdown',200);f.pointer('pointermove',400);f.pointer('pointerup',400);
 assert.equal(f.w.cravanMapPan.offset,600);assert.deepEqual(f.positions(),[-600,-210,-600]);
 f.pointer('pointerdown',300);f.pointer('pointerup',300);f.w.document.querySelector('svg').dispatchEvent(new f.w.MouseEvent('click',{bubbles:true,cancelable:true}));
 assert.equal(closed,1,'A new normal tap still reaches the map');f.close();
});
test('dragging stops at map edges and cancellation ends the gesture',async()=>{
 const f=fixture();await f.flush();f.pointer('pointerdown',400);f.pointer('pointermove',-2000);
 assert.equal(f.w.cravanMapPan.offset,1460);f.pointer('pointermove',2000);assert.equal(f.w.cravanMapPan.offset,0);
 f.pointer('pointercancel',2000);f.pointer('pointermove',-2000);assert.equal(f.w.cravanMapPan.offset,0);
 assert.equal(f.w.document.getElementById('mapgrid').classList.contains('dragging'),false);f.close();
});
