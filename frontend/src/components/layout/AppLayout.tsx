import { useEffect, useState } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import { AppFooter } from './AppFooter';
import { Sidebar } from './Sidebar';
import { Topbar } from './Topbar';
import { NotificationProvider } from '../../notifications/NotificationContext';
import { ToastProvider } from '../../feedback/ToastContext';

export function AppLayout() {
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
    <ToastProvider>
    <NotificationProvider>
      <div className="app-shell-page figma-shell">
        <div className="app-layout">
          <button
            aria-label="메뉴 닫기"
            className={sidebarOpen ? 'app-sidebar-overlay is-open' : 'app-sidebar-overlay'}
            type="button"
            onClick={() => setSidebarOpen(false)}
          />
          <Sidebar isOpen={sidebarOpen} onNavigate={() => setSidebarOpen(false)} />
          <div className="app-layout__main">
            <Topbar isSidebarOpen={sidebarOpen} onMenuClick={() => setSidebarOpen((open) => !open)} />
            <div className="app-layout__content">
              <Outlet />
            </div>
          </div>
        </div>
        <AppFooter />
      </div>
    </NotificationProvider>
    </ToastProvider>
  );
}
