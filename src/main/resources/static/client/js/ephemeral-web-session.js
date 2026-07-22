(() => {
  'use strict';

  const baseEpoch = Date.now();
  const resumeEndpoint = `/auth/session/resume?epoch=${encodeURIComponent(baseEpoch)}`;
  const closingEndpoint = `/auth/session/closing?epoch=${encodeURIComponent(baseEpoch)}`;
  let closingSent = false;

  function resume() {
    if (closingSent) return;
    try {
      fetch(resumeEndpoint, {
        method: 'POST',
        credentials: 'same-origin',
        cache: 'no-store',
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
      }).then((response) => {
        if (response.status === 401) {
          window.location.replace('/auth/login?expired=1');
        }
      }).catch(() => {});
    } catch (_) {
      // The normal request filter still protects the session.
    }
  }

  function markClosing(event) {
    if (event && event.persisted) return;
    if (closingSent) return;
    closingSent = true;

    try {
      if (navigator.sendBeacon) {
        const body = new Blob([], { type: 'text/plain;charset=UTF-8' });
        if (navigator.sendBeacon(closingEndpoint, body)) return;
      }
    } catch (_) {
      // Fall through to keepalive fetch.
    }

    try {
      fetch(closingEndpoint, {
        method: 'POST',
        credentials: 'same-origin',
        keepalive: true,
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
      }).catch(() => {});
    } catch (_) {
      // Browser is already terminating; the short server lease expires automatically.
    }
  }

  let heartbeat = 0;

  function startHeartbeat() {
    if (heartbeat) return;
    heartbeat = window.setInterval(resume, 15000);
  }

  resume();
  startHeartbeat();
  window.addEventListener('pageshow', () => {
    closingSent = false;
    resume();
    startHeartbeat();
  });
  window.addEventListener('pagehide', (event) => {
    if (event && event.persisted) return;
    if (heartbeat) {
      window.clearInterval(heartbeat);
      heartbeat = 0;
    }
    markClosing(event);
  }, { capture: true });
})();
