import { type FormEvent, useEffect, useMemo, useRef, useState } from 'react';
import { getAdminCategories, getAdminProducts, type AdminCategory, type AdminProduct, type AdminProductOverview, type AdminProductStatus } from '../api/adminApi';
import { ApiRequestError, getApiErrorMessage } from '../api/client';
import { AppIcon } from '../components/ui/AppIcon';
import { CustomSelect } from '../components/ui/CustomSelect';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import { ProductImage } from '../components/product/ProductImage';
import '../styles/admin-products.css';

const statusFilters: Array<{ value: '' | AdminProductStatus; label: string }> = [
  { value: '', label: '전체' },
  { value: 'UNOPENED', label: '미개봉' },
  { value: 'IN_USE', label: '사용 중' },
  { value: 'FINISHED', label: '사용완료' },
  { value: 'DISCARDED', label: '폐기' },
];

const statusLabels: Record<AdminProductStatus, string> = {
  UNOPENED: '미개봉',
  IN_USE: '사용 중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

function flattenCategories(categories: AdminCategory[]) {
  return categories.flatMap((category) => [category, ...category.children]);
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat('ko-KR', { year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(value));
}

function getDisplayName(product: AdminProduct) {
  return product.userNickname?.trim() || product.userEmail || '이름 없음';
}

function getDeadlineLabel(product: AdminProduct) {
  if (product.usageStatus === 'FINISHED') return '사용완료';
  if (product.usageStatus === 'DISCARDED') return '폐기';
  if (product.dDay === null) return '기한 정보 없음';
  if (product.dDay < 0) return `만료 ${Math.abs(product.dDay)}일 초과`;
  return product.dDay === 0 ? 'D-DAY' : `D-${product.dDay}`;
}

export function AdminProductsPage() {
  const [query, setQuery] = useState('');
  const [submittedQuery, setSubmittedQuery] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [status, setStatus] = useState<'' | AdminProductStatus>('');
  const [categories, setCategories] = useState<AdminCategory[]>([]);
  const [data, setData] = useState<AdminProductOverview | null>(null);
  const [selectedProduct, setSelectedProduct] = useState<AdminProduct | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState('');

  const categoryOptions = useMemo(() => [
    { value: '', label: '전체 카테고리' },
    ...flattenCategories(categories).map((category) => ({ value: String(category.id), label: category.name })),
  ], [categories]);

  useEffect(() => {
    let active = true;
    getAdminCategories().then((response) => { if (active) setCategories(response); }).catch(() => { if (active) setCategories([]); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setErrorMessage('');
    getAdminProducts({
      query: submittedQuery,
      categoryId: categoryId ? Number(categoryId) : undefined,
      status: status || undefined,
    })
      .then((response) => { if (active) setData(response); })
      .catch((error) => {
        if (active) setErrorMessage(error instanceof ApiRequestError && error.code === 'ACCESS_DENIED'
          ? '제품 현황을 조회할 권한이 없습니다.'
          : getApiErrorMessage(error, '제품 현황을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.'));
      })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [submittedQuery, categoryId, status]);

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmittedQuery(query.trim());
  }

  function resetFilters() {
    setQuery('');
    setSubmittedQuery('');
    setCategoryId('');
    setStatus('');
  }

  return (
    <section className={`page admin-page admin-products-page admin-products-split${selectedProduct ? ' is-detail-open' : ''}`}>
      <div className="admin-products-list-pane">
      <div className="admin-products-alerts" aria-label="만료 현황 요약">
        <article className="admin-products-alert admin-products-alert--expired"><i aria-hidden="true" /><span>만료된 제품 <strong>{data?.expiredCount.toLocaleString() ?? 0}건</strong></span></article>
        <article className="admin-products-alert admin-products-alert--expiring"><i aria-hidden="true" /><span>30일 내 만료 <strong>{data?.expiringSoonCount.toLocaleString() ?? 0}건</strong></span></article>
      </div>

      <section className="admin-products-toolbar" aria-label="제품 현황 필터">
        <form onSubmit={handleSearch}>
          <label className="admin-products-search"><AppIcon name="search" /><input aria-label="제품명, 브랜드, 회원명 검색" placeholder="제품명, 브랜드, 회원명 검색" type="search" value={query} onChange={(event) => setQuery(event.target.value)} /></label>
        </form>
        <CustomSelect className="admin-products-category-select" options={categoryOptions} value={categoryId} onChange={setCategoryId} />
        <div className="admin-products-status-filter" aria-label="제품 상태 필터">
          {statusFilters.map((filter) => <button className={status === filter.value ? 'is-active' : ''} key={filter.value || 'all'} type="button" onClick={() => setStatus(filter.value)}>{filter.label}</button>)}
        </div>
      </section>

      <div className="admin-products-result-bar"><span>총 <strong>{data?.totalElements.toLocaleString() ?? 0}</strong>건</span><button type="button" onClick={resetFilters}>필터 초기화</button></div>

      {loading && <div className="admin-list-skeleton" aria-label="제품 현황을 불러오는 중"><i /><i /><i /><i /></div>}
      {!loading && errorMessage && <StatusMessage role="alert" tone="error">{errorMessage}</StatusMessage>}
      {!loading && !errorMessage && data && (data.products.length === 0 ? (
        <EmptyState className="ui-empty-state--compact" description="검색 또는 필터 조건에 맞는 제품이 없습니다." title="표시할 제품이 없어요" />
      ) : (
        <section className="admin-products-table" role="table" aria-label="관리자 제품 현황 목록">
          <div className="admin-products-table__head" role="row"><span>제품 / 브랜드</span><span>카테고리</span><span>등록 회원</span><span>상태 / D-DAY</span><span>상세</span></div>
          {data.products.map((product) => <ProductRow key={product.id} product={product} selected={selectedProduct?.id === product.id} onOpen={() => setSelectedProduct(product)} />)}
        </section>
      ))}
      </div>
      {selectedProduct && <ProductDrawer product={selectedProduct} onClose={() => setSelectedProduct(null)} />}
    </section>
  );
}

function ProductRow({ product, selected, onOpen }: { product: AdminProduct; selected: boolean; onOpen: () => void }) {
  const userName = getDisplayName(product);
  return <button className={selected ? 'admin-products-table__row is-selected' : 'admin-products-table__row'} role="row" type="button" onClick={onOpen}>
    <span className="admin-product-identity"><ProductImage alt={product.productName} imageUrl={product.imageUrl} /><span><strong>{product.productName}</strong><small>{product.brand || '브랜드 정보 없음'}</small></span></span>
    <span className="admin-product-category">{product.categoryName}</span>
    <span className="admin-product-owner"><b>{userName.slice(0, 1)}</b><span>{userName}</span></span>
    <ProductStatus product={product} />
    <span className="admin-products-table__chevron"><AppIcon name="chevRight" /></span>
  </button>;
}

function ProductStatus({ product }: { product: AdminProduct }) {
  const statusClass = product.usageStatus ? `admin-product-status--${product.usageStatus.toLowerCase()}` : '';
  const deadlineClass = product.dateStatus === 'EXPIRED' ? 'is-expired' : product.dateStatus === 'EXPIRING' ? 'is-expiring' : '';
  return <span className={`admin-product-status ${statusClass}`}><span><i aria-hidden="true" />{product.usageStatus ? statusLabels[product.usageStatus] : '상태 정보 없음'}</span><small className={deadlineClass}>{getDeadlineLabel(product)}</small></span>;
}

function ProductDrawer({ product, onClose }: { product: AdminProduct; onClose: () => void }) {
  const userName = getDisplayName(product);
  const panelRef = useRef<HTMLElement>(null);

  useEffect(() => {
    panelRef.current?.scrollTo({ top: 0 });
  }, [product.id]);

  return <aside className="admin-product-drawer" aria-label="제품 상세" aria-modal="false" ref={panelRef} role="complementary">
    <header><h2>제품 상세</h2><button aria-label="제품 상세 닫기" type="button" onClick={onClose}><AppIcon name="close" /></button></header>
    <section className="admin-product-drawer__hero">
      <ProductImage alt={product.productName} imageUrl={product.imageUrl} placeholderVariant="detail" />
      <div className="admin-product-drawer__hero-copy"><h3>{product.productName}</h3><p>{product.brand || '브랜드 정보 없음'}</p></div>
    </section>
    <section className="admin-product-drawer__status"><ProductStatus product={product} /></section>
    <dl className="admin-product-drawer__details">
      <div><dt>카테고리</dt><dd>{product.categoryName}</dd></div>
      <div><dt>등록 회원</dt><dd>{userName}<small>{product.userEmail}</small></dd></div>
      <div><dt>보유 수</dt><dd>{product.totalUnitCount.toLocaleString()}개</dd></div>
      <div><dt>등록일</dt><dd>{formatDate(product.registeredDate)}</dd></div>
    </dl>
    <p className="admin-product-drawer__notice">제품 수정·삭제는 회원 계정에서만 가능합니다. 관리자는 현황 조회 전용입니다.</p>
  </aside>;
}
