(() => {
  const STYLE_ID = "qc-effects-runtime-style";

  function ensureStyle() {
    if (document.getElementById(STYLE_ID)) return;
    const style = document.createElement("style");
    style.id = STYLE_ID;
    style.textContent = `
.qcCell.is-win{
  outline:2px solid rgba(255,220,120,.98);
  box-shadow:0 0 0 1px rgba(255,220,120,.42) inset, 0 0 24px rgba(255,215,120,.30), 0 0 38px rgba(255,170,60,.22);
  animation: qcGoldRing 420ms ease-out, qcGoldPulse 920ms ease-in-out infinite;
}
.qcCell.is-win .qcCell__inner{
  background:radial-gradient(circle at 50% 36%, rgba(255,244,200,.36), rgba(255,184,72,.18) 58%, transparent 76%);
  filter:saturate(1.55) brightness(1.34) hue-rotate(-12deg);
}
.qcCell.is-win::before,
.qcCell.is-crack::before{
  content:"";
  position:absolute;
  inset:3px;
  border-radius:12px;
  border:2px solid rgba(255,224,136,.92);
  box-shadow:0 0 8px rgba(255,237,167,.66), inset 0 0 10px rgba(255,214,115,.28);
  pointer-events:none;
}
.qcCell.is-crack .qcCell__inner{
  filter:saturate(1.7) brightness(1.45) hue-rotate(-18deg);
}
.qcCell.is-crack::after{
  content:"";
  position:absolute;
  inset:-6% -4%;
  pointer-events:none;
  opacity:0;
  background:
    linear-gradient(124deg, transparent 0 43%, rgba(255,247,212,.92) 44% 45%, transparent 46% 100%),
    linear-gradient(64deg, transparent 0 52%, rgba(255,245,200,.82) 53% 54%, transparent 55% 100%),
    linear-gradient(168deg, transparent 0 33%, rgba(255,240,190,.78) 34% 35%, transparent 36% 100%),
    linear-gradient(16deg, transparent 0 62%, rgba(255,239,186,.72) 63% 64%, transparent 65% 100%),
    radial-gradient(circle at 48% 51%, rgba(255,255,255,.22) 0 8%, transparent 9% 100%);
  mix-blend-mode:screen;
  filter:drop-shadow(0 0 6px rgba(255,230,150,.55));
  animation: qcCrackFlash 170ms ease-out forwards;
}
.qcCell.is-explode{
  animation: qcExplode 520ms cubic-bezier(.18,.82,.32,1) forwards;
}
.qcCoin{
  position:absolute;
  left:50%;
  top:50%;
  width:16px;
  height:6px;
  border-radius:999px;
  background:radial-gradient(circle at 32% 30%, rgba(255,250,221,.98) 0 22%, rgba(255,219,120,.96) 23% 52%, rgba(235,160,32,.96) 53% 100%);
  border:1px solid rgba(170,98,10,.68);
  box-shadow:0 0 10px rgba(255,215,120,.45), inset 0 0 3px rgba(255,255,255,.35);
  transform:translate(-50%,-50%) rotate(var(--rot,0deg));
  animation: qcCoinBurst 460ms cubic-bezier(.18,.82,.32,1) forwards;
  pointer-events:none;
  z-index:3;
}
@keyframes qcGoldRing{
  0%{ transform:scale(.92); filter:brightness(1.02); }
  100%{ transform:scale(1); filter:brightness(1.12); }
}
@keyframes qcGoldPulse{
  0%,100%{ box-shadow:0 0 0 1px rgba(255,220,120,.32) inset, 0 0 18px rgba(255,215,120,.22), 0 0 30px rgba(255,170,60,.18); }
  50%{ box-shadow:0 0 0 1px rgba(255,230,150,.40) inset, 0 0 28px rgba(255,220,120,.35), 0 0 42px rgba(255,170,60,.26); }
}
@keyframes qcCrackFlash{
  0%{ opacity:0; transform:scale(.96); }
  35%{ opacity:.95; transform:scale(1.02); }
  100%{ opacity:.72; transform:scale(1); }
}
@keyframes qcExplode{
  0%{ transform:scale(1); opacity:1; filter:brightness(1.12) saturate(1.1); }
  28%{ transform:scale(1.12) rotate(-1deg); opacity:1; filter:brightness(1.48) saturate(1.45); }
  54%{ transform:scale(.96) rotate(1deg); opacity:.92; filter:brightness(1.28) saturate(1.28); }
  100%{ transform:scale(.58) rotate(5deg); opacity:0; filter:blur(5px) brightness(1.62); }
}
@keyframes qcCoinBurst{
  0%{ opacity:0; transform:translate(-50%,-50%) rotate(var(--rot,0deg)) scale(.4); }
  20%{ opacity:1; }
  100%{ opacity:0; transform:translate(calc(-50% + var(--tx,0px)), calc(-50% + var(--ty,0px))) rotate(calc(var(--rot,0deg) + 120deg)) scale(1.1); }
}

.qcBurstRing{
  position:absolute;
  left:50%;
  top:50%;
  width:42%;
  aspect-ratio:1;
  border-radius:50%;
  border:2px solid rgba(255,239,174,.94);
  box-shadow:0 0 14px rgba(255,204,80,.72), inset 0 0 12px rgba(255,232,150,.42);
  transform:translate(-50%,-50%) scale(.28);
  animation:qcBurstRing 560ms cubic-bezier(.12,.72,.18,1) forwards;
  pointer-events:none;
  z-index:4;
}
.qcShard{
  position:absolute;
  left:50%;
  top:50%;
  width:8px;
  height:12px;
  background:linear-gradient(145deg,#fff3bd 0 18%,#ffc85f 20% 58%,#d8781d 60% 100%);
  clip-path:polygon(50% 0,100% 42%,68% 100%,0 72%,14% 20%);
  filter:drop-shadow(0 0 5px rgba(255,210,92,.72));
  transform:translate(-50%,-50%) rotate(var(--rot,0deg)) scale(.45);
  animation:qcShardFly var(--dur,620ms) cubic-bezier(.12,.72,.18,1) forwards;
  pointer-events:none;
  z-index:5;
}
@keyframes qcBurstRing{
  0%{opacity:0;transform:translate(-50%,-50%) scale(.24);}
  20%{opacity:1;}
  100%{opacity:0;transform:translate(-50%,-50%) scale(2.45);}
}
@keyframes qcShardFly{
  0%{opacity:0;transform:translate(-50%,-50%) rotate(var(--rot,0deg)) scale(.35);}
  14%{opacity:1;}
  100%{opacity:0;transform:translate(calc(-50% + var(--tx,0px)),calc(-50% + var(--ty,0px))) rotate(calc(var(--rot,0deg) + 210deg)) scale(1.05);}
}
`;
    document.head.appendChild(style);
  }

  function clearCell(cell) {
    if (!cell) return;
    cell.querySelectorAll('.qcCoin, .qcBurstRing, .qcShard').forEach((n) => n.remove());
  }

  function shatterCell(cell, opts = {}) {
    if (!cell) return;
    clearCell(cell);

    const count = Math.max(5, Math.min(14, Number(opts.count || 9)));

    const ring = document.createElement('span');
    ring.className = 'qcBurstRing';
    cell.appendChild(ring);
    ring.addEventListener('animationend', () => ring.remove(), { once: true });

    for (let i = 0; i < count; i++) {
      const angle = Math.round((360 / count) * i + (Math.random() * 24 - 12));
      const rad = angle * Math.PI / 180;
      const distance = 26 + Math.random() * 30;
      const tx = Math.cos(rad) * distance;
      const ty = Math.sin(rad) * distance + 8 + Math.random() * 12;

      const coin = document.createElement('span');
      coin.className = 'qcCoin';
      coin.style.setProperty('--rot', `${angle}deg`);
      coin.style.setProperty('--tx', `${(tx * .78).toFixed(1)}px`);
      coin.style.setProperty('--ty', `${(ty * .78).toFixed(1)}px`);
      const coinSize = 7 + Math.random() * 7;
      coin.style.width = `${coinSize}px`;
      coin.style.height = `${coinSize}px`;
      coin.style.borderRadius = '50%';
      coin.style.animationDuration = `${420 + Math.random() * 220}ms`;
      cell.appendChild(coin);
      coin.addEventListener('animationend', () => coin.remove(), { once: true });

      const shard = document.createElement('span');
      shard.className = 'qcShard';
      shard.style.setProperty('--rot', `${angle + 18}deg`);
      shard.style.setProperty('--tx', `${tx.toFixed(1)}px`);
      shard.style.setProperty('--ty', `${ty.toFixed(1)}px`);
      shard.style.setProperty('--dur', `${500 + Math.random() * 240}ms`);
      shard.style.width = `${5 + Math.random() * 6}px`;
      shard.style.height = `${8 + Math.random() * 9}px`;
      cell.appendChild(shard);
      shard.addEventListener('animationend', () => shard.remove(), { once: true });
    }
  }

  ensureStyle();

  window.QCEffects = {
    clearCell,
    shatterCell
  };
})();