# shoe-fit

집에서 발 사진 2장으로 브랜드·모델별 운동화 사이즈와 폭을 추천하는 데모 서비스. PRD: https://claude.ai/artifact/E3iStqx92xCUbHrBEcxqWz

## 1주 차 범위 (완료)
- Spring Boot 3.4 / Java 21 / Spring Data JPA / Flyway
- ERD 전체 테이블 마이그레이션 (`V1__init.sql`), 신발 30개 모델 시드 (`V2__seed_shoe_models.sql`, RunRepeat 실측 참고값)
- 카카오 로그인 (Spring Security OAuth2 Client), `GET /api/me`
- `GET /api/shoe-models` (로그인 불필요)

## 실행
```bash
# 로컬: H2(MySQL 모드) 자동 사용
export KAKAO_CLIENT_ID=<카카오 REST API 키>
export KAKAO_CLIENT_SECRET=<카카오 Client Secret, 사용 시>
gradle bootRun
# 브라우저에서 http://localhost:8080/oauth2/authorization/kakao
```
카카오 디벨로퍼스 → 카카오 로그인 → Redirect URI에 `http://localhost:8080/login/oauth2/code/kakao` 등록, 동의항목에서 닉네임 켜기.

운영: `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` 환경 변수.

## 테스트
```bash
gradle test
```
- 같은 카카오 계정 동시 로그인 10건 → 회원 1명만 생성 (UNIQUE + 재조회)
- 비로그인 `/api/me` → 401, 로그인 시 내 정보 반환
- 모델 목록 30개

## 설계 메모
- 외부 API(결제 승인 등)는 DB 트랜잭션 밖에서 호출한다 (커넥션 풀 고갈 방지).
- 결제 중복은 `payment.measurement_id` UNIQUE + `version` 낙관적 락으로 막는다 (4주 차).
