import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import type { NotificationItem, NotificationType } from '../../api/notificationApi';
import { useNotifications } from '../../notifications/NotificationContext';
import { resolveDeadlineBasis } from '../../utils/deadline';
import { AppIcon } from '../ui/AppIcon';

const notificationTypeLabels: Record<NotificationType, string> = {
  D_90: 'D-90',
  D_60: 'D-60',
  D_30: 'D-30',
  D_7: 'D-7',
  D_DAY: 'D-Day',
  EXPIRED: '만료',
  OPEN_AFTER_EXPIRY_DECISION: '개봉 후 사용기한 경과',
};

type TopbarProps = {
  isSidebarOpen: boolean;
  onMenuClick: () => void;
};

function getNotificationTitle(notification: NotificationItem) {
  const basisLabel = resolveDeadlineBasis(notification)?.label ?? '유통기한';
  if (notification.notificationType === 'D_DAY') return `오늘은 ${basisLabel} D-Day입니다.`;
  if (notification.notificationType === 'EXPIRED') return `${basisLabel}이 지났습니다.`;
  const days = notificationTypeLabels[notification.notificationType].replace('D-', '');
  return `${basisLabel}까지 ${days}일 남았습니다.`;
}

function getNotificationTone(notification: NotificationItem) {
  if (notification.notificationType === 'EXPIRED' || notification.notificationType === 'OPEN_AFTER_EXPIRY_DECISION') {
    return 'danger';
  }
  if (notification.notificationType === 'D_DAY' || notification.notificationType === 'D_7' || notification.notificationType === 'D_30') {
    return 'warning';
  }
  return 'neutral';
}

function getPopoverMessage(notification: NotificationItem) {
  const message = notification.title?.trim() || notification.message?.trim() || getNotificationTitle(notification);
  const brand = notification.brand?.trim();
  const productName = notification.productName?.trim();
  const productLabel = [brand, productName]
    .filter((value, index, values): value is string => Boolean(value) && values.indexOf(value) === index)
    .join(' ');
  if (!productLabel || message.includes(productLabel)) return message;
  return `${productLabel} ${message}`;
}

export function Topbar({ isSidebarOpen, onMenuClick }: TopbarProps) {
  const navigate = useNavigate();
  const location = useLocation();
  const panelRef = useRef<HTMLDivElement>(null);
  const topbarRef = useRef<HTMLElement>(null);
  useEffect(() => {
    const topbar = topbarRef.current;
    if (!topbar) return;
    const observer = new ResizeObserver(() => {
      topbar.style.setProperty('--topbar-height', `${topbar.getBoundingClientRect().height}px`);
    });
    observer.observe(topbar);
    return () => observer.disconnect();
  }, []);
  const [isOpen, setIsOpen] = useState(false);
  const {
    notifications,
    unreadCount,
    readNotification,
    readAllNotifications,
  } = useNotifications();

  const recentUnreadNotifications = useMemo(() => [...notifications]
    .filter((notification) => !notification.read)
    .sort((left, right) => right.createdAt.localeCompare(left.createdAt))
    .slice(0, 3), [notifications]);

  useEffect(() => {
    setIsOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (!isOpen) return undefined;

    function handlePointerDown(event: PointerEvent) {
      if (panelRef.current && !panelRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    }

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') setIsOpen(false);
    }

    document.addEventListener('pointerdown', handlePointerDown);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen]);

  async function handleNotificationClick(notification: NotificationItem) {
    if (notification.notificationType === 'OPEN_AFTER_EXPIRY_DECISION') {
      setIsOpen(false);
      navigate('/notifications');
      return;
    }
    await readNotification(notification.id);
    setIsOpen(false);
    if (notification.productId) navigate(`/products/${notification.productId}`);
  }

  async function handleReadAll() {
    await readAllNotifications();
  }

  const pageTitle = location.pathname === '/products/new' ? '제품 등록'
    : location.pathname.startsWith('/products/') ? '제품 상세'
    : ({ '/dashboard': '대시보드', '/products': '내 화장품', '/notifications': '알림',
      '/statistics': '통계', '/statistics/usage-results': '제품별 사용 결과', '/chatbot': '챗봇 연결', '/categories': '카테고리', '/mypage': '마이페이지' } as Record<string, string>)[location.pathname] ?? 'BeautyShelf';
  return (
    <header className="app-topbar" ref={topbarRef}>
      <div className="app-topbar__mobile-leading">
        <button
          aria-controls="app-sidebar-drawer"
          aria-expanded={isSidebarOpen}
          aria-label={isSidebarOpen ? '메뉴 닫기' : '메뉴 열기'}
          className="app-topbar__menu-button"
          type="button"
          onClick={onMenuClick}
        >
          <AppIcon name="menu" />
        </button>
        <Link className="app-topbar__mobile-brand" to="/dashboard">BeautyShelf</Link>
      </div>

      <p className="app-topbar__title">{pageTitle}</p>

      <div className="app-topbar__actions">
        <div className="app-topbar__notification" ref={panelRef}>
          <button
            aria-expanded={isOpen}
            aria-haspopup="dialog"
            aria-label={`새 알림 ${unreadCount}개`}
            className="app-topbar__icon-button"
            type="button"
            onClick={() => setIsOpen((current) => !current)}
          >
            <AppIcon className="app-topbar__notification-icon" name="bellRing" />
            {unreadCount > 0 && (
              <span className="app-topbar__notification-count" aria-hidden="true" />
            )}
          </button>

          {isOpen && (
            <section className="notification-popover" aria-label="새 알림">
              <div className="notification-popover__header">
                <h2>알림</h2>
                <span>읽지 않음 {unreadCount}</span>
              </div>

              {recentUnreadNotifications.length === 0 ? (
                <p className="notification-popover__empty">새로운 알림이 없어요.</p>
              ) : (
                <div className="notification-popover__list">
                  {recentUnreadNotifications.map((notification) => {
                    return (
                      <button
                        className={`notification-popover__item notification-popover__item--${getNotificationTone(notification)}`}
                        key={notification.id}
                        type="button"
                        onClick={() => void handleNotificationClick(notification)}
                      >
                        <span className="notification-popover__dot" aria-hidden="true" />
                        <span className="notification-popover__message">{getPopoverMessage(notification)}</span>
                      </button>
                    );
                  })}
                </div>
              )}

              <div className="notification-popover__footer">
                <button disabled={unreadCount === 0} type="button" onClick={() => void handleReadAll()}>
                  모두 읽음 처리
                </button>
              </div>
            </section>
          )}
        </div>

        <Link className="app-topbar__add-button" to="/products/new">
          <AppIcon name="plus" />
          <span className="app-topbar__add-label">제품 추가</span>
        </Link>
      </div>
    </header>
  );
}
