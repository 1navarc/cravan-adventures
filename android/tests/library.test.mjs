import {Window} from 'happy-dom';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const root=new URL('../app/src/main/assets/library/',import.meta.url);
const catalog=JSON.parse(fs.readFileSync(new URL('catalog.json',root),'utf8'));
function fixture({online=true,installed={'atlas':2},busy={}}={}) {
  const w=new Window({url:'http://localhost/'}),calls={played:[],removed:[],downloads:[],cancelled:[]};
  const native={};
  w.CravanApp={device:()=>'tablet',base:()=>'',coverUrl:()=>'',cached:()=>JSON.stringify(catalog),
    installed:()=>JSON.stringify({packs:installed,busy:Object.keys(busy),free:2e9}),transfers:()=>JSON.stringify(busy),nativeGames:()=>JSON.stringify(native),importedGames:()=>'{}',
    refresh:()=>w.shelf.onCatalog(catalog,online),play:id=>calls.played.push(id),playNative:id=>calls.played.push(id),
    download:id=>{calls.downloads.push(id);busy[id]={done:0,total:0};},cancel:id=>calls.cancelled.push(id),
    remove:id=>{calls.removed.push(id);delete installed[id];},exit:()=>{calls.exited=true;}};
  w.document.write(fs.readFileSync(new URL('index.html',root),'utf8').replace(/<script[\s\S]*?<\/script>/g,''));
  Object.defineProperty(w.document,'currentScript',{value:{src:'http://localhost/rating.js'},configurable:true});
  w.eval(fs.readFileSync(new URL('rating.js',root),'utf8'));
  w.eval(fs.readFileSync(new URL('library.js',root),'utf8'));
  const button=(id,action)=>w.document.querySelector(`[data-id="${id}"][data-action="${action}"]`);
  return {w,calls,installed,busy,native,button,close:()=>{w.happyDOM.abort();w.close();}};
}
test('all seven adventures have individual download and play controls',()=>{
 const f=fixture();assert.equal(f.w.document.querySelectorAll('.card').length,7);
 f.button('atlas','play').click();assert.deepEqual(f.calls.played,['atlas']);
 f.button('moonglow','download').click();assert.deepEqual(f.calls.downloads,['moonglow']);
 assert(f.button('moonglow','cancel'));assert(!f.button('moonglow','play'));f.close();
});
test('removal is confirmed, and keeps progress and local ratings',()=>{
 const f=fixture();f.w.localStorage.setItem('atlas.save','journey');f.w.localStorage.setItem('cravan.rating.atlas','5');
 f.button('atlas','remove').click();assert.equal(f.w.document.getElementById('veil').hidden,false);
 assert.equal(f.w.document.activeElement.id,'keep');f.w.shelf.back();assert.equal(f.calls.removed.length,0);
 f.button('atlas','remove').click();f.w.document.getElementById('remove').click();
 assert.deepEqual(f.calls.removed,['atlas']);assert.equal(f.w.localStorage.getItem('atlas.save'),'journey');
 assert.equal(f.w.CravanRating.read('atlas'),5);assert(f.button('atlas','download'));f.close();
});
test('downloads keep focus during progress, survive returning to the library, and allow cancellation',()=>{
 const f=fixture();f.button('paper-peak','download').click();const cancel=f.button('paper-peak','cancel');cancel.focus();
 f.w.shelf.onProgress('paper-peak',5e6,10e6);assert.equal(f.w.document.activeElement,cancel);
 assert.equal(f.w.document.querySelector('[data-game="paper-peak"] progress').value,50);
 f.busy['paper-peak']={done:5e6,total:10e6};f.w.shelf.refreshState();assert(f.button('paper-peak','cancel'));
 f.button('paper-peak','cancel').click();assert.deepEqual(f.calls.cancelled,['paper-peak']);
 delete f.busy['paper-peak'];f.w.shelf.onCancelled('paper-peak');assert.equal(f.button('paper-peak','download').textContent,'Resume · up to 65 MB');
 f.installed['paper-peak']=8;f.w.shelf.onDone('paper-peak',8);assert(f.button('paper-peak','play'));f.close();
});
test('offline library still plays installed games and blocks new downloads',()=>{
 const f=fixture({online:false});assert(f.button('paper-peak','download').disabled);
 assert(!f.button('atlas','play').disabled);f.button('atlas','play').click();assert.deepEqual(f.calls.played,['atlas']);
 f.w.document.getElementById('downloaded').click();assert.equal(f.w.document.querySelectorAll('.card').length,1);
 assert(f.w.shelf.back());assert.equal(f.w.document.querySelectorAll('.card').length,7);f.close();
});
test('failed downloads can be retried; ratings can be saved or skipped',()=>{
 const f=fixture();f.button('atlas','rate').click();f.w.document.querySelector('[aria-label="4 stars"]').click();
 assert.equal(f.w.CravanRating.read('atlas'),4);f.button('moon-rescue','rate').click();assert(f.w.shelf.back());assert.equal(f.w.CravanRating.read('moon-rescue'),0);
 f.button('moonglow','download').click();delete f.busy.moonglow;f.w.shelf.onError('moonglow','Connection interrupted.');
 assert(f.button('moonglow','download'));assert.match(f.w.document.querySelector('[data-game="moonglow"] .error').textContent,/interrupted/);f.close();
});
test('invalid remote catalog cannot inject markup or change pack paths',()=>{
 const f=fixture();const bad=structuredClone(catalog);bad.packs[0].title='<img src=x onerror=alert(1)>';
 bad.packs[1].path='../escape/';f.w.shelf.onCatalog(bad,true);
 assert.equal(f.w.document.querySelector('#title-paper-peak img'),null);assert.equal(f.w.document.querySelector('[data-game="moon-rescue"]'),null);
 f.w.shelf.onCatalog('not json',true);assert(f.button('paper-peak','download').disabled);f.close();
});
