// Client UI behaviors (desktop-first)
(function () {
  const slider = document.getElementById('promoSlider');
  if (slider) {
    const track = slider.querySelector('.promo-track');
    const slides = track ? Array.from(track.children) : [];
    const dotsRoot = document.getElementById('promoDots');
    let idx = 0;
    const slideCount = slides.filter(s => !s.classList.contains('promo-slide--empty')).length || slides.length;

    function renderDots() {
      if (!dotsRoot || slideCount <= 1) return;
      dotsRoot.innerHTML = '';
      for (let i = 0; i < slideCount; i++) {
        const d = document.createElement('div');
        d.className = 'promo-dot' + (i === 0 ? ' is-active' : '');
        d.addEventListener('click', () => goTo(i));
        dotsRoot.appendChild(d);
      }
    }

    function updateDots() {
      if (!dotsRoot) return;
      const ds = Array.from(dotsRoot.children);
      ds.forEach((d, i) => d.classList.toggle('is-active', i === idx));
    }

    function goTo(i) {
      idx = (i + slideCount) % slideCount;
      if (track) track.style.transform = `translateX(${-idx * 100}%)`;
      updateDots();
    }

    renderDots();
    goTo(0);

    if (slideCount > 1) {
      let timer = setInterval(() => goTo(idx + 1), 5800);
      slider.addEventListener('mouseenter', () => { clearInterval(timer); });
      slider.addEventListener('mouseleave', () => { timer = setInterval(() => goTo(idx + 1), 5800); });
    }
  }

  const revealEls = Array.from(document.querySelectorAll('.reveal-up'));
  if (revealEls.length) {
    const reveal = (entries, observer) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add('is-visible');
          observer.unobserve(entry.target);
        }
      });
    };

    if ('IntersectionObserver' in window) {
      const io = new IntersectionObserver(reveal, {
        threshold: 0.12,
        rootMargin: '0px 0px -40px 0px'
      });
      revealEls.forEach((el) => io.observe(el));
    } else {
      revealEls.forEach((el) => el.classList.add('is-visible'));
    }
  }

  // Smooth anchor scroll
  document.addEventListener('click', (e) => {
    const a = e.target.closest('a[href^="#"]');
    if (!a) return;
    const id = a.getAttribute('href');
    if (!id || id.length < 2) return;
    const el = document.querySelector(id);
    if (!el) return;
    e.preventDefault();
    el.scrollIntoView({ behavior: 'smooth', block: 'start' });
  });
})();
