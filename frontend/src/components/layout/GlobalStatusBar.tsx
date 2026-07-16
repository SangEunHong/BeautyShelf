import { Link, useLocation } from 'react-router-dom';
import { getSavedUser, isAuthenticated } from '../../auth/authStore';

export function GlobalStatusBar() {
  const { pathname } = useLocation();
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

  return (
    <nav className="app-global-nav" aria-label="BeautyShelf navigation">
      <Link className="app-global-nav__brand" to="/">
        <span className="landing-window-dots" aria-hidden="true">
          <i />
          <i />
          <i />
        </span>
        <strong>BeautyShelf</strong>
      </Link>
      <div className="app-global-nav__links">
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
