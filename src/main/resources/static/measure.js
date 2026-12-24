// 빌드 도구 없이 돌아가는 측정 화면. 사진은 브라우저에서 줄여(최대 1600px) 올리므로
// 위치정보(EXIF GPS)가 서버로 가지 않고, 업로드 용량도 1/5 수준으로 줄어든다.
const MAX_SIDE = 1600;
const STEPS = [
  ['paper', '종이 모서리 1'], ['paper', '종이 모서리 2 (옆 모서리로 한 바퀴 돌며)'],
  ['paper', '종이 모서리 3'], ['paper', '종이 모서리 4'],
  ['heel', '뒤꿈치가 벽에 닿은 곳(종이 모서리 선 위)'], ['toe', '가장 긴 발가락 끝'],
  ['ballInner', '엄지 쪽 볼 가장 튀어나온 곳'], ['ballOuter', '새끼 쪽 볼 가장 튀어나온 곳'],
];
const COLORS = { paper: '#0a7cff', heel: '#ff9500', toe: '#ff3b30', ballInner: '#34c759', ballOuter: '#34c759' };

const feet = { left: makeFoot('left', '왼발'), right: makeFoot('right', '오른발') };

function makeFoot(id, title) {
  const root = document.getElementById(id);
  root.innerHTML = `
    <h2>${title}</h2>
    <div class="card">
      <label class="file"><input type="file" accept="image/*" capture="environment" aria-label="${title} 사진"><span class="btn soft">${title} 사진 찍기</span></label>
      <div class="stage" hidden>
        <p class="step"></p>
        <canvas class="photo"></canvas>
        <canvas class="loupe" width="120" height="120"></canvas>
        <div class="row">
          <button class="btn secondary" data-act="undo">한 점 지우기</button>
          <button class="btn secondary" data-act="reset">처음부터</button>
        </div>
      </div>
    </div>`;
  const foot = {
    title, root, img: null, blob: null, points: [],
    canvas: root.querySelector('canvas.photo'), loupe: root.querySelector('canvas.loupe'),
    stage: root.querySelector('.stage'), stepEl: root.querySelector('.step'),
  };
  root.querySelector('input[type=file]').addEventListener('change', e => load(foot, e.target.files[0]));
  root.querySelector('[data-act=undo]').onclick = () => { foot.points.pop(); redraw(foot); };
  root.querySelector('[data-act=reset]').onclick = () => { foot.points = []; redraw(foot); };

  const toImage = e => {
    const r = foot.canvas.getBoundingClientRect();
    return { x: (e.clientX - r.left) * foot.canvas.width / r.width, y: (e.clientY - r.top) * foot.canvas.height / r.height };
  };
  foot.canvas.addEventListener('pointerdown', e => { foot.canvas.setPointerCapture(e.pointerId); showLoupe(foot, toImage(e)); });
  foot.canvas.addEventListener('pointermove', e => { if (e.buttons) showLoupe(foot, toImage(e)); });
  // 손가락을 뗀 위치에 점을 찍는다. 누른 채 움직이며 돋보기로 정확한 위치를 맞출 수 있다.
  foot.canvas.addEventListener('pointerup', e => {
    foot.loupe.style.display = 'none';
    if (foot.points.length < STEPS.length) { foot.points.push(toImage(e)); redraw(foot); }
  });
  return foot;
}

async function load(foot, file) {
  if (!file) return;
  const img = await createImageBitmap(file, { imageOrientation: 'from-image' }).catch(() => null);
  if (!img) { setError('이 사진 형식은 열 수 없어요. 카메라 설정에서 "높은 호환성"(JPG)으로 찍어 주세요.'); return; }
  const scale = Math.min(1, MAX_SIDE / Math.max(img.width, img.height));
  const c = foot.canvas;
  c.width = Math.round(img.width * scale);
  c.height = Math.round(img.height * scale);
  const off = document.createElement('canvas');
  off.width = c.width; off.height = c.height;
  off.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
  foot.img = off;
  foot.blob = await new Promise(res => off.toBlob(res, 'image/jpeg', 0.9));
  foot.points = [];
  foot.stage.hidden = false;
  foot.root.querySelector('.file .btn').textContent = `${foot.title} 사진 다시 찍기`;
  setError('');
  redraw(foot);
}

// 측정이 끝나면 아래 고정 버튼을 결과 보기로 바꾼다. 점이나 설문을 바꾸면 다시 측정하기로 돌아간다.
function setMeasured(id) {
  const link = document.getElementById('toResult');
  if (id) link.href = `/result.html?m=${id}`;
  link.hidden = !id;
  document.getElementById('submit').hidden = !!id;
}
document.getElementById('survey')?.addEventListener('input', () => { setMeasured(null); updateSubmit(); });

function redraw(foot) {
  const ctx = foot.canvas.getContext('2d');
  ctx.drawImage(foot.img, 0, 0);
  const r = Math.max(6, foot.canvas.width / 90); // 폰 화면에서도 보이게
  ctx.lineWidth = r / 2;
  const paper = foot.points.slice(0, 4);
  if (paper.length > 1) {
    ctx.strokeStyle = COLORS.paper;
    ctx.beginPath();
    paper.forEach((p, i) => i ? ctx.lineTo(p.x, p.y) : ctx.moveTo(p.x, p.y));
    if (paper.length === 4) ctx.closePath();
    ctx.stroke();
  }
  foot.points.forEach((p, i) => {
    ctx.fillStyle = COLORS[STEPS[i][0]];
    ctx.beginPath(); ctx.arc(p.x, p.y, r, 0, Math.PI * 2); ctx.fill();
  });
  const n = foot.points.length;
  setMeasured(null);
  foot.stepEl.textContent = n < STEPS.length ? `${n + 1}/${STEPS.length} · ${STEPS[n][1]}을(를) 눌러 주세요` : '점 찍기 완료';
  updateSubmit();
}

function showLoupe(foot, p) {
  const l = foot.loupe, ctx = l.getContext('2d'), zoom = 3, half = 60 / zoom;
  l.style.display = 'block';
  ctx.clearRect(0, 0, 120, 120);
  ctx.drawImage(foot.canvas, p.x - half, p.y - half, half * 2, half * 2, 0, 0, 120, 120);
  ctx.strokeStyle = '#fff'; ctx.lineWidth = 1;
  ctx.beginPath(); ctx.moveTo(60, 50); ctx.lineTo(60, 70); ctx.moveTo(50, 60); ctx.lineTo(70, 60); ctx.stroke();
}

// 평소 사이즈는 비교 기준이라 꼭 받는다(예전에는 260이 미리 들어 있어 안 바꾸면 "재측정 권장"이 잘못 떴다).
function usualSizeOk() {
  const v = Number(document.getElementById('usualSize').value);
  return Number.isInteger(v) && v >= 200 && v <= 320;
}

function updateSubmit() {
  const photosDone = Object.values(feet).every(f => f.blob && f.points.length === STEPS.length);
  const btn = document.getElementById('submit');
  btn.disabled = !photosDone || !usualSizeOk();
  btn.textContent = photosDone && !usualSizeOk() ? '평소 사이즈를 적어 주세요' : '측정하기';
}

function setError(msg) { document.getElementById('error').textContent = msg; }

function footPoints(foot) {
  const pt = p => ({ x: Math.round(p.x * 10) / 10, y: Math.round(p.y * 10) / 10 });
  const ps = foot.points.map(pt);
  return { paperCorners: ps.slice(0, 4), heel: ps[4], toe: ps[5], ballInner: ps[6], ballOuter: ps[7] };
}

async function api(path, opts = {}) {
  const r = await fetch(path, { credentials: 'same-origin', ...opts });
  if (r.status === 401) { location.href = '/oauth2/authorization/kakao'; throw new Error('login'); }
  const body = r.headers.get('content-type')?.includes('json') ? await r.json() : null;
  if (!r.ok) throw new Error(body?.message || `요청 실패 (${r.status})`);
  return body;
}

document.getElementById('submit').onclick = async () => {
  const btn = document.getElementById('submit');
  btn.disabled = true; btn.textContent = '재는 중이에요…'; setError('');
  try {
    const csrf = await api('/api/csrf');
    const headers = { [csrf.headerName]: csrf.token };
    const upload = async foot => {
      const form = new FormData();
      form.append('file', foot.blob, 'foot.jpg');
      return (await api('/api/photos', { method: 'POST', headers, body: form })).photoKey;
    };
    const [leftKey, rightKey] = await Promise.all([upload(feet.left), upload(feet.right)]);
    const discomforts = [...document.querySelectorAll('#discomforts input:checked')].map(i => i.value);
    const m = await api('/api/measurements', {
      method: 'POST',
      headers: { ...headers, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        leftPhotoKey: leftKey, rightPhotoKey: rightKey,
        left: footPoints(feet.left), right: footPoints(feet.right),
        archType: val('archType'),
        survey: {
          shoeType: val('shoeType'), usualSize: Number(val('usualSize')),
          currentShoe: val('currentShoe') || null, discomforts, weeklyKm: val('weeklyKm'),
        },
      }),
    });
    showResult(m);
  } catch (e) {
    if (e.message !== 'login') setError(e.message);
  } finally {
    updateSubmit();
  }
};

function val(id) { return document.getElementById(id).value.trim(); }

function showResult(m) {
  const longer = Math.max(m.leftLengthMm, m.rightLengthMm);
  document.getElementById('result').innerHTML = `
    <h2>측정 결과</h2>
    <div class="card"><table class="result">
      <tr><td>왼발 길이</td><td><b>${m.leftLengthMm} mm</b></td></tr>
      <tr><td>오른발 길이</td><td><b>${m.rightLengthMm} mm</b></td></tr>
      <tr><td>볼 너비</td><td><b>${m.ballWidthMm} mm</b></td></tr>
    </table>
    <p class="muted">신발은 더 긴 발(${longer} mm) 기준으로 고릅니다.</p></div>`;
  setMeasured(m.id);
  document.getElementById('result').scrollIntoView({ behavior: 'smooth' });
}
