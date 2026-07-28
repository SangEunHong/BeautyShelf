import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Dashboard, DashboardPriorityProductUnit, getDashboard } from '../api/dashboardApi';
import { DateStatus, UsageStatus } from '../api/productApi';
import { MetricCard } from '../components/dashboard/MetricCard';
import { Badge, DdayBadge } from '../components/ui/Badge';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';
import { formatProductDisplayName } from '../utils/productDisplayName';
import { formatDDay, formatDeadlineDate, resolveDeadlineBasis } from '../utils/deadline';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

function getDateStatusBadgeTone(dateStatus: DateStatus | null) {
  if (dateStatus === 'EXPIRED') {
    return 'danger';
  }
  if (dateStatus === 'EXPIRING') {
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

const usageStatusLabels: Record<UsageStatus, string> = {
  UNOPENED: '미개봉',
  IN_USE: '사용중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

function getUsageStatusBadgeTone(usageStatus: UsageStatus) {
  if (usageStatus === 'IN_USE') {
    return 'warning';
  }
  if (usageStatus === 'FINISHED') {
    return 'success';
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

function formatDashboardUnitNo(unit: DashboardPriorityProductUnit) {
  return unit.unitNo ? `보유 제품 #${unit.unitNo}` : '보유 제품';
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

export function DashboardPage() {
  const [dashboard, setDashboard] = useState<Dashboard | null>(null);
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');
  const deadlineBuckets = dashboard ? createDeadlineBuckets(dashboard.firstUseToday) : [];
  const maxDeadlineBucketCount = Math.max(1, ...deadlineBuckets.map((bucket) => bucket.count));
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
    <main className="page page--dashboard prototype-app-page">
      <PageTitle
        className="prototype-page-title prototype-page-title--dashboard"
        actions={!isDashboardCompletelyEmpty && (
          <Link className="button-link" to="/products/new">
            제품 등록
          </Link>
        )}
        description="보유한 제품별로 가장 먼저 써야 할 날짜를 계산하고, 오늘 먼저 써야 할 제품을 한눈에 보여줍니다."
        eyebrow="Dashboard"
        title="My beauty shelf"
      />

      {loadState === 'loading' && <StatusMessage>대시보드를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && dashboard && (
        isDashboardCompletelyEmpty ? (
          <EmptyState
            action={<Link className="button-link" to="/products/new">첫 제품 등록하기</Link>}
            className="ui-empty-state--overview dashboard-empty-overview"
            description="제품을 등록하면 사용기한과 우선 사용 순서를 한눈에 확인할 수 있어요."
            helperText="유통기한과 개봉일을 기준으로 자동 계산됩니다."
            icon={<span className="ui-empty-state__product-icon" />}
            title="아직 등록된 제품이 없어요"
          />
        ) : (
          <>
          <section className="dashboard-metric-grid" aria-label="대시보드 주요 지표">
            <MetricCard hint="보유 제품 기준" label="전체 제품" value={dashboard.totalProductCount} />
            <MetricCard hint="개봉 후 사용 중" label="사용중" tone="blush" value={dashboard.inUseUnitCount} />
            <MetricCard hint="아직 개봉 전" label="미개봉" tone="cream" value={dashboard.unopenedUnitCount} />
            <MetricCard hint="D-day 확인 필요" label="임박" tone="warning" value={dashboard.expiringUnitCount} />
            <MetricCard hint="상태 변경 권장" label="만료" tone="danger" value={dashboard.expiredUnitCount} />
          </section>

          <section className="dashboard-prototype-overview" aria-label="BeautyShelf overview">
            <article className="dashboard-prototype-chart dashboard-panel">
              <div className="section-title-row">
                <div>
                  <h2>기한 구간 분포</h2>
                  <p className="dashboard-deadline-distribution__description">
                    우선 확인할 보유 제품을
                    <br className="dashboard-deadline-distribution__mobile-break" />
                    남은 기한별로 나누어 보여드려요.
                  </p>
                </div>
                <Badge tone="lavender">우선 확인 {dashboard.firstUseToday.length}개</Badge>
              </div>
              <div className="dashboard-deadline-distribution" aria-label="기한 구간별 보유 제품 수">
                {deadlineBuckets.map((bucket) => (
                  <div className={`dashboard-deadline-bucket dashboard-deadline-bucket--${bucket.key}`} key={bucket.key}>
                    <span className="dashboard-deadline-bucket__label">{bucket.label}</span>
                    <span className="dashboard-deadline-bucket__track" aria-hidden="true">
                      <span style={{ width: `${(bucket.count / maxDeadlineBucketCount) * 100}%` }} />
                    </span>
                    <strong>{bucket.count}개</strong>
                  </div>
                ))}
              </div>
            </article>

            <article className="dashboard-prototype-today dashboard-panel">
              <div className="section-title-row">
                <div>
                  <h2>먼저 사용해야되는 제품</h2>
                  <p>사용기한이 임박한 제품부터 보여줍니다.</p>
                </div>
                <Badge tone="warning">{dashboard.firstUseToday.length}개</Badge>
              </div>
              {dashboard.firstUseToday.length === 0 ? (
                <EmptyState
                  className="dashboard-empty-state"
                  description="현재 임박한 보유 제품이 없습니다."
                  title="오늘 먼저 쓸 제품이 없어요."
                />
              ) : (
                <div className="dashboard-prototype-today-list">
                  {dashboard.firstUseToday.slice(0, 2).map((unit, index) => {
                    const displayName = formatDashboardUnitTitle(unit, dashboard.recentProducts, index);
                    const thumbnailImageUrl = getDashboardThumbnailImageUrl(unit, dashboard.recentProducts);
                  const deadline = resolveDeadlineBasis(unit);

                    return (
                      <Link className="dashboard-prototype-today-item" key={`${unit.productId}-${unit.productUnitId ?? index}`} to={`/products/${unit.productId}`}>
                        {thumbnailImageUrl ? (
                          <img className="product-image product-image--tiny" alt={displayName} src={thumbnailImageUrl} />
                        ) : (
                          <span className="product-image product-image--tiny product-image--placeholder" aria-hidden="true">
                            <span />
                          </span>
                        )}
                        <span className="dashboard-prototype-today-copy">
                          <strong>{displayName}</strong>
                          <small>{formatDashboardUnitNo(unit)} · {deadline?.label ?? '유통기한'} {formatDeadlineDate(deadline?.targetDate)}</small>
                          {deadline?.label === '개봉 후 사용기한' && (
                            <small>유통기한 {formatDeadlineDate(unit.expirationDate)} · {formatDDay(unit.expirationDate)}</small>
                          )}
                        </span>
                        <span className="dashboard-prototype-today-badges">
                          {deadline && <DdayBadge dDay={unit.dDay}>{formatDDay(deadline.targetDate)} · {deadline.label}</DdayBadge>}
                          <Badge tone={getUsageStatusBadgeTone(unit.usageStatus)}>{usageStatusLabels[unit.usageStatus]}</Badge>
                        </span>
                      </Link>
                    );
                  })}
                </div>
              )}
            </article>
          </section>

          <section className="dashboard-panel">
            <div className="section-title-row">
              <div>
                <h2>최근 등록 제품</h2>
                <p>최근 등록한 제품과 가장 가까운 기한을 보여드립니다.</p>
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
                {dashboard.recentProducts.map((product) => {
                  const deadline = resolveDeadlineBasis({
                    usageStatus: product.nearestUsageStatus,
                    expirationDate: product.nearestExpirationDate,
                    openedExpirationDate: product.nearestOpenedExpirationDate,
                    recommendedUseByDate: product.nearestRecommendedUseByDate,
                    effectiveDeadlineBasis: product.nearestEffectiveDeadlineBasis,
                  });
                  return (
                  <Link className="dashboard-product-row" key={product.id} to={`/products/${product.id}`}>
                    <span className="inline-product">
                      {product.imageUrl && <img alt={product.productName} src={product.imageUrl} />}
                      <span>
                        <strong>{formatProductDisplayName(product)}</strong>
                        <small>{product.categoryName}</small>
                      </span>
                    </span>
                    <span className="badge-row">
                      {deadline && <DdayBadge dDay={product.nearestDDay}>{formatDDay(deadline.targetDate)}</DdayBadge>}
                      {deadline && <Badge tone="lavender">{deadline.label}</Badge>}
                      <Badge tone={getDateStatusBadgeTone(product.nearestDateStatus)}>{getDateStatusLabel(product.nearestDateStatus)}</Badge>
                    </span>
                  </Link>
                  );
                })}
              </div>
            )}
          </section>
          </>
        )
      )}

      {loadState === 'success' && !dashboard && (
        <EmptyState description="잠시 후 다시 시도해 주세요." title="대시보드 데이터를 표시할 수 없습니다." />
      )}
    </main>
  );
}
