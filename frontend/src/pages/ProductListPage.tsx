import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import productShelfImage from '../assets/product_shelf.png';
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

function resolveShelfColumnCount(width: number) {
  if (width >= 1280) {
    return 4;
  }
  if (width >= 1024) {
    return 3;
  }
  if (width >= 768) {
    return 2;
  }
  return 1;
}

function groupProductsByRow(products: ProductSummary[], columnCount: number) {
  const rows: ProductSummary[][] = [];
  for (let index = 0; index < products.length; index += columnCount) {
    rows.push(products.slice(index, index + columnCount));
  }
  return rows;
}

export function ProductListPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [products, setProducts] = useState<ProductSummary[]>([]);
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');
  const [activeFilter, setActiveFilter] = useState<FilterKey>('ALL');
  const [shelfColumnCount, setShelfColumnCount] = useState(() => (
    typeof window === 'undefined' ? 4 : resolveShelfColumnCount(window.innerWidth)
  ));
  const query = (searchParams.get('query') ?? '').trim();
  const normalizedQuery = query.toLocaleLowerCase('ko-KR');

  const filteredProducts = useMemo(() => {
    if (!normalizedQuery) return products;

    return products.filter((product) => [
      product.brand,
      product.productName,
      product.categoryName,
      product.shadeName,
    ].some((value) => (value ?? '').toLocaleLowerCase('ko-KR').includes(normalizedQuery)));
  }, [normalizedQuery, products]);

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

  useEffect(() => {
    const updateColumnCount = () => setShelfColumnCount(resolveShelfColumnCount(window.innerWidth));
    updateColumnCount();
    window.addEventListener('resize', updateColumnCount);
    return () => window.removeEventListener('resize', updateColumnCount);
  }, []);

  const productRows = groupProductsByRow(filteredProducts, shelfColumnCount);

  function handleSearchReset() {
    const nextParams = new URLSearchParams(searchParams);
    nextParams.delete('query');
    setSearchParams(nextParams, { replace: true });
  }

  return (
    <main className="page page--products prototype-app-page">
      <PageTitle
        className="prototype-page-title prototype-page-title--products"
        actions={
          <Link className="button-link" to="/products/new">
            제품 등록
          </Link>
        }
        description="보유 중인 제품과 가장 가까운 유통기한 또는 개봉 후 사용기한을 한눈에 확인할 수 있어요."
        eyebrow="Products"
        title="내 화장품"
      />

      <section className="product-list-toolbar" aria-label="제품 목록 도구">
        <FilterChips
          ariaLabel="제품 필터"
          className="product-list-filters"
          options={filterChipOptions}
          value={activeFilter}
          onChange={setActiveFilter}
        />
        <span className="product-list-count">{loadState === 'success' ? `${filteredProducts.length} products` : 'loading shelf'}</span>
      </section>

      {loadState === 'success' && query && (
        <div className="product-search-summary" aria-live="polite">
          <strong>‘{query}’ 검색 결과 {filteredProducts.length}개</strong>
          <button type="button" onClick={handleSearchReset}>검색 초기화</button>
        </div>
      )}

      {loadState === 'loading' && <StatusMessage>제품 목록을 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && query && filteredProducts.length === 0 && (
        <EmptyState
          action={<button className="button-link" type="button" onClick={handleSearchReset}>검색 초기화</button>}
          className="ui-empty-state--compact product-search-empty"
          description={`‘${query}’와 일치하는 보유 제품을 찾지 못했습니다.`}
          title="검색 결과가 없어요."
        />
      )}

      {loadState === 'success' && !query && products.length === 0 && (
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

      {loadState === 'success' && filteredProducts.length > 0 && (
        <section className="product-shelf-list" aria-label="제품 목록">
          {productRows.map((row) => (
            <div className="product-shelf-row" key={`shelf-row-${row[0].id}`}>
              <div
                className="product-shelf-row__cards"
                style={{ gridTemplateColumns: `repeat(${shelfColumnCount}, minmax(0, 1fr))` }}
              >
                {row.map((product) => (
                  <ProductCard key={product.id} product={product} />
                ))}
              </div>
              <div
                aria-hidden="true"
                className="product-shelf-row__shelf"
                style={{ borderImageSource: `url(${productShelfImage})` }}
              />
            </div>
          ))}
        </section>
      )}
    </main>
  );
}
