function linkOptions(parent, child, emptyMessage) {
    const options = Array.from(child.options);

    function refresh(selectedValue) {
        const available = options.filter(option =>
            !option.dataset.parent || option.dataset.parent === parent.value);
        child.disabled = !available.some(option => !option.disabled);
        if (child.disabled) {
            child.replaceChildren(new Option(emptyMessage, ''));
            return;
        }
        child.replaceChildren(...available);
        child.selectedIndex = 0;
        if (available.some(option => option.value === selectedValue)) {
            child.value = selectedValue;
        }
    }

    parent.addEventListener('change', () => refresh());
    refresh(child.dataset.selected);
}

const membership = document.querySelector('#membership-view > form');
if (membership) {
    const {tenant, organization} = membership.elements;
    linkOptions(tenant, organization);
}

const authorization = document.querySelector('#authorization-view > form');
if (authorization) {
    const {target, tenant, app, role} = authorization.elements;
    linkOptions(target, tenant, '请先加入租户');
    linkOptions(app, role, '该应用暂无可授予的角色');
    const submit = authorization.querySelector('button');
    function updateSubmit() {
        submit.disabled = tenant.disabled || role.disabled;
    }
    authorization.addEventListener('change', updateSubmit);
    updateSubmit();
}

const links = Array.from(document.querySelectorAll('nav a[aria-controls]'));
const users = Array.from(document.querySelectorAll('.user'));
const search = document.querySelector('#search-users');
const notice = document.querySelector('#notice');
let currentUser;
let noticeTimer;

function notify(message) {
    clearTimeout(noticeTimer);
    notice.textContent = message;
    noticeTimer = setTimeout(() => notice.textContent = '', 4500);
}

function showView() {
    // URL 片段只用于选择视图，避免浏览器把面板当成锚点滚动到页首。
    const active = links.find(link => link.hash === location.hash) || links[0];
    for (const link of links) {
        document.getElementById(link.getAttribute('aria-controls')).hidden = link !== active;
        if (link === active) {
            link.setAttribute('aria-current', 'page');
        } else {
            link.removeAttribute('aria-current');
        }
    }
}

function selectUser(button) {
    currentUser = button;
    for (const user of users) {
        const selected = user === button;
        user.setAttribute('aria-pressed', String(selected));
        document.getElementById(user.getAttribute('aria-controls')).hidden = !selected;
    }
    document.querySelector('#no-match').hidden = Boolean(button);
    if (button && membership && authorization) {
        const subject = button.dataset.subject;
        for (const form of [membership, authorization]) {
            const target = form.elements.target;
            if (target.value !== subject && Array.from(target.options).some(option => option.value === subject)) {
                target.value = subject;
                target.dispatchEvent(new Event('change', {bubbles: true}));
            }
        }
    }
}

search.addEventListener('input', () => {
    const query = search.value.trim().toLowerCase();
    for (const user of users) {
        user.hidden = !user.textContent.toLowerCase().includes(query);
    }
    if (!currentUser || currentUser.hidden) {
        selectUser(users.find(user => !user.hidden));
    }
});

for (const user of users) {
    user.addEventListener('click', () => selectUser(user));
}

for (const button of document.querySelectorAll('[data-dialog]')) {
    button.addEventListener('click', () => {
        const dialog = document.getElementById(button.dataset.dialog);
        const form = dialog.querySelector('form');
        form.reset();
        if (dialog.id !== 'create') {
            form.elements.target.value = currentUser.dataset.subject;
        }
        if (dialog.id === 'edit-profile') {
            form.elements.realName.value = button.dataset.name;
            form.elements.email.value = button.dataset.email || '';
            form.elements.phone.value = button.dataset.phone || '';
        }
        if (dialog.id === 'reset-password') {
            dialog.querySelector('[data-username]').textContent = currentUser.querySelector('.identity span').textContent;
        }
        dialog.showModal();
    });
}

for (const button of document.querySelectorAll('[data-close]')) {
    button.addEventListener('click', () => button.closest('dialog').close());
}

const retire = document.querySelector('#retire');
for (const button of document.querySelectorAll('[data-archive]')) {
    button.addEventListener('click', event => {
        event.preventDefault();
        retire.returnValue = '';
        retire.querySelector('[data-username]').textContent = currentUser.querySelector('.identity span').textContent;
        retire.addEventListener('close', () => {
            if (retire.returnValue === 'archive') {
                button.form.requestSubmit(button);
            }
        }, {once: true});
        retire.showModal();
    });
}

for (const button of document.querySelectorAll('[data-copy]')) {
    button.addEventListener('click', async () => {
        const code = button.previousElementSibling;
        try {
            await navigator.clipboard.writeText(code.textContent);
            notify('已复制 Keycloak ID');
        } catch {
            window.getSelection().selectAllChildren(code);
            notify('已选中 Keycloak ID，请手动复制');
        }
    });
}

const formatTime = new Intl.DateTimeFormat('zh-CN', {dateStyle: 'medium', timeStyle: 'medium'});
for (const time of document.querySelectorAll('time')) {
    time.textContent = formatTime.format(new Date(time.dateTime));
}

const selected = document.querySelector('main').dataset.selected;
selectUser(users.find(user => user.dataset.subject === selected) || users[0]);
showView();
window.addEventListener('hashchange', showView);
if (notice.textContent) {
    notify(notice.textContent);
}
