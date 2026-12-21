// Generated from frontend/roles.ts by pnpm run build
"use strict";
const grantForm = document.querySelector('form.row');
if (grantForm) {
    const { target, role, grant } = grantForm.elements;
    function updateGrant() {
        grant.disabled = !target.value || !role.value;
    }
    target.addEventListener('change', () => {
        role.value = '';
        updateGrant();
    });
    role.addEventListener('change', updateGrant);
    updateGrant();
    // 前进或后退时，浏览器可能在 pageshow 之后恢复选项，并且不触发 change。
    window.addEventListener('pageshow', () => requestAnimationFrame(updateGrant));
}
