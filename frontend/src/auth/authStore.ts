import { AuthUser } from '../api/authApi';
import { clearAccessToken, getAccessToken, setAccessToken } from '../api/client';

const USER_KEY = 'beautyshelf.user';

export function saveAuth(accessToken: string, user: AuthUser) {
  setAccessToken(accessToken);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function getSavedUser(): AuthUser | null {
  const value = localStorage.getItem(USER_KEY);
  if (!value) {
    return null;
  }

  try {
    return JSON.parse(value) as AuthUser;
  } catch {
    return null;
  }
}

export function updateSavedUser(user: AuthUser) {
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function isAuthenticated() {
  return Boolean(getAccessToken());
}

export function isTermsConsentRequired() {
  const user = getSavedUser();
  if (!user) {
    return false;
  }

  return user.termsRequired || user.termsAgreed !== true || user.privacyAgreed !== true;
}

export function logout() {
  clearAccessToken();
  localStorage.removeItem(USER_KEY);
}
