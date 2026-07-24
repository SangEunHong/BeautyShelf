import type { EffectiveDeadlineBasis, UsageStatus } from '../api/productApi';

export type DeadlineSource = {
  usageStatus?: UsageStatus | null;
  expirationDate?: string | null;
  openedExpirationDate?: string | null;
  recommendedUseByDate?: string | null;
  effectiveDeadlineBasis?: EffectiveDeadlineBasis | null;
};

export type DeadlineBasis = {
  targetDate: string;
  label: string;
};

export type DdayTone = 'neutral' | 'safe' | 'attention' | 'warning' | 'urgent' | 'danger' | 'expired';

function toEpochDay(date: string) {
  const [year, month, day] = date.split('-').map(Number);
  return Math.floor(Date.UTC(year, month - 1, day) / 86_400_000);
}

export function formatDDay(targetDate: string | null | undefined) {
  if (!targetDate) return '-';
  const now = new Date();
  const today = Math.floor(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) / 86_400_000);
  return formatDdayValue(toEpochDay(targetDate) - today);
}

export function formatDdayValue(dDay: number | null | undefined) {
  if (dDay === null || dDay === undefined) return '-';
  if (dDay === 0) return 'D-Day';
  return dDay > 0 ? `D-${dDay}` : `D+${Math.abs(dDay)}`;
}

export function getDdayTone(dDay: number | null | undefined): DdayTone {
  if (dDay === null || dDay === undefined) return 'neutral';
  if (dDay < 0) return 'expired';
  if (dDay <= 1) return 'danger';
  if (dDay <= 7) return 'urgent';
  if (dDay <= 30) return 'warning';
  if (dDay <= 60) return 'attention';
  return 'safe';
}

export function formatDeadlineDate(date: string | null | undefined) {
  return date ? date.split('-').join('.') : '-';
}

export function resolveDeadlineBasis(source: DeadlineSource): DeadlineBasis | null {
  const { usageStatus, recommendedUseByDate, effectiveDeadlineBasis, expirationDate, openedExpirationDate } = source;
  if (usageStatus === 'FINISHED' || usageStatus === 'DISCARDED') return null;

  if (recommendedUseByDate && effectiveDeadlineBasis) {
    return {
      targetDate: recommendedUseByDate,
      label: effectiveDeadlineBasis === 'OPENED_EXPIRATION_DATE'
        ? '개봉 후 사용기한'
        : '유통기한',
    };
  }
  if (!expirationDate) return null;
  if (usageStatus === 'IN_USE' && openedExpirationDate && openedExpirationDate < expirationDate) {
    return { targetDate: openedExpirationDate, label: '개봉 후 사용기한' };
  }
  return { targetDate: expirationDate, label: '유통기한' };
}
