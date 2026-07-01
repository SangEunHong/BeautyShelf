import { FormEvent, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { signup } from '../api/authApi';

export function SignupPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [nickname, setNickname] = useState('');
  const [password, setPassword] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setErrorMessage('');

    try {
      await signup({ email, nickname, password });
      navigate('/login');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '회원가입에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="auth-page">
      <form className="auth-form" onSubmit={handleSubmit}>
        <p className="eyebrow">BeautyShelf</p>
        <h1>회원가입</h1>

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
          비밀번호
          <input
            autoComplete="new-password"
            minLength={8}
            onChange={(event) => setPassword(event.target.value)}
            required
            type="password"
            value={password}
          />
        </label>

        {errorMessage && <p className="status error">{errorMessage}</p>}

        <button disabled={submitting} type="submit">
          {submitting ? '가입 중' : '회원가입'}
        </button>

        <p className="auth-link">
          이미 계정이 있다면 <Link to="/login">로그인</Link>
        </p>
      </form>
    </main>
  );
}
