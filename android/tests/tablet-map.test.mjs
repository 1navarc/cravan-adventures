import {chromium} from 'playwright';
import assert from 'node:assert/strict';
const base=process.env.TEST_BASE||'http://127.0.0.1:8766/';
const browser=await chromium.launch({headless:true});
try {
 const page=await browser.newPage();
 await page.goto(base+'android/tests/tablet-map-check.html');
 await page.getByRole('button',{name:'Run available-game map checks'}).click();
 await page.locator('#status[data-done="true"]').waitFor({timeout:120000});
 console.log(await page.locator('#results').innerText());
 assert.equal(await page.locator('#status').getAttribute('data-failures'),'0');
} finally {await browser.close();}
