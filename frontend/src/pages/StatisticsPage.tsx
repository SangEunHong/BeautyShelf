import { CSSProperties, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  BrandStatistics,
  CategoryStatistics,
  CategoryUsageResult,
  getBrandStatistics,
  getCategoryStatistics,
  getCategoryUsageResults,
  getMonthlyUsageResults,
  getProductUsageResults,
  getStatisticsSummary,
  MonthlyUsageResult,
  ProductUsageResult,
  StatisticsSummary,
} from '../api/statisticsApi';
import { MetricCard } from '../components/dashboard/MetricCard';
import { EmptyState } from '../components/ui/EmptyState';
import { Button } from '../components/ui/Button';
import '../styles/statistics.css';
import { StatusMessage } from '../components/ui/StatusMessage';

type LoadState = 'idle' | 'loading' | 'success' | 'error';
type RatioView = 'category' | 'brand';

type RatioChartItem = {
  id: string;
  label: string;
  unitCount: number;
  productCount: number;
  color: string;
};

const CHART_COLORS = ['var(--ui-primary)', 'var(--ui-success)', 'var(--ui-warning)', 'var(--ui-danger)', 'var(--ui-primary-soft)', 'var(--ui-muted)'];

function getMaxValue(values: number[]) {
  return Math.max(1, ...values);
}

function getTotalUnitCount(items: RatioChartItem[]) {
  return items.reduce((sum, item) => sum + item.unitCount, 0);
}

function getPercent(value: number, total: number) {
  return total <= 0 ? 0 : Math.round((value / total) * 100);
}

function formatMonth(value: string) {
  return value.replace('-', '.');
}

function formatRate(value: number) {
  return `${value.toLocaleString('ko-KR', { maximumFractionDigits: 1 })}%`;
}

function toCategoryRatioItems(categories: CategoryStatistics[]): RatioChartItem[] {
  return categories.map((category, index) => ({
    id: String(category.categoryId),
    label: category.categoryName,
    productCount: category.productCount,
    unitCount: category.unitCount,
    color: CHART_COLORS[index % CHART_COLORS.length],
  }));
}

function toBrandRatioItems(brands: BrandStatistics[]): RatioChartItem[] {
  return brands.map((brand, index) => ({
    id: brand.brand,
    label: brand.brand,
    productCount: brand.productCount,
    unitCount: brand.unitCount,
    color: CHART_COLORS[index % CHART_COLORS.length],
  }));
}

function buildDonutGradient(items: RatioChartItem[]) {
  const total = getTotalUnitCount(items);
  if (total <= 0) {
    return 'conic-gradient(var(--ui-border-soft) 0 100%)';
  }

  let current = 0;
  const segments = items.map((item) => {
    const next = current + (item.unitCount / total) * 100;
    const segment = `${item.color} ${current}% ${next}%`;
    current = next;
    return segment;
  });

  return `conic-gradient(${segments.join(', ')})`;
}

export function StatisticsPage() {
  const navigate = useNavigate();
  const [brands, setBrands] = useState<BrandStatistics[]>([]);
  const [categories, setCategories] = useState<CategoryStatistics[]>([]);
  const [categoryUsageResults, setCategoryUsageResults] = useState<CategoryUsageResult[]>([]);
  const [monthlyUsageResults, setMonthlyUsageResults] = useState<MonthlyUsageResult[]>([]);
  const [summary, setSummary] = useState<StatisticsSummary | null>(null);
  const [productUsageResults, setProductUsageResults] = useState<ProductUsageResult[]>([]);
  const [ratioView, setRatioView] = useState<RatioView>('category');
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
    setLoadState('loading');
    setErrorMessage('');
    Promise.all([
      getStatisticsSummary(),
      getBrandStatistics(),
      getCategoryStatistics(),
      getProductUsageResults(),
      getMonthlyUsageResults(),
      getCategoryUsageResults(),
    ])
      .then(([summaryData, brandData, categoryData, productUsageData, monthlyData, categoryUsageData]) => {
        setSummary(summaryData);
        setBrands(brandData);
        setCategories(categoryData);
        setProductUsageResults(productUsageData);
        setMonthlyUsageResults(monthlyData);
        setCategoryUsageResults(categoryUsageData);
        setLoadState('success');
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '통계를 불러오지 못했습니다.');
        setLoadState('error');
      });
  }, []);

  const ratioItems = useMemo(
    () => (ratioView === 'category' ? toCategoryRatioItems(categories) : toBrandRatioItems(brands)),
    [brands, categories, ratioView],
  );
  const totalRatioUnitCount = getTotalUnitCount(ratioItems);
  const donutStyle = { '--shelf-stats-donut': buildDonutGradient(ratioItems) } as CSSProperties;
  const monthlyMax = getMaxValue(monthlyUsageResults.flatMap((item) => [item.finishedCount, item.discardedCount]));
  const hasMonthlyResults = monthlyUsageResults.some((item) => item.finishedCount > 0 || item.discardedCount > 0);
  const hasAnyProduct = productUsageResults.some((item) => item.totalRegisteredCount > 0)
    || brands.some((item) => item.unitCount > 0)
    || categories.some((item) => item.unitCount > 0);
  const hasUsageResults = productUsageResults.some((item) => item.finishedCount > 0 || item.discardedCount > 0);
  const hasCategoryUsageResults = categoryUsageResults.length > 0;
  const currentMonthResult = monthlyUsageResults[monthlyUsageResults.length - 1];
  const recentThreeMonthResults = monthlyUsageResults.slice(-3);
  const recentThreeMonthFinished = recentThreeMonthResults.reduce((sum, item) => sum + item.finishedCount, 0);
  const recentThreeMonthDiscarded = recentThreeMonthResults.reduce((sum, item) => sum + item.discardedCount, 0);
  const mostUsedCategory = categoryUsageResults
    .filter((item) => item.finishedCount > 0)
    .sort((left, right) => right.finishedCount - left.finishedCount || left.categoryName.localeCompare(right.categoryName))[0]?.categoryName ?? '-';
  const mostOwnedBrand = brands.reduce<BrandStatistics | null>((current, item) => (
    !current || item.unitCount > current.unitCount || (item.unitCount === current.unitCount && item.brand.localeCompare(current.brand) < 0)
      ? item
      : current
  ), null)?.brand ?? '-';
  const recentThreeMonthTotal = recentThreeMonthFinished + recentThreeMonthDiscarded;
  const recentThreeMonthDiscardRate = recentThreeMonthTotal === 0 ? null : (recentThreeMonthDiscarded / recentThreeMonthTotal) * 100;
  const isCompletelyEmpty = !hasAnyProduct
    && !hasUsageResults
    && !hasMonthlyResults
    && !hasCategoryUsageResults
    && (summary?.finishedUnitCount ?? 0) === 0
    && (summary?.discardedUnitCount ?? 0) === 0
    && (summary?.repurchasedProductCount ?? 0) === 0;
  return (
    <main className="page shelf-stats-page">
      <header className="shelf-stats-heading">
        <h1>통계</h1>
        <p>사용 결과와 현재 보유 비율을 한눈에 확인하세요.</p>
      </header>

      {loadState === 'loading' && <StatusMessage>통계를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && (
        <>
          <section className="shelf-stats-metric-grid" aria-label="통계 주요 지표">
            <article className="shelf-stats-metric-action">
              <MetricCard hint="현재 관리 중인 보유 제품" iconName="grid" label="현재 보유 제품" tone="lavender" value={`${summary?.currentOwnedUnitCount ?? 0}개`} />
            </article>
            <article className="shelf-stats-metric-action">
              <MetricCard hint="곧 확인이 필요한 제품" iconName="bellRing" label="30일 이내 만료" tone="warning" value={`${summary?.expiringSoonUnitCount ?? 0}개`} />
            </article>
            <article className="shelf-stats-metric-action">
              <MetricCard hint="유통기한이 지난 보유 제품" iconName="trash" label="만료된 제품" tone="danger" value={`${summary?.expiredUnitCount ?? 0}개`} />
            </article>
          </section>

          {isCompletelyEmpty ? (
            <section className="shelf-stats-empty-overview" aria-labelledby="shelf-stats-empty-title">
              <div className="shelf-stats-empty-overview__icon" aria-hidden="true">
                <span />
                <span />
                <span />
              </div>
              <h2 id="shelf-stats-empty-title">아직 통계 데이터가 없어요</h2>
              <p>사용 결과를 기록하면 보유 현황과 사용 패턴을 확인할 수 있어요.</p>
              <Button onClick={() => navigate('/products/new')} size="lg">첫 제품 등록하기</Button>
              <small>사용완료 또는 폐기 기록이 쌓이면 통계가 표시됩니다.</small>
            </section>
          ) : (
            <>
          <section className="shelf-stats-dashboard-grid">
            <article className="ui-card ui-card--default shelf-stats-panel shelf-stats-visual-card" id="product-usage-results">
              <div className="shelf-stats-panel-heading">
                <div>
                  <h2>사용 리포트</h2>
                  <p>최근 화장품 사용과 관리 현황을 한눈에 확인해보세요.</p>
                </div>
              </div>
              <div className="shelf-stats-report-grid">
                <ReportKpi label="이번 달 사용 완료" value={`${currentMonthResult?.finishedCount ?? 0}개`} />
                <ReportKpi label="이번 달 폐기" value={`${currentMonthResult?.discardedCount ?? 0}개`} />
                <ReportKpi label="주요 사용 카테고리" value={mostUsedCategory} />
                <ReportKpi label="최다 보유 브랜드" value={mostOwnedBrand} />
                <ReportKpi label="최근 3개월 폐기율" value={recentThreeMonthDiscardRate === null ? '-' : formatRate(recentThreeMonthDiscardRate)} />
                <ReportKpi label="재구매 제품 수" value={`${summary?.repurchasedProductCount ?? 0}개`} />
              </div>
              <div className="shelf-stats-list-action">
                <Button variant="ghost" size="sm" onClick={() => navigate('/statistics/usage-results')}>제품별 사용 기록 자세히 보기 →</Button>
              </div>
            </article>

            <article className="ui-card ui-card--default shelf-stats-panel shelf-stats-visual-card">
              <div className="shelf-stats-panel-heading">
                <div>
                  <h2>현재 보유 비율</h2>
                  <p>미개봉과 사용 중인 보유 제품만 기준으로 구성합니다.</p>
                </div>
                <div className="shelf-stats-segmented-control" aria-label="현재 보유 비율 보기 방식">
                  <button
                    aria-pressed={ratioView === 'category'}
                    className={ratioView === 'category' ? 'is-active' : ''}
                    type="button"
                    onClick={() => setRatioView('category')}
                  >
                    카테고리
                  </button>
                  <button
                    aria-pressed={ratioView === 'brand'}
                    className={ratioView === 'brand' ? 'is-active' : ''}
                    type="button"
                    onClick={() => setRatioView('brand')}
                  >
                    브랜드
                  </button>
                </div>
              </div>

              {ratioItems.length === 0 ? (
                <EmptyState className="shelf-stats-empty-state" description="보유 제품을 등록하면 비율을 확인할 수 있습니다." title="현재 보유 제품이 없습니다." />
              ) : (
                <div className="shelf-stats-ratio-layout">
                  <div className="shelf-stats-donut" style={donutStyle}>
                    <span>
                      <strong>{totalRatioUnitCount}</strong>
                      <small>개 보유</small>
                    </span>
                  </div>
                  <div className="shelf-stats-ratio-list">
                    {ratioItems.map((item) => (
                      <div className="shelf-stats-ratio-row" key={item.id}>
                        <span className="shelf-stats-ratio-row__name">
                          <i style={{ background: item.color }} />
                          {item.label}
                        </span>
                        <span className="shelf-stats-ratio-row__meta">
                          <strong>{getPercent(item.unitCount, totalRatioUnitCount)}%</strong>
                          <small>· 보유 제품 {item.unitCount}개</small>
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </article>
          </section>

          <section className="shelf-stats-results-grid" aria-label="사용 결과 통계">
            <article className="ui-card ui-card--default shelf-stats-panel shelf-stats-result-panel">
              <div className="shelf-stats-panel-heading">
                <div>
                  <h2>월별 사용 결과</h2>
                  <p>최근 6개월의 사용완료와 폐기 흐름을 비교합니다.</p>
                </div>
                <div className="shelf-stats-chart-legend" aria-label="월별 사용 결과 범례">
                  <span><i className="is-finished" />사용완료</span>
                  <span><i className="is-discarded" />폐기</span>
                </div>
              </div>
              {hasMonthlyResults ? (
                <div className="shelf-stats-monthly-chart">
                  {monthlyUsageResults.map((item) => (
                    <article
                      className="shelf-stats-monthly-chart__item"
                      key={item.month}
                      title={`${formatMonth(item.month)}: 사용완료 ${item.finishedCount}개, 폐기 ${item.discardedCount}개`}
                    >
                      <div className="shelf-stats-monthly-chart__bars">
                        <span
                          aria-label={`사용완료 ${item.finishedCount}개`}
                          className="is-finished"
                          style={{ '--bar-height': `${Math.max(8, (item.finishedCount / monthlyMax) * 156)}px` } as CSSProperties}
                        />
                        <span
                          aria-label={`폐기 ${item.discardedCount}개`}
                          className="is-discarded"
                          style={{ '--bar-height': `${Math.max(8, (item.discardedCount / monthlyMax) * 156)}px` } as CSSProperties}
                        />
                      </div>
                      <strong>{formatMonth(item.month)}</strong>
                      <small>완료 {item.finishedCount} · 폐기 {item.discardedCount}</small>
                    </article>
                  ))}
                </div>
              ) : (
                <EmptyState className="shelf-stats-empty-state" description="상태가 변경된 날짜가 있는 기록만 월별 결과에 포함합니다." title="최근 6개월간 사용완료·폐기 기록이 없습니다." />
              )}
            </article>

            <article className="ui-card ui-card--default shelf-stats-panel shelf-stats-result-panel">
              <div className="shelf-stats-panel-heading">
                <div>
                  <h2>카테고리별 사용 결과</h2>
                  <p>사용완료와 폐기를 함께 비교해 폐기율을 확인합니다.</p>
                </div>
              </div>
              {categoryUsageResults.length > 0 ? (
                <div className="shelf-stats-category-results">
                  {categoryUsageResults.map((item) => (
                    <article className="shelf-stats-category-result" key={item.categoryId} title={`${item.categoryName}: 사용완료 ${item.finishedCount}개, 폐기 ${item.discardedCount}개, 사용율 ${item.usageRate === null ? '기록 없음' : formatRate(item.usageRate)}`}>
                      <div className="shelf-stats-category-result__heading">
                        <strong>{item.categoryName}</strong>
                        <span>사용율 {item.usageRate === null ? '기록 없음' : formatRate(item.usageRate)}</span>
                      </div>
                      <div className="shelf-stats-category-result__bar" aria-label={`${item.categoryName} 사용완료 ${item.finishedCount}개, 폐기 ${item.discardedCount}개`}>
                        <span className="is-finished" style={{ width: `${(item.finishedCount / item.resultCount) * 100}%` }} />
                        <span className="is-discarded" style={{ width: `${(item.discardedCount / item.resultCount) * 100}%` }} />
                      </div>
                      <small>사용완료 {item.finishedCount} · 폐기 {item.discardedCount}</small>
                    </article>
                  ))}
                </div>
              ) : (
                <EmptyState className="shelf-stats-empty-state" description="사용완료 또는 폐기 처리한 제품이 생기면 카테고리별 결과가 표시됩니다." title="카테고리별 사용 결과가 없습니다." />
              )}
            </article>
          </section>
            </>
          )}
        </>
      )}
    </main>
  );
}

function ReportKpi({ label, value }: { label: string; value: string }) {
  return <article className="shelf-stats-report-kpi"><span>{label}</span><strong>{value}</strong></article>;
}
