import { getApi, postApi } from './client';

export type ChatbotConnectionCodeResponse = {
  code: string;
  expiresAt: string;
};

export type KakaoChannelUrlResponse = {
  channelUrl: string;
};

export function issueKakaoChatbotConnectionCode() {
  return postApi<ChatbotConnectionCodeResponse, Record<string, never>>(
    '/api/chatbot/kakao/connection-code',
    {},
  );
}

export function disconnectKakaoChatbot() {
  return postApi<void, Record<string, never>>('/api/chatbot/kakao/disconnect', {});
}

export function getKakaoChatbotChannelUrl() {
  return getApi<KakaoChannelUrlResponse>('/api/chatbot/kakao/channel-url');
}
