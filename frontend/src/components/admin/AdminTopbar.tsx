import { useLocation } from 'react-router-dom';
import { getSavedUser } from '../../auth/authStore';

type AdminTopbarProps = {
  isSidebarOpen: boolean;
  onMenuClick: () => void;
};

function resolveTitle(pathname: string) {
  if (pathname === '/admin') return '관리자 대시보드';
  if (pathname.startsWith('/admin/users/')) return '회원 상세';
  if (pathname === '/admin/users') return '회원 관리';
  if (pathname === '/admin/categories') return '카테고리 관리';
  return '관리자';
}

export function AdminTopbar({ isSidebarOpen, onMenuClick }: AdminTopbarProps) {
  const location = useLocation();
  const user = getSavedUser();
  const title = resolveTitle(location.pathname);

  return (
    <header className="admin-topbar">
      <div className="admin-topbar__leading">
        <button
          aria-controls="admin-sidebar-drawer"
          aria-expanded={isSidebarOpen}
          aria-label={isSidebarOpen ? '메뉴 닫기' : '메뉴 열기'}
          className="admin-topbar__menu-button"
          type="button"
          onClick={onMenuClick}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 7h16" /><path d="M4 12h16" /><path d="M4 17h16" /></svg>
        </button>
        <span className="admin-topbar__mobile-brand">BeautyShelf</span>
        <p>{title}</p>
      </div>
      <div className="admin-topbar__user" title={user?.email}>
        <span className="admin-topbar__user-badge">ADMIN</span>
        <strong>{user?.nickname ?? '관리자'}</strong>
      </div>
    </header>
  );
}
