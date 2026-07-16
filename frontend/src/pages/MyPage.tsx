import { FormEvent, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  getUserProfile,
  updatePassword,
  updateNotificationSettings,
  updateUserProfile,
  verifyCurrentPassword,
  type NotificationSetting,
  type UserProfile,
} from '../api/userApi';
import { getSavedUser, logout, updateSavedUser } from '../auth/authStore';
import { PasswordVisibilityIcon } from '../components/auth/PasswordVisibilityIcon';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

const defaultNotificationSetting: NotificationSetting = {
  expiryAlertEnabled: true,
  expiryAlertDays: 30,
  alertTime: '07:00',
  expiredAlertEnabled: true,
  chatbotAlertEnabled: false,
};

export function MyPage() {
  const navigate = useNavigate();
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [nickname, setNickname] = useState('');
  const [settings, setSettings] = useState<NotificationSetting>(defaultNotificationSetting);
  const [loading, setLoading] = useState(true);
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingSettings, setSavingSettings] = useState(false);
  const [message, setMessage] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [newPasswordConfirm, setNewPasswordConfirm] = useState('');
  const [currentPasswordVerified, setCurrentPasswordVerified] = useState(false);
  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showNewPasswordConfirm, setShowNewPasswordConfirm] = useState(false);
  const [verifyingPassword, setVerifyingPassword] = useState(false);
  const [changingPassword, setChangingPassword] = useState(false);
  const [passwordMessage, setPasswordMessage] = useState('');
  const [passwordError, setPasswordError] = useState('');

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
        setSettings(normalizeNotificationSetting(response.notificationSetting));
      })
      .catch((error) => {
        setErrorMessage(error instanceof Error ? error.message : '마이페이지 정보를 불러오지 못했습니다.');
      })
      .finally(() => setLoading(false));
  }, []);

  async function handleProfileSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSavingProfile(true);
    setMessage('');
    setErrorMessage('');

    try {
      const response = await updateUserProfile({ nickname });
      setProfile(response);
      setNickname(response.nickname);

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
      setErrorMessage(error instanceof Error ? error.message : '닉네임 수정에 실패했습니다.');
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
    setPasswordMessage('');
    setPasswordError('');
  }

  async function handleCurrentPasswordVerify() {
    setPasswordMessage('');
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
        setPasswordMessage('현재 비밀번호가 확인되었습니다.');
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
    setPasswordMessage('');
    setPasswordError('');

    if (!currentPasswordVerified) {
      setPasswordError('현재 비밀번호를 확인해주세요.');
      return;
    }
    if (!newPassword || !/[^A-Za-z0-9]/.test(newPassword) || newPassword.length < 8) {
      setPasswordError('비밀번호는 8자 이상, 특수문자를 포함해야 합니다.');
      return;
    }
    if (newPassword !== newPasswordConfirm) {
      setPasswordError('새 비밀번호가 일치하지 않습니다.');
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
        setPasswordError('새 비밀번호가 일치하지 않습니다.');
      } else {
        setPasswordError('비밀번호 변경에 실패했습니다. 다시 시도해주세요.');
      }
    } finally {
      setChangingPassword(false);
    }
  }

  if (loading) {
    return (
      <main className="page">
        <PageTitle title="마이페이지" eyebrow="Account" description="내 계정과 알림 설정을 확인하고 있어요." />
        <StatusMessage>마이페이지 정보를 불러오는 중입니다.</StatusMessage>
      </main>
    );
  }

  if (!profile) {
    return (
      <main className="page">
        <PageTitle title="마이페이지" eyebrow="Account" />
        {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}
        <EmptyState title="계정 정보를 표시할 수 없습니다." description="잠시 후 다시 시도해주세요." />
      </main>
    );
  }

  return (
    <main className="page">
      <PageTitle
        title="마이페이지"
        eyebrow="Account"
        description="기본 정보, 알림 기준, 카카오 연결 상태를 한 곳에서 확인합니다."
      />

      {message && <StatusMessage tone="success">{message}</StatusMessage>}
      {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      <section className="mypage-grid">
        <Card className="mypage-profile-card">
          <div className="section-title-row">
            <div>
              <h2>기본 정보</h2>
              <p>이메일은 로그인 식별자로 사용되어 이번 단계에서는 수정하지 않습니다.</p>
            </div>
            <Badge tone="lavender">{profile.loginType}</Badge>
          </div>

          <dl className="profile-summary-list">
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

          <form className="stack-form" onSubmit={handleProfileSubmit}>
            <label>
              닉네임
              <input
                maxLength={30}
                minLength={2}
                onChange={(event) => setNickname(event.target.value)}
                required
                type="text"
                value={nickname}
              />
            </label>
            <Button disabled={savingProfile} type="submit">
              {savingProfile ? '저장 중' : '닉네임 저장'}
            </Button>
          </form>
        </Card>

        <Card className="mypage-password-card">
          <div className="section-title-row">
            <div>
              <h2>비밀번호 변경</h2>
              <p>현재 비밀번호를 확인한 뒤 새 비밀번호로 변경할 수 있어요.</p>
            </div>
          </div>

          {profile.loginType === 'KAKAO' ? (
            <p className="mypage-password-notice">카카오 계정으로 가입한 사용자는 별도의 비밀번호를 사용하지 않아요.</p>
          ) : (
            <form className="stack-form mypage-password-form" noValidate onSubmit={handlePasswordChange}>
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
                  <p className="mypage-password-confirmed">현재 비밀번호가 확인되었습니다.</p>
                  <label>
                    새 비밀번호
                    <span className="password-field">
                      <input
                        autoComplete="new-password"
                        onChange={(event) => setNewPassword(event.target.value)}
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
                    <small>비밀번호는 8자 이상, 특수문자를 포함해야 합니다.</small>
                  </label>

                  <label>
                    새 비밀번호 확인
                    <span className="password-field">
                      <input
                        autoComplete="new-password"
                        onChange={(event) => setNewPasswordConfirm(event.target.value)}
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
                  </label>

                  <Button disabled={changingPassword} type="submit">
                    {changingPassword ? '변경 중' : '비밀번호 변경'}
                  </Button>
                </>
              )}

              {passwordMessage && <p className="mypage-password-message is-success">{passwordMessage}</p>}
              {passwordError && <p className="mypage-password-message is-error">{passwordError}</p>}
            </form>
          )}
        </Card>

        <Card>
          <div className="section-title-row">
            <div>
              <h2>앱 알림</h2>
              <p>보유 제품의 기한을 기준으로 D-90, D-60, D-30, D-7, D-Day에 알림을 만들어요.</p>
            </div>
            <Badge tone={settings.expiryAlertEnabled ? 'success' : 'neutral'}>
              {settings.expiryAlertEnabled ? '알림 사용' : '알림 꺼짐'}
            </Badge>
          </div>

          <form className="stack-form" onSubmit={handleSettingsSubmit}>
            <label className="toggle-row">
              <input
                checked={settings.expiryAlertEnabled}
                onChange={(event) => updateSetting('expiryAlertEnabled', event.target.checked)}
                type="checkbox"
              />
              <span>유통기한 알림을 받을게요</span>
            </label>

            <label className="notification-time-field">
              알림 받을 시간
              <input
                onChange={(event) => updateSetting('alertTime', event.target.value)}
                required
                step={60}
                type="time"
                value={settings.alertTime}
              />
              <small>기본 알림 시간은 오전 7시예요.</small>
            </label>

            <label className="toggle-row">
              <input
                checked={settings.chatbotAlertEnabled}
                onChange={(event) => updateSetting('chatbotAlertEnabled', event.target.checked)}
                type="checkbox"
              />
              <span>카카오톡 챗봇 알림 받기</span>
            </label>

            <Button disabled={savingSettings} type="submit">
              {savingSettings ? '저장 중' : '알림 설정 저장'}
            </Button>
          </form>
        </Card>
      </section>
    </main>
  );
}
