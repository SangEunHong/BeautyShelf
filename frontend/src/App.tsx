import { BrowserRouter, Link, Route, Routes, useLocation } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { AppLayout } from './components/layout/AppLayout';
import { CategoriesPage } from './pages/CategoriesPage';
import { ChatbotPage } from './pages/ChatbotPage';
import { DashboardPage } from './pages/DashboardPage';
import { KakaoCallbackPage } from './pages/KakaoCallbackPage';
import { LoginPage } from './pages/LoginPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { ProductCreatePage } from './pages/ProductCreatePage';
import { ProductDetailPage } from './pages/ProductDetailPage';
import { ProductListPage } from './pages/ProductListPage';
import { SignupPage } from './pages/SignupPage';
import { StatisticsPage } from './pages/StatisticsPage';

function PublicHeader() {
  const { pathname } = useLocation();
  const isPublicRoute = pathname === '/login' || pathname === '/signup' || pathname === '/auth/kakao/callback';

  if (!isPublicRoute) {
    return null;
  }

  return (
    <header className="top-nav">
      <Link className="brand-link" to="/login">
        BeautyShelf
      </Link>
      <nav>
        <Link to="/login">Login</Link>
        <Link to="/signup">Sign up</Link>
      </nav>
    </header>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <PublicHeader />
      <Routes>
        <Route element={<LoginPage />} path="/login" />
        <Route element={<SignupPage />} path="/signup" />
        <Route element={<KakaoCallbackPage />} path="/auth/kakao/callback" />
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route element={<DashboardPage />} path="/" />
            <Route element={<DashboardPage />} path="/dashboard" />
            <Route element={<ProductListPage />} path="/products" />
            <Route element={<ProductCreatePage />} path="/products/new" />
            <Route element={<ProductDetailPage />} path="/products/:productId" />
            <Route element={<NotificationsPage />} path="/notifications" />
            <Route element={<StatisticsPage />} path="/statistics" />
            <Route element={<ChatbotPage />} path="/chatbot" />
            <Route element={<CategoriesPage />} path="/categories" />
          </Route>
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
