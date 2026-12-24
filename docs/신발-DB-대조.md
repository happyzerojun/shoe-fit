# 신발 DB 30개 대조 (2026-12-24, 제조사 한국 공식몰·RunRepeat)
## 공통
- RunRepeat 실측값(앞코·가장 넓은 곳·사이즈 판정)은 30개 모두 저장값과 일치.
- 길이 보정(length_bias) 근거는 RunRepeat 사용자 판정뿐. 브랜드 공식 안내로 확인된 건 아디다스 SL2(한 사이즈 크게), On Cloudmonster(반 사이즈 작게 사기), 나이키 Structure 26(반 사이즈 크게)뿐.
- 22개 이상이 후속 모델이 나왔고 한국 공식몰에는 대부분 후속 모델만 있음.
## 틀린 값
- On Cloudmonster 2: 와이드 '있음' → 없음(와이드는 3에만).
- Nike Vomero 18: widest NULL → 95.6.
- On Cloudsurfer 7, Nike Invincible 3: 옛 측정법 수치라 다른 모델과 비교 불가.
## 한국 판매 상태(요약)
- 판매 중: Zoom Fly 6, Adizero Evo SL, Adizero SL2(와이드), Novablast 5, 880 v15(2E 1건), Vomero 18(일부)
- 재고 정리·품절: Pegasus 41, Structure 25, Invincible 3, Adistar 3, Nimbus 27, Kayano 31(여성만), 860 v14(여성만)
- 한국 공식몰에 없음: Cumulus 27, GT-2000 13, 1080 v14, Rebel v4, Endorphin Speed 4, Supernova Rise(1세대)
- 확인 못 함: 브룩스 3개(공식몰 열리지 않음), Ride 18·Guide 18(목록엔 19), On 2개(페이지 비어 있음)
- 호카 4개: 한국 공식몰 없음. 새 유통사(이랜드) 2027-01-01 공식몰 오픈 예정(12/22 기사).
## 후속 모델 한국 정가(확인된 것)
Pegasus 42 169,000 / Structure 26 169,000 / Evo SL 2 209,000 / Cloudmonster 3 229,000 / Cloudsurfer 2 199,000 / 1080 v15 209,000 / 860 v15 189,000 / Rebel v5 219,000 / Endorphin Speed 5 219,000(와이드 있음) / Guide 19 179,000 / GT-2000 15 159,000 / Nimbus 28 199,000 / Novablast 6 179,000 / Kayano 33 199,000
## 기타
- 뉴발란스 한국 남성은 2E가 기본(D 없음) → 미국 D 기준 실측이면 한국 판매품보다 좁게 계산됨.
## V5 마이그레이션에서 바꾼 것
- 열 두 개 추가: `active`(추천 후보로 쓸지), `kr_status`(ON_SALE, CLEARANCE, NOT_IN_KR, UNKNOWN).
- 위 틀린 값 두 개 고침. 옛 측정법 두 개와 후속 모델이 나온 모델, 한국 공식몰에 없는 모델은 `active=false`(기록은 남김).
- 후속 모델 24개 추가(RunRepeat 실측값, 2026-12-23~24 읽음). 길이 보정은 RunRepeat 사용자 판정으로 정함: True to size 0, Slightly small -3, Half size small -5mm. Cumulus 28은 한국 공식몰에 없어 넣기만 하고 끔.
- 추천 후보: 30개 중 5개 + 새로 23개 = 28개. 호카 본디 10은 RunRepeat 리뷰가 없어 본디 9를 그대로 씀.
