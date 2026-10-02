import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Dashboard, DashboardPriorityProductUnit, getDashboard } from '../api/dashboardApi';
import { UsageStatus } from '../api/productApi';
import { getSavedUser } from '../auth/authStore';
import { Card } from '../components/ui/Card';
import { Badge, DdayBadge } from '../components/ui/Badge';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import { AppIcon } from '../components/ui/AppIcon';
import { formatProductDisplayName } from '../utils/productDisplayName';
import { formatDDay, resolveDeadlineBasis } from '../utils/deadline';

import '../styles/dashboard.css';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

const usageStatusLabels: Record<UsageStatus, string> = {
  UNOPENED: '미개봉',
  IN_USE: '사용중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

function getUsageStatusBadgeTone(usageStatus: UsageStatus) {
  if (usageStatus === 'IN_USE') {
    return 'success';
  }
  if (usageStatus === 'FINISHED') {
    return 'neutral';
  }
  if (usageStatus === 'DISCARDED') {
    return 'danger';
  }
  return 'neutral';
}

function formatDashboardUnitTitle(
  unit: DashboardPriorityProductUnit,
  products: Dashboard['recentProducts'],
  index: number,
) {
  const matchedProduct = findDashboardProduct(unit, products);
  return formatProductDisplayName(unit) || formatProductDisplayName(matchedProduct ?? {}) || `제품명 #${index + 1}`;
}

function findDashboardProduct(unit: DashboardPriorityProductUnit, products: Dashboard['recentProducts']) {
  return products.find((product) => product.id === unit.productId);
}

function getDashboardThumbnailImageUrl(unit: DashboardPriorityProductUnit, products: Dashboard['recentProducts']) {
  return unit.thumbnailImageUrl ?? unit.representativeImageUrl ?? findDashboardProduct(unit, products)?.imageUrl ?? null;
}

const deadlineBucketDefinitions = [
  { key: 'expired', label: '만료', test: (dDay: number) => dDay < 0 },
  { key: 'today', label: 'D-Day', test: (dDay: number) => dDay === 0 },
  { key: 'week', label: 'D-7 이내', test: (dDay: number) => dDay >= 1 && dDay <= 7 },
  { key: 'month', label: 'D-30 이내', test: (dDay: number) => dDay >= 8 && dDay <= 30 },
  { key: 'roomy', label: '여유', test: (dDay: number) => dDay >= 31 },
] as const;

function createDeadlineBuckets(units: DashboardPriorityProductUnit[]) {
  return deadlineBucketDefinitions.map((definition) => ({
    ...definition,
    count: units.filter((unit) => definition.test(unit.dDay)).length,
  }));
}

function getGreeting(hour: number) {
  if (hour < 12) {
    return '좋은 아침입니다';
  }
  if (hour < 18) {
    return '좋은 오후입니다';
  }
  return '좋은 저녁입니다';
}

function formatDashboardDate(date: Date) {
  return new Intl.DateTimeFormat('ko-KR', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'short',
  }).format(date);
}

export function DashboardPage() {
  const [dashboard, setDashboard] = useState<Dashboard | null>(null);
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');
  const deadlineBuckets = dashboard ? createDeadlineBuckets(dashboard.firstUseToday) : [];
  const maxDeadlineBucketCount = Math.max(1, ...deadlineBuckets.map((bucket) => bucket.count));
  const recentProducts = dashboard?.recentProducts.slice(0, 4) ?? [];
  const currentDate = new Date();
  const userName = getSavedUser()?.nickname?.trim() || '사용자';
  const isDashboardCompletelyEmpty = dashboard != null
    && dashboard.totalProductCount === 0
    && dashboard.recentProducts.length === 0
    && dashboard.firstUseToday.length === 0
    && dashboard.inUseUnitCount === 0
    && dashboard.unopenedUnitCount === 0
    && dashboard.sampleProductCount === 0
    && dashboard.expiringUnitCount === 0
    && dashboard.expiredUnitCount === 0;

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
    <main className="page dashboard-page">
      <header className="dashboard-page__heading">
        <div>
          <h1>{getGreeting(currentDate.getHours())}, {userName}님 <span aria-hidden="true">🌸</span></h1>
          <p>{formatDashboardDate(currentDate)}{dashboard ? ` · 총 ${dashboard.totalProductCount}개 제품 관리 중` : ''}</p>
        </div>
      </header>

      {loadState === 'loading' && <StatusMessage>대시보드를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && dashboard && (
        isDashboardCompletelyEmpty ? (
          <EmptyState
            action={<Link className="ui-button ui-button--primary ui-button--md" to="/products/new"><AppIcon name="plus" />첫 제품 등록하기</Link>}
            className="ui-empty-state--welcome"
            description="언제까지 쓸 수 있는지, 어떤 제품부터 써야 할지. 자주 쓰는 화장품 하나부터 차근차근 정리해보세요."
            helperText="유통기한과 개봉일을 기준으로 사용기한을 계산해요."
            icon={
              <svg viewBox="0 0 300 260" fill="none" focusable="false">
                <path d="M40 222V121a110 110 0 0 1 220 0v101" fill="currentColor" opacity=".07" />
                <ellipse cx="150" cy="226" rx="120" ry="9" fill="currentColor" opacity=".07" />
                <path d="M27 219h246" stroke="currentColor" strokeOpacity=".3" strokeWidth="2" strokeLinecap="round" />
                <rect x="58" y="111" width="56" height="106" rx="12" fill="#fff" stroke="currentColor" strokeOpacity=".35" strokeWidth="2" />
                <rect x="68" y="89" width="36" height="24" rx="5" fill="#d4c7e6" />
                <path d="M77 89V75h35" stroke="currentColor" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round" />
                <rect x="69" y="146" width="34" height="40" rx="4" fill="#ede8f7" />
                <path d="M78 158h16m-16 8h11" stroke="currentColor" strokeOpacity=".5" strokeWidth="2" strokeLinecap="round" />
                <path d="m144 102 5 105a10 10 0 0 0 10 10h29a10 10 0 0 0 10-10l5-105Z" fill="#e9e1f2" stroke="currentColor" strokeOpacity=".35" strokeWidth="2" />
                <path d="M147 110h53m-44 92h35" stroke="currentColor" strokeOpacity=".25" strokeWidth="2" />
                <path d="M162 147h23m-19 9h15" stroke="currentColor" strokeOpacity=".5" strokeWidth="2" strokeLinecap="round" />
                <rect x="210" y="174" width="47" height="43" rx="9" fill="#fff" stroke="currentColor" strokeOpacity=".35" strokeWidth="2" />
                <rect x="207" y="165" width="53" height="14" rx="5" fill="#c7b5dc" />
                <path d="m227 64 3 9 9 3-9 3-3 9-3-9-9-3 9-3Z" fill="currentColor" opacity=".6" />
                <circle cx="124" cy="57" r="3" fill="currentColor" opacity=".3" />
              </svg>
            }
            title={<><span className="welcome-eyebrow">MY BEAUTY SHELF</span>첫 제품으로 시작하는<br />나만의 화장품 선반</>}
          />
        ) : (
          <>
            {(dashboard.expiredUnitCount > 0 || dashboard.expiringUnitCount > 0) && (
              <div className={`dashboard-page__notice dashboard-page__notice--${dashboard.expiredUnitCount > 0 ? 'danger' : 'warning'}`}>
                <span className="dashboard-page__notice-icon" aria-hidden="true"><AppIcon name="bellRing" /></span>
                <div>
                  <strong>{dashboard.expiredUnitCount > 0
                    ? `${dashboard.expiredUnitCount}개 제품 만료됨`
                    : `${dashboard.expiringUnitCount}개 제품의 기한이 임박했어요`}</strong>
                  <p>{dashboard.expiredUnitCount > 0
                    ? '제품 상태를 확인하고 사용완료 또는 폐기 처리해 주세요.'
                    : '기한이 가까운 제품부터 먼저 사용해 주세요.'}</p>
                </div>
                <Link to={dashboard.expiredUnitCount > 0 ? '/products?tab=needs-action' : '/products?deadline=30'}>확인 <span aria-hidden="true">›</span></Link>
              </div>
            )}

            <section className="dashboard-page__metrics" aria-label="대시보드 주요 지표">
              {[
                { label: '만료됨', value: dashboard.expiredUnitCount, hint: '상태 확인이 필요한 보유분', icon: '⚠️', tone: 'danger' },
                { label: '30일 내 만료', value: dashboard.expiringUnitCount, hint: '먼저 사용하면 좋은 보유분', icon: '⏰', tone: 'warning' },
                { label: '미개봉 보유', value: dashboard.unopenedUnitCount, hint: '아직 개봉하지 않은 보유분', icon: '📦', tone: 'default' },
                { label: '전체 제품', value: dashboard.totalProductCount, hint: '등록된 제품 종류', icon: '✨', tone: 'default' },
              ].map((metric) => (
                <Card className={`dashboard-page__metric dashboard-page__metric--${metric.value > 0 ? metric.tone : 'default'}`} key={metric.label}>
                  <div><span>{metric.label}</span><span aria-hidden="true">{metric.icon}</span></div>
                  <strong>{metric.value}</strong>
                  <small>{metric.hint}</small>
                </Card>
              ))}
            </section>

            <div className="dashboard-page__columns">
              <Card className="dashboard-page__panel" role="region" aria-labelledby="dashboard-priority-title">
                <div className="dashboard-page__panel-heading">
                  <div>
                    <h2 id="dashboard-priority-title">우선 사용 제품</h2>
                  </div>
                  <Link to="/products">전체 <span aria-hidden="true">›</span></Link>
                </div>
                {dashboard.firstUseToday.length === 0 ? (
                  <EmptyState description="현재 임박한 보유 제품이 없습니다." title="오늘 먼저 쓸 제품이 없어요." />
                ) : (
                  <div className="dashboard-page__priority-list">
                    {dashboard.firstUseToday.slice(0, 5).map((unit, index) => {
                      const displayName = formatDashboardUnitTitle(unit, dashboard.recentProducts, index);
                      const thumbnailImageUrl = getDashboardThumbnailImageUrl(unit, dashboard.recentProducts);
                      const deadline = resolveDeadlineBasis(unit);
                      return (
                        <Link className="dashboard-page__priority-item" key={`${unit.productId}-${unit.productUnitId ?? index}`} to={`/products/${unit.productId}`}>
                          {thumbnailImageUrl ? (
                            <img className="dashboard-page__thumbnail" alt={displayName} src={thumbnailImageUrl} />
                          ) : (
                            <span className="dashboard-page__thumbnail dashboard-page__placeholder" aria-hidden="true">◇</span>
                          )}
                          <span className="dashboard-page__product-copy">
                            {unit.brandName && <small className="dashboard-page__brand">{unit.brandName}</small>}
                            <strong>{unit.productName || displayName}{unit.shadeName ? ` (${unit.shadeName})` : ''}</strong>
                            <small>{deadline?.label === '개봉 후 사용기한' ? '개봉 후 만료 기준' : '유통기한'}</small>
                          </span>
                          <span className="dashboard-page__priority-badges">
                            {deadline && <DdayBadge dDay={unit.dDay}>{formatDDay(deadline.targetDate)}</DdayBadge>}
                            <Badge tone={getUsageStatusBadgeTone(unit.usageStatus)}>{usageStatusLabels[unit.usageStatus]}</Badge>
                          </span>
                        </Link>
                      );
                    })}
                  </div>
                )}
              </Card>

              <div className="dashboard-page__secondary">
                <Card className="dashboard-page__panel" role="region" aria-labelledby="dashboard-recent-title">
                  <div className="dashboard-page__panel-heading">
                    <div><h2 id="dashboard-recent-title">최근 등록 제품</h2><p>최근 등록한 제품을 빠르게 확인하세요.</p></div>
                    <Link to="/products">제품 목록 <span aria-hidden="true">›</span></Link>
                  </div>
                  {dashboard.recentProducts.length === 0 ? (
                    <EmptyState
                      action={<Link className="ui-button ui-button--primary ui-button--md" to="/products/new">제품 등록</Link>}
                      description="제품을 등록하면 최근 등록 제품과 가장 가까운 권장 사용 기한이 표시됩니다."
                      title="최근 등록 제품이 없습니다."
                    />
                  ) : (
                    <div className="dashboard-page__recent-grid">
                      {recentProducts.map((product) => (
                          <Link className="dashboard-page__recent-item" key={product.id} to={`/products/${product.id}`}>
                            {product.imageUrl ? (
                              <img alt={product.productName} src={product.imageUrl} />
                            ) : (
                              <span className="dashboard-page__recent-placeholder dashboard-page__placeholder" aria-hidden="true">◇</span>
                            )}
                            <span className="dashboard-page__recent-copy">
                              <small className="dashboard-page__brand">{product.brand || '브랜드 미입력'}</small>
                              <strong>{product.productName}{product.shadeName ? ` (${product.shadeName})` : ''}</strong>
                            </span>
                          </Link>
                      ))}
                    </div>
                  )}
                </Card>
                <Card className="dashboard-page__distribution" role="region" aria-labelledby="dashboard-distribution-title">
                  <h2 id="dashboard-distribution-title">기한 구간 분포</h2>
                  <p>우선 사용 제품의 기한 상태를 한눈에 확인해 보세요.</p>
                  <div className="dashboard-page__buckets">
                    {deadlineBuckets.map((bucket) => (
                      <div className={`dashboard-page__bucket dashboard-page__bucket--${bucket.key}`} key={bucket.key}>
                        <span>{bucket.label}</span>
                        <span className="dashboard-page__track" aria-hidden="true">
                          <span style={{ width: `${(bucket.count / maxDeadlineBucketCount) * 100}%` }} />
                        </span>
                        <strong>{bucket.count}개</strong>
                      </div>
                    ))}
                  </div>
                </Card>
              </div>
            </div>
          </>
        )
      )}
      {loadState === 'success' && !dashboard && (
        <EmptyState description="잠시 후 다시 시도해 주세요." title="대시보드 데이터를 표시할 수 없습니다." />
      )}
    </main>
  );
}
