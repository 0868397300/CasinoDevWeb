(() => {
  'use strict';

  // A browser cannot reliably distinguish close from reload/navigation. We use
  // a short closing lease: pagehide shortens the lock, while the next page's
  // newer resume heartbeat immediately restores it. If the browser is really
  // closed, another device can sign in after the short grace period.
  let heartbeatId = 0;
  let requestRunning = false;
  let lastEpoch = Date.now();
  let externalPaymentUntil = 0;

  async function heartbeat() {
    if (requestRunning || document.visibilityState === 'prerender') return;
    requestRunning = true;
    lastEpoch = Date.now();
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
      // Temporary offline/background transitions must not force logout.
    } finally {
      requestRunning = false;
    }
  }

  function markClosing() {
    if (externalPaymentUntil > Date.now()) return;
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
      // Client guard still prevents the destructive pagehide shortening.
      return false;
    }
  }

  window.CasinoSessionLease = Object.freeze({ prepareExternalPayment });

  function start() {
    if (!heartbeatId) heartbeatId = window.setInterval(heartbeat, 15000);
  }

  heartbeat();
  start();
  window.addEventListener('pageshow', heartbeat);
  window.addEventListener('online', heartbeat);
  window.addEventListener('pagehide', markClosing, { capture: true });
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') heartbeat();
  });
})();
