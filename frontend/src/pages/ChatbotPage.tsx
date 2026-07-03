import { useEffect, useState } from 'react';
import {
  disconnectKakaoChatbot,
  getKakaoChatbotChannelUrl,
  issueKakaoChatbotConnectionCode,
} from '../api/chatbotApi';
import { Badge } from '../components/ui/Badge';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

export function ChatbotPage() {
  const [connectionCode, setConnectionCode] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [channelUrl, setChannelUrl] = useState('');
  const [message, setMessage] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    getKakaoChatbotChannelUrl()
      .then((response) => setChannelUrl(response.channelUrl))
      .catch((error) => {
        setErrorMessage(error instanceof Error ? error.message : '카카오톡 채널 URL을 불러오지 못했습니다.');
      });
  }, []);

  async function handleIssueCode() {
    setLoading(true);
    setMessage('');
    setErrorMessage('');

    try {
      const response = await issueKakaoChatbotConnectionCode();
      setConnectionCode(response.code);
      setExpiresAt(response.expiresAt);
      setMessage('연결 코드가 발급되었습니다. 카카오톡 챗봇에 아래 문장을 입력해 주세요.');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '연결 코드 발급에 실패했습니다.');
    } finally {
      setLoading(false);
    }
  }

  async function handleDisconnect() {
    setLoading(true);
    setMessage('');
    setErrorMessage('');

    try {
      await disconnectKakaoChatbot();
      setConnectionCode('');
      setExpiresAt('');
      setMessage('카카오톡 챗봇 연결을 해제했습니다.');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '챗봇 연결 해제에 실패했습니다.');
    } finally {
      setLoading(false);
    }
  }

  function handleOpenChannel() {
    if (channelUrl) {
      window.open(channelUrl, '_blank', 'noopener,noreferrer');
    }
  }

  return (
    <main className="page">
      <PageTitle
        actions={
          <button disabled={!channelUrl} onClick={handleOpenChannel} type="button">
            카카오톡 채널 열기
          </button>
        }
        description="웹앱에서 연결 코드를 발급하고 카카오톡 챗봇에 입력하면 BeautyShelf 계정과 챗봇 사용자를 연결합니다."
        eyebrow="KakaoTalk"
        title="챗봇 연결"
      />

      {message && <StatusMessage tone="success">{message}</StatusMessage>}
      {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      <section className="chatbot-layout">
        <article className="chatbot-connect-panel">
          <div className="section-title-row">
            <div>
              <h2>연결 상태</h2>
              <p>연결 코드는 10분 동안만 사용할 수 있습니다.</p>
            </div>
            <Badge tone={connectionCode ? 'warning' : 'neutral'}>{connectionCode ? '코드 발급됨' : '미연결'}</Badge>
          </div>

          {connectionCode ? (
            <div className="connection-code-box">
              <small>카카오톡 챗봇에 아래 문장을 그대로 입력하세요.</small>
              <strong>연결 {connectionCode}</strong>
              <span>만료 시간: {expiresAt.replace('T', ' ')}</span>
            </div>
          ) : (
            <div className="chatbot-empty-code">
              <strong>아직 발급된 연결 코드가 없습니다.</strong>
              <span>코드를 발급한 뒤 카카오톡 챗봇에 “연결 코드” 형식으로 입력해 주세요.</span>
            </div>
          )}

          <div className="chatbot-actions">
            <button disabled={loading} onClick={handleIssueCode} type="button">
              {loading ? '처리 중' : '연결 코드 발급'}
            </button>
            <button className="danger" disabled={loading} onClick={handleDisconnect} type="button">
              연결 해제
            </button>
          </div>
        </article>

        <article className="chatbot-guide-panel">
          <div>
            <Badge tone="lavender">Kakao Skill Webhook</Badge>
            <h2>카카오톡에서 바로 조회</h2>
            <p>
              연결 완료 후에는 카카오톡 챗봇에서 임박 제품, 만료 제품, 사용중 제품, 오늘 먼저 쓸 제품을 조회할 수 있습니다.
            </p>
          </div>
          <div className="chatbot-command-list">
            <span>연결 A7K29P</span>
            <span>임박 제품 알려줘</span>
            <span>만료 제품 보여줘</span>
            <span>오늘 뭐부터 써야 해?</span>
          </div>
        </article>
      </section>
    </main>
  );
}
