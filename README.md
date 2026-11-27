# shoe-fit

집에서 발 사진 2장으로 브랜드·모델별 운동화 사이즈와 폭을 추천하는 데모 서비스. PRD: https://claude.ai/artifact/E3iStqx92xCUbHrBEcxqWz

## 1주 차 범위 (완료)
- Spring Boot 3.4 / Java 21 / Spring Data JPA / Flyway
- ERD 전체 테이블 마이그레이션 (`V1__init.sql`), 신발 30개 모델 시드 (`V2__seed_shoe_models.sql`, RunRepeat 실측 참고값)
- 카카오 로그인 (Spring Security OAuth2 Client), `GET /api/me`
- `GET /api/shoe-models` (로그인 불필요)

## 2주 차 범위 (완료)
- 사진 업로드 `POST /api/photos` (JPG/PNG/WEBP, 10MB, 파일 앞 바이트로 형식 판별, 7일 뒤 자동 삭제)
- 측정 `POST /api/measurements`, `GET /api/measurements/{id}`, `GET /api/measurements` (본인 것만)
- A4 원근 보정: 네 모서리 → 호모그래피(순수 Java, OpenCV 없음). 종이 모서리 시작점·방향 무관
- 측정 화면 `/measure.html`: 빌드 도구 없는 HTML+JS, 돋보기, 사진을 브라우저에서 1600px로 줄여 올림(EXIF 위치정보 제거)

## 실행 (맥·윈도우 공통, Java 21만 있으면 됨)
```bash
# 카카오 키 없이 화면 확인 (로컬 전용 가짜 로그인)
./gradlew bootRun --args='--shoefit.dev-login.enabled=true'      # 맥
gradlew.bat bootRun --args="--shoefit.dev-login.enabled=true"     # 윈도우
# → http://localhost:8080/dev/login?nickname=영준  →  측정 화면으로 이동

# 카카오 로그인
export KAKAO_CLIENT_ID=<카카오 REST API 키>
./gradlew bootRun
# → http://localhost:8080
```
카카오 디벨로퍼스 → 카카오 로그인 → Redirect URI에 `http://localhost:8080/login/oauth2/code/kakao` 등록, 동의항목에서 닉네임 켜기.
- 가짜 로그인은 `shoefit.dev-login.enabled=true` 일 때만 켜진다. 운영에서는 절대 켜지 않는다.
- 휴대폰으로 시험하려면 같은 와이파이에서 `http://<노트북 IP>:8080` (카메라 촬영은 https 가 아니어도 파일 선택으로 동작).

### 저사양(윈도우 8GB) 메모
- Docker 없이 H2 메모리 DB로 뜬다. 앱 힙 512MB, Gradle 768MB, 테스트 768MB 상한.
- 실측: 앱 기동 후 약 380MB(측정 1회 후, 리눅스 기준). 8GB 노트북에서 IDE·브라우저와 함께 돌릴 여유가 있다.
- 소스 인코딩을 UTF-8로 고정해 윈도우 기본(MS949)에서도 한글 테스트 이름이 깨지지 않는다.

운영: `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` 환경 변수.

## 테스트
```bash
./gradlew test        # 윈도우: gradlew.bat test
```
- 같은 카카오 계정 동시 로그인 10건 → 회원 1명만 생성 (UNIQUE + 재조회)
- 비로그인 `/api/me` → 401, 로그인 시 내 정보 반환
- 모델 목록 30개
- 원근 있는 합성 사진에서 길이·너비 1mm 안 복원, 모서리 순서 꼬임 거부
- 남의 측정 404, 남의 사진 키 거부, 확장자 속인 파일 거부, CSRF 없는 POST 403

## 설계 메모
- 외부 API(결제 승인 등)는 DB 트랜잭션 밖에서 호출한다 (커넥션 풀 고갈 방지).
- 결제 중복은 `payment.measurement_id` UNIQUE + `version` 낙관적 락으로 막는다 (4주 차).
