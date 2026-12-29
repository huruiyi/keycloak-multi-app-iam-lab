// 3秒后自动跳转到登录页面
setTimeout(function () {
  window.location.href = '/oauth2/authorization/keycloak';
}, 3000);
