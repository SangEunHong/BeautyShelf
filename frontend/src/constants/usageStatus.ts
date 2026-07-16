import type { UsageStatus } from '../api/productApi';

export const usageStatusLabels: Record<UsageStatus, string> = {
  UNOPENED: '미개봉',
  IN_USE: '사용중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

export const usageStatusOptions = Object.entries(usageStatusLabels).map(([value, label]) => ({ label, value }));

export const initialUsageStatusOptions = [
  { label: usageStatusLabels.UNOPENED, value: 'UNOPENED' },
  { label: usageStatusLabels.IN_USE, value: 'IN_USE' },
];
