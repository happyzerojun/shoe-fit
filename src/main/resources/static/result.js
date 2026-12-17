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
  document.getElementById('items').innerHTML = data.items.map(item => `
    <div class="card">
      <span class="rank">${item.rank}순위${CATEGORY[item.category] ? ' · ' + CATEGORY[item.category] : ''}</span>
      <p class="step">${esc(item.brand)} ${esc(item.name)}</p>
      <p class="size">${item.sizeMm}mm${item.wide ? ' 와이드(2E)' : ''}</p>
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
