import { NavLink, useNavigate } from 'react-router-dom';
import { getSavedUser, revokeAndLogout } from '../../auth/authStore';
import { AppIcon, AppIconName } from '../ui/AppIcon';

type AdminSidebarProps = {
  isOpen: boolean;
  onNavigate: () => void;
};

type AdminIconName = 'home' | 'user' | 'grid' | 'tag' | 'bellRing' | 'info' | 'chart';

const menuGroups: { label: string; items: { label: string; path: string; icon: AdminIconName }[] }[] = [
  { label: '개요', items: [{ label: '대시보드', path: '/admin', icon: 'home' }] },
  { label: '관리', items: [{ label: '회원 관리', path: '/admin/users', icon: 'user' }, { label: '제품 현황', path: '/admin/products', icon: 'grid' }, { label: '카테고리 관리', path: '/admin/categories', icon: 'tag' }] },
  { label: '시스템', items: [{ label: '알림 현황', path: '/admin/notifications', icon: 'bellRing' }, { label: '관리자 활동 로그', path: '/admin/activity-logs', icon: 'info' }, { label: 'OCR 모니터링', path: '/admin/ocr-monitoring', icon: 'chart' }] },
];

function AdminSidebarIcon({ name }: { name: AdminIconName }) {
  return <AppIcon name={name as AppIconName} />;
}

export function AdminSidebar({ isOpen, onNavigate }: AdminSidebarProps) {
  const navigate = useNavigate();
  const user = getSavedUser();
  const displayName = user?.nickname ?? '관리자';
  const displayEmail = user?.email ?? 'BeautyShelf administrator';

  async function handleLogout() {
    const revoked = await revokeAndLogout();
    if (!revoked) {
      sessionStorage.setItem('beautyshelf.authNotice', '이 기기에서는 로그아웃했지만 다른 기기의 로그인 종료 여부를 확인하지 못했습니다. 다시 시도해주세요.');
    }
    onNavigate();
    navigate('/login', { replace: true });
  }

  return (
    <aside className={isOpen ? 'admin-sidebar is-open' : 'admin-sidebar'} id="admin-sidebar-drawer" aria-label="관리자 메뉴">
      <div className="admin-sidebar__top">
        <NavLink className="admin-sidebar__brand" to="/admin" onClick={onNavigate}>Admin<small>BeautyShelf 관리자</small></NavLink>
        <button aria-label="메뉴 닫기" className="admin-sidebar__drawer-close" type="button" onClick={onNavigate}>
          <AppIcon name="close" />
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
        {menuGroups.map((group) => <div className="admin-sidebar__nav-group" key={group.label}><p className="admin-sidebar__section-title">{group.label}</p>{group.items.map((item) => <NavLink className={({ isActive }) => (isActive ? 'admin-sidebar__nav-link is-active' : 'admin-sidebar__nav-link')} end={item.path === '/admin'} key={item.path} to={item.path} onClick={onNavigate}><span className="admin-sidebar__icon"><AdminSidebarIcon name={item.icon} /></span><span>{item.label}</span></NavLink>)}</div>)}
      </nav>

      <div className="admin-sidebar__footer">
        <button className="admin-sidebar__logout" type="button" onClick={handleLogout}>로그아웃</button>
      </div>
    </aside>
  );
}
