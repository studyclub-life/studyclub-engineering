# 클럽 날짜를 UTC+0 으로 판정 (study-create · study-edit · captain-view-attendees)

대상: stage (`back-office-front-develop` · `core-front-develop`). 정책 [POL-0012](../../01-planning/_registry/policies/POL-0012-club-cohort.md) · [POL-0006](../../01-planning/_registry/policies/POL-0006-timezone.md). 스테이지의 테스트 계정만 쓰고, 만든 스터디는 지운다. UTC 0시는 서울 09시다.

| ID | 절차 | 기대 결과 |
|---|---|---|
| CU-01 | 헤더를 뉴욕으로 두고 시작일 3/1, 종료일 3/31 인 클럽을 등록 | 상세·목록의 기간이 3/1~3/31. 회차는 날마다 UTC 0시 하나 |
| CU-02 | 헤더를 서울로 바꿔 같은 클럽의 상세·스터디 목록·사용자 사이트 상세를 본다 | 날짜는 그대로 3/1~3/31 |
| CU-03 | 등록·수정 폼에서 「입력 일시 기준」 줄을 본다 | 클럽에는 줄이 없고 스터디는 헤더 시간대 |
| CU-04 | 클럽 등록·수정 폼에서 모집 시간대를 찾는다 | 고르는 칸이 없고, 저장된 값은 「한국 미국 동시」 |
| CU-05 | API 로 클럽의 모집 시간대에 다른 값을 보내 저장, 추가 모집, 다음 달 기수 | 400 없이 저장되고 값은 「한국 미국 동시」 |
| CU-06 | 「다음 달 기수 만들기」 | 시작·종료·모집 마감이 UTC 날짜이고 시간대 표시가 없다 |
| CU-07 | 서울 00:00~09:00 사이에 앱에서 출석을 저장하고, 클럽에 연결된 디스코드에서 `/출석` 을 친다 | 앱의 「오늘」은 UTC 날짜(서울의 전날)라 서울의 오늘 열은 휴가만 받는다. 디스코드는 아무 것도 기록하지 않는다(**소유자 답 대기 · 항목 35**. 지금 코드는 클럽에도 기록한다) |
| CU-08 | 클럽 기수에 API 로 반 추가 `POST …/groups`, 반 시간대 수정 `PATCH …/groups/{groupId}` | 둘 다 400. 스터디 종류는 그대로 된다 |
| CU-09 | 마이그레이션 V85 적용 전후로 기존 클럽 기수를 연다 | 적힌 날짜와 출석 열이 같고 서울 시간대로 저장된 시각만 9시간 뒤로 옮겨진다(시작 · 종료 · 회차는 UTC 00:00, 모집 마감은 UTC 23:59:59). 스터디는 그대로 |
| CU-10 | 클럽의 스터디 목록 마감일에 마우스를 올리고, 상세 머리의 「~마감」, 대시보드 모집 보드의 마감 툴팁, 사용자 사이트의 상세 · 신청 창의 마감 문구를 본다 (같은 화면을 스터디로도 본다) | 클럽은 날짜 · 시각만 있고 시간대 이름이 없다. 스터디는 시간대 이름이 그대로 있다 |

로컬 회귀 테스트: `ClubDatesUtcMigrationTest`, `ClubUtcDatesIntegrationTest`, `ClubPeriodTest`, `DiscordAttendanceServiceTest`, 백오피스 `StudyFormLayout.test.tsx`, core `ClubAttendanceSection.test.tsx`.
