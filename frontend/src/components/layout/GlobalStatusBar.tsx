import { useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { getSavedUser, isAuthenticated } from '../../auth/authStore';

export function GlobalStatusBar() {
  const { pathname } = useLocation();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const navRef = useRef<HTMLElement>(null);
  const user = getSavedUser();
  const isAuthRoute =
    pathname === '/login' ||
    pathname === '/signup' ||
    pathname === '/find-id' ||
    pathname === '/find-password' ||
    pathname === '/reset-password' ||
    pathname === '/auth/kakao/callback';
  const signedIn = !isAuthRoute && Boolean(user) && isAuthenticated();
  const accountLink = signedIn ? '/mypage' : '/login';
  const accountLabel = signedIn ? '마이페이지' : '로그인';

  useEffect(() => {
    setMobileMenuOpen(false);
  }, [pathname]);

  useEffect(() => {
    if (!mobileMenuOpen) {
      return undefined;
    }

    const closeOnOutsideClick = (event: PointerEvent) => {
      if (!navRef.current?.contains(event.target as Node)) {
        setMobileMenuOpen(false);
      }
    };
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setMobileMenuOpen(false);
      }
    };

    document.addEventListener('pointerdown', closeOnOutsideClick);
    document.addEventListener('keydown', closeOnEscape);
    return () => {
      document.removeEventListener('pointerdown', closeOnOutsideClick);
      document.removeEventListener('keydown', closeOnEscape);
    };
  }, [mobileMenuOpen]);

  return (
    <nav ref={navRef} className="app-global-nav" aria-label="BeautyShelf navigation">
      <Link className="app-global-nav__brand" to="/">
        <span className="landing-window-dots" aria-hidden="true">
          <i />
          <i />
          <i />
        </span>
        <strong>BeautyShelf</strong>
      </Link>
      <button
        type="button"
        className="public-nav-toggle"
        aria-label={mobileMenuOpen ? '메뉴 닫기' : '메뉴 열기'}
        aria-expanded={mobileMenuOpen}
        aria-controls="global-mobile-menu"
        onClick={() => setMobileMenuOpen((open) => !open)}
      >
        <span />
        <span />
        <span />
      </button>
      <div
        id="global-mobile-menu"
        className={`app-global-nav__links${mobileMenuOpen ? ' is-open' : ''}`}
        onClick={() => setMobileMenuOpen(false)}
      >
        <Link to="/service-intro">서비스 소개</Link>
        <Link to="/dashboard">Dashboard</Link>
        <Link to="/products">Products</Link>
        <Link to="/products/new">Add Product</Link>
        <Link to="/chatbot">Kakao Bot</Link>
        <Link className="app-global-nav__pill" to={accountLink}>
          {accountLabel}
        </Link>
      </div>
    </nav>
  );
}
