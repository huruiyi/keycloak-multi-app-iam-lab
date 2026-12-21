// Generated from frontend/admin.ts by pnpm run build
'use strict';
function members() {
    workspace.innerHTML =
        headline('成员与岗位', btn('posts', '岗位授权', 'people')) +
            `<section class="panel"><div id="tools">${searchBox('memberSearch', '搜索姓名、账号、部门或岗位', memberQuery)}
        <div class="grow"></div><span>当前租户 ${model.users.length} 名成员</span></div><div id="content"></div></section>`;
    memberList();
}
const roleNames = (ids) => ids.map((id) => model.policies.find((item) => item.id === id)?.name || '').join('、') || '—';
const directRoles = (sub) => model.bindings.filter((x) => x.subject === sub).map((x) => x.role_id);
const postRoles = (post) => model.posts.filter((x) => x.post === post).map((x) => x.role_id);
function memberList() {
    const list = model.users.filter((u) => [u.username, u.name, u.post, byId(model.orgs, u.org).name]
        .join(' ')
        .toLowerCase()
        .includes(memberQuery.toLowerCase()));
    $('#content').innerHTML =
        `<table><thead><tr><th>姓名 / 账号</th><th>部门</th><th>岗位</th><th>直接角色</th><th>岗位继承</th><th>操作</th></tr></thead>
        <tbody>${list
            .slice(page * PAGE, page * PAGE + PAGE)
            .map((u) => `<tr><td><strong>${e(u.name)}</strong><small>${e(u.username)}</small></td>
          <td>${e(byId(model.orgs, u.org).name)}</td><td>${e(u.post)}</td><td>${e(roleNames(directRoles(u.subject)))}</td>
          <td>${e(roleNames(postRoles(u.post)))}</td><td>${btn('assign:' + u.subject, '分配角色', '', 'text')}${btn('effective:' + u.subject, '有效权限', '', 'text')}</td></tr>`)
            .join('')}</tbody></table>` +
            (!list.length ? empty('没有匹配的成员。') : '') +
            pager(list.length);
}
function assign(subject) {
    const u = model.users.find((x) => x.subject === subject);
    const posts = [...new Set(model.users.map((x) => x.post))];
    modal(u ? u.name + ' · 分配角色' : '岗位授权', `${u
        ? `<p>${e(u.username)}　岗位继承　${e(roleNames(postRoles(u.post)))}</p>`
        : `<label>岗位<select id="post" name="post">${posts.map((p) => opt(p, p)).join('')}</select></label>`}<div id="roleOptions"></div>`, (v) => commit({
        op: u ? 'assign' : 'post',
        subject,
        post: v.post,
        ids: roles()
            .filter((r) => v['r' + r.id])
            .map((r) => r.id),
    }), '保存分配');
    function load() {
        const post = $('#post')?.value;
        const selected = u ? directRoles(u.subject) : postRoles(post);
        $('#roleOptions').innerHTML =
            (u ? '' : `<p>影响本租户 ${model.users.filter((x) => x.post === post).length} 名成员</p>`) +
                `<div class="options">${roles()
                    .map((r) => `<label><input type="checkbox" name="r${r.id}" ${selected.includes(r.id) ? 'checked' : ''}>${e(r.name)}</label>`)
                    .join('')}</div>`;
    }
    if (!u) {
        $('#post').onchange = load;
    }
    load();
}
async function effective(subject) {
    const d = await api(`/admin/effective?tenant=${tenant}&app=${product}&subject=${encodeURIComponent(subject)}`);
    modal(d.name + ' · 有效权限', `<p>${e(d.roles.join('、') || '未分配角色')}　${d.menus.length} 个菜单 · ${Object.keys(d.rules).length} 项权限</p>
        ${searchBox('ruleSearch', '搜索权限编码或来源')}<div id="rules"></div>`, null, '', true);
    function draw() {
        const list = Object.entries(d.rules).filter(([code, rules]) => (code + rules.map((r) => r.source).join()).includes($('#ruleSearch').value.trim()));
        $('#rules').innerHTML = list.length
            ? `<table><thead><tr><th>业务权限</th><th>角色来源与范围</th></tr></thead>
            <tbody>${list.map(([k, v]) => `<tr><td>${e(k)}</td><td>${v.map((r) => e(r.source) + ' · ' + e(r.customOrg ? byId(model.orgs, r.customOrg).name : scopeName(r.scope)) + ' · ' + fieldModes[r.amount]).join('<br>')}</td></tr>`).join('')}</tbody></table>`
            : empty('暂无匹配权限。');
    }
    $('#ruleSearch').oninput = draw;
    draw();
}
async function events() {
    const data = await api(`/admin/events?app=${product}&tenant=${tenant}&q=${encodeURIComponent(eventQuery)}&page=${page}`);
    workspace.innerHTML =
        headline('变更记录') +
            `<div class="panel"><div id="tools">${searchBox('eventQuery', '搜索操作、账号或变更详情', eventQuery)}
        ${btn('find', '查询')}<div class="grow"></div>当前租户和应用共享的变更</div>
        <table><thead><tr><th>版本</th><th>时间</th><th>操作人</th><th>范围</th><th>操作</th><th>变更详情</th></tr></thead>
        <tbody>${data
                .slice(0, 20)
                .map((row) => `<tr><td>V${row.revision}</td><td>${e(new Date(row.created_at).toLocaleString('zh-CN', { hour12: false }))}</td>
        <td>${e(row.actor)}</td><td>${row.tenant ? e(byId(model.tenants, row.tenant).name) : '全部租户'}</td>
        <td>${e(row.action)}</td><td>${btn('log:' + row.revision, '查看详情', '', 'text')}</td></tr>`)
                .join('')}</tbody></table>
        ${data.length ? '' : empty('暂无变更记录。保存授权后可在这里核对操作详情。')}
        <div class="pager"><button data-cmd="prev" ${page === 0 ? 'disabled' : ''}>上一页</button>第 ${page + 1} 页<button data-cmd="next" ${data.length <= 20 ? 'disabled' : ''}>下一页</button></div></div>`;
    for (const el of $$('[data-cmd^="log:"]')) {
        el.onclick = () => {
            const row = data.find((x) => x.revision === Number(el.dataset.cmd?.split(':')[1]));
            if (!row) {
                return;
            }
            modal(row.action + ' · V' + row.revision, `<pre>${e(row.detail)}</pre>`, null, '', true);
        };
    }
    $('#eventQuery').onkeydown = (ev) => {
        if (ev.key === 'Enter') {
            $('[data-cmd=find]').click();
        }
    };
}
'use strict';
const sections = {
    roles: ['角色授权', 'matrix'],
    packages: ['权限包', 'box'],
    members: ['成员与岗位', 'people'],
    resources: ['菜单与接口', 'tree'],
    events: ['变更记录', 'clock'],
};
let area = 'roles', product = 'erp', tenant = 1, model, policy = null, detail, revision;
let moduleId = 1, folder = '', query = '', page = 0, filter = '', treeQuery = '', memberQuery = '', eventQuery = '';
let switching = false;
async function switchView(task) {
    if (switching) {
        return;
    }
    switching = true;
    $('#workspace').inert = true;
    $('#nav').inert = true;
    try {
        await task();
    }
    catch (err) {
        if (policy && $('#policy')) {
            $('#policy').value = String(selectedPolicy().id);
        }
        else {
            showFailure(err);
        }
        throw err;
    }
    finally {
        switching = false;
        $('#workspace').inert = false;
        $('#nav').inert = false;
    }
}
let original = {}, draft = {}, inherited = {}, packs = [], originalPacks = [], amount = '', policyName = '', selected = new Set();
const PAGE = window.innerHeight < 845 ? 8 : 10;
const isMatrix = () => area === 'roles' || area === 'packages';
const isPack = () => area === 'packages';
const roles = () => model.policies.filter((r) => r.tenant);
const packages = () => model.policies.filter((r) => !r.tenant);
function byId(arr, id) {
    const row = arr.find((i) => i.id == id);
    if (!row) {
        throw Error('配置已变化，请刷新页面');
    }
    return row;
}
const mod = (id) => byId(model.modules, id);
const menu = (id) => byId(model.menus, id);
const path = (m) => [mod(m.module).name, m.folder, m.name].join(' / ');
const actions = () => model.actions.map((a) => a.code);
const key = (id, a) => id + '|' + a;
const buildMap = (list) => Object.fromEntries(list.map((g) => [key(g.menu, g.action), g.scope + (g.custom_org ? ':' + g.custom_org : '')]));
const changes = () => [...new Set([...Object.keys(original), ...Object.keys(draft)])].filter((k) => original[k] !== draft[k]);
const packageChange = () => packs.join() !== originalPacks.join();
const dirty = () => isMatrix() &&
    policy &&
    (changes().length ||
        packageChange() ||
        amount !== selectedPolicy().amount ||
        policyName !== selectedPolicy().name);
function leave() {
    return !dirty() || confirm('本页的授权修改尚未保存，确定放弃吗？');
}
$('#logout').addEventListener('click', () => {
    $('#logout-warning').hidden = !dirty();
});
window.addEventListener('beforeunload', (event) => {
    if (dirty() && logoutForm.ariaBusy !== 'true') {
        event.preventDefault();
        event.returnValue = true;
    }
});
function selectedPolicy() {
    if (!policy) {
        throw Error('请先选择角色或权限包');
    }
    return policy;
}
function reset() {
    draft = { ...original };
    packs = [...originalPacks];
    amount = selectedPolicy().amount;
    policyName = selectedPolicy().name;
    inherited = {};
    for (const g of detail.inherited) {
        (inherited[key(g.menu, g.action)] ??= []).push(g);
    }
}
async function getPolicy(id) {
    const p = await api('/admin/policy?id=' + id);
    if (p.revision !== revision) {
        throw Error('配置版本已变化，请刷新页面。');
    }
    return p;
}
async function choose(id) {
    detail = await getPolicy(id);
    policy = byId(model.policies, id);
    original = buildMap(detail.grants);
    originalPacks = detail.packages.map((x) => x.package_id).sort((a, b) => a - b);
    reset();
    page = 0;
}
async function refresh(id) {
    workspace.setAttribute('aria-busy', 'true');
    try {
        model = await api(`/admin/model?app=${product}&tenant=${tenant}`);
        revision = model.revision;
        selected.clear();
        if (isMatrix()) {
            const list = isPack() ? packages() : roles();
            const p = list.find((item) => item.id === id) || list[0];
            if (!p) {
                throw Error('当前没有可用的角色或权限包');
            }
            await choose(p.id);
            if (isPack() && detail.grants.length) {
                moduleId = menu(detail.grants[0].menu).module;
            }
        }
        await render();
    }
    finally {
        workspace.removeAttribute('aria-busy');
    }
}
function shell() {
    $('#nav').innerHTML =
        '<small>授权管理</small>' +
            Object.entries(sections)
                .map(([id, [label, sym]]) => (id === 'resources' ? '<small>配置与审计</small>' : '') +
                btn('nav:' + id, label, sym, area === id ? 'active' : ''))
                .join('');
    $('#crumb').innerHTML =
        icon('company') + '<span>控制台</span>' + icon('arrow') + '<b>' + sections[area][0] + '</b>';
    $('#selectors').innerHTML =
        `<label>${icon('company')}<select aria-label="租户" id="tenant">${opts(model.tenants, tenant)}</select></label>
        <select id="app" aria-label="应用">${opt('erp', 'ERP 业务平台', product)}${opt('oa', 'OA 协同办公', product)}</select>`;
}
function headline(title, actions = '') {
    return `<div class="headline"><div><h1>${title}</h1><span class="version">V${revision}</span></div><div>${actions}</div></div>`;
}
async function render() {
    shell();
    if (area === 'members') {
        return members();
    }
    if (area === 'events') {
        return events();
    }
    const operations = isMatrix()
        ? (isPack() ? '' : btn('copy', '复制角色', 'copy')) +
            btn('new', '新建' + (isPack() ? '权限包' : '角色'), 'plus', 'primary')
        : btn('exportMenus', '导出配置', 'export') +
            btn('importMenus', '导入配置') +
            btn('newModule', '新增模块', 'plus') +
            btn('newMenu', '新增菜单', 'plus', 'primary');
    workspace.innerHTML =
        headline(sections[area][0], operations) +
            (isMatrix()
                ? `<section class="panel context">
          <label><span>${isPack() ? '当前权限包' : '当前角色'}</span><select id="policy">${opts(isPack() ? packages() : roles(), selectedPolicy().id)}</select></label>
          <span class="context-info">${isPack() ? `跨租户共享 · ${selectedPolicy().refs} 个关联角色` : `${selectedPolicy().members} 名成员`}</span>
          <div class="grow"></div>${isPack() ? '' : btn('compare', '角色对比', 'compare', 'plain')}
          ${btn('settings', isPack() ? '权限包设置' : '角色设置', 'tune', 'plain')}</section>`
                : '') +
            `<section class="panel split">
            <aside class="tree"><div class="tree-title"><b>模块目录</b><span>${model.modules.length}</span></div>
                ${searchBox('treeSearch', '搜索模块', treeQuery)}<div id="branches"></div></aside>
            <section class="listing"><div id="tools">
              ${searchBox('query', '跨模块搜索菜单、权限码、接口', query)}
              <div class="grow"></div>
              <select aria-label="筛选" id="filter">${(isMatrix() ? ['全部权限', '已授权', '未授权', '有修改'] : ['全部状态', '已启用', '已停用']).map((s, i) => opt(i || '', s, filter)).join('')}</select>
              ${isMatrix() ? btn('bulk', '批量授权', 'matrix') : btn('move', '批量调整', 'tune')}
            </div><div id="content"></div></section>
        </section><div id="summary"></div>`;
    renderList();
}
function tree() {
    $('#branches').innerHTML =
        btn('module:0', `全部模块 <span>${model.menus.length}</span>`, 'matrix', !moduleId && !query ? 'current' : '') +
            model.modules
                .filter((b) => (b.name + b.code).toLowerCase().includes(treeQuery.toLowerCase()))
                .map((b) => {
                const items = model.menus.filter((m) => m.module === b.id);
                const active = moduleId === b.id && !query;
                return (btn('module:' + b.id, `${e(b.name)}<span>${b.enabled ? items.length : '未开通'}</span>${icon('arrow')}`, 'folder', active ? 'current' : '') +
                    (active
                        ? `<div class="folders">${[...new Set(items.map((m) => m.folder))]
                            .map((f, i) => btn('folder:' + i, e(f) + `<span>${items.filter((m) => m.folder === f).length}</span>`, '', f === folder ? 'chosen' : ''))
                            .join('')}</div>`
                        : ''));
            })
                .join('');
}
function permitted(m, a) {
    return draft[key(m.id, a)] || inherited[key(m.id, a)];
}
function filtered() {
    const term = query.toLowerCase().trim();
    return model.menus.filter((m) => {
        if (term) {
            if (!path(m).toLowerCase().includes(term) &&
                !model.actions.some((a) => (m.code + ':' + a.code + ' ' + a.method + ' /api/documents/' + m.code + a.suffix)
                    .toLowerCase()
                    .includes(term))) {
                return false;
            }
        }
        else if (moduleId && (m.module !== moduleId || (folder && m.folder !== folder))) {
            return false;
        }
        if (!filter) {
            return true;
        }
        if (!isMatrix()) {
            return (filter === '1') === m.enabled;
        }
        return actions().some((a) => filter === '1'
            ? permitted(m, a)
            : filter === '2'
                ? !permitted(m, a)
                : draft[key(m.id, a)] !== original[key(m.id, a)]);
    });
}
function pager(total) {
    const last = Math.max(1, Math.ceil(total / PAGE));
    return `<div class="pager"><span>共 ${total} 条</span><div class="grow"></div>
        <button aria-label="上一页" data-cmd="prev" ${!page ? 'disabled' : ''}>‹</button>
        <span>${page + 1} / ${last}</span><button aria-label="下一页" data-cmd="next" ${page + 1 >= last ? 'disabled' : ''}>›</button></div>`;
}
function renderList() {
    const list = filtered();
    page = Math.max(0, Math.min(page, Math.ceil(list.length / PAGE) - 1));
    const slice = list.slice(page * PAGE, (page + 1) * PAGE);
    const active = model.modules.find((item) => item.id === moduleId);
    const trail = query.trim()
        ? '搜索结果'
        : active
            ? e(active.name) + (folder ? ' / ' + e(folder) : '')
            : '全部模块';
    $('#content').innerHTML =
        `<div class="trail"><b>${trail}</b><span>${list.length} 个菜单 · ${(list.length * model.actions.length).toLocaleString()} 项权限</span>
        <div class="grow"></div>${isMatrix()
            ? `<i class="dot"></i>直接授权<i class="dot inherited"></i>继承权限包`
            : !query && active
                ? btn('editModule', '模块设置', '', 'text') +
                    btn('moduleSwitch', active.enabled ? '关闭本租户模块' : '开通本租户模块', '', 'text')
                : ''}</div>` +
            '<div class="grid-scroll">' +
            (slice.length
                ? isMatrix()
                    ? matrix(slice)
                    : resourceTable(slice)
                : empty('没有匹配的菜单，请调整搜索条件。')) +
            '</div>' +
            pager(list.length);
    if (isMatrix()) {
        summary();
    }
    const scroll = $('#branches').scrollTop;
    tree();
    $('#branches').scrollTop = scroll;
}
function matrix(rows) {
    return `<table class="matrix"><thead><tr><th>菜单名称</th>${model.actions
        .map((a) => `<th><button class="col" data-cmd="column:${a.code}" title="批量设置当前结果的${a.label}权限">${a.label}</button></th>`)
        .join('')}
        <th>范围</th></tr></thead><tbody>${rows
        .map((m) => `<tr><td title="${e(path(m))}">
        <strong>${e(m.name)}</strong>${!m.enabled || !mod(m.module).enabled ? '<em>停用</em>' : ''}
        <small>${e(query || !moduleId ? path(m) : m.code)}</small></td>${model.actions
        .map((a) => {
        const k = key(m.id, a.code), direct = draft[k], pack = inherited[k];
        let title = m.name + ' · ' + a.label + (direct ? ' / ' + scopeName(direct) : '');
        if (pack) {
            title += ' / 继承自 ' + pack.map((g) => byId(model.policies, g.source_id).name).join('、');
        }
        return `<td class="${direct !== original[k] ? 'changed' : ''}"><button data-cmd="grant:${k}" role="checkbox" aria-label="${e(m.name + a.label)}"
                aria-checked="${!!(direct || pack)}" class="check ${direct ? 'yes' : pack ? 'via' : ''}" title="${e(title)}">${direct || pack ? icon('tick') : ''}</button></td>`;
    })
        .join('')}<td><button class="plain" aria-label="${e(m.name)}数据范围" title="配置数据范围和查看来源" data-cmd="scope:${m.id}">${icon('tune')}</button></td></tr>`)
        .join('')}</tbody></table>`;
}
function summary() {
    const keys = new Set([...Object.keys(draft), ...Object.keys(inherited)]);
    const diff = changes().length;
    $('#summary').innerHTML =
        `<div class="panel save"><span>已选 <b>${new Set([...keys].map((k) => k.split('|')[0])).size}</b> 个菜单
       <span class="sep">/</span> <b>${keys.size}</b> 项权限</span>
       ${isPack() ? '' : btn('settings', packs.length + ' 个权限包', 'box', 'text')}
       <div class="grow"></div>${dirty() ? `<span class="pending">${diff ? diff + ' 项权限变更' : '配置已修改'}</span>` : ''}
       ${btn('reset', '重置', 'reset')} ${btn('preview', '变更预览')}<button class="primary" data-cmd="save" ${dirty() ? '' : 'disabled'}>保存授权</button></div>`;
}
function setGrant(k, value) {
    if (value) {
        draft[k] = value;
    }
    else {
        delete draft[k];
    }
}
function scopeOptions(value) {
    return (opt('', '未直接授权', value) +
        Object.entries(scopes)
            .filter(([k]) => k !== 'CUSTOM')
            .map(([k, v]) => opt(k, v, value))
            .join('') +
        (isPack() ? '' : model.orgs.map((o) => opt('CUSTOM:' + o.id, '指定 · ' + o.name, value)).join('')));
}
function scopeModal(id) {
    const m = menu(id);
    modal(m.name + ' · 数据范围', `<p>${e(path(m))}</p>
        <table><thead><tr><th>操作</th><th>直接授权</th><th>权限包来源</th></tr></thead><tbody>
        ${model.actions
        .map((a) => {
        const k = key(id, a.code);
        return `<tr><td>${a.label}</td><td><select name="${a.code}">${scopeOptions(draft[k])}</select></td><td>${(inherited[k] || [])
            .map((g) => e(byId(model.policies, g.source_id).name) + ' · ' + scopeName(g.scope))
            .join('<br>') || '—'}</td></tr>`;
    })
        .join('')}</tbody></table><p>查看决定菜单入口。其他操作还需满足查看范围，多个角色的同类权限按并集合并。</p>`, (values) => {
        for (const a of actions()) {
            setGrant(key(id, a), values[a]);
        }
        renderList();
    }, '应用到草稿', true);
}
function bulk(column) {
    const results = filtered();
    if (!results.length) {
        return toast('当前没有可操作的菜单。', true);
    }
    modal('批量设置权限', `<label>影响范围<select name="range">${opt('page', '本页 · ' + results.slice(page * PAGE, page * PAGE + PAGE).length + ' 个菜单')}
        ${opt('all', '全部筛选结果 · ' + results.length + ' 个菜单')}</select></label>
        <div class="options">${model.actions.map((a) => `<label><input type="checkbox" name="${a.code}" ${a.code === (column || 'read') ? 'checked' : ''}>${a.label}</label>`).join('')}</div>
        <label>操作范围<select name="scope">${scopeOptions('DEPT').replace('未直接授权', '清除直接权限')}</select></label>
        <p>仅修改勾选的操作，保留权限包继承项。未勾选的权限不会变化。</p>`, (v) => {
        const choices = actions().filter((a) => v[a]);
        if (!choices.length) {
            throw Error('请至少勾选一项操作。');
        }
        const target = v.range === 'all' ? results : results.slice(page * PAGE, page * PAGE + PAGE);
        for (const m of target) {
            for (const a of choices) {
                setGrant(key(m.id, a), v.scope);
            }
        }
        renderList();
    }, '应用到草稿');
}
async function commit(data) {
    const result = await api('/admin/change', { app: product, tenant, revision, ...data });
    if (data.op === 'saveModule') {
        clearFilters();
        moduleId = result.id;
    }
    await refresh(isMatrix() ? result.id : null);
    toast('配置已保存 · 版本 V' + revision);
}
function settings() {
    modal(isPack() ? '权限包设置' : '角色设置', `<label>名称<input name="name" maxlength="48" required value="${e(policyName)}"></label>` +
        (isPack()
            ? `<p>该权限包可在同一应用的多个租户中复用，保存前请核对关联角色。</p>`
            : `<label>金额字段<select name="amount">${Object.entries(fieldModes)
                .map(([k, v]) => opt(k, v, amount))
                .join('')}</select></label>
        <h3>关联权限包</h3><div class="options packs">${packages()
                .map((p) => `<label><input type="checkbox" name="p${p.id}" ${packs.includes(p.id) ? 'checked' : ''}>${e(p.name)}</label>`)
                .join('')}</div>
        <p>权限包与直接授权合并，移除权限包不会移除直接授予的权限。</p>`), async (v) => {
        if (!v.name.trim()) {
            throw Error('请输入名称。');
        }
        const ids = packages()
            .map((p) => p.id)
            .filter((id) => v['p' + id]);
        const contents = await Promise.all(ids.map(getPolicy));
        const next = {};
        contents.forEach((data, i) => data.grants.forEach((g) => (next[key(g.menu, g.action)] ??= []).push({ ...g, source_id: ids[i] })));
        inherited = next;
        packs = ids;
        amount = v.amount || 'HIDDEN';
        policyName = v.name.trim();
        renderList();
    }, '应用到草稿', true);
}
const scopeText = (v) => v?.startsWith('CUSTOM:')
    ? '指定 · ' + model.orgs.find((o) => o.id === Number(v.split(':')[1]))?.name
    : scopeName(v);
function difference(keys, before, after) {
    if (!keys.length) {
        return '';
    }
    return `<table><thead><tr><th>菜单与操作</th><th>原范围</th><th>新范围</th></tr></thead><tbody>${keys
        .map((k) => {
        const [id, a] = k.split('|');
        return `<tr><td>${e(path(menu(id)))} · ${actionNames[a]}</td><td>${e(scopeText(before[k]))}</td>
           <td><strong>${e(scopeText(after[k]))}</strong></td></tr>`;
    })
        .join('')}</tbody></table>`;
}
function preview() {
    if (!dirty()) {
        return toast('暂无待保存的修改。');
    }
    const keys = changes();
    const fromIds = (ids) => ids.map((id) => byId(model.policies, id).name).join('、') || '无';
    const labels = [
        [selectedPolicy().name, policyName, '名称'],
        [fieldModes[selectedPolicy().amount], fieldModes[amount], '金额字段'],
        [fromIds(originalPacks), fromIds(packs), '关联权限包'],
    ]
        .filter(([a, b]) => a !== b)
        .map(([a, b, label]) => `<p>${label}　${e(a)} → ${e(b)}</p>`)
        .join('');
    const affected = detail.affected.map((t) => `${t.tenant} / ${t.role}（${t.members} 人）`).join('、');
    const noRead = model.menus.filter((m) => !permitted(m, 'read') && actions().some((a) => permitted(m, a))).length;
    modal('确认授权变更', `<h3>${e(policyName)} · ${product.toUpperCase()} · ${isPack() ? '所有引用租户' : e(byId(model.tenants, tenant).name)}</h3>
        <p>${isPack() ? '关联角色　' + e(affected || '暂无') : selectedPolicy().members + ' 名关联成员'}　直接权限变更 ${keys.length} 项</p>
        ${noRead ? `<p class="pending">${noRead} 个菜单仅分配了操作权限，需要另有查看权限才能使用。</p>` : ''}
        ${labels}${difference(keys, original, draft)}`, () => commit({
        op: 'save',
        id: selectedPolicy().id,
        name: policyName,
        amount,
        ids: packs,
        grants: keys.map((k) => {
            const [menu, action] = k.split('|'), [scope, org] = (draft[k] || '').split(':');
            return { menu: +menu, action, scope, customOrg: org ? +org : null };
        }),
    }), '确认保存', true);
}
function compare() {
    const list = roles().filter((r) => r.id !== selectedPolicy().id);
    modal('角色对比', `<label>将 ${e(policyName)} 的当前草稿与以下角色对比<select id="other">${opts(list)}</select></label><div id="diff"></div>`, null, '', true);
    async function show() {
        const id = +$('#other').value;
        const other = await getPolicy(id);
        if (!$('#other') || +$('#other').value !== id) {
            return;
        }
        const grants = buildMap(other.grants);
        const keys = [...new Set([...Object.keys(grants), ...Object.keys(draft)])].filter((k) => draft[k] !== grants[k]);
        const list = (ids) => ids.map((id) => byId(model.policies, id).name).join('、') || '无';
        $('#diff').innerHTML =
            `<p>权限包　${e(list(packs))} → ${e(list(other.packages.map((x) => x.package_id)))}</p>
            <p>金额字段　${fieldModes[amount]} → ${fieldModes[byId(model.policies, id).amount]}</p>
            <p>直接权限差异 ${keys.length} 项</p>` + difference(keys, draft, grants);
    }
    $('#other').onchange = () => show().catch(issue);
    return show();
}
function resourceTable(rows) {
    return `<table><thead><tr><th></th><th>菜单与权限前缀</th><th>所属目录</th><th>排序</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>${rows
        .map((m) => `<tr><td><input type="checkbox" class="row-select" value="${m.id}" aria-label="选择${e(m.name)}" ${selected.has(m.id) ? 'checked' : ''}></td>
            <td><strong>${e(m.name)}</strong><small>${e(m.code)}</small></td><td>${e(mod(m.module).name)} / ${e(m.folder)}</td>
            <td>${m.sort_order}</td><td>${badge(m.enabled)}</td>
            <td>${btn('info:' + m.id, '权限与接口', '', 'text')}${btn('edit:' + m.id, '编辑', '', 'text')}</td></tr>`)
        .join('')}</tbody></table>`;
}
function badge(enabled) {
    return `<span class="tag ${enabled ? 'green' : ''}">${enabled ? '已启用' : '已停用'}</span>`;
}
function mapping(id) {
    const m = menu(id);
    modal(m.name + ' · 权限与接口', `<p>${e(path(m))}　${badge(m.enabled)}　${mod(m.module).enabled ? '' : '本租户未开通此模块'}</p>
        <table><thead><tr><th>按钮</th><th>业务权限编码</th><th>后端接口</th><th>关联</th></tr></thead>
        <tbody>${model.actions
        .map((a) => `<tr><td>${a.label}</td><td><code>${e(m.code)}:${a.code}</code></td>
         <td><code>${a.method} /api/documents/${e(m.code)}${a.suffix}</code></td>
         <td><button type="button" class="text lookup" value="${a.code}">反查</button></td></tr>`)
        .join('')}</tbody></table>
         <div id="usage"><p>点击反查可查看当前租户授予该操作的角色与成员。</p></div>`, null, '', true);
    for (const b of $$('.lookup')) {
        b.onclick = async () => {
            try {
                const result = await api(`/admin/usage?tenant=${tenant}&menu=${m.id}&action=${b.value}`);
                $('#usage').innerHTML =
                    `<h3>${actionNames[b.value]} · 已分配的角色</h3>` +
                        (result
                            .map((r) => `<p>${e(r.role)} · ${e(r.source)} / ${scopeName(r.scope)}　${e(r.users || '暂无成员')}</p>`)
                            .join('') || empty('未分配此权限'));
                $('#usage').scrollIntoView({ block: 'nearest' });
            }
            catch (err) {
                issue(err);
            }
        };
    }
}
function serialize(m) {
    return {
        id: m.id,
        module: m.module,
        name: m.name,
        folder: m.folder,
        code: m.code,
        sortOrder: m.sort_order,
        enabled: m.enabled,
    };
}
function moduleEditor(create) {
    const b = create ? null : mod(moduleId);
    modal(create ? '新增模块' : '模块设置', `<label>模块名称<input name="name" required maxlength="48" value="${e(b?.name)}"></label>
        <label>模块编码<input name="code" required placeholder="delivery" pattern="[a-z][a-z0-9_\\-]{0,39}" ${create ? '' : 'readonly'} value="${e(b?.code)}"></label>
        <p>${create ? '新模块默认仅为当前租户开通，其他租户可单独开通。保存后可继续新增菜单。' : '修改名称会同步到本应用的所有租户。'}</p>`, (v) => commit({ op: 'saveModule', id: b?.id || 0, name: v.name, code: v.code }), '保存模块');
}
function menuEditor(id) {
    const m = id
        ? menu(id)
        : { name: '', code: '', module: moduleId || model.modules[0].id, folder, sort_order: 100, enabled: true };
    modal(id ? '编辑菜单' : '新增菜单', `<label>所属模块<select name="module">${opts(model.modules, m.module)}</select></label>
        <label>目录<input required name="folder" list="catalogFolders" maxlength="48" placeholder="选择已有目录或新建" value="${e(m.folder)}"></label>
        <datalist id="catalogFolders"></datalist>
        <label>菜单名称<input required name="name" maxlength="48" value="${e(m.name)}"></label>
        <label>权限前缀<input required name="code" placeholder="purchase:delivery" ${id ? 'readonly' : ''} value="${e(m.code || mod(m.module).code + ':')}"></label>
        <label>排序<input type="number" name="sort" required value="${m.sort_order}"></label>
        <label class="inline"><input type="checkbox" name="enabled" ${m.enabled ? 'checked' : ''}> 启用菜单</label>
        <p>资源目录在本应用的所有租户间共享。新增菜单自动登记 8 个操作和接口，需另行授权。</p>`, (v) => commit({
        op: 'menus',
        menus: [
            {
                id: id || 0,
                name: v.name,
                folder: v.folder,
                module: +v.module,
                code: v.code,
                sortOrder: +v.sort,
                enabled: !!v.enabled,
            },
        ],
    }), '保存菜单');
    const fields = $('form', dialog).elements;
    function suggestFolders() {
        const menus = model.menus.filter((item) => item.module === +fields.module.value);
        const folders = [...new Set(menus.map((item) => item.folder))];
        $('#catalogFolders').innerHTML = folders.map((name) => `<option value="${e(name)}"></option>`).join('');
        if (!id) {
            fields.folder.value = folders.includes(m.folder) ? m.folder : '';
            fields.sort.value = String(Math.max(0, ...menus.map((item) => item.sort_order)) + 10);
            if (fields.code.value.endsWith(':')) {
                fields.code.value = mod(fields.module.value).code + ':';
            }
        }
    }
    fields.module.onchange = suggestFolders;
    suggestFolders();
}
function batchMenus() {
    const rows = model.menus.filter((m) => selected.has(m.id));
    if (!rows.length) {
        return toast('请先勾选要调整的菜单。', true);
    }
    modal('批量调整 ' + rows.length + ' 个菜单', `<label>移动到<select name="module"><option value="">保留原模块</option>${opts(model.modules)}</select></label>
        <label>目录<input name="folder" placeholder="留空则保留原目录" maxlength="48"></label>
        <label>状态<select name="enabled"><option value="">保留原状态</option><option value="on">启用</option><option value="off">停用</option></select></label>
        <p>修改影响本应用所有租户，权限前缀保持不变。</p>`, (v) => commit({
        op: 'menus',
        menus: rows.map((m) => ({
            ...serialize(m),
            module: +v.module || m.module,
            folder: v.folder || m.folder,
            enabled: v.enabled ? v.enabled === 'on' : m.enabled,
        })),
    }), '确认调整');
}
function importMenus() {
    modal('导入资源配置', `<label>本应用导出的 JSON 文件<input id="file" type="file" accept=".json" required></label>
        <p>按权限前缀匹配，已有菜单将更新，缺失的菜单将新增。不会删除菜单或导入角色授权。</p>`, async () => {
        const file = document.querySelector('#file')?.files?.[0];
        if (!file) {
            throw Error('请选择文件');
        }
        const data = JSON.parse(await file.text());
        if (data.app !== product || !Array.isArray(data.menus)) {
            throw Error('文件与当前应用不匹配。');
        }
        const menus = data.menus.map((m) => ({
            ...m,
            id: model.menus.find((x) => x.code === m.code)?.id || 0,
        }));
        const added = menus.filter((m) => !m.id).length;
        if (!confirm(`将新增 ${added} 个菜单并更新 ${menus.length - added} 个菜单，影响所有租户，继续吗？`)) {
            return false;
        }
        await commit({ op: 'menus', menus });
        return true;
    }, '检查配置');
}
function clearFilters() {
    page = 0;
    folder = '';
    query = '';
    treeQuery = '';
    memberQuery = '';
    filter = '';
    eventQuery = '';
    selected.clear();
}
async function route(cmd) {
    const [op, val] = cmd.split(':');
    switch (op) {
        case 'nav':
            if (!leave()) {
                return;
            }
            area = val;
            policy = null;
            clearFilters();
            moduleId = model.modules[0].id;
            return switchView(() => refresh());
        case 'prev':
        case 'next':
            page += op === 'next' ? 1 : -1;
            if (area === 'events') {
                return events();
            }
            if (area === 'members') {
                return memberList();
            }
            break;
        case 'module':
            moduleId = +val;
            folder = '';
            query = '';
            page = 0;
            $('#query').value = '';
            break;
        case 'folder':
            folder = [...new Set(model.menus.filter((m) => m.module === moduleId).map((m) => m.folder))][+val];
            page = 0;
            break;
        case 'grant':
            if (draft[val]) {
                delete draft[val];
            }
            else if (inherited[val]) {
                return scopeModal(val.split('|')[0]);
            }
            else {
                draft[val] = original[val] || 'DEPT';
            }
            break;
        case 'scope':
            return scopeModal(+val);
        case 'column':
        case 'bulk':
            return bulk(val);
        case 'reset':
            reset();
            break;
        case 'compare':
            return compare();
        case 'settings':
            return settings();
        case 'preview':
        case 'save':
            return preview();
        case 'new':
        case 'copy':
            if (!leave()) {
                return;
            }
            return modal(op === 'new' ? '新建' + (isPack() ? '权限包' : '角色') : '复制已保存的角色', `<label>名称<input name="name" maxlength="48" required value="${op === 'copy' ? e(selectedPolicy().name) + ' 副本' : ''}"></label>`, (v) => commit({
                op: op === 'copy' ? 'copy' : isPack() ? 'newPackage' : 'newRole',
                id: selectedPolicy().id,
                name: v.name,
            }), '创建');
        case 'find':
            eventQuery = $('#eventQuery').value;
            page = 0;
            return events();
        case 'posts':
            return assign();
        case 'assign':
            return assign(val);
        case 'effective':
            return effective(val);
        case 'info':
            return mapping(+val);
        case 'edit':
        case 'newMenu':
            return menuEditor(+val);
        case 'move':
            return batchMenus();
        case 'importMenus':
            return importMenus();
        case 'exportMenus':
            return download(product + '-menus', { app: product, menus: filtered().map(serialize) });
        case 'newModule':
        case 'editModule':
            return moduleEditor(op === 'newModule');
        case 'moduleSwitch':
            return modal(mod(moduleId).enabled ? '关闭模块' : '开通模块', `<p>变更仅影响 ${e(byId(model.tenants, tenant).name)} 的 ${e(mod(moduleId).name)}。关闭后本模块业务接口和菜单都将停用，原有授权保留。</p>`, () => commit({ op: 'module', id: moduleId, enabled: !mod(moduleId).enabled }));
        default:
            return;
    }
    renderList();
}
commands(document, route);
document.addEventListener('input', (event) => {
    const t = event.target;
    if (t.id === 'treeSearch') {
        treeQuery = t.value;
        tree();
    }
    if (t.id === 'query') {
        query = t.value;
        page = 0;
        renderList();
    }
    if (t.id === 'memberSearch') {
        memberQuery = t.value;
        page = 0;
        memberList();
    }
});
document.addEventListener('change', async (event) => {
    const t = event.target;
    try {
        if (t.id === 'filter') {
            filter = t.value;
            page = 0;
            renderList();
        }
        if (t.classList.contains('row-select')) {
            if (t.checked) {
                selected.add(+t.value);
            }
            else {
                selected.delete(+t.value);
            }
            const caption = $('[data-cmd=move]').lastChild;
            if (caption) {
                caption.textContent = '批量调整' + (selected.size ? ' (' + selected.size + ')' : '');
            }
        }
        if (t.id === 'policy') {
            if (!leave()) {
                t.value = String(selectedPolicy().id);
                return;
            }
            await switchView(async () => {
                await choose(+t.value);
                clearFilters();
                if (isPack() && detail.grants.length) {
                    moduleId = menu(detail.grants[0].menu).module;
                }
                await render();
            });
        }
        if (['tenant', 'app'].includes(t.id)) {
            if (!leave()) {
                shell();
                return;
            }
            tenant = +$('#tenant').value;
            product = $('#app').value;
            policy = null;
            clearFilters();
            moduleId = product === 'erp' ? 1 : 21;
            await switchView(() => refresh());
        }
    }
    catch (err) {
        issue(err);
    }
});
refresh().catch(showFailure);
