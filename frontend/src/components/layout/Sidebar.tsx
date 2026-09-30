import { NavLink, useNavigate } from 'react-router-dom';
import { getSavedUser, revokeAndLogout } from '../../auth/authStore';
import { useNotifications } from '../../notifications/NotificationContext';
import { AppIcon, AppIconName } from '../ui/AppIcon';

type SidebarIconName = 'info' | 'home' | 'grid' | 'plus' | 'bellRing' | 'chart' | 'chat';

type SidebarProps = {
  isOpen: boolean;
  onNavigate: () => void;
};

const mainMenuItems: { label: string; path: string; icon: SidebarIconName }[] = [
  { label: '서비스 소개', path: '/service-intro', icon: 'info' },
  { label: '대시보드', path: '/dashboard', icon: 'home' },
  { label: '내 화장품', path: '/products', icon: 'grid' },
  { label: '제품 등록', path: '/products/new', icon: 'plus' },
  { label: '알림', path: '/notifications', icon: 'bellRing' },
  { label: '통계', path: '/statistics', icon: 'chart' },
];

const connectMenuItems: { label: string; path: string; icon: SidebarIconName }[] = [
  { label: '챗봇 연결', path: '/chatbot', icon: 'chat' },
];

function SidebarIcon({ name }: { name: SidebarIconName }) {
  return <AppIcon name={name as AppIconName} />;
}

export function Sidebar({ isOpen, onNavigate }: SidebarProps) {
  const navigate = useNavigate();
  const user = getSavedUser();
  const { resetNotifications, unreadCount } = useNotifications();
  const displayName = user?.nickname ? `${user.nickname}님의 Shelf` : '나의 Shelf';
  const displayEmail = user?.email ?? 'BeautyShelf account';

  async function handleLogout() {
    const revoked = await revokeAndLogout();
    if (!revoked) {
      sessionStorage.setItem('beautyshelf.authNotice', '이 기기에서는 로그아웃했지만 다른 기기의 로그인 종료 여부를 확인하지 못했습니다. 다시 시도해주세요.');
    }
    resetNotifications();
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
          <small>화장품 유통기한 관리</small>
        </NavLink>
        <button className="app-sidebar__drawer-close" aria-label="메뉴 닫기" type="button" onClick={onNavigate}>
          <AppIcon name="close" />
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
            end={item.path === '/products'}
            to={item.path}
            onClick={onNavigate}
          >
            <span className="app-sidebar__icon" aria-hidden="true">
              <SidebarIcon name={item.icon} />
            </span>
            <span>{item.label}</span>
            {item.path === '/notifications' && unreadCount > 0 && (
              <span className="app-sidebar__unread">{unreadCount > 99 ? '99+' : unreadCount}</span>
            )}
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
