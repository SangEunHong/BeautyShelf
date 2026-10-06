import { getApi, patchApi, postApi } from './client';
import type { LoginType } from './authApi';

export type NotificationSetting = {
  expiryAlertEnabled: boolean;
  alertTime: string;
  expiredAlertEnabled: boolean;
  chatbotAlertEnabled: boolean;
};

export type UserProfile = {
  userId: number;
  email: string;
  nickname: string;
  name: string | null;
  gender: 'MALE' | 'FEMALE' | null;
  loginType: LoginType;
  kakaoLinked: boolean;
  chatbotLinked: boolean;
  notificationSetting: NotificationSetting;
};

export type UpdateUserProfileRequest = {
  nickname: string;
};

export type UpdateNotificationSettingRequest = NotificationSetting;

export type VerifyCurrentPasswordRequest = {
  currentPassword: string;
};

export type VerifyCurrentPasswordResponse = {
  verified: boolean;
};

export type UpdatePasswordRequest = {
  currentPassword: string;
  newPassword: string;
  newPasswordConfirm: string;
};

export type WithdrawalRequest = {
  confirmation: string;
  currentPassword?: string;
};

export function getUserProfile() {
  return getApi<UserProfile>('/api/users/me/profile');
}

export function updateUserProfile(request: UpdateUserProfileRequest) {
  return patchApi<UserProfile, UpdateUserProfileRequest>('/api/users/me/profile', request);
}

export function getNotificationSettings() {
  return getApi<NotificationSetting>('/api/users/me/notification-settings');
}

export function updateNotificationSettings(request: UpdateNotificationSettingRequest) {
  return patchApi<NotificationSetting, UpdateNotificationSettingRequest>('/api/users/me/notification-settings', request);
}

export function verifyCurrentPassword(request: VerifyCurrentPasswordRequest) {
  return postApi<VerifyCurrentPasswordResponse, VerifyCurrentPasswordRequest>('/api/users/me/password/verify', request);
}

export function updatePassword(request: UpdatePasswordRequest) {
  return patchApi<void, UpdatePasswordRequest>('/api/users/me/password', request);
}

export function withdrawAccount(request: WithdrawalRequest) {
  return postApi<void, WithdrawalRequest>('/api/users/me/withdrawal', request, {
    skipUnauthorizedRedirect: true,
  });
}
