(() => {
  const state = { tab: 'rooms', data: { rooms: [], events: [], rewards: [], items: [] }, current: null };
  const el = {
    head: document.getElementById('dataHead'), body: document.getElementById('dataBody'), form: document.getElementById('editorForm'),
    tableTitle: document.getElementById('tableTitle'), formTitle: document.getElementById('formTitle'), saveBtn: document.getElementById('saveBtn'),
    newBtn: document.getElementById('newBtn'), saveMsg: document.getElementById('saveMsg')
  };
  const configs = {
    rooms: {
      title: 'Danh sách room / balance', endpoint: '/admin/fish-arcade/api/room',
      columns: ['roomCode','roomName','betStep','profileName','targetCountMin','targetCountMax'],
      fields: [
        ['roomId','ID room','number','full'],['roomCode','Room code','text','full', true],['roomName','Tên room','text','full', true],['sceneCode','Scene code'],['sceneName','Scene name'],['betStep','Bet step','number'],['minCannonLevel','Min cannon','number'],['maxCannonLevel','Max cannon','number'],['speedUnlock','Speed JP','number'],['megaUnlock','Mega JP','number'],['luckyUnlock','Lucky JP','number'],['eventPointRate','Event point rate','number'],['profileCode','Profile code'],['profileName','Profile name'],['targetCountMin','Target min','number'],['targetCountMax','Target max','number'],
        ['commonWeightRate','Common weight','number'],['goldWeightRate','Gold weight','number'],['specialWeightRate','Special weight','number'],['bossWeightRate','Boss weight','number'],['jackpotWeightRate','Jackpot weight','number'],['commonHpRate','Common hp','number'],['goldHpRate','Gold hp','number'],['specialHpRate','Special hp','number'],['bossHpRate','Boss hp','number'],['jackpotHpRate','Jackpot hp','number'],['commonKillRate','Common kill','number'],['goldKillRate','Gold kill','number'],['specialKillRate','Special kill','number'],['bossKillRate','Boss kill','number'],['jackpotKillRate','Jackpot kill','number'],['bossSpawnCap','Boss cap','number'],['jackpotSpawnCap','Jackpot cap','number']
      ]
    },
    events: {
      title: 'Danh sách event', endpoint: '/admin/fish-arcade/api/event', columns: ['id','eventCode','name','eventStatus','startAt','endAt'],
      fields: [['id','ID','number','full'],['eventCode','Code'],['name','Tên','full'],['eventStatus','Status','select','',['DRAFT','ACTIVE','PAUSED','ENDED']],['startAt','Bắt đầu','datetime-local'],['endAt','Kết thúc','datetime-local'],['pointCurrencyCode','Point code'],['description','Mô tả','textarea','full']]
    },
    rewards: {
      title: 'Danh sách reward', endpoint: '/admin/fish-arcade/api/reward', columns: ['id','eventCode','rewardCode','name','rewardType','pointCost'],
      fields: [['id','ID','number','full'],['eventId','Event ID','number'],['rewardCode','Code'],['name','Tên','full'],['rewardType','Loại','select','',['CHIP','ITEM','SKIN','TICKET','BOOST']],['pointCost','Point cost','number'],['rewardValue','Reward value','number'],['itemCode','Item code'],['stockQty','Stock qty','number'],['perUserLimit','Per user','number'],['dailyUserLimit','Daily','number'],['sortOrder','Sort','number'],['isActive','Active','select','',['true','false']]]
    },
    items: {
      title: 'Danh sách item', endpoint: '/admin/fish-arcade/api/item', columns: ['id','itemCode','itemName','itemType','rarity','stackLimit'],
      fields: [['id','ID','number','full'],['itemCode','Code'],['itemName','Tên','full'],['itemType','Loại','select','',['CONSUMABLE','SKIN','TICKET','BOOST','CURRENCY']],['rarity','Rarity','select','',['COMMON','RARE','EPIC','LEGEND']],['stackLimit','Stack','number'],['iconKey','Icon key'],['effectJson','Effect json','textarea','full'],['isActive','Active','select','',['true','false']]]
    }
  };

  async function load() {
    const res = await fetch('/admin/fish-arcade/api/overview');
    state.data = await res.json();
    renderTab();
  }
  function renderTab() {
    const cfg = configs[state.tab];
    const rows = state.data[state.tab] || [];
    el.tableTitle.textContent = cfg.title;
    el.formTitle.textContent = `Chỉnh ${state.tab}`;
    el.head.innerHTML = `<tr>${cfg.columns.map(c => `<th>${c}</th>`).join('')}</tr>`;
    el.body.innerHTML = rows.map((row, idx) => `<tr data-idx="${idx}">${cfg.columns.map(c => `<td>${row[c] ?? ''}</td>`).join('')}</tr>`).join('');
    [...el.body.querySelectorAll('tr')].forEach(tr => tr.onclick = () => editRow(rows[Number(tr.dataset.idx)]));
    editRow(rows[0] || {});
  }
  function editRow(row) {
    state.current = { ...row };
    const cfg = configs[state.tab];
    el.form.innerHTML = cfg.fields.map(([key, label, type='text', cls='', options]) => {
      const value = state.current[key] == null ? '' : formatValue(type, state.current[key]);
      if (type === 'textarea') return `<label class="${cls || ''}"><span>${label}</span><textarea name="${key}">${value}</textarea></label>`;
      if (type === 'select') return `<label class="${cls || ''}"><span>${label}</span><select name="${key}">${options.map(op => `<option value="${op}" ${String(value)===String(op)?'selected':''}>${op}</option>`).join('')}</select></label>`;
      return `<label class="${cls || ''}"><span>${label}</span><input type="${type}" name="${key}" value="${value}"></label>`;
    }).join('');
  }
  function formatValue(type, value) {
    if (type === 'datetime-local' && value) return String(value).replace(' ', 'T').slice(0,16);
    return value;
  }
  function formData() {
    const fd = new FormData(el.form);
    const out = {};
    for (const [k,v] of fd.entries()) out[k] = v;
    return out;
  }
  async function save() {
    const cfg = configs[state.tab];
    const body = formData();
    const res = await fetch(cfg.endpoint, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
    const json = await res.json();
    el.saveMsg.textContent = json.message || 'Đã lưu';
    await load();
  }
  document.querySelectorAll('[data-tab]').forEach(btn => btn.onclick = () => { state.tab = btn.dataset.tab; renderTab(); });
  el.saveBtn.onclick = save;
  el.newBtn.onclick = () => editRow({});
  load();
})();
