import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  getProducts,
  ProductListParams,
  ProductStatusFilter,
  ProductSummary,
  ProductType,
} from '../api/productApi';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

const productTypeLabels: Record<ProductType, string> = {
  NORMAL: '일반',
  SAMPLE: '샘플',
  EYE_PRODUCT: '아이제품',
};

const dateStatusLabels = {
  SAFE: '여유',
  EXPIRING: '임박',
  EXPIRED: '만료',
};

type FilterKey = 'ALL' | 'UNOPENED' | 'IN_USE' | 'SAMPLE' | 'EXPIRING' | 'EXPIRED';

const filterOptions: Array<{ key: FilterKey; label: string; params: ProductListParams }> = [
  { key: 'ALL', label: '전체', params: {} },
  { key: 'UNOPENED', label: '미개봉', params: { status: 'UNOPENED' } },
  { key: 'IN_USE', label: '사용중', params: { status: 'IN_USE' } },
  { key: 'SAMPLE', label: '샘플', params: { type: 'SAMPLE' } },
  { key: 'EXPIRING', label: '임박 30일', params: { expiringWithinDays: 30 } },
  { key: 'EXPIRED', label: '만료', params: { status: 'EXPIRED' as ProductStatusFilter } },
];

function formatDday(dDay: number | null) {
  if (dDay === null) {
    return '-';
  }
  if (dDay === 0) {
    return 'D-day';
  }
  return dDay > 0 ? `D-${dDay}` : `D+${Math.abs(dDay)}`;
}

export function ProductListPage() {
  const [products, setProducts] = useState<ProductSummary[]>([]);
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');
  const [activeFilter, setActiveFilter] = useState<FilterKey>('ALL');

  useEffect(() => {
    const selectedFilter = filterOptions.find((option) => option.key === activeFilter);
    setLoadState('loading');
    getProducts(selectedFilter?.params ?? {})
      .then((data) => {
        setProducts(data);
        setLoadState('success');
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '제품 목록을 불러오지 못했습니다.');
        setLoadState('error');
      });
  }, [activeFilter]);

  return (
    <main className="page">
      <section className="page-header">
        <div>
          <p className="eyebrow">Dashboard</p>
          <h1>제품 목록</h1>
        </div>
        <Link className="button-link" to="/products/new">
          제품 등록
        </Link>
      </section>

      <section className="filter-bar" aria-label="제품 필터">
        {filterOptions.map((option) => (
          <button
            className={activeFilter === option.key ? 'is-active' : ''}
            key={option.key}
            type="button"
            onClick={() => setActiveFilter(option.key)}
          >
            {option.label}
          </button>
        ))}
      </section>

      {loadState === 'loading' && <p className="status">제품 목록을 불러오는 중입니다.</p>}
      {loadState === 'error' && <p className="status error">{errorMessage}</p>}

      {loadState === 'success' && products.length === 0 && (
        <section className="empty-state">
          <h2>표시할 제품이 없습니다.</h2>
          <p>필터를 바꾸거나 보유 중인 제품을 등록해 주세요.</p>
          <Link className="button-link" to="/products/new">
            제품 등록
          </Link>
        </section>
      )}

      {loadState === 'success' && products.length > 0 && (
        <section className="table-wrap" aria-label="제품 목록">
          <table>
            <thead>
              <tr>
                <th>이미지</th>
                <th>제품</th>
                <th>타입</th>
                <th>카테고리</th>
                <th>보유</th>
                <th>미개봉</th>
                <th>가장 임박</th>
                <th>D-day</th>
                <th>상태</th>
                <th>표시</th>
              </tr>
            </thead>
            <tbody>
              {products.map((product) => (
                <tr key={product.id}>
                  <td>
                    {product.imageUrl ? (
                      <img className="table-thumb" alt={product.productName} src={product.imageUrl} />
                    ) : (
                      <span className="thumb-placeholder">-</span>
                    )}
                  </td>
                  <td>
                    <Link to={`/products/${product.id}`}>
                      {[product.brand, product.productName, product.shadeName].filter(Boolean).join(' / ')}
                    </Link>
                  </td>
                  <td>{productTypeLabels[product.productType]}</td>
                  <td>{product.categoryName}</td>
                  <td>{product.totalUnitCount}</td>
                  <td>{product.unopenedUnitCount}</td>
                  <td>{product.nearestRecommendedUseByDate ?? '-'}</td>
                  <td>{formatDday(product.nearestDDay)}</td>
                  <td>{product.nearestDateStatus ? dateStatusLabels[product.nearestDateStatus] : '-'}</td>
                  <td>
                    <div className="badge-row">
                      {product.multipleOwned && <span className="badge">복수</span>}
                      {product.repurchase && <span className="badge">재구매</span>}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}
    </main>
  );
}
