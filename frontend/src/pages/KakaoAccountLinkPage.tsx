import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import {
  completeKakaoAccountLink,
  sendKakaoAccountLinkCode,
  verifyKakaoAccountLinkCode,
} from '../api/authApi';
import { getApiErrorMessage } from '../api/client';
import { saveAuth } from '../auth/authStore';
import { Button } from '../components/ui/Button';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/public-auth.css';

type LinkState = { linkAttemptToken: string; maskedEmail: string };
type LinkStep = 'start' | 'verify' | 'consent';

function getLinkState(value: unknown): LinkState | null {
  if (typeof value !== 'object' || value === null) return null;
  const state = value as Partial<LinkState>;
  return typeof state.linkAttemptToken === 'string' && state.linkAttemptToken.length > 0
    && typeof state.maskedEmail === 'string' && state.maskedEmail.length > 0
    ? { linkAttemptToken: state.linkAttemptToken, maskedEmail: state.maskedEmail }
    : null;
}

export function KakaoAccountLinkPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const link = getLinkState(location.state);
  const [step, setStep] = useState<LinkStep>('start');
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function sendCode() {
    if (!link || busy) return;
    setBusy(true);
    setError('');
    try {
      await sendKakaoAccountLinkCode(link.linkAttemptToken);
      setCode('');
      setStep('verify');
    } catch (cause) {
      setError(getApiErrorMessage(cause, '인증번호를 보내지 못했습니다. 잠시 후 다시 시도해주세요.'));
    } finally {
      setBusy(false);
    }
  }

  async function verifyCode(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!link || busy || !code.trim()) return;
    setBusy(true);
    setError('');
    try {
      await verifyKakaoAccountLinkCode(link.linkAttemptToken, code.trim());
      setStep('consent');
    } catch (cause) {
      setError(getApiErrorMessage(cause, '인증번호를 확인하지 못했습니다. 다시 시도해주세요.'));
    } finally {
      setBusy(false);
    }
  }

  async function completeLink() {
    if (!link || busy) return;
    setBusy(true);
    setError('');
    try {
      const response = await completeKakaoAccountLink(link.linkAttemptToken);
      saveAuth(response.accessToken, response.user);
      const defaultPath = response.user.role === 'ADMIN' ? '/admin' : '/dashboard';
      navigate(response.user.termsRequired ? '/terms-consent' : defaultPath, { replace: true });
    } catch (cause) {
      setError(getApiErrorMessage(cause, '계정을 연결하지 못했습니다. 카카오 로그인을 다시 시도해주세요.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="public-auth auth-callback figma-shell">
      <section className="auth-callback__card kakao-account-link" aria-labelledby="account-link-title">
        <p className="eyebrow">BeautyShelf</p>
        <h1 id="account-link-title">이미 가입된 계정이 있어요.</h1>
        {link ? (
          <>
            <p className="kakao-account-link__description">기존 계정 {link.maskedEmail}의 소유자인지 확인한 후 카카오 계정을 연결할 수 있어요.</p>
            {error && <StatusMessage tone="error">{error}</StatusMessage>}
            {step === 'start' && (
              <Button disabled={busy} onClick={sendCode}>{busy ? '보내는 중...' : '기존 계정 연결'}</Button>
            )}
            {step === 'verify' && (
              <form className="kakao-account-link__form" onSubmit={verifyCode}>
                <label htmlFor="account-link-code">기존 계정 이메일로 보낸 인증번호</label>
                <input
                  id="account-link-code"
                  autoComplete="one-time-code"
                  inputMode="numeric"
                  maxLength={6}
                  onChange={(event) => setCode(event.target.value)}
                  value={code}
                />
                <Button disabled={busy || !code.trim()} type="submit">{busy ? '확인 중...' : '인증번호 확인'}</Button>
                <button className="kakao-account-link__text-button" disabled={busy} onClick={sendCode} type="button">인증번호 다시 받기</button>
              </form>
            )}
            {step === 'consent' && (
              <>
                <p className="kakao-account-link__description">이메일 확인이 완료됐습니다. 카카오 계정을 기존 BeautyShelf 계정과 연결하시겠어요?</p>
                <div className="kakao-account-link__actions">
                  <Button disabled={busy} onClick={() => navigate('/login', { replace: true })} variant="secondary">취소</Button>
                  <Button disabled={busy} onClick={completeLink}>{busy ? '연결 중...' : '카카오 계정 연결'}</Button>
                </div>
              </>
            )}
            {step !== 'consent' && <Link className="kakao-account-link__cancel" to="/login">연결하지 않고 로그인으로 돌아가기</Link>}
          </>
        ) : (
          <>
            <StatusMessage tone="error">계정 연결 요청을 확인할 수 없습니다. 카카오 로그인을 다시 진행해주세요.</StatusMessage>
            <Link className="button-link" to="/login">로그인으로 돌아가기</Link>
          </>
        )}
      </section>
    </main>
  );
}
