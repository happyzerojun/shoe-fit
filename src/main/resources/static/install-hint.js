// 홈 화면에 추가 안내를 언제 보여 줄지 정한다. 안내 창(install-guide.js)과 영상은 버튼을 누를 때만 받는다.
// 이미 홈 화면에서 앱으로 열었으면 아무것도 보여 주지 않는다.
(() => {
  if (matchMedia('(display-mode: standalone)').matches || navigator.standalone === true) return;
  const KEY = 'installHintClosed';
  const phone = /iPhone|iPad|iPod|Android/i.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);

  document.querySelectorAll('[data-install-guide]').forEach(b => {
    b.hidden = false;
    b.addEventListener('click', async () => {
      const label = b.textContent;
      try {
        const { openInstallGuide } = await import('/install-guide.js');
        openInstallGuide({ base: '/guide/' });
      } catch (e) {
        b.textContent = '안내를 불러오지 못했어요. 다시 눌러 주세요';
        setTimeout(() => { b.textContent = label; }, 3000);
      }
    });
  });

  // 결과 화면의 권유는 추천이 실제로 나온 뒤에만 띄우고, 한 번 닫으면 다시 띄우지 않는다.
  const hint = document.getElementById('installHint');
  const items = document.getElementById('items');
  let closed = null;
  try { closed = localStorage.getItem(KEY); } catch (e) { /* 저장소가 막혀 있으면 그냥 보여 준다 */ }
  if (!hint || !items || !phone || closed) return;
  const show = () => { if (items.children.length) { hint.hidden = false; watch.disconnect(); } };
  const watch = new MutationObserver(show);
  watch.observe(items, { childList: true });
  show();
  document.getElementById('installHintClose').addEventListener('click', () => {
    hint.hidden = true;
    try { localStorage.setItem(KEY, '1'); } catch (e) { /* 다음에 다시 뜰 뿐이다 */ }
  });
})();
