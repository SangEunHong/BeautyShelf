/** @vitest-environment jsdom */

import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { getKakaoChatbotChannelUrl } from '../api/chatbotApi';
import { getUserProfile, type UserProfile } from '../api/userApi';
import { ChatbotPage } from './ChatbotPage';

vi.mock('../api/chatbotApi', () => ({
  getKakaoChatbotChannelUrl: vi.fn(), issueKakaoChatbotConnectionCode: vi.fn(), disconnectKakaoChatbot: vi.fn(),
}));
vi.mock('../api/userApi', () => ({ getUserProfile: vi.fn() }));

const profile: UserProfile = {
  userId: 1, email: 'qa@example.test', nickname: '테스트', name: null, loginType: 'LOCAL',
  kakaoLinked: false, chatbotLinked: true,
  notificationSetting: {
    alertTime: '07:00', expiredAlertEnabled: true,
  },
};

const expectedCommands: Record<string, string[]> = {
  '오늘의 추천': ['오늘 뭐부터 써야 해?'],
  '기한 관리': ['임박 제품 알려줘', '만료 제품 보여줘'],
  '제품 조회': ['내 제품 목록', '사용중인 제품 보여줘'],
  '제품 등록': ['제품 등록', '간편 등록 방법'],
  '계정 연결': ['연결', '연결 상태', '연결 해제'],
  도움말: ['도움말'],
};

const expectedDescriptions: Record<string, string> = {
  '오늘의 추천': '보유 제품 중 권장 사용기한이 가까운 제품을 먼저 확인합니다.',
  '기한 관리': '기한이 30일 이내로 남았거나 이미 지난 보유분을 확인합니다.',
  '제품 조회': '등록한 보유 제품과 현재 사용 중인 제품을 확인합니다.',
  '제품 등록': '제품 등록 안내를 보거나, 내 제품 정보로 간편 등록하는 형식을 확인합니다.',
  '계정 연결': '연결 코드 입력 방법과 현재 연결 상태를 확인하거나 챗봇 연결을 해제합니다.',
  도움말: '연결된 계정에서 챗봇에 물어볼 수 있는 주요 명령을 확인합니다.',
};

let root: Root | null;
let container: HTMLDivElement;
let originalClipboard: PropertyDescriptor | undefined;
const writeText = vi.fn();

beforeEach(() => {
  vi.stubGlobal('IS_REACT_ACT_ENVIRONMENT', true);
  vi.resetAllMocks();
  vi.mocked(getUserProfile).mockResolvedValue(profile);
  vi.mocked(getKakaoChatbotChannelUrl).mockResolvedValue({ channelUrl: 'https://pf.kakao.com/test' });
  writeText.mockResolvedValue(undefined);
  originalClipboard = Object.getOwnPropertyDescriptor(navigator, 'clipboard');
  Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText } });
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
});

afterEach(async () => {
  await act(async () => root?.unmount());
  root = null;
  container.remove();
  if (originalClipboard) Object.defineProperty(navigator, 'clipboard', originalClipboard);
  else Reflect.deleteProperty(navigator, 'clipboard');
  vi.unstubAllGlobals();
});

async function render() {
  await act(async () => root?.render(<ChatbotPage />));
}

async function clickCategory(label: string) {
  const button = [...container.querySelectorAll<HTMLButtonElement>('.bot-view-command-tabs button')]
    .find((element) => element.textContent === label);
  expect(button).toBeDefined();
  await act(async () => button!.click());
  return button!;
}

test('실제 지원하는 여섯 카테고리를 표시하고 오늘의 추천을 기본 선택한다', async () => {
  await render();
  const buttons = container.querySelectorAll<HTMLButtonElement>('.bot-view-command-tabs button');
  expect([...buttons].map((button) => button.textContent)).toEqual(Object.keys(expectedCommands));
  expect(buttons[0].getAttribute('aria-pressed')).toBe('true');
  expect(container.querySelector('.bot-view-command-panel h3')?.textContent).toBe('오늘의 추천');
  expect(container.querySelectorAll('.bot-view-command-list button')).toHaveLength(1);
});

test('연결 전에도 기존 연결 방법과 명령어 안내를 함께 볼 수 있다', async () => {
  vi.mocked(getUserProfile).mockResolvedValue({ ...profile, chatbotLinked: false });
  await render();
  expect(container.querySelector('.bot-view-guide-card')?.textContent).toContain('연결 코드 발급');
  expect(container.querySelectorAll('.bot-view-command-tabs button')).toHaveLength(6);
  expect(container.querySelector('.bot-view-command-panel h3')?.textContent).toBe('오늘의 추천');
});

test('카테고리 변경 시 설명과 각 지원 명령 카드가 독립적으로 표시된다', async () => {
  await render();
  for (const [category, commands] of Object.entries(expectedCommands)) {
    const button = await clickCategory(category);
    expect(button.getAttribute('aria-pressed')).toBe('true');
    expect(container.querySelector('.bot-view-command-panel h3')?.textContent).toBe(category);
    expect(container.querySelector('.bot-view-command-panel > div:first-child p')?.textContent)
      .toBe(expectedDescriptions[category]);
    const cards = [...container.querySelectorAll<HTMLButtonElement>('.bot-view-command-list button')];
    expect(cards.map((card) => card.querySelector('strong')?.textContent)).toEqual(commands);
    expect(cards.every((card) => card.getAttribute('aria-label') === `${card.querySelector('strong')?.textContent} 복사`)).toBe(true);
  }
});

test('각 카드가 화면의 정확한 명령 문자열만 독립적으로 복사한다', async () => {
  await render();
  for (const [category, commands] of Object.entries(expectedCommands)) {
    await clickCategory(category);
    const cards = [...container.querySelectorAll<HTMLButtonElement>('.bot-view-command-list button')];
    for (let index = 0; index < commands.length; index++) {
      await act(async () => cards[index].click());
      expect(writeText).toHaveBeenLastCalledWith(commands[index]);
      expect(container.textContent).toContain('명령어를 복사했습니다.');
    }
  }
  expect(writeText).toHaveBeenCalledTimes(Object.values(expectedCommands).flat().length);
  expect(container.querySelector('.bot-view-command-list')?.textContent).not.toContain('간편등록 브랜드 /');
});
