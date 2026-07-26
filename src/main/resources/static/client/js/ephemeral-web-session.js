(() => {
  'use strict';

  // Không trình duyệt nào bảo đảm request logout sẽ luôn chạy khi tiến trình bị
  // đóng đột ngột. Cơ chế này kết hợp:
  // 1) heartbeat lease ngắn;
  // 2) sendBeacon khi tab cuối cùng đóng;
  // 3) phối hợp nhiều tab để đóng một tab không làm tab còn lại bị đăng xuất.
  // Không dùng sự kiện freeze để nhả phiên vì trình duyệt có thể freeze tab chỉ
  // do người chơi chuyển sang tab game; freeze không đồng nghĩa với đóng web.
  const TAB_PREFIX = 'casino.session.open-tab.';
  const TAB_TTL_MS = 7000;
  const TAB_PULSE_MS = 2000;
  const HEARTBEAT_MS = 10000;
  // Game pages run in a separate tab. They keep the shared session alive, but
  // closing/reloading that tab must never shorten the lease used by the lobby tab.
  const isGameWindow = document.body?.dataset?.casinoSessionWindow === 'game';

  const tabId = `${Date.now()}-${Math.random().toString(36).slice(2)}`;
  const tabKey = TAB_PREFIX + tabId;

  let heartbeatId = 0;
  let tabPulseId = 0;
  let requestRunning = false;
  let closingSent = false;
  let lastEpoch = Date.now();
  let externalPaymentUntil = 0;

  function nowText() {
    return String(Date.now());
  }

  function pulseTab() {
    try {
      localStorage.setItem(tabKey, nowText());
      pruneStaleTabs();
    } catch (_) {
      // localStorage có thể bị chặn ở chế độ riêng tư; lease server vẫn là fallback.
    }
  }

  function pruneStaleTabs() {
    const now = Date.now();
    try {
      for (let i = localStorage.length - 1; i >= 0; i -= 1) {
        const key = localStorage.key(i);
        if (!key || !key.startsWith(TAB_PREFIX)) continue;
        const lastSeen = Number(localStorage.getItem(key) || 0);
        if (!Number.isFinite(lastSeen) || now - lastSeen > TAB_TTL_MS) {
          localStorage.removeItem(key);
        }
      }
    } catch (_) {}
  }

  function unregisterCurrentTab() {
    try {
      localStorage.removeItem(tabKey);
    } catch (_) {}
  }

  function hasAnotherLiveTab() {
    const now = Date.now();
    try {
      pruneStaleTabs();
      for (let i = 0; i < localStorage.length; i += 1) {
        const key = localStorage.key(i);
        if (!key || key === tabKey || !key.startsWith(TAB_PREFIX)) continue;
        const lastSeen = Number(localStorage.getItem(key) || 0);
        if (Number.isFinite(lastSeen) && now - lastSeen <= TAB_TTL_MS) {
          return true;
        }
      }
      return false;
    } catch (_) {
      // Không phối hợp được nhiều tab thì ưu tiên nhả lease nhanh.
      return false;
    }
  }

  async function heartbeat() {
    if (requestRunning || document.visibilityState === 'prerender') return;
    requestRunning = true;
    closingSent = false;
    lastEpoch = Date.now();
    pulseTab();
    try {
      const response = await fetch(`/auth/session/resume?epoch=${lastEpoch}`, {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        keepalive: true,
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
      });
      if (response.status === 401) {
        window.location.replace('/auth/login?expired=1');
      }
    } catch (_) {
      // Mất mạng hoặc chuyển trạng thái nền tạm thời không được tự ép logout.
    } finally {
      requestRunning = false;
    }
  }

  function sendClosingBeacon() {
    if (isGameWindow) return;
    if (closingSent || externalPaymentUntil > Date.now()) return;
    unregisterCurrentTab();
    if (hasAnotherLiveTab()) return;

    closingSent = true;
    const epoch = Date.now();
    lastEpoch = Math.max(lastEpoch, epoch);
    const closingUrl = `/auth/session/closing?epoch=${encodeURIComponent(lastEpoch)}`;
    try {
      if (navigator.sendBeacon) {
        navigator.sendBeacon(closingUrl);
        return;
      }
    } catch (_) {}
    try {
      fetch(closingUrl, {
        method: 'POST',
        credentials: 'same-origin',
        keepalive: true,
        cache: 'no-store',
      }).catch(() => {});
    } catch (_) {}
  }

  function handlePageHide(event) {
    // Trang nằm trong back-forward cache chưa bị đóng; pageshow sẽ tiếp tục phiên.
    if (event && event.persisted) return;
    sendClosingBeacon();
  }

  async function prepareExternalPayment() {
    externalPaymentUntil = Date.now() + (20 * 60 * 1000);
    try {
      const response = await fetch('/auth/session/external-payment', {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        keepalive: true,
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
      });
      return response.ok;
    } catch (_) {
      return false;
    }
  }

  window.CasinoSessionLease = Object.freeze({ prepareExternalPayment });

  function start() {
    pulseTab();
    if (!tabPulseId) tabPulseId = window.setInterval(pulseTab, TAB_PULSE_MS);
    if (!heartbeatId) heartbeatId = window.setInterval(heartbeat, HEARTBEAT_MS);
  }

  heartbeat();
  start();

  window.addEventListener('pageshow', () => {
    closingSent = false;
    pulseTab();
    heartbeat();
  });
  window.addEventListener('online', heartbeat);
  window.addEventListener('pagehide', handlePageHide, { capture: true });
  window.addEventListener('beforeunload', sendClosingBeacon, { capture: true });
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') {
      closingSent = false;
      pulseTab();
      heartbeat();
    }
  });
})();
