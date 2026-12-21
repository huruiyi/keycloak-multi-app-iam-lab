// Generated from frontend/examples.ts by pnpm run build
"use strict";
const username = document.querySelector('#kc-form-login #username');
const password = document.querySelector('#kc-form-login #password');
if (username && password && !username.readOnly && !username.disabled) {
    for (const button of document.querySelectorAll('.accounts button')) {
        button.addEventListener('click', () => {
            username.value = button.textContent.trim();
            username.dispatchEvent(new Event('input', { bubbles: true }));
            password.value = '';
            password.focus();
        });
    }
}
