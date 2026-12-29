const byId = (id) => document.getElementById(id);

async function getJson(url) {
    const response = await fetch(url, {headers: {Accept: 'application/json'}, redirect: 'manual', cache: 'no-store'});
    if (response.type === 'opaqueredirect' || response.status === 401) {
        if (!byId('forbidden')) location.reload();
        return;
    }
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        throw new Error(problem.detail || '请求失败 · ' + response.status);
    }
    return response.json();
}

function enableForm(form, session) {
    const token = document.createElement('input');
    token.type = 'hidden';
    token.name = session.csrfParameter;
    token.value = session.csrfToken;
    form.append(token);
    form.querySelector('button').disabled = false;
}

function showAccounts(accounts, session) {
    for (const account of accounts) {
        const row = byId('account-row').content.cloneNode(true);
        row.querySelector('td').textContent = account.username;
        row.querySelector('code').textContent = account.subject;
        const status = row.querySelector('.status');
        status.textContent = account.enabled ? '已启用' : '已禁用';
        status.classList.toggle('DISABLED', !account.enabled);
        const form = row.querySelector('form');
        if (account.subject === session.subject) {
            form.remove();
        } else {
            form.elements.target.value = account.subject;
            form.elements.enabled.value = String(!account.enabled);
            const button = form.querySelector('button');
            button.textContent = account.enabled ? '禁用' : '启用';
            button.classList.toggle('danger', account.enabled);
            enableForm(form, session);
        }
        byId('rows').append(row);
    }
}

async function loadPage() {
    if (byId('signed-out')) {
        if (new URLSearchParams(location.search).has('expired')) {
            document.querySelector('h1').textContent = '当前应用已退出';
            document.querySelector('main p').textContent = '此页面的登录已失效，未再次向 Keycloak 发起登出。';
        }
        return;
    }
    if (byId('error')) return;
    const session = await getJson('/api/session');
    if (!session) return;
    const logout = document.querySelector('form[action="/logout"]');
    if (logout) enableForm(logout, session);
    if (byId('forbidden')) {
        byId('account-name').textContent = '当前登录账号为 ' + session.username + '。';
        return;
    }
    byId('title').textContent = session.title;
    if (byId('rows')) {
        const accounts = await getJson('/api/accounts');
        if (accounts) showAccounts(accounts, session);
        return;
    }
    const user = await getJson('/api/me');
    if (!user) return;
    document.title = session.title;
    byId('initial').textContent = user.username.charAt(0);
    byId('username').textContent = user.realName === user.username ? '' : user.username;
    byId('real-name').textContent = user.realName;
    byId('subject').textContent = user.subject;
    byId('user-id').textContent = user.userId;
    byId('accounts').hidden = !session.mappingAdmin;
    byId('peer').href = session.peerUrl;
    byId('peer').textContent = '打开 ' + session.peerName;
}

loadPage().catch((error) => {
    const message = document.createElement('p');
    message.setAttribute('role', 'alert');
    message.textContent = error.message;
    document.querySelector('main').prepend(message);
});
