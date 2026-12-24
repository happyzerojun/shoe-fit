// 첫 화면: 로그인 상태에 따라 버튼을 바꾼다. CSP(script-src 'self') 때문에 HTML 안 인라인 스크립트 대신 파일로 둔다.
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
    if (opt.guest) html += '<a class="btn block" href="/guest/login">로그인 없이 체험하기</a>';
    if (opt.kakao) html += '<a class="btn block kakao" href="/oauth2/authorization/kakao">카카오로 시작하기</a>';
    if (opt.guest) note.textContent = '체험용 베타예요. 추천 10개를 모두 무료로 보여 드리고, 체험 기록은 잠시 뒤 자동으로 지워져요.';
    el.innerHTML = html || '<p class="muted">지금은 로그인할 수 없어요.</p>';
  }
});
