/** @vitest-environment jsdom */

import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { kakaoCallback, type KakaoCallbackResponse, type LoginResponse } from '../api/authApi';
import { getSavedUser, isAuthenticated, saveAuth } from '../auth/authStore';
import { saveKakaoOAuthState } from '../auth/kakaoOAuthState';
import { KakaoCallbackPage } from './KakaoCallbackPage';

vi.mock('../api/authApi', () => ({ kakaoCallback: vi.fn() }));
vi.mock('../auth/authStore', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../auth/authStore')>();
  return { ...actual, saveAuth: vi.fn(actual.saveAuth) };
});

const loginResponse: LoginResponse = {
  accessToken: 'qa-token-not-real',
  tokenType: 'Bearer',
  user: {
    id: 1,
    email: 'qa@example.test',
    nickname: 'QA',
    loginType: 'KAKAO',
    role: 'USER',
    status: 'ACTIVE',
    termsAgreed: true,
    privacyAgreed: true,
    marketingAgreed: false,
    termsRequired: false,
    createdAt: '2026-09-23T00:00:00',
  },
};

let root: Root | null = null;
let container: HTMLDivElement | null = null;

async function renderCallback(url: string) {
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
  await act(async () => {
    root?.render(
      <MemoryRouter initialEntries={[url]}>
        <Routes>
          <Route path="/auth/kakao/callback" element={<KakaoCallbackPage />} />
          <Route path="/auth/kakao/account-link" element={<p>연결 화면</p>} />
          <Route path="/dashboard" element={<p>로그인 완료</p>} />
        </Routes>
      </MemoryRouter>,
    );
  });
}

async function unmountCallback() {
  if (root) {
    await act(async () => root?.unmount());
  }
  container?.remove();
  root = null;
  container = null;
}

function expectRejectedWithoutLogin() {
  expect(container?.textContent).toContain('카카오 로그인 요청을 확인할 수 없습니다. 다시 로그인해주세요.');
  expect(kakaoCallback).not.toHaveBeenCalled();
  expect(saveAuth).not.toHaveBeenCalled();
  expect(isAuthenticated()).toBe(false);
  expect(getSavedUser()).toBeNull();
}

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
  vi.mocked(kakaoCallback).mockReset();
  vi.mocked(kakaoCallback).mockResolvedValue({
    status: 'AUTHENTICATED', login: loginResponse, linkAttemptToken: null, maskedEmail: null,
  } satisfies KakaoCallbackResponse);
  vi.mocked(saveAuth).mockClear();
  vi.stubGlobal('IS_REACT_ACT_ENVIRONMENT', true);
});

afterEach(async () => {
  await unmountCallback();
  localStorage.clear();
  sessionStorage.clear();
  vi.unstubAllGlobals();
});

test('callback state가 없으면 code 교환과 JWT 저장을 하지 않는다', async () => {
  saveKakaoOAuthState('expected-state');

  await renderCallback('/auth/kakao/callback?code=qa-code');

  expectRejectedWithoutLogin();
  expect(sessionStorage.length).toBe(0);
});

test('저장된 expected state가 없으면 code 교환과 JWT 저장을 하지 않는다', async () => {
  await renderCallback('/auth/kakao/callback?code=qa-code&state=callback-state');

  expectRejectedWithoutLogin();
});

test('state가 다르면 code 교환과 JWT 저장을 하지 않는다', async () => {
  saveKakaoOAuthState('expected-state');

  await renderCallback('/auth/kakao/callback?code=qa-code&state=other-state');

  expectRejectedWithoutLogin();
  expect(sessionStorage.length).toBe(0);
});

test('이미 consume한 state는 다시 code 교환하거나 로그인하지 않는다', async () => {
  saveKakaoOAuthState('expected-state');
  vi.mocked(kakaoCallback).mockRejectedValue(new Error('QA code exchange failed'));
  const url = '/auth/kakao/callback?code=qa-code&state=expected-state';

  await renderCallback(url);
  expect(kakaoCallback).toHaveBeenCalledTimes(1);
  expect(sessionStorage.length).toBe(0);
  await unmountCallback();
  vi.mocked(kakaoCallback).mockClear();

  await renderCallback(url);

  expectRejectedWithoutLogin();
});

test('정상 state는 즉시 삭제하고 code 교환을 정확히 한 번 수행한다', async () => {
  saveKakaoOAuthState('expected-state');

  await renderCallback('/auth/kakao/callback?code=qa-code&state=expected-state');

  expect(sessionStorage.length).toBe(0);
  expect(kakaoCallback).toHaveBeenCalledExactlyOnceWith('qa-code');
  expect(saveAuth).toHaveBeenCalledOnce();
  expect(isAuthenticated()).toBe(true);
});

test('기존 계정 후보는 로그인 저장 없이 연결 화면으로 보낸다', async () => {
  saveKakaoOAuthState('expected-state');
  vi.mocked(kakaoCallback).mockResolvedValue({
    status: 'ACCOUNT_LINK_REQUIRED', login: null,
    linkAttemptToken: 'qa-link-token-not-real', maskedEmail: 'qa***@example.test',
  });

  await renderCallback('/auth/kakao/callback?code=qa-code&state=expected-state');

  expect(kakaoCallback).toHaveBeenCalledOnce();
  expect(container?.textContent).toContain('연결 화면');
  expect(saveAuth).not.toHaveBeenCalled();
  expect(isAuthenticated()).toBe(false);
  expect(getSavedUser()).toBeNull();
});
