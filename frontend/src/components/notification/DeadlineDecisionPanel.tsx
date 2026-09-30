import { useEffect, useRef, useState } from 'react';
import type { UsageDeadlinePolicy } from '../../api/productApi';
import { formatDeadlineDate } from '../../utils/deadline';
import { Button } from '../ui/Button';

type DeadlineDecisionPanelProps = {
  recommendedUseByDate: string;
  expirationDate: string;
  defaultPolicy: UsageDeadlinePolicy;
  isPending: boolean;
  onConfirm: (policy: UsageDeadlinePolicy) => Promise<void>;
  onClose: () => void;
};

function getPolicyDescription(policy: UsageDeadlinePolicy) {
  return policy === 'EXPIRATION_DATE'
    ? '이제 유통기한을 기준으로 관리합니다.'
    : '이제 개봉 후 사용기한을 기준으로 관리합니다.';
}

export function DeadlineDecisionPanel({
  recommendedUseByDate,
  expirationDate,
  defaultPolicy,
  isPending,
  onConfirm,
  onClose,
}: DeadlineDecisionPanelProps) {
  const [selectedPolicy, setSelectedPolicy] = useState<UsageDeadlinePolicy>(defaultPolicy);
  const [completedPolicy, setCompletedPolicy] = useState<UsageDeadlinePolicy | null>(null);
  const [errorMessage, setErrorMessage] = useState('');
  const closeTimerRef = useRef<number | null>(null);

  useEffect(() => {
    setSelectedPolicy(defaultPolicy);
  }, [defaultPolicy]);

  useEffect(() => () => {
    if (closeTimerRef.current !== null) window.clearTimeout(closeTimerRef.current);
  }, []);

  async function handleConfirm() {
    setErrorMessage('');
    try {
      await onConfirm(selectedPolicy);
      setCompletedPolicy(selectedPolicy);
      closeTimerRef.current = window.setTimeout(onClose, 1600);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : '기한 기준을 변경하지 못했습니다.');
    }
  }

  if (completedPolicy) {
    return (
      <section className="notification-item__decision-success" aria-live="polite" role="status">
        <span aria-hidden="true">✓</span>
        <div>
          <strong>기한 기준을 변경했어요.</strong>
          <p>{getPolicyDescription(completedPolicy)}</p>
        </div>
      </section>
    );
  }

  return (
    <section className="notification-item__decision-panel" aria-label="기한 기준 선택">
      <strong>기한 기준 선택</strong>
      <button className={selectedPolicy === 'RECOMMENDED_DATE' ? 'is-selected' : ''} type="button" onClick={() => setSelectedPolicy('RECOMMENDED_DATE')}>
        <span>개봉 후 사용기한</span><time>{formatDeadlineDate(recommendedUseByDate)}</time>
      </button>
      <button className={selectedPolicy === 'EXPIRATION_DATE' ? 'is-selected' : ''} type="button" onClick={() => setSelectedPolicy('EXPIRATION_DATE')}>
        <span>유통기한</span><time>{formatDeadlineDate(expirationDate)}</time>
      </button>
      <div className="notification-item__decision-actions">
        <Button size="sm" disabled={isPending} type="button" onClick={() => void handleConfirm()}>확인</Button>
        <button disabled={isPending} type="button" onClick={onClose}>취소</button>
      </div>
      {errorMessage && <p className="notification-item__decision-error" role="alert">{errorMessage}</p>}
    </section>
  );
}
