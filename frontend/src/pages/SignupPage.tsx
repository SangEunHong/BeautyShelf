import { FormEvent, useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { checkNickname, getKakaoLoginUrl, sendSignupEmailVerification, signup, verifySignupEmailVerification } from '../api/authApi';
import { clearKakaoOAuthState, saveKakaoOAuthState } from '../auth/kakaoOAuthState';
import '../styles/public-auth.css';
import { Button } from '../components/ui/Button';
import { AuthLayout } from '../components/auth/AuthLayout';
import { PasswordVisibilityIcon } from '../components/auth/PasswordVisibilityIcon';

type SignupFormErrors = Partial<
  Record<'nickname' | 'name' | 'gender' | 'email' | 'emailVerification' | 'verificationCode' | 'password' | 'passwordConfirm' | 'agreements', string>
>;

function isValidPassword(password: string) {
  return password.length >= 8 && /[^A-Za-z0-9]/.test(password);
}

function getPasswordError(password: string) {
  if (!password) return '비밀번호를 입력해주세요.';
  if (!isValidPassword(password)) return '비밀번호는 8자 이상, 특수문자를 포함해야 합니다.';
  return undefined;
}

function validateSignupForm(
  email: string,
  name: string,
  gender: 'MALE' | 'FEMALE' | null,
  nickname: string,
  nicknameAvailable: boolean,
  password: string,
  passwordConfirm: string,
  termsAgreed: boolean,
  privacyAgreed: boolean,
  emailVerified: boolean,
) {
  const errors: SignupFormErrors = {};
  const trimmedEmail = email.trim();

  if (!name.trim()) errors.name = '이름을 입력해주세요.';
  else if (name.trim().length > 100) errors.name = '이름은 100자 이하로 입력해주세요.';
  if (!gender) errors.gender = '성별을 선택해주세요.';

  if (!nickname.trim()) {
    errors.nickname = '닉네임을 입력해주세요.';
  } else if (nickname.trim().length < 2 || nickname.trim().length > 30) {
    errors.nickname = '닉네임은 2자 이상 30자 이하로 입력해주세요.';
  } else if (!nicknameAvailable) {
    errors.nickname = '닉네임 중복 확인을 완료해주세요.';
  }

  if (!trimmedEmail) {
    errors.email = '이메일을 입력해주세요.';
  } else if (!trimmedEmail.includes('@')) {
    errors.email = '이메일 주소에 @를 넣어주세요.';
  }

  if (trimmedEmail && trimmedEmail.includes('@') && !emailVerified) {
    errors.emailVerification = '이메일 인증을 완료해주세요.';
  }

  const passwordError = getPasswordError(password);
  if (passwordError) errors.password = passwordError;

  if (!passwordConfirm) {
    errors.passwordConfirm = '비밀번호 확인을 입력해주세요.';
  } else if (password !== passwordConfirm) {
    errors.passwordConfirm = '비밀번호가 일치하지 않습니다.';
  }

  if (!termsAgreed || !privacyAgreed) {
    errors.agreements = '필수 약관에 동의해주세요.';
  }

  return errors;
}

export function SignupPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [name, setName] = useState('');
  const [gender, setGender] = useState<'MALE' | 'FEMALE' | null>(null);
  const [nickname, setNickname] = useState('');
  const [checkedNickname, setCheckedNickname] = useState('');
  const [nicknameCheckState, setNicknameCheckState] = useState<'idle' | 'checking' | 'available' | 'taken' | 'error'>('idle');
  const nicknameRef = useRef('');
  const [password, setPassword] = useState('');
  const [passwordValidationStarted, setPasswordValidationStarted] = useState(false);
  const [passwordConfirm, setPasswordConfirm] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showPasswordConfirm, setShowPasswordConfirm] = useState(false);
  const [termsAgreed, setTermsAgreed] = useState(false);
  const [privacyAgreed, setPrivacyAgreed] = useState(false);
  const [marketingAgreed, setMarketingAgreed] = useState(false);
  const [openAgreement, setOpenAgreement] = useState<'terms' | 'privacy' | 'marketing' | null>(null);
  const [verificationCode, setVerificationCode] = useState('');
  const [verificationEmail, setVerificationEmail] = useState('');
  const [emailVerified, setEmailVerified] = useState(false);
  const [verificationMessage, setVerificationMessage] = useState('');
  const [verificationExpiresAt, setVerificationExpiresAt] = useState<number | null>(null);
  const [verificationNow, setVerificationNow] = useState(() => Date.now());
  const [errorMessage, setErrorMessage] = useState('');
  const [fieldErrors, setFieldErrors] = useState<SignupFormErrors>({});
  const [submitting, setSubmitting] = useState(false);
  const [sendingVerification, setSendingVerification] = useState(false);
  const [verifyingCode, setVerifyingCode] = useState(false);


  useEffect(() => {
    if (emailVerified || verificationExpiresAt === null) {
      return;
    }

    const updateRemainingTime = () => {
      const now = Date.now();
      setVerificationNow(now);
      if (now >= verificationExpiresAt) {
        setVerificationExpiresAt(null);
        setFieldErrors((current) => ({ ...current, verificationCode: '인증번호가 만료되었습니다.' }));
      }
    };

    updateRemainingTime();
    const intervalId = window.setInterval(updateRemainingTime, 1000);
    return () => window.clearInterval(intervalId);
  }, [emailVerified, verificationExpiresAt]);

  const remainingVerificationSeconds = verificationExpiresAt === null
    ? 0
    : Math.max(0, Math.ceil((verificationExpiresAt - verificationNow) / 1000));
  const allAgreed = termsAgreed && privacyAgreed && marketingAgreed;

  function handleAllAgreedChange(checked: boolean) {
    setTermsAgreed(checked);
    setPrivacyAgreed(checked);
    setMarketingAgreed(checked);
    setFieldErrors((current) => ({ ...current, agreements: undefined }));
  }

  function handleEmailChange(value: string) {
    setEmail(value);
    const normalizedValue = value.trim().toLowerCase();
    if (emailVerified && normalizedValue !== verificationEmail) {
      setEmailVerified(false);
      setVerificationCode('');
      setVerificationMessage('');
    }
    setFieldErrors((current) => ({ ...current, email: undefined, emailVerification: undefined }));
  }

  async function handleCheckNickname() {
    const candidate = nickname.trim();
    if (candidate.length < 2 || candidate.length > 30) {
      setFieldErrors((current) => ({ ...current, nickname: '닉네임은 2자 이상 30자 이하로 입력해주세요.' }));
      return;
    }
    setNicknameCheckState('checking');
    setCheckedNickname('');
    try {
      const response = await checkNickname(candidate);
      if (nicknameRef.current.trim() !== candidate) return;
      setNicknameCheckState(response.available ? 'available' : 'taken');
      setCheckedNickname(response.available ? candidate : '');
      setFieldErrors((current) => ({ ...current, nickname: response.available ? undefined : '이미 사용 중인 닉네임입니다.' }));
    } catch {
      if (nicknameRef.current.trim() !== candidate) return;
      setNicknameCheckState('error');
      setFieldErrors((current) => ({ ...current, nickname: '중복 확인에 실패했습니다. 다시 시도해주세요.' }));
    }
  }

  async function handleSendVerification() {
    setErrorMessage('');
    setVerificationMessage('');
    const trimmedEmail = email.trim();

    if (!trimmedEmail) {
      setFieldErrors((current) => ({ ...current, email: '이메일을 입력해주세요.' }));
      return;
    }
    if (!trimmedEmail.includes('@')) {
      setFieldErrors((current) => ({ ...current, email: '올바른 이메일 형식으로 입력해주세요.' }));
      return;
    }

    setSendingVerification(true);
    setEmailVerified(false);
    setVerificationCode('');

    try {
      const response = await sendSignupEmailVerification(trimmedEmail);
      setVerificationEmail(trimmedEmail.toLowerCase());
      setVerificationMessage(response.message || '인증번호를 보냈어요. 5분 안에 입력해주세요.');
      setVerificationExpiresAt(Date.now() + 5 * 60 * 1000);
      setVerificationNow(Date.now());
      setFieldErrors((current) => ({
        ...current,
        email: undefined,
        emailVerification: undefined,
        verificationCode: undefined,
      }));
    } catch (error) {
      const message = error instanceof Error ? error.message : '';
      if (message.includes('이미 가입')) {
        setFieldErrors((current) => ({ ...current, email: '이미 가입된 이메일입니다.' }));
      } else {
        setFieldErrors((current) => ({
          ...current,
          emailVerification: '인증번호 발송에 실패했습니다. 잠시 후 다시 시도해주세요.',
        }));
      }
    } finally {
      setSendingVerification(false);
    }
  }

  async function handleVerifyCode() {
    setErrorMessage('');
    const trimmedEmail = email.trim();

    if (!verificationCode.trim()) {
      setFieldErrors((current) => ({ ...current, verificationCode: '인증번호를 입력해주세요.' }));
      return;
    }
    if (!verificationEmail || trimmedEmail.toLowerCase() !== verificationEmail) {
      setFieldErrors((current) => ({ ...current, emailVerification: '이메일 인증을 완료해주세요.' }));
      return;
    }

    setVerifyingCode(true);

    try {
      const response = await verifySignupEmailVerification(trimmedEmail, verificationCode.trim());
      setEmailVerified(response.verified);
      setVerificationMessage(response.message || '이메일 인증이 완료되었습니다.');
      setFieldErrors((current) => ({ ...current, emailVerification: undefined, verificationCode: undefined }));
    } catch (error) {
      const message = error instanceof Error ? error.message : '';
      const nextMessage = message.includes('만료')
        ? '인증번호가 만료되었습니다.'
        : '인증번호가 올바르지 않습니다.';
      setEmailVerified(false);
      setFieldErrors((current) => ({ ...current, verificationCode: nextMessage }));
    } finally {
      setVerifyingCode(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage('');
    setPasswordValidationStarted(true);

    const nextErrors = validateSignupForm(
      email,
      name,
      gender,
      nickname,
      nicknameCheckState === 'available' && checkedNickname === nickname.trim(),
      password,
      passwordConfirm,
      termsAgreed,
      privacyAgreed,
      emailVerified,
    );
    setFieldErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) {
      return;
    }

    if (!gender) return;

    setSubmitting(true);

    try {
      await signup({
        email: email.trim(),
        name: name.trim(),
        gender,
        nickname: nickname.trim(),
        password,
        termsAgreed,
        privacyAgreed,
        marketingAgreed,
      });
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
      eyebrow="Start your shelf"
      title="A cleaner shelf starts here."
      description="제품 등록부터 개별 보유 제품 기한 관리, 알림과 카카오톡 조회까지 한 흐름으로 이어집니다."
      standalone
    >
      <form className="auth-form auth-form--modern auth-form--signup" noValidate onSubmit={handleSubmit}>
        <div className="auth-mode-switch" aria-label="로그인 회원가입 전환">
          <Link to="/login">로그인</Link>
          <Link className="is-active" to="/signup">
            회원가입
          </Link>
        </div>

        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>회원가입</h1>
          <p>BeautyShelf 계정을 만들고 보유 제품을 관리해보세요.</p>
        </div>

        <label>
          이메일
          <div className="email-verification__row">
            <input
              autoComplete="email"
              className={fieldErrors.email ? 'is-invalid' : undefined}
              onChange={(event) => handleEmailChange(event.target.value)}
              required
              type="email"
              value={email}
            />
            <button
              className="email-verification__button"
              disabled={sendingVerification || submitting}
              onClick={handleSendVerification}
              type="button"
            >
              {sendingVerification ? '발송 중' : '인증번호 받기'}
            </button>
          </div>
          {fieldErrors.email && <span className="auth-field-error">{fieldErrors.email}</span>}
          <div className="email-verification__row">
            <input
              aria-label="이메일 인증번호"
              className={fieldErrors.verificationCode ? 'is-invalid' : undefined}
              inputMode="numeric"
              maxLength={6}
              onChange={(event) => {
                setVerificationCode(event.target.value.replace(/\D/g, '').slice(0, 6));
                setFieldErrors((current) => ({ ...current, verificationCode: undefined }));
              }}
              placeholder="인증번호 6자리"
              type="text"
              value={verificationCode}
            />
            <button
              className="email-verification__button email-verification__button--secondary"
              disabled={verifyingCode || submitting || emailVerified}
              onClick={handleVerifyCode}
              type="button"
            >
              {emailVerified ? '인증 완료' : verifyingCode ? '확인 중' : '인증 확인'}
            </button>
          </div>
          {!emailVerified && verificationExpiresAt !== null && <span className="email-verification__status">남은 시간 {Math.floor(remainingVerificationSeconds / 60)}:{String(remainingVerificationSeconds % 60).padStart(2, '0')}</span>}
          {fieldErrors.verificationCode && <span className="auth-field-error">{fieldErrors.verificationCode}</span>}
          {fieldErrors.emailVerification && <span className="auth-field-error">{fieldErrors.emailVerification}</span>}
          {verificationMessage && (
            <span className={`email-verification__status${emailVerified ? ' is-success' : ''}`}>
              {verificationMessage}
            </span>
          )}
        </label>

        <label>
          비밀번호
          <span className="password-field">
            <input
              autoComplete="new-password"
              className={fieldErrors.password ? 'is-invalid' : undefined}
              onBlur={() => {
                setPasswordValidationStarted(true);
                setFieldErrors((current) => ({ ...current, password: getPasswordError(password) }));
              }}
              minLength={8}
              onChange={(event) => {
                setPassword(event.target.value);
                const passwordError = passwordValidationStarted ? getPasswordError(event.target.value) : undefined;
                setFieldErrors((current) => ({ ...current, password: passwordError }));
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

        <label>
          비밀번호 확인
          <span className="password-field">
            <input
              autoComplete="new-password"
              className={fieldErrors.passwordConfirm ? 'is-invalid' : undefined}
              minLength={8}
              onChange={(event) => {
                setPasswordConfirm(event.target.value);
                setFieldErrors((current) => ({ ...current, passwordConfirm: undefined }));
              }}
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
              <PasswordVisibilityIcon visible={showPasswordConfirm} />
            </button>
          </span>
          {fieldErrors.passwordConfirm && <span className="auth-field-error">{fieldErrors.passwordConfirm}</span>}
        </label>

        <label>
          이름
          <input
            autoComplete="name"
            className={fieldErrors.name ? 'is-invalid' : undefined}
            maxLength={100}
            onChange={(event) => {
              setName(event.target.value);
              setFieldErrors((current) => ({ ...current, name: undefined }));
            }}
            required
            type="text"
            value={name}
          />
          {fieldErrors.name && <span className="auth-field-error">{fieldErrors.name}</span>}
        </label>

        <fieldset className="auth-gender" aria-describedby={fieldErrors.gender ? 'signup-gender-error' : undefined}>
          <legend>성별</legend>
          <div className="auth-gender__options">
            {([['MALE', '남성'], ['FEMALE', '여성']] as const).map(([value, label]) => (
              <label className={`auth-gender__option${gender === value ? ' is-selected' : ''}`} key={value}>
                <input checked={gender === value} name="gender" onChange={() => {
                  setGender(value);
                  setFieldErrors((current) => ({ ...current, gender: undefined }));
                }} type="radio" value={value} />
                <span>{label}</span>
              </label>
            ))}
          </div>
          {fieldErrors.gender && <span className="auth-field-error" id="signup-gender-error">{fieldErrors.gender}</span>}
        </fieldset>

        <label>
          닉네임
          <div className="email-verification__row">
            <input
              autoComplete="nickname"
              className={fieldErrors.nickname ? 'is-invalid' : undefined}
              maxLength={30}
              onChange={(event) => {
                nicknameRef.current = event.target.value;
                setNickname(event.target.value);
                setCheckedNickname('');
                setNicknameCheckState('idle');
                setFieldErrors((current) => ({ ...current, nickname: undefined }));
              }}
              required
              type="text"
              value={nickname}
            />
            <button className="email-verification__button" disabled={nicknameCheckState === 'checking' || submitting}
              onClick={handleCheckNickname} type="button">
              {nicknameCheckState === 'checking' ? '확인 중' : '중복 확인'}
            </button>
          </div>
          {nicknameCheckState === 'available' && checkedNickname === nickname.trim() &&
            <span className="email-verification__status is-success">사용 가능한 닉네임입니다.</span>}
          {fieldErrors.nickname && <span className="auth-field-error">{fieldErrors.nickname}</span>}
        </label>

        <section className="auth-agreements" aria-label="약관 동의">
          <label className="auth-agreement auth-agreement--all">
            <input
              checked={allAgreed}
              onChange={(event) => handleAllAgreedChange(event.target.checked)}
              type="checkbox"
            />
            <span>전체 동의</span>
          </label>

          <div className="auth-agreement-list">
            <div className="auth-agreement-row">
              <label className="auth-agreement">
                <input
                  checked={termsAgreed}
                  onChange={(event) => {
                    setTermsAgreed(event.target.checked);
                    setFieldErrors((current) => ({ ...current, agreements: undefined }));
                  }}
                  type="checkbox"
                />
                <span>[필수] 이용약관 동의</span>
              </label>
              <button onClick={() => setOpenAgreement(openAgreement === 'terms' ? null : 'terms')} type="button">
                보기
              </button>
            </div>
            {openAgreement === 'terms' && (
              <p className="auth-agreement-detail">
                BeautyShelf 이용을 위해 필요한 기본 약관입니다. 서비스 이용, 계정 관리, 제품 정보 저장과 조회에
                관한 내용을 포함하며 정식 약관으로 추후 교체될 수 있습니다.
              </p>
            )}

            <div className="auth-agreement-row">
              <label className="auth-agreement">
                <input
                  checked={privacyAgreed}
                  onChange={(event) => {
                    setPrivacyAgreed(event.target.checked);
                    setFieldErrors((current) => ({ ...current, agreements: undefined }));
                  }}
                  type="checkbox"
                />
                <span>[필수] 개인정보 처리방침 동의</span>
              </label>
              <button onClick={() => setOpenAgreement(openAgreement === 'privacy' ? null : 'privacy')} type="button">
                보기
              </button>
            </div>
            {openAgreement === 'privacy' && (
              <p className="auth-agreement-detail">
                회원 식별, 로그인, 제품 관리, 알림 제공을 위해 이메일과 닉네임 등 필요한 정보를 처리합니다. 실제
                개인정보 처리방침 전문은 추후 서비스 정책에 맞게 보완됩니다.
              </p>
            )}

            <div className="auth-agreement-row">
              <label className="auth-agreement">
                <input
                  checked={marketingAgreed}
                  onChange={(event) => setMarketingAgreed(event.target.checked)}
                  type="checkbox"
                />
                <span>[선택] 마케팅 정보 수신 동의</span>
              </label>
              <button
                onClick={() => setOpenAgreement(openAgreement === 'marketing' ? null : 'marketing')}
                type="button"
              >
                보기
              </button>
            </div>
            {openAgreement === 'marketing' && (
              <p className="auth-agreement-detail">
                BeautyShelf의 새 기능, 이벤트, 관리 팁 등 선택 안내를 받을 수 있습니다. 동의하지 않아도 서비스
                이용에는 제한이 없습니다.
              </p>
            )}
          </div>

          {fieldErrors.agreements && <span className="auth-field-error">{fieldErrors.agreements}</span>}
        </section>

        {errorMessage && <p className="status error">{errorMessage}</p>}

        <Button disabled={submitting} type="submit">
          {submitting ? '가입 중' : '회원가입'}
        </Button>

        <div className="auth-divider"><span>또는</span></div>

        <Button variant="kakao" className="kakao-login-button" onClick={handleKakaoLogin} type="button">
          카카오로 시작하기
        </Button>

      </form>
    </AuthLayout>
    </div>
  );
}
