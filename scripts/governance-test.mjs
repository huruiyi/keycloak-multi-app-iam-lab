import assert from 'node:assert/strict';
import { chromium } from 'playwright';
import { setTimeout as delay } from 'node:timers/promises';

const stage = Number(process.argv[2]);
assert.ok(Number.isInteger(stage) && stage >= 9 && stage <= 18);
const base = 31000 + stage * 10;
const [erp, oa, center] = [1, 2, 3].map((i) => 'http://localhost:' + (base + i));
const browser = await chromium.launch();
const clientErrors = [];
async function waitUntil(check, seconds = 20) {
  const until = Date.now() + seconds * 1000;
  do {
    if (await check()) {
      return;
    }
    await delay(600);
  } while (Date.now() < until);
  throw Error('等待超时 ' + String(check).slice(0, 120));
}
async function login(username) {
  const ctx = await browser.newContext();
  ctx.setDefaultTimeout(25000);
  const page = await ctx.newPage();
  page.on('pageerror', (ex) => clientErrors.push(ex.message));
  await page.goto(center);
  await page.fill('#username', username);
  await page.fill('#password', username);
  await page.click('#kc-login');
  await page.waitForURL((u) => u.origin === center);
  await page.locator('a[href="/governance"]').click();
  await page.locator('#stage').filter({ hasText: 'CH' }).waitFor();
  const csrf = await page.locator('meta[name=csrf]').getAttribute('content');
  const send = async (path, data, status = 200) => {
    const r = await ctx.request.fetch(path.startsWith('http') ? path : center + path, {
      method: data ? 'POST' : 'GET',
      data,
      headers: { 'X-CSRF-TOKEN': csrf },
      maxRedirects: 0,
    });
    assert.equal(r.status(), status, path + ' ' + (await r.text()).slice(0, 170));
    return r.json();
  };
  const read = (tenant = 1, app = 'erp') => send('/governance/overview?tenant=' + tenant + '&app=' + app);
  const act = async (op, params = {}, status = 200) =>
    send(
      '/governance/actions',
      { op, tenant: 1, app: 'erp', revision: (await read()).revision, reason: '章节验收', ...params },
      status,
    );
  return { page, ctx, read, act, send };
}
async function business(user, url) {
  const tab = await user.ctx.newPage();
  tab.on('pageerror', (e) => clientErrors.push(e.message));
  await tab.goto(url);
  await tab.waitForURL((u) => u.origin === url);
  await tab.locator('#docs').waitFor();
  return tab;
}
try {
  await Promise.all(
    [erp, oa, center].map((url) =>
      waitUntil(async () => {
        try {
          return (await fetch(url, { redirect: 'manual', signal: AbortSignal.timeout(2500) })).status === 302;
        } catch {
          return false;
        }
      }, 150),
    ),
  );
  const admin = await login('iam-admin');
  const employee = await login('lisi');
  const m = await admin.read();
  assert.equal(m.stage, stage);
  assert.equal(m.manager, true);
  const subject = (await employee.read()).subject;
  const role = (name) => m.roles.find((x) => x.name === name).id;
  const target = { subject, role: role('库存管理员') };
  const reader = () => employee.send(erp + '/api/me');
  const tab = await business(employee, erp);
  await business(employee, oa);
  assert.equal((await reader()).username, 'lisi');
  assert.equal((await employee.send(oa + '/api/me')).app, 'oa');
  await employee.act('assign', target, 403);
  await admin.act('assign', { ...target, tenant: 2 }, 400);
  const before = (await reader()).roles;
  assert.ok(!before.includes('库存管理员'));
  console.log('PASS 登录、ERP/OA 单点、普通成员越权和跨租户角色拒绝');
  if (stage === 9 || stage === 18) {
    await admin.page.locator('[data-tab="9"]').click();
    await admin.page.selectOption('#role', String(target.role));
    await admin.page.click('[data-op="previewAdd"]');
    await admin.page.locator('#preview tbody tr').first().waitFor();
    const preview = await admin.act('previewAdd', target);
    assert.ok(preview.changes.some((x) => x.permission.startsWith('stock:')));
    assert.equal((await admin.read()).revision, m.revision);
    assert.deepEqual((await reader()).roles, before);
    await admin.act('assign', target);
    assert.ok((await reader()).roles.includes('库存管理员'));
    await admin.act('unassign', target);
    assert.deepEqual((await reader()).roles, before);
    if (stage === 9) {
      await admin.act('TEMP', { ...target, seconds: 30 }, 403);
    }
    console.log('PASS 模拟无副作用、授予和撤销');
  }
  if (stage === 10 || stage === 18) {
    const path = erp + '/api/documents/purchase:order?tenant=1';
    const first = await employee.send(path);
    const second = await employee.send(path + '&page=1');
    assert.equal(first.rows.length, 12);
    assert.ok(first.total >= 10000 && first.total < 20000);
    assert.equal(first.total, second.total);
    assert.equal(new Set([...first.rows, ...second.rows].map((x) => x.id)).size, 24);
    assert.ok(first.rows.every((x) => x.author === '李四'));
    assert.equal((await employee.send(path + '&q=' + encodeURIComponent('分页实验-000002'))).total, 0);
    assert.equal((await employee.send(path + '&q=' + encodeURIComponent('分页实验-000001'))).total, 1);
    await employee.send(path + '&page=-1', undefined, 400);
    await employee.send(path.replace('tenant=1', 'tenant=2'), undefined, 409);
    console.log('PASS 数据库可见行、分页、计数和租户隔离', first.total);
  }
  if (stage === 11 || stage === 18) {
    const bad = { subject, role: role('采购审核员') };
    assert.ok((await admin.act('previewAdd', bad)).conflicts.length);
    await admin.act('assign', bad, 409);
    assert.ok(!(await reader()).roles.includes('采购审核员'));
    assert.equal((await admin.read()).conflicts.length, 0);
    console.log('PASS 互斥角色模拟告警与落库阻断');
  }
  if (stage === 12 || stage === 18) {
    await admin.act('TEMP', { ...target, seconds: 4 });
    assert.ok((await reader()).roles.includes('库存管理员'));
    await waitUntil(async () => !(await reader()).roles.includes('库存管理员'));
    await waitUntil(async () => (await admin.read()).tickets.some((x) => x.state === 'EXPIRED'));
    const lead = await login('zhangsan');
    await lead.act('PROXY', { ...target, seconds: 90 }, 403);
    await lead.act('PROXY', { subject, role: role('采购主管'), seconds: 90 });
    assert.ok((await reader()).roles.includes('采购主管'));
    const proxy = (await admin.read()).tickets.find((x) => x.kind === 'PROXY');
    await lead.act('revoke', { id: proxy.id });
    assert.ok(!(await reader()).roles.includes('采购主管'));
    await lead.ctx.close();
    console.log('PASS 限时生效、到期回收、代理来源和撤销');
  }
  if (stage === 13 || stage === 18) {
    const lead = await login('zhangsan');
    await employee.act('REQUEST', { ...target, seconds: 240 });
    const id = (await employee.read()).tickets.find((x) => x.state === 'FIRST').id;
    await employee.act('approve', { id }, 403);
    await admin.act('approve', { id }, 403);
    await lead.act('approve', { id });
    assert.ok(!(await reader()).roles.includes('库存管理员'));
    await lead.act('approve', { id }, 403);
    await admin.act('approve', { id });
    assert.ok((await reader()).roles.includes('库存管理员'));
    await admin.act('revoke', { id });
    await lead.ctx.close();
    console.log('PASS 申请、主管初审、管理员复核及自审拒绝');
  }
  if (stage === 14 || stage === 18) {
    await admin.act('assign', target);
    await admin.act('campaign', { seconds: 30 });
    const reviews = (await admin.read()).reviews;
    const item = reviews.find((r) => r.username === 'lisi' && r.name === '库存管理员');
    await admin.act('campaign', { seconds: 30 });
    assert.equal((await admin.read()).reviews.length, reviews.length);
    await admin.act('keep', { id: reviews.find((x) => x.username === 'iam-admin').id }, 403);
    await admin.act('remove', { id: item.id });
    assert.ok(!(await reader()).roles.includes('库存管理员'));
    await admin.act('remove', { id: item.id }, 400);
    console.log('PASS 定期计划、盘点幂等、禁止自审与收回');
  }
  if (stage === 15 || stage === 18) {
    await admin.act('register', { role: role('采购专员'), code: 'finance', name: '经营报表' });
    const app = (await employee.read()).applications.find((x) => x.code === 'finance');
    const path = '/governance/apps/' + app.id + '?tenant=1';
    assert.equal((await employee.send(path)).name, '经营报表');
    await employee.send(path.replace('tenant=1', 'tenant=2'), undefined, 403);
    await admin.act('toggle', { id: app.id });
    await employee.send(path, undefined, 403);
    assert.equal((await employee.read()).applications.length, 0);
    console.log('PASS 注册、准入、跨企业拒绝、停用即时失效');
  }
  if (stage === 16 || stage === 18) {
    const id = role('采购专员');
    await admin.act('snapshot', { role: id });
    const version = (await admin.read()).versions[0];
    const original = await admin.send('/admin/policy?id=' + id);
    await admin.send('/admin/change', {
      op: 'save',
      id,
      name: '采购专员新版',
      app: 'erp',
      tenant: 1,
      revision: original.revision,
      amount: 'HIDDEN',
      ids: [],
      grants: [],
    });
    assert.ok((await reader()).roles.includes('采购专员新版'));
    await admin.act('restore', { id: version.id, revision: original.revision }, 409);
    await admin.act('restore', { id: version.id });
    assert.ok((await reader()).roles.includes('采购专员'));
    const restored = await admin.send('/admin/policy?id=' + id);
    assert.deepEqual(restored.grants, original.grants);
    assert.deepEqual(restored.packages, original.packages);
    console.log('PASS 策略留档、过期版本拒绝、回滚与规则一致性');
  }
  if (stage >= 17) {
    await admin.act('assign', target);
    await tab.locator('.context').getByText('库存管理员', { exact: true }).waitFor();
    await admin.act('unassign', target);
    await tab.locator('.context').getByText('库存管理员', { exact: true }).waitFor({ state: 'detached' });
    assert.ok(!(await reader()).roles.includes('库存管理员'));
    console.log('PASS 在线页面自动同步授予和撤销');
  }
  if (stage === 18) {
    const report = await admin.read();
    assert.equal(report.dashboard.length, 2);
    assert.ok(report.events.length > 5);
    assert.equal((await employee.read()).dashboard, undefined);
    await admin.page.locator('[data-tab="18"]').click();
    await admin.page.locator('h2').filter({ hasText: 'ERP 与 OA' }).waitFor();
    console.log('PASS 综合治理看板、审计链和员工访问限制');
  }
  assert.deepEqual(clientErrors, []);
  console.log('PASS CH' + stage);
} finally {
  await browser.close();
}
