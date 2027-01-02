'use strict';
type Control = HTMLElement & {
  value: string;
  disabled: boolean;
  checked: boolean;
  content: string;
  showModal(): void;
  close(): void;
  open: boolean;
};
const $ = (q: string, root: ParentNode = document) => root.querySelector<Control>(q)!;
const $$ = (q: string, root: ParentNode = document) => Array.from(root.querySelectorAll<Control>(q));
const app = document.body.dataset.app ?? '';
const workspace = $('#main'),
  dialog = $('#dialog');
const e = (v: unknown) =>
  String(v ?? '').replace(
    /[&<>"']/g,
    (ch) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[ch]!,
  );
const paths: Record<string, string> = {
  wallet:
    'M20 8V5a1 1 0 0 0-1-1H5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h15V8H5a2 2 0 0 1-2-2 M21 12h-5a2 2 0 0 0 0 4h5z',
  stamp: 'M4 20h16M4 17v-2a2 2 0 0 1 2-2h4c0-4-2-4-2-7a4 4 0 0 1 8 0c0 3-2 3-2 7h4a2 2 0 0 1 2 2v2z',
  calendar: 'M3 5h18v16H3zM7 3v4m10-4v4M3 10h18M7 14h2m3 0h2m-7 3h2',
  case: 'M3 7h18v13H3zM8 7V4h8v3M3 12q9 4 18 0M12 12v4',
  cart: 'M2 4h3l3 11h11l2-8H6M9 19a1.3 1.3 0 1 0 .01 0M18 19a1.3 1.3 0 1 0 .01 0',
  warehouse: 'M3 21V8l9-5 9 5v13M7 21V10h10v11M7 14h10M7 18h10',
  truck: 'M2 17V5h12v12H9m5-9h4l4 5v4h-2m-14 0H2m5-1a2.5 2.5 0 1 0 .01 0m10 0a2.5 2.5 0 1 0 .01 0',
  book: 'M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14',
  checklist: 'M4 4h16v17H4zM9 3h6v4H9zM8 13l3 3 5-6',
  matrix: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
  box: 'M3 7l9-5 9 5v10l-9 5-9-5z M3 7l9 5 9-5M12 12v10 M7 4.8l9 5',
  people:
    'M15 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M8.5 3a4 4 0 1 0 .01 8 4 4 0 1 0-.01-8 M16 3a4 4 0 0 1 0 8 M22 21v-2a4 4 0 0 0-4-4',
  tree: 'M8 3h8v5H8z M12 8v4H5v4m7-4h7v4 M2 16h6v5H2zM16 16h6v5h-6z',
  clock: 'M3 12a9 9 0 1 0 2-6L3 8M3 3v5h5 M12 7v5l3 2',
  search: 'M10.5 3a7.5 7.5 0 1 0 .01 15 7.5 7.5 0 1 0-.01-15 M16 16l5 5',
  folder: 'M3 6a2 2 0 0 1 2-2h5l3 3h6a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z',
  copy: 'M9 9h12v12H9zM5 15H3V3h12v2',
  plus: 'M12 5v14M5 12h14',
  arrow: 'M9 6l6 6-6 6',
  link: 'M14 4h6v6M20 4 10 14M10 5H4v15h15v-6',
  company: 'M4 21V3h12v18M16 9h5v12M2 21h21M8 7h4M8 11h4M8 15h4',
  logout: 'M10 4H4v16h6M8 12h13m-5-5 5 5-5 5',
  file: 'M5 3h9l5 5v13H5zM14 3v6h5M9 13h6M9 17h4',
  tune: 'M4 7h5M13 7h7M4 17h10M18 17h2M9 4v6h4V4zM14 14v6h4v-6z',
  compare: 'M3 7h17l-4-4M21 17H4l4 4',
  tick: 'M5 12l4 4L19 6',
  export: 'M12 3v12m-5-5 5 5 5-5 M4 15v6h16v-6',
  close: 'M6 6l12 12M6 18 18 6',
  menu: 'M3 5h18M3 12h18M3 19h18',
  reset: 'M4 11a8 8 0 1 1 1 6 M4 4v7h6',
  key: 'M14 3a6 6 0 1 1-3 11L4 21H2v-5l6-6a6 6 0 0 1 6-7M16 7h.1',
};
const icon = (name: string) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${paths[name]}"/></svg>`;
const btn = (id: string, text: unknown, symbol = '', cl = '') =>
  `<button type="button" class="${cl}" data-cmd="${id}">${symbol ? icon(symbol) : ''}${text}</button>`;
const opt = (val: unknown, text: unknown, active?: unknown) =>
  `<option value="${e(val)}" ${String(val) === String(active) ? 'selected' : ''}>${e(text)}</option>`;
const opts = (arr: { id: unknown; name: string }[], id?: unknown) =>
  arr.map((x) => opt(x.id, x.name, id)).join('');
const empty = (msg: unknown) => `<div class="empty">${e(msg)}</div>`;
const searchBox = (id: string, placeholder: string, value = '') =>
  `<label class="search">${icon('search')}<input type="search" aria-label="${placeholder}" id="${id}" placeholder="${placeholder}" value="${e(value)}"></label>`;
const scopes: Record<string, string> = {
  OWN: '仅本人',
  DEPT: '本部门',
  TREE: '本部门及下级',
  TENANT: '整个租户',
  CUSTOM: '指定部门',
};
const fieldModes: Record<string, string> = { HIDDEN: '隐藏金额', VIEW: '金额只读', EDIT: '金额可编辑' };
const scopeName = (v: string) => scopes[v?.split(':')[0]] ?? '未授权';
const actionNames: Record<string, string> = {
  read: '查看',
  create: '新增',
  update: '编辑',
  delete: '删除',
  approve: '审核',
  reject: '驳回',
  import: '导入',
  export: '导出',
};
$('#logout').innerHTML = icon('logout');
$('#logout').onclick = () => $('#logout-options').showModal();
$('#cancel-logout').onclick = () => $('#logout-options').close();
const logoutForm = $('#logout-options form');
for (const button of $$('button[type=submit]', logoutForm)) {
  button.insertAdjacentHTML('afterbegin', icon(button.value === 'local' ? 'logout' : 'matrix'));
  button.insertAdjacentHTML('beforeend', icon('arrow'));
}
// 保留提交按钮的 scope 值，避免禁用按钮后浏览器漏传退出范围。
logoutForm.addEventListener('submit', (event) => {
  if (logoutForm.ariaBusy === 'true') {
    event.preventDefault();
  } else {
    logoutForm.ariaBusy = 'true';
  }
});
window.addEventListener('pageshow', () => logoutForm.removeAttribute('aria-busy'));
const originBase =
  Number(document.body.dataset.stage) >= 9 ? Math.floor(Number(location.port) / 10) * 10 : 18800;
$('#links').innerHTML =
  '<small>应用入口</small>' +
  [
    ['erp', 'ERP 业务平台', originBase + 1],
    ['oa', 'OA 协同办公', originBase + 2],
    ['center', '统一权限中心', originBase + 3],
  ]
    .filter((a) => a[0] !== app)
    .map(
      ([, name, port]) =>
        `<a href="http://localhost:${port}/" target="_blank" rel="noopener">${name}${icon('link')}</a>`,
    )
    .join('');
let timer: number;
function toast(message: string, error = false) {
  clearTimeout(timer);
  const box = $('#toast');
  box.textContent = message;
  box.className = error ? 'error' : 'success';
  timer = setTimeout(() => (box.className = ''), 4200);
}
let sessionEnded = false;
async function api(url: string, body?: unknown, method = body === undefined ? 'GET' : 'POST') {
  const expired = '登录已过期，请刷新后重新登录。';
  if (sessionEnded) {
    throw Error(expired);
  }
  const r = await fetch(url, {
    signal: AbortSignal.timeout(15000),
    method,
    headers: {
      Accept: 'application/json',
      'Content-Type': 'application/json',
      'X-CSRF-TOKEN': $('meta[name=csrf]').content,
    },
    body: JSON.stringify(body),
    redirect: 'manual',
  });
  if (r.type === 'opaqueredirect' || r.status === 401) {
    if (dialog.open) {
      dialog.close();
    }
    sessionEnded = true;
    showFailure(Error(expired));
    throw Error(expired);
  }
  const raw = await r.text();
  if (sessionEnded) {
    throw Error(expired);
  }
  if (r.status >= 500) {
    throw Error('服务暂时不可用，请稍后重试。');
  }
  if (!r.ok) {
    let reason;
    try {
      reason = JSON.parse(raw).message;
    } catch {
      /* 空响应时使用状态码提示 */
    }
    throw Error(
      reason ||
        (r.status === 403 ? '页面过期或当前账号没有操作权限，请刷新。' : '请求失败，请核对输入或重试。'),
    );
  }
  return raw ? JSON.parse(raw) : null;
}
function issue(err: unknown) {
  const reason = err instanceof Error ? err.message : String(err);
  if (dialog.open) {
    $('#alert').textContent = reason;
  } else {
    toast(reason, true);
  }
}
function showFailure(err: unknown) {
  workspace.innerHTML = `<article class="message"><img src="/mark.svg" width="42" alt=""><h2>暂时无法打开</h2>
        <p>${e(err instanceof Error ? err.message : String(err))}</p><button onclick="location.reload()">重新加载</button>
        <button class="primary" onclick="document.getElementById('logout').click()">退出登录</button></article>`;
}
function modal(
  title: string,
  content: string,
  submit?: ((fields: Record<string, string>) => unknown) | null,
  ok = '确认',
  wide = false,
) {
  dialog.className = wide ? 'wide' : '';
  dialog.innerHTML = `<form><div class="dialog-head"><h2>${e(title)}</h2>${btn('cancel', '', 'close', 'plain')}</div>
        <div class="dialog-content">${content}</div><div id="alert" role="alert"></div>
        <div class="dialog-foot">${btn('cancel', submit ? '取消' : '关闭')}${submit ? `<button class="primary" type="submit">${ok}</button>` : ''}</div></form>`;
  $('[data-cmd=cancel]', dialog).setAttribute('aria-label', '关闭');
  $$('[data-cmd=cancel]', dialog).forEach((b) => (b.onclick = () => dialog.close()));
  $('form', dialog).onsubmit = async (event) => {
    event.preventDefault();
    if (!submit) {
      return;
    }
    const b = $('[type=submit]', dialog);
    b.disabled = true;
    try {
      const done = await submit(
        Object.fromEntries(new FormData(event.target as HTMLFormElement)) as Record<string, string>,
      );
      if (done !== false) {
        dialog.close();
      }
    } catch (err) {
      issue(err);
    } finally {
      b.disabled = false;
    }
  };
  if (!dialog.open) {
    dialog.showModal();
  }
}
function download(name: string, data: unknown) {
  const url = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' }));
  const a = document.createElement('a');
  a.href = url;
  a.download = name + '.json';
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 2000);
}
function commands(root: HTMLElement | Document, handler: (cmd: string, button: Control) => unknown) {
  root.addEventListener('click', async (event) => {
    const b = (event.target as Element).closest<Control>('[data-cmd]');
    if (!b?.dataset.cmd || b.disabled || !root.contains(b)) {
      return;
    }
    try {
      await handler(b.dataset.cmd, b);
    } catch (err) {
      issue(err);
    }
  });
}
