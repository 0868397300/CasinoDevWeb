(() => {
  'use strict';

  // Do not use unload/pagehide/beforeunload here. Browsers fire those events for
  // reload, internal navigation, opening VNPay and bfcache, not only for closing.
  // The server keeps a short lease and the same browser can replace its stale
  // session immediately by using the persistent CASINO_WEB_DEVICE cookie.
  let heartbeatId = 0;
  let requestRunning = false;

  async function heartbeat() {
    if (requestRunning || document.visibilityState === 'prerender') return;
    requestRunning = true;
    try {
      const epoch = Date.now();
      const response = await fetch(`/auth/session/resume?epoch=${epoch}`, {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
      });
      if (response.status === 401) {
        window.location.replace('/auth/login?expired=1');
      }
    } catch (_) {
      // Offline/VNPay/background transitions must never force logout.
    } finally {
      requestRunning = false;
    }
  }

  function start() {
    if (!heartbeatId) heartbeatId = window.setInterval(heartbeat, 30000);
  }

  heartbeat();
  start();
  window.addEventListener('pageshow', heartbeat);
  window.addEventListener('online', heartbeat);
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') heartbeat();
  });
})();
