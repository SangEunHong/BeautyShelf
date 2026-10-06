import { postPublicApi } from './client';

export type FindIdRequest = {
  name: string;
  nickname: string;
};

export type EmailLookupVerifyRequest = FindIdRequest & { code: string };

export type FindIdResponse = {
  maskedEmails: string[];
  message: string;
};

export type PasswordResetRequest = {
  email: string;
};

export type PasswordResetCodeVerifyRequest = {
  email: string;
  code: string;
};

export type PasswordResetCodeVerifyResponse = {
  verified: boolean;
  resetToken: string;
};

export type PasswordResetConfirmRequest = {
  resetToken: string;
  newPassword: string;
  newPasswordConfirm: string;
};

export type PasswordResetResponse = {
  message: string;
};

export type EmailVerificationResponse = {
  verified: boolean;
  message: string;
};

export function findId(request: FindIdRequest) {
  return postPublicApi<FindIdResponse, FindIdRequest>('/api/auth/find-id', request);
}

export function sendEmailLookupCode(request: FindIdRequest) {
  return postPublicApi<EmailVerificationResponse, FindIdRequest>('/api/auth/find-id/code/send', request);
}

export function verifyEmailLookupCode(request: EmailLookupVerifyRequest) {
  return postPublicApi<{ email: string }, EmailLookupVerifyRequest>('/api/auth/find-id/code/verify', request);
}

/** @deprecated The code-based flow should be used by new callers. */
export function requestPasswordReset(request: PasswordResetRequest) {
  return postPublicApi<PasswordResetResponse, PasswordResetRequest>('/api/auth/password-reset/request', request);
}

export function sendPasswordResetCode(request: PasswordResetRequest) {
  return postPublicApi<EmailVerificationResponse, PasswordResetRequest>('/api/auth/password-reset/code/send', request);
}

export function verifyPasswordResetCode(request: PasswordResetCodeVerifyRequest) {
  return postPublicApi<PasswordResetCodeVerifyResponse, PasswordResetCodeVerifyRequest>(
    '/api/auth/password-reset/code/verify',
    request,
  );
}

export function confirmPasswordReset(request: PasswordResetConfirmRequest) {
  return postPublicApi<PasswordResetResponse, PasswordResetConfirmRequest>('/api/auth/password-reset/confirm', request);
}
