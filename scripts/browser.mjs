import { chromium } from 'playwright';
import assert from 'node:assert/strict';

const chapter = Number(process.argv[2]);
assert.ok(Number.isInteger(chapter) && chapter >= 1 && chapter <= 18, '请指定 1 至 18 章');
const writes = process.argv.includes('--write-fixtures');
async function checkTabs(page, origin, username, subject) {
  const tab = await page.context().newPage();
  try {
    const target = new URL(page.url());
    assert.equal(target.origin, origin);
    const path = chapter === 8 && origin.endsWith('18803') ? '/admin/policy?id=1' : '/api/me';
    for (const go of [() => tab.goto(target.href), () => tab.reload(), () => page.reload()]) {
      await go();
      for (const current of [page, tab]) {
        assert.equal(new URL(current.url()).origin, origin);
        assert.equal(new URL(current.url()).pathname, target.pathname);
        assert.equal(await current.locator('input[type=password]').count(), 0);
      }
      const response = await tab.request.get(origin + path, { maxRedirects: 0 });
      assert.equal(response.status(), 200);
      const model = await response.json();
      if (path === '/api/me') {
        assert.equal(model.username, username);
        if (subject) {
          assert.equal(model.subject, subject);
        }
      } else {
        await tab.getByText('北辰科技', { exact: true }).first().waitFor({ state: 'attached' });
      }
    }
    console.log('PASS', origin, '双标签和刷新');
  } finally {
    await tab.close();
  }
}
const browser = await chromium.launch();
try {
  if (chapter >= 9) {
    const base = 31000 + chapter * 10;
    const ctx = await browser.newContext();
    ctx.setDefaultTimeout(35000);
    const page = await ctx.newPage();
    const center = 'http://localhost:' + (base + 3);
    await page.goto(center);
    await page.fill('#username', 'iam-admin');
    await page.fill('#password', 'iam-admin');
    await page.click('#kc-login');
    await page.waitForURL((url) => url.origin === center);
    await page.locator('a[href="/governance"]').click();
    await page
      .locator('#stage')
      .filter({ hasText: 'CH' + String(chapter).padStart(2, '0') })
      .waitFor();
    const response = await ctx.request.get(center + '/governance/overview?tenant=1&app=erp');
    assert.equal(response.status(), 200);
    const data = await response.json();
    assert.equal(data.stage, chapter);
    assert.equal(data.manager, true);
    for (const port of [base + 1, base + 2]) {
      const origin = 'http://localhost:' + port;
      await page.goto(origin);
      await page.locator('#docs').waitFor();
      await checkTabs(page, origin, 'iam-admin');
    }
    console.log('PASS CH' + chapter + ' 治理功能与单点登录');
  } else if (chapter <= 2) {
    const ctx = await browser.newContext();
    ctx.setDefaultTimeout(35000);
    for (const port of chapter === 1 ? [18101] : [18201, 18202]) {
      const origin = 'http://localhost:' + port;
      const page = await ctx.newPage();
      await page.goto(origin);
      await page.fill('[name=username]', 'zhangsan');
      await page.fill('[name=password]', 'zhangsan');
      await page.click('button[type=submit]');
      console.log(page.url());
      assert.equal(new URL(page.url()).pathname, '/');
      let get = async (url) => {
        let res = await ctx.request.get(origin + url);
        assert.equal(res.status(), 200);
        return res.json();
      };
      const user = await get('/api/me');
      assert.equal(user.username, 'zhangsan');
      await checkTabs(page, origin, user.username);
      if (writes) {
        let before = await get('/api/records');
        const token = await page.locator('input[name="_csrf"]').first().inputValue();
        const post = async (url) =>
          (
            await ctx.request.post(origin + url, {
              form: { _csrf: token },
              maxRedirects: 0,
            })
          ).status();
        assert.equal(await post('/records/demo'), 302);
        let records = await get('/api/records');
        assert.equal(records.length, before.length + 1);
        let id = records.find((r) => !before.some((b) => b.id === r.id)).id;
        for (let i = 0; i < 2; i++) {
          assert.equal(await post('/records/' + id + '/approve'), 302);
        }
        assert.equal((await get('/api/records')).find((r) => r.id === id).status, 'APPROVED');
      }
      assert.equal(
        (
          await ctx.request.post(origin + '/logout', {
            form: {
              _csrf: await page.locator('input[name=_csrf]').first().inputValue(),
            },
            maxRedirects: 0,
          })
        ).status(),
        302,
      );
      console.log('PASS', port);
    }
  } else if (chapter === 3) {
    const appA = 'http://localhost:18301';
    const appB = 'http://localhost:18302';
    for (const [first, second] of [
      [appA, appB],
      [appB, appA],
    ]) {
      const ctx = await browser.newContext();
      try {
        const page = await ctx.newPage();
        await page.goto(first);
        await page.fill('#username', 'zhangsan');
        await page.fill('#password', 'zhangsan');
        await page.click('#kc-login');
        await page.waitForURL((url) => url.origin === first && url.pathname === '/');
        const me = await ctx.request.get(first + '/api/me', { maxRedirects: 0 });
        assert.equal(me.status(), 200);
        const { subject, username } = await me.json();
        assert.equal(username, 'zhangsan');
        assert.ok(subject);
        await checkTabs(page, first, username, subject);

        const peer = await ctx.newPage();
        await peer.goto(second);
        await peer.waitForURL((url) => url.origin === second && url.pathname === '/');
        await checkTabs(peer, second, username, subject);
        await peer.getByRole('button', { name: '单点登出' }).click();
        await peer.waitForURL(second + '/signed-out');
        for (const origin of [first, second]) {
          const response = await ctx.request.get(origin + '/api/me', { maxRedirects: 0 });
          assert.equal(response.status(), 302);
        }
        await page.reload();
        await page.locator('#kc-login').waitFor();
        assert.equal(new URL(page.url()).origin, 'http://localhost:18300');
        console.log('PASS SSO', first, '→', second, '；SLO', second, '→', first);
      } finally {
        await ctx.close();
      }
    }
  } else if (chapter < 8) {
    const i = chapter;
    const ctx = await browser.newContext();
    ctx.setDefaultTimeout(35000);
    let subject;
    for (const n of [1, 2]) {
      const name = i === 7 ? 'staff' : 'zhangsan',
        o = 'http://localhost:' + (18000 + 100 * i + n);
      const page = await ctx.newPage();
      await page.goto(o);
      if (n === 1 || i === 7) {
        await page.fill('#username', name);
        await page.fill('#password', name);
        await page.click('#kc-login');
      }
      await page.waitForURL((url) => url.origin === o);
      console.log(o, new URL(page.url()).pathname);
      const me = await ctx.request.get(o + '/api/me');
      assert.equal(me.status(), 200);
      const u = await me.json();
      assert.equal(u.username, name);
      assert.ok(u.subject);
      await checkTabs(page, o, name, u.subject);
      if (subject) {
        assert.equal(u.subject === subject, i !== 7);
      }
      subject = u.subject;
      if (i >= 4 && i <= 6) {
        if (i >= 5) {
          assert.equal((await ctx.request.get(o + '/api/records')).status(), 403);
          const option = await page
            .locator('select[name=tenantId] option')
            .evaluateAll((opts) => opts.map((e) => e.value).filter((v) => Number(v) > 0));
          assert.ok(option.length > 0);
          const token = await page.locator('input[name=_csrf]').first().inputValue();
          assert.equal(
            (
              await ctx.request.post(o + '/tenant', {
                form: { tenantId: option[0], _csrf: token },
                maxRedirects: 0,
              })
            ).status(),
            302,
          );
        }
        const records = await ctx.request.get(o + '/api/records');
        console.log('records', records.status());
        assert.equal(records.status(), 200);
        assert.equal((await records.json()).length, n === 1 ? 2 : 1);
      }
      console.log('PASS', i, n);
    }
    if (i === 6 || i === 7) {
      // 权限中心和组织门户使用各自的登录入口，避免沿用业务应用的账号。
      const other = await browser.newContext();
      other.setDefaultTimeout(35000);
      const origin = 'http://localhost:' + (18003 + 100 * i);
      const name = i === 6 ? 'iam-admin' : 'zhangsan';
      const page = await other.newPage();
      await page.goto(origin);
      await page.fill('#username', name);
      if (i === 7) {
        await page.click('#kc-login');
      }
      await page.fill('#password', name);
      await page.click('#kc-login');
      await page.waitForURL((url) => url.origin === origin);
      await checkTabs(page, origin, name);
      await other.close();
    }
  } else {
    for (const n of [1, 2, 3]) {
      const ctx = await browser.newContext();
      ctx.setDefaultTimeout(35000);
      const name = n === 3 ? 'iam-admin' : 'zhangsan',
        o = 'http://localhost:1880' + n;
      const page = await ctx.newPage();
      page.on('response', (res) => {
        if (res.url().startsWith(o + '/api/') || res.url().startsWith(o + '/admin/')) {
          console.log(res.status(), res.url().slice(o.length));
        }
      });
      await page.goto(o);
      await page.fill('#username', name);
      await page.fill('#password', name);
      await page.click('#kc-login');
      await page.waitForURL((url) => url.origin === o);
      await page.getByText('北辰科技', { exact: true }).first().waitFor({ state: 'attached' });
      await checkTabs(page, o, name);
      const snapshots = [];
      for (const path of n === 3
        ? [
            '/admin/model?app=erp&tenant=1',
            '/admin/policy?id=1',
            '/admin/events?app=erp&tenant=1',
            '/admin/usage?tenant=1&menu=1&action=read',
            '/admin/effective?tenant=1&app=erp&subject=zhangsan',
          ]
        : [
            '/api/me',
            '/api/documents/' + (n === 1 ? 'purchase:order' : 'office:expense') + '?tenant=1',
            '/api/documents/' + (n === 1 ? 'purchase:order' : 'office:expense') + '/export?tenant=1',
          ]) {
        const r = await ctx.request.get(o + path);
        console.log(path, r.status());
        let json = await r.json();
        assert.equal(r.status(), path.startsWith('/admin/effective') ? 403 : 200);
        assert.ok(json);
      }

      if (n === 3) {
        await page.locator('[data-cmd="module:0"]').click();
        await page.locator('#content .trail b').filter({ hasText: '全部模块' }).waitFor();
        assert.equal(await page.locator('#content .trail b').innerText(), '全部模块');
      }
      if (!writes || n === 2) {
        continue;
      }
      const headers = {
        'X-CSRF-TOKEN': await page.locator('meta[name=csrf]').getAttribute('content'),
      };
      const post = async (path, data, expected) => {
        const r = await ctx.request.post(o + path, { data, headers });
        console.log(path, r.status());
        assert.equal(r.status(), expected);
      };
      const read = async (path) => (await ctx.request.get(o + path)).json();
      if (n === 1) {
        const base = '/api/documents/purchase:order',
          query = '?tenant=1',
          before = (await read(base + query)).rows;
        const { title, amount, details } = before.find((x) => x.actions.includes('approve'));
        const input = { title, amount, details };
        await post(base + '/import' + query, [input, { ...input, title: '' }], 400);
        assert.deepEqual((await read(base + query)).rows, before);
        await post(base + query, input, 200);
        const created = (await read(base + query)).rows[0];
        assert.equal(created.title, title);
        const row = before.find((x) => x.actions.includes('approve'));
        const path = base + '/' + row.id + '/approve' + query + '&version=' + row.version;
        await post(path, {}, 200);
        await post(path, {}, 409);
      } else {
        let model = await read('/admin/model?app=erp&tenant=1');
        let m = model.modules[0];
        const data = {
          op: 'saveModule',
          app: 'erp',
          tenant: 1,
          revision: model.revision,
          id: m.id,
          name: m.name,
        };
        await post('/admin/change', data, 200);
        await post('/admin/change', data, 409);
        assert.equal((await read('/admin/model?app=erp&tenant=1')).revision, model.revision + 1);
      }
    }
  }
} finally {
  await browser.close();
}
