import { useCallback, useEffect, useRef, useState } from 'react';
import {
  disconnectKakaoChatbot,
  getKakaoChatbotChannelUrl,
  issueKakaoChatbotConnectionCode,
} from '../api/chatbotApi';
import { getUserProfile, type UserProfile } from '../api/userApi';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import '../styles/chatbot.css';
import { StatusMessage } from '../components/ui/StatusMessage';
import { AppIcon } from '../components/ui/AppIcon';

type ConnectionState = 'DISCONNECTED' | 'PENDING' | 'CONNECTED' | 'EXPIRED';
type CommandCategoryId = 'today' | 'expiry' | 'products' | 'registration' | 'account' | 'help';
type PendingConnectionCode = { code: string; expiresAt: string };

const commandCategories: Array<{
  id: CommandCategoryId;
  label: string;
  description: string;
  commands: Array<{ text: string; description: string }>;
}> = [
  {
    id: 'today',
    label: '오늘의 추천',
    description: '보유 제품 중 권장 사용기한이 가까운 제품을 먼저 확인합니다.',
    commands: [{ text: '오늘 뭐부터 써야 해?', description: '먼저 사용해야 할 보유분을 기한 순으로 확인해요.' }],
  },
  {
    id: 'expiry',
    label: '기한 관리',
    description: '기한이 30일 이내로 남았거나 이미 지난 보유분을 확인합니다.',
    commands: [
      { text: '임박 제품 알려줘', description: '사용기한이 30일 이내인 제품을 확인해요.' },
      { text: '만료 제품 보여줘', description: '사용기한이 지난 제품을 확인해요.' },
    ],
  },
  {
    id: 'products',
    label: '제품 조회',
    description: '등록한 보유 제품과 현재 사용 중인 제품을 확인합니다.',
    commands: [
      { text: '내 제품 목록', description: '보유 중인 제품을 최대 5개까지 확인해요.' },
      { text: '사용중인 제품 보여줘', description: '현재 사용 중인 보유분을 확인해요.' },
    ],
  },
  {
    id: 'registration',
    label: '제품 등록',
    description: '제품 등록 안내를 보거나, 내 제품 정보로 간편 등록하는 형식을 확인합니다.',
    commands: [
      { text: '제품 등록', description: '챗봇 간편 등록과 웹앱 등록 방법을 안내해요.' },
      { text: '간편 등록 방법', description: '브랜드·제품명·날짜 등을 입력하는 형식과 예시를 확인해요.' },
    ],
  },
  {
    id: 'account',
    label: '계정 연결',
    description: '연결 코드 입력 방법과 현재 연결 상태를 확인하거나 챗봇 연결을 해제합니다.',
    commands: [
      { text: '연결', description: '웹에서 발급한 코드를 입력하는 형식을 안내해요.' },
      { text: '연결 상태', description: 'BeautyShelf 계정이 연결되어 있는지 확인해요.' },
      { text: '연결 해제', description: '현재 카카오톡 챗봇 연결을 해제해요.' },
    ],
  },
  {
    id: 'help',
    label: '도움말',
    description: '연결된 계정에서 챗봇에 물어볼 수 있는 주요 명령을 확인합니다.',
    commands: [{ text: '도움말', description: '챗봇에서 사용할 수 있는 명령 예시를 확인해요.' }],
  },
];

function getExpiryTimestamp(expiresAt: string) {
  const timestamp = new Date(expiresAt).getTime();
  return Number.isNaN(timestamp) ? null : timestamp;
}

function formatRemainingTime(expiresAt: string, currentTime: number) {
  const timestamp = getExpiryTimestamp(expiresAt);
  if (timestamp === null) return '';

  const remainingSeconds = Math.max(0, Math.ceil((timestamp - currentTime) / 1000));
  const minutes = Math.floor(remainingSeconds / 60);
  const seconds = remainingSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, '0')}`;
}

function getStateMeta(state: ConnectionState) {
  switch (state) {
    case 'PENDING':
      return { label: '연결 대기 중', tone: 'warning' as const };
    case 'CONNECTED':
      return { label: '연결 완료', tone: 'success' as const };
    case 'EXPIRED':
      return { label: '코드 만료', tone: 'danger' as const };
    default:
      return { label: '연결되지 않음', tone: 'neutral' as const };
  }
}

function fallbackCopy(value: string) {
  const textarea = document.createElement('textarea');
  textarea.value = value;
  textarea.setAttribute('readonly', '');
  textarea.style.left = '-9999px';
  textarea.style.position = 'fixed';
  document.body.appendChild(textarea);
  textarea.select();
  const copied = document.execCommand('copy');
  document.body.removeChild(textarea);
  if (!copied) throw new Error('COPY_FAILED');
}

function pendingCodeStorageKey(userId: number) {
  return `beautyshelf.chatbot.pending-code.${userId}`;
}

function readPendingCode(userId: number): PendingConnectionCode | null {
  try {
    const value = sessionStorage.getItem(pendingCodeStorageKey(userId));
    if (!value) return null;
    const parsed = JSON.parse(value) as PendingConnectionCode;
    return parsed.code && parsed.expiresAt ? parsed : null;
  } catch {
    return null;
  }
}

function savePendingCode(userId: number, pendingCode: PendingConnectionCode) {
  sessionStorage.setItem(pendingCodeStorageKey(userId), JSON.stringify(pendingCode));
}

function clearPendingCode(userId?: number) {
  if (userId !== undefined) sessionStorage.removeItem(pendingCodeStorageKey(userId));
}

export function ChatbotPage() {
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [connectionCode, setConnectionCode] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [channelUrl, setChannelUrl] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<CommandCategoryId>('today');
  const [message, setMessage] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [loading, setLoading] = useState(true);
  const [issuingCode, setIssuingCode] = useState(false);
  const [disconnectModalOpen, setDisconnectModalOpen] = useState(false);
  const [disconnecting, setDisconnecting] = useState(false);
  const [disconnectError, setDisconnectError] = useState('');
  const [currentTime, setCurrentTime] = useState(Date.now());
  const disconnectButtonRef = useRef<HTMLButtonElement>(null);
  const disconnectCancelButtonRef = useRef<HTMLButtonElement>(null);

  const expiryTimestamp = connectionCode && expiresAt ? getExpiryTimestamp(expiresAt) : null;
  const connectionState: ConnectionState = profile?.chatbotLinked
    ? 'CONNECTED'
    : connectionCode
      ? expiryTimestamp !== null && expiryTimestamp <= currentTime ? 'EXPIRED' : 'PENDING'
      : 'DISCONNECTED';
  const stateMeta = getStateMeta(connectionState);
  const selectedCommands = commandCategories.find((category) => category.id === selectedCategory) ?? commandCategories[0];
  const connectionPhrase = connectionCode ? `연결 ${connectionCode}` : '';

  const refreshProfile = useCallback(async () => {
    try {
      const nextProfile = await getUserProfile();
      setProfile(nextProfile);
      if (nextProfile.chatbotLinked) {
        clearPendingCode(nextProfile.userId);
        setConnectionCode('');
        setExpiresAt('');
      }
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '연결 상태를 확인하지 못했습니다. 잠시 후 다시 시도해 주세요.');
    }
  }, []);

  const closeDisconnectModal = useCallback(() => {
    if (disconnecting) return;
    setDisconnectModalOpen(false);
    setDisconnectError('');
    window.requestAnimationFrame(() => disconnectButtonRef.current?.focus());
  }, [disconnecting]);

  useEffect(() => {
    let active = true;
    setLoading(true);

    Promise.all([getUserProfile(), getKakaoChatbotChannelUrl()])
      .then(([nextProfile, channel]) => {
        if (!active) return;
        setProfile(nextProfile);
        setChannelUrl(channel.channelUrl);
        if (nextProfile.chatbotLinked) {
          clearPendingCode(nextProfile.userId);
          return;
        }
        const pendingCode = readPendingCode(nextProfile.userId);
        if (pendingCode) {
          setConnectionCode(pendingCode.code);
          setExpiresAt(pendingCode.expiresAt);
          setCurrentTime(Date.now());
        }
      })
      .catch((error) => {
        if (!active) return;
        setErrorMessage(error instanceof Error ? error.message : '챗봇 연결 정보를 불러오지 못했습니다.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (connectionState !== 'PENDING') return undefined;

    const countdownTimer = window.setInterval(() => setCurrentTime(Date.now()), 1000);
    const pollingTimer = window.setInterval(() => {
      void refreshProfile();
    }, 4000);

    return () => {
      window.clearInterval(countdownTimer);
      window.clearInterval(pollingTimer);
    };
  }, [connectionState, refreshProfile]);

  useEffect(() => {
    if (!message) return undefined;

    const timeoutId = window.setTimeout(() => setMessage(''), 3000);
    return () => window.clearTimeout(timeoutId);
  }, [message]);
  useEffect(() => {
    if (!disconnectModalOpen) return undefined;

    const focusFrame = window.requestAnimationFrame(() => disconnectCancelButtonRef.current?.focus());
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !disconnecting) {
        closeDisconnectModal();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.cancelAnimationFrame(focusFrame);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [closeDisconnectModal, disconnectModalOpen, disconnecting]);

  async function handleIssueCode() {
    setIssuingCode(true);
    setMessage('');
    setErrorMessage('');

    try {
      const response = await issueKakaoChatbotConnectionCode();
      setProfile((current) => (current ? { ...current, chatbotLinked: false } : current));
      setConnectionCode(response.code);
      setExpiresAt(response.expiresAt);
      if (profile) savePendingCode(profile.userId, response);
      setCurrentTime(Date.now());
      setMessage('연결 코드를 발급했습니다. 카카오톡 채널에 입력해 주세요.');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '연결 코드 발급에 실패했습니다.');
    } finally {
      setIssuingCode(false);
    }
  }

  async function handleCopy(value: string, successMessage: string) {
    setMessage('');
    setErrorMessage('');
    try {
      if (navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(value);
      } else {
        fallbackCopy(value);
      }
      setMessage(successMessage);
    } catch {
      try {
        fallbackCopy(value);
        setMessage(successMessage);
      } catch {
        setErrorMessage('복사하지 못했습니다. 다시 시도해 주세요.');
      }
    }
  }

  function handleOpenChannel() {
    if (channelUrl) {
      window.open(channelUrl, '_blank', 'noopener,noreferrer');
    }
  }

  function openDisconnectModal() {
    setDisconnectError('');
    setDisconnectModalOpen(true);
  }

  async function handleDisconnect() {
    setDisconnecting(true);
    setDisconnectError('');

    try {
      await disconnectKakaoChatbot();
      setProfile((current) => (current ? { ...current, chatbotLinked: false } : current));
      clearPendingCode(profile?.userId);
      setConnectionCode('');
      setExpiresAt('');
      setDisconnectModalOpen(false);
      setMessage('카카오톡 챗봇 연결을 해제했습니다.');
      window.requestAnimationFrame(() => disconnectButtonRef.current?.focus());
    } catch (error) {
      setDisconnectError(error instanceof Error ? error.message : '챗봇 연결 해제에 실패했습니다.');
    } finally {
      setDisconnecting(false);
    }
  }

  if (loading) {
    return (
      <main className="page bot-view-page">
        <header className="bot-view-page-heading"><h1>챗봇 연결</h1><p>카카오톡 채널과 BeautyShelf 계정을 연결해 만료 예정 제품과 오늘 먼저 사용할 제품을 빠르게 확인하세요.</p></header>
        <StatusMessage>챗봇 연결 정보를 불러오는 중입니다.</StatusMessage>
      </main>
    );
  }

  return (
    <main className="page bot-view-page">
      <header className="bot-view-page-heading"><h1>챗봇 연결</h1><p>카카오톡 채널과 BeautyShelf 계정을 연결해 만료 예정 제품과 오늘 먼저 사용할 제품을 빠르게 확인하세요.</p></header>

      {message && <StatusMessage aria-live="polite" tone="success">{message}</StatusMessage>}
      {errorMessage && <StatusMessage aria-live="polite" role="alert" tone="error">{errorMessage}</StatusMessage>}

      <section className="bot-view-connection-layout">
        <article className="ui-card ui-card--default bot-view-connection-card">
          <div className="bot-view-connection-card__heading">
            <div>
              <span className="bot-view-icon" aria-hidden="true"><AppIcon name="chat" /></span><p className="ui-eyebrow">CONNECTION</p>
              <h2>{connectionState === 'DISCONNECTED' ? '카카오톡과 연결하기' : connectionState === 'PENDING' ? '연결 코드를 발급했어요' : connectionState === 'EXPIRED' ? '연결 코드가 만료되었어요' : '카카오톡 연결 완료'}</h2>
              <p>{connectionState === 'DISCONNECTED'
                ? '카카오톡에서 제품 상태와 사용기한을 빠르게 확인할 수 있어요.'
                : connectionState === 'PENDING'
                  ? '카카오톡에 아래 문장을 그대로 입력해 주세요.'
                  : connectionState === 'EXPIRED'
                    ? '새 연결 코드를 발급해 다시 연결해 주세요.'
                    : 'BeautyShelf 계정과 카카오톡 채널이 연결되어 있어요.'}</p>
            </div>
            <Badge tone={stateMeta.tone}>{stateMeta.label}</Badge>
          </div>

          {connectionState === 'DISCONNECTED' && (
            <div className="bot-view-connection-card__empty">
              <Button disabled={issuingCode} onClick={() => void handleIssueCode()}>
                {issuingCode ? '발급 중' : '연결 코드 발급'}
              </Button>
            </div>
          )}

          {connectionState === 'PENDING' && (
            <div className="bot-view-connection-card__pending">
              <div className="bot-view-code-box">
                <span>카카오톡 입력 문구</span>
                <strong>{connectionPhrase}</strong>
                <div>
                  <b>남은 시간 {formatRemainingTime(expiresAt, currentTime)}</b>
                  <Button size="sm" variant="secondary" onClick={() => void handleCopy(connectionPhrase, '연결 문구를 복사했습니다.')} type="button">연결 문구 복사</Button>
                </div>
              </div>
              <p className="bot-view-security-notice">이 코드는 한 번만 사용할 수 있습니다.</p>
              <div className="bot-view-connection-card__actions">
                <Button disabled={!channelUrl} onClick={handleOpenChannel} variant="kakao">카카오톡 채널 열기</Button>
                <Button disabled={issuingCode} onClick={() => void handleIssueCode()} variant="ghost">
                  {issuingCode ? '발급 중' : '새 코드 발급'}
                </Button>
              </div>
            </div>
          )}

          {connectionState === 'EXPIRED' && (
            <div className="bot-view-connection-card__empty">
              <strong>연결 코드가 만료되었습니다.</strong>
              <span>기존 코드는 더 이상 사용할 수 없습니다. 새 코드를 발급해 다시 연결해 주세요.</span>
              <Button disabled={issuingCode} onClick={() => void handleIssueCode()}>
                {issuingCode ? '발급 중' : '새 코드 발급'}
              </Button>
            </div>
          )}

          {connectionState === 'CONNECTED' && (
            <div className="bot-view-connection-card__connected">
              <div>
                <strong>이제 카카오톡에서 제품 상태와 사용기한을 조회할 수 있습니다.</strong>
              </div>
              <div className="bot-view-connection-card__connected-actions">
                <Button disabled={!channelUrl} onClick={handleOpenChannel} variant="kakao">카카오톡 채널 열기</Button>
                <Button className="bot-view-disconnect-button" onClick={openDisconnectModal} ref={disconnectButtonRef} variant="ghost">연결 해제</Button>
              </div>
            </div>
          )}
        </article>

        <div className="bot-view-command-column">
          {connectionState !== 'CONNECTED' && (
            <article className="ui-card ui-card--default bot-view-guide-card">
              <div>
                <p className="ui-eyebrow">HOW IT WORKS</p>
                <h2>연결 방법</h2>
                <p>연결 코드를 발급한 뒤 카카오톡에 <strong>연결 ABC123</strong> 형식으로 입력해 주세요.</p>
              </div>
              <ol>
                <li><span>1</span><div><strong>연결 코드 발급</strong><p>웹에서 연결 코드를 발급합니다.</p></div></li>
                <li><span>2</span><div><strong>카카오톡 채널 열기</strong><p>카카오톡 채널을 열어 채팅을 시작합니다.</p></div></li>
                <li><span>3</span><div><strong>연결 문구 입력</strong><p>‘연결 ABC123’처럼 연결 다음에 한 칸을 띄워 입력합니다.</p></div></li>
              </ol>
            </article>
          )}
          <article className="ui-card ui-card--default bot-view-command-card">
            <div className="bot-view-command-card__heading">
              <p className="ui-eyebrow">COMMANDS</p>
              <h2>무엇을 확인할까요?</h2>
              <p>카테고리를 선택하면 카카오톡에서 사용할 수 있는 명령어를 확인할 수 있습니다.</p>
            </div>
            <div aria-label="챗봇 명령어 카테고리" className="bot-view-command-tabs" role="group">
              {commandCategories.map((category) => (
                <button
                  aria-pressed={selectedCategory === category.id}
                  className={selectedCategory === category.id ? 'is-selected' : ''}
                  key={category.id}
                  onClick={() => setSelectedCategory(category.id)}
                  type="button"
                >
                  {category.label}
                </button>
              ))}
            </div>
            <section aria-live="polite" className="bot-view-command-panel">
              <div>
                <h3>{selectedCommands.label}</h3>
                <p>{selectedCommands.description}</p>
              </div>
              <div className="bot-view-command-list">
                {selectedCommands.commands.map((command) => (
                  <button aria-label={`${command.text} 복사`} key={command.text}
                    onClick={() => void handleCopy(command.text, '명령어를 복사했습니다.')} type="button">
                    <span className="bot-view-command-list__content">
                      <strong>{command.text}</strong>
                      <span>{command.description}</span>
                    </span>
                    <small aria-hidden="true">복사</small>
                  </button>
                ))}
              </div>
              <p className="bot-view-command-panel__tip">명령어를 눌러 복사한 뒤 카카오톡 채팅창에 붙여넣어 보세요.</p>
            </section>
          </article>
        </div>
      </section>

      {disconnectModalOpen && (
        <div
          className="bot-view-disconnect-modal-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget && !disconnecting) closeDisconnectModal();
          }}
        >
          <section
            aria-describedby="chatbot-disconnect-modal-description"
            aria-labelledby="chatbot-disconnect-modal-title"
            aria-modal="true"
            className="bot-view-disconnect-modal"
            role="dialog"
          >
            <div>
              <p className="ui-eyebrow">KAKAOTALK</p>
              <h2 id="chatbot-disconnect-modal-title">챗봇 연결을 해제할까요?</h2>
              <p id="chatbot-disconnect-modal-description">연결을 해제하면 카카오톡에서 BeautyShelf 제품을 조회할 수 없습니다. 언제든 다시 연결할 수 있습니다.</p>
            </div>
            {disconnectError && <StatusMessage role="alert" tone="error">{disconnectError}</StatusMessage>}
            <div className="bot-view-disconnect-modal__actions">
              <Button disabled={disconnecting} onClick={closeDisconnectModal} ref={disconnectCancelButtonRef} variant="secondary">취소</Button>
              <Button disabled={disconnecting} onClick={() => void handleDisconnect()} variant="danger">
                {disconnecting ? '해제 중' : '연결 해제'}
              </Button>
            </div>
          </section>
        </div>
      )}
    </main>
  );
}
