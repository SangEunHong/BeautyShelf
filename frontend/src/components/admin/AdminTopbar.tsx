import { useLocation } from 'react-router-dom';
import { getSavedUser } from '../../auth/authStore';
import { AppIcon } from '../ui/AppIcon';

type AdminTopbarProps = {
  isSidebarOpen: boolean;
  onMenuClick: () => void;
};

function resolveTitle(pathname: string) {
  if (pathname === '/admin') return '관리자 대시보드';
  if (pathname.startsWith('/admin/users/')) return '회원 상세';
  if (pathname === '/admin/users') return '회원 관리';
  if (pathname === '/admin/products') return '제품 현황';
  if (pathname === '/admin/categories') return '카테고리 관리';
  if (pathname === '/admin/notifications') return '알림 현황';
  if (pathname === '/admin/activity-logs') return '관리자 활동 로그';
  if (pathname === '/admin/ocr-monitoring') return 'OCR 모니터링';
  return '관리자';
}

export function AdminTopbar({ isSidebarOpen, onMenuClick }: AdminTopbarProps) {
  const location = useLocation();
  const user = getSavedUser();
  const title = resolveTitle(location.pathname);
  const today = new Intl.DateTimeFormat('ko-KR', { year: 'numeric', month: 'long', day: 'numeric' }).format(new Date());
  const adminName = user?.nickname ?? '관리자';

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
          <AppIcon name="menu" />
        </button>
        <span className="admin-topbar__mobile-brand">BeautyShelf</span>
        <p>{title}</p>
      </div>
      <div className="admin-topbar__user" title={user?.email}>
        <time className="admin-topbar__date" dateTime={new Date().toISOString().slice(0, 10)}>{today}</time>
        <span className="admin-topbar__user-avatar" aria-hidden="true">{adminName.charAt(0)}</span>
        <strong>{adminName}</strong>
      </div>
    </header>
  );
}
