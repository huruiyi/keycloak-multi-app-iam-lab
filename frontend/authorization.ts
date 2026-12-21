interface HTMLFormControlsCollection {
  app: HTMLSelectElement;
  target: HTMLSelectElement;
  tenant: HTMLSelectElement;
  organization: HTMLSelectElement;
  role: HTMLSelectElement;
  realName: HTMLInputElement;
  email: HTMLInputElement;
  phone: HTMLInputElement;
}
function linkOptions(parent: HTMLSelectElement, child: HTMLSelectElement, emptyMessage = '暂无选项') {
  const options = Array.from(child.options);

  function refresh(selectedValue?: string) {
    const available = options.filter(
      (option) => !option.dataset.parent || option.dataset.parent === parent.value,
    );
    child.disabled = !available.some((option) => !option.disabled);
    if (child.disabled) {
      child.replaceChildren(new Option(emptyMessage, ''));
      return;
    }
    child.replaceChildren(...available);
    child.selectedIndex = 0;
    if (selectedValue !== undefined && available.some((option) => option.value === selectedValue)) {
      child.value = selectedValue;
    }
  }

  parent.addEventListener('change', () => refresh());
  refresh(child.dataset.selected);
}

const membership = document.querySelector<HTMLFormElement>('#membership-view > form');
if (membership) {
  const { target, tenant, organization } = membership.elements;
  linkOptions(tenant, organization);
  target.addEventListener('change', () => (organization.value = ''));
  membership.addEventListener('submit', (event) => {
    if ((event.submitter as HTMLButtonElement)?.value !== 'false' || organization.value !== '0') {
      return;
    }
    event.preventDefault();
    const dialog = document.querySelector<HTMLDialogElement>('#remove-tenant');
    if (!dialog) {
      return;
    }
    const form = dialog.querySelector('form');
    if (!form) {
      return;
    }
    form.elements.target.value = target.value;
    form.elements.tenant.value = tenant.value;
    dialog.querySelector('[data-username]')!.textContent = target.selectedOptions[0].textContent;
    dialog.querySelector('[data-tenant]')!.textContent = tenant.selectedOptions[0].textContent;
    dialog.showModal();
  });
}

const authorization = document.querySelector<HTMLFormElement>('#authorization-view > form');
if (authorization) {
  const { target, tenant, app, role } = authorization.elements;
  linkOptions(target, tenant, '请先加入租户');
  linkOptions(app, role, '该应用暂无可授予的角色');
  target.addEventListener('change', () => (role.value = ''));
  tenant.addEventListener('change', () => (role.value = ''));
}

function updateActions(form: HTMLFormElement) {
  const ready = Array.from(form.querySelectorAll('select')).every(
    (select) => !select.disabled && select.value,
  );
  for (const button of form.querySelectorAll<HTMLButtonElement>('button')) {
    button.disabled = !ready;
  }
}

const links = Array.from(document.querySelectorAll<HTMLAnchorElement>('nav a[aria-controls]'));
const users = Array.from(document.querySelectorAll<HTMLButtonElement>('.user'));
const search = document.querySelector<HTMLInputElement>('#search-users')!;
const notice = document.querySelector<HTMLInputElement>('#notice')!;
let currentUser: HTMLButtonElement | undefined;
let noticeTimer: number;

function notify(message: string) {
  clearTimeout(noticeTimer);
  notice.textContent = message;
  noticeTimer = setTimeout(() => (notice.textContent = ''), 4500);
}

function showView() {
  const dialog = document.querySelector<HTMLDialogElement>('dialog[open]');
  if (dialog) {
    if (dialog.dataset.dirty && !window.confirm('切换页面会放弃尚未保存的内容，是否继续？')) {
      history.pushState(
        null,
        '',
        links.find((link) => link.hasAttribute('aria-current'))?.hash ?? location.hash,
      );
      rememberSelection();
      return;
    }
    dialog.close('');
  }
  // URL 片段只用于选择视图，避免浏览器把面板当成锚点滚动到页首。
  const active = links.find((link) => link.hash === location.hash) || links[0];
  for (const link of links) {
    document.getElementById(link.getAttribute('aria-controls')!)!.hidden = link !== active;
    if (link === active) {
      link.setAttribute('aria-current', 'page');
    } else {
      link.removeAttribute('aria-current');
    }
  }
}

function selectUser(button?: HTMLButtonElement) {
  currentUser = button;
  for (const user of users) {
    const selected = user === button;
    user.setAttribute('aria-pressed', String(selected));
    document.getElementById(user.getAttribute('aria-controls')!)!.hidden = !selected;
  }
  document.querySelector<HTMLInputElement>('#no-match')!.hidden = Boolean(button);
  for (const form of managementForms) {
    const target = form.elements.target;
    const subject = button?.dataset.subject;
    const value = Array.from(target.options).some((option) => option.value === subject)
      ? (subject ?? '')
      : '';
    if (target.value !== value) {
      target.value = value;
      // 只刷新本表单的联动选项，不再触发跨表单的用户选择。
      target.dispatchEvent(new Event('change'));
    }
    updateActions(form);
  }
}

const managementForms = [membership, authorization].filter((f) => f !== null);
for (const form of managementForms) {
  form.addEventListener('change', (event) => {
    if (event.target === form.elements.target) {
      const user = users.find((item) => item.dataset.subject === (event.target as HTMLSelectElement).value);
      if (user?.hidden) {
        search.value = '';
        for (const item of users) {
          item.hidden = false;
        }
      }
      selectUser(user);
    } else {
      updateActions(form);
    }
    rememberSelection();
  });
}

search.addEventListener('input', () => {
  const query = search.value.trim().toLowerCase();
  for (const user of users) {
    user.hidden = !user.textContent.toLowerCase().includes(query);
  }
  if (!currentUser || currentUser.hidden) {
    selectUser(users.find((user) => !user.hidden));
    rememberSelection();
  }
});

for (const user of users) {
  user.addEventListener('click', () => {
    selectUser(user);
    rememberSelection();
  });
}

for (const button of document.querySelectorAll<HTMLButtonElement>('[data-dialog]')) {
  button.addEventListener('click', () => {
    const dialog = document.getElementById(button.dataset.dialog ?? '') as HTMLDialogElement;
    if (!dialog) {
      return;
    }
    const form = dialog.querySelector('form');
    if (!form) {
      return;
    }
    form.reset();
    delete dialog.dataset.dirty;
    if (dialog.id !== 'create') {
      form.elements.target.value = currentUser?.dataset.subject ?? '';
    }
    if (dialog.id === 'edit-profile') {
      form.elements.realName.defaultValue = button.dataset.name ?? '';
      form.elements.email.defaultValue = button.dataset.email || '';
      form.elements.phone.defaultValue = button.dataset.phone || '';
    }
    if (dialog.id === 'reset-password') {
      dialog.querySelector('[data-username]')!.textContent =
        currentUser?.querySelector('.identity span')?.textContent ?? '';
    }
    dialog.showModal();
  });
}

function warnBeforeLeaving(event: BeforeUnloadEvent) {
  event.preventDefault();
  event.returnValue = true;
}

for (const dialog of document.querySelectorAll('dialog')) {
  function clearWarning() {
    delete dialog.dataset.dirty;
    window.removeEventListener('beforeunload', warnBeforeLeaving);
  }
  dialog.addEventListener('input', () => {
    const fields = dialog.querySelectorAll<HTMLInputElement>('input:not([type=hidden])');
    if (Array.from(fields).some((field) => field.value !== field.defaultValue)) {
      dialog.dataset.dirty = 'true';
      window.addEventListener('beforeunload', warnBeforeLeaving);
    } else {
      clearWarning();
    }
  });
  dialog.addEventListener('submit', clearWarning);
  dialog.addEventListener('close', clearWarning);
}

for (const button of document.querySelectorAll<HTMLButtonElement>('[data-close]')) {
  button.addEventListener('click', () => button.closest('dialog')?.close());
}

const retire = document.querySelector<HTMLDialogElement>('#retire')!;
for (const button of document.querySelectorAll<HTMLButtonElement>('[data-archive]')) {
  button.addEventListener('click', (event) => {
    event.preventDefault();
    retire.returnValue = '';
    retire.querySelector('[data-username]')!.textContent =
      currentUser?.querySelector('.identity span')?.textContent ?? '';
    retire.addEventListener(
      'close',
      () => {
        if (retire.returnValue === 'archive') {
          button.form?.requestSubmit(button);
        }
      },
      { once: true },
    );
    retire.showModal();
  });
}

for (const button of document.querySelectorAll<HTMLButtonElement>('[data-copy]')) {
  button.addEventListener('click', async () => {
    const code = button.previousElementSibling;
    if (!code) {
      return;
    }
    try {
      await navigator.clipboard.writeText(code.textContent ?? '');
      notify('已复制 Keycloak ID');
    } catch {
      window.getSelection()?.selectAllChildren(code);
      notify('已选中 Keycloak ID，请手动复制');
    }
  });
}

const formatTime = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'medium' });
for (const time of document.querySelectorAll('time')) {
  time.textContent = formatTime.format(new Date(time.dateTime));
}

// 历史记录只保存管理表单的选项值，不保存弹窗内的资料或密码。
function rememberSelection() {
  const selection: Record<string, unknown> = { subject: currentUser?.dataset.subject };
  for (const form of managementForms) {
    const fields = Array.from(form.querySelectorAll('select'), (select) => [select.name, select.value]);
    selection[form.parentElement!.id] = Object.fromEntries(fields);
  }
  history.replaceState({ ...history.state, selection }, '');
}

function restoreSelection(reload = false) {
  const saved = history.state?.selection;
  const subject = saved?.subject || document.querySelector('main')?.dataset.selected;
  const user = users.find((item) => item.dataset.subject === subject);
  selectUser(user || users[0]);
  if (!saved || !user) {
    return;
  }

  // 按表单顺序先恢复父项、重建候选列表，再恢复仍属于该范围的子项。
  for (const form of managementForms) {
    const values = saved[form.parentElement!.id];
    if (!values || values.target !== subject) {
      continue;
    }
    for (const select of form.querySelectorAll('select')) {
      // 前进和后退可以还原完整表单，刷新后必须重新选择角色或操作范围。
      const reset = reload && (select.name === 'role' || select.name === 'organization');
      select.value = reset ? '' : values[select.name];
      select.dispatchEvent(new Event('change'));
      if (select.disabled || !select.value) {
        break;
      }
    }
    updateActions(form);
  }
}

const reloading =
  (performance.getEntriesByType('navigation')[0] as PerformanceNavigationTiming)?.type === 'reload';
restoreSelection(reloading);
rememberSelection();
window.addEventListener('pagehide', rememberSelection);
window.addEventListener('pageshow', (event) => {
  if (event.persisted) {
    restoreSelection();
  }
});
showView();
window.addEventListener('hashchange', () => {
  showView();
  rememberSelection();
});
if (notice.textContent) {
  notify(notice.textContent);
}
