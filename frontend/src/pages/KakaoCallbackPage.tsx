import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { kakaoCallback } from '../api/authApi';
import { saveAuth } from '../auth/authStore';

export function KakaoCallbackPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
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
        saveAuth(response.accessToken, response.user);
        const defaultPath = response.user.role === 'ADMIN' ? '/admin' : '/dashboard';
        navigate(response.user.termsRequired ? '/terms-consent' : defaultPath, { replace: true });
      })
      .catch((error) => {
        setErrorMessage(error instanceof Error ? error.message : '카카오 로그인에 실패했습니다.');
      });
  }, [navigate, searchParams]);

  return (
    <main className="auth-page">
      <section className="auth-form">
        <p className="eyebrow">BeautyShelf</p>
        <h1>카카오 로그인</h1>
        {errorMessage ? (
          <>
            <p className="status error">{errorMessage}</p>
            <Link className="button-link" to="/login">
              로그인으로 돌아가기
            </Link>
          </>
        ) : (
          <p className="muted">카카오 계정으로 로그인 중입니다.</p>
        )}
      </section>
    </main>
  );
}
