import { useEffect } from 'react';
import { Navigate, Outlet, useNavigate } from 'react-router-dom';
import { getSavedUser, isAuthenticated, logout } from './authStore';
import { Button } from '../components/ui/Button';

function InvalidAdminSession() {
  useEffect(() => {
    sessionStorage.setItem(
      'beautyshelf.authNotice',
      getSavedUser()?.status === 'SUSPENDED' ? '이용이 제한된 계정입니다.' : '로그인 정보를 다시 확인해 주세요.',
    );
    logout();
  }, []);

  return <Navigate replace to="/login" />;
}

function AdminAccessDenied() {
  const navigate = useNavigate();

  return (
    <main className="admin-access-denied">
      <section className="ui-card admin-access-denied__card" aria-labelledby="admin-access-denied-title">
        <p className="ui-eyebrow">ADMIN</p>
        <h1 id="admin-access-denied-title">접근 권한이 없습니다</h1>
        <p>관리자 계정으로 로그인해 주세요.</p>
        <Button onClick={() => navigate('/dashboard')} variant="secondary">사용자 대시보드로 이동</Button>
      </section>
    </main>
  );
}

export function AdminRoute() {
  const user = getSavedUser();

  if (!isAuthenticated() || !user) {
    return <Navigate replace to="/login" />;
  }

  if (user.status !== 'ACTIVE') {
    return <InvalidAdminSession />;
  }

  if (user.role !== 'ADMIN') {
    return <AdminAccessDenied />;
  }

  return <Outlet />;
}
