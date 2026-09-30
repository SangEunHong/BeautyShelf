import { useEffect, useState } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import { AppFooter } from '../layout/AppFooter';
import { AdminSidebar } from './AdminSidebar';
import { AdminTopbar } from './AdminTopbar';
import '../../styles/admin-layout.css';

export function AdminLayout() {
  const location = useLocation();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  useEffect(() => {
    setSidebarOpen(false);
  }, [location.pathname, location.search]);

  useEffect(() => {
    const desktopQuery = window.matchMedia('(min-width: 1024px)');
    function handleDesktopChange(event: MediaQueryListEvent) {
      if (event.matches) setSidebarOpen(false);
    }
    desktopQuery.addEventListener('change', handleDesktopChange);
    return () => desktopQuery.removeEventListener('change', handleDesktopChange);
  }, []);

  useEffect(() => {
    if (!sidebarOpen) return undefined;
    const previousBodyOverflow = document.body.style.overflow;
    const previousDocumentOverflow = document.documentElement.style.overflow;
    document.body.style.overflow = 'hidden';
    document.documentElement.style.overflow = 'hidden';

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') setSidebarOpen(false);
    }
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.body.style.overflow = previousBodyOverflow;
      document.documentElement.style.overflow = previousDocumentOverflow;
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [sidebarOpen]);

  return (
    <div className="app-shell-page admin-shell-page figma-shell">
      <div className="admin-layout">
        <button
          aria-label="메뉴 닫기"
          className={sidebarOpen ? 'admin-sidebar-overlay is-open' : 'admin-sidebar-overlay'}
          type="button"
          onClick={() => setSidebarOpen(false)}
        />
        <AdminSidebar isOpen={sidebarOpen} onNavigate={() => setSidebarOpen(false)} />
        <div className="admin-layout__main">
          <AdminTopbar isSidebarOpen={sidebarOpen} onMenuClick={() => setSidebarOpen((open) => !open)} />
          <main className="admin-layout__content"><Outlet /></main>
        </div>
      </div>
      <AppFooter />
    </div>
  );
}
