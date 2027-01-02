'use strict';
interface NavItem {
  code: string;
  module: string;
  moduleCode: string;
  folder: string;
  name: string;
}
type Choice = { id: number; name: string };
type AccessRule = { scope: string; customOrg: number; amount: string; source: string };
interface Identity {
  org: number;
  tenant: number;
  tenants: Choice[];
  departments: Choice[];
  menus: NavItem[];
  roles: string[];
  rules: Record<string, AccessRule[]>;
  name: string;
  revision: number;
}
type Field = { key: string; type: string; label: string; options: string[] };
interface BusinessRecord {
  id: number;
  org: number;
  title: string;
  author: string;
  reviewer: string;
  status: string;
  version: number;
  details: Record<string, string>;
  amount: number | null;
  actions: string[];
  editAmount: boolean;
}
const stageNumber = Number(document.body.dataset.stage);
const paged = stageNumber >= 10;
let searchTimer: number;
let requestId = 0;
interface Listing {
  total: number;
  rows: BusinessRecord[];
  revision: number;
  operations: Record<string, number>;
  template: { titleLabel: string; amountLabel: string; fields: Field[]; example: string; kind: string };
}
let current: Identity,
  resource: NavItem,
  data: Listing,
  term = '',
  state = '',
  page = 0,
  navTerm = '',
  loading = false;
const statuses: Record<string, string> = { OPEN: '待审核', APPROVED: '已通过', REJECTED: '已驳回' };
const orgName = (id: number) => current.departments.find((d) => d.id === id)?.name;
const docUrl = (path = '', item?: { version: number }) =>
  `/api/documents/${resource.code}${path}?tenant=${current.tenant}` +
  (item ? '&version=' + item.version : '');
const number = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });
const moduleIcons: Record<string, string> = {
  office: 'wallet',
  supplies: 'box',
  seal: 'stamp',
  visitor: 'people',
  hr: 'people',
  attendance: 'clock',
  meeting: 'calendar',
  travel: 'case',
  document: 'file',
  archive: 'folder',
  train: 'book',
  vehicle: 'truck',
  facility: 'tune',
  purchase: 'cart',
  sourcing: 'compare',
  payables: 'wallet',
  stock: 'box',
  warehouse: 'warehouse',
  sales: 'cart',
  finance: 'wallet',
  production: 'tune',
  quality: 'checklist',
  supplier: 'company',
  contract: 'file',
  asset: 'box',
  logistics: 'truck',
  plan: 'calendar',
  project: 'case',
  cost: 'wallet',
  budget: 'wallet',
  equipment: 'tune',
  retail: 'cart',
  settle: 'wallet',
  customer: 'people',
  service: 'checklist',
  data: 'tree',
};
function nav() {
  const term = navTerm.trim().toLowerCase();
  const items: { module: string; moduleCode: string; folder: string; name: string; code: string }[] =
    current.menus.filter((m) =>
      [m.name, m.module, m.folder, m.code].some((value) => value.toLowerCase().includes(term)),
    );
  const groups = Map.groupBy(items, (m) => m.moduleCode);
  const tree = $('#businessNav');
  tree.innerHTML =
    Array.from(groups, ([code, menus]) => {
      const active = resource?.moduleCode === code;
      const folders = Map.groupBy(menus, (m) => m.folder);
      const expanded = active ? resource.folder : menus[0].folder;
      return (
        `<details class="module" ${term ? 'open' : 'name="business-module"'} ${active && !term ? 'open' : ''}>
            <summary>${icon(moduleIcons[code] || 'folder')}<span>${e(menus[0].module)}</span><span class="count">${menus.length}</span>${icon('arrow')}</summary>` +
        Array.from(
          folders,
          ([folder, list]) =>
            `<details class="branch" ${term || folder === expanded ? 'open' : ''}>
                    <summary>${e(folder)}${icon('arrow')}</summary>` +
            list
              .map((m) => btn('doc|' + m.code, e(m.name), '', m.code === resource?.code ? 'active' : ''))
              .join('') +
            '</details>',
        ).join('') +
        '</details>'
      );
    }).join('') || empty('暂无匹配菜单');
  tree.scrollTop = 0;
  const selected = $('button.active', tree);
  if (selected) {
    selected.setAttribute('aria-current', 'page');
    if (!term) {
      const bottom = selected.getBoundingClientRect().bottom - tree.getBoundingClientRect().bottom;
      if (bottom > 0) {
        tree.scrollTop += bottom + 8;
      }
    }
  }
}
function header() {
  $('#selectors').innerHTML =
    `<label>${icon('company')}<select id="tenant" aria-label="当前租户">${opts(current.tenants, current.tenant)}</select></label>`;
  $('#tenant').onchange = (event) => load(+(event.target as HTMLInputElement).value);
  $('#nav').innerHTML = searchBox('findMenu', '查找业务菜单', navTerm) + '<div id="businessNav"></div>';
  $('#findMenu').oninput = (event) => {
    navTerm = (event.target as HTMLInputElement).value;
    nav();
  };
  nav();
  const trail = resource ? [resource.module, resource.folder, resource.name] : [];
  $('#crumb').innerHTML =
    icon('company') +
    '<span>' +
    app.toUpperCase() +
    '</span>' +
    trail
      .map(
        (part, i) =>
          icon('arrow') +
          (i === trail.length - 1 ? '<b>' + e(part) + '</b>' : '<span>' + e(part) + '</span>'),
      )
      .join('');
}
async function load(tenant?: number, code?: string) {
  if (loading) {
    return;
  }
  loading = true;
  workspace.setAttribute('aria-busy', 'true');
  try {
    if (tenant && tenant !== current?.tenant) {
      term = state = '';
      page = 0;
    }
    current = tenant ? await api('/api/tenant?tenant=' + tenant, {}) : await api('/api/me');
    resource = current.menus.find((m) => m.code === (code || resource?.code)) || current.menus[0];
    header();
    if (!resource) {
      workspace.innerHTML =
        empty('当前租户没有可用的菜单，请联系管理员分配角色或切换租户。') +
        btn('reload', '重新加载', 'reset');
      return;
    }
    ++requestId;
    data = await api(docUrl() + pageQuery());
    if (data.revision !== current.revision) {
      throw Error('授权配置刚刚更新，请重新加载。');
    }
    workspace.innerHTML = `<div class="headline"><div><h1>${e(resource.name)}</h1><span class="tag">${kindLabel[data.template.kind]}</span><span class="version">V${data.revision}</span></div>
            <div>${btn('explain', '我的权限', 'key')}${btn('reload', '刷新', 'reset')}${data.operations.create != null ? btn('create', '新增' + e(resource.name), 'plus', 'primary') : ''}</div></div>
            <section class="panel context"><span class="avatar">${e(current.name.slice(0, 1))}</span><strong>${e(current.name)}</strong>
            <span>${e(orgName(current.org))}</span><span class="sep">/</span>
            ${current.roles.map((name) => `<span class="tag">${e(name)}</span>`).join('')}<div class="grow"></div>
            <code>${e(resource.code)}</code></section>
            <section class="panel"><div id="tools">${searchBox('findDocs', '搜索' + e(data.template.titleLabel) + '及其他字段', term)}
            ${filterSelect()}
            <div class="grow"></div>${'import' in data.operations ? btn('import', '导入') : ''}${'export' in data.operations ? btn('export', '导出', 'export') : ''}</div>
            <div id="docs"></div></section>`;
    $('#findDocs').oninput = (ev) => {
      term = (ev.target as HTMLInputElement).value;
      page = 0;
      if (paged) {
        ++requestId;
        clearTimeout(searchTimer);
        searchTimer = window.setTimeout(() => void refreshPage(), 250);
      } else {
        table();
      }
    };
    if ($('#status')) {
      $('#status').onchange = (ev) => {
        state = (ev.target as HTMLInputElement).value;
        page = 0;
        void refreshPage();
      };
    }
    table();
  } catch (err) {
    showFailure(err);
  } finally {
    loading = false;
    workspace.removeAttribute('aria-busy');
  }
}
const workflow = () => data.template.kind === 'workflow';
const kindLabel: Record<string, string> = { workflow: '审批业务', register: '业务台账', report: '查询报表' };
function supports(action: string) {
  if (['read', 'export'].includes(action)) {
    return true;
  }
  if (['approve', 'reject'].includes(action)) {
    return workflow();
  }
  return data.template.kind !== 'report';
}
function filterField() {
  const fields = data.template.fields;
  return (
    fields.find((f) => f.type === 'choice' && f.key !== 'unit') ||
    fields.find((f) => f.key === 'warehouse' || f.type === 'month') ||
    fields.find((f) => ['department', 'supplier', 'area', 'owner', 'team'].includes(f.key))
  );
}
function filterValue(row: BusinessRecord) {
  return workflow() ? row.status : row.details[filterField()?.key ?? ''];
}
function filterSelect() {
  const f = filterField();
  if (!workflow() && (paged || !f)) {
    return '';
  }
  const label = workflow() ? '审批状态' : (f?.label ?? '');
  const values = workflow()
    ? Object.keys(statuses)
    : [...new Set(data.rows.map(filterValue).filter(Boolean))].sort();
  if (!values.includes(state)) {
    state = '';
  }
  return (
    `<select aria-label="${e(label)}" id="status">${opt('', '全部' + label, state)}` +
    values.map((v) => opt(v, workflow() ? statuses[String(v)] : v, state)).join('') +
    '</select>'
  );
}
function cell(f: Field, value: string) {
  if (!value) {
    return '—';
  }
  if (f.type === 'choice' && f.key !== 'unit') {
    const tone = ['已签离', '已结束', '已完成', '启用', '合格', '已交付'].includes(value)
      ? 'green'
      : ['已取消', '停用', '不合格', '异常'].includes(value)
        ? 'REJECTED'
        : '';
    return `<span class="tag ${tone}">${e(value)}</span>`;
  }
  if (f.type === 'datetime-local') {
    return e(value.replace('T', ' '));
  }
  return e(value);
}
const currency = (d: BusinessRecord) => (d.amount == null ? '••••' : number.format(d.amount));
function pageQuery() {
  return paged ? '&' + new URLSearchParams({ q: term, status: state, page: String(page) }) : '';
}
async function refreshPage() {
  if (!paged) {
    table();
    return;
  }
  const request = ++requestId;
  try {
    const listing: Listing = await api(docUrl() + pageQuery());
    if (request !== requestId) {
      return;
    }
    if (listing.revision !== current.revision) {
      await load();
      return;
    }
    data = listing;
    table();
  } catch (err) {
    if (request === requestId) {
      showFailure(err);
    }
  }
}
function table() {
  const { titleLabel, amountLabel, fields } = data.template;
  const query = term.trim().toLowerCase();
  const rows = paged
    ? data.rows
    : data.rows.filter(
        (d) =>
          (!state || filterValue(d) === state) &&
          [
            '#' + d.id,
            d.title,
            orgName(d.org),
            d.author,
            d.reviewer,
            d.amount,
            statuses[d.status],
            ...Object.values(d.details).map((v) => String(v).replace(/(\d{2})T(\d{2}:)/, '$1 $2')),
          ].some((v) =>
            String(v ?? '')
              .toLowerCase()
              .includes(query),
          ),
      );
  const total = paged ? data.total : rows.length;
  const pages = Math.max(1, Math.ceil(total / 12));
  if (paged && page >= pages) {
    page = pages - 1;
    void refreshPage();
    return;
  }
  page = Math.max(0, Math.min(pages - 1, page));
  const actions = rows.some((d) => d.actions.length);
  const header = [
    titleLabel,
    ...fields.map((f) => f.label),
    amountLabel,
    workflow() ? '审批状态' : null,
    actions ? '操作' : null,
  ];
  $('#docs').innerHTML =
    (!rows.length
      ? empty(query || state ? '没有匹配的记录。' : '当前范围内没有记录。')
      : `
        <div class="records"><table><thead><tr>${header
          .filter(Boolean)
          .map((h) => '<th>' + e(h) + '</th>')
          .join('')}</tr></thead>
        <tbody>${rows
          .slice(paged ? 0 : page * 12, paged ? 12 : page * 12 + 12)
          .map(
            (d) =>
              `<tr><td>${btn('detail|' + d.id, e(d.title), '', 'record-name')}
            ${workflow() ? `<small>#${d.id} · ${e(orgName(d.org))} / ${e(d.author)}</small>` : ''}</td>
        ${fields.map((f) => `<td>${cell(f, d.details[f.key])}</td>`).join('')}
        ${amountLabel ? `<td class="amount">${currency(d)}</td>` : ''}
        ${workflow() ? `<td><span class="tag ${d.status}">${statuses[d.status]}</span>${d.reviewer ? `<small>${e(d.reviewer)}</small>` : ''}</td>` : ''}
        ${actions ? `<td class="row-actions">${d.actions.map((a) => btn(a + '|' + d.id, actionNames[a], '', a === 'delete' ? 'text danger' : 'text')).join('') || '—'}</td>` : ''}</tr>`,
          )
          .join('')}
        </tbody></table></div>`) +
    `<div class="pager">共 ${total} 条<div class="grow"></div><button data-cmd="prev" ${!page ? 'disabled' : ''}>上一页</button>
        ${page + 1} / ${pages}<button data-cmd="next" ${page + 1 === pages ? 'disabled' : ''}>下一页</button></div>`;
}
function showDetails(doc: BusinessRecord) {
  const { titleLabel, fields, amountLabel } = data.template;
  const entries = [[titleLabel, e(doc.title)], ...fields.map((f) => [f.label, cell(f, doc.details[f.key])])];
  if (amountLabel) {
    entries.push([amountLabel, currency(doc)]);
  }
  entries.push(['所属部门', e(orgName(doc.org))], ['创建人', e(doc.author)]);
  if (workflow()) {
    entries.push(['审批状态', statuses[doc.status]], ['审核人', e(doc.reviewer || '—')]);
  }
  modal(
    resource.name + ' · #' + doc.id,
    `<dl class="record-info">${entries
      .map(([key, val]) => `<dt>${e(key)}</dt><dd>${val}</dd>`)
      .join('')}</dl>`,
  );
}
function explain() {
  modal(
    resource.name + ' · 我的权限',
    `<p>${e(current.name)} / ${e(current.tenants.find((t) => t.id === current.tenant)?.name)} / ${e(orgName(current.org))}</p>
        <table><thead><tr><th>操作</th><th>来源</th><th>数据范围</th>${data.template.amountLabel ? '<th>金额</th>' : ''}</tr></thead>
        <tbody>${Object.entries(actionNames)
          .filter(([op]) => supports(op))
          .map(([code, label]) => {
            const rules = current.rules[resource.code + ':' + code] || [];
            return rules.length
              ? rules
                  .map(
                    (
                      r,
                    ) => `<tr><td>${label}</td><td>${e(r.source)}</td><td>${e(r.customOrg ? orgName(r.customOrg) : scopeName(r.scope))}</td>
            ${data.template.amountLabel ? `<td>${fieldModes[r.amount]}</td>` : ''}</tr>`,
                  )
                  .join('')
              : `<tr><td>${label}</td><td colspan="${data.template.amountLabel ? 3 : 2}">未授权</td></tr>`;
          })
          .join(
            '',
          )}</tbody></table><p>同一操作的多个授权按并集合并。实际操作还须满足查看范围和当前业务规则。</p>`,
    null,
    '',
    true,
  );
}
async function submit(path: string, body: unknown, method?: string, doc?: { version: number }) {
  await api(docUrl(path, doc), body, method);
  toast('操作已完成');
  await load();
}
function editor(f: Field, value?: string) {
  const name = 'field_' + f.key;
  if (f.type === 'choice') {
    return `<select required name="${name}">${opt('', '请选择', value)}${f.options.map((v) => opt(v, v, value)).join('')}</select>`;
  }
  const numeric = ['integer', 'percent'].includes(f.type);
  const limits = numeric
    ? `min="${f.key === 'qty' ? 1 : 0}" max="${f.type === 'percent' ? 100 : 999999999}" step="1"`
    : 'maxlength="120"';
  return `<input required name="${name}" type="${numeric ? 'number' : f.type}" ${limits} value="${e(value)}">`;
}
function edit(doc?: BusinessRecord) {
  const { titleLabel, amountLabel, example, fields } = data.template;
  const canEdit = amountLabel && (doc ? doc.editAmount : data.operations.create === 2);
  modal(
    (doc ? '编辑' : '新增') + resource.name,
    `<p>${e(resource.module)} / ${e(orgName(doc?.org || current.org))}</p>
        <div class="record-form"><label>${e(titleLabel)}<input name="title" placeholder="${e(example || resource.name)}" maxlength="120" required value="${e(doc?.title)}"></label>
        ${fields.map((f) => `<label>${e(f.label)}${editor(f, doc?.details[f.key])}</label>`).join('')}
        ${
          canEdit
            ? `<label>${e(amountLabel)}（元）<input required type="number" min="0" step="0.01" name="amount" value="${doc?.amount ?? 0}"></label>`
            : amountLabel && doc
              ? `<label>${e(amountLabel)}<input readonly value="${currency(doc)}"></label>`
              : ''
        }</div>
        ${doc?.status === 'REJECTED' ? '<p>保存后将重新提交审核。</p>' : ''}`,
    (v) =>
      submit(
        doc ? '/' + doc.id : '',
        {
          title: v.title,
          amount: canEdit ? Number(v.amount) : null,
          details: Object.fromEntries(fields.map((f) => [f.key, v['field_' + f.key]])),
        },
        doc ? 'PUT' : 'POST',
        doc,
      ),
    '保存',
  );
}
function importRows() {
  const { titleLabel, amountLabel, fields } = data.template;
  const money = amountLabel && data.operations.import === 2;
  const labels = [titleLabel, ...fields.map((f) => f.label), ...(money ? [amountLabel] : [])];
  const sample = fields.map(
    (f) =>
      f.options[0] ||
      {
        date: '2026-12-15',
        month: '2026-12',
        'datetime-local': '2026-12-15T10:30',
        integer: '5',
        percent: '80',
      }[f.type] ||
      f.label,
  );
  const example = [data.template.example || resource.name, ...sample, ...(money ? ['1500'] : [])].join(',');
  return modal(
    '导入' + resource.name,
    `<p>每行一条，按以下顺序用英文逗号或制表符分隔，最多 200 条。</p>
        <strong>${e(labels.join('，'))}</strong>
        ${fields
          .filter((f) => f.options.length)
          .map((f) => `<small>${e(f.label)}可选 ${e(f.options.join('、'))}</small>`)
          .join('')}
        <label>导入内容<textarea name="rows" required rows="6" placeholder="${e(example)}"></textarea></label>`,
    (v) => {
      const rows = v.rows
        .trim()
        .split(/\r?\n/)
        .map((line, i) => {
          const values = line.split(line.includes('\t') ? '\t' : ',').map((s) => s.trim());
          if (values.length !== labels.length || (money && !/^\d+(\.\d{1,2})?$/.test(values.at(-1) ?? ''))) {
            throw Error('请核对第 ' + (i + 1) + ' 行的列数和金额。');
          }
          return {
            title: values[0],
            amount: money ? Number(values.at(-1)) : null,
            details: Object.fromEntries(fields.map((f, j) => [f.key, values[j + 1]])),
          };
        });
      return submit('/import', rows);
    },
    '确认导入',
  );
}
async function exportRows() {
  const { titleLabel, amountLabel, fields } = data.template;
  const rows: BusinessRecord[] = await api(docUrl('/export'));
  download(
    resource.code.replace(':', '-'),
    rows.map((d) => ({
      编号: d.id,
      [titleLabel]: d.title,
      ...Object.fromEntries(fields.map((f) => [f.label, d.details[f.key] ?? null])),
      ...(amountLabel ? { [amountLabel]: d.amount } : {}),
      所属部门: orgName(d.org),
      创建人: d.author,
      ...(workflow() ? { 审批状态: statuses[d.status], 审核人: d.reviewer } : {}),
    })),
  );
}
commands(document, async (cmd) => {
  const [op, id] = cmd.split('|');
  if (op === 'reload') {
    return load();
  }
  if (op === 'doc') {
    page = 0;
    navTerm = term = state = '';
    return load(undefined, id);
  }
  if (op === 'prev' || op === 'next') {
    page += op === 'next' ? 1 : -1;
    return refreshPage();
  }
  if (op === 'explain') {
    return explain();
  }
  if (['create', 'export', 'import'].includes(op) && data?.operations?.[op] == null) {
    return;
  }
  if (op === 'create') {
    return edit();
  }
  if (op === 'export') {
    return exportRows();
  }
  if (op === 'import') {
    return importRows();
  }
  const doc = data?.rows.find((d) => d.id === +id);
  if (!doc) {
    return;
  }
  if (op === 'detail') {
    return showDetails(doc);
  }
  if (!doc.actions.includes(op)) {
    return;
  }
  if (op === 'update') {
    return edit(doc);
  }
  const title = op === 'approve' ? '通过审核' : actionNames[op];
  modal(
    title,
    `<p>确定对 #${doc.id} ${e(doc.title)} 执行「${title}」吗？</p>`,
    () =>
      submit(
        '/' + doc.id + (op === 'delete' ? '' : '/' + op),
        undefined,
        op === 'delete' ? 'DELETE' : 'POST',
        doc,
      ),
    title,
  );
});
load();

if (stageNumber >= 17) {
  let checking = false;
  setInterval(async () => {
    if (checking || loading || !current || document.hidden || sessionEnded) {
      return;
    }
    checking = true;
    try {
      const next: Identity = await api('/api/me');
      if (
        next.revision !== current.revision ||
        next.tenant !== current.tenant ||
        JSON.stringify(next.roles) !== JSON.stringify(current.roles)
      ) {
        if (dialog.open) {
          dialog.close();
        }
        await load();
        toast('权限已更新 · V' + next.revision);
      }
    } catch (err) {
      showFailure(err);
    } finally {
      checking = false;
    }
  }, 3000);
}
