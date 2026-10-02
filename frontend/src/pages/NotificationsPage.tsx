import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import type { UsageDeadlinePolicy } from '../api/productApi';
import { NotificationCard } from '../components/notification/NotificationCard';
import { EmptyState } from '../components/ui/EmptyState';
import { Button } from '../components/ui/Button';
import { AppIcon } from '../components/ui/AppIcon';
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
              action={!hasAnyNotifications ? <Link className="ui-button ui-button--primary ui-button--md" to="/products/new"><AppIcon name="plus" />제품 등록하기</Link> : undefined}
              className={hasAnyNotifications ? 'ui-empty-state--compact notifications-view__empty' : 'ui-empty-state--welcome notifications-view__empty'}
              description={hasAnyNotifications
                ? '다른 필터를 선택해보세요.'
                : '화장품을 잊고 두지 않도록, 사용기한이 가까워지면 이곳에서 알려드릴게요.'}
              helperText={!hasAnyNotifications ? '등록한 제품의 유통기한과 개봉 후 사용기한을 살펴봐요.' : undefined}
              icon={!hasAnyNotifications ? (
                <svg viewBox="0 0 300 260" fill="none" focusable="false">
                  <circle cx="150" cy="126" r="100" fill="currentColor" opacity=".06" />
                  <ellipse cx="150" cy="227" rx="101" ry="8" fill="currentColor" opacity=".07" />
                  <rect x="54" y="109" width="192" height="102" rx="16" transform="rotate(-7 54 109)" fill="#ede8f7" stroke="currentColor" strokeOpacity=".18" />
                  <rect x="48" y="123" width="204" height="94" rx="16" fill="#fff" stroke="currentColor" strokeOpacity=".25" strokeWidth="2" />
                  <path d="M85 155h88m-88 14h128m-128 14h104" stroke="currentColor" strokeOpacity=".14" strokeWidth="6" strokeLinecap="round" />
                  <circle cx="158" cy="93" r="49" fill="#e7def2" stroke="#fff" strokeWidth="7" />
                  <path d="M136 101V87a22 22 0 0 1 44 0v14l7 10h-58Z" fill="currentColor" opacity=".85" />
                  <path d="M150 117a8 8 0 0 0 16 0" stroke="currentColor" strokeWidth="4" strokeLinecap="round" />
                  <path d="m72 60 3 8 8 3-8 3-3 8-3-8-8-3 8-3Z" fill="currentColor" opacity=".5" />
                  <circle cx="238" cy="103" r="4" fill="currentColor" opacity=".3" />
                </svg>
              ) : undefined}
              title={hasAnyNotifications ? '이 조건에 해당하는 알림이 없어요' : <><span className="welcome-eyebrow">YOUR BEAUTY REMINDER</span>아직 도착한<br />알림이 없어요</>}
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
