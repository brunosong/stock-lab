// 기능 화면이 같이 쓰는 스크립트. 화면마다 LAB.init({...}) 으로 API 주소와 버튼만 다르게 줍니다.
const LAB = (() => {
  let cfg, busy = false;
  const results = [];
  const $ = id => document.getElementById(id);
  const esc = s => String(s).replace(/[&<>"]/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));

  async function api(method, url) {
    const res = await fetch(url, { method });
    const body = await res.json();
    if (!res.ok) { alert(body.error || '오류'); throw new Error(body.error); }
    return body;
  }

  function render(view) {
    $('state').innerHTML = Object.entries(view.state)
      .map(([k, v]) => `<tr><td>${esc(k)}</td><td>${esc(v)}</td></tr>`).join('');
    $('timeline').textContent = view.timeline.join('\n');
  }

  function optionQuery() {
    return (cfg.options || []).map(o => {
      const el = $('opt-' + o.name);
      return '&' + o.name + '=' + (o.type === 'checkbox' ? el.checked : el.value);
    }).join('');
  }

  function showResult(r) {
    const v = $('verdict');
    v.className = 'verdict ' + r.kind;
    v.innerHTML = `<b>[${esc(r.kindLabel)}]</b> ${esc(r.verdict)}<span class="num">${esc(summary(r.stats))}</span>`;
    results.unshift(r.stats);
    renderResults();
    render({ state: r.state, timeline: r.timeline });
  }

  function summary(s) {
    const errors = Object.keys(s.errors).length ? JSON.stringify(s.errors) : '0';
    return `${s.elapsedMs.toLocaleString()}ms · 성공 ${s.success} · 품절 ${s.soldOut} · 그 밖의 실패 ${errors} · 주문 ${s.orders}건 · 남은 재고 ${s.stockLeft}`;
  }

  function renderResults() {
    $('results').innerHTML = LAB.resultTable(results);
  }

  async function guarded(label, fn) {
    if (busy) return;
    busy = true;
    document.querySelectorAll('button').forEach(b => b.disabled = true);
    const v = $('verdict');
    v.className = 'verdict run'; v.textContent = label + ' 실행 중...';
    try { await fn(); }
    catch (e) { v.className = 'verdict'; }
    finally { busy = false; document.querySelectorAll('button').forEach(b => b.disabled = false); }
  }

  async function loadList() {
    const list = await api('GET', cfg.api + '/scenarios');
    let html = '', group = '';
    for (const s of list) {
      if (s.group !== group) { group = s.group; html += `<h2>${esc(group)}</h2>`; }
      html += `<div class="sc"><b>${esc(s.title)}</b><span>${esc(s.question)}</span>
        <button class="primary" onclick="LAB.run('${s.id}', this)">재현</button></div>`;
    }
    $('list').innerHTML = html;
  }

  function buildManual() {
    const opts = (cfg.options || []).map(o => o.type === 'checkbox'
      ? `<label><input type="checkbox" id="opt-${o.name}" ${o.value ? 'checked' : ''}> ${esc(o.label)}</label>`
      : `<label>${esc(o.label)} <input type="number" id="opt-${o.name}" value="${o.value}"></label>`).join(' ');
    const buys = cfg.methods.map(m => `<button onclick="LAB.buy('${m.how}')">${esc(m.label)}</button>`).join(' ');
    const extra = (cfg.extraButtons || []).map(m => `<button onclick="LAB.buy('${m.how}')">${esc(m.label)}</button>`).join(' ');
    const select = cfg.methods.map(m => `<option value="${m.how}">${esc(m.label)}</option>`).join('');
    $('manual').innerHTML = `
      ${opts ? `<div class="manual">${opts}</div><p class="hint">위 값은 아래 "1개 사기"와 "동시에 보내기"에 같이 쓰입니다.</p>` : ''}
      <h2>1개 사기</h2>
      <div class="manual">${buys} ${extra}</div>
      <p class="hint">되돌리지 않고 지금 상태에서 한 번 삽니다. 타임라인에 이어서 적힙니다.</p>
      <h2>동시에 보내기</h2>
      <div class="manual">
        <select id="load-how">${select}</select>
        <label>재고 <input type="number" id="load-stock" value="100"></label>
        <label>요청 <input type="number" id="load-requests" value="1000"></label>
        <label>스레드 <input type="number" id="load-threads" value="10"></label>
        <button class="primary" onclick="LAB.load()">동시에 보내기</button>
      </div>
      <p class="hint">처음 상태로 되돌린 뒤 보냅니다. 처음 3건만 타임라인에 적습니다.</p>`;
  }

  return {
    init(c) {
      cfg = c;
      buildManual();
      loadList().then(() => api('GET', cfg.api + '/state').then(render));
      setInterval(async () => {
        if (busy || !$('auto').checked) return;
        render(await api('GET', cfg.api + '/state'));
      }, 1000);
    },
    run(id) { return guarded('시나리오', async () => showResult(await api('POST', cfg.api + '/scenarios/' + id))); },
    load() {
      const q = `?how=${$('load-how').value}&stock=${$('load-stock').value}&requests=${$('load-requests').value}&threads=${$('load-threads').value}` + optionQuery();
      return guarded('동시에 보내기', async () => showResult(await api('POST', cfg.api + '/load' + q)));
    },
    async buy(how) {
      if (busy) return;
      const r = await api('POST', cfg.api + '/buy?how=' + how + optionQuery());
      $('verdict').className = 'verdict'; render(r);
    },
    async reset() {
      if (busy) return;
      $('verdict').className = 'verdict';
      render(await api('POST', cfg.api + '/reset?stock=' + $('reset-stock').value));
    },
    resultTable(rows, withFeature) {
      if (!rows.length) return '<tr><td style="color:var(--muted)">아직 돌린 것이 없습니다.</td></tr>';
      const head = `<tr>${withFeature ? '<th>시각</th><th>기능</th>' : ''}<th>방식</th><th>판정</th><th>걸린 시간(ms)</th><th>성공</th><th>품절</th><th>그 밖의 실패</th><th>주문 행 수</th><th>남은 재고</th><th>더 본 것</th></tr>`;
      return head + rows.map(row => {
        const s = withFeature ? row.stats : row;
        const k = kindOf(s);
        const errors = Object.keys(s.errors).length ? Object.entries(s.errors).map(([n, c]) => `${n} ${c}`).join(', ') : '0';
        const extra = Object.entries(s.extra || {}).map(([n, v]) => `${n}: ${v}`).join('<br>');
        return `<tr>${withFeature ? `<td>${esc(row.at)}</td><td>${esc(row.feature)}</td>` : ''}
          <td class="method">${esc(s.method)}</td><td><span class="tag ${k[0]}">${k[1]}</span></td>
          <td>${s.elapsedMs.toLocaleString()}</td><td>${s.success}</td><td>${s.soldOut}</td><td>${esc(errors)}</td>
          <td>${s.orders}</td><td>${s.stockLeft}</td><td>${extra}</td></tr>`;
      }).join('');
    },
  };

  // 서버의 LoadStats.kind() 와 같은 규칙
  function kindOf(s) {
    const failed = Object.values(s.errors).reduce((a, b) => a + b, 0);
    if (s.stockLeft < 0 || s.orders !== s.initialStock - s.stockLeft || s.success !== s.orders) return ['MISMATCH', '어긋남'];
    if ((s.stockLeft > 0 && s.soldOut + failed > 0) || failed > 0) return ['UNSOLD', '손해'];
    return ['OK', '맞음'];
  }
})();
