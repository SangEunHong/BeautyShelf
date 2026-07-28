import { CSSProperties, useEffect, useMemo, useRef, useState } from 'react';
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
import { PageTitle } from '../components/ui/PageTitle';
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

const CHART_COLORS = ['#d8a3b8', '#8a72c7', '#cfe0d0', '#f8edd1', '#eadff9', '#f1dfd8'];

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
    return 'conic-gradient(#eee7f6 0 100%)';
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
  const productUsageSectionRef = useRef<HTMLElement>(null);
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
  const donutStyle = { '--statistics-donut': buildDonutGradient(ratioItems) } as CSSProperties;
  const monthlyMax = getMaxValue(monthlyUsageResults.flatMap((item) => [item.finishedCount, item.discardedCount]));
  const hasMonthlyResults = monthlyUsageResults.some((item) => item.finishedCount > 0 || item.discardedCount > 0);
  const hasAnyProduct = productUsageResults.some((item) => item.totalRegisteredCount > 0)
    || brands.some((item) => item.unitCount > 0)
    || categories.some((item) => item.unitCount > 0);
  const hasUsageResults = productUsageResults.some((item) => item.finishedCount > 0 || item.discardedCount > 0);
  const hasCategoryUsageResults = categoryUsageResults.length > 0;
  const isCompletelyEmpty = !hasAnyProduct
    && !hasUsageResults
    && !hasMonthlyResults
    && !hasCategoryUsageResults
    && (summary?.finishedUnitCount ?? 0) === 0
    && (summary?.discardedUnitCount ?? 0) === 0
    && (summary?.repurchasedProductCount ?? 0) === 0;
  function showProductUsageResults() {
    productUsageSectionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  return (
    <main className="page statistics-page">
      <PageTitle
        description="사용 결과와 현재 보유 비율을 한눈에 확인하세요."
        eyebrow="Statistics"
        title="통계"
      />

      {loadState === 'loading' && <StatusMessage>통계를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && (
        <>
          <section className="dashboard-metric-grid statistics-metric-grid" aria-label="통계 주요 지표">
            <button
              aria-label={`사용완료 제품 ${summary?.finishedUnitCount ?? 0}개 보기`}
              className="statistics-metric-action"
              type="button"
              onClick={() => navigate('/products?tab=finished')}
            >
              <MetricCard hint="끝까지 사용한 보유 제품" label="사용완료" tone="blush" value={summary?.finishedUnitCount ?? 0} />
            </button>
            <button
              aria-label={`폐기 제품 ${summary?.discardedUnitCount ?? 0}개 보기`}
              className="statistics-metric-action"
              type="button"
              onClick={() => navigate('/products?tab=discarded')}
            >
              <MetricCard hint="폐기 처리한 보유 제품" label="폐기" tone="danger" value={summary?.discardedUnitCount ?? 0} />
            </button>
            <button
              aria-label="재구매 현황으로 이동"
              className="statistics-metric-action"
              type="button"
              onClick={showProductUsageResults}
            >
              <MetricCard
                hint={(summary?.repurchasedProductCount ?? 0) > 0 ? '별도로 다시 구매한 제품이에요.' : '아직 재구매 제품이 없어요.'}
                label="재구매 제품"
                tone="lavender"
                value={summary?.repurchasedProductCount ?? 0}
              />
            </button>
          </section>

          {isCompletelyEmpty ? (
            <section className="statistics-empty-overview" aria-labelledby="statistics-empty-title">
              <div className="statistics-empty-overview__icon" aria-hidden="true">
                <span />
                <span />
                <span />
              </div>
              <h2 id="statistics-empty-title">아직 통계 데이터가 없어요</h2>
              <p>사용 결과를 기록하면 보유 현황과 사용 패턴을 확인할 수 있어요.</p>
              <Button onClick={() => navigate('/products/new')} size="lg">첫 제품 등록하기</Button>
              <small>사용완료 또는 폐기 기록이 쌓이면 통계가 표시됩니다.</small>
            </section>
          ) : (
            <>
          <section className="statistics-dashboard-grid">
            <article className="statistics-panel statistics-visual-card" id="product-usage-results" ref={productUsageSectionRef} tabIndex={-1}>
              <div className="section-title-row">
                <div>
                  <h2>제품별 사용 결과</h2>
                  <p>어떤 제품을 실제로 많이 사용하고 끝까지 썼는지 확인해요.</p>
                </div>
              </div>
              {productUsageResults.length === 0 ? (
                <EmptyState
                  className="dashboard-empty-state"
                  description="제품을 등록하고 사용 결과가 쌓이면 이곳에서 확인할 수 있어요."
                  title="표시할 제품별 사용 결과가 없습니다."
                />
              ) : (
                <div className="statistics-product-usage-list">
                  {productUsageResults.map((item) => (
                    <article className="statistics-product-usage-row" key={item.productId}>
                      <strong>{[item.brand, item.productName, item.shadeName].filter(Boolean).join(' ')}</strong>
                      <span>전체 등록 {item.totalRegisteredCount}개 · 현재 보유 {item.currentHeldCount}개 · 사용완료 {item.finishedCount}개 · 폐기 {item.discardedCount}개 · 사용율 {item.usageRate === null ? '기록 없음' : formatRate(item.usageRate)}{item.isRepurchaseProduct ? ' · 재구매 제품' : ''}</span>
                    </article>
                  ))}
                </div>
              )}
            </article>

            <article className="statistics-panel statistics-visual-card">
              <div className="section-title-row">
                <div>
                  <h2>현재 보유 비율</h2>
                  <p>미개봉과 사용 중인 보유 제품만 기준으로 구성합니다.</p>
                </div>
                <div className="statistics-segmented-control" aria-label="현재 보유 비율 보기 방식">
                  <button
                    className={ratioView === 'category' ? 'is-active' : ''}
                    type="button"
                    onClick={() => setRatioView('category')}
                  >
                    카테고리
                  </button>
                  <button
                    className={ratioView === 'brand' ? 'is-active' : ''}
                    type="button"
                    onClick={() => setRatioView('brand')}
                  >
                    브랜드
                  </button>
                </div>
              </div>

              {ratioItems.length === 0 ? (
                <EmptyState className="dashboard-empty-state" description="보유 제품을 등록하면 비율을 확인할 수 있습니다." title="현재 보유 제품이 없습니다." />
              ) : (
                <div className="statistics-ratio-layout">
                  <div className="statistics-donut" style={donutStyle}>
                    <span>
                      <strong>{totalRatioUnitCount}</strong>
                      <small>개 보유</small>
                    </span>
                  </div>
                  <div className="statistics-ratio-list">
                    {ratioItems.map((item) => (
                      <div className="statistics-ratio-row" key={item.id}>
                        <span className="statistics-ratio-row__name">
                          <i style={{ background: item.color }} />
                          {item.label}
                        </span>
                        <span className="statistics-ratio-row__meta">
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

          <section className="statistics-results-grid" aria-label="사용 결과 통계">
            <article className="statistics-panel statistics-result-panel">
              <div className="section-title-row">
                <div>
                  <h2>월별 사용 결과</h2>
                  <p>최근 6개월의 사용완료와 폐기 흐름을 비교합니다.</p>
                </div>
                <div className="statistics-chart-legend" aria-label="월별 사용 결과 범례">
                  <span><i className="is-finished" />사용완료</span>
                  <span><i className="is-discarded" />폐기</span>
                </div>
              </div>
              {hasMonthlyResults ? (
                <div className="statistics-monthly-chart">
                  {monthlyUsageResults.map((item) => (
                    <article
                      className="statistics-monthly-chart__item"
                      key={item.month}
                      title={`${formatMonth(item.month)}: 사용완료 ${item.finishedCount}개, 폐기 ${item.discardedCount}개`}
                    >
                      <div className="statistics-monthly-chart__bars">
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
                <EmptyState className="dashboard-empty-state" description="상태가 변경된 날짜가 있는 기록만 월별 결과에 포함합니다." title="최근 6개월간 사용완료·폐기 기록이 없습니다." />
              )}
            </article>

            <article className="statistics-panel statistics-result-panel">
              <div className="section-title-row">
                <div>
                  <h2>카테고리별 사용 결과</h2>
                  <p>사용완료와 폐기를 함께 비교해 폐기율을 확인합니다.</p>
                </div>
              </div>
              {categoryUsageResults.length > 0 ? (
                <div className="statistics-category-results">
                  {categoryUsageResults.map((item) => (
                    <article className="statistics-category-result" key={item.categoryId} title={`${item.categoryName}: 사용완료 ${item.finishedCount}개, 폐기 ${item.discardedCount}개, 사용율 ${item.usageRate === null ? '기록 없음' : formatRate(item.usageRate)}`}>
                      <div className="statistics-category-result__heading">
                        <strong>{item.categoryName}</strong>
                        <span>사용율 {item.usageRate === null ? '기록 없음' : formatRate(item.usageRate)}</span>
                      </div>
                      <div className="statistics-category-result__bar" aria-label={`${item.categoryName} 사용완료 ${item.finishedCount}개, 폐기 ${item.discardedCount}개`}>
                        <span className="is-finished" style={{ width: `${(item.finishedCount / item.resultCount) * 100}%` }} />
                        <span className="is-discarded" style={{ width: `${(item.discardedCount / item.resultCount) * 100}%` }} />
                      </div>
                      <small>사용완료 {item.finishedCount} · 폐기 {item.discardedCount}</small>
                    </article>
                  ))}
                </div>
              ) : (
                <EmptyState className="dashboard-empty-state" description="사용완료 또는 폐기 처리한 제품이 생기면 카테고리별 결과가 표시됩니다." title="카테고리별 사용 결과가 없습니다." />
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
