'use strict';
function members() {
  workspace.innerHTML =
    headline('成员与岗位', btn('posts', '岗位授权', 'people')) +
    `<section class="panel"><div id="tools">${searchBox('memberSearch', '搜索姓名、账号、部门或岗位', memberQuery)}
        <div class="grow"></div><span>当前租户 ${model.users.length} 名成员</span></div><div id="content"></div></section>`;
  memberList();
}
const roleNames = (ids: number[]) =>
  ids.map((id) => model.policies.find((item) => item.id === id)?.name || '').join('、') || '—';
const directRoles = (sub: string) => model.bindings.filter((x) => x.subject === sub).map((x) => x.role_id);
const postRoles = (post: string) => model.posts.filter((x) => x.post === post).map((x) => x.role_id);
function memberList() {
  const list = model.users.filter((u) =>
    [u.username, u.name, u.post, byId(model.orgs, u.org).name]
      .join(' ')
      .toLowerCase()
      .includes(memberQuery.toLowerCase()),
  );
  $('#content').innerHTML =
    `<table><thead><tr><th>姓名 / 账号</th><th>部门</th><th>岗位</th><th>直接角色</th><th>岗位继承</th><th>操作</th></tr></thead>
        <tbody>${list
          .slice(page * PAGE, page * PAGE + PAGE)
          .map(
            (u) => `<tr><td><strong>${e(u.name)}</strong><small>${e(u.username)}</small></td>
          <td>${e(byId(model.orgs, u.org).name)}</td><td>${e(u.post)}</td><td>${e(roleNames(directRoles(u.subject)))}</td>
          <td>${e(roleNames(postRoles(u.post)))}</td><td>${btn('assign:' + u.subject, '分配角色', '', 'text')}${btn('effective:' + u.subject, '有效权限', '', 'text')}</td></tr>`,
          )
          .join('')}</tbody></table>` +
    (!list.length ? empty('没有匹配的成员。') : '') +
    pager(list.length);
}
function assign(subject?: string) {
  const u = model.users.find((x) => x.subject === subject);
  const posts = [...new Set(model.users.map((x) => x.post))];
  modal(
    u ? u.name + ' · 分配角色' : '岗位授权',
    `${
      u
        ? `<p>${e(u.username)}　岗位继承　${e(roleNames(postRoles(u.post)))}</p>`
        : `<label>岗位<select id="post" name="post">${posts.map((p) => opt(p, p)).join('')}</select></label>`
    }<div id="roleOptions"></div>`,
    (v) =>
      commit({
        op: u ? 'assign' : 'post',
        subject,
        post: v.post,
        ids: roles()
          .filter((r) => v['r' + r.id])
          .map((r) => r.id),
      }),
    '保存分配',
  );
  function load() {
    const post = $('#post')?.value;
    const selected = u ? directRoles(u.subject) : postRoles(post);
    $('#roleOptions').innerHTML =
      (u ? '' : `<p>影响本租户 ${model.users.filter((x) => x.post === post).length} 名成员</p>`) +
      `<div class="options">${roles()
        .map(
          (r) =>
            `<label><input type="checkbox" name="r${r.id}" ${selected.includes(r.id) ? 'checked' : ''}>${e(r.name)}</label>`,
        )
        .join('')}</div>`;
  }
  if (!u) {
    $('#post').onchange = load;
  }
  load();
}
async function effective(subject: string) {
  const d = await api(
    `/admin/effective?tenant=${tenant}&app=${product}&subject=${encodeURIComponent(subject)}`,
  );
  modal(
    d.name + ' · 有效权限',
    `<p>${e(d.roles.join('、') || '未分配角色')}　${d.menus.length} 个菜单 · ${Object.keys(d.rules).length} 项权限</p>
        ${searchBox('ruleSearch', '搜索权限编码或来源')}<div id="rules"></div>`,
    null,
    '',
    true,
  );
  function draw() {
    const list = Object.entries(
      d.rules as Record<string, { source: string; customOrg: number; scope: string; amount: string }[]>,
    ).filter(([code, rules]) =>
      (code + rules.map((r) => r.source).join()).includes($('#ruleSearch').value.trim()),
    );
    $('#rules').innerHTML = list.length
      ? `<table><thead><tr><th>业务权限</th><th>角色来源与范围</th></tr></thead>
            <tbody>${list.map(([k, v]) => `<tr><td>${e(k)}</td><td>${v.map((r) => e(r.source) + ' · ' + e(r.customOrg ? byId(model.orgs, r.customOrg).name : scopeName(r.scope)) + ' · ' + fieldModes[r.amount]).join('<br>')}</td></tr>`).join('')}</tbody></table>`
      : empty('暂无匹配权限。');
  }
  $('#ruleSearch').oninput = draw;
  draw();
}
async function events() {
  const data: {
    revision: number;
    created_at: string;
    tenant: number;
    action: string;
    detail: string;
    actor: string;
  }[] = await api(
    `/admin/events?app=${product}&tenant=${tenant}&q=${encodeURIComponent(eventQuery)}&page=${page}`,
  );
  workspace.innerHTML =
    headline('变更记录') +
    `<div class="panel"><div id="tools">${searchBox('eventQuery', '搜索操作、账号或变更详情', eventQuery)}
        ${btn('find', '查询')}<div class="grow"></div>当前租户和应用共享的变更</div>
        <table><thead><tr><th>版本</th><th>时间</th><th>操作人</th><th>范围</th><th>操作</th><th>变更详情</th></tr></thead>
        <tbody>${data
          .slice(0, 20)
          .map(
            (
              row,
            ) => `<tr><td>V${row.revision}</td><td>${e(new Date(row.created_at).toLocaleString('zh-CN', { hour12: false }))}</td>
        <td>${e(row.actor)}</td><td>${row.tenant ? e(byId(model.tenants, row.tenant).name) : '全部租户'}</td>
        <td>${e(row.action)}</td><td>${btn('log:' + row.revision, '查看详情', '', 'text')}</td></tr>`,
          )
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
