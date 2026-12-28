import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const { SSO_TEST_USERNAME, SSO_TEST_PASSWORD } = process.env;
assert(SSO_TEST_USERNAME && SSO_TEST_PASSWORD, '请设置双应用测试账户');
const browser = await chromium.launch();
try {
  const origins = [
    process.env.SSO_TEST_APP_A_URL || 'http://localhost:10000',
    process.env.SSO_TEST_APP_B_URL || 'http://localhost:20000',
  ].map((url) => new URL(url).origin);
  for (const o of origins) {
    for (let i = 0; i < 40; i++) {
      if (
        await fetch(o)
          .then((r) => r.ok)
          .catch(() => false)
      ) {
        break;
      }
      await new Promise((r) => setTimeout(r, 400));
    }
  }
  for (const [first, second] of [origins, [...origins].reverse()]) {
    const ctx = await browser.newContext();
    ctx.setDefaultTimeout(30000);
    const a = await ctx.newPage(),
      b = await ctx.newPage();
    for (const p of [a, b]) {
      p.on('framenavigated', (f) => console.log(new URL(f.url()).pathname));
    }
    const anonymous = await ctx.request.get(first + '/api/session/status');
    assert.equal((await anonymous.json()).authenticated, false);
    assert.match(anonymous.headers()['cache-control'], /no-store/);
    assert.equal((await ctx.cookies(first)).length, 0);
    await a.goto(first + '/oauth2/authorization/keycloak');
    await a.fill('#username', SSO_TEST_USERNAME);
    await a.fill('#password', SSO_TEST_PASSWORD);
    await a.click('#kc-login');
    await a.waitForURL(first + '/home');
    await b.goto(second + '/oauth2/authorization/keycloak');
    await b.waitForURL(second + '/home');
    for (const o of origins) {
      const tab = await ctx.newPage();
      await tab.goto(o + '/home');
      const address = new URL(tab.url());
      const info = tab.locator('.info-card').filter({ has: tab.getByRole('heading', { name: '应用信息' }) });
      assert.equal(
        await info.locator('p').filter({ hasText: '域名:' }).locator('span').innerText(),
        address.hostname,
      );
      const port = address.port || (address.protocol === 'https:' ? '443' : '80');
      assert.equal(await info.locator('p').filter({ hasText: '端口:' }).locator('span').innerText(), port);
      console.log('PASS 应用信息', address.hostname, port);
      for (const visit of [() => tab.reload(), () => (o === first ? a : b).reload()]) {
        assert.equal(tab.url(), o + '/home');
        await visit();
        assert.equal(tab.url(), o + '/home');
        assert.equal((o === first ? a : b).url(), o + '/home');
        const status = await ctx.request.get(o + '/api/session/status', { maxRedirects: 0 });
        assert.equal(status.status(), 200);
        assert.equal((await status.json()).authenticated, true);
      }
      await tab.close();
    }
    await a.click('form[action="/logout"] button');
    await a.waitForURL(first + '/logout-success');
    const terminated = await ctx.request.get(second + '/api/session/status', {
      maxRedirects: 0,
    });
    assert.equal(terminated.status(), 302);
    assert.equal(new URL(terminated.headers().location, second).pathname, '/');
    for (const o of origins) {
      const status = await ctx.request.get(o + '/api/session/status');
      assert.equal(status.status(), 200);
      assert.equal((await status.json()).authenticated, false);
    }
    await b.reload();
    assert.notEqual(b.url(), second + '/home');
    console.log('PASS', first);
    await ctx.close();
  }
} finally {
  await browser.close();
}
