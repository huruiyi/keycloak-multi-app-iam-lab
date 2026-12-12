const grantForm = document.querySelector('form.row');
if (grantForm) {
    const {target, role, grant} = grantForm.elements;
    function updateGrant() {
        grant.disabled = !target.value || !role.value;
    }
    target.addEventListener('change', () => {
        role.value = '';
        updateGrant();
    });
    role.addEventListener('change', updateGrant);
    updateGrant();
}
