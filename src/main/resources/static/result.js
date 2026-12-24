const measurementId = new URLSearchParams(location.search).get('m');
const CATEGORY = { DAILY: '데일리', CUSHION: '쿠션', STABILITY: '안정화', TEMPO: '템포' };
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

async function api(path, opts = {}) {
  const r = await fetch(path, { credentials: 'same-origin', ...opts });
  if (r.status === 401) { location.href = '/oauth2/authorization/kakao'; throw new Error('login'); }
  const body = r.headers.get('content-type')?.includes('json') ? await r.json() : null;
  if (!r.ok) throw new Error(body?.message || `요청 실패 (${r.status})`);
  return body;
}

async function csrfHeaders(extra = {}) {
  const c = await api('/api/csrf');
  return { [c.headerName]: c.token, ...extra };
}

async function load() {
  const data = await api(`/api/measurements/${encodeURIComponent(measurementId)}/recommendations`);
  renderSummary(data);
  document.getElementById('items').innerHTML = data.items.map(item => `
    <div class="card">
      <span class="rank">${item.rank}순위${CATEGORY[item.category] ? ' · ' + CATEGORY[item.category] : ''}</span>
      <p class="step">${esc(item.brand)} ${esc(item.name)}</p>
      <p class="size">${item.sizeMm}mm${item.wide ? ' 와이드(2E)' : ''}${item.altSizeMm ? `<span class="alt-size"> 또는 ${item.altSizeMm}mm</span>` : ''}</p>
      ${item.altSizeMm ? `<p class="muted">사이즈 경계에 걸려 있어요. 매장에서 두 사이즈를 다 신어 보세요.</p>` : ''}
      <p class="muted">${esc(item.sizeBasis || '')}</p>
      <p class="muted">${esc(item.reason)}</p>
      <a class="btn block secondary" href="${item.buyUrl}" target="_blank" rel="noopener">최저가 찾기</a>
      <p class="muted">사서 신어 보셨나요?</p>
      <div class="fb">
        <button class="btn secondary" data-fb="${item.id}" data-v="TOO_SMALL">작아요</button>
        <button class="btn secondary" data-fb="${item.id}" data-v="FIT">딱 맞아요</button>
        <button class="btn secondary" data-fb="${item.id}" data-v="TOO_LARGE">커요</button>
      </div>
    </div>`).join('');
  document.querySelectorAll('[data-fb]').forEach(b => b.onclick = () => feedback(b));
  const pw = document.getElementById('paywall');
  pw.hidden = data.paid || data.lockedCount === 0;
  document.getElementById('locked').textContent = data.lockedCount;
}

// 결과 위에 "무엇을 재서 이렇게 골랐는지"를 먼저 보여 준다.
function renderSummary(d) {
  const el = document.getElementById('summary');
  if (!el || !d.footLengthMm) return;
  const top = d.items[0];
  let compare = '';
  if (d.usualSize && top) {
    const gap = top.sizeMm - d.usualSize;
    compare = gap === 0 ? `평소 신는 ${d.usualSize}mm와 같아요.`
      : `평소 신는 ${d.usualSize}mm보다 ${Math.abs(gap)}mm ${gap > 0 ? '커요' : '작아요'}.`
        + (Math.abs(gap) >= 10 ? ' 차이가 크면 점을 다시 확인하고 한 번 더 재 보세요.' : '');
  }
  el.innerHTML = `
    <p class="step">측정 결과</p>
    <table class="result">
      <tr><td>발 길이(더 긴 발)</td><td>${d.footLengthMm} mm</td></tr>
      <tr><td>볼 너비</td><td>${d.ballWidthMm} mm</td></tr>
    </table>
    ${compare ? `<p class="muted">1순위 기준 ${esc(compare)}</p>` : ''}
    <p class="muted">집에서 찍은 사진이라 몇 mm 오차가 있을 수 있어요.${d.beta ? ' 지금은 베타라 10개 모델을 모두 무료로 보여 드려요.' : ''}</p>
    <details class="ruler">
      <summary>자로 재 보셨나요? 적어 주시면 측정이 더 정확해져요</summary>
      <p class="muted">벽에 뒤꿈치를 붙이고 가장 긴 발가락 끝까지 잰 길이(mm)를 적어 주세요. 더 긴 발 기준이에요.</p>
      <div class="row">
        <input id="rulerLength" type="number" inputmode="decimal" min="180" max="330" step="0.5" placeholder="예: 262">
        <button type="button" class="btn secondary" id="rulerSave">보내기</button>
      </div>
      <p class="muted" id="rulerResult" aria-live="polite"></p>
    </details>`;
  el.hidden = false;
  document.getElementById('rulerSave').onclick = saveRuler;
}

async function saveRuler() {
  const v = Number(document.getElementById('rulerLength').value);
  const out = document.getElementById('rulerResult');
  if (!(v >= 180 && v <= 330)) { out.textContent = '180~330mm 사이로 적어 주세요.'; return; }
  try {
    const r = await api(`/api/measurements/${encodeURIComponent(measurementId)}/ruler`, {
      method: 'POST', headers: await csrfHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify({ rulerLengthMm: v }),
    });
    const d = r.differenceMm;
    out.textContent = `고마워요. 사진 측정 ${r.photoLengthMm}mm, 자로 잰 길이 ${r.rulerLengthMm}mm로 ${Math.abs(d)}mm ${d > 0 ? '길게' : d < 0 ? '짧게' : ''} 나왔어요.`
      + (Math.abs(d) >= 5 ? ' 차이가 크면 점을 다시 확인하고 한 번 더 재 보세요.' : '');
  } catch (e) { out.textContent = e.message; }
}

async function feedback(btn) {
  try {
    await api(`/api/recommendations/${btn.dataset.fb}/feedback`, {
      method: 'POST', headers: await csrfHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify({ result: btn.dataset.v }),
    });
    btn.parentElement.innerHTML = '고마워요. 다음 추천을 더 정확하게 만드는 데 써요.';
  } catch (e) { setError(e.message); }
}

document.getElementById('pay').onclick = async () => {
  setError('');
  try {
    const order = await api('/api/payments', {
      method: 'POST', headers: await csrfHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify({ measurementId: Number(measurementId) }),
    });
    if (order.mode === 'mock') {
      document.getElementById('mockNote').hidden = false;
      await confirm('mock_' + order.orderId, order.orderId, order.amount);
      return;
    }
    // 토스페이먼츠 결제창(테스트 키). 성공하면 pay-success.html 로 돌아와 서버 승인을 요청한다.
    await loadScript('https://js.tosspayments.com/v2/standard');
    const payment = TossPayments(order.clientKey).payment({ customerKey: TossPayments.ANONYMOUS });
    await payment.requestPayment({
      method: 'CARD', amount: { currency: 'KRW', value: order.amount },
      orderId: order.orderId, orderName: order.orderName,
      successUrl: `${location.origin}/pay-success.html?m=${measurementId}`,
      failUrl: `${location.origin}/result.html?m=${measurementId}`,
    });
  } catch (e) { if (e.message !== 'login') setError(e.message); }
};

async function confirm(paymentKey, orderId, amount) {
  await api('/api/payments/confirm', {
    method: 'POST', headers: await csrfHeaders({ 'Content-Type': 'application/json' }),
    body: JSON.stringify({ paymentKey, orderId, amount: Number(amount) }),
  });
  await load();
}

function loadScript(src) {
  return new Promise((res, rej) => {
    const s = document.createElement('script');
    s.src = src; s.onload = res; s.onerror = () => rej(new Error('결제창을 불러오지 못했어요.'));
    document.head.appendChild(s);
  });
}

function setError(msg) { document.getElementById('error').textContent = msg; }

// 토스 결제 성공 후 돌아온 경우
const q = new URLSearchParams(location.search);
if (q.get('paymentKey')) {
  confirm(q.get('paymentKey'), q.get('orderId'), q.get('amount'))
    .then(() => history.replaceState(null, '', `/result.html?m=${measurementId}`))
    .catch(e => setError(e.message));
} else {
  load().catch(e => { if (e.message !== 'login') setError(e.message); });
}
