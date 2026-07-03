import { FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { getKakaoLoginUrl, signup } from '../api/authApi';
import { AuthLayout } from '../components/auth/AuthLayout';

export function SignupPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [nickname, setNickname] = useState('');
  const [password, setPassword] = useState('');
  const [passwordConfirm, setPasswordConfirm] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showPasswordConfirm, setShowPasswordConfirm] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setErrorMessage('');

    if (password !== passwordConfirm) {
      setErrorMessage('비밀번호 확인이 일치하지 않습니다.');
      setSubmitting(false);
      return;
    }

    try {
      await signup({ email, nickname, password });
      navigate('/login');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '회원가입에 실패했습니다.');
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
      eyebrow="Start your shelf"
      title="A cleaner shelf starts here."
      description="제품 등록부터 개별 ProductUnit 기한 관리, 알림과 카카오톡 조회까지 한 흐름으로 이어집니다."
    >
      <form className="auth-form auth-form--modern" onSubmit={handleSubmit}>
        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>회원가입</h1>
          <p>BeautyShelf 계정을 만들고 보유 제품을 관리해보세요.</p>
        </div>

        <label>
          닉네임
          <input
            autoComplete="nickname"
            onChange={(event) => setNickname(event.target.value)}
            required
            type="text"
            value={nickname}
          />
        </label>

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
              autoComplete="new-password"
              minLength={8}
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

        <label>
          비밀번호 확인
          <span className="password-field">
            <input
              autoComplete="new-password"
              minLength={8}
              onChange={(event) => setPasswordConfirm(event.target.value)}
              required
              type={showPasswordConfirm ? 'text' : 'password'}
              value={passwordConfirm}
            />
            <button
              aria-label={showPasswordConfirm ? '비밀번호 확인 숨기기' : '비밀번호 확인 보기'}
              className="password-toggle"
              onClick={() => setShowPasswordConfirm((current) => !current)}
              type="button"
            >
              {showPasswordConfirm ? '◉' : '◌'}
            </button>
          </span>
        </label>

        {errorMessage && <p className="status error">{errorMessage}</p>}

        <button disabled={submitting} type="submit">
          {submitting ? '가입 중' : '회원가입'}
        </button>

        <button className="kakao-login-button" onClick={handleKakaoLogin} type="button">
          카카오로 시작하기
        </button>

        <p className="auth-link">
          이미 계정이 있다면 <Link to="/login">로그인</Link>
        </p>
      </form>
    </AuthLayout>
  );
}
