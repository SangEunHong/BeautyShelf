import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getAdminDashboard, type AdminDashboard, type AdminUserSummary } from '../api/adminApi';
import { ApiRequestError } from '../api/client';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

function formatDate(value: string) {
  return new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium' }).format(new Date(value));
}

function getUserDisplayName(user: AdminUserSummary) {
  return user.nickname?.trim() || user.email || '이름 없음';
}

function UserStatusBadge({ status }: { status: AdminUserSummary['status'] }) {
  return <Badge tone={status === 'ACTIVE' ? 'success' : 'warning'}>{status === 'ACTIVE' ? '정상' : '정지'}</Badge>;
}

function DashboardSkeleton() {
  return <div className="admin-dashboard__skeleton" aria-label="관리자 대시보드를 불러오는 중"><i /><i /><i /><i /><i /><i /></div>;
}

export function AdminDashboardPage() {
  const navigate = useNavigate();
  const [dashboard, setDashboard] = useState<AdminDashboard | null>(null);
  const [errorMessage, setErrorMessage] = useState('');
  const [loading, setLoading] = useState(true);
  const [refreshedAt, setRefreshedAt] = useState<Date | null>(null);

  async function loadDashboard() {
    setLoading(true);
    setErrorMessage('');
    try {
      setDashboard(await getAdminDashboard());
      setRefreshedAt(new Date());
    } catch (error) {
      setErrorMessage(error instanceof ApiRequestError && error.code === 'ACCESS_DENIED'
        ? '관리자 대시보드를 조회할 권한이 없습니다.'
        : '관리자 대시보드를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { void loadDashboard(); }, []);

  return (
    <section className="page admin-page admin-dashboard-page">
      <PageTitle
        eyebrow="ADMIN"
        title="관리자 대시보드"
        description="BeautyShelf 서비스 현황을 확인하고 관리합니다."
        actions={<Button disabled={loading} variant="secondary" onClick={() => void loadDashboard()}>새로고침</Button>}
      />
      {refreshedAt && <p className="admin-dashboard__updated">마지막 조회 {refreshedAt.toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit' })}</p>}
      {loading && <DashboardSkeleton />}
      {!loading && errorMessage && <StatusMessage role="alert" tone="error">{errorMessage}<Button variant="ghost" onClick={() => void loadDashboard()}>다시 시도</Button></StatusMessage>}
      {!loading && !errorMessage && dashboard && (
        <div className="admin-dashboard__content">
          <section aria-labelledby="admin-user-statistics">
            <div className="admin-section-heading"><p className="ui-eyebrow">USERS</p><h2 id="admin-user-statistics">회원 현황</h2></div>
            <div className="admin-metric-grid">
              <MetricCard label="현재 회원" value={dashboard.userStatistics.currentUsers} />
              <MetricCard label="정상 회원" value={dashboard.userStatistics.activeUsers} tone="success" />
              <MetricCard label="정지 회원" value={dashboard.userStatistics.suspendedUsers} tone="warning" />
              <MetricCard label="LOCAL 회원" value={dashboard.userStatistics.localUsers} />
              <MetricCard label="KAKAO 회원" value={dashboard.userStatistics.kakaoUsers} />
              <MetricCard label="챗봇 연결 회원" value={dashboard.userStatistics.chatbotConnectedUsers} />
            </div>
          </section>

          <section aria-labelledby="admin-category-statistics">
            <div className="admin-section-heading"><p className="ui-eyebrow">CATEGORIES</p><h2 id="admin-category-statistics">카테고리 현황</h2></div>
            <div className="admin-metric-grid">
              <MetricCard label="전체 카테고리" value={dashboard.categoryStatistics.totalCategories} />
              <MetricCard label="활성 카테고리" value={dashboard.categoryStatistics.activeCategories} tone="success" />
              <MetricCard label="비활성 카테고리" value={dashboard.categoryStatistics.inactiveCategories} tone="warning" />
            </div>
          </section>

          <section className="ui-card admin-panel admin-recent-users" aria-labelledby="admin-recent-users">
            <div className="admin-section-heading"><p className="ui-eyebrow">RECENT</p><h2 id="admin-recent-users">최근 가입 회원</h2></div>
            {dashboard.recentUsers.length === 0 ? (
              <EmptyState className="ui-empty-state--compact" description="최근 가입한 회원이 없습니다." title="새로운 회원이 없어요" />
            ) : (
              <div className="admin-recent-users__list">
                {dashboard.recentUsers.map((user) => {
                  const displayName = getUserDisplayName(user);
                  return (
                    <button className="admin-recent-users__row" key={user.id} type="button" onClick={() => navigate(`/admin/users/${user.id}`)}>
                      <span className="admin-recent-users__identity"><strong title={displayName}>{displayName}</strong><small title={user.email}>{user.email}</small></span>
                      <span className="admin-recent-users__login-type"><Badge tone="info">{user.loginType}</Badge></span>
                      <span className="admin-recent-users__status"><UserStatusBadge status={user.status} /></span>
                      <time className="admin-recent-users__date">{formatDate(user.createdAt)}</time>
                    </button>
                  );
                })}
              </div>
            )}
          </section>
        </div>
      )}
    </section>
  );
}

function MetricCard({ compact = false, label, tone, value }: { compact?: boolean; label: string; tone?: 'success' | 'warning'; value: number }) {
  return <div className={compact ? 'admin-metric-card admin-metric-card--compact' : 'admin-metric-card'}><span>{label}</span><strong>{value.toLocaleString()}</strong>{tone && <i className={`admin-metric-card__tone admin-metric-card__tone--${tone}`} />}</div>;
}
