-- V85 — 클럽 기수의 저장 시각을 서울 0시 기준에서 UTC 0시 기준으로 옮긴다 (POL-0012, 2026-12-30 소유자 확정)
-- 적힌 날짜는 그대로 둔다. 예: 서울 4월 4일 0시(4/3 15:00 UTC) → 4월 4일 00:00 UTC. 서울은 서머타임이 없어 +9시간 고정이다.
--
-- 대상은 프로그램 종류가 CLUB 인 기수뿐이다. 일반 스터디는 옮기지 않는다.
--   - STUDY.START_AT · END_AT            서울 0시 = 15:00:00 UTC 인 값
--   - STUDY_RECRUITMENT.RECRUIT_DEADLINE_AT  서울 23:59:59 = 14:59:59 UTC 인 값 (「지금 마감」처럼 다른 시각은 그 순간 그대로)
--   - STUDY_MEETING.SCHEDULED_AT         일반 반의 서울 0시 = 15:00:00 UTC 인 회차
-- 시각 조건에 맞는 행만 옮기므로 이미 UTC 인 행(00:00:00 · 23:59:59)은 다시 옮기지 않는다. 여러 번 돌려도 결과가 같다.
-- 회차는 같은 행(ID)을 옮긴다 — 출석 기록은 지우지 않고 그 회차에 남는다.

UPDATE STUDY_MEETING
SET SCHEDULED_AT = TIMESTAMPADD(HOUR, 9, SCHEDULED_AT)
WHERE HOUR(SCHEDULED_AT) = 15
  AND MINUTE(SCHEDULED_AT) = 0
  AND SECOND(SCHEDULED_AT) = 0
  AND STUDY_GROUP_ID IN (SELECT g.ID
                         FROM STUDY_GROUP g
                                  JOIN STUDY s ON s.ID = g.STUDY_ID
                                  JOIN STUDY_PROGRAM p ON p.ID = s.PROGRAM_ID
                         WHERE p.STUDY_KIND = 'CLUB'
                           AND g.GROUP_TYPE = 'REGULAR');

UPDATE STUDY_RECRUITMENT
SET RECRUIT_DEADLINE_AT = TIMESTAMPADD(HOUR, 9, RECRUIT_DEADLINE_AT)
WHERE HOUR(RECRUIT_DEADLINE_AT) = 14
  AND MINUTE(RECRUIT_DEADLINE_AT) = 59
  AND SECOND(RECRUIT_DEADLINE_AT) = 59
  AND STUDY_ID IN (SELECT s.ID
                   FROM STUDY s
                            JOIN STUDY_PROGRAM p ON p.ID = s.PROGRAM_ID
                   WHERE p.STUDY_KIND = 'CLUB');

UPDATE STUDY
SET START_AT = TIMESTAMPADD(HOUR, 9, START_AT)
WHERE HOUR(START_AT) = 15
  AND MINUTE(START_AT) = 0
  AND SECOND(START_AT) = 0
  AND PROGRAM_ID IN (SELECT ID FROM STUDY_PROGRAM WHERE STUDY_KIND = 'CLUB');

UPDATE STUDY
SET END_AT = TIMESTAMPADD(HOUR, 9, END_AT)
WHERE HOUR(END_AT) = 15
  AND MINUTE(END_AT) = 0
  AND SECOND(END_AT) = 0
  AND PROGRAM_ID IN (SELECT ID FROM STUDY_PROGRAM WHERE STUDY_KIND = 'CLUB');
