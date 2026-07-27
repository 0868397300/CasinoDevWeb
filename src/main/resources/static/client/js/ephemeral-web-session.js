(() => {
  'use strict';

  // Trang chủ/client là tab chủ sở hữu phiên Web. Tab game chỉ được gia hạn
  // phiên khi vẫn còn ít nhất một tab chủ đang mở. Vì vậy:
  // - chuyển qua lại giữa tab chủ và tab game không logout;
  // - đóng riêng tab game không ảnh hưởng tab chủ;
  // - đóng tab chủ cuối cùng mới bắt đầu đếm lease để tự logout.
  const MAIN_TAB_PREFIX = 'casino.session.main-tab.';
  const GAME_TAB_PREFIX = 'casino.session.game-tab.';
  const MAIN_TAB_TTL_MS = 180000;
  const GAME_TAB_TTL_MS = 30000;
  const TAB_PULSE_MS = 5000;
  const HEARTBEAT_MS = 10000;

  const isGameWindow = document.body?.dataset?.casinoSessionWindow === 'game';
  const tabPrefix = isGameWindow ? GAME_TAB_PREFIX : MAIN_TAB_PREFIX;
  const tabTtl = isGameWindow ? GAME_TAB_TTL_MS : MAIN_TAB_TTL_MS;
  const tabId = `${Date.now()}-${Math.random().toString(36).slice(2)}`;
  const tabKey = tabPrefix + tabId;

  let heartbeatId = 0;
  let tabPulseId = 0;
  let requestRunning = false;
  let closingSent = false;
  let lastEpoch = Date.now();
  let externalPaymentUntil = 0;

  function pulseTab() {
    try {
      localStorage.setItem(tabKey, String(Date.now()));
      pruneStaleTabs(MAIN_TAB_PREFIX, MAIN_TAB_TTL_MS);
      pruneStaleTabs(GAME_TAB_PREFIX, GAME_TAB_TTL_MS);
    } catch (_) {
      // localStorage có thể bị chặn; lease server vẫn là fallback.
    }
  }

  function pruneStaleTabs(prefix, ttlMs) {
    const now = Date.now();
    try {
      for (let i = localStorage.length - 1; i >= 0; i -= 1) {
        const key = localStorage.key(i);
        if (!key || !key.startsWith(prefix)) continue;
        const lastSeen = Number(localStorage.getItem(key) || 0);
        if (!Number.isFinite(lastSeen) || now - lastSeen > ttlMs) {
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

  function hasLiveMainTab({ excludeCurrent = false } = {}) {
    const now = Date.now();
    try {
      pruneStaleTabs(MAIN_TAB_PREFIX, MAIN_TAB_TTL_MS);
      for (let i = 0; i < localStorage.length; i += 1) {
        const key = localStorage.key(i);
        if (!key || !key.startsWith(MAIN_TAB_PREFIX)) continue;
        if (excludeCurrent && key === tabKey) continue;
        const lastSeen = Number(localStorage.getItem(key) || 0);
        if (Number.isFinite(lastSeen) && now - lastSeen <= MAIN_TAB_TTL_MS) {
          return true;
        }
      }
      return false;
    } catch (_) {
      // Tab chủ tự biết nó đang mở; tab game thì không được tự giữ phiên khi
      // không xác định được tab chủ.
      return !isGameWindow;
    }
  }

  async function heartbeat() {
    if (requestRunning || document.visibilityState === 'prerender') return;

    // Tab game không sở hữu lease. Khi tab chủ đã đóng, tab game ngừng gia hạn
    // để server bắt đầu đếm thời gian hết phiên.
    if (isGameWindow && !hasLiveMainTab()) return;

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
      // Mất mạng hoặc tab nền tạm thời không được ép logout ngay.
    } finally {
      requestRunning = false;
    }
  }

  function sendClosingBeacon() {
    // Tab game không có quyền rút ngắn lease của tab chủ.
    if (isGameWindow) {
      unregisterCurrentTab();
      return;
    }
    if (closingSent || externalPaymentUntil > Date.now()) return;

    unregisterCurrentTab();
    if (hasLiveMainTab({ excludeCurrent: true })) return;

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
    // Chuyển tab không phải đóng trang. Chỉ gia hạn lại khi tab hiện ra.
    if (document.visibilityState === 'visible') {
      closingSent = false;
      pulseTab();
      heartbeat();
    }
  });
})();
