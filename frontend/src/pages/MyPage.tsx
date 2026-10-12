import { FormEvent, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  getUserProfile,
  updatePassword,
  updateNotificationSettings,
  updateUserProfile,
  verifyCurrentPassword,
  withdrawAccount,
  type NotificationSetting,
  type UserProfile,
} from '../api/userApi';
import { checkNickname } from '../api/authApi';
import { ApiRequestError } from '../api/client';
import { getSavedUser, logout, updateSavedUser } from '../auth/authStore';
import { PasswordVisibilityIcon } from '../components/auth/PasswordVisibilityIcon';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { EmptyState } from '../components/ui/EmptyState';
import { NotificationTimePicker } from '../components/ui/NotificationTimePicker';
import '../styles/mypage.css';
import { StatusMessage } from '../components/ui/StatusMessage';

const defaultNotificationSetting: NotificationSetting = {
  alertTime: '07:00',
  expiredAlertEnabled: true,
};

function isValidNewPassword(password: string) {
  return password.length >= 8 && password.length <= 100 && /[^A-Za-z0-9]/.test(password);
}

export function MyPage() {
  const navigate = useNavigate();
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [nickname, setNickname] = useState('');
  const [checkedNickname, setCheckedNickname] = useState('');
  const [nicknameCheckState, setNicknameCheckState] = useState<'idle' | 'checking' | 'available' | 'taken' | 'error'>('idle');
  const [nicknameSubmitted, setNicknameSubmitted] = useState(false);
  const nicknameCheckVersion = useRef(0);
  const [settings, setSettings] = useState<NotificationSetting>(defaultNotificationSetting);
  const [loading, setLoading] = useState(true);
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingSettings, setSavingSettings] = useState(false);
  const [message, setMessage] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [newPasswordConfirm, setNewPasswordConfirm] = useState('');
  const [newPasswordTouched, setNewPasswordTouched] = useState(false);
  const [currentPasswordVerified, setCurrentPasswordVerified] = useState(false);
  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showNewPasswordConfirm, setShowNewPasswordConfirm] = useState(false);
  const [verifyingPassword, setVerifyingPassword] = useState(false);
  const [changingPassword, setChangingPassword] = useState(false);
  const [passwordError, setPasswordError] = useState('');
  const [withdrawalModalOpen, setWithdrawalModalOpen] = useState(false);
  const [withdrawalConfirmation, setWithdrawalConfirmation] = useState('');
  const [withdrawalCurrentPassword, setWithdrawalCurrentPassword] = useState('');
  const [showWithdrawalPassword, setShowWithdrawalPassword] = useState(false);
  const [withdrawing, setWithdrawing] = useState(false);
  const [withdrawalError, setWithdrawalError] = useState('');
  const withdrawalConfirmationInputRef = useRef<HTMLInputElement>(null);

  const requiresWithdrawalPassword = profile?.loginType === 'LOCAL';
  const canWithdraw = withdrawalConfirmation === '탈퇴합니다'
    && (!requiresWithdrawalPassword || withdrawalCurrentPassword.length > 0)
    && !withdrawing;
  const trimmedNickname = nickname.trim();
  const currentNicknameUnchanged = trimmedNickname === profile?.nickname;
  const nicknameTooShort = !currentNicknameUnchanged && trimmedNickname.length < 2;
  const nicknameCheckPassed = nicknameCheckState === 'available' && checkedNickname === trimmedNickname;
  const nicknameFeedback = nicknameTooShort
    ? '닉네임은 2글자 이상부터 설정가능합니다.'
    : nicknameCheckState === 'taken'
      ? '이미 사용 중인 닉네임입니다.'
      : nicknameCheckState === 'error'
        ? '중복 확인에 실패했습니다. 다시 시도해주세요.'
        : !currentNicknameUnchanged && nicknameCheckPassed
          ? '사용 가능한 닉네임입니다.'
          : nicknameSubmitted && !currentNicknameUnchanged && nicknameCheckState !== 'checking'
            ? '닉네임 중복 확인을 완료해주세요.'
            : '';
  const nicknameFeedbackIsError = Boolean(nicknameFeedback) && !nicknameCheckPassed;
  const newPasswordValid = isValidNewPassword(newPassword);
  const newPasswordHelp = newPassword.length > 100
    ? '비밀번호는 100자 이하로 입력해주세요.'
    : newPasswordValid
      ? '사용가능한 비밀번호입니다.'
      : '비밀번호는 8자 이상, 특수문자를 포함해야 합니다.';
  const passwordMismatch = newPasswordConfirm.length > 0 && newPassword !== newPasswordConfirm;
  const canChangePassword = currentPasswordVerified && newPasswordValid
    && newPasswordConfirm.length > 0 && !passwordMismatch && !changingPassword;

  function normalizeNotificationSetting(setting: NotificationSetting): NotificationSetting {
    return {
      ...setting,
      alertTime: setting.alertTime?.slice(0, 5) ?? '07:00',
    };
  }

  useEffect(() => {
    getUserProfile()
      .then((response) => {
        setProfile(response);
        setNickname(response.nickname);
        setCheckedNickname('');
        setNicknameCheckState('idle');
        setSettings(normalizeNotificationSetting(response.notificationSetting));
      })
      .catch((error) => {
        setErrorMessage(error instanceof Error ? error.message : '마이페이지 정보를 불러오지 못했습니다.');
      })
      .finally(() => setLoading(false));
  }, []);

  function handleNicknameChange(value: string) {
    nicknameCheckVersion.current += 1;
    setNickname(value);
    setCheckedNickname('');
    setNicknameCheckState('idle');
    setNicknameSubmitted(false);
    setMessage('');
    setErrorMessage('');
  }

  async function handleCheckNickname() {
    const candidate = nickname.trim();
    if (candidate === profile?.nickname) return;
    if (candidate.length < 2 || candidate.length > 30) {
      setNicknameSubmitted(true);
      return;
    }

    const version = ++nicknameCheckVersion.current;
    setNicknameCheckState('checking');
    setCheckedNickname('');
    setNicknameSubmitted(false);
    try {
      const response = await checkNickname(candidate);
      if (version !== nicknameCheckVersion.current) return;
      setNicknameCheckState(response.available ? 'available' : 'taken');
      setCheckedNickname(response.available ? candidate : '');
    } catch {
      if (version !== nicknameCheckVersion.current) return;
      setNicknameCheckState('error');
    }
  }

  async function handleProfileSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setMessage('');
    setErrorMessage('');
    setNicknameSubmitted(true);

    if (!profile || (!currentNicknameUnchanged && (trimmedNickname.length < 2 || !nicknameCheckPassed))) return;

    setSavingProfile(true);

    try {
      const response = await updateUserProfile({ nickname: trimmedNickname });
      setProfile(response);
      setNickname(response.nickname);
      setCheckedNickname('');
      setNicknameCheckState('idle');
      setNicknameSubmitted(false);

      const savedUser = getSavedUser();
      if (savedUser) {
        updateSavedUser({
          ...savedUser,
          id: response.userId,
          email: response.email,
          nickname: response.nickname,
          loginType: response.loginType,
        });
      }

      setMessage('닉네임이 수정되었습니다.');
    } catch (error) {
      if (error instanceof ApiRequestError && error.code === 'DUPLICATE_NICKNAME') {
        setNicknameCheckState('taken');
        setCheckedNickname('');
      } else {
        setErrorMessage(error instanceof Error ? error.message : '닉네임 수정에 실패했습니다.');
      }
    } finally {
      setSavingProfile(false);
    }
  }

  async function handleSettingsSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSavingSettings(true);
    setMessage('');
    setErrorMessage('');

    try {
      const response = await updateNotificationSettings(settings);
      const normalizedResponse = normalizeNotificationSetting(response);
      setSettings(normalizedResponse);
      setProfile((current) => (current ? { ...current, notificationSetting: normalizedResponse } : current));
      setMessage('알림 설정이 저장되었습니다.');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '알림 설정 저장에 실패했습니다.');
    } finally {
      setSavingSettings(false);
    }
  }

  function updateSetting<K extends keyof NotificationSetting>(key: K, value: NotificationSetting[K]) {
    setSettings((current) => ({ ...current, [key]: value }));
  }

  function resetPasswordChangeState() {
    setCurrentPasswordVerified(false);
    setNewPassword('');
    setNewPasswordConfirm('');
    setNewPasswordTouched(false);
    setPasswordError('');
  }

  function resetWithdrawalState() {
    setWithdrawalConfirmation('');
    setWithdrawalCurrentPassword('');
    setShowWithdrawalPassword(false);
    setWithdrawalError('');
  }

  function openWithdrawalModal() {
    resetWithdrawalState();
    setWithdrawalModalOpen(true);
  }

  function closeWithdrawalModal() {
    if (withdrawing) {
      return;
    }

    setWithdrawalModalOpen(false);
    resetWithdrawalState();
  }

  function getWithdrawalErrorMessage(error: unknown) {
    if (error instanceof ApiRequestError) {
      switch (error.code) {
        case 'WITHDRAWAL_CONFIRMATION_MISMATCH':
          return '탈퇴 확인 문구가 일치하지 않습니다.';
        case 'PASSWORD_MISMATCH':
          return '비밀번호가 일치하지 않습니다.';
        case 'ADMIN_WITHDRAWAL_NOT_ALLOWED':
          return '관리자 계정은 이 기능으로 탈퇴할 수 없습니다.';
        case 'ACCOUNT_SUSPENDED':
          return '이용이 제한된 계정입니다.';
        default:
          return error.status === 401
            ? '로그인 정보가 만료되었습니다. 다시 로그인해 주세요.'
            : '회원 탈퇴를 완료하지 못했습니다. 잠시 후 다시 시도해 주세요.';
      }
    }

    return '회원 탈퇴를 완료하지 못했습니다. 잠시 후 다시 시도해 주세요.';
  }

  async function handleWithdrawal() {
    if (!canWithdraw) {
      return;
    }

    setWithdrawing(true);
    setWithdrawalError('');

    try {
      await withdrawAccount({
        confirmation: withdrawalConfirmation,
        ...(requiresWithdrawalPassword ? { currentPassword: withdrawalCurrentPassword } : {}),
      });
      resetWithdrawalState();
      logout();
      navigate('/login', {
        replace: true,
        state: { notice: '회원 탈퇴가 완료되었습니다. 재가입은 7일 후 가능합니다.' },
      });
    } catch (error) {
      setWithdrawalCurrentPassword('');
      setWithdrawalError(getWithdrawalErrorMessage(error));
    } finally {
      setWithdrawing(false);
    }
  }

  useEffect(() => {
    if (!withdrawalModalOpen) {
      return undefined;
    }

    const focusFrame = window.requestAnimationFrame(() => withdrawalConfirmationInputRef.current?.focus());
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !withdrawing) {
        setWithdrawalModalOpen(false);
        setWithdrawalConfirmation('');
        setWithdrawalCurrentPassword('');
        setShowWithdrawalPassword(false);
        setWithdrawalError('');
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.cancelAnimationFrame(focusFrame);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [withdrawalModalOpen, withdrawing]);

  async function handleCurrentPasswordVerify() {
    setPasswordError('');

    if (!currentPassword) {
      setPasswordError('현재 비밀번호를 입력해주세요.');
      return;
    }

    setVerifyingPassword(true);
    try {
      const response = await verifyCurrentPassword({ currentPassword });
      if (response.verified) {
        setCurrentPasswordVerified(true);
      }
    } catch {
      setCurrentPasswordVerified(false);
      setPasswordError('현재 비밀번호가 올바르지 않습니다.');
    } finally {
      setVerifyingPassword(false);
    }
  }

  async function handlePasswordChange(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPasswordError('');

    if (!currentPasswordVerified) {
      setPasswordError('현재 비밀번호를 확인해주세요.');
      return;
    }
    if (!newPasswordValid) {
      setPasswordError(newPassword.length > 100
        ? '비밀번호는 100자 이하로 입력해주세요.'
        : '비밀번호는 8자 이상, 특수문자를 포함해야 합니다.');
      return;
    }
    if (!newPasswordConfirm || passwordMismatch) {
      setPasswordError('비밀번호가 일치하지 않습니다.');
      return;
    }
    if (newPassword === currentPassword) {
      setPasswordError('기존 비밀번호와 다른 비밀번호를 입력해주세요.');
      return;
    }

    setChangingPassword(true);
    try {
      await updatePassword({ currentPassword, newPassword, newPasswordConfirm });
      resetPasswordChangeState();
      setCurrentPassword('');
      logout();
      navigate('/login', { replace: true });
    } catch (error) {
      const message = error instanceof Error ? error.message : '';
      if (message.includes('different')) {
        setPasswordError('기존 비밀번호와 다른 비밀번호를 입력해주세요.');
      } else if (message.includes('confirmation')) {
        setPasswordError('비밀번호가 일치하지 않습니다.');
      } else {
        setPasswordError('비밀번호 변경에 실패했습니다. 다시 시도해주세요.');
      }
    } finally {
      setChangingPassword(false);
    }
  }

  if (loading) {
    return (
      <main className="page account-view">
        <header className="account-heading"><h1>마이페이지</h1><p>내 계정과 알림 설정을 관리하세요.</p></header>
        <StatusMessage>마이페이지 정보를 불러오는 중입니다.</StatusMessage>
      </main>
    );
  }

  if (!profile) {
    return (
      <main className="page account-view">
        <header className="account-heading"><h1>마이페이지</h1><p>내 계정과 알림 설정을 관리하세요.</p></header>
        {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}
        <EmptyState title="계정 정보를 표시할 수 없습니다." description="잠시 후 다시 시도해주세요." />
      </main>
    );
  }

  return (
    <main className="page account-view">
      <header className="account-heading"><h1>마이페이지</h1><p>내 계정과 알림 설정을 관리하세요.</p></header>

      {message && <StatusMessage tone="success">{message}</StatusMessage>}
      {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      <section className="account-grid">
        <Card className="account-profile-card">
          <div className="account-profile-summary">
            <span className="account-avatar" aria-hidden="true">{profile.nickname.slice(0, 1)}</span>
            <div><h2>{profile.nickname}</h2><p>{profile.email}</p><Badge tone="lavender">{profile.loginType}</Badge></div>
          </div>
          <div className="account-section-heading">
            <div>
              <h2>기본 정보</h2>
              <p>이메일은 로그인에 사용되며 변경할 수 없습니다.</p>
            </div>
            <Badge tone="lavender">{profile.loginType}</Badge>
          </div>

          <dl className="account-summary">
            {profile.name && <div><dt>이름</dt><dd>{profile.name}</dd></div>}
            <div>
              <dt>이메일</dt>
              <dd title={profile.email}>{profile.email}</dd>
            </div>
            <div>
              <dt>카카오 로그인</dt>
              <dd>{profile.kakaoLinked ? '연결됨' : '미연결'}</dd>
            </div>
            <div>
              <dt>카카오톡 챗봇</dt>
              <dd>{profile.chatbotLinked ? '연결됨' : '미연결'}</dd>
            </div>
          </dl>

          <form className="account-form" onSubmit={handleProfileSubmit}>
            <div className="account-nickname-field">
              <label htmlFor="profile-nickname">닉네임</label>
              <div className="account-nickname-row">
                <input
                  aria-describedby={nicknameFeedback ? 'profile-nickname-feedback' : undefined}
                  aria-invalid={nicknameFeedbackIsError}
                  id="profile-nickname"
                  maxLength={30}
                  onChange={(event) => handleNicknameChange(event.target.value)}
                  type="text"
                  value={nickname}
                />
                <Button disabled={currentNicknameUnchanged || nicknameCheckState === 'checking' || savingProfile}
                  onClick={handleCheckNickname} variant="secondary">
                  {nicknameCheckState === 'checking' ? '확인 중' : '중복 확인'}
                </Button>
              </div>
              {nicknameFeedback && <p className={`account-inline-feedback ${nicknameFeedbackIsError ? 'is-error' : 'is-success'}`}
                id="profile-nickname-feedback" role={nicknameFeedbackIsError ? 'alert' : 'status'}>{nicknameFeedback}</p>}
            </div>
            <Button disabled={savingProfile || nicknameCheckState === 'checking'} type="submit">
              {savingProfile ? '저장 중' : '닉네임 저장'}
            </Button>
          </form>
        </Card>

        <Card className="account-password-card">
          <div className="account-section-heading">
            <div>
              <h2>비밀번호 변경</h2>
              <p>현재 비밀번호를 확인한 뒤 새 비밀번호로 변경할 수 있어요.</p>
            </div>
          </div>

          {profile.loginType === 'KAKAO' ? (
            <p className="account-password-notice">카카오 계정으로 가입한 사용자는 별도의 비밀번호를 사용하지 않아요.</p>
          ) : (
            <form className="account-form account-password-form" noValidate onSubmit={handlePasswordChange}>
              <label>
                현재 비밀번호
                <span className="password-field">
                  <input
                    autoComplete="current-password"
                    onChange={(event) => {
                      setCurrentPassword(event.target.value);
                      resetPasswordChangeState();
                    }}
                    type={showCurrentPassword ? 'text' : 'password'}
                    value={currentPassword}
                  />
                  <button
                    aria-label={showCurrentPassword ? '현재 비밀번호 숨기기' : '현재 비밀번호 보기'}
                    className="password-toggle"
                    onClick={() => setShowCurrentPassword((current) => !current)}
                    type="button"
                  >
                    <PasswordVisibilityIcon visible={showCurrentPassword} />
                  </button>
                </span>
              </label>

              <Button disabled={verifyingPassword} onClick={handleCurrentPasswordVerify} type="button" variant="secondary">
                {verifyingPassword ? '확인 중' : '현재 비밀번호 확인'}
              </Button>

              {currentPasswordVerified && (
                <>
                  <p className="account-password-confirmed">현재 비밀번호가 확인되었습니다.</p>
                  <label>
                    새 비밀번호
                    <span className="password-field">
                      <input
                        autoComplete="new-password"
                        aria-describedby="account-new-password-help"
                        aria-invalid={newPasswordTouched && !newPasswordValid}
                        onChange={(event) => {
                          setNewPassword(event.target.value);
                          setNewPasswordTouched(true);
                          setPasswordError('');
                        }}
                        type={showNewPassword ? 'text' : 'password'}
                        value={newPassword}
                      />
                      <button
                        aria-label={showNewPassword ? '새 비밀번호 숨기기' : '새 비밀번호 보기'}
                        className="password-toggle"
                        onClick={() => setShowNewPassword((current) => !current)}
                        type="button"
                      >
                        <PasswordVisibilityIcon visible={showNewPassword} />
                      </button>
                    </span>
                    <small className={`account-password-helper${newPasswordTouched ? newPasswordValid ? ' is-success' : ' is-error' : ''}`}
                      id="account-new-password-help">{newPasswordHelp}</small>
                  </label>

                  <label>
                    새 비밀번호 확인
                    <span className="password-field">
                      <input
                        autoComplete="new-password"
                        aria-describedby={passwordMismatch ? 'account-password-mismatch' : undefined}
                        aria-invalid={passwordMismatch}
                        onChange={(event) => {
                          setNewPasswordConfirm(event.target.value);
                          setPasswordError('');
                        }}
                        type={showNewPasswordConfirm ? 'text' : 'password'}
                        value={newPasswordConfirm}
                      />
                      <button
                        aria-label={showNewPasswordConfirm ? '새 비밀번호 확인 숨기기' : '새 비밀번호 확인 보기'}
                        className="password-toggle"
                        onClick={() => setShowNewPasswordConfirm((current) => !current)}
                        type="button"
                      >
                        <PasswordVisibilityIcon visible={showNewPasswordConfirm} />
                      </button>
                    </span>
                    {passwordMismatch && <small className="account-inline-feedback is-error" id="account-password-mismatch"
                      role="alert">비밀번호가 일치하지 않습니다.</small>}
                  </label>

                  <Button disabled={!canChangePassword} type="submit">
                    {changingPassword ? '변경 중' : '비밀번호 변경'}
                  </Button>
                </>
              )}

              {passwordError && <p className="account-password-message is-error">{passwordError}</p>}
            </form>
          )}
        </Card>

        <Card className="account-settings-card">
          <div className="account-section-heading">
            <div>
              <h2>앱 알림</h2>
              <p>보유 제품의 기한을 기준으로 D-90, D-60, D-30, D-7, D-Day에 알림을 만들어요.</p>
            </div>
          </div>

          <form className="account-form" onSubmit={handleSettingsSubmit}>
            <div className="account-notification-info">
              <strong>기한 알림</strong>
              <p>D-90, D-60, D-30, D-7, D-Day에 자동으로 알려드려요.</p>
            </div>

            <label className="account-toggle">
              <input
                checked={settings.expiredAlertEnabled}
                onChange={(event) => updateSetting('expiredAlertEnabled', event.target.checked)}
                type="checkbox"
              />
              <span><strong>기한 경과 후 관리 알림</strong><small>기한이 지난 제품을 알려드리고, 필요한 경우 계속 사용할지 결정할 수 있도록 안내해요.</small></span>
            </label>

            <div className="account-time">
              <span>알림 받을 시간</span>
              <NotificationTimePicker value={settings.alertTime} onChange={(value) => updateSetting('alertTime', value)} />
              <small>기본 알림 시간은 오전 7시예요.</small>
            </div>

            <Button disabled={savingSettings} type="submit">
              {savingSettings ? '저장 중' : '알림 설정 저장'}
            </Button>
          </form>
        </Card>
      </section>

      <section aria-labelledby="withdrawal-title" className="account-account-management">
        <Card className="account-withdrawal-card">
          <div className="account-withdrawal-copy">
            <p className="eyebrow">Account management</p>
            <h2 id="withdrawal-title">회원 탈퇴</h2>
            <p>탈퇴하면 등록한 제품, 알림, 이미지, 소셜·챗봇 연결을 포함한 모든 정보가 삭제됩니다.</p>
            <p>삭제된 정보는 복구할 수 없습니다.</p>
            <p>동일한 이메일 또는 카카오 계정으로는 탈퇴 후 7일이 지나야 다시 가입할 수 있습니다.</p>
          </div>
          <div className="account-withdrawal-actions">
            <Button onClick={openWithdrawalModal} variant="danger">회원 탈퇴</Button>
          </div>
        </Card>
      </section>

      {withdrawalModalOpen && (
        <div
          className="account-modal-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) {
              closeWithdrawalModal();
            }
          }}
        >
          <section
            aria-describedby="withdrawal-modal-description"
            aria-labelledby="withdrawal-modal-title"
            aria-modal="true"
            className="account-modal"
            role="dialog"
          >
            <div className="account-modal__header">
              <p className="eyebrow">Account management</p>
              <h2 id="withdrawal-modal-title">정말 탈퇴하시겠어요?</h2>
              <p id="withdrawal-modal-description">탈퇴하면 모든 회원 정보와 사용자 데이터가 삭제되며 복구할 수 없습니다.</p>
            </div>

            <ul className="account-modal__notice-list">
              <li>등록한 제품, 알림, 이미지, 소셜·챗봇 연결이 모두 삭제됩니다.</li>
              <li>동일한 이메일 또는 카카오 계정으로는 7일 후에 다시 가입할 수 있습니다.</li>
            </ul>

            <div className="account-modal__fields">
              <label htmlFor="withdrawal-confirmation">
                확인 문구
                <input
                  autoComplete="off"
                  id="withdrawal-confirmation"
                  onChange={(event) => {
                    setWithdrawalConfirmation(event.target.value);
                    setWithdrawalError('');
                  }}
                  placeholder="탈퇴합니다"
                  ref={withdrawalConfirmationInputRef}
                  type="text"
                  value={withdrawalConfirmation}
                />
                <small>계속하려면 “탈퇴합니다”를 정확히 입력해주세요.</small>
              </label>

              {requiresWithdrawalPassword && (
                <label htmlFor="withdrawal-current-password">
                  현재 비밀번호
                  <span className="password-field">
                    <input
                      autoComplete="current-password"
                      id="withdrawal-current-password"
                      onChange={(event) => {
                        setWithdrawalCurrentPassword(event.target.value);
                        setWithdrawalError('');
                      }}
                      type={showWithdrawalPassword ? 'text' : 'password'}
                      value={withdrawalCurrentPassword}
                    />
                    <button
                      aria-label={showWithdrawalPassword ? '현재 비밀번호 숨기기' : '현재 비밀번호 보기'}
                      className="password-toggle"
                      onClick={() => setShowWithdrawalPassword((current) => !current)}
                      type="button"
                    >
                      <PasswordVisibilityIcon visible={showWithdrawalPassword} />
                    </button>
                  </span>
                </label>
              )}
            </div>

            {withdrawalError && (
              <StatusMessage aria-live="assertive" tone="error">{withdrawalError}</StatusMessage>
            )}

            <div className="account-modal__actions">
              <Button disabled={withdrawing} onClick={closeWithdrawalModal} variant="secondary">취소</Button>
              <Button disabled={!canWithdraw} onClick={handleWithdrawal} variant="danger">
                {withdrawing ? '처리 중...' : '회원 탈퇴'}
              </Button>
            </div>
          </section>
        </div>
      )}
    </main>
  );
}
