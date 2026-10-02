import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { kakaoCallback } from '../api/authApi';
import '../styles/public-auth.css';
import { StatusMessage } from '../components/ui/StatusMessage';
import { LoginPage } from './LoginPage';
import { saveAuth } from '../auth/authStore';
import { consumeKakaoOAuthState } from '../auth/kakaoOAuthState';

export function KakaoCallbackPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [errorMessage, setErrorMessage] = useState('');
  const handledCallback = useRef(false);
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const preventDismiss = (event: Event) => event.preventDefault();
    const preventEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') event.preventDefault();
    };
    dialog.addEventListener('cancel', preventDismiss);
    dialog.addEventListener('keydown', preventEscape);
    dialog.showModal();
    dialog.focus();
    return () => {
      dialog.removeEventListener('cancel', preventDismiss);
      dialog.removeEventListener('keydown', preventEscape);
      dialog.close();
      document.body.style.overflow = previousOverflow;
    };
  }, []);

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
    <div className="figma-shell">
      <LoginPage backgroundOnly />
      <dialog
        ref={dialogRef}
        className="kakao-progress-modal"
        aria-labelledby="callback-title"
        aria-describedby="callback-description"
        tabIndex={-1}
      >
        {errorMessage ? (
          <>
            <h1 id="callback-title">로그인을 확인해주세요</h1>
            <div id="callback-description"><StatusMessage tone="error">{errorMessage}</StatusMessage></div>
            <Link className="ui-button ui-button--primary ui-button--md" to="/login">
              로그인으로 돌아가기
            </Link>
          </>
        ) : (
          <div role="status">
            <span className="auth-callback__spinner" aria-hidden="true" />
            <h1 id="callback-title">카카오 로그인 중이에요</h1>
            <p id="callback-description">잠시만 기다려주세요.</p>
          </div>
        )}
      </dialog>
    </div>
  );
}
