import { NavLink, useNavigate } from 'react-router-dom';
import { getSavedUser, logout } from '../../auth/authStore';

type AdminSidebarProps = {
  isOpen: boolean;
  onNavigate: () => void;
};

type AdminIconName = 'dashboard' | 'users' | 'categories';

const menuItems: { label: string; path: string; icon: AdminIconName }[] = [
  { label: '대시보드', path: '/admin', icon: 'dashboard' },
  { label: '회원 관리', path: '/admin/users', icon: 'users' },
  { label: '카테고리 관리', path: '/admin/categories', icon: 'categories' },
];

function AdminSidebarIcon({ name }: { name: AdminIconName }) {
  if (name === 'dashboard') {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12 12 5l8 7v7H4z" /><path d="M9 19v-5h6v5" /></svg>;
  }
  if (name === 'users') {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="9" cy="8" r="3" /><path d="M3.5 19c.7-3.1 2.5-4.7 5.5-4.7s4.8 1.6 5.5 4.7" /><path d="M16 7h4" /><path d="M18 5v4" /></svg>;
  }
  return <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 5.5h14v5H5z" /><path d="M5 13.5h14v5H5z" /><path d="M8 8h.01M8 16h.01" /></svg>;
}

export function AdminSidebar({ isOpen, onNavigate }: AdminSidebarProps) {
  const navigate = useNavigate();
  const user = getSavedUser();
  const displayName = user?.nickname ?? '관리자';
  const displayEmail = user?.email ?? 'BeautyShelf administrator';

  function handleLogout() {
    logout();
    onNavigate();
    navigate('/login', { replace: true });
  }

  return (
    <aside className={isOpen ? 'admin-sidebar is-open' : 'admin-sidebar'} id="admin-sidebar-drawer" aria-label="관리자 메뉴">
      <div className="admin-sidebar__top">
        <NavLink className="admin-sidebar__brand" to="/admin" onClick={onNavigate}>BeautyShelf</NavLink>
        <button aria-label="메뉴 닫기" className="admin-sidebar__drawer-close" type="button" onClick={onNavigate}>
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 6 12 12" /><path d="m18 6-12 12" /></svg>
        </button>
      </div>

      <div className="admin-sidebar__user-card">
        <span className="admin-sidebar__avatar" aria-hidden="true">{displayName.charAt(0)}</span>
        <span className="admin-sidebar__user-copy">
          <strong title={displayName}>{displayName}</strong>
          <small title={displayEmail}>{displayEmail}</small>
        </span>
        <span className="admin-sidebar__badge">ADMIN</span>
      </div>

      <nav className="admin-sidebar__nav" aria-label="관리자 주요 메뉴">
        <p className="admin-sidebar__section-title">Management</p>
        {menuItems.map((item) => (
          <NavLink
            className={({ isActive }) => (isActive ? 'admin-sidebar__nav-link is-active' : 'admin-sidebar__nav-link')}
            end={item.path === '/admin'}
            key={item.path}
            to={item.path}
            onClick={onNavigate}
          >
            <span className="admin-sidebar__icon"><AdminSidebarIcon name={item.icon} /></span>
            <span>{item.label}</span>
          </NavLink>
        ))}
      </nav>

      <div className="admin-sidebar__footer">
        <button className="admin-sidebar__logout" type="button" onClick={handleLogout}>로그아웃</button>
      </div>
    </aside>
  );
}
