import type { Study } from '@studyclub/types';

/**
 * 클럽의 날짜는 UTC+0 으로 저장 · 계산한다. 화면에는 시간대를 안내하지 않는다 — 각자 시간대 기준으로 인증한다 (POL-0012 「클럽 날짜는 UTC+0」).
 */
export const CLUB_ZONE = 'UTC';

export function isClub(study: Study): boolean {
  return study.kind === 'club' || study.program?.kind === 'club';
}
