(function(){
  // Simple fallback avatar for game thumbnails if DB has no assets
  document.querySelectorAll('.game-thumb').forEach(function(el){
    var bg = (el.style && el.style.backgroundImage) ? el.style.backgroundImage : '';
    if(bg && bg !== 'none') return;

    var label = el.getAttribute('data-fallback') || 'Game';
    var initial = label.trim().charAt(0).toUpperCase() || 'G';

    el.innerHTML = '<span class="thumb-initial">'+initial+'</span>';
  });

  // Optional jackpot animation (visual only)
  var jEl = document.getElementById('jackpotValue');
  if(!jEl) return;
  var target = parseInt(jEl.getAttribute('data-value') || '0', 10);
  if(!isFinite(target) || target <= 0) return;

  var start = Math.max(0, Math.floor(target * 0.85));
  var current = start;
  var durationMs = 900;
  var startTime = performance.now();

  function fmt(n){
    return n.toString().replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  }

  function tick(now){
    var t = Math.min(1, (now - startTime) / durationMs);
    // easeOutCubic
    var eased = 1 - Math.pow(1 - t, 3);
    current = Math.floor(start + (target - start) * eased);
    jEl.textContent = fmt(current);
    if(t < 1) requestAnimationFrame(tick);
  }

  requestAnimationFrame(tick);
})();
