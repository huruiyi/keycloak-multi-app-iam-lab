// Generated from frontend/register.ts by pnpm run build
"use strict";
function handleSubmit(event) {
    event.preventDefault();
    const password = document.querySelector('#password').value;
    const confirmPassword = document.querySelector('#confirmPassword').value;
    const errorDiv = document.getElementById('error-message');
    const successDiv = document.getElementById('success-message');
    // 隐藏之前的消息
    errorDiv.style.display = 'none';
    successDiv.style.display = 'none';
    // 验证密码匹配
    if (password !== confirmPassword) {
        errorDiv.textContent = '两次输入的密码不匹配！';
        errorDiv.style.display = 'block';
        return false;
    }
    // 显示加载状态
    const submitBtn = document.querySelector('#registerForm .btn');
    submitBtn.textContent = '正在注册...';
    submitBtn.disabled = true;
    // 提交表单（使用传统表单提交，自动包含CSRF token）
    const form = document.querySelector('#registerForm');
    form.submit();
    return false;
}
