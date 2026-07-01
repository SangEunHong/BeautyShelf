import { getApi, postApi } from './client';

export type LoginType = 'LOCAL' | 'KAKAO';

export type AuthUser = {
  id: number;
  email: string;
  nickname: string;
  loginType: LoginType;
  createdAt: string;
};

export type SignupRequest = {
  email: string;
  password: string;
  nickname: string;
};

export type LoginRequest = {
  email: string;
  password: string;
};

export type LoginResponse = {
  accessToken: string;
  tokenType: 'Bearer';
  user: AuthUser;
};

export type KakaoLoginUrlResponse = {
  authorizationUrl: string;
};

export type KakaoStatusResponse = {
  linked: boolean;
  providerUserId: string | null;
  email: string | null;
};

export function signup(request: SignupRequest) {
  return postApi<AuthUser, SignupRequest>('/api/auth/signup', request);
}

export function login(request: LoginRequest) {
  return postApi<LoginResponse, LoginRequest>('/api/auth/login', request);
}

export function getMe() {
  return getApi<AuthUser>('/api/auth/me');
}

export function getKakaoLoginUrl() {
  return getApi<KakaoLoginUrlResponse>('/api/auth/kakao/login');
}

export function kakaoCallback(code: string) {
  return getApi<LoginResponse>(`/api/auth/kakao/callback?code=${encodeURIComponent(code)}`);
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
