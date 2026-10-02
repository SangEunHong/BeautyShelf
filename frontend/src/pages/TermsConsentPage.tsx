import { FormEvent, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { agreeTerms } from '../api/authApi';
import { updateSavedUser } from '../auth/authStore';
import '../styles/public-auth.css';
import { Button } from '../components/ui/Button';
import { AuthLayout } from '../components/auth/AuthLayout';

type LocationState = {
  from?: {
    pathname?: string;
    search?: string;
  };
};

export function TermsConsentPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const [termsAgreed, setTermsAgreed] = useState(false);
  const [privacyAgreed, setPrivacyAgreed] = useState(false);
  const [marketingAgreed, setMarketingAgreed] = useState(false);
  const [openAgreement, setOpenAgreement] = useState<'terms' | 'privacy' | 'marketing' | null>(null);
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const allAgreed = termsAgreed && privacyAgreed && marketingAgreed;

  function handleAllAgreedChange(checked: boolean) {
    setTermsAgreed(checked);
    setPrivacyAgreed(checked);
    setMarketingAgreed(checked);
    setErrorMessage('');
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage('');

    if (!termsAgreed || !privacyAgreed) {
      setErrorMessage('필수 약관에 동의해주세요.');
      return;
    }

    setSubmitting(true);
    try {
      const user = await agreeTerms({ termsAgreed, privacyAgreed, marketingAgreed });
      updateSavedUser(user);

      const state = location.state as LocationState | null;
      const pathname = state?.from?.pathname && state.from.pathname !== '/terms-consent'
        ? state.from.pathname
        : user.role === 'ADMIN' ? '/admin' : '/dashboard';
      const search = state?.from?.search ?? '';
      navigate(`${pathname}${search}`, { replace: true });
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '약관 동의 처리에 실패했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="public-auth public-auth--entry terms-consent figma-shell">
    <AuthLayout
      eyebrow="BeautyShelf terms"
      title="True to your beauty routine."
      description="약관 동의를 완료하면 내 화장품 선반과 알림을 바로 확인할 수 있어요."
      standalone
    >
      <form className="auth-form auth-form--modern auth-form--terms" noValidate onSubmit={handleSubmit}>
        <div className="auth-form__header">
          <p className="eyebrow">BeautyShelf</p>
          <h1>내 선반을 시작하기 전에</h1>
          <p>BeautyShelf 이용을 위해 아래 약관을 확인해주세요.<br />필수 약관에 동의하면 바로 시작할 수 있어요.</p>
        </div>

        <section className="auth-agreements" aria-label="약관 동의">
          <label className="auth-agreement auth-agreement--all">
            <input
              checked={allAgreed}
              onChange={(event) => handleAllAgreedChange(event.target.checked)}
              type="checkbox"
            />
            <span><strong>전체 동의</strong><small>선택 항목을 포함한 모든 약관에 동의해요.</small></span>
          </label>

          <div className="auth-agreement-list">
            <div className="auth-agreement-row">
              <label className="auth-agreement">
                <input
                  checked={termsAgreed}
                  onChange={(event) => {
                    setTermsAgreed(event.target.checked);
                    setErrorMessage('');
                  }}
                  type="checkbox"
                />
                <span><em className="terms-consent__required">필수</em> 이용약관 동의</span>
              </label>
              <button aria-label="이용약관 보기" aria-expanded={openAgreement === 'terms'} onClick={() => setOpenAgreement(openAgreement === 'terms' ? null : 'terms')} type="button">
                보기
              </button>
            </div>
            {openAgreement === 'terms' && (
              <p className="auth-agreement-detail">
                BeautyShelf는 화장품 보유 현황, 유통기한, 알림 관리를 돕는 서비스입니다. 사용자는 본인의
                제품 정보를 정확하게 입력하고 서비스를 목적에 맞게 이용해야 합니다.
              </p>
            )}

            <div className="auth-agreement-row">
              <label className="auth-agreement">
                <input
                  checked={privacyAgreed}
                  onChange={(event) => {
                    setPrivacyAgreed(event.target.checked);
                    setErrorMessage('');
                  }}
                  type="checkbox"
                />
                <span><em className="terms-consent__required">필수</em> 개인정보 처리방침 동의</span>
              </label>
              <button aria-label="개인정보 처리방침 보기" aria-expanded={openAgreement === 'privacy'} onClick={() => setOpenAgreement(openAgreement === 'privacy' ? null : 'privacy')} type="button">
                보기
              </button>
            </div>
            {openAgreement === 'privacy' && (
              <p className="auth-agreement-detail">
                이메일, 닉네임, 로그인 정보와 사용자가 등록한 제품 정보는 계정 관리와 서비스 제공을 위해
                사용됩니다. 자세한 보관 기간과 처리 기준은 정식 약관 문서로 보완할 예정입니다.
              </p>
            )}

            <div className="auth-agreement-row">
              <label className="auth-agreement">
                <input
                  checked={marketingAgreed}
                  onChange={(event) => setMarketingAgreed(event.target.checked)}
                  type="checkbox"
                />
                <span><em>선택</em> 마케팅 정보 수신 동의</span>
              </label>
              <button
                aria-label="마케팅 정보 수신 약관 보기"
                aria-expanded={openAgreement === 'marketing'}
                onClick={() => setOpenAgreement(openAgreement === 'marketing' ? null : 'marketing')}
                type="button"
              >
                보기
              </button>
            </div>
            {openAgreement === 'marketing' && (
              <p className="auth-agreement-detail">
                신기능, 이벤트, 서비스 안내를 받을 수 있습니다. 선택 동의하지 않아도 BeautyShelf 이용에는
                제한이 없습니다.
              </p>
            )}
          </div>

          {errorMessage && <span className="auth-field-error">{errorMessage}</span>}
        </section>

        <p className="terms-consent__note">선택 항목에 동의하지 않아도 서비스를 이용할 수 있어요.</p>

        <Button disabled={submitting} type="submit">
          {submitting ? '처리 중' : '동의하고 계속하기'}
        </Button>
      </form>
    </AuthLayout>
    </div>
  );
}
