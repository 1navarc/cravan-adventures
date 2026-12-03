import {chromium} from 'playwright';
import assert from 'node:assert/strict';
const browser=await chromium.launch({headless:true});
try {
 const page=await browser.newPage();
 await page.goto((process.env.TEST_BASE||'http://127.0.0.1:8766/')+'android/tests/golden-crane-bridge-check.html');
 await page.getByRole('button',{name:'Check rope bridge'}).click();
 await page.locator('#status[data-done="true"]').waitFor({timeout:60000});
 console.log(await page.locator('#results').innerText());
 assert.equal(await page.locator('#status').getAttribute('data-failures'),'0');
} finally {await browser.close();}
