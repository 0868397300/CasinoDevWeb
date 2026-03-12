(() => {
  const STYLE_ID = "qc-effects-runtime-style";

  function ensureStyle() {
    if (document.getElementById(STYLE_ID)) return;
    const style = document.createElement("style");
    style.id = STYLE_ID;
    style.textContent = `
.qcCell.is-win{
  outline:2px solid rgba(255,220,120,.95);
  box-shadow:0 0 0 1px rgba(255,220,120,.32) inset, 0 0 18px rgba(255,215,120,.22), 0 0 30px rgba(255,170,60,.18);
  animation: qcGoldRing 420ms ease-out, qcGoldPulse 920ms ease-in-out infinite;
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
  animation: qcExplode 300ms cubic-bezier(.18,.82,.32,1) forwards;
}
.qcShard{
  position:absolute;
  left:50%;
  top:50%;
  width:16px;
  height:6px;
  border-radius:999px;
  background:linear-gradient(90deg, rgba(255,246,200,.98), rgba(255,196,84,.92));
  box-shadow:0 0 10px rgba(255,215,120,.45);
  transform:translate(-50%,-50%) rotate(var(--rot,0deg));
  animation: qcShardBurst 360ms cubic-bezier(.18,.82,.32,1) forwards;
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
  0%{ transform:scale(1); opacity:1; filter:brightness(1.18); }
  40%{ transform:scale(1.08); opacity:1; filter:brightness(1.35); }
  100%{ transform:scale(.72); opacity:.02; filter:blur(4px) brightness(1.5); }
}
@keyframes qcShardBurst{
  0%{ opacity:0; transform:translate(-50%,-50%) rotate(var(--rot,0deg)) scale(.4); }
  20%{ opacity:1; }
  100%{ opacity:0; transform:translate(calc(-50% + var(--tx,0px)), calc(-50% + var(--ty,0px))) rotate(calc(var(--rot,0deg) + 120deg)) scale(1.1); }
}
`;
    document.head.appendChild(style);
  }

  function clearCell(cell) {
    if (!cell) return;
    cell.querySelectorAll('.qcShard').forEach((n) => n.remove());
  }

  function shatterCell(cell, opts = {}) {
    if (!cell) return;
    clearCell(cell);

    const count = Math.max(4, Math.min(12, Number(opts.count || 8)));
    for (let i = 0; i < count; i++) {
      const shard = document.createElement('span');
      shard.className = 'qcShard';
      const angle = Math.round((360 / count) * i + (Math.random() * 26 - 13));
      const dist = 18 + Math.random() * 26;
      const tx = Math.cos(angle * Math.PI / 180) * dist;
      const ty = Math.sin(angle * Math.PI / 180) * dist;
      shard.style.setProperty('--rot', `${angle}deg`);
      shard.style.setProperty('--tx', `${tx.toFixed(1)}px`);
      shard.style.setProperty('--ty', `${ty.toFixed(1)}px`);
      shard.style.width = `${8 + Math.random() * 14}px`;
      shard.style.height = `${3 + Math.random() * 5}px`;
      shard.style.animationDuration = `${260 + Math.random() * 180}ms`;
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