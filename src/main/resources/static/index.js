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
    if (opt.guest) note.textContent = '체험용 데모예요. 결제는 테스트라 돈이 나가지 않고, 서버가 쉬면 기록이 지워져요.';
    el.innerHTML = html || '<p class="muted">지금은 로그인할 수 없어요.</p>';
  }
});
