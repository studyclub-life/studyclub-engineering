import { afterEach, describe, expect, it, vi } from 'vitest';

import { clearSession, logout, setUser, type SessionUser } from '@/features/auth/auth';

const user = { id: 7, email: 'crew@example.com', nickname: null, picture: null, role: 'CREW' } satisfies SessionUser;

function keep(accountId: number) {
  window.sessionStorage.setItem(`sc_apply_draft_${accountId}_1`, '{"days":[]}');
}
const kept = (accountId: number) => window.sessionStorage.getItem(`sc_apply_draft_${accountId}_1`) !== null;

afterEach(() => {
  vi.unstubAllGlobals();
  window.sessionStorage.clear();
  window.localStorage.clear();
});

describe('보관한 신청서 답과 로그인 상태', () => {
  it('다른 계정으로 로그인하면 앞 계정의 답을 지우고 내 답은 남긴다', () => {
    keep(7);
    keep(8);
    setUser(user);

    expect(kept(8)).toBe(false);
    expect(kept(7)).toBe(true);
  });

  it('세션이 끊긴 것만으로는 지우지 않는다', () => {
    keep(7);
    clearSession();

    expect(kept(7)).toBe(true);
  });

  it('로그아웃하면 모두 지운다', async () => {
    vi.stubGlobal('fetch', vi.fn(async () => new Response(null, { status: 204 })));
    keep(7);
    keep(8);
    await logout();

    expect(kept(7)).toBe(false);
    expect(kept(8)).toBe(false);
  });
});
