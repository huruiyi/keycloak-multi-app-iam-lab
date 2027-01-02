'use strict';
type Item = Record<string, string | number | boolean | null>;
type GovModel = {
  stage: number;
  revision: number;
  subject: string;
  manager: boolean;
  lead: boolean;
  users: Item[];
  roles: Item[];
  direct: number[];
  inventory: Item[];
  matrix: string[];
  conflicts: string[];
  tickets: Item[];
  reviews: Item[];
  applications: Item[];
  versions: Item[];
  dashboard: Item[];
  events: Item[];
};
let model: GovModel;
let selected = 0;
let generation = 0;
let busy = false;
const el = (id: string) => document.getElementById(id)!;
const value = (id: string) => (el(id) as HTMLInputElement)?.value || '';
const esc = (text: unknown) =>
  String(text ?? '—')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;');
const titleMap: Record<string, string> = {
  9: '模拟授权',
  11: '职责分离',
  12: '限时与代理',
  13: '权限申请',
  14: '盘点与评审',
  15: '应用接入',
  16: '策略版本',
  17: '在线生效',
  18: '综合看板',
};
const labels: Record<string, string> = {
  FIRST: '主管初审',
  FINAL: '管理员复核',
  ACTIVE: '生效中',
  EXPIRED: '已过期',
  REVOKED: '已收回',
  REJECTED: '已驳回',
  WITHDRAWN: '已撤回',
  TEMP: '临时授权',
  PROXY: '代理',
  REQUEST: '申请',
  keep: '保留',
  remove: '收回',
  REMOVED: '来源已移除',
};
const button = (op: string, title: string, id: unknown = '', style = '') =>
  `<button class="${style}" data-op="${op}" data-id="${esc(id)}">${title}</button>`;
const input = (id: string, label: string, initial = '', type = 'text') =>
  `<label>${label}<input type="${type}" id="${id}" value="${esc(initial)}" maxlength="240"></label>`;
const box = (title: string, html: string) => `<article><h2>${esc(title)}</h2>${html}</article>`;
const options = (
  id: string,
  label: string,
  rows: Item[],
  key: string,
  show: (x: Item) => unknown,
  initial?: string,
) =>
  `<label>${label}<select id="${id}">${rows.map((x) => `<option value="${esc(x[key])}" ${initial === x[key] ? 'selected' : ''}>${esc(show(x))}</option>`).join('')}</select></label>`;
const roles = (items = model.roles) => options('role', '角色', items, 'id', (x) => x.name);
const people = () =>
  options(
    'subject',
    '目标成员',
    model.users,
    'subject',
    (x) => x.name + ' · ' + x.username,
    model.users.find((x) => x.username === 'lisi')?.subject as string,
  );
const reason = () => input('reason', '办理原因');
function table(rows: Item[], columns: Record<string, string>, actions?: (x: Item) => string) {
  if (!rows.length) {
    return '<p>暂无符合条件的记录</p>';
  }
  const cell = (x: Item, k: string) => {
    const v = x[k];
    if (['kind', 'state', 'result'].includes(k)) {
      return labels[String(v)] ?? v;
    }
    if (typeof v === 'boolean') {
      return v ? '启用' : '停用';
    }
    if (v && ['opened', 'closed', 'expires', 'saved', 'created_at'].includes(k)) {
      return new Date(String(v)).toLocaleString('zh-CN');
    }
    return v;
  };
  return (
    '<div class="scroll"><table><thead><tr>' +
    Object.values(columns)
      .map((x) => '<th>' + x + '</th>')
      .join('') +
    (actions ? '<th>操作</th>' : '') +
    '</tr></thead><tbody>' +
    rows
      .map(
        (x) =>
          '<tr>' +
          Object.keys(columns)
            .map((k) => '<td>' + esc(cell(x, k)) + '</td>')
            .join('') +
          (actions ? '<td>' + actions(x) + '</td>' : '') +
          '</tr>',
      )
      .join('') +
    '</tbody></table></div>'
  );
}
const tools = (html: string) => '<div class="tools">' + html + '</div>';
function inventory() {
  return box(
    '有效角色盘点',
    table(model.inventory, { username: '账号', name: '姓名', label: '角色', source: '主要来源' }),
  );
}
function view() {
  const m = model;
  const admin = m.manager;
  switch (selected) {
    case 9:
    case 11:
      return (
        (selected === 11
          ? box(
              '互斥角色 · 含岗位和限时授权',
              m.matrix.map((x) => '<p>' + esc(x) + '</p>').join('') +
                '当前冲突 ' +
                m.conflicts.length +
                ' 项',
            )
          : '') +
        box(
          '直接角色变更',
          tools(
            people() +
              roles() +
              button('previewAdd', '模拟增加', '', 'primary') +
              button('previewRemove', '模拟移除') +
              button('assign', '正式授予') +
              button('unassign', '正式移除', '', 'danger'),
          ) + '<p>模拟会计算实际菜单、操作、数据范围和金额权限的差异，不保存任何授权。</p>',
        ) +
        '<div id="preview"></div>' +
        inventory()
      );
    case 12:
    case 13: {
      const req = selected === 13;
      const canRequest = !admin && !m.lead;
      const form = req
        ? canRequest
          ? roles()
          : ''
        : people() + roles(admin ? m.roles : m.roles.filter((x) => m.direct.includes(Number(x.id))));
      const commands = req
        ? button('REQUEST', '提交申请', '', 'primary')
        : (admin ? button('TEMP', '临时授予', '', 'primary') : '') + button('PROXY', '代理本人直接角色');
      return (
        (form
          ? box(
              req ? '申请本人的临时角色' : '按期限授权',
              tools(form + input('seconds', '有效秒数', '3600', 'number') + reason() + commands),
            )
          : '') +
        box(
          req ? '业务主管初审 → 权限管理员复核' : '到期自动回收',
          table(
            m.tickets.filter((x) => req === (x.kind === 'REQUEST')),
            {
              id: '编号',
              username: '成员',
              name: '角色',
              kind: '类型',
              reason: '原因',
              state: '状态',
              seconds: '时长（秒）',
              expires: '到期时间',
              issuer: '发起人',
              initial: '初审',
              signer: '复核',
            },
            (x) => {
              if (x.state === 'ACTIVE') {
                return admin || !req || canRequest ? button('revoke', '收回', x.id) : '';
              }
              if ((x.state === 'FIRST' && m.lead) || (x.state === 'FINAL' && admin)) {
                return button('approve', '通过', x.id) + button('reject', '驳回', x.id, 'danger');
              }
              return canRequest && ['FIRST', 'FINAL'].includes(String(x.state))
                ? button('withdraw', '撤回', x.id)
                : '';
            },
          ),
        )
      );
    }
    case 14:
      return (
        box(
          '直接授权评审',
          tools(
            input('days', '复评周期（天）', '30', 'number') +
              button('campaign', '立即盘点并启用周期评审', '', 'primary') +
              reason(),
          ) + '<p>同一角色只生成一条未完成任务，不能自审。收回直接来源后，其他授权来源仍独立有效。</p>',
        ) +
        box(
          '评审记录',
          table(
            m.reviews,
            {
              username: '账号',
              name: '角色',
              opened: '发起时间',
              result: '结论',
              reviewer: '评审人',
              reason: '意见',
            },
            (x) => (x.result ? '' : button('keep', '保留', x.id) + button('remove', '收回', x.id, 'danger')),
          ),
        ) +
        inventory()
      );
    case 15:
      return (
        (admin
          ? box(
              '注册受控应用',
              tools(
                input('code', '应用编码', 'reports') +
                  input('name', '应用名称', '经营报表') +
                  roles() +
                  button('register', '注册', '', 'primary'),
              ) +
                '<p>使用当前企业和所选应用的角色校验准入。示例接入页使用现有登录会话，不创建外部 OAuth 客户端。</p>',
            )
          : '') +
        box(
          '接入目录',
          table(
            m.applications,
            { code: '编码', name: '应用', required: '准入角色', enabled: '状态' },
            (x) =>
              (x.enabled ? button('launch', '访问', x.id) : '') +
              (admin ? button('toggle', x.enabled ? '停用' : '启用', x.id) : ''),
          ),
        ) +
        '<div id="result"></div>'
      );
    case 16:
      return (
        box(
          '角色策略快照',
          tools(roles() + button('snapshot', '保存当前版本', '', 'primary')) +
            '<p>角色、权限包保存前自动留档。恢复将保留回滚前的快照并产生新修订号。</p>',
        ) +
        box(
          '历史版本',
          table(
            m.versions,
            {
              id: '版本编号',
              revision: '原修订',
              name: '策略',
              amount: '金额权限',
              rules: '规则数',
              actor: '留档人',
              saved: '时间',
            },
            (x) => button('restore', '恢复该版本', x.id),
          ),
        )
      );
    case 17:
      return box(
        '在线权限同步',
        '<p>当前修订 V' +
          m.revision +
          '。每 3 秒检查可见页面的权限变化。保持 ERP 或 OA 打开，在另一窗口修改直接角色，观察菜单和单据自动刷新。</p>',
      );
    case 18:
      return (
        box(
          '本企业 · ERP 与 OA',
          table(m.dashboard, {
            app: '应用',
            members: '授权人数',
            pending: '待审批',
            active: '限时授权',
            reviews: '待评审',
            enabled: '已接入',
          }),
        ) +
        box(
          '最近变更 · ' + esc(value('app').toUpperCase()),
          table(m.events, {
            revision: '版本',
            actor: '操作人',
            action: '类型',
            detail: '明细',
            created_at: '时间',
          }),
        ) +
        inventory()
      );
    default:
      return box('员工入口', '当前章节仅开放管理员实验。请登录 iam-admin 使用授权模拟。');
  }
}
function render() {
  const m = model;
  const allowed = Object.keys(titleMap)
    .map(Number)
    .filter((n) => n <= m.stage && (m.manager || [12, 13, 15, 17].includes(n)));
  if (!allowed.includes(selected)) {
    selected = allowed.at(-1) ?? 0;
  }
  el('tabs').innerHTML = allowed
    .map((n) => `<button data-tab="${n}" aria-current="${n === selected}">${titleMap[n]}</button>`)
    .join('');
  el('identity').textContent = m.manager ? '权限管理员' : m.lead ? '业务主管' : '企业成员';
  el('stage').textContent = 'CH' + String(m.stage).padStart(2, '0') + '　/　V' + m.revision;
  el('content').innerHTML = view();
}
function message(text: string, error = false) {
  el('notice').className = error ? 'error' : '';
  el('notice').textContent = text;
}
async function request(path: string, body?: unknown) {
  const res = await fetch('/governance/' + path, {
    method: body ? 'POST' : 'GET',
    headers: {
      'Content-Type': 'application/json',
      'X-CSRF-TOKEN': document.querySelector<HTMLMetaElement>('meta[name=csrf]')!.content,
    },
    body: body ? JSON.stringify(body) : undefined,
    redirect: 'error',
  });
  const data = await res.json();
  if (!res.ok) {
    throw Error(data.message || '请求未完成');
  }
  return data;
}
async function refresh(note = '') {
  const token = ++generation;
  el('content').replaceChildren();
  try {
    const result = await request('overview?app=' + value('app') + '&tenant=' + value('tenant'));
    if (token !== generation) {
      return;
    }
    model = result;
    render();
    message(note);
  } catch (e) {
    message(String(e), true);
  }
}
function diff(result: {
  before: string[];
  after: string[];
  changes: { permission: string; before: Item[]; after: Item[] }[];
  conflicts: string[];
}) {
  const describe = (rules: Item[]) =>
    rules
      .map((x) => x.source + ' · ' + x.scope + (x.customOrg ? ' #' + x.customOrg : '') + ' · ' + x.amount)
      .join(' / ') || '无';
  return box(
    '模拟结果 · ' + result.changes.length + ' 项差异',
    '<p>' +
      esc(result.before.join('、') || '无') +
      ' → ' +
      esc(result.after.join('、') || '无') +
      '</p><strong>' +
      esc(result.conflicts.join('；')) +
      '</strong>' +
      table(
        result.changes.map((x) => ({
          permission: x.permission,
          before: describe(x.before),
          after: describe(x.after),
        })),
        { permission: '权限码', before: '变更前', after: '变更后' },
      ),
  );
}
document.addEventListener('click', async (ev) => {
  const b = (ev.target as HTMLElement).closest('button');
  if (!b || busy) {
    return;
  }
  if (b.dataset.tab) {
    selected = Number(b.dataset.tab);
    render();
    message('');
    return;
  }
  const op = b.dataset.op;
  if (!op) {
    return;
  }
  if (
    ['restore', 'unassign', 'remove', 'revoke', 'toggle', 'assign'].includes(op) &&
    !confirm('确认执行「' + b.textContent + '」？')
  ) {
    return;
  }
  busy = true;
  b.disabled = true;
  const token = generation;
  try {
    const tenant = Number(value('tenant'));
    const id = Number(b.dataset.id);
    if (op === 'launch') {
      const result = await request('apps/' + id + '?tenant=' + tenant);
      if (token === generation) {
        el('result').innerHTML = box(
          result.name,
          '已通过准入校验 · 企业 ' + tenant + ' · V' + result.revision,
        );
      }
      return;
    }
    const result = await request('actions', {
      op,
      tenant,
      id,
      app: value('app'),
      revision: model.revision,
      role: Number(value('role')),
      subject: op === 'REQUEST' ? model.subject : value('subject'),
      seconds: Number(value(op === 'campaign' ? 'days' : 'seconds')),
      reason: value('reason'),
      code: value('code'),
      name: value('name'),
    });
    if (token !== generation) {
      return;
    }
    if (op.startsWith('preview')) {
      el('preview').innerHTML = diff(result);
      message('模拟完成，当前授权未改变');
    } else {
      await refresh('已完成 · V' + result.revision);
    }
  } catch (err) {
    message(String(err), true);
  } finally {
    busy = false;
    b.disabled = false;
  }
});
for (const id of ['tenant', 'app', 'refresh']) {
  el(id).addEventListener(id === 'refresh' ? 'click' : 'change', () => void refresh());
}
setInterval(async () => {
  if (!model || model.stage < 17 || busy || document.hidden) {
    return;
  }
  try {
    const v = await request('revision');
    if (v !== model.revision && !busy) {
      if (document.querySelector('article input:focus,article select:focus')) {
        message('权限版本已变更，请刷新后重新核对');
      } else {
        await refresh('已同步至 V' + v);
      }
    }
  } catch (err) {
    message(String(err), true);
  }
}, 3000);
void refresh();
