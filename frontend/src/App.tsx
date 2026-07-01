import { BrowserRouter, Link, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { getSavedUser, isAuthenticated, logout } from './auth/authStore';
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

export default function App() {
  const user = getSavedUser();

  function handleLogout() {
    logout();
    window.location.href = '/login';
  }

  return (
    <BrowserRouter>
      <header className="top-nav">
        <Link className="brand-link" to="/">
          BeautyShelf
        </Link>
        <nav>
          {isAuthenticated() && user ? (
            <>
              <Link to="/">Dashboard</Link>
              <Link to="/products">Products</Link>
              <Link to="/notifications">Notifications</Link>
              <Link to="/statistics">Statistics</Link>
              <Link to="/chatbot">Chatbot</Link>
              <Link to="/categories">Categories</Link>
              <span>{user.nickname}</span>
              <button type="button" onClick={handleLogout}>
                Logout
              </button>
            </>
          ) : (
            <>
              <Link to="/login">Login</Link>
              <Link to="/signup">Sign up</Link>
            </>
          )}
        </nav>
      </header>
      <Routes>
        <Route element={<LoginPage />} path="/login" />
        <Route element={<SignupPage />} path="/signup" />
        <Route element={<KakaoCallbackPage />} path="/auth/kakao/callback" />
        <Route element={<ProtectedRoute />}>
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
      </Routes>
    </BrowserRouter>
  );
}
