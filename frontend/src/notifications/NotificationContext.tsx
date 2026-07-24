import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import {
  decideNotificationUsageDeadline,
  getNotifications,
  markAllNotificationsAsRead,
  markNotificationAsRead,
  type NotificationItem,
} from '../api/notificationApi';
import type { UsageDeadlinePolicy } from '../api/productApi';

type NotificationLoadState = 'idle' | 'loading' | 'success' | 'error';

type NotificationContextValue = {
  notifications: NotificationItem[];
  unreadCount: number;
  loadState: NotificationLoadState;
  errorMessage: string;
  refreshNotifications: () => Promise<void>;
  readNotification: (notificationId: number) => Promise<void>;
  readAllNotifications: () => Promise<void>;
  decideUsageDeadline: (notificationId: number, policy: UsageDeadlinePolicy) => Promise<void>;
  resetNotifications: () => void;
};

const NotificationContext = createContext<NotificationContextValue | null>(null);

export function NotificationProvider({ children }: { children: ReactNode }) {
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [loadState, setLoadState] = useState<NotificationLoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');

  const refreshNotifications = useCallback(async () => {
    setLoadState('loading');
    setErrorMessage('');
    try {
      const data = await getNotifications();
      setNotifications(data);
      setLoadState('success');
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '알림을 불러오지 못했습니다.');
      setLoadState('error');
    }
  }, []);

  useEffect(() => {
    void refreshNotifications();
  }, [refreshNotifications]);

  const readNotification = useCallback(async (notificationId: number) => {
    await markNotificationAsRead(notificationId);
    setNotifications((current) => current.map((item) => (
      item.id === notificationId ? { ...item, read: true } : item
    )));
  }, []);

  const readAllNotifications = useCallback(async () => {
    await markAllNotificationsAsRead();
    setNotifications((current) => current.map((item) => ({ ...item, read: true })));
  }, []);

  const decideUsageDeadline = useCallback(async (notificationId: number, policy: UsageDeadlinePolicy) => {
    const updated = await decideNotificationUsageDeadline(notificationId, policy);
    setNotifications((current) => current.map((item) => item.id === notificationId ? updated : item));
  }, []);

  const resetNotifications = useCallback(() => {
    setNotifications([]);
    setLoadState('idle');
    setErrorMessage('');
  }, []);

  const value = useMemo<NotificationContextValue>(() => ({
    notifications,
    unreadCount: notifications.filter((item) => !item.read).length,
    loadState,
    errorMessage,
    refreshNotifications,
    readNotification,
    readAllNotifications,
    decideUsageDeadline,
    resetNotifications,
  }), [
    notifications,
    loadState,
    errorMessage,
    refreshNotifications,
    readNotification,
    readAllNotifications,
    decideUsageDeadline,
    resetNotifications,
  ]);

  return <NotificationContext.Provider value={value}>{children}</NotificationContext.Provider>;
}

export function useNotifications() {
  const context = useContext(NotificationContext);
  if (!context) {
    throw new Error('useNotifications must be used within NotificationProvider.');
  }
  return context;
}
