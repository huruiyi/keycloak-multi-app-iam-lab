import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const origin = 'http://localhost:18301';
const browser = await chromium.launch();
async function signIn(context, username) {
    const page = await context.newPage();
    await page.goto(origin);
    await page.fill('#username', username);
    await page.fill('#password', username);
    await page.click('#kc-login');
    await page.locator('#subject').filter({hasText: /\S/}).waitFor();
    assert.ok(await page.title());
    return page;
}

try {
    const member = await browser.newContext();
    const home = await signIn(member, 'zhangsan');
    const me = await (await member.request.get(origin + '/api/me')).json();
    assert.equal(await home.locator('#subject').innerText(), me.subject);
    assert.equal(await home.getByRole('link', {name: '打开 App B'}).getAttribute('href'), 'http://localhost:18302');
    assert.equal(await home.getByRole('link', {name: '应用账号'}).count(), 0);
    const denied = await member.request.get(origin + '/api/accounts');
    assert.equal(denied.status(), 403);
    assert.equal((await denied.json()).status, 403);

    const admin = await browser.newContext();
    const accounts = await signIn(admin, 'iam-admin');
    await accounts.getByRole('link', {name: '应用账号'}).click();
    const row = accounts.getByRole('row').filter({has: accounts.getByRole('cell', {name: 'zhangsan', exact: true})});
    await row.waitFor();
    const own = accounts.getByRole('row').filter({has: accounts.getByRole('cell', {name: 'iam-admin', exact: true})});
    assert.equal(await own.getByRole('button').count(), 0);
    console.log('PASS 首页数据、跨应用链接、账号管理权限');

    if (process.argv.includes('--write-fixtures')) {
        // Exercise the real form and restore the enabled account in the same lab.
        const disable = row.getByRole('button', {name: '禁用'});
        await disable.waitFor();
        try {
            await disable.click();
            await row.getByRole('button', {name: '启用'}).waitFor();
            assert.equal((await home.reload()).status(), 403);
            await home.getByRole('button', {name: '退出并切换账号'}).click();
            await home.waitForURL(origin + '/signed-out');
            await home.getByRole('heading', {name: '已完成单点登出'}).waitFor();
        } finally {
            await accounts.reload();
            await row.waitFor();
            const enable = row.getByRole('button', {name: '启用'});
            if (await enable.count()) await enable.click();
            await disable.waitFor();
        }
        await signIn(member, 'zhangsan');
        console.log('PASS 管理员禁用、403 切换账号、恢复访问');
    }
} finally {
    await browser.close();
}
