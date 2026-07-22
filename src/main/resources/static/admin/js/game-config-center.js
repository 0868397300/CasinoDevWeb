(function () {
  'use strict';

  function parseJsonSafe(value) {
    if (!value || !String(value).trim()) return {};
    try {
      const parsed = JSON.parse(value);
      return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {};
    } catch (_) {
      return {};
    }
  }

  function cloneJson(value) {
    try { return JSON.parse(JSON.stringify(value || {})); }
    catch (_) { return {}; }
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  function getByPath(root, path) {
    return String(path || '').split('.').reduce(function (current, part) {
      return current && typeof current === 'object' ? current[part] : undefined;
    }, root);
  }

  function setByPath(root, path, value) {
    const parts = String(path || '').split('.');
    let current = root;
    parts.forEach(function (part, index) {
      if (index === parts.length - 1) current[part] = value;
      else {
        if (!current[part] || typeof current[part] !== 'object' || Array.isArray(current[part])) current[part] = {};
        current = current[part];
      }
    });
  }

  function deleteByPath(root, path) {
    const parts = String(path || '').split('.');
    let current = root;
    for (let i = 0; i < parts.length - 1; i++) {
      if (!current || typeof current !== 'object') return;
      current = current[parts[i]];
    }
    if (current && typeof current === 'object') delete current[parts[parts.length - 1]];
  }

  function selectedGameCode(select) {
    if (!select || select.selectedIndex < 0) return '';
    const option = select.options[select.selectedIndex];
    return ((option && option.dataset.code) || select.value || '').trim().toUpperCase();
  }

  function fieldValue(source, kind, key) {
    if (kind === 'odds' && /^[A-Z][A-Z0-9_]*$/.test(key)) {
      if (source.odds && source.odds[key] != null) return source.odds[key];
      return source[key];
    }
    return getByPath(source, key);
  }

  function writeFieldValue(target, kind, key, value) {
    if (kind === 'odds' && /^[A-Z][A-Z0-9_]*$/.test(key)) {
      if (!target.odds || typeof target.odds !== 'object' || Array.isArray(target.odds)) target.odds = {};
      if (value === undefined) {
        delete target.odds[key];
        delete target[key];
      } else {
        target.odds[key] = value;
        // Giữ key phẳng để tương thích engine cũ đang đọc trực tiếp PLAYER/TAI/...
        target[key] = value;
      }
      return;
    }
    if (value === undefined) deleteByPath(target, key);
    else setByPath(target, key, value);
  }

  function normalizeDefault(field) {
    if (field.defaultValue == null) return '';
    if (field.type === 'JSON') return JSON.stringify(field.defaultValue, null, 2);
    return String(field.defaultValue);
  }

  function inputValue(input, field) {
    if (field.type === 'BOOLEAN') return !!input.checked;
    const raw = String(input.value == null ? '' : input.value).trim();
    if (!raw) return undefined;
    if (field.type === 'INTEGER') return Number.parseInt(raw, 10);
    if (field.type === 'DECIMAL') return Number(raw);
    if (field.type === 'JSON') {
      try { return JSON.parse(raw); }
      catch (_) { throw new Error('“' + field.label + '” phải là JSON hợp lệ.'); }
    }
    return raw;
  }

  function createControl(field, value) {
    let control;
    if (field.type === 'SELECT') {
      control = document.createElement('select');
      (field.options || []).forEach(function (optionValue) {
        const option = document.createElement('option');
        option.value = optionValue;
        option.textContent = optionValue;
        control.appendChild(option);
      });
      control.value = value == null ? normalizeDefault(field) : String(value);
    } else if (field.type === 'BOOLEAN') {
      const wrapper = document.createElement('label');
      wrapper.className = 'gcc-definition-toggle';
      control = document.createElement('input');
      control.type = 'checkbox';
      control.checked = value == null ? !!field.defaultValue : !!value;
      const text = document.createElement('span');
      text.textContent = control.checked ? 'Bật' : 'Tắt';
      control.addEventListener('change', function () { text.textContent = control.checked ? 'Bật' : 'Tắt'; });
      wrapper.appendChild(control);
      wrapper.appendChild(text);
      wrapper._control = control;
      return wrapper;
    } else if (field.type === 'JSON') {
      control = document.createElement('textarea');
      control.rows = 6;
      control.spellcheck = false;
      control.value = value == null ? normalizeDefault(field) : JSON.stringify(value, null, 2);
    } else {
      control = document.createElement('input');
      control.type = field.type === 'INTEGER' || field.type === 'DECIMAL' ? 'number' : 'text';
      if (field.type === 'DECIMAL') control.step = 'any';
      if (field.min != null) control.min = field.min;
      if (field.max != null) control.max = field.max;
      control.value = value == null ? normalizeDefault(field) : String(value);
    }
    if (field.required) control.required = true;
    if (field.readOnly) control.readOnly = true;
    return control;
  }

  function renderDefinition(form, catalog, preserveSource) {
    const select = form.querySelector('.js-definition-game');
    const container = form.querySelector('.js-definition-fields');
    const status = form.querySelector('.js-definition-status');
    const textarea = form.querySelector('textarea[name="configJson"], textarea[name="paramsJson"]');
    const kind = container ? container.dataset.kind : form.dataset.builder;
    const gameCode = selectedGameCode(select);
    const definition = catalog[gameCode];
    const source = preserveSource ? parseJsonSafe(textarea ? textarea.value : '{}') : {};

    container.innerHTML = '';
    form.dataset.supportedDefinition = definition ? 'true' : 'false';
    form._definition = definition || null;
    form._definitionSource = source;

    if (!gameCode) {
      status.className = 'gcc-definition-status js-definition-status';
      status.querySelector('span').textContent = 'Chọn game để hệ thống tải đúng biểu mẫu.';
      return;
    }
    if (!definition) {
      status.className = 'gcc-definition-status danger js-definition-status';
      status.querySelector('span').textContent = 'Game ' + gameCode + ' chưa được lập trình viên đăng ký biểu mẫu. Admin không được tự thêm key kỹ thuật.';
      return;
    }

    status.className = 'gcc-definition-status ok js-definition-status';
    status.querySelector('span').textContent = 'Đã tải biểu mẫu ' + definition.displayName + '. Chỉ các thông số backend hỗ trợ mới được hiển thị.';

    const fields = kind === 'rule' ? definition.ruleFields : definition.oddsFields;
    const groups = new Map();
    (fields || []).forEach(function (field) {
      const group = field.group || 'Thiết lập';
      if (!groups.has(group)) groups.set(group, []);
      groups.get(group).push(field);
    });

    groups.forEach(function (groupFields, groupName) {
      const fieldset = document.createElement('fieldset');
      fieldset.className = 'gcc-fieldset gcc-definition-group';
      const legend = document.createElement('legend');
      legend.textContent = groupName;
      fieldset.appendChild(legend);
      const grid = document.createElement('div');
      grid.className = 'gcc-definition-grid';

      groupFields.forEach(function (field) {
        const item = document.createElement('div');
        item.className = 'gcc-definition-field' + (field.type === 'JSON' ? ' wide' : '');
        const label = document.createElement('label');
        label.innerHTML = escapeHtml(field.label) + (field.required ? ' <span class="required">*</span>' : '');
        item.appendChild(label);

        let value = fieldValue(source, kind, field.key);
        if (value == null && kind === 'rule' && field.key === 'engine') value = definition.engine;
        const rendered = createControl(field, value);
        const control = rendered._control || rendered;
        control.classList.add('js-definition-control');
        control.dataset.key = field.key;
        control.dataset.type = field.type;
        control.dataset.required = field.required ? 'true' : 'false';
        control._definitionField = field;
        item.appendChild(rendered);

        if (field.help) {
          const help = document.createElement('div');
          help.className = 'gcc-hint';
          help.textContent = field.help;
          item.appendChild(help);
        }
        grid.appendChild(item);
      });
      fieldset.appendChild(grid);
      container.appendChild(fieldset);
    });
  }

  function buildFromDefinition(form) {
    const definition = form._definition;
    if (!definition) throw new Error('Game chưa có biểu mẫu cấu hình được backend hỗ trợ.');
    const container = form.querySelector('.js-definition-fields');
    const kind = container.dataset.kind;
    const select = form.querySelector('.js-definition-game');
    const gameCode = selectedGameCode(select);
    const textarea = form.querySelector('textarea[name="configJson"], textarea[name="paramsJson"]');
    const output = cloneJson(parseJsonSafe(textarea ? textarea.value : '{}'));

    container.querySelectorAll('.js-definition-control').forEach(function (control) {
      const field = control._definitionField;
      const value = inputValue(control, field);
      if (field.required && (value === undefined || value === '')) {
        throw new Error('Bạn chưa nhập “' + field.label + '”.');
      }
      writeFieldValue(output, kind, field.key, value);
    });

    if (kind === 'rule') {
      output.engine = definition.engine;
    } else {
      output.gameCode = gameCode;
      output.profileType = gameCode + '_ODDS';
    }
    return output;
  }

  function initDefinitionForm(form, catalog) {
    const select = form.querySelector('.js-definition-game');
    const textarea = form.querySelector('textarea[name="configJson"], textarea[name="paramsJson"]');
    const advanced = form.querySelector('.gcc-json-advanced');
    let lastCode = selectedGameCode(select);

    renderDefinition(form, catalog, true);

    select.addEventListener('change', function () {
      const nextCode = selectedGameCode(select);
      const hasExistingId = !!form.querySelector('input[name="id"]')?.value;
      let preserve = false;
      if (hasExistingId && lastCode && nextCode !== lastCode) {
        preserve = window.confirm('Đổi game sẽ dựng lại biểu mẫu theo game mới. JSON cũ chỉ được giữ nếu bạn bấm OK; backend vẫn kiểm tra engine và gameCode.');
      }
      if (!preserve && textarea) textarea.value = '{}';
      lastCode = nextCode;
      renderDefinition(form, catalog, preserve);
    });

    if (advanced) {
      advanced.addEventListener('toggle', function () {
        if (!advanced.open || !form._definition || !textarea) return;
        try { textarea.value = JSON.stringify(buildFromDefinition(form), null, 2); }
        catch (_) { /* giữ dữ liệu để admin sửa lỗi trên form */ }
      });
    }

    form.addEventListener('submit', function (event) {
      if (form.dataset.supportedDefinition !== 'true') {
        event.preventDefault();
        window.alert('Game chưa có biểu mẫu do lập trình viên đăng ký. Không thể lưu từ trang admin.');
        return;
      }
      try {
        if (advanced && advanced.open) {
          let raw;
          try {
            raw = JSON.parse(textarea.value || '{}');
          } catch (_) {
            throw new Error('JSON kỹ thuật sai cú pháp.');
          }
          if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
            throw new Error('JSON kỹ thuật phải là một đối tượng, không phải danh sách hoặc giá trị đơn.');
          }
          // Vẫn chốt metadata an toàn ngay cả khi kỹ thuật viên sửa JSON thô.
          if (form.dataset.builder === 'rule') raw.engine = form._definition.engine;
          else {
            raw.gameCode = selectedGameCode(select);
            raw.profileType = raw.gameCode + '_ODDS';
          }
          textarea.value = JSON.stringify(raw, null, 2);
        } else {
          textarea.value = JSON.stringify(buildFromDefinition(form), null, 2);
        }
      } catch (error) {
        event.preventDefault();
        window.alert(error.message || 'Dữ liệu cấu hình không hợp lệ.');
      }
    });
  }

  function initTableSearch(input) {
    const table = document.querySelector(input.dataset.target);
    if (!table) return;
    input.addEventListener('input', function () {
      const keyword = input.value.trim().toLowerCase();
      table.querySelectorAll('tbody tr').forEach(function (row) {
        row.hidden = !!keyword && !row.textContent.toLowerCase().includes(keyword);
      });
    });
  }

  function selectedText(select, fallback) {
    if (!select || select.selectedIndex < 0) return fallback;
    const option = select.options[select.selectedIndex];
    return option && option.value ? option.textContent.trim() : fallback;
  }

  function selectedOption(select) {
    if (!select || select.selectedIndex < 0) return null;
    return select.options[select.selectedIndex] || null;
  }

  function flattenConfig(value, prefix, output, depth) {
    if (depth > 4) {
      output[prefix] = value;
      return;
    }
    if (Array.isArray(value)) {
      output[prefix] = value;
      return;
    }
    if (value && typeof value === 'object') {
      Object.keys(value).sort().forEach(function (key) {
        if (key !== 'odds' && /^[A-Z][A-Z0-9_]*$/.test(key) && value.odds && value.odds[key] != null) return;
        const next = prefix ? prefix + '.' + key : key;
        flattenConfig(value[key], next, output, depth + 1);
      });
      return;
    }
    output[prefix] = value;
  }

  function compactValue(value) {
    if (value === undefined) return '—';
    if (value === null) return 'null';
    const text = typeof value === 'object' ? JSON.stringify(value) : String(value);
    return text.length > 90 ? text.slice(0, 87) + '...' : text;
  }

  function buildDiff(currentRule, currentOdds, nextRule, nextOdds) {
    const before = {};
    const after = {};
    flattenConfig(currentRule || {}, 'Luật', before, 0);
    flattenConfig(currentOdds || {}, 'Tỷ lệ', before, 0);
    flattenConfig(nextRule || {}, 'Luật', after, 0);
    flattenConfig(nextOdds || {}, 'Tỷ lệ', after, 0);
    const keys = Array.from(new Set(Object.keys(before).concat(Object.keys(after)))).sort();
    return keys.filter(function (key) {
      return JSON.stringify(before[key]) !== JSON.stringify(after[key]);
    }).map(function (key) {
      return { key: key, before: before[key], after: after[key] };
    });
  }

  function initBindingPreview(form) {
    const room = form.querySelector('.js-binding-room');
    const rule = form.querySelector('.js-binding-rule');
    const odds = form.querySelector('.js-binding-odds');
    const preview = form.querySelector('.js-binding-preview');
    const diffBody = form.querySelector('.js-binding-diff');
    const scheduleBox = form.querySelector('.js-scheduled-time');
    const scheduleInput = scheduleBox ? scheduleBox.querySelector('input[name="scheduledAt"]') : null;
    const modeRadios = form.querySelectorAll('input[name="applyMode"]');
    if (!preview) return;

    function currentRow() {
      const roomId = room ? room.value : '';
      return Array.from(document.querySelectorAll('.js-current-binding')).find(function (row) {
        return (row.dataset.roomId || '') === roomId;
      }) || null;
    }

    function selectedMode() {
      const checked = form.querySelector('input[name="applyMode"]:checked');
      return checked ? checked.value : 'NEXT_ROUND';
    }

    function renderDiff(row, ruleOption, oddsOption) {
      if (!diffBody) return;
      if (!ruleOption || !ruleOption.value || !oddsOption || !oddsOption.value) {
        diffBody.innerHTML = '<tr><td colspan="3">Chọn luật và tỷ lệ để xem thay đổi.</td></tr>';
        return;
      }
      const changes = buildDiff(
        parseJsonSafe(row ? row.dataset.ruleJson : '{}'),
        parseJsonSafe(row ? row.dataset.oddsJson : '{}'),
        parseJsonSafe(ruleOption.dataset.json || '{}'),
        parseJsonSafe(oddsOption.dataset.json || '{}')
      );
      if (!changes.length) {
        diffBody.innerHTML = '<tr><td colspan="3"><b>Không có thay đổi giá trị.</b> Bạn đang chọn cấu hình giống bản hiện tại.</td></tr>';
        return;
      }
      const visible = changes.slice(0, 18);
      diffBody.innerHTML = visible.map(function (item) {
        return '<tr><td><code>' + escapeHtml(item.key) + '</code></td>' +
          '<td>' + escapeHtml(compactValue(item.before)) + '</td>' +
          '<td>' + escapeHtml(compactValue(item.after)) + '</td></tr>';
      }).join('') + (changes.length > visible.length
        ? '<tr><td colspan="3">Còn ' + (changes.length - visible.length) + ' thay đổi khác trong JSON nâng cao.</td></tr>'
        : '');
    }

    function update() {
      const row = currentRow();
      const ruleOption = selectedOption(rule);
      const oddsOption = selectedOption(odds);
      const mode = selectedMode();
      preview.querySelector('[data-preview="room"]').textContent = selectedText(room, 'Toàn bộ game');
      preview.querySelector('[data-preview="current"]').textContent = row
        ? (row.dataset.ruleLabel + ' | ' + row.dataset.oddsLabel)
        : 'Chưa có cấu hình đang chạy ở phạm vi này';
      preview.querySelector('[data-preview="next"]').textContent =
        selectedText(rule, 'Chưa chọn luật') + ' | ' + selectedText(odds, 'Chưa chọn tỷ lệ');

      if (mode === 'SCHEDULED_TIME') {
        scheduleBox.hidden = false;
        scheduleInput.required = true;
        preview.querySelector('[data-preview="effective"]').textContent = scheduleInput.value
          ? 'Sau ' + scheduleInput.value.replace('T', ' ') + ', tại ván kế tiếp'
          : 'Chưa chọn thời gian';
      } else {
        scheduleBox.hidden = true;
        scheduleInput.required = false;
        scheduleInput.value = '';
        preview.querySelector('[data-preview="effective"]').textContent = 'Từ ván kế tiếp';
      }
      renderDiff(row, ruleOption, oddsOption);
    }

    [room, rule, odds, scheduleInput].forEach(function (control) {
      if (control) control.addEventListener('change', update);
    });
    modeRadios.forEach(function (radio) { radio.addEventListener('change', update); });
    form.addEventListener('submit', function (event) {
      if (!window.confirm('Tạo lịch áp dụng cấu hình này? Ván hiện tại sẽ giữ nguyên và cấu hình chỉ có hiệu lực từ một ván mới.')) {
        event.preventDefault();
      }
    });
    update();
  }

  async function loadDefinitions() {
    const response = await fetch('/admin/game-config/definitions', {
      headers: { Accept: 'application/json' },
      credentials: 'same-origin'
    });
    if (!response.ok) throw new Error('Không tải được danh mục cấu hình game.');
    return response.json();
  }

  function initSplitWorkspaces() {
    const workspaces = Array.from(document.querySelectorAll('.js-gcc-split-workspace'));
    if (!workspaces.length) return;

    const desktopQuery = window.matchMedia('(min-width: 1181px)');
    let resizeFrame = null;

    function updateWorkspaceHeight() {
      if (resizeFrame) window.cancelAnimationFrame(resizeFrame);
      resizeFrame = window.requestAnimationFrame(function () {
        workspaces.forEach(function (workspace) {
          if (!desktopQuery.matches) {
            workspace.style.removeProperty('--gcc-workspace-height');
            return;
          }

          const top = workspace.getBoundingClientRect().top;
          const available = Math.max(500, Math.min(920, window.innerHeight - top - 18));
          workspace.style.setProperty('--gcc-workspace-height', available + 'px');
        });
      });
    }

    updateWorkspaceHeight();
    window.addEventListener('resize', updateWorkspaceHeight, { passive: true });
    window.addEventListener('orientationchange', updateWorkspaceHeight, { passive: true });
    if (typeof desktopQuery.addEventListener === 'function') {
      desktopQuery.addEventListener('change', updateWorkspaceHeight);
    }
  }



  function initControlRoomCatalog(room) {
    const buttons = Array.from(room.querySelectorAll('.js-gcc-catalog-filter'));
    const cards = Array.from(room.querySelectorAll('.js-gcc-version-card'));
    const search = room.querySelector('.js-gcc-card-search');
    const empty = room.querySelector('.js-gcc-no-filter-results');
    const gameSelect = room.querySelector('.js-definition-game');
    if (!buttons.length || !cards.length) return;

    let activeCode = '';
    let keyword = '';

    function normalize(value) {
      return String(value || '').trim().toLowerCase();
    }

    function applyFilter() {
      let visible = 0;
      cards.forEach(function (card) {
        const gameCode = normalize(card.dataset.gameCode);
        const haystack = normalize(card.dataset.searchText || card.textContent);
        const matchesGame = !activeCode || gameCode === normalize(activeCode);
        const matchesKeyword = !keyword || haystack.includes(keyword);
        card.hidden = !(matchesGame && matchesKeyword);
        if (!card.hidden) visible += 1;
      });
      if (empty) empty.hidden = visible !== 0;
    }

    function activate(button, updateForm) {
      buttons.forEach(function (item) { item.classList.toggle('active', item === button); });
      activeCode = button ? (button.dataset.gameCode || '') : '';
      applyFilter();

      if (updateForm && gameSelect && button) {
        const wantedId = button.dataset.gameId || '';
        const wantedCode = button.dataset.gameCode || '';
        const option = Array.from(gameSelect.options).find(function (item) {
          return (wantedId && item.value === wantedId) ||
            (wantedCode && (item.dataset.code || item.value) === wantedCode);
        });
        if (option) {
          gameSelect.value = option.value;
          gameSelect.dispatchEvent(new Event('change', { bubbles: true }));
        }
      }
    }

    buttons.forEach(function (button) {
      button.addEventListener('click', function () { activate(button, true); });
    });
    if (search) {
      search.addEventListener('input', function () {
        keyword = normalize(search.value);
        applyFilter();
      });
    }

    const selectedOption = gameSelect && gameSelect.selectedIndex >= 0
      ? gameSelect.options[gameSelect.selectedIndex]
      : null;
    const selectedCode = selectedOption ? (selectedOption.dataset.code || selectedOption.value || '') : '';
    const initial = selectedCode
      ? buttons.find(function (button) { return button.dataset.gameCode === selectedCode; })
      : buttons.find(function (button) { return button.classList.contains('active'); }) || buttons[0];
    activate(initial || buttons[0], false);
  }

  document.addEventListener('DOMContentLoaded', function () {
    initSplitWorkspaces();
    document.querySelectorAll('.gcc-control-room').forEach(initControlRoomCatalog);
    document.querySelectorAll('.js-table-search').forEach(initTableSearch);
    document.querySelectorAll('.js-binding-form').forEach(initBindingPreview);
    document.querySelectorAll('.gcc-cancel-schedule-form').forEach(function (form) {
      form.addEventListener('submit', function (event) {
        if (!window.confirm('Hủy cấu hình đang chờ này? Cấu hình đang chạy sẽ không thay đổi.')) event.preventDefault();
      });
    });

    const definitionForms = Array.from(document.querySelectorAll('.gcc-json-builder-form'));
    if (definitionForms.length) {
      loadDefinitions().then(function (catalog) {
        definitionForms.forEach(function (form) { initDefinitionForm(form, catalog || {}); });
      }).catch(function (error) {
        definitionForms.forEach(function (form) {
          form.dataset.supportedDefinition = 'false';
          const status = form.querySelector('.js-definition-status');
          if (status) {
            status.className = 'gcc-definition-status danger js-definition-status';
            status.querySelector('span').textContent = error.message;
          }
        });
      });
    }
  });
})();
