/** @vitest-environment jsdom */

import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import {
  completeKakaoAccountLink,
  sendKakaoAccountLinkCode,
  verifyKakaoAccountLinkCode,
  type LoginResponse,
} from '../api/authApi';
import { getSavedUser, isAuthenticated, saveAuth } from '../auth/authStore';
import { KakaoAccountLinkPage } from './KakaoAccountLinkPage';

vi.mock('../api/authApi', () => ({
  completeKakaoAccountLink: vi.fn(),
  sendKakaoAccountLinkCode: vi.fn(),
  verifyKakaoAccountLinkCode: vi.fn(),
}));
vi.mock('../auth/authStore', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../auth/authStore')>();
  return { ...actual, saveAuth: vi.fn(actual.saveAuth) };
});

const linkAttemptToken = 'test-only-link-attempt';
const loginResponse: LoginResponse = {
  accessToken: 'test-only-jwt', tokenType: 'Bearer',
  user: {
    id: 10, email: 'local@example.test', nickname: 'Local', loginType: 'LOCAL',
    role: 'USER', status: 'ACTIVE', termsAgreed: true, privacyAgreed: true,
    marketingAgreed: false, termsRequired: false, createdAt: '2026-09-23T00:00:00',
  },
};
let root: Root | null = null;
let container: HTMLDivElement | null = null;

async function renderPage(withAttempt = true) {
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
  await act(async () => {
    root?.render(
      <MemoryRouter initialEntries={[{
        pathname: '/auth/kakao/account-link',
        state: withAttempt ? { linkAttemptToken, maskedEmail: 'lo***@example.test' } : null,
      }]}>
        <Routes>
          <Route path="/auth/kakao/account-link" element={<KakaoAccountLinkPage />} />
          <Route path="/login" element={<p>로그인 화면</p>} />
          <Route path="/dashboard" element={<p>대시보드 화면</p>} />
        </Routes>
      </MemoryRouter>,
    );
  });
}

async function clickButton(label: string) {
  const button = [...(container?.querySelectorAll('button') ?? [])].find((item) => item.textContent?.includes(label));
  expect(button).toBeDefined();
  await act(async () => button?.dispatchEvent(new MouseEvent('click', { bubbles: true })));
}

async function enterCode(code: string) {
  const input = container?.querySelector<HTMLInputElement>('#account-link-code');
  expect(input).not.toBeNull();
  await act(async () => {
    const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set;
    setter?.call(input, code);
    input?.dispatchEvent(new Event('input', { bubbles: true }));
  });
}

beforeEach(() => {
  localStorage.clear();
  vi.mocked(sendKakaoAccountLinkCode).mockReset().mockResolvedValue({ verified: false, message: 'sent' });
  vi.mocked(verifyKakaoAccountLinkCode).mockReset().mockResolvedValue({ verified: true, message: 'verified' });
  vi.mocked(completeKakaoAccountLink).mockReset().mockResolvedValue(loginResponse);
  vi.mocked(saveAuth).mockClear();
  vi.stubGlobal('IS_REACT_ACT_ENVIRONMENT', true);
});

afterEach(async () => {
  if (root) await act(async () => root?.unmount());
  container?.remove();
  root = null;
  container = null;
  localStorage.clear();
  vi.unstubAllGlobals();
});

test('연결 시도 없이는 인증번호 발송이나 로그인이 불가능하다', async () => {
  await renderPage(false);
  expect(container?.textContent).toContain('계정 연결 요청을 확인할 수 없습니다');
  expect(sendKakaoAccountLinkCode).not.toHaveBeenCalled();
  expect(saveAuth).not.toHaveBeenCalled();
  expect(isAuthenticated()).toBe(false);
});

test('인증번호 확인 후에도 명시적 연결 동의 전에는 JWT가 저장되지 않는다', async () => {
  await renderPage();
  await clickButton('기존 계정 연결');
  expect(sendKakaoAccountLinkCode).toHaveBeenCalledExactlyOnceWith(linkAttemptToken);

  await enterCode('123456');
  await clickButton('인증번호 확인');

  expect(verifyKakaoAccountLinkCode).toHaveBeenCalledExactlyOnceWith(linkAttemptToken, '123456');
  expect(container?.textContent).toContain('카카오 계정 연결');
  expect(completeKakaoAccountLink).not.toHaveBeenCalled();
  expect(saveAuth).not.toHaveBeenCalled();
  expect(isAuthenticated()).toBe(false);
  await clickButton('취소');
  expect(container?.textContent).toContain('로그인 화면');
  expect(getSavedUser()).toBeNull();
});

test('최종 연결 동의 후에만 JWT를 저장하고 대시보드로 이동한다', async () => {
  await renderPage();
  await clickButton('기존 계정 연결');
  await enterCode('123456');
  await clickButton('인증번호 확인');
  await clickButton('카카오 계정 연결');

  expect(completeKakaoAccountLink).toHaveBeenCalledExactlyOnceWith(linkAttemptToken);
  expect(saveAuth).toHaveBeenCalledOnce();
  expect(isAuthenticated()).toBe(true);
  expect(container?.textContent).toContain('대시보드 화면');
});
