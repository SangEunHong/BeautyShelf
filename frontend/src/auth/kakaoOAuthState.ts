const KAKAO_OAUTH_STATE_KEY = 'beautyshelf.kakaoOAuthState';

export function saveKakaoOAuthState(state: string, storage: Storage = sessionStorage) {
  if (!state) {
    throw new Error('카카오 로그인 요청을 시작할 수 없습니다.');
  }
  storage.setItem(KAKAO_OAUTH_STATE_KEY, state);
}

export function clearKakaoOAuthState(storage: Storage = sessionStorage) {
  storage.removeItem(KAKAO_OAUTH_STATE_KEY);
}

export function consumeKakaoOAuthState(callbackState: string | null, storage: Storage = sessionStorage) {
  const expectedState = storage.getItem(KAKAO_OAUTH_STATE_KEY);
  storage.removeItem(KAKAO_OAUTH_STATE_KEY);
  return Boolean(callbackState && expectedState && callbackState === expectedState);
}
