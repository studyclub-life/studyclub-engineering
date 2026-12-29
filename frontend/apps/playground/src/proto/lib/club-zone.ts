import type { Study } from '@studyclub/types';

/** 클럽의 날짜는 모두 UTC+0 이다 — 하루는 서울 오전 9시에 시작한다 (POL-0012 「클럽 날짜는 UTC+0」). */
export const CLUB_ZONE = 'UTC';
export const CLUB_ZONE_LABEL = 'UTC+0';

export function isClub(study: Study): boolean {
  return study.kind === 'club' || study.program?.kind === 'club';
}

/** 클럽 날짜는 보는 사람의 시간대로 환산하지 않고 기준을 붙여 보인다. */
export function withUtc(date: string): string {
  return `${date} (${CLUB_ZONE_LABEL})`;
}
