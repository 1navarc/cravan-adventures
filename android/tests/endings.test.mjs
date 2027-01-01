/* Needs android/tests/preview-server.py. An impatient player taps OK and walks into walls: the ending must still come,
   and a wrong answer must still wash them away. */
import {chromium} from 'playwright';
import assert from 'node:assert/strict';
const base=process.env.PREVIEW_URL||'http://127.0.0.1:8766';
const all=n=>Object.fromEntries(Array.from({length:n},(_,i)=>[i+1,1]));
const built={raft:1,wheel:1,lift:1,siphon:1,balloon:1};
const browser=await chromium.launch();
async function open(game,key,save){
  const page=await browser.newPage({viewport:{width:1280,height:800}});
  await page.addInitScript(([k,s])=>{localStorage.setItem(k,JSON.stringify({inv:{map:1},got:{map:1},said:{},...s}));},[key,save]);
  await page.goto(`${base}/tablet-pack/${game}/index.html?tv=1&tablet=1`);
  page.tap1=async(k,wait=350)=>{await page.evaluate(k=>document.dispatchEvent(new KeyboardEvent('keydown',{key:k,bubbles:true,cancelable:true})),k);await page.waitForTimeout(wait);};
  await page.waitForTimeout(300);await page.tap1('Enter',600);return page;
}
const shown=(p,s)=>p.evaluate(s=>{const e=document.querySelector(s);return !!e&&!e.hidden;},s);
for(const [game,key,save] of [['moon-rescue','moonrescue.save1',{cur:95,visits:all(94),flags:built}],['paper-peak','paperpeak.level1',{cur:95,visits:all(94),flags:built}],
  ['golden-crane','goldencrane.save1',{cur:95,visits:all(94),flags:{chase:1,take:1,escaped:1}}]]){
  const p=await open(game,key,save);
  assert(await shown(p,'#hint'),game+': the last page says what to press');
  await p.tap1('ArrowUp');let n=0;   /* up is a wall on all three last pages */while(!await shown(p,'#finale')&&n<12){await p.tap1('Enter');n++;}
  assert(n<12,game+': the ending never came');console.log(game,'ending after',n,'presses');await p.close();
}
for(const [game,key,wrong] of [['moon-rescue','moonrescue.save1','ArrowRight'],['paper-peak','paperpeak.level1',null]   /* its first answer is the wrong one */]){
  const p=await open(game,key,{cur:32,visits:all(40),flags:{raft:1},inv:{map:1,paddles:1,pole:1,gear:1}});
  await p.tap1('Enter',3200);if(wrong)await p.tap1(wrong,150);await p.tap1('Enter',500);await p.tap1('Enter',2500);
  assert.match(await p.evaluate(()=>document.querySelector('#where').textContent),/Page 23\b/,game+': a wrong answer must move the player');
  console.log(game,'wrong answer moves the player');await p.close();
}
await browser.close();
