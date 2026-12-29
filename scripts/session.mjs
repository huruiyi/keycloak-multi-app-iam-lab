import assert from 'node:assert/strict';
import { chromium } from 'playwright';
import { readFileSync } from 'node:fs';
const browser = await chromium.launch();
try {
  for (const app of ['app-a', 'app-b']) {
    const context = await browser.newContext();
    context.setDefaultTimeout(5000);
    const url = 'https://' + app + '.test/';
    let status = 200;
    await context.route('**/*', (route) => {
      const path = new URL(route.request().url()).pathname;
      if (path === '/api/session/status' && status === 302) {
        return route.fulfill({ status, headers: { location: '/' } });
      }
      if (path === '/api/session/status') {
        return status === 0 ? route.abort() : route.fulfill({ status, json: { authenticated: true } });
      }
      if (path === '/session.js') {
        return route.fulfill({
          contentType: 'text/javascript',
          body: readFileSync('backend/' + app + '/src/main/resources/static/js/session.js'),
        });
      }
      return route.fulfill({ contentType: 'text/html', body: '<script src="/session.js"></script>' });
    });
    const a = await context.newPage(),
      b = await context.newPage();
    await a.goto(url + 'home');
    await b.goto(url + 'home');
    for (status of [200, 0, 503]) {
      await b.evaluate(() => checkAuthStatus());
      assert.equal(b.url(), url + 'home');
    }
    const request = b.waitForRequest('**/api/session/status');
    await b.evaluate(() => window.dispatchEvent(new Event('online')));
    await request;
    await a.evaluate(() => signalLogout());
    await b.waitForURL(url);
    status = 401;
    await a.evaluate(() => checkAuthStatus());
    await a.waitForURL(url);
    status = 302;
    await a.goto(url + 'home');
    await a.evaluate(() => checkAuthStatus());
    await a.waitForURL(url);
    await context.close();
  }
} finally {
  await browser.close();
}
