import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  discardProductUnit,
  finishProductUnit,
  getProduct,
  getProducts,
  ProductDetail,
  UsageStatus,
} from '../api/productApi';
import {
  getDiscardedProducts,
  getFinishedProducts,
  StatusChangedProductUnit,
} from '../api/statisticsApi';
import { ProductCard } from '../components/product/ProductCard';
import { Button } from '../components/ui/Button';
import { EmptyState } from '../components/ui/EmptyState';
import { FilterChips, FilterChipOption } from '../components/ui/FilterChips';
import { StatusMessage } from '../components/ui/StatusMessage';
import { useToast } from '../feedback/useToast';
import {
  buildProductListCards,
  getCurrentOwnedUnits,
  ProductListCardViewModel,
  ProductListFilterKey,
  ProductStatusHistoryMap,
} from '../utils/productListView';

import '../styles/product-list.css';

type LoadState = 'idle' | 'loading' | 'success' | 'error';
type ProductStatusTab = 'ALL' | 'NEEDS_ACTION' | 'UNOPENED' | 'IN_USE' | 'FINISHED' | 'DISCARDED' | 'SAMPLE';
type DeadlineFilter = 'ALL' | '7' | '30' | '60' | '90';
type SortOption = 'DEADLINE' | 'NEWEST' | 'OLDEST';
type PendingDecision = {
  productName: string;
  unitId: number;
  nextStatus: Extract<UsageStatus, 'FINISHED' | 'DISCARDED'>;
};

const filterOptions: Array<FilterChipOption<ProductStatusTab>> = [
  { key: 'ALL', label: '전체' },
  { key: 'NEEDS_ACTION', label: '결정 필요' },
  { key: 'UNOPENED', label: '미개봉' },
  { key: 'IN_USE', label: '사용 중' },
  { key: 'FINISHED', label: '사용완료' },
  { key: 'DISCARDED', label: '폐기' },
  { key: 'SAMPLE', label: '샘플' },
];

function getStatusTab(tab: string | null): ProductStatusTab {
  if (tab === 'needs-action') return 'NEEDS_ACTION';
  if (tab === 'unopened') return 'UNOPENED';
  if (tab === 'in-use') return 'IN_USE';
  if (tab === 'finished') return 'FINISHED';
  if (tab === 'discarded') return 'DISCARDED';
  if (tab === 'sample') return 'SAMPLE';
  return 'ALL';
}

function getDeadlineFilter(value: string | null): DeadlineFilter {
  return value === '7' || value === '30' || value === '60' || value === '90' ? value : 'ALL';
}

function getSortOption(value: string | null): SortOption {
  return value === 'newest' ? 'NEWEST' : value === 'oldest' ? 'OLDEST' : 'DEADLINE';
}

function getStatusTabParam(tab: ProductStatusTab) {
  const params: Partial<Record<ProductStatusTab, string>> = {
    NEEDS_ACTION: 'needs-action',
    UNOPENED: 'unopened',
    IN_USE: 'in-use',
    FINISHED: 'finished',
    DISCARDED: 'discarded',
    SAMPLE: 'sample',
  };
  return params[tab];
}

function getCardDeadline(card: ProductListCardViewModel) {
  return card.unit?.recommendedUseByDate ?? card.product.nearestRecommendedUseByDate;
}

function createNeedsActionCards(
  products: ProductDetail[],
  statusHistory: ProductStatusHistoryMap,
) {
  return products.flatMap((product) => {
    const baseCard = buildProductListCards([product], 'ALL', statusHistory)[0];
    if (!baseCard) return [];
    const currentOwnedCount = getCurrentOwnedUnits(product).length;

    return product.units
      .filter((unit) => (
        unit.dateStatus === 'EXPIRED'
        && (unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE')
      ))
      .map((unit): ProductListCardViewModel => ({
        ...baseCard,
        accessibleLabel: `${product.brand?.trim() ?? ''} ${product.productName} 상태 결정 필요`.trim(),
        dDay: unit.dDay,
        imageLabels: [`현재 보유 ${currentOwnedCount}`],
        key: `product-${product.id}-needs-action-${unit.id}`,
        to: `/products/${product.id}?unitId=${unit.id}`,
        unit,
        unitNo: product.units.findIndex((candidate) => candidate.id === unit.id) + 1,
      }));
  });
}

function sortCards(cards: ProductListCardViewModel[], sort: SortOption) {
  return [...cards].sort((left, right) => {
    if (sort === 'NEWEST' || sort === 'OLDEST') {
      const comparison = left.product.createdAt.localeCompare(right.product.createdAt);
      return (sort === 'NEWEST' ? -comparison : comparison) || left.key.localeCompare(right.key);
    }

    const leftDeadline = getCardDeadline(left);
    const rightDeadline = getCardDeadline(right);
    if (leftDeadline && rightDeadline) return leftDeadline.localeCompare(rightDeadline) || left.key.localeCompare(right.key);
    if (leftDeadline) return -1;
    if (rightDeadline) return 1;
    return left.key.localeCompare(right.key);
  });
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
  const { showToast } = useToast();
  const [searchParams, setSearchParams] = useSearchParams();
  const [products, setProducts] = useState<ProductDetail[]>([]);
  const [statusHistory, setStatusHistory] = useState<ProductStatusHistoryMap>(new Map());
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');
  const [refreshVersion, setRefreshVersion] = useState(0);
  const [pendingDecision, setPendingDecision] = useState<PendingDecision | null>(null);
  const [isDeciding, setIsDeciding] = useState(false);
  const [decisionError, setDecisionError] = useState('');

  const query = (searchParams.get('query') ?? '').trim();
  const normalizedQuery = query.toLocaleLowerCase('ko-KR');
  const activeFilter = getStatusTab(searchParams.get('tab'));
  const deadlineFilter = getDeadlineFilter(searchParams.get('deadline'));
  const sortOption = getSortOption(searchParams.get('sort'));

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
  }, [refreshVersion]);


  const searchMatchedProducts = useMemo(() => {
    if (!normalizedQuery) return products;
    return products.filter((product) => [
      product.brand,
      product.productName,
      product.categoryName,
      product.shadeName,
    ].some((value) => (value ?? '').toLocaleLowerCase('ko-KR').includes(normalizedQuery)));
  }, [normalizedQuery, products]);

  const needsActionCount = useMemo(() => products.reduce((count, product) => (
    count + product.units.filter((unit) => (
      unit.dateStatus === 'EXPIRED'
      && (unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE')
    )).length
  ), 0), [products]);
  const statusFilterOptions = useMemo(() => filterOptions.map((option) => (
    option.key === 'NEEDS_ACTION'
      ? { ...option, label: `결정 필요 ${needsActionCount}` }
      : option
  )), [needsActionCount]);
  const cards = useMemo(() => {
    const statusCards = activeFilter === 'NEEDS_ACTION'
      ? createNeedsActionCards(searchMatchedProducts, statusHistory)
      : buildProductListCards(
        searchMatchedProducts,
        activeFilter as ProductListFilterKey,
        statusHistory,
      );
    const deadlineDays = deadlineFilter === 'ALL' ? null : Number(deadlineFilter);
    const deadlineCards = deadlineDays === null
      ? statusCards
      : statusCards.filter((card) => card.unit && card.unit.dDay >= 0 && card.unit.dDay <= deadlineDays);
    return sortCards(deadlineCards, sortOption);
  }, [activeFilter, deadlineFilter, searchMatchedProducts, sortOption, statusHistory]);
  const hasAnyProducts = products.length > 0;
  const isProductListCompletelyEmpty = loadState === 'success' && !hasAnyProducts;
  const isSearchEmpty = loadState === 'success' && !isProductListCompletelyEmpty && Boolean(query) && searchMatchedProducts.length === 0;
  const isFilteredEmpty = loadState === 'success' && !isProductListCompletelyEmpty && !isSearchEmpty && cards.length === 0;
  const resultCountLabel = activeFilter === 'NEEDS_ACTION'
    ? `결정 필요 보유분 ${cards.length}개`
    : `제품 ${cards.length}개`;

  function updateSearchParam(key: string, value?: string) {
    const nextParams = new URLSearchParams(searchParams);
    if (value) nextParams.set(key, value);
    else nextParams.delete(key);
    setSearchParams(nextParams);
  }

  function handleStatusFilterChange(nextFilter: ProductStatusTab) {
    updateSearchParam('tab', getStatusTabParam(nextFilter));
  }

  function handleSearchReset() {
    const nextParams = new URLSearchParams(searchParams);
    nextParams.delete('query');
    setSearchParams(nextParams, { replace: true });
  }

  function handleReregister(productId: number) {
    navigate(`/products/${productId}#same-product-add`);
  }

  function openDecisionModal(
    card: ProductListCardViewModel,
    nextStatus: Extract<UsageStatus, 'FINISHED' | 'DISCARDED'>,
  ) {
    if (!card.unit) return;
    setDecisionError('');
    setPendingDecision({
      productName: [card.product.brand?.trim(), card.product.productName].filter(Boolean).join(' '),
      unitId: card.unit.id,
      nextStatus,
    });
  }

  function closeDecisionModal() {
    if (isDeciding) return;
    setPendingDecision(null);
    setDecisionError('');
  }

  async function handleStatusDecision() {
    if (!pendingDecision) return;
    setIsDeciding(true);
    setDecisionError('');
    try {
      if (pendingDecision.nextStatus === 'FINISHED') {
        await finishProductUnit(pendingDecision.unitId);
      } else {
        await discardProductUnit(pendingDecision.unitId);
      }
      setPendingDecision(null);
      setRefreshVersion((current) => current + 1);
      showToast(pendingDecision.nextStatus === 'FINISHED' ? '사용완료 처리되었습니다.' : '폐기 처리되었습니다.');
    } catch (error: unknown) {
      setDecisionError(error instanceof Error ? error.message : '보유 제품 상태를 변경하지 못했습니다.');
    } finally {
      setIsDeciding(false);
    }
  }

  return (
    <main className="page product-list-page">
      {!isProductListCompletelyEmpty && (
      <section className="product-list-page__toolbar" aria-label="제품 목록 도구">
        <label className="product-list-page__search">
          <span aria-hidden="true" className="product-list-page__search-icon">⌕</span>
          <input
            aria-label="제품 검색"
            type="search"
            value={searchParams.get('query') ?? ''}
            placeholder="브랜드, 제품명 검색"
            onChange={(event) => {
              const nextParams = new URLSearchParams(searchParams);
              if (event.target.value) nextParams.set('query', event.target.value);
              else nextParams.delete('query');
              setSearchParams(nextParams, { replace: true });
            }}
          />
        </label>
        <FilterChips
          ariaLabel="제품 상태 필터"
          className="product-list-page__filters"
          options={statusFilterOptions}
          value={activeFilter}
          onChange={handleStatusFilterChange}
        />
        <div className="product-list-page__selects">
          <label>
            <span>기한</span>
            <select
              aria-label="기한 필터"
              value={deadlineFilter}
              onChange={(event) => updateSearchParam('deadline', event.target.value === 'ALL' ? undefined : event.target.value)}
            >
              <option value="ALL">전체</option>
              <option value="7">7일 이내</option>
              <option value="30">30일 이내</option>
              <option value="60">60일 이내</option>
              <option value="90">90일 이내</option>
            </select>
          </label>
          <label>
            <span>정렬</span>
            <select
              aria-label="제품 정렬"
              value={sortOption}
              onChange={(event) => {
                const value = event.target.value as SortOption;
                updateSearchParam('sort', value === 'DEADLINE' ? undefined : value.toLowerCase());
              }}
            >
              <option value="DEADLINE">사용기한 임박순</option>
              <option value="NEWEST">최신 등록순</option>
              <option value="OLDEST">오래된 등록순</option>
            </select>
          </label>
        </div>
        <span className="product-list-page__count">
          {loadState === 'success' ? resultCountLabel : '제품 목록을 불러오는 중'}
        </span>
      </section>)}

      {!isProductListCompletelyEmpty && loadState === 'success' && query && (
        <div className="product-list-page__search-summary" aria-live="polite">
          <strong>‘{query}’ 검색 결과 {cards.length}개</strong>
          <button className="ui-button ui-button--ghost ui-button--sm" type="button" onClick={handleSearchReset}>검색 초기화</button>
        </div>
      )}

      {loadState === 'loading' && <StatusMessage>제품과 보유 제품 정보를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      {isProductListCompletelyEmpty ? (
        <EmptyState
          action={<Link className="ui-button ui-button--primary ui-button--md" to="/products/new">첫 제품 등록하기</Link>}
          className="ui-empty-state--overview"
          description="화장품을 등록하고 유통기한과 개봉 상태를 한곳에서 관리해보세요."
          helperText="같은 제품도 유통기한이 다르면 각각 등록할 수 있어요."
          icon={<span className="ui-empty-state__product-icon" />}
          title="아직 등록된 화장품이 없어요"
        />
      ) : isSearchEmpty ? (
        <EmptyState
          action={<button className="ui-button ui-button--primary ui-button--md" type="button" onClick={handleSearchReset}>검색 초기화</button>}
          className="ui-empty-state--compact"
          description="검색어를 지우거나 다른 검색어로 다시 찾아보세요."
          title="검색 결과가 없어요"
        />
      ) : isFilteredEmpty ? (
        <EmptyState
          action={<button className="ui-button ui-button--primary ui-button--md" type="button" onClick={() => handleStatusFilterChange('ALL')}>전체 보기</button>}
          className="ui-empty-state--compact"
          description="다른 상태 필터를 선택해보세요."
          title="이 조건에 해당하는 제품이 없어요"
        />
      ) : null}

      {loadState === 'success' && cards.length > 0 && (
        <section className="product-list-page__grid" aria-label="제품 목록">
          {cards.map((card) => (
            <ProductCard
              card={card}
              key={card.key}
              onReregister={activeFilter === 'FINISHED' || activeFilter === 'DISCARDED' ? handleReregister : undefined}
              onStatusDecision={activeFilter === 'NEEDS_ACTION' ? openDecisionModal : undefined}
            />
          ))}
          <Link className="product-list-page__add" to="/products/new">
            <span aria-hidden="true">+</span>
            제품 추가하기
          </Link>
        </section>
      )}

      {pendingDecision && (
        <div className="product-list-decision-modal__backdrop" role="presentation" onMouseDown={closeDecisionModal}>
          <section
            aria-labelledby="product-list-decision-modal-title"
            aria-modal="true"
            className="product-list-decision-modal"
            role="dialog"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <p className="ui-eyebrow">STATUS UPDATE</p>
            <h2 id="product-list-decision-modal-title">
              {pendingDecision.nextStatus === 'FINISHED' ? '사용 완료 처리' : '폐기 처리'}
            </h2>
            <p><strong>{pendingDecision.productName}</strong> 보유분을 {pendingDecision.nextStatus === 'FINISHED' ? '사용 완료 처리할까요?' : '폐기 처리할까요?'}</p>
            {pendingDecision.nextStatus === 'DISCARDED' && <p className="product-list-decision-modal__hint">폐기 처리 후 폐기 이력에서 확인할 수 있습니다.</p>}
            {decisionError && <StatusMessage role="alert" tone="error">{decisionError}</StatusMessage>}
            <div className="product-list-decision-modal__actions">
              <Button disabled={isDeciding} variant="secondary" onClick={closeDecisionModal}>취소</Button>
              <Button
                disabled={isDeciding}
                variant={pendingDecision.nextStatus === 'DISCARDED' ? 'danger' : 'primary'}
                onClick={() => void handleStatusDecision()}
              >
                {isDeciding ? '처리 중...' : pendingDecision.nextStatus === 'FINISHED' ? '사용 완료' : '폐기'}
              </Button>
            </div>
          </section>
        </div>
      )}
    </main>
  );
}
