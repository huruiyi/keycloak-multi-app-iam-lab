function handleSubmit(event: SubmitEvent) {
  event.preventDefault();

  const password = document.querySelector<HTMLInputElement>('#password')!.value;
  const confirmPassword = document.querySelector<HTMLInputElement>('#confirmPassword')!.value;
  const errorDiv = document.getElementById('error-message')!;
  const successDiv = document.getElementById('success-message')!;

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
  const submitBtn = document.querySelector<HTMLButtonElement>('#registerForm .btn')!;

  submitBtn.textContent = '正在注册...';
  submitBtn.disabled = true;

  // 提交表单（使用传统表单提交，自动包含CSRF token）
  const form = document.querySelector<HTMLFormElement>('#registerForm')!;
  form.submit();

  return false;
}
