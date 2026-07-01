import { Navigate, Outlet } from 'react-router-dom';
import { isAuthenticated } from './authStore';

export function ProtectedRoute() {
  if (!isAuthenticated()) {
    return <Navigate replace to="/login" />;
  }

  return <Outlet />;
}
