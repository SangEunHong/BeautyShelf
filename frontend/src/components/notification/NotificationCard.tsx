import { useState } from 'react';
import { Link } from 'react-router-dom';
import type { NotificationItem } from '../../api/notificationApi';
import type { UsageDeadlinePolicy } from '../../api/productApi';
import { DeadlineDecisionPanel } from './DeadlineDecisionPanel';

type NotificationCardProps = {
  notification: NotificationItem;
  onRead: (notificationId: number) => void;
  onUsageDeadlineDecision: (notificationId: number, policy: UsageDeadlinePolicy) => Promise<void>;
  isDecisionPending: boolean;
};

function getRelativeTime(createdAt: string) {
  const created = new Date(createdAt);
  if (Number.isNaN(created.getTime())) return '방금 전';
  const elapsedMinutes = Math.max(0, Math.floor((Date.now() - created.getTime()) / 60_000));
  if (elapsedMinutes < 1) return '방금 전';
  if (elapsedMinutes < 60) return `${elapsedMinutes}분 전`;
  const elapsedHours = Math.floor(elapsedMinutes / 60);
  if (elapsedHours < 24) return `${elapsedHours}시간 전`;
  return `${Math.floor(elapsedHours / 24)}일 전`;
}

function getSeverity(notification: NotificationItem) {
  if (notification.notificationType === 'EXPIRED' || notification.notificationType === 'OPEN_AFTER_EXPIRY_DECISION') return 'danger';
  if (notification.notificationType === 'D_DAY' || notification.notificationType === 'D_7' || notification.notificationType === 'D_30') return 'warning';
  return 'neutral';
}

export function NotificationCard({ notification, onRead, onUsageDeadlineDecision, isDecisionPending }: NotificationCardProps) {
  const [isDecisionOpen, setIsDecisionOpen] = useState(false);
  const isActiveUnit = notification.usageStatus === 'UNOPENED' || notification.usageStatus === 'IN_USE';
  const requiresDecision = notification.notificationType === 'OPEN_AFTER_EXPIRY_DECISION'
    && isActiveUnit;
  const requiresStatusDecision = notification.notificationType === 'EXPIRED' && isActiveUnit;
  const brand = notification.brand?.trim() || 'BeautyShelf';
  const message = notification.title || notification.message;

  return (
    <article className={`notification-item notification-item--${getSeverity(notification)}${notification.read ? ' is-read' : ' unread'}`}>
      <div className="notification-item__thumbnail">
        {notification.imageUrl ? <img alt={notification.productName} src={notification.imageUrl} /> : <span aria-label="대표 이미지 없음">◇</span>}
      </div>
      <div className="notification-item__body">
        <div className="notification-item__topline">
          <span className="notification-item__source"><i aria-hidden="true" />{brand} · {getRelativeTime(notification.createdAt)}</span>
          {!notification.read && <span className="notification-item__unread-dot" aria-label="읽지 않은 알림" />}
        </div>
        <p className="notification-item__message">{message}</p>
        <div className="notification-item__actions">
          <Link to={`/products/${notification.productId}?unitId=${notification.productUnitId}`}>제품 확인</Link>
          {requiresDecision && <button aria-expanded={isDecisionOpen} type="button" onClick={() => setIsDecisionOpen((open) => !open)}>기한 결정</button>}
          {requiresStatusDecision && <Link to="/products?tab=needs-action">상태 결정</Link>}
          {!notification.read && <button type="button" onClick={() => onRead(notification.id)}>읽음 처리</button>}
          {notification.read && <span>읽음</span>}
        </div>

        {requiresDecision && isDecisionOpen && (
          <DeadlineDecisionPanel
            defaultPolicy={notification.usageDeadlinePolicy}
            expirationDate={notification.expirationDate}
            isPending={isDecisionPending}
            recommendedUseByDate={notification.recommendedUseByDate}
            onClose={() => setIsDecisionOpen(false)}
            onConfirm={(policy) => onUsageDeadlineDecision(notification.id, policy)}
          />
        )}
      </div>
    </article>
  );
}
