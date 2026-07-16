import { NotificationCard } from '../components/notification/NotificationCard';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';
import { useNotifications } from '../notifications/NotificationContext';

export function NotificationsPage() {
  const {
    notifications,
    unreadCount,
    loadState,
    errorMessage,
    readNotification,
    readAllNotifications,
  } = useNotifications();

  return (
    <main className="page">
      <PageTitle
        actions={
          <button disabled={unreadCount === 0} type="button" onClick={() => void readAllNotifications()}>
            모두 읽음
          </button>
        }
        description="보유 제품의 유통기한과 개봉 후 사용기한을 기준으로 생성된 알림을 확인할 수 있습니다."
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
            <NotificationCard key={notification.id} notification={notification} onRead={readNotification} />
          ))}
        </section>
      )}
    </main>
  );
}
