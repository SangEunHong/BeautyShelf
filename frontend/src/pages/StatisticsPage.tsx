import { CSSProperties, useEffect, useMemo, useState } from 'react';
import {
  BrandStatistics,
  CategoryStatistics,
  getBrandStatistics,
  getCategoryStatistics,
  getDiscardedProducts,
  getDiscardedStatistics,
  getFinishedProducts,
  getFinishedStatistics,
  getRepurchaseStatistics,
  RepurchaseProduct,
  RepurchaseStatistics,
  StatusStatistics,
  StatusChangedProductUnit,
} from '../api/statisticsApi';
import { MetricCard } from '../components/dashboard/MetricCard';
import { ProductImage } from '../components/product/ProductImage';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

type LoadState = 'idle' | 'loading' | 'success' | 'error';
type RepurchaseView = 'brand' | 'product';
type RatioView = 'category' | 'brand';
type HistoryView = 'finished' | 'discarded';

type RepurchaseChartItem = {
  id: string;
  label: string;
  value: number;
  detail: string;
};

type RatioChartItem = {
  id: string;
  label: string;
  unitCount: number;
  productCount: number;
  color: string;
};

const CHART_COLORS = ['#d8a3b8', '#8a72c7', '#cfe0d0', '#f8edd1', '#eadff9', '#f1dfd8'];

function getMaxValue(items: Array<{ value: number }>) {
  return Math.max(1, ...items.map((item) => item.value));
}

function getTotalUnitCount(items: RatioChartItem[]) {
  return items.reduce((sum, item) => sum + item.unitCount, 0);
}

function getPercent(value: number, total: number) {
  if (total <= 0) {
    return 0;
  }
  return Math.round((value / total) * 100);
}

function formatProductName(product: RepurchaseProduct) {
  return [product.brand, product.productName].filter(Boolean).join(' ');
}

function formatHistoryProductName(product: StatusChangedProductUnit) {
  const baseName = [product.brand, product.productName].filter(Boolean).join(' ');
  return product.shadeName ? `${baseName}(${product.shadeName})` : baseName;
}

function formatDate(value: string | null) {
  if (!value) {
    return '기록 없음';
  }

  return value.slice(0, 10).replace(/-/g, '.');
}

function toRepurchaseBrandItems(products: RepurchaseProduct[]): RepurchaseChartItem[] {
  const grouped = new Map<string, { productCount: number; unitCount: number; registrationCount: number }>();

  products.forEach((product) => {
    const brand = product.brand || '브랜드 미입력';
    const current = grouped.get(brand) ?? { productCount: 0, unitCount: 0, registrationCount: 0 };
    grouped.set(brand, {
      productCount: current.productCount + 1,
      unitCount: current.unitCount + product.unitCount,
      registrationCount: current.registrationCount + product.registeredDateCount,
    });
  });

  return Array.from(grouped.entries())
    .map(([brand, value]) => ({
      id: brand,
      label: brand,
      value: value.registrationCount,
      detail: `${value.productCount}개 제품 · ${value.unitCount}개 보유`,
    }))
    .sort((first, second) => second.value - first.value);
}

function toRepurchaseProductItems(products: RepurchaseProduct[]): RepurchaseChartItem[] {
  return products
    .map((product) => ({
      id: String(product.productId),
      label: formatProductName(product),
      value: product.registeredDateCount,
      detail: `${product.unitCount}개 보유 · ${product.registeredDateCount}회 등록`,
    }))
    .sort((first, second) => second.value - first.value);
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
  const [brands, setBrands] = useState<BrandStatistics[]>([]);
  const [categories, setCategories] = useState<CategoryStatistics[]>([]);
  const [finished, setFinished] = useState<StatusStatistics | null>(null);
  const [discarded, setDiscarded] = useState<StatusStatistics | null>(null);
  const [finishedProducts, setFinishedProducts] = useState<StatusChangedProductUnit[]>([]);
  const [discardedProducts, setDiscardedProducts] = useState<StatusChangedProductUnit[]>([]);
  const [repurchases, setRepurchases] = useState<RepurchaseStatistics | null>(null);
  const [repurchaseView, setRepurchaseView] = useState<RepurchaseView>('brand');
  const [ratioView, setRatioView] = useState<RatioView>('category');
  const [historyView, setHistoryView] = useState<HistoryView>('finished');
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
    setLoadState('loading');
    Promise.all([
      getBrandStatistics(),
      getCategoryStatistics(),
      getFinishedStatistics(),
      getDiscardedStatistics(),
      getRepurchaseStatistics(),
      getFinishedProducts(),
      getDiscardedProducts(),
    ])
      .then(([
        brandData,
        categoryData,
        finishedData,
        discardedData,
        repurchaseData,
        finishedProductData,
        discardedProductData,
      ]) => {
        setBrands(brandData);
        setCategories(categoryData);
        setFinished(finishedData);
        setDiscarded(discardedData);
        setRepurchases(repurchaseData);
        setFinishedProducts(finishedProductData);
        setDiscardedProducts(discardedProductData);
        setLoadState('success');
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '통계를 불러오지 못했습니다.');
        setLoadState('error');
      });
  }, []);

  const repurchaseItems = useMemo(() => {
    const products = repurchases?.products ?? [];
    return repurchaseView === 'brand' ? toRepurchaseBrandItems(products) : toRepurchaseProductItems(products);
  }, [repurchaseView, repurchases]);

  const ratioItems = useMemo(() => {
    return ratioView === 'category' ? toCategoryRatioItems(categories) : toBrandRatioItems(brands);
  }, [brands, categories, ratioView]);

  const maxRepurchaseValue = getMaxValue(repurchaseItems);
  const totalRatioUnitCount = getTotalUnitCount(ratioItems);
  const donutStyle = { '--statistics-donut': buildDonutGradient(ratioItems) } as CSSProperties;
  const historyItems = historyView === 'finished' ? finishedProducts : discardedProducts;
  const historyDateLabel = historyView === 'finished' ? '사용완료일' : '폐기일';
  const historyStatusLabel = historyView === 'finished' ? '사용완료' : '폐기';

  return (
    <main className="page statistics-page">
      <PageTitle
        description="보유 제품의 사용 흐름, 재구매 경향, 브랜드와 카테고리 비율을 한눈에 확인합니다."
        eyebrow="Statistics"
        title="통계"
      />

      {loadState === 'loading' && <StatusMessage>통계를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && (
        <>
          <section className="dashboard-metric-grid statistics-metric-grid" aria-label="통계 주요 지표">
            <MetricCard hint="보유 제품 기준" label="사용완료" tone="blush" value={finished?.unitCount ?? 0} />
            <MetricCard hint="보유 제품 기준" label="폐기" tone="danger" value={discarded?.unitCount ?? 0} />
            <MetricCard
              hint="다시 등록한 제품"
              label="재구매 제품"
              tone="lavender"
              value={repurchases?.repurchaseProductCount ?? 0}
            />
          </section>

          <section className="statistics-dashboard-grid">
            <article className="statistics-panel statistics-visual-card">
              <div className="section-title-row">
                <div>
                  <h2>재구매 현황</h2>
                  <p>다시 등록한 제품 흐름을 브랜드와 제품 기준으로 봅니다.</p>
                </div>
                <div className="statistics-segmented-control" aria-label="재구매 현황 보기 방식">
                  <button
                    className={repurchaseView === 'brand' ? 'is-active' : ''}
                    type="button"
                    onClick={() => setRepurchaseView('brand')}
                  >
                    브랜드별
                  </button>
                  <button
                    className={repurchaseView === 'product' ? 'is-active' : ''}
                    type="button"
                    onClick={() => setRepurchaseView('product')}
                  >
                    제품별
                  </button>
                </div>
              </div>

              {repurchaseItems.length === 0 ? (
                <EmptyState
                  className="dashboard-empty-state"
                  description="같은 제품을 다른 날 다시 등록하면 이곳에 표시됩니다."
                  title="재구매 현황이 없습니다."
                />
              ) : (
                <div className="statistics-column-chart">
                  {repurchaseItems.map((item, index) => (
                    <div className="statistics-column-chart__item" key={item.id}>
                      <div className="statistics-column-chart__bar-wrap">
                        <span
                          className="statistics-column-chart__bar"
                          style={
                            {
                              '--bar-height': `${Math.max(18, (item.value / maxRepurchaseValue) * 190)}px`,
                              '--bar-color': CHART_COLORS[index % CHART_COLORS.length],
                            } as CSSProperties
                          }
                        />
                      </div>
                      <strong>{item.label}</strong>
                      <small>{item.detail}</small>
                    </div>
                  ))}
                </div>
              )}
            </article>

            <article className="statistics-panel statistics-visual-card">
              <div className="section-title-row">
                <div>
                  <h2>보유 비율</h2>
                  <p>보유 제품 기준으로 어느 쪽에 많이 쌓여 있는지 확인합니다.</p>
                </div>
                <div className="statistics-segmented-control" aria-label="보유 비율 보기 방식">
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
                <EmptyState
                  className="dashboard-empty-state"
                  description="제품을 등록하면 보유 비율이 표시됩니다."
                  title="보유 비율이 없습니다."
                />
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
                          <small>· 제품 {item.productCount}개</small>
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </article>
          </section>

          <section className="statistics-panel statistics-history-card">
            <div className="section-title-row">
              <div>
                <h2>완료/폐기 기록</h2>
                <p>전체 기간 기준으로 사용완료와 폐기 흐름을 확인합니다.</p>
              </div>
              <div className="statistics-segmented-control" aria-label="완료/폐기 기록 보기 방식">
                <button
                  className={historyView === 'finished' ? 'is-active' : ''}
                  type="button"
                  onClick={() => setHistoryView('finished')}
                >
                  사용완료
                </button>
                <button
                  className={historyView === 'discarded' ? 'is-active' : ''}
                  type="button"
                  onClick={() => setHistoryView('discarded')}
                >
                  폐기
                </button>
              </div>
            </div>
            <div className="statistics-history-layout">
              <div className="statistics-history-summary">
                <div>
                  <span>사용완료</span>
                  <strong>{finished?.unitCount ?? 0}</strong>
                  <small>끝까지 사용한 보유 제품</small>
                </div>
                <div>
                  <span>폐기</span>
                  <strong>{discarded?.unitCount ?? 0}</strong>
                  <small>폐기 처리한 보유 제품</small>
                </div>
              </div>
              {historyItems.length === 0 ? (
                <EmptyState
                  className="dashboard-empty-state statistics-history-empty"
                  description={
                    historyView === 'finished'
                      ? '사용완료 처리한 제품이 생기면 이곳에 표시됩니다.'
                      : '폐기 처리한 제품이 생기면 이곳에 표시됩니다.'
                  }
                  title={historyView === 'finished' ? '사용완료 기록이 없습니다.' : '폐기 기록이 없습니다.'}
                />
              ) : (
                <div className="statistics-history-list">
                  {historyItems.map((item) => (
                    <article className="statistics-history-item" key={item.productUnitId}>
                      <ProductImage alt={item.productName} imageUrl={item.imageUrl} />
                      <div className="statistics-history-item__body">
                        <div className="statistics-history-item__title-row">
                          <div>
                            <h3>{formatHistoryProductName(item)}</h3>
                          </div>
                        </div>
                        <dl className="statistics-history-meta">
                          <div>
                            <dt>등록일</dt>
                            <dd>{formatDate(item.registeredDate)}</dd>
                          </div>
                          <div>
                            <dt>사용시작일</dt>
                            <dd>{formatDate(item.openedDate)}</dd>
                          </div>
                          <div>
                            <dt>{historyDateLabel}</dt>
                            <dd>{formatDate(item.statusChangedDate)}</dd>
                          </div>
                          <div>
                            <dt>유통기한</dt>
                            <dd>{formatDate(item.expirationDate)}</dd>
                          </div>
                        </dl>
                        {historyView === 'discarded' && (
                          <p className="statistics-history-item__discard-reason">
                            <span>폐기사유</span>
                            {item.discardReason || '기록 없음'}
                          </p>
                        )}
                      </div>
                      <strong className="statistics-history-item__status">{historyStatusLabel}</strong>
                    </article>
                  ))}
                </div>
              )}
            </div>
          </section>
        </>
      )}
    </main>
  );
}
