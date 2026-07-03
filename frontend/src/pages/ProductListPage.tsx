import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  getProducts,
  ProductListParams,
  ProductStatusFilter,
  ProductSummary,
} from '../api/productApi';
import { ProductCard } from '../components/product/ProductCard';
import { EmptyState } from '../components/ui/EmptyState';
import { FilterChips, FilterChipOption } from '../components/ui/FilterChips';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

type FilterKey = 'ALL' | 'UNOPENED' | 'IN_USE' | 'SAMPLE' | 'EXPIRING' | 'EXPIRED';

const filterOptions: Array<{ key: FilterKey; label: string; params: ProductListParams }> = [
  { key: 'ALL', label: '전체', params: {} },
  { key: 'UNOPENED', label: '미개봉', params: { status: 'UNOPENED' } },
  { key: 'IN_USE', label: '사용중', params: { status: 'IN_USE' } },
  { key: 'SAMPLE', label: '샘플', params: { type: 'SAMPLE' } },
  { key: 'EXPIRING', label: '임박 30일', params: { expiringWithinDays: 30 } },
  { key: 'EXPIRED', label: '만료', params: { status: 'EXPIRED' as ProductStatusFilter } },
];

const filterChipOptions: Array<FilterChipOption<FilterKey>> = filterOptions.map(({ key, label }) => ({ key, label }));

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
      <PageTitle
        actions={
          <Link className="button-link" to="/products/new">
            제품 등록
          </Link>
        }
        description="목록은 Product 단위로 보여주고, D-day는 ProductUnit 중 가장 임박한 recommendedUseByDate를 기준으로 표시합니다."
        eyebrow="Products"
        title="내 화장품"
      />

      <FilterChips ariaLabel="제품 필터" options={filterChipOptions} value={activeFilter} onChange={setActiveFilter} />

      {loadState === 'loading' && <StatusMessage>제품 목록을 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && products.length === 0 && (
        <EmptyState
          action={
            <Link className="button-link" to="/products/new">
              제품 등록
            </Link>
          }
          description="필터를 바꾸거나 보유 중인 제품을 등록해 주세요."
          title="표시할 제품이 없습니다."
        />
      )}

      {loadState === 'success' && products.length > 0 && (
        <section className="product-card-grid" aria-label="제품 목록">
          {products.map((product) => (
            <ProductCard key={product.id} product={product} />
          ))}
        </section>
      )}
    </main>
  );
}
