import { FormEvent, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  confirmPasswordReset,
  sendPasswordResetCode,
  verifyPasswordResetCode,
} from '../api/authRecoveryApi';
import { logout } from '../auth/authStore';
import { ApiRequestError } from '../api/client';
import '../styles/public-auth.css';
import { Button } from '../components/ui/Button';
import { AuthLayout } from '../components/auth/AuthLayout';
import { PasswordVisibilityIcon } from '../components/auth/PasswordVisibilityIcon';
import { StatusMessage } from '../components/ui/StatusMessage';

type FieldErrors = Partial<Record<'email' | 'code' | 'newPassword' | 'newPasswordConfirm', string>>;

const PASSWORD_RULE_MESSAGE = '비밀번호는 8자 이상, 특수문자를 포함해야 합니다.';
// Display only: the send response has no expiry; the current server policy is 5 minutes.
// Verification validity is always decided by the server.
const CODE_DISPLAY_TTL_SECONDS = 5 * 60;

function isEmail(value: string) {
  return value.includes('@');
}

function isPasswordValid(value: string) {
  return value.length >= 8 && /[^A-Za-z0-9]/.test(value);
}

type PasswordResetErrorStage = 'send' | 'verify' | 'confirm';

function getPasswordResetErrorMessage(error: unknown, stage: PasswordResetErrorStage) {
  if (error instanceof ApiRequestError) {
    const messages: Record<string, string> = {
      EMAIL_NOT_FOUND: '입력한 이메일을 확인해주세요.',
      PASSWORD_RESET_EMAIL_INVALID: '입력한 이메일을 확인해주세요.',
      PASSWORD_RESET_CODE_INVALID: '인증번호가 올바르지 않거나 만료되었습니다. 다시 발급해주세요.',
      PASSWORD_RESET_CODE_EXPIRED: '인증번호가 만료되었습니다. 다시 발급해주세요.',
      PASSWORD_RESET_CODE_ATTEMPTS_EXCEEDED: '인증번호가 올바르지 않습니다.',
      EMAIL_VERIFICATION_RESEND_TOO_SOON: '잠시 후 다시 인증번호를 요청해주세요.',
      AUTH_RATE_LIMIT_EXCEEDED: '요청이 너무 많습니다. 잠시 후 다시 시도해주세요.',
    };
    return messages[error.code] ?? '요청을 처리하지 못했습니다. 잠시 후 다시 시도해주세요.';
  }

  if (error instanceof TypeError) {
    return '서버에 연결할 수 없습니다. 잠시 후 다시 시도해주세요.';
  }

  if (stage === 'verify') {
    return '인증번호가 올바르지 않습니다.';
  }
  return '요청을 처리하지 못했습니다. 잠시 후 다시 시도해주세요.';
}

export function FindPasswordPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [code, setCode] = useState('');
  const [resetToken, setResetToken] = useState('');
  const [codeSent, setCodeSent] = useState(false);
  const [verified, setVerified] = useState(false);
  const [resendSeconds, setResendSeconds] = useState(0);
  const [codeExpiresAt, setCodeExpiresAt] = useState<number | null>(null);
  const [codeNow, setCodeNow] = useState(() => Date.now());
  const [newPassword, setNewPassword] = useState('');
  const [newPasswordConfirm, setNewPasswordConfirm] = useState('');
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showNewPasswordConfirm, setShowNewPasswordConfirm] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [message, setMessage] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [sending, setSending] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (resendSeconds <= 0) {
      return undefined;
    }

    const timer = window.setInterval(() => {
      setResendSeconds((current) => Math.max(0, current - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [resendSeconds]);

  useEffect(() => {
    if (codeExpiresAt === null || verified) return;
    const timer = window.setInterval(() => {
      const now = Date.now();
      setCodeNow(now);
      if (now >= codeExpiresAt) window.clearInterval(timer);
    }, 1000);
    return () => window.clearInterval(timer);
  }, [codeExpiresAt, verified]);

  const codeSeconds = codeExpiresAt === null ? 0 : Math.max(0, Math.ceil((codeExpiresAt - codeNow) / 1000));
  const codeTime = `${String(Math.floor(codeSeconds / 60)).padStart(2, '0')}:${String(codeSeconds % 60).padStart(2, '0')}`;

  function resetVerificationState() {
    setCode('');
    setResetToken('');
    setCodeSent(false);
    setVerified(false);
    setResendSeconds(0);
    setCodeExpiresAt(null);
    setNewPassword('');
    setNewPasswordConfirm('');
  }

  async function handleSendCode() {
    const trimmedEmail = email.trim();
    if (!trimmedEmail) {
      setFieldErrors({ email: '이메일을 입력해주세요.' });
      return;
    }
    if (!isEmail(trimmedEmail)) {
      setFieldErrors({ email: '올바른 이메일 주소를 입력해주세요.' });
      return;
    }

    setSending(true);
    setErrorMessage('');
    setMessage('');
    try {
      const response = await sendPasswordResetCode({ email: trimmedEmail });
      setCodeSent(true);
      setResendSeconds(60);
      const now = Date.now();
      setCodeNow(now);
      setCodeExpiresAt(now + CODE_DISPLAY_TTL_SECONDS * 1000);
      setMessage(response.message || '인증번호를 발송했습니다.');
    } catch (error) {
      setErrorMessage(getPasswordResetErrorMessage(error, 'send'));
    } finally {
      setSending(false);
    }
  }

  async function handleVerifyCode() {
    const trimmedCode = code.trim();
    if (!trimmedCode) {
      setFieldErrors((current) => ({ ...current, code: '인증번호를 입력해주세요.' }));
      return;
    }
    if (!/^\d{6}$/.test(trimmedCode)) {
      setFieldErrors((current) => ({ ...current, code: '인증번호는 숫자 6자리로 입력해주세요.' }));
      return;
    }

    setVerifying(true);
    setErrorMessage('');
    setMessage('');
    try {
      const response = await verifyPasswordResetCode({ email: email.trim(), code: trimmedCode });
      setResetToken(response.resetToken);
      setVerified(response.verified);
      setMessage('인증번호가 확인되었습니다. 새 비밀번호를 입력해주세요.');
    } catch (error) {
      setErrorMessage(getPasswordResetErrorMessage(error, 'verify'));
    } finally {
      setVerifying(false);
    }
  }

  async function handlePasswordChange(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const nextErrors: FieldErrors = {};
    if (!isPasswordValid(newPassword)) {
      nextErrors.newPassword = PASSWORD_RULE_MESSAGE;
    }
    if (!newPasswordConfirm) {
      nextErrors.newPasswordConfirm = '새 비밀번호 확인을 입력해주세요.';
    } else if (newPassword !== newPasswordConfirm) {
      nextErrors.newPasswordConfirm = '새 비밀번호가 일치하지 않습니다.';
    }
    setFieldErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0 || !resetToken) {
      return;
    }

    setSubmitting(true);
    setErrorMessage('');
    try {
      await confirmPasswordReset({ resetToken, newPassword, newPasswordConfirm });
      logout();
      setResetToken('');
      setNewPassword('');
      setNewPasswordConfirm('');
      navigate('/login?passwordChanged=1', { replace: true });
    } catch (error) {
      setErrorMessage(getPasswordResetErrorMessage(error, 'confirm'));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="public-auth public-auth--support figma-shell">
    <AuthLayout
      eyebrow="Password reset"
      title="새 비밀번호를 설정해요."
      description="가입한 이메일 인증 후, 이 화면에서 바로 새 비밀번호를 설정할 수 있어요."
    >
      <form className="auth-form auth-form--modern password-reset-flow" noValidate onSubmit={handlePasswordChange}>
        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>비밀번호 찾기</h1>
          <p>가입한 이메일 주소를 입력해주세요.</p>
        </div>

        <ol className="auth-recovery-steps" aria-label="비밀번호 찾기 진행 단계">
          <li aria-current={!codeSent ? 'step' : undefined}>1. 이메일</li>
          <li aria-current={codeSent && !verified ? 'step' : undefined}>2. 인증번호</li>
          <li aria-current={verified ? 'step' : undefined}>3. 새 비밀번호</li>
        </ol>

        <label>
          이메일
          <span className="email-verification__row">
            <input
              autoComplete="email"
              className={fieldErrors.email ? 'is-invalid' : undefined}
              disabled={verified}
              onChange={(event) => {
                setEmail(event.target.value);
                setFieldErrors((current) => ({ ...current, email: undefined }));
                setErrorMessage('');
                setMessage('');
                resetVerificationState();
              }}
              type="email"
              value={email}
            />
            <button
              className="email-verification__button"
              disabled={sending || verified || resendSeconds > 0}
              onClick={handleSendCode}
              type="button"
            >
              {sending ? '발송 중' : resendSeconds > 0 ? `${resendSeconds}초 후 재전송` : codeSent ? '인증번호 재전송' : '인증번호 받기'}
            </button>
          </span>
          {fieldErrors.email && <span className="auth-field-error">{fieldErrors.email}</span>}
        </label>

        {codeSent && !verified && (
          <label>
            인증번호
            <span className="email-verification__row">
              <input
                autoComplete="one-time-code"
                className={fieldErrors.code ? 'is-invalid' : undefined}
                inputMode="numeric"
                maxLength={6}
                onChange={(event) => {
                  setCode(event.target.value.replace(/\D/g, ''));
                  setFieldErrors((current) => ({ ...current, code: undefined }));
                }}
                value={code}
              />
              <button className="email-verification__button email-verification__button--secondary" disabled={verifying} onClick={handleVerifyCode} type="button">
                {verifying ? '확인 중' : '인증 확인'}
              </button>
            </span>
            {fieldErrors.code && <span className="auth-field-error">{fieldErrors.code}</span>}
            {codeExpiresAt !== null && (
              <span className="email-verification__status">인증번호 유효시간 {codeTime}</span>
            )}
            {codeExpiresAt !== null && codeSeconds === 0 && (
              <span className="auth-field-error" role="status">인증번호 유효시간이 만료되었습니다. 인증번호를 재전송해주세요.</span>
            )}
          </label>
        )}

        {verified && (
          <>
            <label>
              새 비밀번호
              <span className="password-field">
                <input
                  autoComplete="new-password"
                  className={fieldErrors.newPassword ? 'is-invalid' : undefined}
                  onChange={(event) => {
                    setNewPassword(event.target.value);
                    setFieldErrors((current) => ({ ...current, newPassword: undefined }));
                  }}
                  type={showNewPassword ? 'text' : 'password'}
                  value={newPassword}
                />
                <button aria-label={showNewPassword ? '새 비밀번호 숨기기' : '새 비밀번호 보기'} className="password-toggle" onClick={() => setShowNewPassword((current) => !current)} type="button">
                  <PasswordVisibilityIcon visible={showNewPassword} />
                </button>
              </span>
              <small>비밀번호는 8자 이상, 특수문자를 포함해야 합니다.</small>
              {fieldErrors.newPassword && <span className="auth-field-error">{fieldErrors.newPassword}</span>}
            </label>

            <label>
              새 비밀번호 확인
              <span className="password-field">
                <input
                  autoComplete="new-password"
                  className={fieldErrors.newPasswordConfirm ? 'is-invalid' : undefined}
                  onChange={(event) => {
                    setNewPasswordConfirm(event.target.value);
                    setFieldErrors((current) => ({ ...current, newPasswordConfirm: undefined }));
                  }}
                  type={showNewPasswordConfirm ? 'text' : 'password'}
                  value={newPasswordConfirm}
                />
                <button aria-label={showNewPasswordConfirm ? '새 비밀번호 확인 숨기기' : '새 비밀번호 확인 보기'} className="password-toggle" onClick={() => setShowNewPasswordConfirm((current) => !current)} type="button">
                  <PasswordVisibilityIcon visible={showNewPasswordConfirm} />
                </button>
              </span>
              {fieldErrors.newPasswordConfirm && <span className="auth-field-error">{fieldErrors.newPasswordConfirm}</span>}
            </label>

            <Button disabled={submitting} type="submit">
              {submitting ? '비밀번호 변경 중' : '비밀번호 변경'}
            </Button>
          </>
        )}

        {message && <StatusMessage tone="success">{message}</StatusMessage>}
        {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

        <p className="auth-link auth-link-group auth-link-group--account">
          <Link to="/login">로그인</Link>
          <span aria-hidden="true">·</span>
          <Link to="/signup">회원가입</Link>
        </p>
      </form>
    </AuthLayout>
    </div>
  );
}
