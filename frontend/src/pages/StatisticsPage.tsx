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

type LoadState = 'idle' | 'loading' | 'success' | 'error';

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
      <section className="page-header">
        <div>
          <p className="eyebrow">Statistics</p>
          <h1>통계</h1>
        </div>
      </section>

      {loadState === 'loading' && <p className="status">통계를 불러오는 중입니다.</p>}
      {loadState === 'error' && <p className="status error">{errorMessage}</p>}

      {loadState === 'success' && (
        <>
          <section className="metric-grid">
            <article className="metric-card">
              <span>사용완료</span>
              <strong>{finished?.unitCount ?? 0}</strong>
            </article>
            <article className="metric-card">
              <span>폐기</span>
              <strong>{discarded?.unitCount ?? 0}</strong>
            </article>
            <article className="metric-card">
              <span>재구매 제품</span>
              <strong>{repurchases?.repurchaseProductCount ?? 0}</strong>
            </article>
          </section>

          <section className="dashboard-grid">
            <article className="panel-form">
              <h2>브랜드별</h2>
              <div className="compact-list">
                {brands.map((brand) => (
                  <div key={brand.brand}>
                    <span>{brand.brand}</span>
                    <strong>{brand.unitCount}개</strong>
                  </div>
                ))}
              </div>
            </article>

            <article className="panel-form">
              <h2>카테고리별</h2>
              <div className="compact-list">
                {categories.map((category) => (
                  <div key={category.categoryId}>
                    <span>{category.categoryName}</span>
                    <strong>{category.unitCount}개</strong>
                  </div>
                ))}
              </div>
            </article>
          </section>

          <section className="panel-form">
            <h2>재구매</h2>
            <div className="compact-list">
              {repurchases?.products.map((product) => (
                <div key={product.productId}>
                  <span>{[product.brand, product.productName].filter(Boolean).join(' / ')}</span>
                  <strong>{product.registeredDateCount}회</strong>
                </div>
              ))}
              {repurchases?.products.length === 0 && <p>재구매로 판단된 제품이 없습니다.</p>}
            </div>
          </section>
        </>
      )}
    </main>
  );
}
