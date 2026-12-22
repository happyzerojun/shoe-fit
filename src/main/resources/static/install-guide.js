// 홈 화면에 추가하는 법 안내. 기기에 맞는 짧은 영상(소리 없음)과 글 순서를 창 하나에 보여 준다.
// 이 파일과 영상은 안내를 열 때만 받는다. 첫 화면에서는 부르지 않는다(동적 import).
// 버튼 이름은 2026-12-22에 애플, 구글, 삼성전자서비스 공식 안내에서 확인했다. 이름이 바뀌면 여기와 영상을 같이 고친다.

export const TEXT = {
  ko: {
    title: '홈 화면에 앱 추가하기',
    close: '닫기',
    phone: '내 휴대폰',
    ios: '아이폰',
    android: '갤럭시, 안드로이드',
    pickIos: '화면 아래에 보이는 버튼은?',
    pickAndroid: '지금 쓰는 브라우저는?',
    kinds: {
      iphone27: '줄 모양', iphone26: '점 세 개', 'iphone-share': '공유 화살표',
      'android-chrome': '크롬', 'android-samsung': '삼성 인터넷',
    },
    video: '따라 하는 영상, 소리 없음',
    inApp: '카카오톡이나 인스타그램 안에서 연 화면에서는 추가할 수 없어요. ⋯ 메뉴에서 “다른 브라우저로 열기”를 눌러 사파리나 크롬으로 먼저 열어 주세요.',
    steps: {
      iphone27: ['주소창 왼쪽 줄 모양 버튼', '공유', '더 보기 (안 보이면 다음으로)', '홈 화면에 추가', '웹 앱으로 열기를 켜고 추가'],
      iphone26: ['주소창 오른쪽 점 세 개 버튼', '공유', '더 보기 (안 보이면 다음으로)', '홈 화면에 추가', '웹 앱으로 열기를 켜고 추가'],
      'iphone-share': ['화면 아래 공유 버튼 (네모에서 화살표가 나온 모양)', '목록을 위로 밀어 홈 화면에 추가', '오른쪽 위 추가'],
      'android-chrome': ['주소창 오른쪽 점 세 개 버튼', '설치 및 바로가기 만들기', '설치'],
      'android-samsung': ['화면 오른쪽 아래 줄 세 개 버튼', '현재 페이지 추가', '홈 화면', '추가'],
    },
    hints: {
      ios: '목록에 “홈 화면에 추가”가 없으면 맨 아래 “동작 편집”에서 넣을 수 있어요.',
      iosChrome: '아이폰 크롬에서는 주소창 오른쪽의 공유 버튼을 누른 뒤 “홈 화면에 추가”를 고르면 돼요.',
      'android-chrome': '메뉴 이름이 “앱 설치”나 “홈 화면에 추가”로 보이는 휴대폰도 있어요.',
      'android-samsung': '추가할지 한 번 더 물으면 “추가”를 다시 눌러 주세요.',
    },
  },
  en: {
    title: 'Add to your Home Screen',
    close: 'Close',
    phone: 'My phone',
    ios: 'iPhone',
    android: 'Android',
    pickIos: 'Which button do you see at the bottom?',
    pickAndroid: 'Which browser are you using?',
    kinds: {
      iphone27: 'Lines', iphone26: 'Three dots', 'iphone-share': 'Share arrow',
      'android-chrome': 'Chrome', 'android-samsung': 'Samsung Internet',
    },
    video: 'Step-by-step video, no sound',
    inApp: 'You can’t add it from inside apps like KakaoTalk or Instagram. Open the ⋯ menu and choose to open this page in Safari or Chrome first.',
    steps: {
      iphone27: ['The lines button left of the address bar', 'Share', 'View More (skip if you don’t see it)', 'Add to Home Screen', 'Turn on Open as Web App, then Add'],
      iphone26: ['The three dots right of the address bar', 'Share', 'View More (skip if you don’t see it)', 'Add to Home Screen', 'Turn on Open as Web App, then Add'],
      'iphone-share': ['The Share button at the bottom (a square with an arrow)', 'Scroll the list to Add to Home Screen', 'Add, at the top right'],
      'android-chrome': ['The three dots right of the address bar', 'Install and create shortcut', 'Install'],
      'android-samsung': ['The menu at the bottom right', 'Add page to', 'Home screen', 'Add'],
    },
    hints: {
      ios: 'If Add to Home Screen isn’t in the list, add it from Edit Actions at the very bottom.',
      iosChrome: 'In Chrome on iPhone, tap Share at the right of the address bar, then Add to Home Screen.',
      'android-chrome': 'On some phones the menu says Install app or Add to Home screen.',
      'android-samsung': 'If it asks again, tap Add once more.',
    },
  },
};

export const KINDS = {
  ios: ['iphone27', 'iphone26', 'iphone-share'],
  android: ['android-chrome', 'android-samsung'],
};

const IN_APP = /KAKAOTALK|Instagram|FBAN|FBAV|FB_IAB|\bLine\/|NAVER\(inapp|DaumApps|everytimeApp|; wv\)/i;

// 브라우저 정보로 기기와 알맞은 영상을 고른다. 틀리면 창 안에서 바꿀 수 있다.
export function detect({ userAgent = '', platform = '', maxTouchPoints = 0 } = {}) {
  const ua = userAgent;
  const inApp = IN_APP.test(ua);
  const ios = /iPhone|iPad|iPod/.test(ua) || (platform === 'MacIntel' && maxTouchPoints > 1);
  if (ios) {
    const iosChrome = /CriOS\//.test(ua);
    // iOS 26부터 사파리의 "iPhone OS" 숫자는 18에 멈춰 있어서 Version 숫자를 본다.
    const v = Number((ua.match(/Version\/(\d+)/) || [])[1] || 0);
    const kind = iosChrome || v < 26 ? 'iphone-share' : v === 26 ? 'iphone26' : 'iphone27';
    return { os: 'ios', kind: inApp && !v ? 'iphone27' : kind, inApp, iosChrome };
  }
  if (/Android/i.test(ua)) {
    return { os: 'android', kind: /SamsungBrowser\//.test(ua) ? 'android-samsung' : 'android-chrome', inApp, iosChrome: false };
  }
  return { os: 'other', kind: 'iphone27', inApp: false, iosChrome: false };
}

function el(tag, cls, text) {
  const n = document.createElement(tag);
  if (cls) n.className = cls;
  if (text !== undefined) n.textContent = text;
  return n;
}

let dialog = null;

/**
 * 안내 창을 연다.
 * @param {{lang?: 'ko'|'en', base?: string, note?: string, text?: object}} [opts]
 *   base: 영상 폴더 주소(끝에 / 포함), note: 아이폰 사용자에게만 덧붙일 한 줄, text: 말투를 바꿀 문구
 */
export function openInstallGuide({ lang = 'ko', base = 'guide/', note = '', text = {} } = {}) {
  if (dialog) return dialog;
  const L = { ...TEXT[lang], ...text, hints: { ...TEXT[lang].hints, ...(text.hints || {}) } };
  const me = detect(navigator);
  const opener = document.activeElement;
  let os = me.os === 'android' ? 'android' : 'ios';
  let kind = me.kind;

  const d = el('dialog', 'install-guide');
  d.setAttribute('aria-labelledby', 'install-guide-title');
  const head = el('div', 'ig-head');
  const h = el('h2', '', L.title);
  h.id = 'install-guide-title';
  const x = el('button', 'ig-close', L.close);
  x.type = 'button';
  x.addEventListener('click', () => d.close());
  head.append(h, x);
  d.append(head);
  if (me.inApp) d.append(el('p', 'ig-alert', L.inApp));

  const tabs = el('div', 'ig-seg');
  tabs.setAttribute('role', 'group');
  tabs.setAttribute('aria-label', L.phone);
  const video = el('video', 'ig-video');
  Object.assign(video, { muted: true, loop: true, playsInline: true, controls: true, preload: 'auto' });
  video.setAttribute('playsinline', '');
  video.setAttribute('muted', '');
  video.setAttribute('aria-label', L.video);
  video.disableRemotePlayback = true;
  // 영상을 못 받으면(오프라인 등) 칸을 접고 글 순서만 남긴다.
  video.addEventListener('error', () => { video.hidden = true; });
  const steps = el('ol', 'ig-steps');
  const pickLabel = el('p', 'ig-label');
  pickLabel.id = 'install-guide-pick';
  const pick = el('div', 'ig-seg ig-small');
  pick.setAttribute('role', 'group');
  pick.setAttribute('aria-labelledby', pickLabel.id);
  const hint = el('p', 'ig-hint');
  const noteLine = el('p', 'ig-note', note);
  const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;

  function choose(label, on, pressed) {
    const b = el('button', '', label);
    b.type = 'button';
    b.setAttribute('aria-pressed', String(pressed));
    b.addEventListener('click', on);
    return b;
  }
  function render() {
    const at = document.activeElement?.closest?.('.ig-seg');
    tabs.replaceChildren(...['ios', 'android'].map((o) => choose(L[o], () => {
      if (o === os) return;
      os = o;
      kind = me.os === o ? me.kind : KINDS[o][0];
      render();
    }, o === os)));
    pickLabel.textContent = os === 'ios' ? L.pickIos : L.pickAndroid;
    pick.replaceChildren(...KINDS[os].map((k) => choose(L.kinds[k], () => { if (k !== kind) { kind = k; render(); } }, k === kind)));
    // 누른 버튼을 새로 그려도 키보드 위치를 잃지 않게 한다.
    if (at === tabs || at === pick) at.querySelector('[aria-pressed="true"]')?.focus();
    steps.replaceChildren(...L.steps[kind].map((s) => el('li', '', s)));
    noteLine.hidden = !note || os !== 'ios';
    hint.textContent = os === 'ios' ? (me.iosChrome ? L.hints.iosChrome : L.hints.ios) : L.hints[kind];
    const src = `${base}${kind}${lang === 'en' ? '-en' : ''}.mp4`;
    if (video.getAttribute('src') !== src) {
      video.hidden = false;
      video.src = src;
      // 저전력 모드처럼 자동 재생이 막히면 재생 버튼이 그대로 보인다.
      if (!calm) video.play()?.catch?.(() => {});
    }
  }
  d.append(tabs, video, pickLabel, pick, steps, hint, noteLine);
  // 창 바깥(어두운 곳)을 누르면 닫는다. 창 안쪽 여백도 대상이 d라서 위치로 가린다.
  d.addEventListener('click', (e) => {
    if (e.target !== d) return;
    const r = d.getBoundingClientRect();
    if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) d.close();
  });
  d.addEventListener('close', () => {
    video.pause?.();
    video.removeAttribute('src');
    d.remove();
    dialog = null;
    opener?.focus?.();
  });
  document.body.append(d);
  dialog = d;
  render();
  d.showModal();
  return d;
}
