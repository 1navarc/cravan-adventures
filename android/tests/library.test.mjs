import {Window} from 'happy-dom';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
const root=new URL('../app/src/main/assets/library/',import.meta.url);
const catalog=JSON.parse(fs.readFileSync(new URL('catalog.json',root),'utf8'));
function fixture({online=true,installed={'golden-crane':3},busy={},setup={started:true},cached=catalog,entitlements={configured:true,message:"Purchases ready",games:{"moon-rescue":{owned:true},"paper-peak":{owned:true}}}}={}) {
  const w=new Window({url:'http://localhost/'}),calls={played:[],removed:[],downloads:[],cancelled:[],purchases:[],restored:0};
  const native={};
  w.CravanApp={billing:()=>JSON.stringify(entitlements),buy:id=>calls.purchases.push(id),restorePurchases:()=>{calls.restored++;},device:()=>'tablet',base:()=>'',coverUrl:()=>'',cached:()=>JSON.stringify(cached),
    installed:()=>JSON.stringify({packs:installed,busy:Object.keys(busy),free:2e9}),transfers:()=>JSON.stringify(busy),nativeGames:()=>JSON.stringify(native),importedGames:()=>'{}',
    refresh:()=>w.shelf.onCatalog(catalog,online),play:id=>calls.played.push(id),playNative:id=>calls.played.push(id),
    offerDefault:()=>!setup.started&&installed['golden-crane']==null&&!busy['golden-crane'],declineDefault:()=>{setup.started=true;},
    downloadDefault:()=>{if(setup.started)return;setup.started=true;if(installed['golden-crane']!=null||busy['golden-crane'])return;calls.downloads.push('golden-crane');busy['golden-crane']={done:0,total:0};},
    download:id=>{calls.downloads.push(id);busy[id]={done:0,total:0};},cancel:id=>calls.cancelled.push(id),
    remove:id=>{calls.removed.push(id);delete installed[id];},exit:()=>{calls.exited=true;}};
  w.document.write(fs.readFileSync(new URL('index.html',root),'utf8').replace(/<script[\s\S]*?<\/script>/g,''));
  Object.defineProperty(w.document,'currentScript',{value:{src:'http://localhost/rating.js'},configurable:true});
  w.eval(fs.readFileSync(new URL('rating.js',root),'utf8'));
  w.eval(fs.readFileSync(new URL('library.js',root),'utf8'));
  const button=(id,action)=>w.document.querySelector(`[data-id="${id}"][data-action="${action}"]`);
  return {w,calls,installed,busy,native,button,entitlements,close:()=>{w.happyDOM.abort();w.close();}};
}
test('only the three ready adventures have individual controls',()=>{
 const f=fixture();assert.equal(f.w.document.querySelectorAll('.card').length,3);
 assert.deepEqual([...f.w.document.querySelectorAll('.card')].map(c=>c.dataset.game),['golden-crane','moon-rescue','paper-peak']);
 f.button('golden-crane','play').click();assert.deepEqual(f.calls.played,['golden-crane']);
 f.button('moon-rescue','download').click();assert.deepEqual(f.calls.downloads,['moon-rescue']);
 assert(f.button('moon-rescue','cancel'));assert(!f.button('moon-rescue','play'));f.close();
});
test('unready games stay hidden even with an old cached or refreshed catalog',()=>{
 const old=structuredClone(catalog);
 for(const id of ['lost-symphony','wild-signal','moonglow','atlas'])old.packs.push({...old.packs[0],id,path:'packs/'+id+'/'});
 const f=fixture({online:false,cached:old});
 f.w.shelf.onCatalog(old,false);
 assert.deepEqual([...f.w.document.querySelectorAll('.card')].map(c=>c.dataset.game),['golden-crane','moon-rescue','paper-peak']);
 f.w.shelf.onCatalog(old,true);assert.equal(f.w.document.querySelectorAll('.card').length,3);f.close();
});
test('first online visit asks before downloading Golden Crane, and cancelling survives reopening',()=>{
 const setup={started:false},f=fixture({online:false,installed:{},setup});
 assert.deepEqual(f.calls.downloads,[]);assert.equal(setup.started,false);
 assert.equal(f.w.document.getElementById('veil').hidden,true);
 f.w.shelf.onCatalog(catalog,true);assert.deepEqual(f.calls.downloads,[]);assert.equal(f.w.document.getElementById('veil').hidden,false);
 assert.match(f.w.document.getElementById('dialog-text').textContent,new RegExp(Math.ceil(catalog.packs.find(p=>p.id==='golden-crane').bytes/1048576)+' MB'));
 f.w.document.getElementById('remove').click();assert.deepEqual(f.calls.downloads,['golden-crane']);assert.deepEqual(f.calls.removed,[]);assert(f.button('golden-crane','cancel'));
 f.w.shelf.onCatalog(catalog,true);assert.equal(f.calls.downloads.length,1);
 f.button('golden-crane','cancel').click();delete f.busy['golden-crane'];f.w.shelf.onCancelled('golden-crane');
 f.w.shelf.onCatalog(catalog,true);assert.equal(f.calls.downloads.length,1);f.close();
 const reopened=fixture({installed:{},setup});assert.deepEqual(reopened.calls.downloads,[]);reopened.close();
});
test('Not now, or Back, declines the starter download for good and leaves its Download button',()=>{
 for(const answer of ['keep','back']){
  const setup={started:false},f=fixture({installed:{},setup});assert.equal(f.w.document.getElementById('veil').hidden,false);
  if(answer==='keep')f.w.document.getElementById('keep').click();else assert(f.w.shelf.back());
  assert.equal(setup.started,true);f.w.shelf.onCatalog(catalog,true);
  assert.equal(f.w.document.getElementById('veil').hidden,true);assert.deepEqual(f.calls.downloads,[]);
  f.button('golden-crane','download').click();assert.deepEqual(f.calls.downloads,['golden-crane']);f.close();
 }
});
test('an installed or deliberately removed starter game is not offered or downloaded again',()=>{
 const setup={started:false},f=fixture({setup});assert.deepEqual(f.calls.downloads,[]);assert.equal(f.w.document.getElementById('veil').hidden,true);setup.started=true;
 f.button('golden-crane','remove').click();f.w.document.getElementById('remove').click();
 f.w.shelf.onCatalog(catalog,true);assert.deepEqual(f.calls.downloads,[]);assert(f.button('golden-crane','download'));f.close();
});
test('removal is confirmed, and keeps progress and local ratings',()=>{
 const f=fixture();f.w.localStorage.setItem('goldencrane.save1','journey');f.w.localStorage.setItem('cravan.rating.golden-crane','5');
 f.button('golden-crane','remove').click();assert.equal(f.w.document.getElementById('veil').hidden,false);
 assert.equal(f.w.document.activeElement.id,'keep');f.w.shelf.back();assert.equal(f.calls.removed.length,0);
 f.button('golden-crane','remove').click();f.w.document.getElementById('remove').click();
 assert.deepEqual(f.calls.removed,['golden-crane']);assert.equal(f.w.localStorage.getItem('goldencrane.save1'),'journey');
 assert.equal(f.w.CravanRating.read('golden-crane'),5);assert(f.button('golden-crane','download'));f.close();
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
 assert(!f.button('golden-crane','play').disabled);f.button('golden-crane','play').click();assert.deepEqual(f.calls.played,['golden-crane']);
 f.w.document.getElementById('downloaded').click();assert.equal(f.w.document.querySelectorAll('.card').length,1);
 assert(f.w.shelf.back());assert.equal(f.w.document.querySelectorAll('.card').length,3);f.close();
});
test('failed downloads can be retried; ratings can be saved or skipped',()=>{
 const f=fixture();f.button('golden-crane','rate').click();f.w.document.querySelector('[aria-label="4 stars"]').click();
 assert.equal(f.w.CravanRating.read('golden-crane'),4);f.button('moon-rescue','rate').click();assert(f.w.shelf.back());assert.equal(f.w.CravanRating.read('moon-rescue'),0);
 f.button('moon-rescue','download').click();delete f.busy['moon-rescue'];f.w.shelf.onError('moon-rescue','Connection interrupted.');
 assert(f.button('moon-rescue','download'));assert.match(f.w.document.querySelector('[data-game="moon-rescue"] .error').textContent,/interrupted/);f.close();
});
test('invalid remote catalog cannot inject markup or change pack paths',()=>{
 const f=fixture();const bad=structuredClone(catalog);bad.packs[0].title='<img src=x onerror=alert(1)>';
 bad.packs[1].path='../escape/';f.w.shelf.onCatalog(bad,true);
 assert.equal(f.w.document.querySelector('#title-golden-crane img'),null);assert.equal(f.w.document.querySelector('[data-game="moon-rescue"]'),null);
 f.w.shelf.onCatalog('not json',true);assert(f.button('paper-peak','download').disabled);f.close();
});

function unowned(options={}) {
 return {configured:true,message:'Choose a game',games:{'moon-rescue':{owned:false,available:true,price:'$1.00'},'paper-peak':{owned:false,available:true,price:'$1.00'},...options}};
}
test('Golden Crane is free while paid games show an unlock, not a download',()=>{
 const f=fixture({installed:{},entitlements:unowned()});
 assert(f.button('golden-crane','download'));assert.equal(f.button('moon-rescue','download'),null);
 assert.match(f.button('moon-rescue','buy').textContent,/\$1\.00/);
 f.button('moon-rescue','buy').click();assert.deepEqual(f.calls.purchases,['moon-rescue']);assert.deepEqual(f.calls.downloads,[]);f.close();
});
test('payment completion unlocks download and remove/redownload never buys again',()=>{
 const f=fixture({installed:{},entitlements:unowned()});f.button('paper-peak','buy').click();
 f.entitlements.games['paper-peak'].owned=true;f.w.shelf.refreshState();
 assert.equal(f.button('paper-peak','buy'),null);f.button('paper-peak','download').click();
 delete f.busy['paper-peak'];f.installed['paper-peak']=9;f.w.shelf.onDone('paper-peak',9);
 f.button('paper-peak','remove').click();assert.match(f.w.document.getElementById('dialog-text').textContent,/no extra charge/);f.w.document.getElementById('remove').click();
 f.button('paper-peak','download').click();assert.deepEqual(f.calls.purchases,['paper-peak']);assert.deepEqual(f.calls.downloads,['paper-peak','paper-peak']);f.close();
});
test('pending payments cannot buy, download, or play already-present files',()=>{
 const f=fixture({installed:{'moon-rescue':7},entitlements:unowned({'moon-rescue':{pending:true,owned:false,available:true,price:'$1.00'}})});
 assert(f.button('moon-rescue','pending').disabled);assert.equal(f.button('moon-rescue','play'),null);assert.equal(f.button('moon-rescue','download'),null);assert.equal(f.button('moon-rescue','buy'),null);f.close();
});
test('unconfigured or missing billing fails closed for paid games and leaves Golden Crane free',()=>{
 const f=fixture({entitlements:{configured:false,games:{}}});assert(f.button('moon-rescue','unavailable').disabled);assert(f.button('golden-crane','play'));
 delete f.w.CravanApp.billing;f.w.shelf.refreshState();assert(f.button('paper-peak','unavailable').disabled);assert.equal(f.button('moon-rescue','download'),null);f.close();
});
test('restore is explicit, offline owned games play, and revoked access stops play/download',()=>{
 const f=fixture({online:false,installed:{'paper-peak':9}});f.button('paper-peak','play').click();assert.deepEqual(f.calls.played,['paper-peak']);
 f.w.document.getElementById('restore-purchases').click();assert.equal(f.calls.restored,1);
 f.entitlements.games['paper-peak']={owned:false,available:false};f.w.shelf.refreshState();assert.equal(f.button('paper-peak','play'),null);assert.equal(f.button('paper-peak','download'),null);assert(f.button('paper-peak','remove'));f.close();
});
test('localized Play prices are escaped and used instead of the planned USD price',()=>{
 const f=fixture({entitlements:unowned({'paper-peak':{owned:false,available:true,price:'€1,09 <img>'}})});
 assert.equal(f.button('paper-peak','buy').textContent,'Unlock · €1,09 <img>');assert.equal(f.button('paper-peak','buy').querySelector('img'),null);f.close();
});

test('an expired unacknowledged receipt requires restoration before play',()=>{
 const f=fixture({installed:{'moon-rescue':7},entitlements:unowned({'moon-rescue':{owned:true,expiresAt:Date.now()-1,available:true,price:'$1.00'}})});
 assert.equal(f.button('moon-rescue','play'),null);assert.equal(f.button('moon-rescue','download'),null);assert.equal(f.button('moon-rescue','buy'),null);f.close();
});
const nothingBought=()=>({configured:true,message:'Ready',games:{'moon-rescue':{owned:false,available:true,price:'$1.00'},'paper-peak':{owned:false,available:true,price:'$1.00'}}});
function withCode(f,held,until){f.asked=0;f.w.CravanApp.access=()=>JSON.stringify({held,until});f.w.CravanApp.accessCode=()=>{f.asked++;};f.w.shelf.refreshState();return f;}
test('the access code button is always visible, and by itself opens nothing',()=>{
 const f=withCode(fixture({entitlements:nothingBought()}),false,0),b=f.w.document.getElementById('access-code');
 assert.equal(b.hidden,false);assert.equal(b.textContent,'Have an access code?');b.click();assert.equal(f.asked,1);
 for(const id of ['moon-rescue','paper-peak']){assert(f.button(id,'buy'));assert(!f.button(id,'download'));assert(!f.button(id,'play'));}
 f.close();
});
test('a current access code opens both paid games without a purchase, and says so',()=>{
 const f=withCode(fixture({entitlements:nothingBought(),installed:{'paper-peak':99}}),true,Date.now()+1e6);
 assert(!f.button('moon-rescue','buy'));f.button('moon-rescue','download').click();assert.deepEqual(f.calls.downloads,['moon-rescue']);
 f.button('paper-peak','play').click();assert.deepEqual(f.calls.played,['paper-peak']);assert.deepEqual(f.calls.purchases,[]);
 assert.match(f.w.document.querySelector('[data-game="paper-peak"] .price').textContent,/Open with an access code/);
 assert.equal(f.w.document.getElementById('access-code').textContent,'Access code is on');f.close();
});
test('an access code that ended or needs a check closes unpaid games but never bought ones',()=>{
 const bill=nothingBought();bill.games['paper-peak']={owned:true};
 const f=withCode(fixture({entitlements:bill,installed:{'moon-rescue':99,'paper-peak':99}}),true,Date.now()-1);
 assert(!f.button('moon-rescue','play'));assert(f.button('moon-rescue','buy'));assert(f.button('paper-peak','play'));
 assert.match(f.w.document.getElementById('billing-status').textContent,/check your access code/);
 withCode(f,false,0);assert(!f.button('moon-rescue','play'));f.button('paper-peak','play').click();assert.deepEqual(f.calls.played,['paper-peak']);
 assert.match(f.w.document.querySelector('[data-game="paper-peak"] .price').textContent,/Purchased/);f.close();
});
test('Restore purchases still works while an access code is on, and an older app without codes hides the button',()=>{
 const f=withCode(fixture({entitlements:nothingBought()}),true,Date.now()+1e6);f.w.document.getElementById('restore-purchases').click();assert.equal(f.calls.restored,1);f.close();
 const old=fixture();assert.equal(old.w.document.getElementById('access-code').hidden,true);old.close();
});
/* jsdom has no layout, so each button and card is given the place it has on a 960x540 TV: two cards above, one below */
function onTv(f){
 const cards={'golden-crane':[40,100],'moon-rescue':[500,100],'paper-peak':[40,500]},at=(x,y,w,h)=>({left:x,top:y,width:w,height:h,right:x+w,bottom:y+h});
 for(const id in cards){const c=f.w.document.querySelector('[data-game="'+id+'"]'),[x,y]=cards[id];c.getBoundingClientRect=()=>at(x,y,420,360);
  [...c.querySelectorAll('button')].forEach((b,i)=>{b.getBoundingClientRect=()=>at(x+10+i*130,y+300,120,48);});}
 f.w.Element.prototype.getClientRects=function(){return [1];};
 return f;
}
const arrow=(f,key)=>f.w.document.dispatchEvent(new f.w.KeyboardEvent('keydown',{key,bubbles:true,cancelable:true}));
test('on a TV, Right never jumps from the last game up to another row',()=>{
 const f=onTv(fixture({entitlements:nothingBought()})),last=[...f.w.document.querySelectorAll('[data-game="paper-peak"] button')].pop();
 last.focus();arrow(f,'ArrowRight');assert.equal(f.w.document.activeElement,last);
 const top=[...f.w.document.querySelectorAll('[data-game="golden-crane"] button')].pop();top.focus();arrow(f,'ArrowRight');
 assert(f.w.document.activeElement.closest('[data-game="moon-rescue"]'));f.close();
});
