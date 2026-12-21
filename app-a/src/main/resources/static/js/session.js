// Generated from frontend/session.ts by pnpm run build
"use strict";
let checking = false;
async function checkAuthStatus() {
    if (checking) {
        return;
    }
    checking = true;
    try {
        const response = await fetch('/api/session/status', {
            cache: 'no-store',
            redirect: 'manual',
            signal: AbortSignal.timeout(8000),
        });
        if (response.type === 'opaqueredirect' ||
            response.status === 401 ||
            (response.ok && (await response.json()).authenticated === false)) {
            location.replace('/');
        }
    }
    catch {
        // 暂时断网不能证明会话已结束，恢复焦点或下次轮询时重试。
    }
    finally {
        checking = false;
    }
}
if (location.pathname === '/home' || location.pathname.startsWith('/home/')) {
    window.addEventListener('pageshow', (e) => {
        if (e.persisted) {
            void checkAuthStatus();
        }
    });
    window.addEventListener('online', checkAuthStatus);
    window.addEventListener('focus', () => setTimeout(checkAuthStatus, 2000));
    window.addEventListener('storage', (e) => {
        if (e.key === 'logout_signal' && e.newValue === 'true') {
            location.replace('/');
        }
    });
    setTimeout(() => setInterval(checkAuthStatus, 30000), 10000);
}
function signalLogout() {
    try {
        localStorage.setItem('logout_signal', 'true');
        localStorage.removeItem('logout_signal');
    }
    catch {
        // 禁用本地存储时继续提交注销表单，由服务端会话检测兜底。
    }
}
