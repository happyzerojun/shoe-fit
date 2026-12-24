<div align="center">
  <h1>👟 shoe-fit</h1>
  <p><a href="https://github.com/happyzerojun/shoe-fit/actions/workflows/ci.yml"><img src="https://github.com/happyzerojun/shoe-fit/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a></p>
  <p><strong>집에서 발 사진 2장으로 브랜드·모델별 운동화 사이즈와 폭을 추천하는 데모 서비스</strong></p>
  <p>🧪 <b>테스트</b> 28개 &nbsp;·&nbsp; 📐 A4 원근 보정(호모그래피, 순수 Java) &nbsp;·&nbsp; 💳 모의 결제 / 토스 테스트 키만 허용 &nbsp;·&nbsp; PRD: <a href="https://claude.ai/artifact/E3iStqx92xCUbHrBEcxqWz">링크</a></p>
</div>

## 🎯 한눈에 보기

| 문제 | 해결 | 증거 (테스트) |
|---|---|---|
| 휴대폰으로 찍은 사진은 **비스듬해서 길이를 잴 수 없다** | 종이(A4) 네 모서리 → 호모그래피로 원근 보정(OpenCV 없이 순수 Java), 너무 비스듬하면 다시 찍게 안내 | 원근 있는 합성 사진에서 길이·너비 1mm 안 복원, 모서리 순서 꼬임 거부 |
| 같은 카카오 계정으로 **동시에 로그인**하면 회원이 두 명 | UNIQUE 제약 + 위반 시 재조회 | 동시 로그인 10건 → 회원 1명 |
| 결제가 **중복 승인**되거나 금액이 위조된다 | `payment.measurement_id` UNIQUE + `version` 낙관적 락, 금액은 서버가 검증 | 승인 멱등, 금액 위조 거부, 동시 주문 10건 → 1건 |
| 외부 결제 승인을 기다리는 동안 **커넥션 풀이 고갈** | 외부 API는 DB 트랜잭션 밖에서 호출, PG 승인 후 저장 실패는 `RECONCILE` ERROR 로그 | – |
| 사진에 **위치정보(EXIF GPS)** 가 실려 서버로 간다 | 브라우저에서 1600px로 줄여 다시 그려 업로드(메타데이터 제거), 측정에 쓰면 바로·안 쓰면 7일 뒤 삭제, 확장자 대신 파일 앞 바이트로 형식 판별 | 확장자 속인 파일 거부, 남의 사진 키 거부 |

## 💻 Tech Stack

| 구분 | 기술 |
|---|---|
| **Backend** | ![Java 21](https://img.shields.io/badge/Java_21-007396?style=flat&logo=openjdk&logoColor=white) ![Spring Boot 3.4](https://img.shields.io/badge/Spring_Boot_3.4-6DB33F?style=flat&logo=springboot&logoColor=white) ![Spring Security OAuth2](https://img.shields.io/badge/Spring_Security_OAuth2-6DB33F?style=flat&logo=springsecurity&logoColor=white) ![Spring Data JPA](https://img.shields.io/badge/Spring_Data_JPA-6DB33F?style=flat&logo=spring&logoColor=white) ![Flyway](https://img.shields.io/badge/Flyway-CC0200?style=flat&logo=flyway&logoColor=white) ![Gradle](https://img.shields.io/badge/Gradle-02303A?style=flat&logo=gradle&logoColor=white) |
| **Database** | ![H2](https://img.shields.io/badge/H2-09476B?style=flat&logo=h2database&logoColor=white) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL_운영(Neon)-4169E1?style=flat&logo=postgresql&logoColor=white) |
| **External** | ![Kakao Login](https://img.shields.io/badge/카카오_로그인-FFCD00?style=flat&logo=kakao&logoColor=black) ![Toss Payments](https://img.shields.io/badge/토스페이먼츠_테스트-0064FF?style=flat&logo=toss&logoColor=white) |
| **Frontend** | ![HTML_CSS_JS](https://img.shields.io/badge/HTML_CSS_JS-E34F26?style=flat&logo=html5&logoColor=white) (빌드 도구 없음, Canvas로 점 찍기·돋보기) |
| **Infra / CI** | ![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat&logo=docker&logoColor=white) ![Render](https://img.shields.io/badge/Render-46E3B7?style=flat&logo=render&logoColor=black) ![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=flat&logo=githubactions&logoColor=white) |

## ✨ 화면

**▶ 내레이션 시연 영상 (55초, 목소리·배경음 포함)**

https://github.com/user-attachments/assets/1ce878bb-4bc5-4e8a-9cb8-5311993f3d02

<sub>재생이 안 되면 [영상 파일](docs/demo/narrated.mp4)을 열어 주세요.</sub>

**GIF**

`./gradlew bootRun --args='--spring.profiles.active=local --shoefit.dev-login.enabled=true'`로 띄운 앱을 자동으로 조작해 녹화했어요. 발 사진은 **녹화용으로 만든 합성 이미지**(A4 종이 위 발 모양)예요. 왼발·오른발 사진 업로드 → 종이 모서리 4개와 발 끝·볼 점 찍기 → 설문 → 측정(263.5mm) → 추천 1개 무료 → 모의 결제 후 10개 순서예요. 영상: [docs/demo/demo.mp4](docs/demo/demo.mp4)

<img src="docs/demo/demo.gif" width="360" alt="shoe-fit 시연"/>

## 1주 차 범위 (완료)
- Spring Boot 3.4 / Java 21 / Spring Data JPA / Flyway
- ERD 전체 테이블 마이그레이션 (`V1__init.sql`), 신발 30개 모델 시드 (`V2__seed_shoe_models.sql`, RunRepeat 실측 참고값)
- 카카오 로그인 (Spring Security OAuth2 Client), `GET /api/me`
- `GET /api/shoe-models` (로그인 불필요)

## 2주 차 범위 (완료)
- 사진 업로드 `POST /api/photos` (JPG/PNG/WEBP, 10MB, 파일 앞 바이트로 형식 판별, 측정에 쓰면 바로·안 쓰면 7일 뒤 삭제, 회원당 하루 20장)
- 측정 `POST /api/measurements`, `GET /api/measurements/{id}`, `GET /api/measurements` (본인 것만)
- A4 원근 보정: 네 모서리 → 호모그래피(순수 Java, OpenCV 없음). 종이 모서리 시작점·방향 무관
- 측정 화면 `/measure.html`: 빌드 도구 없는 HTML+JS, 돋보기, 사진을 브라우저에서 1600px로 줄여 올림(EXIF 위치정보 제거)

## 3·4주 차 범위 (완료)
- 추천 엔진: 발 길이·발볼·아치·용도·불편 부위 + 모델별 사이즈 편차로 10개 모델 점수화 (가중치는 전부 가정, 피드백으로 보정 예정)
- 무료 1개 / 2,900원 결제 후 10개 전체. 결과 화면 `/result.html?m={측정ID}`
- 결제: 기본 모의 결제(`PAYMENT_MODE=mock`, 돈 안 나감). 토스 테스트 키만 허용(`PAYMENT_MODE=toss`, `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY`는 `test_`로 시작해야 기동). 사업자등록 전이라 라이브 키는 막아 둠
- 구매 링크 `/r/{추천ID}`: 클릭 기록 후 쇼핑몰 검색으로 302. 결제 전 유료 추천은 404. 제휴 ID를 붙이면 결과 화면에 공정위 문구를 넣어야 함
- 착화 피드백(작아요/맞아요/커요): 보정 계수 재계산용

## 실행 (맥·윈도우 공통, Java 21만 있으면 됨)
```bash
# 카카오 키 없이 화면 확인 (로컬 전용 가짜 로그인, local 프로필 + 설정 둘 다 있어야 켜짐)
./gradlew bootRun --args='--spring.profiles.active=local --shoefit.dev-login.enabled=true'      # 맥
gradlew.bat bootRun --args="--spring.profiles.active=local --shoefit.dev-login.enabled=true"     # 윈도우
# → http://localhost:8080/dev/login?nickname=영준  →  측정 화면으로 이동

# 카카오 로그인
export KAKAO_CLIENT_ID=<카카오 REST API 키>
./gradlew bootRun
# → http://localhost:8080
```
카카오 디벨로퍼스 → 카카오 로그인 → Redirect URI에 `http://localhost:8080/login/oauth2/code/kakao` 등록, 동의항목에서 닉네임 켜기.
- 가짜 로그인은 `local` 프로필이면서 `shoefit.dev-login.enabled=true` 일 때만 켜진다. 배포(기본 프로필)에서는 설정을 켜도 열리지 않는다.
- 휴대폰으로 시험하려면 같은 와이파이에서 `http://<노트북 IP>:8080` (카메라 촬영은 https 가 아니어도 파일 선택으로 동작).

### 저사양(윈도우 8GB) 메모
- Docker 없이 H2 메모리 DB로 뜬다. 앱 힙 512MB, Gradle 768MB, 테스트 768MB 상한.
- 실측: 앱 기동 후 약 380MB(측정 1회 후, 리눅스 기준). 8GB 노트북에서 IDE·브라우저와 함께 돌릴 여유가 있다.
- 소스 인코딩을 UTF-8로 고정해 윈도우 기본(MS949)에서도 한글 테스트 이름이 깨지지 않는다.

운영: `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` 환경 변수.

## 무료 배포 (Render, 데모 전용)
- `render.yaml` + `Dockerfile`. Render에서 GitHub 저장소 주소로 Blueprint를 만들면 끝(배포 주소: https://shoe-fit.onrender.com). 로컬 개발엔 Docker를 쓰지 않는다.
- 게스트 체험(`GUEST_LOGIN_ENABLED=true`): 누를 때마다 새 체험 계정. 카카오 키 없이 전 과정을 써 볼 수 있다. 최근 1시간 60명·IP당 5명 상한, 6시간 지난 게스트 기록은 자동 삭제.
- DB는 Neon 무료 Postgres라 재배포·재시작에도 기록이 남는다(카드 없는 무료 플랜, 한도를 넘으면 청구 없이 멈춤). 결제는 모의 결제.
- JVM: 힙 256MB, SerialGC. 실측 RSS 약 284MB(로컬 리눅스)라 512MB 인스턴스에 들어간다(인스턴스 메모리는 가정).
- 요청 수 제한, 하루 사용 한도, 장애 대응, 요금 0원 유지 방법: [docs/운영-장애대응.md](docs/운영-장애대응.md)

## 테스트
```bash
./gradlew test        # 윈도우: gradlew.bat test
```
- 같은 카카오 계정 동시 로그인 10건 → 회원 1명만 생성 (UNIQUE + 재조회)
- 비로그인 `/api/me` → 401, 로그인 시 내 정보 반환
- 모델 목록: 2026-12-24 기준 추천에 쓰는 28개(V5에서 후속 모델 24개 추가, 단종·한국 미판매 모델은 기록만 남김)
- 원근 있는 합성 사진에서 길이·너비 1mm 안 복원, 모서리 순서 꼬임 거부
- 남의 측정 404, 남의 사진 키 거부, 확장자 속인 파일 거부, CSRF 없는 POST 403
- 추천: 모델별 사이즈 편차, 평발→안정화 1순위, 발볼 넓으면 와이드 추천
- 결제: 무료 1개→결제→10개, 승인 멱등, 금액 위조 거부, 남의 결제 404, 동시 주문 10건→1건
- 구매 링크 클릭 기록, 결제 전 유료 링크 404, 피드백 본인만·덮어쓰기

## 설계 메모
- 외부 API(결제 승인 등)는 DB 트랜잭션 밖에서 호출한다 (커넥션 풀 고갈 방지).
- 결제 중복은 `payment.measurement_id` UNIQUE + `version` 낙관적 락으로 막는다 (4주 차, 구현).
- PG 승인은 됐는데 DB 저장이 실패하면 `RECONCILE` ERROR 로그를 남긴다. 대사 배치는 실서비스 전 과제.
