// 倒计时显示
let countdown = 3;
const countdownElement = document.getElementById('countdown');

const timer = setInterval(function () {
  countdown--;
  if (countdownElement) {
    countdownElement.textContent = String(countdown);
  }

  if (countdown <= 0) {
    clearInterval(timer);
  }
}, 1000);
