import { Link } from 'react-router-dom';
import { NotificationItem, NotificationType } from '../../api/notificationApi';
import { formatDeadlineDate, resolveDeadlineBasis } from '../../utils/deadline';
import { formatProductDisplayName } from '../../utils/productDisplayName';

const notificationTypeLabels: Record<NotificationType, string> = {
  D_90: 'D-90',
  D_60: 'D-60',
  D_30: 'D-30',
  D_7: 'D-7',
  D_DAY: 'D-Day',
  EXPIRED: '만료',
};

function getNotificationTitle(type: NotificationType, basisLabel: string) {
  if (type === 'D_DAY') {
    return `오늘은 ${basisLabel} D-Day입니다`;
  }
  if (type === 'EXPIRED') {
    return `${basisLabel}이 지났습니다`;
  }

  const days = notificationTypeLabels[type].replace('D-', '');
  return `${basisLabel}까지 ${days}일 남았습니다`;
}

type NotificationCardProps = {
  notification: NotificationItem;
  onRead: (notificationId: number) => void;
};

export function NotificationCard({ notification, onRead }: NotificationCardProps) {
  const deadline = resolveDeadlineBasis(notification);
  const basisLabel = deadline?.label ?? '유통기한';
  const targetDate = deadline?.targetDate ?? notification.recommendedUseByDate;
  const productName = formatProductDisplayName(notification) || notification.productName;

  return (
    <article className={notification.read ? 'notification-card-v2' : 'notification-card-v2 unread'}>
      <div className="notification-card-v2__icon">{notificationTypeLabels[notification.notificationType]}</div>
      <div className="notification-card-v2__content">
        {!notification.read && (
          <span className="notification-card-v2__unread">
            <span aria-hidden="true" className="notification-card-v2__unread-dot" />
            안읽음
          </span>
        )}
        <div className="notification-card-v2__product">
          {notification.imageUrl && <img alt={productName} src={notification.imageUrl} />}
          <div>
            <strong>{productName}</strong>
            <h2>{getNotificationTitle(notification.notificationType, basisLabel)}</h2>
            <span className="notification-card-v2__date">
              {basisLabel} {formatDeadlineDate(targetDate)}
            </span>
          </div>
        </div>
      </div>
      <div className="notification-card-v2__actions">
        <Link className="button-link" to={`/products/${notification.productId}`}>
          제품 보기
        </Link>
        {!notification.read && (
          <button type="button" onClick={() => onRead(notification.id)}>
            읽음 처리
          </button>
        )}
      </div>
    </article>
  );
}
