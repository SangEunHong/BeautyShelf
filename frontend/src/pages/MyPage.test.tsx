/** @vitest-environment jsdom */

import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { checkNickname } from '../api/authApi';
import { ApiRequestError } from '../api/client';
import { getUserProfile, updateNotificationSettings, updatePassword, updateUserProfile, verifyCurrentPassword, type UserProfile } from '../api/userApi';
import { MyPage } from './MyPage';

vi.mock('../api/authApi', () => ({ checkNickname: vi.fn() }));
vi.mock('../api/userApi', () => ({
  getUserProfile: vi.fn(), updateUserProfile: vi.fn(), verifyCurrentPassword: vi.fn(),
  updatePassword: vi.fn(), updateNotificationSettings: vi.fn(), withdrawAccount: vi.fn(),
}));

const profile: UserProfile = {
  userId: 1, email: 'qa@example.test', nickname: '홍', name: null, loginType: 'LOCAL',
  kakaoLinked: false, chatbotLinked: false,
  notificationSetting: {
    alertTime: '07:00', expiredAlertEnabled: true,
  },
};

let root: Root | null;
let container: HTMLDivElement;

beforeEach(() => {
  vi.stubGlobal('IS_REACT_ACT_ENVIRONMENT', true);
  vi.resetAllMocks();
  vi.mocked(getUserProfile).mockResolvedValue(profile);
  vi.mocked(updateUserProfile).mockImplementation(async ({ nickname }) => ({ ...profile, nickname }));
  vi.mocked(checkNickname).mockResolvedValue({ available: true });
  vi.mocked(verifyCurrentPassword).mockResolvedValue({ verified: true });
  vi.mocked(updateNotificationSettings).mockImplementation(async (setting) => setting);
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
});

afterEach(async () => {
  await act(async () => root?.unmount());
  root = null;
  container.remove();
  vi.unstubAllGlobals();
});

async function render() {
  await act(async () => root?.render(<MemoryRouter><MyPage /></MemoryRouter>));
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

function button(text: string) {
  const element = [...container.querySelectorAll('button')].find((item) => item.textContent === text);
  expect(element).toBeDefined();
  return element!;
}

async function click(text: string) {
  await act(async () => button(text).click());
}

test('한 글자 새 닉네임은 native tooltip 없이 inline 오류로 차단하고, 길이가 유효해지면 해제한다', async () => {
  await render();
  const nicknameInput = input('#profile-nickname');
  expect(nicknameInput.hasAttribute('minlength')).toBe(false);
  expect(nicknameInput.hasAttribute('required')).toBe(false);
  await fill('#profile-nickname', '김');
  await click('닉네임 저장');
  expect(container.querySelector('#profile-nickname-feedback')?.textContent).toBe('닉네임은 2글자 이상부터 설정가능합니다.');
  expect(nicknameInput.getAttribute('aria-invalid')).toBe('true');
  expect(updateUserProfile).not.toHaveBeenCalled();
  await fill('#profile-nickname', '김별');
  expect(container.textContent).not.toContain('닉네임은 2글자 이상부터 설정가능합니다.');
});

test('현재 한 글자 닉네임은 중복확인 없이 유지·저장 가능하다', async () => {
  await render();
  expect(button('중복 확인').hasAttribute('disabled')).toBe(true);
  await click('닉네임 저장');
  expect(checkNickname).not.toHaveBeenCalled();
  expect(updateUserProfile).toHaveBeenCalledWith({ nickname: '홍' });
});

test('새 닉네임은 중복확인 전 저장 불가, 사용 가능 확인 후 저장하며 값 변경 시 확인이 무효화된다', async () => {
  await render();
  await fill('#profile-nickname', '새별');
  await click('닉네임 저장');
  expect(updateUserProfile).not.toHaveBeenCalled();
  expect(container.textContent).toContain('닉네임 중복 확인을 완료해주세요.');
  await click('중복 확인');
  expect(checkNickname).toHaveBeenCalledWith('새별');
  expect(container.textContent).toContain('사용 가능한 닉네임입니다.');
  await fill('#profile-nickname', '새별이');
  expect(container.textContent).not.toContain('사용 가능한 닉네임입니다.');
  await click('닉네임 저장');
  expect(updateUserProfile).not.toHaveBeenCalled();
  await click('중복 확인');
  await click('닉네임 저장');
  expect(updateUserProfile).toHaveBeenCalledWith({ nickname: '새별이' });
  expect(button('중복 확인').hasAttribute('disabled')).toBe(true);
});

test('중복 닉네임과 중복확인 API 오류를 inline으로 구분한다', async () => {
  await render();
  await fill('#profile-nickname', '중복별');
  vi.mocked(checkNickname).mockResolvedValueOnce({ available: false });
  await click('중복 확인');
  expect(container.textContent).toContain('이미 사용 중인 닉네임입니다.');
  expect(updateUserProfile).not.toHaveBeenCalled();
  vi.mocked(checkNickname).mockRejectedValueOnce(new Error('network'));
  await click('중복 확인');
  expect(container.textContent).toContain('중복 확인에 실패했습니다. 다시 시도해주세요.');
});

test('중복 확인 이후 저장 시 DB 경합으로 발생한 409도 inline 중복 오류로 표시한다', async () => {
  await render();
  await fill('#profile-nickname', '경합별');
  await click('중복 확인');
  vi.mocked(updateUserProfile).mockRejectedValueOnce(
    new ApiRequestError('DUPLICATE_NICKNAME', 'duplicate', 409),
  );
  await click('닉네임 저장');
  expect(container.textContent).toContain('이미 사용 중인 닉네임입니다.');
  expect(container.textContent).not.toContain('사용 가능한 닉네임입니다.');
});

test('현재 비밀번호 확인 성공은 한 번만 표시하고 새 비밀번호·확인값 상태에 따라 변경 요청을 차단한다', async () => {
  await render();
  await fill('input[autocomplete="current-password"]', 'current123!');
  await click('현재 비밀번호 확인');
  expect(container.textContent?.match(/현재 비밀번호가 확인되었습니다\./g)).toHaveLength(1);
  const newPassword = 'input[autocomplete="new-password"]';
  const newInput = input(newPassword);
  expect(newInput.closest('label')?.querySelector('.account-password-helper')?.className).toBe('account-password-helper');
  expect(button('비밀번호 변경').hasAttribute('disabled')).toBe(true);

  await fill(newPassword, 'short!', 0);
  expect(newInput.closest('label')?.querySelector('.account-password-helper.is-error')?.textContent)
    .toBe('비밀번호는 8자 이상, 특수문자를 포함해야 합니다.');
  expect(updatePassword).not.toHaveBeenCalled();

  await fill(newPassword, 'valid123!', 0);
  expect(newInput.closest('label')?.querySelector('.account-password-helper.is-success')?.textContent)
    .toBe('사용가능한 비밀번호입니다.');
  expect(container.textContent).not.toContain('비밀번호가 일치하지 않습니다.');
  await fill(newPassword, 'other123!', 1);
  expect(container.textContent).toContain('비밀번호가 일치하지 않습니다.');
  expect(button('비밀번호 변경').hasAttribute('disabled')).toBe(true);
  await fill(newPassword, 'valid123!', 1);
  expect(container.textContent).not.toContain('비밀번호가 일치하지 않습니다.');
  expect(button('비밀번호 변경').hasAttribute('disabled')).toBe(false);
  await fill(newPassword, 'changed123!', 0);
  expect(container.textContent).toContain('비밀번호가 일치하지 않습니다.');
  expect(button('비밀번호 변경').hasAttribute('disabled')).toBe(true);
  await fill(newPassword, 'bad', 0);
  expect(newInput.closest('label')?.querySelector('.account-password-helper.is-error')).not.toBeNull();
  expect(updatePassword).not.toHaveBeenCalled();
});

test('필수 기한 알림은 토글이 없고 경과 후 알림 및 HH:mm 시간만 저장한다', async () => {
  await render();
  expect(container.textContent).toContain('기한 알림');
  expect(container.textContent).toContain('D-90, D-60, D-30, D-7, D-Day에 자동으로 알려드려요.');
  expect(container.textContent).toContain('기한 경과 후 관리 알림');
  expect(container.textContent).not.toContain('카카오톡 챗봇 알림 받기');
  expect(container.querySelector('input[type="time"]')).toBeNull();
  const toggle = container.querySelector<HTMLInputElement>('.account-toggle input[type="checkbox"]');
  expect(toggle?.checked).toBe(true);
  await act(async () => toggle?.click());
  await click('알림 설정 저장');
  expect(updateNotificationSettings).toHaveBeenCalledWith({ alertTime: '07:00', expiredAlertEnabled: false });
});
