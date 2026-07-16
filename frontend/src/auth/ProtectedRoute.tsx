import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { isAuthenticated, isTermsConsentRequired } from './authStore';

export function ProtectedRoute() {
  const location = useLocation();

  if (!isAuthenticated()) {
    return <Navigate replace to="/login" />;
  }

  if (isTermsConsentRequired() && location.pathname !== '/terms-consent') {
    return <Navigate replace state={{ from: location }} to="/terms-consent" />;
  }

  return <Outlet />;
}
