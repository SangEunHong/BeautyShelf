import { getApi, patchApi } from './client';
import type { EffectiveDeadlineBasis, UsageDeadlinePolicy } from './productApi';

export type NotificationType = 'D_90' | 'D_60' | 'D_30' | 'D_7' | 'D_DAY' | 'EXPIRED' | 'OPEN_AFTER_EXPIRY_DECISION';
export type UsageDeadlineDecision = 'CONTINUE_UNTIL_EXPIRATION' | 'KEEP_RECOMMENDED_DATE';

export type NotificationItem = {
  id: number;
  productId: number;
  productUnitId: number;
  notificationType: NotificationType;
  title: string;
  message: string;
  read: boolean;
  brand: string | null;
  productName: string;
  shadeName: string | null;
  imageUrl: string | null;
  usageStatus: import('./productApi').UsageStatus;
  targetDate: string;
  expirationDate: string;
  openedExpirationDate: string | null;
  recommendedUseByDate: string;
  effectiveDeadlineBasis: EffectiveDeadlineBasis;
  usageDeadlinePolicy: UsageDeadlinePolicy;
  usageDeadlineDecision: UsageDeadlineDecision | null;
  dDay: number;
  readAt: string | null;
  createdAt: string;
};

export function getNotifications() {
  return getApi<NotificationItem[]>('/api/notifications');
}

export function markNotificationAsRead(notificationId: number) {
  return patchApi<NotificationItem, Record<string, never>>(`/api/notifications/${notificationId}/read`, {});
}

export function markAllNotificationsAsRead() {
  return patchApi<void, Record<string, never>>('/api/notifications/read-all', {});
}

export function decideNotificationUsageDeadline(notificationId: number, policy: UsageDeadlinePolicy) {
  return patchApi<NotificationItem, { policy: UsageDeadlinePolicy }>(
    `/api/notifications/${notificationId}/usage-deadline`,
    { policy },
  );
}
