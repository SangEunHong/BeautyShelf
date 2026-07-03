import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Dashboard, getDashboard } from '../api/dashboardApi';
import { DateStatus } from '../api/productApi';
import { MetricCard } from '../components/dashboard/MetricCard';
import { Badge } from '../components/ui/Badge';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

function formatDday(dDay: number) {
  if (dDay === 0) {
    return 'D-day';
  }
  return dDay > 0 ? `D-${dDay}` : `D+${Math.abs(dDay)}`;
}

function getDateStatusBadgeTone(dateStatus: DateStatus | null) {
  if (dateStatus === 'EXPIRED') {
    return 'danger';
  }
  if (dateStatus === 'EXPIRING') {
    return 'warning';
  }
  return 'success';
}

function getDdayBadgeTone(dDay: number | null) {
  if (dDay === null) {
    return 'neutral';
  }
  if (dDay < 0) {
    return 'danger';
  }
  if (dDay <= 30) {
    return 'warning';
  }
  return 'success';
}

function getDateStatusLabel(dateStatus: DateStatus | null) {
  if (dateStatus === 'EXPIRED') {
    return '만료';
  }
  if (dateStatus === 'EXPIRING') {
    return '임박';
  }
  return '여유';
}

export function DashboardPage() {
  const [dashboard, setDashboard] = useState<Dashboard | null>(null);
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
    setLoadState('loading');
    getDashboard()
      .then((data) => {
        setDashboard(data);
        setLoadState('success');
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '대시보드를 불러오지 못했습니다.');
        setLoadState('error');
      });
  }, []);

  return (
    <main className="page">
      <PageTitle
        actions={
          <Link className="button-link" to="/products/new">
            제품 등록
          </Link>
        }
        description="ProductUnit 기준으로 가장 임박한 사용 권장 기한을 계산하고, 오늘 먼저 써야 할 제품을 한눈에 보여줍니다."
        eyebrow="Dashboard"
        title="My beauty shelf"
      />

      {loadState === 'loading' && <StatusMessage>대시보드를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && dashboard && (
        <>
          <section className="dashboard-metric-grid" aria-label="대시보드 주요 지표">
            <MetricCard hint="보유 Product 기준" label="전체 제품" value={dashboard.totalProductCount} />
            <MetricCard hint="개봉 후 사용 중" label="사용중" tone="blush" value={dashboard.inUseUnitCount} />
            <MetricCard hint="아직 개봉 전" label="미개봉" tone="cream" value={dashboard.unopenedUnitCount} />
            <MetricCard hint="D-day 확인 필요" label="임박" tone="warning" value={dashboard.expiringUnitCount} />
            <MetricCard hint="상태 변경 권장" label="만료" tone="danger" value={dashboard.expiredUnitCount} />
          </section>

          <section className="dashboard-grid dashboard-grid--priority">
            <article className="dashboard-panel dashboard-panel--priority">
              <div className="section-title-row">
                <div>
                  <h2>오늘 먼저 쓸 제품</h2>
                  <p>recommendedUseByDate가 가까운 ProductUnit 순서입니다.</p>
                </div>
                <Link to="/products">전체 보기</Link>
              </div>

              {dashboard.firstUseToday.length === 0 ? (
                <EmptyState
                  className="dashboard-empty-state"
                  description="임박한 사용 권장 기한을 가진 ProductUnit이 없습니다."
                  title="오늘 먼저 쓸 제품이 없습니다."
                />
              ) : (
                <div className="dashboard-priority-list">
                  {dashboard.firstUseToday.map((unit) => (
                    <Link className="dashboard-priority-item" key={unit.id} to={`/products/${unit.productId}`}>
                      <div>
                        <strong>ProductUnit #{unit.id}</strong>
                        <span>
                          권장기한 {unit.recommendedUseByDate} · 유통기한 {unit.expirationDate}
                        </span>
                      </div>
                      <div className="badge-row">
                        <Badge tone={getDdayBadgeTone(unit.dDay)}>{formatDday(unit.dDay)}</Badge>
                        <Badge tone={unit.usageStatus === 'IN_USE' ? 'blush' : 'neutral'}>
                          {unit.usageStatus === 'IN_USE' ? '사용중' : '미개봉'}
                        </Badge>
                      </div>
                    </Link>
                  ))}
                </div>
              )}
            </article>

            <article className="dashboard-panel">
              <div className="section-title-row">
                <div>
                  <h2>최근 알림</h2>
                  <p>ProductUnit 기준 알림을 최근 순서로 보여줍니다.</p>
                </div>
                <Link to="/notifications">전체 보기</Link>
              </div>

              {dashboard.recentNotifications.length === 0 ? (
                <EmptyState
                  className="dashboard-empty-state"
                  description="D-90, D-60, D-30, D-7, D-Day, 만료 알림이 생기면 이곳에 표시됩니다."
                  title="최근 알림이 없습니다."
                />
              ) : (
                <div className="dashboard-notification-list">
                  {dashboard.recentNotifications.map((notification) => (
                    <Link className="dashboard-notification-item" key={notification.id} to={`/products/${notification.productId}`}>
                      <div>
                        <strong>{notification.title}</strong>
                        <span>{notification.message}</span>
                      </div>
                      <div className="badge-row">
                        <Badge tone={notification.notificationType === 'EXPIRED' ? 'danger' : 'warning'}>
                          {notification.notificationType.replace('_', '-')}
                        </Badge>
                        <Badge tone={notification.read ? 'neutral' : 'lavender'}>{notification.read ? '읽음' : '새 알림'}</Badge>
                      </div>
                    </Link>
                  ))}
                </div>
              )}
            </article>
          </section>

          <section className="dashboard-panel">
            <div className="section-title-row">
              <div>
                <h2>최근 등록 제품</h2>
                <p>제품 목록은 Product 단위, 기한 표시는 가장 임박한 ProductUnit 기준입니다.</p>
              </div>
              <Link to="/products">제품 목록</Link>
            </div>

            {dashboard.recentProducts.length === 0 ? (
              <EmptyState
                className="dashboard-empty-state"
                action={
                  <Link className="button-link" to="/products/new">
                    제품 등록
                  </Link>
                }
                description="제품을 등록하면 최근 등록 제품과 가장 가까운 권장 사용 기한이 표시됩니다."
                title="최근 등록 제품이 없습니다."
              />
            ) : (
              <div className="dashboard-recent-products">
                {dashboard.recentProducts.map((product) => (
                  <Link className="dashboard-product-row" key={product.id} to={`/products/${product.id}`}>
                    <span className="inline-product">
                      {product.imageUrl && <img alt={product.productName} src={product.imageUrl} />}
                      <span>
                        <strong>{[product.brand, product.productName].filter(Boolean).join(' / ')}</strong>
                        <small>{product.categoryName}</small>
                      </span>
                    </span>
                    <span className="badge-row">
                      {product.nearestDDay !== null && <Badge tone={getDdayBadgeTone(product.nearestDDay)}>{formatDday(product.nearestDDay)}</Badge>}
                      <Badge tone={getDateStatusBadgeTone(product.nearestDateStatus)}>{getDateStatusLabel(product.nearestDateStatus)}</Badge>
                    </span>
                  </Link>
                ))}
              </div>
            )}
          </section>
        </>
      )}

      {loadState === 'success' && !dashboard && (
        <EmptyState description="잠시 후 다시 시도해 주세요." title="대시보드 데이터를 표시할 수 없습니다." />
      )}
    </main>
  );
}
