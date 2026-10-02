/** @vitest-environment jsdom */

import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { signup, sendSignupEmailVerification, verifySignupEmailVerification } from '../api/authApi';
import { sendPasswordResetCode, verifyPasswordResetCode } from '../api/authRecoveryApi';
import { SignupPage } from './SignupPage';
import { FindPasswordPage } from './FindPasswordPage';

vi.mock('../api/authApi', () => ({
  signup: vi.fn(), getKakaoLoginUrl: vi.fn(),
  sendSignupEmailVerification: vi.fn(), verifySignupEmailVerification: vi.fn(),
}));
vi.mock('../api/authRecoveryApi', () => ({
  sendPasswordResetCode: vi.fn(), verifyPasswordResetCode: vi.fn(), confirmPasswordReset: vi.fn(),
}));

let root: Root | null;
let container: HTMLDivElement;

beforeEach(() => {
  vi.stubGlobal('IS_REACT_ACT_ENVIRONMENT', true);
  vi.useFakeTimers();
  vi.setSystemTime(new Date('2026-10-01T00:00:00Z'));
  vi.resetAllMocks();
  vi.mocked(sendPasswordResetCode).mockResolvedValue({ verified: false, message: 'sent' });
  vi.mocked(verifyPasswordResetCode).mockResolvedValue({ verified: true, resetToken: 'test-only' });
  vi.mocked(sendSignupEmailVerification).mockResolvedValue({ verified: false, message: 'sent' });
  vi.mocked(verifySignupEmailVerification).mockResolvedValue({ verified: true, message: 'verified' });
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
});

afterEach(async () => {
  await act(async () => root?.unmount());
  root = null;
  container.remove();
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

async function render(page: 'signup' | 'recovery') {
  await act(async () => {
    root?.render(<MemoryRouter>{page === 'signup' ? <SignupPage /> : <FindPasswordPage />}</MemoryRouter>);
  });
}

function input(selector: string) {
  const element = container.querySelector<HTMLInputElement>(selector);
  expect(element).not.toBeNull();
  return element!;
}

async function fill(selector: string, value: string, index = 0) {
  await act(async () => {
    const element = container.querySelectorAll<HTMLInputElement>(selector)[index];
    expect(element).toBeDefined();
    Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')!.set!.call(element, value);
    element.dispatchEvent(new Event('input', { bubbles: true }));
  });
}

async function click(text: string) {
  const button = [...container.querySelectorAll('button')].find((element) => element.textContent === text);
  expect(button).toBeDefined();
  await act(async () => button!.click());
}

const password = 'input[autocomplete="new-password"]';
function passwordError() {
  return input(password).closest('label')?.querySelector('.auth-field-error')?.textContent;
}

test.each(['short!', 'abcdefgh'])('첫 blur 전 오류 없음, confirm 이동 시 오류 표시: %s', async (value) => {
  await render('signup');
  await act(async () => input(password).focus());
  await fill(password, value);
  expect(passwordError()).toBeUndefined();
  await act(async () => container.querySelectorAll<HTMLInputElement>(password)[1].focus());
  expect(passwordError()).toBe('비밀번호는 8자 이상, 특수문자를 포함해야 합니다.');
  await fill(password, 'stillbad');
  expect(passwordError()).toBeDefined();
  await fill(password, 'valid123!');
  expect(passwordError()).toBeUndefined();
  await fill(password, 'bad');
  expect(passwordError()).toBeDefined();
});

test('정상 비밀번호 blur는 오류를 표시하지 않는다', async () => {
  await render('signup');
  await act(async () => input(password).focus());
  await fill(password, 'valid123!');
  await act(async () => container.querySelectorAll<HTMLInputElement>(password)[1].focus());
  expect(passwordError()).toBeUndefined();
});

test('submit 시 비밀번호와 기존 필수 필드를 검증한다', async () => {
  await render('signup');
  await fill(password, 'bad');
  await click('회원가입');
  expect(passwordError()).toBeDefined();
  expect(container.textContent).toContain('닉네임을 입력해주세요.');
  expect(container.textContent).toContain('필수 약관에 동의해주세요.');
  expect(signup).not.toHaveBeenCalled();
});

test('기존 이메일 인증/비밀번호 확인/약관 검증 후 정상 submit 가능', async () => {
  await render('signup');
  await fill('input[autocomplete="nickname"]', '테스트');
  await fill('input[type="email"]', 'qa@example.test');
  await click('인증번호 받기');
  await fill('input[aria-label="이메일 인증번호"]', '123456');
  await click('인증 확인');
  await fill(password, 'valid123!');
  await fill(password, 'different123!', 1);
  await act(async () => input('input[type="checkbox"]').click());
  await click('회원가입');
  expect(container.textContent).toContain('비밀번호가 일치하지 않습니다.');
  expect(signup).not.toHaveBeenCalled();
  await fill(password, 'valid123!', 1);
  await click('회원가입');
  expect(signup).toHaveBeenCalledOnce();
});

async function sendCode() {
  await render('recovery');
  await fill('input[type="email"]', 'qa@example.test');
  await click('인증번호 받기');
}

test('발송 성공부터 05:00, 매초 감소하며 60초 재전송과 별개로 표시', async () => {
  await sendCode();
  expect(container.textContent).toContain('인증번호 유효시간 05:00');
  expect(container.textContent).toContain('60초 후 재전송');
  await act(async () => vi.advanceTimersByTime(1000));
  expect(container.textContent).toContain('인증번호 유효시간 04:59');
  expect(container.textContent).toContain('59초 후 재전송');
  // Simulate a throttled/background tab: expiry uses wall-clock time, not tick count.
  vi.setSystemTime(new Date(Date.now() + 60_000));
  await act(async () => vi.advanceTimersByTime(1000));
  expect(container.textContent).toContain('인증번호 유효시간 03:58');
  expect(sendPasswordResetCode).toHaveBeenCalledOnce();
});

test('재전송 실패는 유효시간을 연장하지 않고 성공할 때만 05:00 재시작', async () => {
  await sendCode();
  for (let i = 0; i < 60; i++) await act(async () => vi.advanceTimersByTime(1000));
  expect(container.textContent).toContain('인증번호 유효시간 04:00');
  vi.mocked(sendPasswordResetCode).mockRejectedValueOnce(new Error('test failure'));
  await click('인증번호 재전송');
  expect(container.textContent).toContain('인증번호 유효시간 04:00');
  await click('인증번호 재전송');
  expect(container.textContent).toContain('인증번호 유효시간 05:00');
  expect(container.textContent).toContain('60초 후 재전송');
});

test('00:00 만료 안내 후에도 최종 검증은 서버에 맡긴다', async () => {
  await sendCode();
  for (let i = 0; i < 300; i++) await act(async () => vi.advanceTimersByTime(1000));
  expect(container.textContent).toContain('인증번호 유효시간 00:00');
  expect(container.textContent).toContain('인증번호 유효시간이 만료되었습니다. 인증번호를 재전송해주세요.');
  expect(vi.getTimerCount()).toBe(0);
  await fill('input[autocomplete="one-time-code"]', '123456');
  await click('인증 확인');
  expect(verifyPasswordResetCode).toHaveBeenCalledOnce();
  expect(container.textContent).not.toContain('인증번호 유효시간');
});

test('발송 실패 시 타이머를 시작하지 않는다', async () => {
  vi.mocked(sendPasswordResetCode).mockRejectedValueOnce(new Error('test failure'));
  await sendCode();
  expect(container.textContent).not.toContain('인증번호 유효시간');
  expect(vi.getTimerCount()).toBe(0);
});

test.each(['email', 'verify', 'unmount'])('타이머 정리: %s', async (action) => {
  await sendCode();
  expect(vi.getTimerCount()).toBe(2);
  if (action === 'email') await fill('input[type="email"]', 'other@example.test');
  if (action === 'verify') {
    await fill('input[autocomplete="one-time-code"]', '123456');
    await click('인증 확인');
    // Existing resend cooldown remains independent; only the expiry timer stops.
    expect(vi.getTimerCount()).toBe(1);
  }
  if (action === 'unmount' || action === 'verify') {
    await act(async () => root?.unmount());
    root = null;
  }
  expect(vi.getTimerCount()).toBe(0);
});
