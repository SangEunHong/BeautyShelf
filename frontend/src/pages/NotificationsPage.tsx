import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import type { UsageDeadlinePolicy } from '../api/productApi';
import { NotificationCard } from '../components/notification/NotificationCard';
import { EmptyState } from '../components/ui/EmptyState';
import { Button } from '../components/ui/Button';
import '../styles/notifications.css';
import { StatusMessage } from '../components/ui/StatusMessage';
import { useNotifications } from '../notifications/NotificationContext';

type NotificationFilter = 'all' | 'unread';

export function NotificationsPage() {
  const {
    notifications,
    unreadCount,
    loadState,
    errorMessage,
    readNotification,
    readAllNotifications,
    decideUsageDeadline,
  } = useNotifications();
  const [activeFilter, setActiveFilter] = useState<NotificationFilter>('unread');
  const [decisionPendingId, setDecisionPendingId] = useState<number | null>(null);

  const hasAnyNotifications = notifications.length > 0;
  const filteredNotifications = useMemo(() => notifications.filter((notification) => {
    if (activeFilter === 'unread') return !notification.read;
    return true;
  }), [activeFilter, notifications]);

  async function handleUsageDeadlineDecision(notificationId: number, policy: UsageDeadlinePolicy) {
    setDecisionPendingId(notificationId);
    try {
      await decideUsageDeadline(notificationId, policy);
    } finally {
      setDecisionPendingId(null);
    }
  }

  const filters: Array<{ key: NotificationFilter; label: string; count: number }> = [
    { key: 'unread', label: '읽지않음', count: unreadCount },
    { key: 'all', label: '전체', count: notifications.length },
  ];

  return (
    <main className="page notifications-view">
      {loadState === 'loading' && <StatusMessage>알림을 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && (
        <>
          <div className="notifications-view__toolbar">
            <div aria-label="알림 필터" className="notifications-view__filters" role="group">
              {filters.map((filter) => (
                <button
                  aria-pressed={activeFilter === filter.key}
                  className={activeFilter === filter.key ? 'is-active' : ''}
                  key={filter.key}
                  type="button"
                  onClick={() => setActiveFilter(filter.key)}
                >
                  {filter.label}{filter.key === 'unread' && <span>{filter.count}</span>}
                </button>
              ))}
            </div>
            <Button variant="ghost" size="sm"
              className="notifications-view__read-all"
              disabled={unreadCount === 0}
              type="button"
              onClick={() => void readAllNotifications()}
            >
              모두 읽음
            </Button>
          </div>

          {filteredNotifications.length === 0 ? (
            <EmptyState
              action={!hasAnyNotifications ? <Link className="ui-button ui-button--primary ui-button--md" to="/products/new">제품 등록하기</Link> : undefined}
              className={hasAnyNotifications ? 'ui-empty-state--compact notifications-view__empty' : 'ui-empty-state--overview notifications-view__empty notifications-view__empty--overview'}
              description={hasAnyNotifications
                ? '다른 필터를 선택해보세요.'
                : '제품을 등록하면 사용기한이 가까워질 때 알림으로 알려드려요.'}
              helperText={!hasAnyNotifications ? '알림은 제품의 유통기한과 개봉 후 사용기한을 기준으로 생성됩니다.' : undefined}
              icon={!hasAnyNotifications ? <span className="ui-empty-state__notification-icon" /> : undefined}
              title={hasAnyNotifications ? '이 조건에 해당하는 알림이 없어요' : '아직 도착한 알림이 없어요'}
            />
          ) : (
            <div className="notifications-view__list">
              {filteredNotifications.map((notification) => (
                <NotificationCard
                  isDecisionPending={decisionPendingId === notification.id}
                  key={notification.id}
                  notification={notification}
                  onRead={readNotification}
                  onUsageDeadlineDecision={handleUsageDeadlineDecision}
                />
              ))}
            </div>
          )}
        </>
      )}
    </main>
  );
}
