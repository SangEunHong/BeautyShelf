import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { getAdminUser, updateAdminUserStatus, type AdminUserDetail, type ProductUnitStatus } from '../api/adminApi';
import { ApiRequestError } from '../api/client';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/admin-user-detail.css';

const statusLabels: Record<ProductUnitStatus, string> = { UNOPENED: '미개봉', IN_USE: '사용 중', FINISHED: '사용 완료', DISCARDED: '폐기' };
function formatDateTime(value: string | null) { return value ? new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value)) : '-'; }
function statusLabel(status: AdminUserDetail['status']) { return status === 'ACTIVE' ? '정상' : '정지'; }

export function AdminUserDetailPage() {
  const navigate = useNavigate();
  const { userId } = useParams();
  const id = Number(userId);
  const [user, setUser] = useState<AdminUserDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [notFound, setNotFound] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [modalMode, setModalMode] = useState<'suspend' | 'activate' | null>(null);
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState('');
  const reasonRef = useRef<HTMLTextAreaElement>(null);
  const triggerRef = useRef<HTMLButtonElement | null>(null);

  const loadUser = useCallback(async () => {
    if (!Number.isInteger(id) || id <= 0) { setNotFound(true); setLoading(false); return; }
    setLoading(true); setErrorMessage(''); setNotFound(false);
    try { setUser(await getAdminUser(id)); }
    catch (error) { if (error instanceof ApiRequestError && error.code === 'USER_NOT_FOUND') setNotFound(true); else setErrorMessage('회원 정보를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.'); }
    finally { setLoading(false); }
  }, [id]);
  useEffect(() => { void loadUser(); }, [loadUser]);
  useEffect(() => { if (modalMode === 'suspend') reasonRef.current?.focus(); }, [modalMode]);
  function openModal(mode: 'suspend' | 'activate', target: HTMLButtonElement) { triggerRef.current = target; setReason(''); setModalError(''); setModalMode(mode); }
  const closeModal = useCallback(() => { if (submitting) return; setModalMode(null); setModalError(''); triggerRef.current?.focus(); }, [submitting]);
  useEffect(() => {
    if (!modalMode || submitting) return undefined;
    function handleKeyDown(event: KeyboardEvent) { if (event.key === 'Escape') closeModal(); }
    document.addEventListener('keydown', handleKeyDown); return () => document.removeEventListener('keydown', handleKeyDown);
  }, [closeModal, modalMode, submitting]);
  function mapUpdateError(error: unknown) { if (!(error instanceof ApiRequestError)) return '회원 상태를 변경하지 못했습니다. 잠시 후 다시 시도해 주세요.'; const messages: Record<string, string> = { USER_NOT_FOUND: '회원을 찾을 수 없습니다.', INVALID_USER_STATUS: '변경할 수 없는 회원 상태입니다.', SUSPEND_REASON_REQUIRED: '정지 사유를 입력해 주세요.', ADMIN_TARGET_NOT_ALLOWED: '관리자 계정은 회원 관리 대상이 아닙니다.', ACCESS_DENIED: '접근 권한이 없습니다.', ACCOUNT_SUSPENDED: '이용이 제한된 계정입니다.' }; return messages[error.code] ?? (error.status === 401 ? '로그인 정보가 만료되었습니다. 다시 로그인해 주세요.' : '회원 상태를 변경하지 못했습니다. 잠시 후 다시 시도해 주세요.'); }
  async function handleStatusChange() { if (!user || !modalMode) return; const nextStatus = modalMode === 'suspend' ? 'SUSPENDED' : 'ACTIVE'; const normalizedReason = reason.trim(); if (nextStatus === 'SUSPENDED' && !normalizedReason) { setModalError('정지 사유를 입력해 주세요.'); return; } setSubmitting(true); setModalError(''); try { await updateAdminUserStatus(user.id, nextStatus === 'SUSPENDED' ? { status: nextStatus, reason: normalizedReason } : { status: nextStatus }); setModalMode(null); triggerRef.current?.focus(); await loadUser(); } catch (error) { setModalError(mapUpdateError(error)); } finally { setSubmitting(false); } }

  if (loading) return <section className="page admin-page"><div className="admin-detail-skeleton"><i /><i /><i /></div></section>;
  if (notFound) return <section className="page admin-page"><div className="ui-card admin-not-found"><h1>회원을 찾을 수 없습니다.</h1><Button onClick={() => navigate('/admin/users')} variant="secondary">회원 목록으로 이동</Button></div></section>;
  if (!user) return <section className="page admin-page"><StatusMessage role="alert" tone="error">{errorMessage}<Button variant="ghost" onClick={() => void loadUser()}>다시 시도</Button></StatusMessage></section>;
  return <section className="page admin-page admin-user-detail-page">
    <header className="admin-user-detail__heading">
      <div className="admin-user-detail__identity"><h1>{user.nickname}</h1><p>{user.email}</p>
        <div className="admin-user-detail__badges"><Badge tone={user.status === 'ACTIVE' ? 'success' : 'warning'}>{statusLabel(user.status)}</Badge><Badge tone="neutral">{user.loginType}</Badge></div>
      </div>
      <Button variant="secondary" onClick={() => navigate('/admin/users')}>회원 목록</Button>
    </header>
    <div className="admin-user-detail__grid"><InfoCard title="기본 정보" items={[['이메일', user.email], ['가입 유형', user.loginType], ['가입일', formatDateTime(user.createdAt)], ['수정일', formatDateTime(user.updatedAt)]]} /><InfoCard title="연결 상태" items={[['소셜 연결', user.socialConnected ? '연결됨' : '미연결'], ['챗봇 연결', user.chatbotConnected ? '연결됨' : '미연결']]} />
      <section className="ui-card admin-detail-card admin-detail-card--wide"><h2>제품 현황</h2><div className="admin-detail-metrics"><Metric label="제품" value={user.productCount} /><Metric label="보유 제품" value={user.productUnitCount} />{(Object.keys(statusLabels) as ProductUnitStatus[]).map((status) => <Metric key={status} label={statusLabels[status]} value={user.productUnitStatusCounts[status] ?? 0} />)}</div></section>
      <InfoCard title="약관 상태" items={[['이용약관', user.termsAgreed ? '동의' : '미동의'], ['개인정보 수집·이용', user.privacyAgreed ? '동의' : '미동의'], ['마케팅 수신', user.marketingAgreed ? '동의' : '미동의'], ['약관 재동의 필요', user.termsRequired ? '필요' : '없음']]} />
      <section className="ui-card admin-detail-card admin-status-management"><h2>계정 상태 관리</h2>{user.status === 'SUSPENDED' && <dl><div><dt>정지 사유</dt><dd>{user.statusReason || '-'}</dd></div><div><dt>상태 변경일</dt><dd>{formatDateTime(user.statusChangedAt)}</dd></div></dl>}<p>{user.status === 'ACTIVE' ? '정지하면 이 회원의 기존 로그인 세션은 다음 요청부터 차단됩니다.' : '정지 해제 후 회원은 다시 정상적으로 로그인할 수 있습니다.'}</p><Button ref={triggerRef} variant={user.status === 'ACTIVE' ? 'danger' : 'primary'} onClick={(event) => openModal(user.status === 'ACTIVE' ? 'suspend' : 'activate', event.currentTarget)}>{user.status === 'ACTIVE' ? '회원 정지' : '정지 해제'}</Button></section>
    </div>
    {modalMode && <div className="admin-modal-backdrop" role="presentation" onMouseDown={closeModal}><section aria-describedby="admin-status-modal-description" aria-labelledby="admin-status-modal-title" aria-modal="true" className="admin-status-modal" role="dialog" onMouseDown={(event) => event.stopPropagation()}><p className="ui-eyebrow">ACCOUNT STATUS</p><h2 id="admin-status-modal-title">{modalMode === 'suspend' ? '회원 이용 정지' : '회원 이용 정지 해제'}</h2><p id="admin-status-modal-description"><strong>{user.nickname}</strong> ({user.email}){modalMode === 'suspend' ? ' 회원의 서비스 이용을 제한합니다. 기존 로그인 세션은 다음 요청부터 차단됩니다.' : ' 회원의 이용 정지를 해제합니다.'}</p>{modalMode === 'suspend' && <label className="admin-status-modal__field">정지 사유<textarea ref={reasonRef} maxLength={255} value={reason} onChange={(event) => setReason(event.target.value)} /></label>}{modalMode === 'suspend' && <small className="admin-status-modal__count">{reason.length} / 255</small>}{modalError && <StatusMessage role="alert" tone="error">{modalError}</StatusMessage>}<div className="admin-status-modal__actions"><Button disabled={submitting} variant="secondary" onClick={closeModal}>취소</Button><Button disabled={submitting || (modalMode === 'suspend' && !reason.trim())} variant={modalMode === 'suspend' ? 'danger' : 'primary'} onClick={() => void handleStatusChange()}>{submitting ? '처리 중...' : modalMode === 'suspend' ? '정지하기' : '정지 해제'}</Button></div></section></div>}
  </section>;
}

function InfoCard({ items, title }: { items: [string, string][]; title: string }) {
  const className = title === '약관 상태' ? 'ui-card admin-detail-card admin-detail-card--terms' : 'ui-card admin-detail-card';
  return <section className={className}><h2>{title}</h2><dl>{items.map(([label, value]) => <div key={label}><dt>{label}</dt><dd title={value}>{value}</dd></div>)}</dl></section>;
}
function Metric({ label, value }: { label: string; value: number }) { return <div><span>{label}</span><strong>{value.toLocaleString()}</strong></div>; }
