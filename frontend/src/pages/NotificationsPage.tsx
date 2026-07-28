import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import type { NotificationItem } from '../api/notificationApi';
import type { UsageDeadlinePolicy } from '../api/productApi';
import { NotificationCard } from '../components/notification/NotificationCard';
import { Badge } from '../components/ui/Badge';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';
import { useNotifications } from '../notifications/NotificationContext';

type NotificationFilter = 'all' | 'unread' | 'decision';
type NotificationGroupKey = 'today' | 'yesterday' | 'older';

const notificationGroups: Array<{ key: NotificationGroupKey; label: string }> = [
  { key: 'today', label: '오늘' },
  { key: 'yesterday', label: '어제' },
  { key: 'older', label: '이전 알림' },
];

function isDecisionRequired(notification: NotificationItem) {
  return notification.notificationType === 'OPEN_AFTER_EXPIRY_DECISION'
    && notification.usageDeadlineDecision == null
    && (notification.usageStatus === 'UNOPENED' || notification.usageStatus === 'IN_USE');
}

function getNotificationGroup(createdAt: string): NotificationGroupKey {
  const createdDate = new Date(createdAt);
  if (Number.isNaN(createdDate.getTime())) return 'older';

  const now = new Date();
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const createdDay = new Date(createdDate.getFullYear(), createdDate.getMonth(), createdDate.getDate());
  const diffDays = Math.round((today.getTime() - createdDay.getTime()) / 86_400_000);

  if (diffDays === 0) return 'today';
  if (diffDays === 1) return 'yesterday';
  return 'older';
}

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
  const [activeFilter, setActiveFilter] = useState<NotificationFilter>('all');
  const [decisionPendingId, setDecisionPendingId] = useState<number | null>(null);

  const decisionCount = notifications.filter(isDecisionRequired).length;
  const hasAnyNotifications = notifications.length > 0;
  const filteredNotifications = useMemo(() => notifications.filter((notification) => {
    if (activeFilter === 'unread') return !notification.read;
    if (activeFilter === 'decision') return isDecisionRequired(notification);
    return true;
  }), [activeFilter, notifications]);
  const groupedNotifications = useMemo(() => notificationGroups.map((group) => ({
    ...group,
    notifications: filteredNotifications.filter((notification) => getNotificationGroup(notification.createdAt) === group.key),
  })), [filteredNotifications]);

  async function handleUsageDeadlineDecision(notificationId: number, policy: UsageDeadlinePolicy) {
    setDecisionPendingId(notificationId);
    try {
      await decideUsageDeadline(notificationId, policy);
    } finally {
      setDecisionPendingId(null);
    }
  }

  const filters: Array<{ key: NotificationFilter; label: string; count: number }> = [
    { key: 'all', label: '전체', count: notifications.length },
    { key: 'unread', label: '안 읽음', count: unreadCount },
    { key: 'decision', label: '결정 필요', count: decisionCount },
  ];

  return (
    <main className="page notification-page">
      <PageTitle
        className="notification-page__title"
        description="제품의 권장 사용기한과 필요한 조치를 확인하세요."
        eyebrow="NOTIFICATIONS"
        title="알림"
      />

      {loadState === 'loading' && <StatusMessage>알림을 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && (
        <>
          <div className="notification-page__toolbar">
            <div aria-label="알림 필터" className="notification-page__filters" role="group">
              {filters.map((filter) => (
                <button
                  aria-pressed={activeFilter === filter.key}
                  className={activeFilter === filter.key ? 'is-active' : ''}
                  key={filter.key}
                  type="button"
                  onClick={() => setActiveFilter(filter.key)}
                >
                  {filter.label} <span>{filter.count}</span>
                </button>
              ))}
            </div>
            <button
              className="notification-page__read-all"
              disabled={unreadCount === 0}
              type="button"
              onClick={() => void readAllNotifications()}
            >
              모두 읽음
            </button>
          </div>

          {filteredNotifications.length === 0 ? (
            <EmptyState
              action={!hasAnyNotifications ? <Link className="button-link" to="/products/new">제품 등록하기</Link> : undefined}
              className={hasAnyNotifications ? 'ui-empty-state--compact notification-page__empty' : 'ui-empty-state--overview notification-page__empty notification-page__empty--overview'}
              description={hasAnyNotifications
                ? '다른 필터를 선택해보세요.'
                : '제품을 등록하면 사용기한이 가까워질 때 알림으로 알려드려요.'}
              helperText={!hasAnyNotifications ? '알림은 제품의 유통기한과 개봉 후 사용기한을 기준으로 생성됩니다.' : undefined}
              icon={!hasAnyNotifications ? <span className="ui-empty-state__notification-icon" /> : undefined}
              title={hasAnyNotifications ? '이 조건에 해당하는 알림이 없어요' : '아직 도착한 알림이 없어요'}
            />
          ) : (
            <div className="notification-page__groups">
              {groupedNotifications.map((group) => group.notifications.length > 0 && (
                <section className="notification-page__group" key={group.key}>
                  <div className="notification-page__group-title">
                    <h2>{group.label}</h2>
                    <Badge tone="neutral">{group.notifications.length}</Badge>
                  </div>
                  <div className="notification-list-v2">
                    {group.notifications.map((notification) => (
                      <NotificationCard
                        isDecisionPending={decisionPendingId === notification.id}
                        key={notification.id}
                        notification={notification}
                        onRead={readNotification}
                        onUsageDeadlineDecision={(notificationId, policy) => void handleUsageDeadlineDecision(notificationId, policy)}
                      />
                    ))}
                  </div>
                </section>
              ))}
            </div>
          )}
        </>
      )}
    </main>
  );
}
