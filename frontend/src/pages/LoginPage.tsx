import { FormEvent, useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { getKakaoLoginUrl, login } from '../api/authApi';
import { saveAuth } from '../auth/authStore';
import { clearKakaoOAuthState, saveKakaoOAuthState } from '../auth/kakaoOAuthState';
import '../styles/public-auth.css';
import { Button } from '../components/ui/Button';
import { AuthLayout } from '../components/auth/AuthLayout';
import { PasswordVisibilityIcon } from '../components/auth/PasswordVisibilityIcon';
import { StatusMessage } from '../components/ui/StatusMessage';

type LoginFormErrors = Partial<Record<'email' | 'password', string>>;

function validateLoginForm(email: string, password: string) {
  const errors: LoginFormErrors = {};
  const trimmedEmail = email.trim();

  if (!trimmedEmail) {
    errors.email = '이메일을 입력해주세요.';
  } else if (!trimmedEmail.includes('@')) {
    errors.email = '이메일 주소에 @를 넣어주세요.';
  }

  if (!password) {
    errors.password = '비밀번호를 입력해주세요.';
  }

  return errors;
}

export function LoginPage({ backgroundOnly = false }: { backgroundOnly?: boolean }) {
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [fieldErrors, setFieldErrors] = useState<LoginFormErrors>({});
  const [submitting, setSubmitting] = useState(false);
  const [authNotice, setAuthNotice] = useState('');
  const notice = typeof location.state === 'object'
    && location.state !== null
    && 'notice' in location.state
    && typeof location.state.notice === 'string'
    ? location.state.notice
    : '';

  useEffect(() => {
    // The callback reuses this page only as an inert modal backdrop.
    if (backgroundOnly) return;
    const storedNotice = sessionStorage.getItem('beautyshelf.authNotice');
    if (storedNotice) {
      setAuthNotice(storedNotice);
      sessionStorage.removeItem('beautyshelf.authNotice');
    }
  }, [backgroundOnly]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage('');

    const nextErrors = validateLoginForm(email, password);
    setFieldErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) {
      return;
    }

    setSubmitting(true);

    try {
      const response = await login({ email: email.trim(), password });
      saveAuth(response.accessToken, response.user);
      const defaultPath = response.user.role === 'ADMIN' ? '/admin' : '/dashboard';
      navigate(response.user.termsRequired ? '/terms-consent' : defaultPath, { replace: true });
    } catch {
      setErrorMessage('이메일이나 비밀번호가 잘못되었습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleKakaoLogin() {
    setErrorMessage('');

    try {
      clearKakaoOAuthState();
      const response = await getKakaoLoginUrl();
      saveKakaoOAuthState(response.state);
      window.location.href = response.authorizationUrl;
    } catch (error) {
      try {
        clearKakaoOAuthState();
      } catch {
        // Browser storage may be unavailable; login remains blocked.
      }
      setErrorMessage(error instanceof Error ? error.message : '카카오 로그인 URL을 가져오지 못했습니다.');
    }
  }

  return (
    <div className="public-auth public-auth--entry figma-shell">
    <AuthLayout
      eyebrow="Fresh beauty inventory"
      title="True to your beauty routine."
      description="내 화장품 선반의 D-day, 개봉 후 사용기한, 임박 알림을 로그인 후 바로 확인하세요."
      standalone
    >
      <form className="auth-form auth-form--modern auth-form--login" noValidate onSubmit={handleSubmit}>
        <div className="auth-mode-switch" aria-label="로그인 회원가입 전환">
          <Link className="is-active" to="/login">
            로그인
          </Link>
          <Link to="/signup">회원가입</Link>
        </div>

        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>로그인</h1>
          <p>이메일로 로그인하거나 카카오 계정으로 계속 진행하세요.</p>
        </div>

        {notice && <StatusMessage tone="success">{notice}</StatusMessage>}
        {authNotice && <StatusMessage tone="warning">{authNotice}</StatusMessage>}

        <label>
          이메일
          <input
            autoComplete="email"
            className={fieldErrors.email ? 'is-invalid' : undefined}
            onChange={(event) => {
              setEmail(event.target.value);
              setFieldErrors((current) => ({ ...current, email: undefined }));
            }}
            required
            type="email"
            value={email}
          />
          {fieldErrors.email && <span className="auth-field-error">{fieldErrors.email}</span>}
        </label>

        <label>
          비밀번호
          <span className="password-field">
            <input
              autoComplete="current-password"
              className={fieldErrors.password ? 'is-invalid' : undefined}
              onChange={(event) => {
                setPassword(event.target.value);
                setFieldErrors((current) => ({ ...current, password: undefined }));
              }}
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
              <PasswordVisibilityIcon visible={showPassword} />
            </button>
          </span>
          {fieldErrors.password && <span className="auth-field-error">{fieldErrors.password}</span>}
        </label>

        {errorMessage && <p className="status error">{errorMessage}</p>}

        <Button disabled={submitting} type="submit">
          {submitting ? '로그인 중' : '로그인'}
        </Button>

        <div className="auth-divider"><span>또는</span></div>

        <Button variant="kakao" className="kakao-login-button" onClick={handleKakaoLogin} type="button">
          카카오로 로그인
        </Button>

        <p className="auth-link auth-link-group auth-link-group--account">
          <Link to="/find-id">이메일 찾기</Link>
          <span aria-hidden="true">·</span>
          <Link to="/find-password">비밀번호 찾기</Link>
        </p>
      </form>
    </AuthLayout>
    </div>
  );
}
