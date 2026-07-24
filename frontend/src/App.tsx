import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { AdminRoute } from './auth/AdminRoute';
import { AdminLayout } from './components/admin/AdminLayout';
import { AppLayout } from './components/layout/AppLayout';
import { CategoriesPage } from './pages/CategoriesPage';
import { ChatbotPage } from './pages/ChatbotPage';
import { DashboardPage } from './pages/DashboardPage';
import { FindIdPage } from './pages/FindIdPage';
import { FindPasswordPage } from './pages/FindPasswordPage';
import { KakaoCallbackPage } from './pages/KakaoCallbackPage';
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
import { MyPage } from './pages/MyPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { ProductCreatePage } from './pages/ProductCreatePage';
import { ProductDetailPage } from './pages/ProductDetailPage';
import { ProductListPage } from './pages/ProductListPage';
import { ResetPasswordPage } from './pages/ResetPasswordPage';
import { SignupPage } from './pages/SignupPage';
import { StatisticsPage } from './pages/StatisticsPage';
import { TermsConsentPage } from './pages/TermsConsentPage';
import { AdminCategoriesPage } from './pages/AdminCategoriesPage';
import { AdminDashboardPage } from './pages/AdminDashboardPage';
import { AdminUserDetailPage } from './pages/AdminUserDetailPage';
import { AdminUsersPage } from './pages/AdminUsersPage';

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<LoginPage />} path="/login" />
        <Route element={<SignupPage />} path="/signup" />
        <Route element={<FindIdPage />} path="/find-id" />
        <Route element={<FindPasswordPage />} path="/find-password" />
        <Route element={<ResetPasswordPage />} path="/reset-password" />
        <Route element={<KakaoCallbackPage />} path="/auth/kakao/callback" />
        <Route element={<LandingPage />} path="/" />
        <Route element={<LandingPage />} path="/service-intro" />
        <Route element={<ProtectedRoute />}>
          <Route element={<TermsConsentPage />} path="/terms-consent" />
          <Route element={<AppLayout />}>
            <Route element={<DashboardPage />} path="/dashboard" />
            <Route element={<MyPage />} path="/mypage" />
            <Route element={<ProductListPage />} path="/products" />
            <Route element={<ProductCreatePage />} path="/products/new" />
            <Route element={<ProductDetailPage />} path="/products/:productId" />
            <Route element={<NotificationsPage />} path="/notifications" />
            <Route element={<StatisticsPage />} path="/statistics" />
            <Route element={<ChatbotPage />} path="/chatbot" />
            <Route element={<CategoriesPage />} path="/categories" />
          </Route>
          <Route element={<AdminRoute />}>
            <Route element={<AdminLayout />}>
              <Route element={<AdminDashboardPage />} path="/admin" />
              <Route element={<AdminUsersPage />} path="/admin/users" />
              <Route element={<AdminUserDetailPage />} path="/admin/users/:userId" />
              <Route element={<AdminCategoriesPage />} path="/admin/categories" />
            </Route>
          </Route>
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
