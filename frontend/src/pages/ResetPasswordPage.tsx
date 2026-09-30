import { FormEvent, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { confirmPasswordReset } from '../api/authRecoveryApi';
import { isAuthenticated, logout } from '../auth/authStore';
import '../styles/public-auth.css';
import { Button } from '../components/ui/Button';
import { AuthLayout } from '../components/auth/AuthLayout';
import { PasswordVisibilityIcon } from '../components/auth/PasswordVisibilityIcon';
import { StatusMessage } from '../components/ui/StatusMessage';

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const [token, setToken] = useState(searchParams.get('token') ?? '');
  const [newPassword, setNewPassword] = useState('');
  const [newPasswordConfirm, setNewPasswordConfirm] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showPasswordConfirm, setShowPasswordConfirm] = useState(false);
  const [message, setMessage] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setMessage('');
    setErrorMessage('');

    if (newPassword !== newPasswordConfirm) {
      setErrorMessage('새 비밀번호와 확인 값이 일치하지 않습니다.');
      setSubmitting(false);
      return;
    }

    try {
      const response = await confirmPasswordReset({ resetToken: token, newPassword, newPasswordConfirm });
      if (isAuthenticated()) logout();
      setMessage(response.message);
      setNewPassword('');
      setNewPasswordConfirm('');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '비밀번호 재설정에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="public-auth public-auth--support figma-shell">
    <AuthLayout
      eyebrow="Reset password"
      title="새 비밀번호로 바꿔볼게요."
      description="재설정 토큰과 새 비밀번호를 입력하면 BeautyShelf 계정 비밀번호가 변경됩니다."
    >
      <form className="auth-form auth-form--modern" onSubmit={handleSubmit}>
        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>비밀번호 재설정</h1>
          <p>토큰은 발급 후 30분 동안만 사용할 수 있습니다.</p>
        </div>

        <label>
          재설정 토큰
          <input onChange={(event) => setToken(event.target.value)} required type="text" value={token} />
        </label>

        <label>
          새 비밀번호
          <span className="password-field">
            <input
              autoComplete="new-password"
              minLength={8}
              onChange={(event) => setNewPassword(event.target.value)}
              required
              type={showPassword ? 'text' : 'password'}
              value={newPassword}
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
        </label>

        <label>
          새 비밀번호 확인
          <span className="password-field">
            <input
              autoComplete="new-password"
              minLength={8}
              onChange={(event) => setNewPasswordConfirm(event.target.value)}
              required
              type={showPasswordConfirm ? 'text' : 'password'}
              value={newPasswordConfirm}
            />
            <button
              aria-label={showPasswordConfirm ? '비밀번호 확인 숨기기' : '비밀번호 확인 보기'}
              className="password-toggle"
              onClick={() => setShowPasswordConfirm((current) => !current)}
              type="button"
            >
              <PasswordVisibilityIcon visible={showPasswordConfirm} />
            </button>
          </span>
        </label>

        {message && <StatusMessage tone="success">{message}</StatusMessage>}
        {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

        <Button disabled={submitting} type="submit">
          {submitting ? '변경 중' : '비밀번호 변경'}
        </Button>

        <p className="auth-link">
          변경을 마쳤다면 <Link to="/login">로그인</Link>
        </p>
      </form>
    </AuthLayout>
    </div>
  );
}
