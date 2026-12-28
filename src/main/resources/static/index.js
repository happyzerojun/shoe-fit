// 첫 화면: 로그인 상태에 따라 버튼을 바꾼다. CSP(script-src 'self') 때문에 HTML 안 인라인 스크립트 대신 파일로 둔다.
// 들어온 곳(예: ?from=insta). 날짜별 합계를 세는 데만 쓰고, 누구인지는 보내지 않는다.
const from = encodeURIComponent((new URLSearchParams(location.search).get('from') || '').slice(0, 20));
fetch(`/api/ping?visit=true&from=${from}`, { cache: 'no-store' }).catch(() => {});

fetch('/api/me', {credentials: 'same-origin'}).then(async r => {
  const el = document.getElementById('auth');
  const note = document.getElementById('authNote');
  if (r.ok) {
    const me = await r.json();
    note.textContent = me.nickname.replace(/[<>&]/g, '') + '님, 반가워요.';
    el.innerHTML = '<a class="btn block" href="/measure.html">발 재러 가기</a>';
  } else {
    const opt = await fetch('/auth/options').then(o => o.json()).catch(() => ({ kakao: true }));
    let html = '';
    if (opt.guest) html += `<a class="btn block" href="/guest/login${from ? '?from=' + from : ''}" data-guest>로그인 없이 체험하기</a>`;
    if (opt.kakao) html += '<a class="btn block kakao" href="/oauth2/authorization/kakao">카카오로 시작하기</a>';
    if (opt.guest) note.textContent = '체험용 베타예요. 추천 10개를 모두 무료로 보여 드리고, 체험 기록은 잠시 뒤 자동으로 지워져요.';
    el.innerHTML = html || '<p class="muted">지금은 로그인할 수 없어요.</p>';
    // 체험 계정을 만드는 몇 초 동안 화면이 그대로라 여러 번 누르게 된다. 눌렀다는 표시를 바로 보여 준다.
    el.querySelector('[data-guest]')?.addEventListener('click', e => {
      const a = e.currentTarget;
      if (a.dataset.busy) { e.preventDefault(); return; }
      a.dataset.busy = '1';
      a.textContent = '체험 준비 중이에요…';
      a.setAttribute('aria-disabled', 'true');
      a.classList.add('busy');
    });
  }
});
