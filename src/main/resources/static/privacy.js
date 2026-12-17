// 문의 메일은 저장소에 적지 않고 서버 환경 변수(SHOEFIT_CONTACT)로만 넣는다.
(async () => {
  const el = document.getElementById('contact');
  try {
    const res = await fetch('/legal/contact');
    const { email } = await res.json();
    if (email) {
      el.textContent = '';
      const a = document.createElement('a');
      a.href = 'mailto:' + email;
      a.textContent = email;
      el.append('문의 메일: ', a);
      return;
    }
  } catch (e) { /* 아래 안내로 대신한다 */ }
  el.textContent = '문의처를 불러오지 못했어요. 앱 스토어의 개발자 연락처로 보내 주세요.';
})();
