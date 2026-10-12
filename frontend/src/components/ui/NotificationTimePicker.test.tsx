/** @vitest-environment jsdom */

import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { NotificationTimePicker } from './NotificationTimePicker';
import { formatNotificationTime } from './notificationTimeFormat';

let root: Root | null;
let container: HTMLDivElement;

beforeEach(() => {
  vi.stubGlobal('IS_REACT_ACT_ENVIRONMENT', true);
  vi.stubGlobal('matchMedia', vi.fn(() => ({ matches: false, addListener: vi.fn(), removeListener: vi.fn() })));
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
});

afterEach(async () => {
  await act(async () => root?.unmount());
  container.remove();
  vi.unstubAllGlobals();
});

async function click(element: Element | null) {
  expect(element).not.toBeNull();
  await act(async () => (element as HTMLButtonElement).click());
}

test('HH:mm 값을 오전/오후로 정확히 표시한다', () => {
  expect(formatNotificationTime('00:00')).toBe('오전 12:00');
  expect(formatNotificationTime('07:00')).toBe('오전 7:00');
  expect(formatNotificationTime('11:59')).toBe('오전 11:59');
  expect(formatNotificationTime('12:00')).toBe('오후 12:00');
  expect(formatNotificationTime('13:05')).toBe('오후 1:05');
  expect(formatNotificationTime('23:59')).toBe('오후 11:59');
});

test('취소는 저장값을 유지하고 적용은 1분 단위 HH:mm 값을 전달한다', async () => {
  const onChange = vi.fn();
  await act(async () => root?.render(<NotificationTimePicker value="00:00" onChange={onChange} />));
  const trigger = () => container.querySelector('.account-time-picker__trigger');
  await click(trigger());
  expect(trigger()?.getAttribute('aria-expanded')).toBe('true');
  await click([...container.querySelectorAll('button')].find((item) => item.textContent === '오후') ?? null);
  await click([...container.querySelectorAll('button')].find((item) => item.textContent === '취소') ?? null);
  expect(onChange).not.toHaveBeenCalled();
  expect(trigger()?.textContent).toContain('오전 12:00');

  await click(trigger());
  await click([...container.querySelectorAll('button')].find((item) => item.textContent === '오후') ?? null);
  await click([...container.querySelectorAll('.custom-select__button')][0]);
  await click([...document.querySelectorAll('.custom-select__option')].find((item) => item.textContent === '11시') ?? null);
  await click([...container.querySelectorAll('.custom-select__button')][1]);
  await click([...document.querySelectorAll('.custom-select__option')].find((item) => item.textContent === '59분') ?? null);
  await click([...container.querySelectorAll('button')].find((item) => item.textContent === '적용') ?? null);
  expect(onChange).toHaveBeenCalledWith('23:59');
});

test('Escape로 닫으면 값이 변경되지 않고 트리거로 초점이 돌아간다', async () => {
  const onChange = vi.fn();
  await act(async () => root?.render(<NotificationTimePicker value="12:00" onChange={onChange} />));
  await click(container.querySelector('.account-time-picker__trigger'));
  await act(async () => document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })));
  expect(container.querySelector('.account-time-picker__trigger')?.getAttribute('aria-expanded')).toBe('false');
  expect(document.activeElement).toBe(container.querySelector('.account-time-picker__trigger'));
  expect(onChange).not.toHaveBeenCalled();
});
