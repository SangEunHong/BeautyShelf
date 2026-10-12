/** @vitest-environment jsdom */

import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { checkNickname, signup, sendSignupEmailVerification, verifySignupEmailVerification } from '../api/authApi';
import { findId, sendEmailLookupCode, sendPasswordResetCode, verifyEmailLookupCode, verifyPasswordResetCode } from '../api/authRecoveryApi';
import { SignupPage } from './SignupPage';
import { FindPasswordPage } from './FindPasswordPage';
import { FindIdPage } from './FindIdPage';
import { TermsConsentPage } from './TermsConsentPage';
import App from '../App';

vi.mock('../api/authApi', () => ({
  signup: vi.fn(), getKakaoLoginUrl: vi.fn(),
  sendSignupEmailVerification: vi.fn(), verifySignupEmailVerification: vi.fn(), checkNickname: vi.fn(),
}));
vi.mock('../api/authRecoveryApi', () => ({
  sendPasswordResetCode: vi.fn(), verifyPasswordResetCode: vi.fn(), confirmPasswordReset: vi.fn(),
  findId: vi.fn(), sendEmailLookupCode: vi.fn(), verifyEmailLookupCode: vi.fn(),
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
  vi.mocked(checkNickname).mockResolvedValue({ available: true });
  vi.mocked(findId).mockResolvedValue({ maskedEmails: ['q***@example.test'], message: 'found' });
  vi.mocked(sendEmailLookupCode).mockResolvedValue({ verified: false, message: 'sent' });
  vi.mocked(verifyEmailLookupCode).mockResolvedValue({ email: 'qa@example.test' });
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

async function render(page: 'signup' | 'recovery' | 'lookup' | 'terms') {
  await act(async () => {
    root?.render(<MemoryRouter>{page === 'signup' ? <SignupPage /> : page === 'lookup' ? <FindIdPage /> : page === 'terms' ? <TermsConsentPage /> : <FindPasswordPage />}</MemoryRouter>);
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

test('이름·닉네임 중복확인과 기존 이메일 인증을 마친 뒤 성별 없이 정상 submit 가능', async () => {
  await render('signup');
  await fill('input[autocomplete="nickname"]', '테스트');
  await click('중복 확인');
  await fill('input[autocomplete="name"]', '테스트 사용자');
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
  expect(signup).toHaveBeenCalledWith(expect.objectContaining({
    name: '테스트 사용자', nickname: '테스트',
  }));
  expect(signup).toHaveBeenCalledWith(expect.not.objectContaining({ gender: expect.anything() }));
});

test('닉네임 수정 후 이전 중복확인 성공은 무효화된다', async () => {
  await render('signup');
  await fill('input[autocomplete="nickname"]', '첫 닉네임');
  await click('중복 확인');
  expect(container.textContent).toContain('사용 가능한 닉네임입니다.');
  await fill('input[autocomplete="nickname"]', '다른 닉네임');
  expect(container.textContent).not.toContain('사용 가능한 닉네임입니다.');
  await click('회원가입');
  expect(container.textContent).toContain('닉네임 중복 확인을 완료해주세요.');
  expect(signup).not.toHaveBeenCalled();
});

test('회원가입 약관 전체보기는 세 문서를 한 모달에 표시하고 동의 상태를 변경하지 않는다', async () => {
  await render('signup');
  expect(container.textContent).toContain('[필수] 개인정보 수집·이용 동의');
  expect(container.textContent).not.toContain('개인정보 처리방침 동의');
  expect(container.querySelector('a[href="/privacy"]')).toBeNull();
  expect(container.querySelectorAll('button[aria-label="약관 전체보기"]')).toHaveLength(1);
  const checkboxes = container.querySelectorAll<HTMLInputElement>('input[type="checkbox"]');
  await click('약관 전체보기');
  for (const content of ['제11조 책임의 범위', '개인정보 수집·이용 동의', '현재 마케팅 메시지 발송 기능은 운영하지 않습니다.']) {
    expect(container.querySelector('dialog[open]')?.textContent).toContain(content);
  }
  await click('확인');
  expect(container.querySelector('dialog')).toBeNull();
  expect([...checkboxes].every((checkbox) => !checkbox.checked)).toBe(true);
  await click('약관 전체보기');
  await act(async () => container.querySelector<HTMLButtonElement>('button[aria-label="문서 닫기"]')?.click());
  expect([...checkboxes].every((checkbox) => !checkbox.checked)).toBe(true);

  await act(async () => checkboxes[0].click());
  expect([...checkboxes].every((checkbox) => checkbox.checked)).toBe(true);
  await act(async () => checkboxes[3].click());
  expect(checkboxes[1].checked && checkboxes[2].checked && !checkboxes[3].checked).toBe(true);
  expect(checkboxes[0].checked).toBe(false);
});

test('선택 마케팅에 동의하지 않아도 회원가입 요청에 false가 전달된다', async () => {
  await render('signup');
  await fill('input[autocomplete="nickname"]', '테스트');
  await click('중복 확인');
  await fill('input[autocomplete="name"]', '테스트 사용자');
  await fill('input[type="email"]', 'qa@example.test');
  await click('인증번호 받기');
  await fill('input[aria-label="이메일 인증번호"]', '123456');
  await click('인증 확인');
  await fill(password, 'valid123!');
  await fill(password, 'valid123!', 1);
  const checkboxes = container.querySelectorAll<HTMLInputElement>('input[type="checkbox"]');
  await act(async () => checkboxes[1].click());
  await act(async () => checkboxes[2].click());
  await click('회원가입');
  expect(signup).toHaveBeenCalledWith(expect.objectContaining({
    termsAgreed: true, privacyAgreed: true, marketingAgreed: false,
  }));
});

test('카카오 신규 사용자 약관 화면도 동일한 수집·이용 동의 문서를 사용한다', async () => {
  await render('terms');
  expect(container.textContent).toContain('개인정보 수집·이용 동의');
  await act(async () => container.querySelector<HTMLButtonElement>('button[aria-label="개인정보 수집·이용 동의 보기"]')?.click());
  expect(container.querySelector('dialog[open]')?.textContent).toContain('카카오 사용자 식별자');
});

test.each(['/terms', '/privacy'])('%s는 로그인 없이 공개 문서로 렌더링된다', async (path) => {
  vi.stubGlobal('scrollTo', vi.fn());
  window.history.pushState({}, '', path);
  await act(async () => root?.render(<App />));
  expect(container.querySelector('h1')?.textContent).toContain(path === '/terms' ? '이용약관' : '개인정보 처리방침');
  expect(container.textContent).toContain(path === '/terms' ? '제12조 약관 변경' : '정보주체의 권리');
  window.history.pushState({}, '', '/');
});

test('이메일 찾기는 이름·닉네임 확인 후 인증 성공 전까지 마스킹 주소만 표시한다', async () => {
  await render('lookup');
  await fill('input[autocomplete="name"]', '테스트 사용자');
  await fill('input[autocomplete="nickname"]', '테스트');
  await click('이메일 찾기');
  expect(findId).toHaveBeenCalledWith({ name: '테스트 사용자', nickname: '테스트' });
  expect(container.textContent).toContain('q***@example.test');
  expect(container.textContent).not.toContain('qa@example.test');
  await click('인증번호 받기');
  expect(sendEmailLookupCode).toHaveBeenCalledWith({ name: '테스트 사용자', nickname: '테스트' });
  expect(container.textContent).toContain('인증번호 유효시간 05:00');
  await fill('input[autocomplete="one-time-code"]', '123456');
  await click('인증 확인');
  expect(verifyEmailLookupCode).toHaveBeenCalledWith({ name: '테스트 사용자', nickname: '테스트', code: '123456' });
  expect(container.textContent).toContain('qa@example.test');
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
