import { FormEvent, useState } from 'react';
import { Link } from 'react-router-dom';
import { findId, type FindIdResponse } from '../api/authRecoveryApi';
import '../styles/public-auth.css';
import { Button } from '../components/ui/Button';
import { AuthLayout } from '../components/auth/AuthLayout';
import { StatusMessage } from '../components/ui/StatusMessage';

export function FindIdPage() {
  const [nickname, setNickname] = useState('');
  const [result, setResult] = useState<FindIdResponse | null>(null);
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setResult(null);
    setErrorMessage('');

    try {
      const response = await findId({ nickname });
      setResult(response);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '아이디 찾기에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="public-auth public-auth--support figma-shell">
    <AuthLayout
      eyebrow="Account recovery"
      title="가입 이메일을 찾아볼게요."
      description="BeautyShelf는 이메일을 로그인 아이디로 사용합니다. 닉네임을 입력하면 마스킹된 이메일을 보여드려요."
    >
      <form className="auth-form auth-form--modern" onSubmit={handleSubmit}>
        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>아이디 찾기</h1>
          <p>가입할 때 사용한 닉네임을 입력해주세요.</p>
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

        {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

        <Button disabled={submitting} type="submit">
          {submitting ? '찾는 중' : '가입 이메일 찾기'}
        </Button>

        {result && (
          <div className="recovery-result">
            <strong>{result.message}</strong>
            {result.maskedEmails.length > 0 ? (
              <ul>
                {result.maskedEmails.map((email) => (
                  <li key={email}>{email}</li>
                ))}
              </ul>
            ) : (
              <p>일치하는 계정이 있으면 이메일을 안내합니다.</p>
            )}
          </div>
        )}

        <p className="auth-link auth-link-group">
          <Link to="/login">로그인</Link>
          <span aria-hidden="true">·</span>
          <Link to="/find-password">비밀번호 찾기</Link>
        </p>
      </form>
    </AuthLayout>
    </div>
  );
}
