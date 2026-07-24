import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import productShelfImage from '../assets/product_shelf.png';
import { getProduct, getProducts, ProductDetail } from '../api/productApi';
import {
  getDiscardedProducts,
  getFinishedProducts,
  StatusChangedProductUnit,
} from '../api/statisticsApi';
import { ProductCard } from '../components/product/ProductCard';
import { EmptyState } from '../components/ui/EmptyState';
import { FilterChips, FilterChipOption } from '../components/ui/FilterChips';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';
import {
  buildProductListCards,
  isDueFilter,
  ProductListCardViewModel,
  ProductListFilterKey,
  ProductStatusHistoryMap,
} from '../utils/productListView';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

const filterOptions: Array<FilterChipOption<ProductListFilterKey>> = [
  { key: 'ALL', label: '전체' },
  { key: 'UNOPENED', label: '미개봉' },
  { key: 'IN_USE', label: '사용중' },
  { key: 'SAMPLE', label: '샘플' },
  { key: 'D_90', label: 'D-90' },
  { key: 'D_60', label: 'D-60' },
  { key: 'D_30', label: 'D-30' },
  { key: 'D_7', label: 'D-7' },
  { key: 'D_DAY', label: 'D-Day' },
  { key: 'FINISHED', label: '사용완료' },
  { key: 'DISCARDED', label: '폐기' },
];

function getInitialFilter(tab: string | null): ProductListFilterKey {
  if (tab === 'finished') return 'FINISHED';
  if (tab === 'discarded') return 'DISCARDED';
  return 'ALL';
}

function resolveShelfColumnCount(width: number) {
  if (width >= 1600) return 4;
  if (width >= 1200) return 3;
  if (width >= 768) return 2;
  return 1;
}

function groupCardsByRow(cards: ProductListCardViewModel[], columnCount: number) {
  const rows: ProductListCardViewModel[][] = [];
  for (let index = 0; index < cards.length; index += columnCount) {
    rows.push(cards.slice(index, index + columnCount));
  }
  return rows;
}

function mergeProductIds(...productGroups: Array<Array<{ id: number }>>) {
  return [...new Set(productGroups.flatMap((group) => group.map((product) => product.id)))];
}

function createStatusHistoryMap(
  finishedProducts: StatusChangedProductUnit[],
  discardedProducts: StatusChangedProductUnit[],
) {
  return new Map(
    [...finishedProducts, ...discardedProducts].map((item) => [item.productUnitId, item]),
  );
}

export function ProductListPage() {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const [products, setProducts] = useState<ProductDetail[]>([]);
  const [statusHistory, setStatusHistory] = useState<ProductStatusHistoryMap>(new Map());
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');
  const [activeFilter, setActiveFilter] = useState<ProductListFilterKey>(() => getInitialFilter(searchParams.get('tab')));
  const [shelfColumnCount, setShelfColumnCount] = useState(() => (
    typeof window === 'undefined' ? 4 : resolveShelfColumnCount(window.innerWidth)
  ));
  const query = (searchParams.get('query') ?? '').trim();
  const normalizedQuery = query.toLocaleLowerCase('ko-KR');

  useEffect(() => {
    let cancelled = false;
    setLoadState('loading');
    setErrorMessage('');

    Promise.all([
      getProducts(),
      getProducts({ status: 'FINISHED' }),
      getProducts({ status: 'DISCARDED' }),
      getFinishedProducts(),
      getDiscardedProducts(),
    ])
      .then(async ([activeProducts, finishedProducts, discardedProducts, finishedHistory, discardedHistory]) => {
        const productIds = mergeProductIds(activeProducts, finishedProducts, discardedProducts);
        const productDetails = await Promise.all(productIds.map((productId) => getProduct(productId)));
        if (cancelled) return;
        setProducts(productDetails);
        setStatusHistory(createStatusHistoryMap(finishedHistory, discardedHistory));
        setLoadState('success');
      })
      .catch((error: unknown) => {
        if (cancelled) return;
        setErrorMessage(error instanceof Error ? error.message : '제품 목록을 불러오지 못했습니다.');
        setLoadState('error');
      });

    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    const updateColumnCount = () => setShelfColumnCount(resolveShelfColumnCount(window.innerWidth));
    updateColumnCount();
    window.addEventListener('resize', updateColumnCount);
    return () => window.removeEventListener('resize', updateColumnCount);
  }, []);

  const searchMatchedProducts = useMemo(() => {
    if (!normalizedQuery) return products;
    return products.filter((product) => [
      product.brand,
      product.productName,
      product.categoryName,
      product.shadeName,
    ].some((value) => (value ?? '').toLocaleLowerCase('ko-KR').includes(normalizedQuery)));
  }, [normalizedQuery, products]);

  const cards = useMemo(
    () => buildProductListCards(searchMatchedProducts, activeFilter, statusHistory),
    [activeFilter, searchMatchedProducts, statusHistory],
  );
  const cardRows = groupCardsByRow(cards, shelfColumnCount);
  const resultCountLabel = isDueFilter(activeFilter)
    ? `보유 제품 ${cards.length}개`
    : `제품 ${cards.length}개`;

  function handleSearchReset() {
    const nextParams = new URLSearchParams(searchParams);
    nextParams.delete('query');
    setSearchParams(nextParams, { replace: true });
  }

  function handleReregister(productId: number) {
    navigate(`/products/${productId}#same-product-add`);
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
        description="제품별 보유 현황과 보유 제품별 권장 사용기한을 탭에서 확인할 수 있어요."
        eyebrow="Products"
        title="내 화장품"
      />

      <section className="product-list-toolbar" aria-label="제품 목록 도구">
        <FilterChips
          ariaLabel="제품 필터"
          className="product-list-filters"
          options={filterOptions}
          value={activeFilter}
          onChange={setActiveFilter}
        />
        <span className="product-list-count">
          {loadState === 'success' ? resultCountLabel : '제품 목록을 불러오는 중'}
        </span>
      </section>

      {loadState === 'success' && query && (
        <div className="product-search-summary" aria-live="polite">
          <strong>‘{query}’ 검색 결과 {cards.length}개</strong>
          <button type="button" onClick={handleSearchReset}>검색 초기화</button>
        </div>
      )}

      {loadState === 'loading' && <StatusMessage>제품과 보유 제품 정보를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {loadState === 'success' && cards.length === 0 && (
        <EmptyState
          action={query
            ? <button className="button-link" type="button" onClick={handleSearchReset}>검색 초기화</button>
            : undefined}
          className="ui-empty-state--compact product-search-empty"
          description={query
            ? `‘${query}’와 현재 탭 조건에 맞는 제품을 찾지 못했습니다.`
            : '다른 탭을 선택하거나 제품을 등록해 주세요.'}
          title="표시할 제품이 없습니다."
        />
      )}

      {loadState === 'success' && cards.length > 0 && (
        <section className="product-shelf-list" aria-label="제품 목록">
          {cardRows.map((row) => (
            <div className="product-shelf-row" key={`shelf-row-${row[0].key}`}>
              <div
                className="product-shelf-row__cards"
                style={{ gridTemplateColumns: `repeat(${shelfColumnCount}, minmax(0, 1fr))` }}
              >
                {row.map((card) => (
                  <ProductCard
                    card={card}
                    key={card.key}
                    onReregister={activeFilter === 'FINISHED' || activeFilter === 'DISCARDED' ? handleReregister : undefined}
                  />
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
