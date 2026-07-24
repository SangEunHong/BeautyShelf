import { Link } from 'react-router-dom';
import type { NotificationItem, NotificationType } from '../../api/notificationApi';
import type { UsageDeadlinePolicy } from '../../api/productApi';
import { formatDDay, formatDdayValue, formatDeadlineDate, getDdayTone, resolveDeadlineBasis } from '../../utils/deadline';
import { Badge, DdayBadge } from '../ui/Badge';

const notificationTypeLabels: Record<NotificationType, string> = {
  D_90: 'D-90',
  D_60: 'D-60',
  D_30: 'D-30',
  D_7: 'D-7',
  D_DAY: '당일',
  EXPIRED: '만료',
  OPEN_AFTER_EXPIRY_DECISION: '결정 필요',
};

type NotificationCardProps = {
  notification: NotificationItem;
  onRead: (notificationId: number) => void;
  onUsageDeadlineDecision: (notificationId: number, policy: UsageDeadlinePolicy) => void;
  isDecisionPending: boolean;
};

function formatCreatedAt(createdAt: string) {
  const date = new Date(createdAt);
  if (Number.isNaN(date.getTime())) return '생성 시각 정보 없음';

  return new Intl.DateTimeFormat('ko-KR', {
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
}

function formatProductTitle(notification: NotificationItem) {
  const brand = notification.brand?.trim();
  const productName = notification.productName.trim();
  if (!brand || brand.toLocaleLowerCase() === productName.toLocaleLowerCase()) return productName || brand || '제품 정보 없음';
  return `${brand} ${productName}`;
}

function decisionResultMessage(notification: NotificationItem) {
  if (notification.usageDeadlineDecision === 'CONTINUE_UNTIL_EXPIRATION') {
    return '유통기한까지 사용하기로 선택했어요.';
  }
  if (notification.usageDeadlineDecision === 'KEEP_RECOMMENDED_DATE') {
    return '현재 권장 사용기한을 유지하기로 선택했어요.';
  }
  return null;
}

export function NotificationCard({
  notification,
  onRead,
  onUsageDeadlineDecision,
  isDecisionPending,
}: NotificationCardProps) {
  const deadline = resolveDeadlineBasis(notification);
  const productTitle = formatProductTitle(notification);
  const currentDday = notification.dDay !== null && notification.dDay !== undefined
    ? formatDdayValue(notification.dDay)
    : notification.recommendedUseByDate
      ? formatDDay(notification.recommendedUseByDate)
      : null;
  const ddayTone = getDdayTone(notification.dDay ?? null);
  const isActiveUnit = notification.usageStatus === 'UNOPENED' || notification.usageStatus === 'IN_USE';
  const requiresDecision = notification.notificationType === 'OPEN_AFTER_EXPIRY_DECISION'
    && notification.usageDeadlineDecision == null
    && isActiveUnit;
  const resultMessage = decisionResultMessage(notification);

  return (
    <article className={`notification-card-v2 notification-card-v2--compact dday-tone--${ddayTone}${notification.read ? '' : ' unread'}`}>
      <span className="notification-card-v2__accent" aria-hidden="true" />
      <div className="notification-card-v2__body">
        <div className="notification-card-v2__topline">
          <span className={notification.read ? 'notification-card-v2__read' : 'notification-card-v2__unread'}>
            {!notification.read && <i className="notification-card-v2__unread-dot" aria-hidden="true" />}
            {notification.read ? '읽음' : '안 읽음'}
            <span aria-hidden="true">·</span>
            <time dateTime={notification.createdAt}>{formatCreatedAt(notification.createdAt)}</time>
          </span>
          {!notification.read && (
            <button className="notification-card-v2__read-button" type="button" onClick={() => onRead(notification.id)}>
              읽음 처리
            </button>
          )}
        </div>

        <div className="notification-card-v2__main">
          <DdayBadge className="notification-card-v2__dday" dDay={notification.dDay}>
            <span>현재</span>
            <strong>{currentDday ?? '기한 정보 없음'}</strong>
          </DdayBadge>
          <div className="notification-card-v2__thumbnail">
            {notification.imageUrl ? (
              <img alt={productTitle} src={notification.imageUrl} />
            ) : (
              <span aria-label="대표 이미지 없음">이미지 없음</span>
            )}
          </div>
          <div className="notification-card-v2__content">
            <div className="notification-card-v2__product-line" title={productTitle}>
              <strong>{productTitle}</strong>
              {notification.shadeName?.trim() && <span>{notification.shadeName.trim()}</span>}
            </div>
            <p className="notification-card-v2__message">{notification.title}</p>
            <div className="notification-card-v2__meta">
              <span className="notification-card-v2__date">
                {deadline?.label ?? '날짜 정보'} {notification.recommendedUseByDate
                  ? formatDeadlineDate(notification.recommendedUseByDate)
                  : '없음'}
              </span>
              <Badge tone="lavender">{notificationTypeLabels[notification.notificationType]} 알림</Badge>
            </div>
          </div>
          <Link className="notification-card-v2__product-link" to={`/products/${notification.productId}`}>제품 보기</Link>
        </div>

        {resultMessage && <p className="notification-card-v2__decision-result">✓ {resultMessage}</p>}

        {requiresDecision && (
          <div className="notification-card-v2__decision-panel">
            <div>
              <strong>유통기한까지 계속 사용하시겠어요?</strong>
              <p>선택 후 D-Day와 다음 알림 기준이 변경됩니다.</p>
            </div>
            <div className="notification-card-v2__decision-actions">
              <button
                disabled={isDecisionPending}
                type="button"
                onClick={() => onUsageDeadlineDecision(notification.id, 'RECOMMENDED_DATE')}
              >
                현재 기준 유지
              </button>
              <button
                className="notification-card-v2__decision-primary"
                disabled={isDecisionPending}
                type="button"
                onClick={() => onUsageDeadlineDecision(notification.id, 'EXPIRATION_DATE')}
              >
                유통기한까지 사용
              </button>
            </div>
          </div>
        )}
      </div>
    </article>
  );
}
