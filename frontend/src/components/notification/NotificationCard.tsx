import { Link } from 'react-router-dom';
import { NotificationItem, NotificationType } from '../../api/notificationApi';
import { Badge } from '../ui/Badge';

const notificationTypeLabels: Record<NotificationType, string> = {
  D_90: 'D-90',
  D_60: 'D-60',
  D_30: 'D-30',
  D_7: 'D-7',
  D_DAY: 'D-Day',
  EXPIRED: '만료',
};

function getNotificationTone(type: NotificationType) {
  if (type === 'EXPIRED') {
    return 'danger';
  }
  if (type === 'D_DAY' || type === 'D_7') {
    return 'warning';
  }
  return 'lavender';
}

type NotificationCardProps = {
  notification: NotificationItem;
  onRead: (notificationId: number) => void;
};

export function NotificationCard({ notification, onRead }: NotificationCardProps) {
  return (
    <article className={notification.read ? 'notification-card-v2' : 'notification-card-v2 unread'}>
      <div className="notification-card-v2__icon">{notificationTypeLabels[notification.notificationType]}</div>
      <div className="notification-card-v2__content">
        <div className="badge-row">
          <Badge tone={getNotificationTone(notification.notificationType)}>
            {notificationTypeLabels[notification.notificationType]}
          </Badge>
          <Badge tone={notification.read ? 'neutral' : 'blush'}>{notification.read ? '읽음' : '안읽음'}</Badge>
        </div>
        <h2>{notification.title}</h2>
        <p>{notification.message}</p>
        <span>권장 사용일 {notification.recommendedUseByDate}</span>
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
