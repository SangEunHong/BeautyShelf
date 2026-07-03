import { NavLink, useNavigate } from 'react-router-dom';
import { getSavedUser, logout } from '../../auth/authStore';

const mainMenuItems = [
  { label: '대시보드', path: '/dashboard', icon: '⌂' },
  { label: '내 화장품', path: '/products', icon: '✦' },
  { label: '제품 등록', path: '/products/new', icon: '+' },
  { label: '알림', path: '/notifications', icon: '!' },
  { label: '통계', path: '/statistics', icon: '⌁' },
];

const connectMenuItems = [{ label: '챗봇 연결', path: '/chatbot', icon: '◌' }];

export function Sidebar() {
  const navigate = useNavigate();
  const user = getSavedUser();

  function handleLogout() {
    logout();
    navigate('/login', { replace: true });
  }

  return (
    <aside className="app-sidebar" aria-label="BeautyShelf navigation">
      <div className="app-sidebar__top">
        <NavLink className="app-sidebar__brand" to="/dashboard">
          BeautyShelf
        </NavLink>
      </div>

      <button className="app-sidebar__user-card" type="button" disabled title="마이페이지는 이후 단계에서 연결 예정입니다.">
        <span className="app-sidebar__avatar" aria-hidden="true">
          {user?.nickname?.charAt(0) ?? 'S'}
        </span>
        <span>
          <strong>{user?.nickname ? `${user.nickname}님의 Shelf` : '나의 Shelf'}</strong>
          <small>{user?.email ?? 'BeautyShelf account'}</small>
        </span>
      </button>

      <nav className="app-sidebar__nav" aria-label="주요 메뉴">
        <p className="app-sidebar__section-title">Main</p>
        {mainMenuItems.map((item) => (
          <NavLink
            className={({ isActive }) => (isActive ? 'app-sidebar__nav-link is-active' : 'app-sidebar__nav-link')}
            key={item.path}
            to={item.path}
          >
            <span className="app-sidebar__icon" aria-hidden="true">
              {item.icon}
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
          >
            <span className="app-sidebar__icon" aria-hidden="true">
              {item.icon}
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
