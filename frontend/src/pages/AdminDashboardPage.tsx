import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getAdminDashboard, getAdminUsers, type AdminDashboard, type AdminUserSummary } from '../api/adminApi';
import { ApiRequestError, getApiErrorMessage } from '../api/client';
import { AppIcon } from '../components/ui/AppIcon';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/admin-dashboard.css';

const formatDate = (value: string) => new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium' }).format(new Date(value));
const displayName = (user: AdminUserSummary) => user.nickname?.trim() || user.email || '이름 없음';

export function AdminDashboardPage() {
  const navigate = useNavigate();
  const [dashboard, setDashboard] = useState<AdminDashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  useEffect(() => {
    getAdminDashboard().then(async (result) => {
      if (result.monthlySignups?.length) return result;
      try {
        const users = await getAdminUsers({ size: 100, sort: 'createdAt,asc' });
        const counts = new Map<string, number>();
        const cursor = new Date();
        cursor.setDate(1);
        cursor.setHours(0, 0, 0, 0);
        cursor.setMonth(cursor.getMonth() - 11);
        for (let index = 0; index < 12; index += 1) {
          const month = `${cursor.getFullYear()}-${String(cursor.getMonth() + 1).padStart(2, '0')}`;
          counts.set(month, 0);
          cursor.setMonth(cursor.getMonth() + 1);
        }
        users.content.forEach((user) => {
          const month = user.createdAt.slice(0, 7);
          if (counts.has(month)) counts.set(month, (counts.get(month) ?? 0) + 1);
        });
        return { ...result, monthlySignups: Array.from(counts, ([month, count]) => ({ month, count })) };
      } catch {
        return result;
      }
    }).then(setDashboard).catch((reason) => setError(reason instanceof ApiRequestError && reason.code === 'ACCESS_DENIED' ? '관리자 대시보드를 조회할 권한이 없습니다.' : getApiErrorMessage(reason, '관리자 대시보드를 불러오지 못했습니다.'))).finally(() => setLoading(false));
  }, []);
  const monthly = dashboard?.monthlySignups ?? [];
  const maxMonthly = Math.max(1, ...monthly.map((item) => item.count));
  const currentMonth = monthly[monthly.length - 1]?.count ?? 0;
  const previousMonth = monthly[monthly.length - 2]?.count ?? 0;
  const change = previousMonth > 0 ? Math.round(((currentMonth - previousMonth) / previousMonth) * 100) : null;
  const kpis = useMemo(() => dashboard ? [
    ['전체 회원', dashboard.userStatistics.currentUsers, 'user', 'violet'],
    ['활성 회원', dashboard.userStatistics.activeUsers, 'check', 'green'],
    ['전체 제품', dashboard.totalProducts ?? dashboard.productUnitStatistics.totalProductUnits, 'grid', 'blue'],
    ['카테고리', dashboard.categoryStatistics.activeCategories, 'tag', 'amber'],
  ] as const : [], [dashboard]);
  if (loading) return <section className="page admin-page admin-dashboard-page"><div className="admin-dashboard__skeleton" aria-label="관리자 대시보드를 불러오는 중"><i /><i /><i /><i /></div></section>;
  if (error) return <section className="page admin-page admin-dashboard-page"><StatusMessage role="alert" tone="error">{error}<Button variant="ghost" onClick={() => window.location.reload()}>다시 시도</Button></StatusMessage></section>;
  if (!dashboard) return null;
  return <section className="page admin-page admin-dashboard-page">
    <header className="admin-dashboard-heading"><p className="ui-eyebrow">ADMIN</p><h1>대시보드</h1><p>BeautyShelf 서비스 현황을 한눈에 확인하세요.</p></header>
    <section className="admin-dashboard-kpis" aria-label="핵심 지표">{kpis.map(([label, value, icon, tone]) => <article className={`admin-dashboard-kpi admin-dashboard-kpi--${tone}`} key={label}><span className="admin-dashboard-kpi__icon"><AppIcon name={icon} /></span><strong>{value.toLocaleString()}</strong><span>{label}</span></article>)}</section>
    <div className="admin-dashboard__split">
      <section className="ui-card admin-panel admin-dashboard-users" aria-labelledby="admin-recent-users"><div className="admin-dashboard-section-heading"><div><p className="ui-eyebrow">USERS</p><h2 id="admin-recent-users">최근 가입 회원</h2></div><span>{dashboard.recentUsers.length}명</span></div>{dashboard.recentUsers.length === 0 ? <EmptyState className="ui-empty-state--compact" title="새로운 회원이 없어요" description="최근 가입한 회원이 없습니다." /> : <div className="admin-dashboard-users__list">{dashboard.recentUsers.map((user) => <button className="admin-dashboard-user" key={user.id} type="button" onClick={() => navigate(`/admin/users/${user.id}`)}><span className="admin-dashboard-user__avatar">{displayName(user).slice(0, 1)}</span><span className="admin-dashboard-user__identity"><strong>{displayName(user)}</strong><small>{user.email}</small></span><span className="admin-dashboard-user__meta"><small>{formatDate(user.createdAt)}</small><Badge tone={user.status === 'ACTIVE' ? 'success' : 'warning'}>{user.status === 'ACTIVE' ? '활성' : '정지'}</Badge></span></button>)}</div>}</section>
      <section className="ui-card admin-panel admin-dashboard-chart" aria-labelledby="admin-monthly-signups"><div className="admin-dashboard-section-heading"><div><p className="ui-eyebrow">SIGN UPS</p><h2 id="admin-monthly-signups">월별 가입 추이</h2></div><span>최근 12개월</span></div>{monthly.length === 0 ? <div className="admin-dashboard-chart__empty">월별 가입 데이터가 없습니다.</div> : <><div className="admin-dashboard-chart__bars" aria-label="월별 가입자 수">{monthly.map((item) => <div className="admin-dashboard-chart__item" key={item.month} title={`${item.month} 가입 ${item.count}명`}><span style={{ height: `${Math.max(6, (item.count / maxMonthly) * 130)}px` }} /><small>{item.month.slice(5)}월</small></div>)}</div><div className="admin-dashboard-chart__summary"><span>이번달 가입 <strong>{currentMonth}명</strong></span>{change !== null && <span>지난달 대비 <strong>{change >= 0 ? '+' : ''}{change}%</strong></span>}</div></>}</section>
    </div>
  </section>;
}
