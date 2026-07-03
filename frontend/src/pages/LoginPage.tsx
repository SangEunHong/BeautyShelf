import { FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { getKakaoLoginUrl, login } from '../api/authApi';
import { saveAuth } from '../auth/authStore';
import { AuthLayout } from '../components/auth/AuthLayout';

export function LoginPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setErrorMessage('');

    try {
      const response = await login({ email, password });
      saveAuth(response.accessToken, response.user);
      navigate('/');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '로그인에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleKakaoLogin() {
    setErrorMessage('');

    try {
      const response = await getKakaoLoginUrl();
      window.location.href = response.authorizationUrl;
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '카카오 로그인 URL을 가져오지 못했습니다.');
    }
  }

  return (
    <AuthLayout
      eyebrow="Fresh beauty inventory"
      title="True to your beauty routine."
      description="내 화장품 선반의 D-day, 개봉 후 사용기한, 임박 알림을 로그인 후 바로 확인하세요."
    >
      <form className="auth-form auth-form--modern" onSubmit={handleSubmit}>
        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>로그인</h1>
          <p>이메일로 로그인하거나 카카오 계정으로 계속 진행하세요.</p>
        </div>

        <label>
          이메일
          <input
            autoComplete="email"
            onChange={(event) => setEmail(event.target.value)}
            required
            type="email"
            value={email}
          />
        </label>

        <label>
          비밀번호
          <span className="password-field">
            <input
              autoComplete="current-password"
              onChange={(event) => setPassword(event.target.value)}
              required
              type={showPassword ? 'text' : 'password'}
              value={password}
            />
            <button
              aria-label={showPassword ? '비밀번호 숨기기' : '비밀번호 보기'}
              className="password-toggle"
              onClick={() => setShowPassword((current) => !current)}
              type="button"
            >
              {showPassword ? '◉' : '◌'}
            </button>
          </span>
        </label>

        {errorMessage && <p className="status error">{errorMessage}</p>}

        <button disabled={submitting} type="submit">
          {submitting ? '로그인 중' : '로그인'}
        </button>

        <button className="kakao-login-button" onClick={handleKakaoLogin} type="button">
          카카오로 로그인
        </button>

        <p className="auth-link">
          계정이 없다면 <Link to="/signup">회원가입</Link>
        </p>
      </form>
    </AuthLayout>
  );
}
