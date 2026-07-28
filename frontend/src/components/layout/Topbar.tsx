import { useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import type { NotificationItem, NotificationType } from '../../api/notificationApi';
import { useNotifications } from '../../notifications/NotificationContext';
import { resolveDeadlineBasis } from '../../utils/deadline';
import { formatProductDisplayName } from '../../utils/productDisplayName';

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

function formatCreatedAt(createdAt: string) {
  return new Date(createdAt).toLocaleString('ko-KR', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function Topbar({ isSidebarOpen, onMenuClick }: TopbarProps) {
  const navigate = useNavigate();
  const location = useLocation();
  const panelRef = useRef<HTMLDivElement>(null);
  const [isOpen, setIsOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState(() => (
    new URLSearchParams(location.search).get('query') ?? ''
  ));
  const {
    notifications,
    unreadCount,
    readNotification,
    readAllNotifications,
  } = useNotifications();

  const recentUnreadNotifications = useMemo(() => [...notifications]
    .filter((notification) => !notification.read)
    .sort((left, right) => right.createdAt.localeCompare(left.createdAt))
    .slice(0, 5), [notifications]);

  useEffect(() => {
    setIsOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    setSearchQuery(location.pathname === '/products'
      ? new URLSearchParams(location.search).get('query') ?? ''
      : '');
  }, [location.pathname, location.search]);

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

  function handleViewAll() {
    setIsOpen(false);
    navigate('/notifications');
  }

  function handleSearchSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const normalizedQuery = searchQuery.trim();
    if (!normalizedQuery) {
      navigate('/products');
      return;
    }

    const params = new URLSearchParams({ query: normalizedQuery });
    navigate(`/products?${params.toString()}`);
  }

  return (
    <header className="app-topbar">
      <div className="app-topbar__mobile-leading">
        <button
          aria-controls="app-sidebar-drawer"
          aria-expanded={isSidebarOpen}
          aria-label={isSidebarOpen ? '메뉴 닫기' : '메뉴 열기'}
          className="app-topbar__menu-button"
          type="button"
          onClick={onMenuClick}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 7h16" />
            <path d="M4 12h16" />
            <path d="M4 17h16" />
          </svg>
        </button>
        <Link className="app-topbar__mobile-brand" to="/dashboard">BeautyShelf</Link>
      </div>

      <form className="app-topbar__search" role="search" onSubmit={handleSearchSubmit}>
        <span aria-hidden="true">⌕</span>
        <input
          aria-label="브랜드, 제품명, 카테고리 검색"
          placeholder="브랜드, 제품명, 카테고리 검색..."
          type="search"
          value={searchQuery}
          onChange={(event) => setSearchQuery(event.target.value)}
        />
      </form>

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
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M7.5 10.5a4.5 4.5 0 0 1 9 0c0 4 1.5 5 2.5 6H5c1-1 2.5-2 2.5-6Z" />
              <path d="M10 19a2 2 0 0 0 4 0" />
            </svg>
            {unreadCount > 0 && (
              <span className="app-topbar__notification-count">{unreadCount > 99 ? '99+' : unreadCount}</span>
            )}
          </button>

          {isOpen && (
            <section className="notification-popover" aria-label="새 알림">
              <div className="notification-popover__header">
                <h2>새 알림</h2>
                {unreadCount > 0 && <span>{unreadCount}개</span>}
              </div>

              {recentUnreadNotifications.length === 0 ? (
                <p className="notification-popover__empty">새로운 알림이 없어요.</p>
              ) : (
                <div className="notification-popover__list">
                  {recentUnreadNotifications.map((notification) => {
                    const basisLabel = resolveDeadlineBasis(notification)?.label ?? '유통기한';
                    const displayName = formatProductDisplayName(notification) || notification.productName;
                    return (
                      <button
                        className="notification-popover__item"
                        key={notification.id}
                        type="button"
                        onClick={() => void handleNotificationClick(notification)}
                      >
                        <span className="notification-popover__stage">{notificationTypeLabels[notification.notificationType]}</span>
                        <span className="notification-popover__copy">
                          <strong>{displayName}</strong>
                          <span>{getNotificationTitle(notification)}</span>
                          <small>{basisLabel} · {formatCreatedAt(notification.createdAt)}</small>
                        </span>
                      </button>
                    );
                  })}
                </div>
              )}

              <div className={`notification-popover__footer ${unreadCount === 0 ? 'notification-popover__footer--single' : ''}`}>
                {unreadCount > 0 && (
                  <button type="button" onClick={() => void handleReadAll()}>
                    모두 읽음
                  </button>
                )}
                <button type="button" onClick={handleViewAll}>
                  모든 알림 보기
                </button>
              </div>
            </section>
          )}
        </div>

        <Link className="app-topbar__add-button" to="/products/new">
          <span aria-hidden="true">+</span>
          <span className="app-topbar__add-label">제품 추가</span>
        </Link>
      </div>
    </header>
  );
}
