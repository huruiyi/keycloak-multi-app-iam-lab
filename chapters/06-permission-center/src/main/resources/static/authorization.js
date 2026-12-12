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

const membership = document.querySelector('#membership > form');
if (membership) {
    const {tenant, organization} = membership.elements;
    linkOptions(tenant, organization);
}

const authorization = document.querySelector('#authorization > form');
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
