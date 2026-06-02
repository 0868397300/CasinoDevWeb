(function () {
  function parseMaybe(v) {
    const s = (v || '').trim();
    if (!s) return null;
    if (s === 'true') return true;
    if (s === 'false') return false;
    if (!Number.isNaN(Number(s)) && /^-?\d+(\.\d+)?$/.test(s)) return Number(s);
    if ((s.startsWith('{') && s.endsWith('}')) || (s.startsWith('[') && s.endsWith(']'))) {
      try { return JSON.parse(s); } catch (_) { return s; }
    }
    return s;
  }
  function addKv(list, key, value) {
    const row = document.createElement('div');
    row.className = 'gcc-kv-row';
    row.innerHTML = '<input class="js-kv-key" placeholder="Tên trường, ví dụ maxMultiplier">' +
      '<input class="js-kv-value" placeholder="Giá trị, ví dụ 1.985 hoặc true">' +
      '<button class="gcc-mini danger" type="button">Xóa</button>';
    row.querySelector('.js-kv-key').value = key || '';
    row.querySelector('.js-kv-value').value = value == null ? '' : (typeof value === 'object' ? JSON.stringify(value) : String(value));
    row.querySelector('button').addEventListener('click', function () { row.remove(); });
    list.appendChild(row);
  }
  function addOdds(list, key, value) {
    const row = document.createElement('div');
    row.className = 'gcc-kv-row';
    row.innerHTML = '<input class="js-odds-key" placeholder="Cửa cược, ví dụ TAI, XIU, BANKER">' +
      '<input class="js-odds-value" type="number" step="0.001" placeholder="Tỉ lệ, ví dụ 1.985">' +
      '<button class="gcc-mini danger" type="button">Xóa</button>';
    row.querySelector('.js-odds-key').value = key || '';
    row.querySelector('.js-odds-value').value = value == null ? '' : String(value);
    row.querySelector('button').addEventListener('click', function () { row.remove(); });
    list.appendChild(row);
  }
  function fillRule(form, json) {
    let obj = {};
    try { obj = JSON.parse(json || '{}'); } catch (_) { obj = {}; }
    const engine = form.querySelector('.js-rule-engine');
    if (engine) engine.value = obj.engine || '';
    form.querySelectorAll('.js-rule-field').forEach(function (input) {
      if (obj[input.dataset.key] != null) input.value = obj[input.dataset.key];
    });
    const skip = new Set(['engine', 'minBet', 'maxBet', 'bettingSeconds', 'maxWinX']);
    const list = form.querySelector('.js-kv-list[data-target="rule"]');
    if (list) {
      list.innerHTML = '';
      Object.keys(obj).forEach(function (k) { if (!skip.has(k)) addKv(list, k, obj[k]); });
      if (!list.children.length) addKv(list, '', '');
    }
  }
  function fillOdds(form, json) {
    let obj = {};
    try { obj = JSON.parse(json || '{}'); } catch (_) { obj = {}; }
    const type = form.querySelector('.js-odds-profile-type');
    if (type) type.value = obj.profileType || '';
    const oddsObj = obj.odds && typeof obj.odds === 'object' ? obj.odds : Object.fromEntries(Object.entries(obj).filter(function (e) { return typeof e[1] === 'number'; }));
    const oddsList = form.querySelector('.js-odds-list');
    if (oddsList) {
      oddsList.innerHTML = '';
      Object.keys(oddsObj).forEach(function (k) { addOdds(oddsList, k, oddsObj[k]); });
      if (!oddsList.children.length) { addOdds(oddsList, 'TAI', '1.985'); addOdds(oddsList, 'XIU', '1.985'); }
    }
    const skip = new Set(['profileType', 'odds']);
    Object.keys(oddsObj).forEach(function (k) { skip.add(k); });
    const list = form.querySelector('.js-kv-list[data-target="odds"]');
    if (list) {
      list.innerHTML = '';
      Object.keys(obj).forEach(function (k) { if (!skip.has(k)) addKv(list, k, obj[k]); });
      if (!list.children.length) addKv(list, '', '');
    }
  }
  function buildRule(form) {
    const obj = {};
    const engine = form.querySelector('.js-rule-engine');
    if (engine && engine.value.trim()) obj.engine = engine.value.trim();
    form.querySelectorAll('.js-rule-field').forEach(function (input) {
      const val = parseMaybe(input.value);
      if (val !== null) obj[input.dataset.key] = val;
    });
    form.querySelectorAll('.js-kv-list[data-target="rule"] .gcc-kv-row').forEach(function (row) {
      const k = row.querySelector('.js-kv-key').value.trim();
      if (k) obj[k] = parseMaybe(row.querySelector('.js-kv-value').value);
    });
    return obj;
  }
  function buildOdds(form) {
    const obj = {};
    const type = form.querySelector('.js-odds-profile-type');
    if (type && type.value.trim()) obj.profileType = type.value.trim();
    const odds = {};
    form.querySelectorAll('.js-odds-list .gcc-kv-row').forEach(function (row) {
      const k = row.querySelector('.js-odds-key').value.trim().toUpperCase();
      const val = parseMaybe(row.querySelector('.js-odds-value').value);
      if (k && val !== null) odds[k] = val;
    });
    if (Object.keys(odds).length) {
      obj.odds = odds;
      Object.assign(obj, odds);
    }
    form.querySelectorAll('.js-kv-list[data-target="odds"] .gcc-kv-row').forEach(function (row) {
      const k = row.querySelector('.js-kv-key').value.trim();
      if (k) obj[k] = parseMaybe(row.querySelector('.js-kv-value').value);
    });
    return obj;
  }
  document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('[data-add-kv]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        const target = btn.dataset.addKv;
        const list = document.querySelector('.js-kv-list[data-target="' + target + '"]');
        if (list) addKv(list, '', '');
      });
    });
    document.querySelectorAll('[data-add-odds]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        const list = document.querySelector('.js-odds-list');
        if (list) addOdds(list, '', '');
      });
    });
    document.querySelectorAll('.gcc-json-builder-form').forEach(function (form) {
      const textarea = form.querySelector('textarea[name="configJson"], textarea[name="paramsJson"]');
      if (form.dataset.builder === 'rule') fillRule(form, textarea ? textarea.value : '{}');
      if (form.dataset.builder === 'odds') fillOdds(form, textarea ? textarea.value : '{}');
      form.addEventListener('submit', function () {
        const details = form.querySelector('.gcc-json-advanced');
        const advancedOpen = details && details.open;
        if (!advancedOpen && textarea) {
          const obj = form.dataset.builder === 'rule' ? buildRule(form) : buildOdds(form);
          textarea.value = JSON.stringify(obj, null, 2);
        }
      });
    });
  });
})();
