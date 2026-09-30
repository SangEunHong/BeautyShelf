import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { kakaoCallback } from '../api/authApi';
import '../styles/public-auth.css';
import { StatusMessage } from '../components/ui/StatusMessage';
import { saveAuth } from '../auth/authStore';
import { consumeKakaoOAuthState } from '../auth/kakaoOAuthState';

export function KakaoCallbackPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [errorMessage, setErrorMessage] = useState('');
  const handledCallback = useRef(false);

  useEffect(() => {
    if (handledCallback.current) {
      return;
    }
    handledCallback.current = true;

    const callbackStates = searchParams.getAll('state');
    let stateValid = false;
    try {
      stateValid = consumeKakaoOAuthState(callbackStates.length === 1 ? callbackStates[0] : null);
    } catch {
      // If session storage is unavailable, never exchange the authorization code.
    }
    if (!stateValid) {
      setErrorMessage('카카오 로그인 요청을 확인할 수 없습니다. 다시 로그인해주세요.');
      return;
    }

    const code = searchParams.get('code');
    const oauthError = searchParams.get('error');

    if (oauthError) {
      setErrorMessage('카카오 로그인이 취소되었거나 실패했습니다.');
      return;
    }

    if (!code) {
      setErrorMessage('카카오 인증 코드가 없습니다.');
      return;
    }

    kakaoCallback(code)
      .then((response) => {
        if (response.status === 'ACCOUNT_LINK_REQUIRED') {
          navigate('/auth/kakao/account-link', {
            replace: true,
            state: { linkAttemptToken: response.linkAttemptToken, maskedEmail: response.maskedEmail },
          });
          return;
        }
        saveAuth(response.login.accessToken, response.login.user);
        const defaultPath = response.login.user.role === 'ADMIN' ? '/admin' : '/dashboard';
        navigate(response.login.user.termsRequired ? '/terms-consent' : defaultPath, { replace: true });
      })
      .catch((error) => {
        setErrorMessage(error instanceof Error ? error.message : '카카오 로그인에 실패했습니다.');
      });
  }, [navigate, searchParams]);

  return (
    <main className="public-auth auth-callback figma-shell">
      <section className="auth-callback__card" aria-labelledby="callback-title">
        <p className="eyebrow">BeautyShelf</p>
        <h1 id="callback-title">카카오 로그인</h1>
        {errorMessage ? (
          <>
            <StatusMessage tone="error">{errorMessage}</StatusMessage>
            <Link className="button-link" to="/login">
              로그인으로 돌아가기
            </Link>
          </>
        ) : (
          <div className="auth-callback__pending" role="status">
            <span className="auth-callback__spinner" aria-hidden="true" />
            <p>카카오 계정으로 로그인 중입니다.</p>
          </div>
        )}
      </section>
    </main>
  );
}
