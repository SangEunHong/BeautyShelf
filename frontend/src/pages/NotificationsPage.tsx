import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  getNotifications,
  markAllNotificationsAsRead,
  markNotificationAsRead,
  NotificationItem,
} from '../api/notificationApi';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

const notificationTypeLabels = {
  D_90: 'D-90',
  D_60: 'D-60',
  D_30: 'D-30',
  D_7: 'D-7',
  D_DAY: 'D-Day',
  EXPIRED: '만료',
};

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
      <section className="page-header">
        <div>
          <p className="eyebrow">Notifications</p>
          <h1>알림</h1>
        </div>
        <button type="button" onClick={handleReadAll}>
          모두 읽음
        </button>
      </section>

      {loadState === 'loading' && <p className="status">알림을 불러오는 중입니다.</p>}
      {loadState === 'error' && <p className="status error">{errorMessage}</p>}

      {loadState === 'success' && notifications.length === 0 && (
        <section className="empty-state">
          <h2>알림이 없습니다.</h2>
          <p>기한이 가까워지면 이곳에 표시됩니다.</p>
        </section>
      )}

      {loadState === 'success' && notifications.length > 0 && (
        <section className="notification-list">
          {notifications.map((notification) => (
            <article className={notification.read ? 'notification-card' : 'notification-card unread'} key={notification.id}>
              <div>
                <span className="badge">{notificationTypeLabels[notification.notificationType]}</span>
                <h2>{notification.title}</h2>
                <p>{notification.message}</p>
                <p className="muted">권장 사용일 {notification.recommendedUseByDate}</p>
              </div>
              <div className="action-row">
                <Link className="button-link" to={`/products/${notification.productId}`}>
                  제품 보기
                </Link>
                {!notification.read && (
                  <button type="button" onClick={() => handleRead(notification.id)}>
                    읽음
                  </button>
                )}
              </div>
            </article>
          ))}
        </section>
      )}
    </main>
  );
}
