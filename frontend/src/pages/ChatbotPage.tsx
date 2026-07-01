import { useEffect, useState } from 'react';
import {
  disconnectKakaoChatbot,
  getKakaoChatbotChannelUrl,
  issueKakaoChatbotConnectionCode,
} from '../api/chatbotApi';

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
      <div className="page-header">
        <div>
          <p className="eyebrow">KakaoTalk</p>
          <h1>챗봇 연결</h1>
        </div>
        <button disabled={!channelUrl} onClick={handleOpenChannel} type="button">
          카카오톡 채널 열기
        </button>
      </div>

      <section className="panel-form">
        <h2>연결 코드</h2>
        <p className="muted">
          로그인한 BeautyShelf 계정을 카카오톡 챗봇과 연결합니다. 코드는 10분 동안만 사용할 수 있습니다.
        </p>

        {connectionCode ? (
          <div className="connection-code-box">
            <strong>연결 {connectionCode}</strong>
            <span>만료 시간: {expiresAt.replace('T', ' ')}</span>
          </div>
        ) : (
          <p className="muted">아직 발급된 연결 코드가 없습니다.</p>
        )}

        {message && <p className="status success">{message}</p>}
        {errorMessage && <p className="status error">{errorMessage}</p>}

        <div className="action-row">
          <button disabled={loading} onClick={handleIssueCode} type="button">
            {loading ? '처리 중' : '연결 코드 발급'}
          </button>
          <button className="danger" disabled={loading} onClick={handleDisconnect} type="button">
            연결 해제
          </button>
        </div>
      </section>
    </main>
  );
}
