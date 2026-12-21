import { chromium } from 'playwright';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const targets = JSON.parse(readFileSync('frontend/targets.json', 'utf8'));
const browser = await chromium.launch();
try {
  const page = await browser.newPage();
  page.setDefaultTimeout(4000);
  for (const path of targets['roles.ts']) {
    await page.setContent(
      '<form class="row"><select name="target"><option value=""></option><option>alice</option></select><select name="role"><option value=""></option><option>admin</option></select><button name="grant"></button></form>',
    );
    await page.addScriptTag({ path });
    assert.ok(await page.locator('button').isDisabled());
    await page.selectOption('[name=target]', 'alice');
    await page.selectOption('[name=role]', 'admin');
    assert.ok(await page.locator('button').isEnabled());
    await page.selectOption('[name=target]', '');
    assert.ok(await page.locator('button').isDisabled());
    await page.goto('about:blank');
  }
  let status = 403;
  await page.route('**/*', (r) =>
    r.request().url().endsWith('/api')
      ? r.fulfill({ status, body: '' })
      : r.fulfill({
          contentType: 'text/html; charset=utf-8',
          body: '<meta name="csrf" content="fixture"><button id="logout"></button><dialog id="logout-options"><form></form></dialog><button id="cancel-logout"></button><div id="links"></div><div id="main">订单</div><dialog id="dialog"></dialog>',
        }),
  );
  await page.goto('https://lab.test/');
  await page.addScriptTag({ path: targets['ui.ts'][0] });
  await assert.rejects(
    page.evaluate(() => api('/api')),
    /权限/,
  );
  assert.equal(await page.innerText('#main'), '订单');
  status = 502;
  await assert.rejects(
    page.evaluate(() => api('/api')),
    /服务暂时不可用/,
  );
  status = 401;
  await assert.rejects(
    page.evaluate(() => api('/api')),
    /登录已过期/,
  );
  assert.match(await page.innerText('#main'), /登录已过期/);
  status = 200;
  await assert.rejects(
    page.evaluate(() => api('/api')),
    /登录已过期/,
  );
} finally {
  await browser.close();
}
