import {chromium} from 'playwright';
import fs from 'node:fs/promises';
import assert from 'node:assert/strict';
const base=process.env.TEST_BASE||'http://127.0.0.1:8766/';
const out=process.env.TEST_OUTPUT||new URL('../../../screenshots/',import.meta.url).pathname;
await fs.mkdir(out,{recursive:true});
const catalog=JSON.parse(await fs.readFile(new URL('../../catalog.json',import.meta.url),'utf8'));
const browser=await chromium.launch({headless:true,args:['--autoplay-policy=no-user-gesture-required']});
const results=[];
try{
 for(const p of catalog.packs){
  const context=await browser.newContext({viewport:{width:1280,height:732},hasTouch:true});
  const page=await context.newPage(),errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  await page.addInitScript(()=>{window.PaperPeakApp={close(){window.testClosed=true;}};});
  await page.goto(base+'tablet?game='+p.id,{waitUntil:'load'});
  const frame=page.frames().find(f=>f.url().includes('/tablet-pack/'));
  assert(frame, 'Game frame should load');
  await page.screenshot({path:out+p.id+'-title.png'});
  const first=await frame.locator('button:visible').allTextContents();
  const press=async key=>{await page.locator('nav [data-key="'+key+'"]').click();};
  await press('Enter');
  await page.waitForTimeout(500);
  await press('Enter');
  await page.waitForTimeout(300);
  await press('ArrowRight');
  await page.waitForTimeout(500);
  await page.screenshot({path:out+p.id+'-play.png'});
  const details=await frame.evaluate(()=>({buttons:[...document.querySelectorAll('button')].filter(x=>x.getClientRects().length).slice(0,12).map(x=>x.textContent.trim()),saves:Object.keys(localStorage),back:typeof window.ppBack,bounds:[document.documentElement.scrollWidth,innerWidth],mode:window.AtlasGame?.mode||window.Moonglow?.mode}));
  assert.equal(details.back,'function',p.id+' must support Android Back');
  assert.deepEqual(errors,[],p.id+' should load without script errors');
  results.push({id:p.id,first,errors,...details});
  await context.close();
 }
 console.log(JSON.stringify(results,null,2));
 await fs.writeFile(out+'game-smoke-results.json',JSON.stringify(results,null,2));
}finally{await browser.close();}
