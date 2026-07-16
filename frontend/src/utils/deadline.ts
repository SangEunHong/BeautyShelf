import type { UsageStatus } from '../api/productApi';

export type DeadlineSource = {
  usageStatus?: UsageStatus | null;
  expirationDate?: string | null;
  openedExpirationDate?: string | null;
};

export type DeadlineBasis = {
  targetDate: string;
  label: '유통기한' | '개봉 후 사용기한' | '개봉 후 사용기한 · 유통기한';
};

function toEpochDay(date: string) {
  const [year, month, day] = date.split('-').map(Number);
  return Math.floor(Date.UTC(year, month - 1, day) / 86_400_000);
}

export function formatDDay(targetDate: string | null | undefined) {
  if (!targetDate) {
    return '-';
  }

  const now = new Date();
  const today = Math.floor(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) / 86_400_000);
  const remainingDays = toEpochDay(targetDate) - today;

  if (remainingDays === 0) {
    return 'D-Day';
  }
  return remainingDays > 0 ? `D-${remainingDays}` : `D+${Math.abs(remainingDays)}`;
}

export function formatDeadlineDate(date: string | null | undefined) {
  return date ? date.split('-').join('.') : '-';
}

export function resolveDeadlineBasis(source: DeadlineSource): DeadlineBasis | null {
  const { expirationDate, openedExpirationDate, usageStatus } = source;

  if (usageStatus === 'FINISHED' || usageStatus === 'DISCARDED' || !expirationDate) {
    return null;
  }

  if (usageStatus !== 'IN_USE' || !openedExpirationDate) {
    return { targetDate: expirationDate, label: '유통기한' };
  }

  if (openedExpirationDate === expirationDate) {
    return { targetDate: expirationDate, label: '개봉 후 사용기한 · 유통기한' };
  }

  return openedExpirationDate < expirationDate
    ? { targetDate: openedExpirationDate, label: '개봉 후 사용기한' }
    : { targetDate: expirationDate, label: '유통기한' };
}
