import { NavLink, useNavigate } from 'react-router-dom';
import { getSavedUser, logout } from '../../auth/authStore';
import { useNotifications } from '../../notifications/NotificationContext';

type SidebarIconName = 'dashboard' | 'service' | 'products' | 'add' | 'notifications' | 'statistics' | 'chatbot';

type SidebarProps = {
  isOpen: boolean;
  onNavigate: () => void;
};

const mainMenuItems: { label: string; path: string; icon: SidebarIconName }[] = [
  { label: '서비스 소개', path: '/service-intro', icon: 'service' },
  { label: '대시보드', path: '/dashboard', icon: 'dashboard' },
  { label: '내 화장품', path: '/products', icon: 'products' },
  { label: '제품 등록', path: '/products/new', icon: 'add' },
  { label: '알림', path: '/notifications', icon: 'notifications' },
  { label: '통계', path: '/statistics', icon: 'statistics' },
];

const connectMenuItems: { label: string; path: string; icon: SidebarIconName }[] = [
  { label: '챗봇 연결', path: '/chatbot', icon: 'chatbot' },
];

function SidebarIcon({ name }: { name: SidebarIconName }) {
  if (name === 'service') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M6 4.5h12v15H6z" />
        <path d="M9 8h6" />
        <path d="M9 11.5h6" />
        <path d="M9 15h3" />
      </svg>
    );
  }

  if (name === 'dashboard') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M4 11.5 12 5l8 6.5" />
        <path d="M6.5 10.5V19h11v-8.5" />
      </svg>
    );
  }

  if (name === 'products') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M9 4.5h6" />
        <path d="M10 4.5v3L7.5 10v8.5c0 .8.7 1.5 1.5 1.5h6c.8 0 1.5-.7 1.5-1.5V10L14 7.5v-3" />
        <path d="M9.5 13.5h5" />
        <path d="M9.5 16h5" />
      </svg>
    );
  }

  if (name === 'add') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M12 5v14" />
        <path d="M5 12h14" />
      </svg>
    );
  }

  if (name === 'notifications') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M7.5 10.5a4.5 4.5 0 0 1 9 0c0 4 1.5 5 2.5 6H5c1-1 2.5-2 2.5-6Z" />
        <path d="M10 19a2 2 0 0 0 4 0" />
      </svg>
    );
  }

  if (name === 'statistics') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M5 17.5h14" />
        <path d="M7 17.5v-5" />
        <path d="M12 17.5v-9" />
        <path d="M17 17.5v-7" />
      </svg>
    );
  }

  return (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M6 8.5h12" />
      <path d="M8 13h7" />
      <path d="M5.5 5.5h13v10h-6L8 19v-3.5H5.5v-10Z" />
    </svg>
  );
}

export function Sidebar({ isOpen, onNavigate }: SidebarProps) {
  const navigate = useNavigate();
  const user = getSavedUser();
  const { resetNotifications } = useNotifications();
  const displayName = user?.nickname ? `${user.nickname}님의 Shelf` : '나의 Shelf';
  const displayEmail = user?.email ?? 'BeautyShelf account';

  function handleLogout() {
    resetNotifications();
    logout();
    onNavigate();
    navigate('/login', { replace: true });
  }

  function handleMyPageClick() {
    onNavigate();
    navigate('/mypage');
  }

  return (
    <aside
      className={isOpen ? 'app-sidebar is-open' : 'app-sidebar'}
      id="app-sidebar-drawer"
      aria-label="BeautyShelf navigation"
    >
      <div className="app-sidebar__top">
        <NavLink className="app-sidebar__brand" to="/dashboard" onClick={onNavigate}>
          BeautyShelf
        </NavLink>
        <button className="app-sidebar__drawer-close" aria-label="메뉴 닫기" type="button" onClick={onNavigate}>
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="m6 6 12 12" />
            <path d="m18 6-12 12" />
          </svg>
        </button>
      </div>

      <button className="app-sidebar__user-card" onClick={handleMyPageClick} type="button" title="마이페이지로 이동">
        <span className="app-sidebar__avatar" aria-hidden="true">
          {user?.nickname?.charAt(0) ?? 'S'}
        </span>
        <span className="app-sidebar__user-copy">
          <strong title={displayName}>{displayName}</strong>
          <small title={displayEmail}>{displayEmail}</small>
        </span>
      </button>

      <nav className="app-sidebar__nav" aria-label="주요 메뉴">
        <p className="app-sidebar__section-title">Main</p>
        {mainMenuItems.map((item) => (
          <NavLink
            className={({ isActive }) => (isActive ? 'app-sidebar__nav-link is-active' : 'app-sidebar__nav-link')}
            key={item.path}
            to={item.path}
            onClick={onNavigate}
          >
            <span className="app-sidebar__icon" aria-hidden="true">
              <SidebarIcon name={item.icon} />
            </span>
            <span>{item.label}</span>
          </NavLink>
        ))}
      </nav>

      <nav className="app-sidebar__nav" aria-label="연결 메뉴">
        <p className="app-sidebar__section-title">Connect</p>
        {connectMenuItems.map((item) => (
          <NavLink
            className={({ isActive }) => (isActive ? 'app-sidebar__nav-link is-active' : 'app-sidebar__nav-link')}
            key={item.path}
            to={item.path}
            onClick={onNavigate}
          >
            <span className="app-sidebar__icon" aria-hidden="true">
              <SidebarIcon name={item.icon} />
            </span>
            <span>{item.label}</span>
          </NavLink>
        ))}
      </nav>

      <div className="app-sidebar__footer">
        <button className="app-sidebar__logout" type="button" onClick={handleLogout}>
          로그아웃
        </button>
      </div>
    </aside>
  );
}
