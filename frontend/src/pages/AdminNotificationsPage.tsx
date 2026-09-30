import { type FormEvent, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  getAdminNotificationDeliveries,
  getAdminNotificationSummary,
  type AdminNotificationDelivery,
  type AdminNotificationDeliveryParams,
  type AdminNotificationDeliveryStatus,
  type AdminNotificationSummary,
  type AdminNotificationType,
} from '../api/adminApi';
import { ApiRequestError, getApiErrorMessage } from '../api/client';
import { AppIcon } from '../components/ui/AppIcon';
import { CustomSelect } from '../components/ui/CustomSelect';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/admin-notifications.css';

const typeOptions = [
  { value: '', label: '전체 알림 유형' }, { value: 'D_90', label: '유통기한 90일 전' },
  { value: 'D_60', label: '유통기한 60일 전' }, { value: 'D_30', label: '유통기한 30일 전' },
  { value: 'D_7', label: '유통기한 7일 전' }, { value: 'D_DAY', label: '당일 알림' }, { value: 'EXPIRED', label: '만료 알림' },
  { value: 'OPEN_AFTER_EXPIRY_DECISION', label: '개봉 후 사용기한 알림' },
];
const statusOptions: Array<{ value: string; label: string }> = [
  { value: '', label: '전체' }, { value: 'PENDING', label: '예정' }, { value: 'SUCCESS', label: '성공' }, { value: 'FAILED', label: '실패' },
];
const emptySummary: AdminNotificationSummary = { scheduledToday: 0, success: 0, failed: 0, total: 0, byType: {} as AdminNotificationSummary['byType'] };

function formatDateTime(value: string) { const date = new Date(value); const pad = (part: number) => String(part).padStart(2, '0'); return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`; }
const typeLabels: Record<AdminNotificationType, string> = {
  D_90: '유통기한 90일 전', D_60: '유통기한 60일 전', D_30: '유통기한 30일 전',
  D_7: '유통기한 7일 전', D_DAY: '당일 알림', EXPIRED: '만료 알림',
  OPEN_AFTER_EXPIRY_DECISION: '개봉 후 사용기한 알림',
};
function typeLabel(type: AdminNotificationType) { return typeLabels[type]; }

export function AdminNotificationsPage() {
  const [params, setParams] = useSearchParams();
  const query = params.get('query') ?? '';
  const type = (params.get('type') ?? '') as AdminNotificationType | '';
  const status = (params.get('status') ?? '') as AdminNotificationDeliveryStatus | '';
  const from = params.get('from') ?? '';
  const to = params.get('to') ?? '';
  const page = Number(params.get('page') ?? 0) || 0;
  const [draftQuery, setDraftQuery] = useState(query);
  const [summary, setSummary] = useState<AdminNotificationSummary>(emptySummary);
  const [data, setData] = useState<{ content: AdminNotificationDelivery[]; totalElements: number; totalPages: number; first: boolean; last: boolean } | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  useEffect(() => setDraftQuery(query), [query]);
  useEffect(() => {
    let active = true; setLoading(true); setError('');
    const filters: AdminNotificationDeliveryParams = { query, type: type || undefined, status: status || undefined, from: from || undefined, to: to || undefined, page, size: 20 };
    Promise.all([getAdminNotificationSummary(), getAdminNotificationDeliveries(filters)])
      .then(([nextSummary, nextData]) => { if (active) { setSummary(nextSummary); setData(nextData); } })
      .catch((reason) => { if (active) setError(reason instanceof ApiRequestError && reason.code === 'ACCESS_DENIED' ? '알림 현황을 조회할 권한이 없습니다.' : getApiErrorMessage(reason, '알림 현황을 불러오지 못했습니다.')); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [query, type, status, from, to, page]);
  function update(next: Record<string, string | number | undefined>) { const copy = new URLSearchParams(params); Object.entries(next).forEach(([key, value]) => value === undefined || value === '' ? copy.delete(key) : copy.set(key, String(value))); setParams(copy); }
  function submit(event: FormEvent) { event.preventDefault(); update({ query: draftQuery.trim(), page: 0 }); }
  const typeCards = useMemo(() => (['D_90', 'D_30', 'D_DAY', 'EXPIRED'] as AdminNotificationType[]).map((key) => ({ key, label: typeLabel(key), data: summary.byType[key] ?? { total: 0, success: 0, failed: 0 } })), [summary]);
  return <section className="page admin-page admin-notifications-page">
    <section className="admin-notifications-summary" aria-label="발송 요약"><SummaryCard label="오늘 발송 예정" value={summary.scheduledToday} /><SummaryCard label="발송 성공" value={summary.success} tone="success" /><SummaryCard label="발송 실패" value={summary.failed} tone="danger" /><SummaryCard label="전체 발송 건수" value={summary.total} tone="primary" /></section>
    <section className="admin-notifications-type-grid" aria-label="알림 유형 요약">{typeCards.map((card) => <article className={`admin-notification-type-card admin-notification-type-card--${card.key.toLowerCase()}`} key={card.key}><span className="admin-notification-type-card__badge">{card.label}</span><strong>{card.data.total}<small>건</small></strong><div><span>성공 {card.data.success}</span><span>실패 {card.data.failed}</span></div></article>)}</section>
    {summary.failed > 0 && <div className="admin-notifications-alert" role="alert"><span className="admin-notifications-alert__dot" />현재 발송 실패 {summary.failed}건이 있습니다. 실패 사유를 확인하세요.</div>}
    <section className="admin-notifications-toolbar"><form onSubmit={submit}><label className="admin-notifications-search"><AppIcon name="search" /><input aria-label="회원명 또는 제품명 검색" placeholder="회원명, 제품명 검색" type="search" value={draftQuery} onChange={(event) => setDraftQuery(event.target.value)} /></label></form><CustomSelect className="admin-notifications-type-select" options={typeOptions} value={type} onChange={(value) => update({ type: value, page: 0 })} /><div className="admin-notifications-status-filter">{statusOptions.map((option) => <button className={option.value === status ? 'is-active' : ''} key={option.value} type="button" onClick={() => update({ status: option.value, page: 0 })}>{option.label}</button>)}</div><div className="admin-notifications-date-range"><input aria-label="시작 날짜" type="date" value={from} onChange={(event) => update({ from: event.target.value, page: 0 })} /><span className="admin-notifications-date-separator" aria-hidden="true">~</span><input aria-label="종료 날짜" type="date" value={to} onChange={(event) => update({ to: event.target.value, page: 0 })} /></div><button className="admin-notifications-reset" type="button" onClick={() => setParams({})}>초기화</button></section>
    <div className="admin-notifications-count">총 {data?.totalElements?.toLocaleString() ?? 0}건</div>
    {loading && <div className="admin-list-skeleton" aria-label="알림 목록을 불러오는 중"><i /><i /><i /></div>}
    {!loading && error && <StatusMessage role="alert" tone="error">{error}</StatusMessage>}
    {!loading && !error && data && (data.content.length === 0 ? <EmptyState className="ui-empty-state--compact" title="표시할 발송 이력이 없어요" description="선택한 조건에 맞는 알림 발송 이력이 없습니다." /> : <section className="ui-card admin-notifications-table-wrap"><div className="admin-notifications-table" role="table"><div className="admin-notifications-table__head" role="row"><span>발송 일시</span><span>회원</span><span>제품명</span><span>알림 유형</span><span>상태</span></div>{data.content.map((item) => <DeliveryRow item={item} key={item.id} />)}</div></section>)}
    {data && data.totalPages > 1 && <div className="admin-pagination"><button disabled={data.first} type="button" onClick={() => update({ page: Math.max(0, page - 1) })}>이전</button><strong>{page + 1} / {data.totalPages}</strong><button disabled={data.last} type="button" onClick={() => update({ page: page + 1 })}>다음</button></div>}
  </section>;
}
function SummaryCard({ label, value, tone = '' }: { label: string; value: number; tone?: string }) { return <article className={`admin-notifications-summary__card ${tone ? `is-${tone}` : ''}`}><span>{label}</span><strong>{value.toLocaleString()}</strong></article>; }
function DeliveryRow({ item }: { item: AdminNotificationDelivery }) { return <div className={`admin-notifications-table__row ${item.status === 'FAILED' ? 'is-failed' : ''}`} role="row"><time>{formatDateTime(item.createdAt)}</time><span><strong>{item.memberName}</strong><small>{item.memberEmail}</small></span><span><strong className="admin-notifications-product-name">{item.productName}</strong><small>{item.brand ?? ''}</small></span><span><em className={`admin-notification-type--${item.notificationType.toLowerCase()}`}>{typeLabel(item.notificationType)}</em></span><span><b className={`is-${item.status.toLowerCase()}`}><i aria-hidden="true" />{item.status === 'SUCCESS' ? '성공' : item.status === 'FAILED' ? '실패' : '예정'}</b>{item.failureReason && <small>{item.failureReason}</small>}</span></div>; }
