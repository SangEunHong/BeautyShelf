import { getApi, postApi, postPublicApi } from './client';

export type LoginType = 'LOCAL' | 'KAKAO';
export type UserRole = 'USER' | 'ADMIN';
export type UserStatus = 'ACTIVE' | 'SUSPENDED' | 'WITHDRAWN';

export type AuthUser = {
  id: number;
  email: string;
  nickname: string;
  loginType: LoginType;
  role: UserRole;
  status: UserStatus;
  termsAgreed: boolean;
  privacyAgreed: boolean;
  marketingAgreed: boolean;
  termsRequired: boolean;
  createdAt: string;
};

export type SignupRequest = {
  email: string;
  password: string;
  name: string;
  gender: 'MALE' | 'FEMALE';
  nickname: string;
  termsAgreed: boolean;
  privacyAgreed: boolean;
  marketingAgreed: boolean;
};

export type EmailVerificationResponse = {
  verified: boolean;
  message: string;
};

export type LoginRequest = {
  email: string;
  password: string;
};

export type TermsAgreementRequest = {
  termsAgreed: boolean;
  privacyAgreed: boolean;
  marketingAgreed: boolean;
};

export type LoginResponse = {
  accessToken: string;
  tokenType: 'Bearer';
  user: AuthUser;
};

export type KakaoLoginUrlResponse = {
  authorizationUrl: string;
  state: string;
};

export type KakaoCallbackResponse =
  | { status: 'AUTHENTICATED'; login: LoginResponse; linkAttemptToken: null; maskedEmail: null }
  | { status: 'ACCOUNT_LINK_REQUIRED'; login: null; linkAttemptToken: string; maskedEmail: string };

export type KakaoStatusResponse = {
  linked: boolean;
  providerUserId: string | null;
  email: string | null;
};

export function signup(request: SignupRequest) {
  return postPublicApi<AuthUser, SignupRequest>('/api/auth/signup', request);
}

export function checkNickname(nickname: string) {
  return getApi<{ available: boolean }>(`/api/auth/check-nickname?nickname=${encodeURIComponent(nickname)}`);
}

export function sendSignupEmailVerification(email: string) {
  return postPublicApi<EmailVerificationResponse, { email: string }>('/api/auth/email-verification/send', { email });
}

export function verifySignupEmailVerification(email: string, code: string) {
  return postPublicApi<EmailVerificationResponse, { email: string; code: string }>('/api/auth/email-verification/verify', {
    email,
    code,
  });
}

export function login(request: LoginRequest) {
  return postPublicApi<LoginResponse, LoginRequest>('/api/auth/login', request);
}

export function revokeSession(signal: AbortSignal) {
  return postApi<void, Record<string, never>>('/api/auth/logout', {}, {
    skipUnauthorizedRedirect: true,
    signal,
  });
}

export function getMe() {
  return getApi<AuthUser>('/api/auth/me');
}

export function agreeTerms(request: TermsAgreementRequest) {
  return postApi<AuthUser, TermsAgreementRequest>('/api/auth/me/terms-agreement', request);
}

export function getKakaoLoginUrl() {
  return getApi<KakaoLoginUrlResponse>('/api/auth/kakao/login');
}

export function kakaoCallback(code: string) {
  return getApi<KakaoCallbackResponse>(`/api/auth/kakao/callback?code=${encodeURIComponent(code)}`);
}

export function sendKakaoAccountLinkCode(linkAttemptToken: string) {
  return postPublicApi<EmailVerificationResponse, { linkAttemptToken: string }>(
    '/api/auth/kakao/account-link/code/send', { linkAttemptToken },
  );
}

export function verifyKakaoAccountLinkCode(linkAttemptToken: string, code: string) {
  return postPublicApi<EmailVerificationResponse, { linkAttemptToken: string; code: string }>(
    '/api/auth/kakao/account-link/code/verify', { linkAttemptToken, code },
  );
}

export function completeKakaoAccountLink(linkAttemptToken: string) {
  return postPublicApi<LoginResponse, { linkAttemptToken: string }>(
    '/api/auth/kakao/account-link/complete', { linkAttemptToken },
  );
}

export function linkKakao(code: string) {
  return postApi<KakaoStatusResponse, { code: string }>('/api/auth/kakao/link', { code });
}

export function unlinkKakao() {
  return postApi<void, Record<string, never>>('/api/auth/kakao/unlink', {});
}

export function getKakaoStatus() {
  return getApi<KakaoStatusResponse>('/api/auth/kakao/status');
}
