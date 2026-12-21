const grantForm = document.querySelector<HTMLFormElement>('form.row');
if (grantForm) {
  const { target, role, grant } = grantForm.elements as HTMLFormControlsCollection & {
    target: HTMLSelectElement;
    role: HTMLSelectElement;
    grant: HTMLButtonElement;
  };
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
