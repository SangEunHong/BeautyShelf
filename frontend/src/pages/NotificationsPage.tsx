import { useEffect, useState } from 'react';
import {
  getNotifications,
  markAllNotificationsAsRead,
  markNotificationAsRead,
  NotificationItem,
} from '../api/notificationApi';
import { NotificationCard } from '../components/notification/NotificationCard';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

export function NotificationsPage() {
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');

  function loadNotifications() {
    setLoadState('loading');
    getNotifications()
      .then((data) => {
        setNotifications(data);
        setLoadState('success');
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '알림을 불러오지 못했습니다.');
        setLoadState('error');
      });
  }

  useEffect(() => {
    loadNotifications();
  }, []);

  async function handleRead(notificationId: number) {
    await markNotificationAsRead(notificationId);
    loadNotifications();
  }

  async function handleReadAll() {
    await markAllNotificationsAsRead();
    loadNotifications();
  }

  return (
    <main className="page">
      <PageTitle
        actions={
          <button disabled={notifications.length === 0} type="button" onClick={handleReadAll}>
            모두 읽음
          </button>
        }
        description="ProductUnit의 recommendedUseByDate 기준으로 생성된 D-day 알림을 확인합니다."
        eyebrow="Notifications"
        title="알림"
      />

      {loadState === 'loading' && <StatusMessage>알림을 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && notifications.length === 0 && (
        <EmptyState
          description="D-90, D-60, D-30, D-7, D-Day 또는 만료 알림이 생기면 이곳에 표시됩니다."
          title="알림이 없습니다."
        />
      )}

      {loadState === 'success' && notifications.length > 0 && (
        <section className="notification-list-v2">
          {notifications.map((notification) => (
            <NotificationCard key={notification.id} notification={notification} onRead={handleRead} />
          ))}
        </section>
      )}
    </main>
  );
}
