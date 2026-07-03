import { useEffect, useState } from 'react';
import {
  BrandStatistics,
  CategoryStatistics,
  getBrandStatistics,
  getCategoryStatistics,
  getDiscardedStatistics,
  getFinishedStatistics,
  getRepurchaseStatistics,
  RepurchaseStatistics,
  StatusStatistics,
} from '../api/statisticsApi';
import { MetricCard } from '../components/dashboard/MetricCard';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

function getMaxUnitCount(items: Array<{ unitCount: number }>) {
  return Math.max(1, ...items.map((item) => item.unitCount));
}

export function StatisticsPage() {
  const [brands, setBrands] = useState<BrandStatistics[]>([]);
  const [categories, setCategories] = useState<CategoryStatistics[]>([]);
  const [finished, setFinished] = useState<StatusStatistics | null>(null);
  const [discarded, setDiscarded] = useState<StatusStatistics | null>(null);
  const [repurchases, setRepurchases] = useState<RepurchaseStatistics | null>(null);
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
    ])
      .then(([brandData, categoryData, finishedData, discardedData, repurchaseData]) => {
        setBrands(brandData);
        setCategories(categoryData);
        setFinished(finishedData);
        setDiscarded(discardedData);
        setRepurchases(repurchaseData);
        setLoadState('success');
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '통계를 불러오지 못했습니다.');
        setLoadState('error');
      });
  }, []);

  return (
    <main className="page">
      <PageTitle
        description="브랜드별, 카테고리별, 사용완료/폐기/재구매 데이터를 Product와 ProductUnit 기준으로 확인합니다."
        eyebrow="Statistics"
        title="통계"
      />

      {loadState === 'loading' && <StatusMessage>통계를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && (
        <>
          <section className="dashboard-metric-grid statistics-metric-grid" aria-label="통계 주요 지표">
            <MetricCard hint="ProductUnit 기준" label="사용완료" tone="blush" value={finished?.unitCount ?? 0} />
            <MetricCard hint="ProductUnit 기준" label="폐기" tone="danger" value={discarded?.unitCount ?? 0} />
            <MetricCard
              hint="registeredDate 2개 이상"
              label="재구매 제품"
              tone="warning"
              value={repurchases?.repurchaseProductCount ?? 0}
            />
          </section>

          <section className="statistics-grid">
            <article className="statistics-panel">
              <div className="section-title-row">
                <div>
                  <h2>브랜드별 통계</h2>
                  <p>보유 ProductUnit 수 기준입니다.</p>
                </div>
              </div>
              {brands.length === 0 ? (
                <EmptyState className="dashboard-empty-state" description="제품을 등록하면 브랜드별 보유 현황이 표시됩니다." title="브랜드 통계가 없습니다." />
              ) : (
                <div className="statistics-bar-list">
                  {brands.map((brand) => (
                    <div className="statistics-bar-row" key={brand.brand}>
                      <div className="statistics-bar-row__label">
                        <span>{brand.brand}</span>
                        <strong>{brand.unitCount}개</strong>
                      </div>
                      <div className="statistics-bar-track">
                        <span style={{ width: `${(brand.unitCount / getMaxUnitCount(brands)) * 100}%` }} />
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </article>

            <article className="statistics-panel">
              <div className="section-title-row">
                <div>
                  <h2>카테고리별 통계</h2>
                  <p>카테고리별 Product와 ProductUnit 분포입니다.</p>
                </div>
              </div>
              {categories.length === 0 ? (
                <EmptyState className="dashboard-empty-state" description="제품을 등록하면 카테고리별 통계가 표시됩니다." title="카테고리 통계가 없습니다." />
              ) : (
                <div className="statistics-bar-list">
                  {categories.map((category) => (
                    <div className="statistics-bar-row" key={category.categoryId}>
                      <div className="statistics-bar-row__label">
                        <span>{category.categoryName}</span>
                        <strong>
                          {category.unitCount}개 · Product {category.productCount}
                        </strong>
                      </div>
                      <div className="statistics-bar-track">
                        <span style={{ width: `${(category.unitCount / getMaxUnitCount(categories)) * 100}%` }} />
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </article>
          </section>

          <section className="statistics-panel">
            <div className="section-title-row">
              <div>
                <h2>재구매 통계</h2>
                <p>서로 다른 registeredDate가 2개 이상인 Product 기준입니다.</p>
              </div>
            </div>
            {!repurchases || repurchases.products.length === 0 ? (
              <EmptyState className="dashboard-empty-state" description="동일 Product에 서로 다른 등록일이 2개 이상 생기면 표시됩니다." title="재구매로 판단된 제품이 없습니다." />
            ) : (
              <div className="statistics-repurchase-list">
                {repurchases.products.map((product) => (
                  <div key={product.productId}>
                    <span>{[product.brand, product.productName].filter(Boolean).join(' / ')}</span>
                    <strong>
                      {product.unitCount}개 보유 · {product.registeredDateCount}회 등록
                    </strong>
                  </div>
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </main>
  );
}
