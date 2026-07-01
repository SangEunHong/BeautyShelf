import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Dashboard, getDashboard } from '../api/dashboardApi';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

function formatDday(dDay: number) {
  if (dDay === 0) {
    return 'D-day';
  }
  return dDay > 0 ? `D-${dDay}` : `D+${Math.abs(dDay)}`;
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
      <section className="page-header">
        <div>
          <p className="eyebrow">Dashboard</p>
          <h1>대시보드</h1>
        </div>
        <Link className="button-link" to="/products/new">
          제품 등록
        </Link>
      </section>

      {loadState === 'loading' && <p className="status">대시보드를 불러오는 중입니다.</p>}
      {loadState === 'error' && <p className="status error">{errorMessage}</p>}

      {loadState === 'success' && dashboard && (
        <>
          <section className="metric-grid">
            <article className="metric-card">
              <span>전체 제품</span>
              <strong>{dashboard.totalProductCount}</strong>
            </article>
            <article className="metric-card">
              <span>사용중</span>
              <strong>{dashboard.inUseUnitCount}</strong>
            </article>
            <article className="metric-card">
              <span>미개봉</span>
              <strong>{dashboard.unopenedUnitCount}</strong>
            </article>
            <article className="metric-card">
              <span>샘플</span>
              <strong>{dashboard.sampleProductCount}</strong>
            </article>
            <article className="metric-card">
              <span>임박</span>
              <strong>{dashboard.expiringUnitCount}</strong>
            </article>
            <article className="metric-card">
              <span>만료</span>
              <strong>{dashboard.expiredUnitCount}</strong>
            </article>
          </section>

          <section className="dashboard-grid">
            <article className="panel-form">
              <div className="section-title-row">
                <h2>오늘 먼저 쓸 제품</h2>
                <Link to="/products">전체 보기</Link>
              </div>
              <div className="compact-list">
                {dashboard.firstUseToday.map((unit) => (
                  <Link key={unit.id} to={`/products/${unit.productId}`}>
                    <span>{unit.recommendedUseByDate}</span>
                    <strong>{formatDday(unit.dDay)}</strong>
                  </Link>
                ))}
                {dashboard.firstUseToday.length === 0 && <p>표시할 제품이 없습니다.</p>}
              </div>
            </article>

            <article className="panel-form">
              <div className="section-title-row">
                <h2>최근 알림</h2>
                <Link to="/notifications">전체 보기</Link>
              </div>
              <div className="compact-list">
                {dashboard.recentNotifications.map((notification) => (
                  <Link key={notification.id} to={`/products/${notification.productId}`}>
                    <span>{notification.title}</span>
                    <strong>{notification.read ? '읽음' : '새 알림'}</strong>
                  </Link>
                ))}
                {dashboard.recentNotifications.length === 0 && <p>알림이 없습니다.</p>}
              </div>
            </article>
          </section>

          <section className="panel-form">
            <div className="section-title-row">
              <h2>최근 등록 제품</h2>
              <Link to="/products">제품 목록</Link>
            </div>
            <div className="compact-list">
              {dashboard.recentProducts.map((product) => (
                <Link key={product.id} to={`/products/${product.id}`}>
                  <span className="inline-product">
                    {product.imageUrl && <img alt={product.productName} src={product.imageUrl} />}
                    {[product.brand, product.productName].filter(Boolean).join(' / ')}
                  </span>
                  <strong>{product.nearestRecommendedUseByDate ?? '-'}</strong>
                </Link>
              ))}
              {dashboard.recentProducts.length === 0 && <p>최근 등록 제품이 없습니다.</p>}
            </div>
          </section>
        </>
      )}
    </main>
  );
}
