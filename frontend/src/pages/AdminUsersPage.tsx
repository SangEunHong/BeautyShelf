import { type FormEvent, useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { getAdminUsers, type AdminUserSummary, type AdminUsersPage as AdminUsersData } from '../api/adminApi';
import { ApiRequestError } from '../api/client';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { CustomSelect } from '../components/ui/CustomSelect';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

const loginTypeOptions = [{ value: '', label: '전체 가입 유형' }, { value: 'LOCAL', label: 'LOCAL' }, { value: 'KAKAO', label: 'KAKAO' }];
const statusOptions = [{ value: '', label: '전체 상태' }, { value: 'ACTIVE', label: '정상' }, { value: 'SUSPENDED', label: '정지' }];
const sizeOptions = [{ value: '20', label: '20개씩' }, { value: '50', label: '50개씩' }, { value: '100', label: '100개씩' }];

function formatDate(value: string) {
  return new Intl.DateTimeFormat('ko-KR', { dateStyle: 'short' }).format(new Date(value));
}

function getUserDisplayName(user: AdminUserSummary) {
  return user.nickname?.trim() || user.email || '이름 없음';
}

function StatusBadge({ status }: { status: AdminUserSummary['status'] }) {
  return <Badge tone={status === 'ACTIVE' ? 'success' : 'warning'}>{status === 'ACTIVE' ? '정상' : '정지'}</Badge>;
}

export function AdminUsersPage() {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get('query') ?? '';
  const loginType = searchParams.get('loginType') ?? '';
  const status = searchParams.get('status') ?? '';
  const page = Math.max(0, Number(searchParams.get('page') ?? 0) || 0);
  const size = [20, 50, 100].includes(Number(searchParams.get('size'))) ? Number(searchParams.get('size')) : 20;
  const [draftQuery, setDraftQuery] = useState(query);
  const [data, setData] = useState<AdminUsersData | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => { setDraftQuery(query); }, [query]);
  useEffect(() => {
    let active = true;
    setLoading(true);
    setErrorMessage('');
    getAdminUsers({
      query,
      loginType: loginType as 'LOCAL' | 'KAKAO' || undefined,
      status: status as 'ACTIVE' | 'SUSPENDED' || undefined,
      page,
      size,
    })
      .then((response) => { if (active) setData(response); })
      .catch((error) => {
        if (active) {
          setErrorMessage(error instanceof ApiRequestError && error.code === 'ACCESS_DENIED'
            ? '회원 목록을 조회할 권한이 없습니다.'
            : '회원 목록을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.');
        }
      })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [query, loginType, status, page, size]);

  function updateParams(next: Record<string, string | number | undefined>) {
    const params = new URLSearchParams(searchParams);
    Object.entries(next).forEach(([key, value]) => {
      if (value === undefined || value === '') params.delete(key);
      else params.set(key, String(value));
    });
    setSearchParams(params);
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    updateParams({ query: draftQuery.trim(), page: 0 });
  }

  function handleReset() {
    setDraftQuery('');
    setSearchParams({ page: '0', size: String(size) });
  }

  return (
    <section className="page admin-page admin-users-page">
      <PageTitle
        eyebrow="ADMIN / USERS"
        title="회원 관리"
        description="현재 가입한 일반 회원의 상태와 서비스 이용 현황을 관리합니다."
      />
      <section className="ui-card admin-users-filter" aria-label="회원 목록 필터">
        <form onSubmit={handleSearch}>
          <label className="admin-search-field"><span className="sr-only">이메일 또는 닉네임 검색</span><input placeholder="이메일 또는 닉네임 검색" type="search" value={draftQuery} onChange={(event) => setDraftQuery(event.target.value)} /></label>
          <Button className="admin-users-filter__button" type="submit">검색</Button>
          <Button className="admin-users-filter__button" type="button" variant="ghost" onClick={handleReset}>초기화</Button>
        </form>
        <div className="admin-users-filter__selects">
          <CustomSelect options={loginTypeOptions} value={loginType} onChange={(value) => updateParams({ loginType: value, page: 0 })} />
          <CustomSelect options={statusOptions} value={status} onChange={(value) => updateParams({ status: value, page: 0 })} />
          <CustomSelect options={sizeOptions} value={String(size)} onChange={(value) => updateParams({ size: value, page: 0 })} />
        </div>
      </section>
      {loading && <div className="admin-list-skeleton" aria-label="회원 목록을 불러오는 중"><i /><i /><i /><i /></div>}
      {!loading && errorMessage && <StatusMessage role="alert" tone="error">{errorMessage}</StatusMessage>}
      {!loading && !errorMessage && data && (data.content.length === 0 ? (
        <EmptyState className="ui-empty-state--compact" description="검색 조건에 맞는 현재 회원이 없습니다." title="표시할 회원이 없어요" />
      ) : (
        <>
          <section className="ui-card admin-users-table-wrap">
            <div className="admin-users-table" role="table" aria-label="회원 목록">
              <div className="admin-users-table__head" role="row"><span>회원</span><span>가입 유형</span><span>상태</span><span>제품</span><span>보유 제품</span><span>챗봇 연결</span><span>가입일</span><span>관리</span></div>
              {data.content.map((user) => <UserRow key={user.id} user={user} onOpen={() => navigate(`/admin/users/${user.id}`)} />)}
            </div>
            <div className="admin-users-cards">
              {data.content.map((user) => <AdminUserMobileCard key={user.id} user={user} onOpen={() => navigate(`/admin/users/${user.id}`)} />)}
            </div>
          </section>
          <div className="admin-pagination">
            <span>총 {data.totalElements.toLocaleString()}명</span>
            <div>
              <Button disabled={data.first} size="sm" variant="secondary" onClick={() => updateParams({ page: Math.max(0, page - 1) })}>이전</Button>
              <strong>{page + 1} / {Math.max(1, data.totalPages)}</strong>
              <Button disabled={data.last} size="sm" variant="secondary" onClick={() => updateParams({ page: Math.min(data.totalPages - 1, page + 1) })}>다음</Button>
            </div>
          </div>
        </>
      ))}
    </section>
  );
}

function UserRow({ onOpen, user }: { onOpen: () => void; user: AdminUserSummary }) {
  const displayName = getUserDisplayName(user);
  return (
    <div className="admin-users-table__row" role="row" onClick={onOpen}>
      <span className="admin-user-identity"><strong title={displayName}>{displayName}</strong><small title={user.email}>{user.email}</small></span>
      <span><Badge tone="info">{user.loginType}</Badge></span>
      <span><StatusBadge status={user.status} /></span>
      <span>{user.productCount.toLocaleString()}</span>
      <span>{user.productUnitCount.toLocaleString()}</span>
      <span>{user.chatbotConnected ? '연결됨' : '미연결'}</span>
      <time>{formatDate(user.createdAt)}</time>
      <span className="admin-users-table__manage"><Button className="admin-users-table__detail-button" size="sm" variant="secondary" onClick={(event) => { event.stopPropagation(); onOpen(); }}>상세 보기</Button></span>
    </div>
  );
}

function AdminUserMobileCard({ onOpen, user }: { onOpen: () => void; user: AdminUserSummary }) {
  const displayName = getUserDisplayName(user);
  return (
    <article className="admin-user-mobile-card">
      <button className="admin-user-mobile-card__summary" type="button" onClick={onOpen}>
        <div className="admin-user-mobile-card__identity"><strong title={displayName}>{displayName}</strong><small title={user.email}>{user.email}</small></div>
        <span className="admin-user-mobile-card__status"><StatusBadge status={user.status} /></span>
        <dl>
          <div><dt>가입 유형</dt><dd>{user.loginType}</dd></div>
          <div><dt>제품</dt><dd>{user.productCount.toLocaleString()}</dd></div>
          <div><dt>보유 제품</dt><dd>{user.productUnitCount.toLocaleString()}</dd></div>
          <div><dt>챗봇</dt><dd>{user.chatbotConnected ? '연결됨' : '미연결'}</dd></div>
          <div><dt>가입일</dt><dd>{formatDate(user.createdAt)}</dd></div>
        </dl>
      </button>
      <div className="admin-user-mobile-card__actions">
        <Button className="admin-user-mobile-card__detail-button" size="sm" variant="secondary" onClick={onOpen}>상세 보기</Button>
      </div>
    </article>
  );
}
