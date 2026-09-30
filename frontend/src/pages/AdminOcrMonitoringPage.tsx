import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  getAdminOcrDailyUsage,
  getAdminOcrLogs,
  getAdminOcrMemberUsage,
  getAdminOcrMonitoringSummary,
  type AdminOcrLog,
  type AdminOcrMemberUsage,
  type AdminOcrMonitoringSummary,
} from '../api/adminApi';
import { ApiRequestError, getApiErrorMessage } from '../api/client';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/admin-ocr-monitoring.css';

const emptySummary: AdminOcrMonitoringSummary = {
  todayUsage: 0, todayLimit: 0, monthlyUsage: 0, monthlyLimit: 0,
  successRate: 0, averageDurationMs: 0,
  limits: { userMinute: 0, userDaily: 0, globalDaily: 0, globalMonthly: 0 },
};

function formatCompactDateTime(value: string) {
  const date = new Date(value);
  const pad = (part: number) => String(part).padStart(2, '0');
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function formatDuration(durationMs: number) {
  return durationMs >= 1000 ? `${(durationMs / 1000).toFixed(1)}초` : `${durationMs}ms`;
}

function statusLabel(status: AdminOcrLog['status']) {
  return status === 'SUCCESS' ? '성공' : status === 'FAILED' ? '실패' : '진행 중';
}

function memberLabel(userId: number, nickname?: string | null) {
  const name = nickname?.trim();
  return name ? `${name} (#${userId})` : `회원 #${userId}`;
}

export function AdminOcrMonitoringPage() {
  const [params, setParams] = useSearchParams();
  const page = Math.max(0, Number(params.get('page') ?? 0) || 0);
  const memberPage = Math.max(0, Number(params.get('memberPage') ?? 0) || 0);
  const selectedUserId = params.get('userId') ? Number(params.get('userId')) : undefined;
  const [summary, setSummary] = useState<AdminOcrMonitoringSummary>(emptySummary);
  const [daily, setDaily] = useState<Array<{ date: string; count: number }>>([]);
  const [logs, setLogs] = useState<{ content: AdminOcrLog[]; totalElements: number; totalPages: number; first: boolean; last: boolean } | null>(null);
  const [members, setMembers] = useState<{ content: AdminOcrMemberUsage[]; totalElements: number; totalPages: number; first: boolean; last: boolean } | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    Promise.all([getAdminOcrMonitoringSummary(), getAdminOcrDailyUsage(), getAdminOcrLogs(page, 20, selectedUserId), getAdminOcrMemberUsage(memberPage, 20)])
      .then(([nextSummary, nextDaily, nextLogs, nextMembers]) => {
        if (!active) return;
        setSummary(nextSummary);
        setDaily(nextDaily);
        setLogs(nextLogs);
        setMembers(nextMembers);
      })
      .catch((reason) => {
        if (!active) return;
        setError(reason instanceof ApiRequestError && reason.code === 'ACCESS_DENIED'
          ? 'OCR 모니터링을 조회할 권한이 없습니다.'
          : getApiErrorMessage(reason, 'OCR 모니터링을 불러오지 못했습니다.'));
      })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [page, memberPage, selectedUserId]);

  const maxDaily = Math.max(1, ...daily.map((item) => item.count));
  const dailyTotal = useMemo(() => daily.reduce((sum, item) => sum + item.count, 0), [daily]);
  function movePage(nextPage: number) {
    const next = new URLSearchParams(params);
    if (nextPage <= 0) next.delete('page'); else next.set('page', String(nextPage));
    setParams(next);
  }
  function moveMemberPage(nextPage: number) {
    const next = new URLSearchParams(params);
    if (nextPage <= 0) next.delete('memberPage'); else next.set('memberPage', String(nextPage));
    setParams(next);
  }
  function selectMember(userId: number) {
    const next = new URLSearchParams(params);
    next.set('userId', String(userId));
    next.delete('page');
    setParams(next);
  }
  function clearMemberFilter() {
    const next = new URLSearchParams(params);
    next.delete('userId');
    next.delete('page');
    setParams(next);
  }

  return <section className="page admin-page admin-ocr-monitoring-page">
    <header className="admin-ocr-monitoring-heading">
      <p className="ui-eyebrow">OCR OPERATIONS</p>
      <h1>OCR 모니터링</h1>
      <p>사진 자동입력 사용량과 최근 처리 상태를 확인하세요.</p>
    </header>
    {loading && <div className="admin-list-skeleton" aria-label="OCR 모니터링을 불러오는 중"><i /><i /><i /></div>}
    {!loading && error && <StatusMessage role="alert" tone="error">{error}</StatusMessage>}
    {!loading && !error && <>
      <section className="admin-ocr-monitoring-kpis" aria-label="OCR 핵심 지표">
        <Kpi label="오늘 OCR 사용량" value={`${summary.todayUsage.toLocaleString()} / ${summary.todayLimit.toLocaleString()}`} tone="violet" />
        <Kpi label="이번 달 OCR 사용량" value={`${summary.monthlyUsage.toLocaleString()} / ${summary.monthlyLimit.toLocaleString()}`} tone="blue" />
        <Kpi label="성공률" value={`${summary.successRate.toFixed(1)}%`} tone="green" />
        <Kpi label="평균 처리시간" value={`${Math.round(summary.averageDurationMs).toLocaleString()}ms`} tone="amber" />
      </section>
      <div className="admin-ocr-monitoring-grid">
        <section className="ui-card admin-ocr-monitoring-chart" aria-labelledby="ocr-daily-heading">
          <div className="admin-ocr-monitoring-section-heading"><div><p className="ui-eyebrow">LAST 7 DAYS</p><h2 id="ocr-daily-heading">최근 7일 사용량</h2></div><span>{dailyTotal.toLocaleString()}건</span></div>
          <div className="admin-ocr-monitoring-bars">{daily.map((item) => <div className="admin-ocr-monitoring-bar" key={item.date} title={`${item.date}: ${item.count}건`}><span style={{ height: `${Math.max(6, (item.count / maxDaily) * 150)}px` }} /><strong>{item.count}</strong><small>{item.date.slice(5)}</small></div>)}</div>
        </section>
        <section className="ui-card admin-ocr-monitoring-limits" aria-labelledby="ocr-limits-heading">
          <div className="admin-ocr-monitoring-section-heading"><div><p className="ui-eyebrow">LIMITS</p><h2 id="ocr-limits-heading">현재 OCR 제한</h2></div></div>
          <dl><dt>사용자 분당</dt><dd>{summary.limits.userMinute}회</dd><dt>사용자 일일</dt><dd>{summary.limits.userDaily}회</dd><dt>서비스 일일</dt><dd>{summary.limits.globalDaily}회</dd><dt>서비스 월간</dt><dd>{summary.limits.globalMonthly.toLocaleString()}회</dd></dl>
        </section>
      </div>
      <div className="admin-ocr-monitoring-lower-grid">
      <section className="ui-card admin-ocr-monitoring-table-wrap admin-ocr-monitoring-members" aria-labelledby="ocr-members-heading">
        <div className="admin-ocr-monitoring-section-heading"><div><p className="ui-eyebrow">BY MEMBER</p><h2 id="ocr-members-heading">회원별 OCR 사용량</h2></div><span>총 {members?.totalElements.toLocaleString() ?? 0}명</span></div>
        {!members || members.content.length === 0 ? <EmptyState className="ui-empty-state--compact" title="표시할 회원별 사용량이 없어요" description="OCR 사용 기록이 있는 회원이 없습니다." /> : <div className="admin-ocr-monitoring-member-scroll"><div className="admin-ocr-monitoring-member-list">{members.content.map((member) => <button className="admin-ocr-monitoring-member-row" key={member.userId} type="button" onClick={() => selectMember(member.userId)}><span><small>회원</small><strong>{memberLabel(member.userId, member.nickname)}</strong></span><span><small>오늘 사용</small><strong>{member.todayUsage} / {summary.limits.userDaily}</strong></span><span><small>이번 달 사용</small><strong>{member.monthlyUsage}회</strong></span><span><small>성공</small><strong>{member.successCount}회</strong></span><span><small>실패</small><strong>{member.failureCount}회</strong></span><span><small>마지막 사용</small><time>{formatCompactDateTime(member.lastUsed)}</time></span></button>)}</div></div>}
        {members && members.totalPages > 1 && <div className="admin-pagination"><button disabled={members.first} type="button" onClick={() => moveMemberPage(memberPage - 1)}>이전</button><strong>{memberPage + 1} / {members.totalPages}</strong><button disabled={members.last} type="button" onClick={() => moveMemberPage(memberPage + 1)}>다음</button></div>}
      </section>
      <section className="ui-card admin-ocr-monitoring-table-wrap" aria-labelledby="ocr-logs-heading">
        <div className="admin-ocr-monitoring-section-heading"><div><p className="ui-eyebrow">REQUEST LOG</p><h2 id="ocr-logs-heading">최근 OCR 요청</h2>{selectedUserId && <p className="admin-ocr-monitoring-filter">{memberLabel(selectedUserId, logs?.content.find((log) => log.userId === selectedUserId)?.nickname)}만 보는 중 <button type="button" onClick={clearMemberFilter}>필터 해제</button></p>}</div><span>총 {logs?.totalElements.toLocaleString() ?? 0}건</span></div>
        {!logs || logs.content.length === 0 ? <EmptyState className="ui-empty-state--compact" title="표시할 OCR 요청이 없어요" description="아직 기록된 OCR 요청이 없습니다." /> : <div className="admin-ocr-monitoring-log-scroll"><div className="admin-ocr-monitoring-log-list">{logs.content.map((log) => <div className="admin-ocr-monitoring-log-row" key={log.id}><span><small>요청 시간</small><time>{formatCompactDateTime(log.createdAt)}</time></span><span><small>회원</small><strong>{memberLabel(log.userId, log.nickname)}</strong></span><span><small>상태</small><b className={`is-${log.status.toLowerCase()}`}>{statusLabel(log.status)}</b></span><span><small>감지 필드</small><strong>{log.detectedFieldCount}개</strong></span><span><small>처리시간</small><strong>{formatDuration(log.durationMs)}</strong></span><span><small>실패 코드</small><strong>{log.failureCode ?? '—'}</strong></span></div>)}</div></div>}
      </section>
      {logs && logs.totalPages > 1 && <div className="admin-pagination"><button disabled={logs.first} type="button" onClick={() => movePage(page - 1)}>이전</button><strong>{page + 1} / {logs.totalPages}</strong><button disabled={logs.last} type="button" onClick={() => movePage(page + 1)}>다음</button></div>}
      </div>
    </>}
  </section>;
}

function Kpi({ label, value, tone }: { label: string; value: string; tone: string }) {
  return <article className={`admin-ocr-monitoring-kpi admin-ocr-monitoring-kpi--${tone}`}><span>{label}</span><strong>{value}</strong></article>;
}
