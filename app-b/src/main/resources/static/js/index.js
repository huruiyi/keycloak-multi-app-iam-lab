// Generated from frontend/index.ts by pnpm run build
"use strict";
// 测试会话状态
function testSessionStatus() {
    const output = document.getElementById('debug-output');
    if (output) {
        output.textContent = '正在检查会话状态...';
    }
    fetch('/api/session/status')
        .then((response) => response.json())
        .then((data) => {
        const result = '会话状态检查结果:\n' + JSON.stringify(data, null, 2);
        if (output) {
            output.textContent = result;
        }
    })
        .catch((error) => {
        const result = '会话状态检查失败:\n' + error.toString();
        if (output) {
            output.textContent = result;
        }
    });
}
// 清理localStorage中的退出信号（只清理跨标签页通信用的信号）
function clearLogoutSignals() {
    localStorage.removeItem('logout_signal');
    alert('已清理退出登录信号');
}
// 在开发环境中添加调试功能
document.addEventListener('DOMContentLoaded', function () {
    // 如果按下Ctrl+Shift+S，显示会话状态
    document.addEventListener('keydown', function (e) {
        if (e.ctrlKey && e.shiftKey && e.key === 'S') {
            testSessionStatus();
        }
        else if (e.ctrlKey && e.shiftKey && e.key === 'C') {
            clearLogoutSignals();
        }
    });
    // 页面加载时自动检查会话状态（仅在控制台）
    testSessionStatus();
});
