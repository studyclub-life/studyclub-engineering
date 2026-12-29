import { zoneLabel } from '@studyclub/utils';

/**
 * 클럽 기수의 날짜는 보는 사람의 시간대로 환산하지 않는다 — 입력한 날짜에 기수 시간대 이름을 붙인다 (POL-0012 「기수 날짜의 시간대」).
 * 저장한 시간대가 없는 기수(이미 등록된 것)는 서울이다. TODO(api): 응답의 기수 시간대
 */
export function withCohortZone(date: string, study?: object, locale: 'ko' | 'en' = 'ko'): string {
  const zone = (study as { cohortTimeZone?: string } | undefined)?.cohortTimeZone ?? 'Asia/Seoul';
  return `${date} (${zoneLabel(zone, locale).split(' · ').pop()})`;
}
