/** @vitest-environment jsdom */

import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import type { AuthUser } from '../api/authApi';
import { getApi, getAccessToken } from '../api/client';
import { getSavedUser, isAuthenticated, logout, revokeAndLogout, saveAuth } from './authStore';

const user: AuthUser = {
  id: 1,
  email: 'qa@example.test',
  nickname: 'QA',
  loginType: 'LOCAL',
  role: 'USER',
  status: 'ACTIVE',
  termsAgreed: true,
  privacyAgreed: true,
  marketingAgreed: false,
  termsRequired: false,
  createdAt: '2026-09-29T00:00:00',
};

beforeEach(() => localStorage.clear());
afterEach(() => {
  vi.unstubAllGlobals();
  localStorage.clear();
});

test('로컬 로그인 결과를 저장하고 Bearer 요청에 사용하며 로그아웃 시 제거한다', async () => {
  saveAuth('test-only-token', user);
  const fetchMock = vi.fn().mockResolvedValue({
    ok: true,
    status: 200,
    text: async () => JSON.stringify({ success: true, data: user, error: null }),
  });
  vi.stubGlobal('fetch', fetchMock);

  expect(isAuthenticated()).toBe(true);
  expect(getSavedUser()).toEqual(user);
  await getApi('/api/auth/me');
  expect((fetchMock.mock.calls[0][1].headers as Headers).get('Authorization')).toBe('Bearer test-only-token');

  logout();
  expect(getAccessToken()).toBeNull();
  expect(getSavedUser()).toBeNull();
  expect(isAuthenticated()).toBe(false);
});

test('401은 저장된 인증을 제거한다', async () => {
  saveAuth('test-only-token', user);
  vi.stubGlobal('window', { location: { pathname: '/dashboard', href: 'http://localhost/dashboard' } });
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: false,
    status: 401,
    text: async () => JSON.stringify({ success: false, error: { code: 'INVALID_TOKEN', message: 'Invalid token.', details: [] } }),
  }));

  await expect(getApi('/api/auth/me')).rejects.toMatchObject({ code: 'INVALID_TOKEN' });
  expect(getAccessToken()).toBeNull();
  expect(getSavedUser()).toBeNull();
  expect(window.location.href).toBe('/login');
});

test('서버 연결 실패는 토큰을 불필요하게 삭제하지 않는다', async () => {
  saveAuth('test-only-token', user);
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('network error')));

  await expect(getApi('/api/auth/me')).rejects.toMatchObject({ code: 'SERVER_UNAVAILABLE' });
  expect(getAccessToken()).toBe('test-only-token');
  expect(getSavedUser()).toEqual(user);
});

test('로그아웃은 현재 Bearer로 서버 폐기를 요청하고 로컬 인증을 즉시 제거한다', async () => {
  saveAuth('test-only-token', user);
  const fetchMock = vi.fn().mockResolvedValue({
    ok: true,
    status: 200,
    text: async () => JSON.stringify({ success: true, data: null, error: null }),
  });
  vi.stubGlobal('fetch', fetchMock);

  const result = await revokeAndLogout();

  expect(result).toBe(true);
  expect(fetchMock).toHaveBeenCalledTimes(1);
  expect(fetchMock.mock.calls[0][0]).toContain('/api/auth/logout');
  expect((fetchMock.mock.calls[0][1].headers as Headers).get('Authorization')).toBe('Bearer test-only-token');
  expect(isAuthenticated()).toBe(false);
});

test('서버 장애여도 이 기기의 로그아웃은 완료하지만 폐기 미확인을 반환한다', async () => {
  saveAuth('test-only-token', user);
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('network error')));

  expect(await revokeAndLogout()).toBe(false);
  expect(isAuthenticated()).toBe(false);
});

test('현재 JWT가 401이어도 다른 기기의 서버 폐기를 확정하지 않고 로컬 인증은 제거한다', async () => {
  saveAuth('test-only-token', user);
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: false,
    status: 401,
    text: async () => JSON.stringify({ success: false, error: { code: 'INVALID_TOKEN', message: 'Invalid token.', details: [] } }),
  }));

  expect(await revokeAndLogout()).toBe(false);
  expect(isAuthenticated()).toBe(false);
});
