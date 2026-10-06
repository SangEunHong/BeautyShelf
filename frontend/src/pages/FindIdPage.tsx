import { FormEvent, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { findId, sendEmailLookupCode, verifyEmailLookupCode } from '../api/authRecoveryApi';
import { AuthLayout } from '../components/auth/AuthLayout';
import { Button } from '../components/ui/Button';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/public-auth.css';

type Step = 'identify' | 'masked' | 'code' | 'done';

export function FindIdPage() {
  const [name, setName] = useState('');
  const [nickname, setNickname] = useState('');
  const [code, setCode] = useState('');
  const [step, setStep] = useState<Step>('identify');
  const [maskedEmail, setMaskedEmail] = useState('');
  const [verifiedEmail, setVerifiedEmail] = useState('');
  const [expiresAt, setExpiresAt] = useState<number | null>(null);
  const [cooldownUntil, setCooldownUntil] = useState<number | null>(null);
  const [now, setNow] = useState(() => Date.now());
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const interval = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(interval);
  }, []);

  const remainingSeconds = expiresAt === null ? 0 : Math.max(0, Math.ceil((expiresAt - now) / 1000));
  const resendSeconds = cooldownUntil === null ? 0 : Math.max(0, Math.ceil((cooldownUntil - now) / 1000));
  const identity = { name: name.trim(), nickname: nickname.trim() };

  function resetLookup() {
    setStep('identify');
    setMaskedEmail('');
    setVerifiedEmail('');
    setCode('');
    setExpiresAt(null);
    setCooldownUntil(null);
    setErrorMessage('');
  }

  async function handleLookup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setErrorMessage('');
    try {
      const result = await findId(identity);
      if (result.maskedEmails.length !== 1) {
        setErrorMessage('일치하는 회원 정보를 찾을 수 없습니다.');
        return;
      }
      setMaskedEmail(result.maskedEmails[0]);
      setStep('masked');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '이메일 찾기에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleSendCode() {
    setSubmitting(true);
    setErrorMessage('');
    try {
      await sendEmailLookupCode(identity);
      const sentAt = Date.now();
      setNow(sentAt);
      setExpiresAt(sentAt + 5 * 60 * 1000);
      setCooldownUntil(sentAt + 60 * 1000);
      setCode('');
      setStep('code');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '인증번호 발송에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleVerify(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setErrorMessage('');
    try {
      const result = await verifyEmailLookupCode({ ...identity, code });
      setVerifiedEmail(result.email);
      setStep('done');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '인증번호 확인에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="public-auth public-auth--support figma-shell">
      <AuthLayout eyebrow="Account recovery" title="가입 이메일을 찾아볼게요."
        description="이름과 닉네임을 확인한 뒤, 가입한 이메일로 받은 인증번호를 입력해주세요.">
        <div className="auth-form auth-form--modern">
          <div className="auth-form__header">
            <p className="eyebrow">BeautyShelf</p>
            <h1>이메일 찾기</h1>
            <p>등록된 이메일을 인증하면 전체 주소를 확인할 수 있어요.</p>
          </div>
          <ol className="auth-recovery-steps" aria-label="이메일 찾기 단계">
            <li aria-current={step === 'identify' ? 'step' : undefined}>정보 확인</li>
            <li aria-current={step === 'masked' || step === 'code' ? 'step' : undefined}>이메일 인증</li>
            <li aria-current={step === 'done' ? 'step' : undefined}>완료</li>
          </ol>

          {step === 'identify' && <form className="auth-lookup-form" onSubmit={handleLookup}>
            <label>이름<input autoComplete="name" disabled={submitting} maxLength={100} onChange={(event) => {
              setName(event.target.value); resetLookup();
            }} required type="text" value={name} /></label>
            <label>닉네임<input autoComplete="nickname" disabled={submitting} maxLength={30} minLength={2} onChange={(event) => {
              setNickname(event.target.value); resetLookup();
            }} required type="text" value={nickname} /></label>
            <Button disabled={submitting} type="submit">{submitting ? '찾는 중' : '이메일 찾기'}</Button>
          </form>}

          {(step === 'masked' || step === 'code') && <div className="recovery-result">
            <strong>가입 이메일</strong><p>{maskedEmail}</p>
            <small>전체 이메일 주소는 인증번호 확인 후 표시됩니다.</small>
          </div>}
          {step === 'masked' && <Button disabled={submitting} onClick={handleSendCode} type="button">
            {submitting ? '발송 중' : '인증번호 받기'}
          </Button>}
          {step === 'code' && <form className="auth-lookup-form" onSubmit={handleVerify}>
            <label>인증번호<input autoComplete="one-time-code" inputMode="numeric" maxLength={6}
              onChange={(event) => setCode(event.target.value.replace(/\D/g, '').slice(0, 6))}
              placeholder="인증번호 6자리" required type="text" value={code} /></label>
            {remainingSeconds > 0 ?
              <span className="email-verification__status">인증번호 유효시간 {String(Math.floor(remainingSeconds / 60)).padStart(2, '0')}:{String(remainingSeconds % 60).padStart(2, '0')}</span> :
              <span className="auth-field-error">인증번호 유효시간이 만료되었습니다. 새 인증번호를 받아주세요.</span>}
            <Button disabled={submitting || code.length !== 6} type="submit">{submitting ? '확인 중' : '인증 확인'}</Button>
            <button className="email-verification__button email-verification__button--secondary"
              disabled={submitting || resendSeconds > 0} onClick={handleSendCode} type="button">
              {resendSeconds > 0 ? `${resendSeconds}초 후 재전송` : '인증번호 재전송'}
            </button>
          </form>}
          {step === 'done' && <div className="recovery-result">
            <strong>가입한 이메일을 확인했어요.</strong><p>{verifiedEmail}</p>
            <Link to="/login">로그인하기</Link>
          </div>}
          {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}
          <p className="auth-link auth-link-group">
            <Link to="/login">로그인</Link><span aria-hidden="true">·</span>
            <Link to="/find-password">비밀번호 찾기</Link>
          </p>
        </div>
      </AuthLayout>
    </div>
  );
}
