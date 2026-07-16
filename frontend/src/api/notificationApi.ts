import { getApi, patchApi } from './client';

export type NotificationType = 'D_90' | 'D_60' | 'D_30' | 'D_7' | 'D_DAY' | 'EXPIRED';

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
  expirationDate: string;
  openedExpirationDate: string | null;
  recommendedUseByDate: string;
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
