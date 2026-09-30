import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getProductUsageResults, type ProductUsageResult } from '../api/statisticsApi';
import { ProductUsageResultCard } from '../components/statistics/ProductUsageResultCard';
import { Button } from '../components/ui/Button';
import { CustomSelect } from '../components/ui/CustomSelect';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/statistics.css';

const PAGE_SIZE = 10;
const RECORD_OPTIONS = [
  { value: 'all', label: '전체' },
  { value: 'recorded', label: '사용 기록 있음' },
  { value: 'unrecorded', label: '사용 기록 없음' },
];
const SORT_OPTIONS = [
  { value: 'default', label: '기본순' },
  { value: 'high', label: '사용률 높은 순' },
  { value: 'low', label: '사용률 낮은 순' },
];

export function ProductUsageResultsPage() {
  const navigate = useNavigate();
  const [items, setItems] = useState<ProductUsageResult[]>([]);
  const [loadState, setLoadState] = useState<'loading' | 'success' | 'error'>('loading');
  const [errorMessage, setErrorMessage] = useState('');
  const [retry, setRetry] = useState(0);
  const [search, setSearch] = useState('');
  const [recordFilter, setRecordFilter] = useState('all');
  const [sort, setSort] = useState('default');
  const [visibleCount, setVisibleCount] = useState(PAGE_SIZE);

  useEffect(() => {
    let active = true;
    setLoadState('loading');
    setErrorMessage('');
    getProductUsageResults().then((data) => {
      if (!active) return;
      setItems(data);
      setLoadState('success');
    }).catch((error: unknown) => {
      if (!active) return;
      setErrorMessage(error instanceof Error ? error.message : '제품별 사용 결과를 불러오지 못했습니다.');
      setLoadState('error');
    });
    return () => { active = false; };
  }, [retry]);

  const filteredItems = useMemo(() => {
    const normalize = (value: string) => value.trim().replace(/\s+/g, ' ').toLocaleLowerCase('ko-KR');
    const query = normalize(search);
    const results = items.filter((item) => normalize(`${item.brand ?? ''} ${item.productName ?? ''}`).includes(query)
      && (recordFilter === 'all' || (recordFilter === 'recorded' ? item.usageRate !== null : item.usageRate === null)));
    if (sort !== 'default') {
      results.sort((a, b) => {
        if (a.usageRate === null) return b.usageRate === null ? 0 : 1;
        if (b.usageRate === null) return -1;
        return sort === 'high' ? b.usageRate - a.usageRate : a.usageRate - b.usageRate;
      });
    }
    return results;
  }, [items, search, recordFilter, sort]);

  return (
    <main className="page shelf-stats-page shelf-usage-results-page">
      <header className="shelf-stats-heading shelf-usage-results-heading">
        <div><h1>제품별 사용 결과</h1><p>제품별 사용 기록과 현재 보유 현황을 한눈에 확인해보세요.</p></div>
        <Button variant="ghost" size="sm" onClick={() => navigate('/statistics')}>통계로 돌아가기</Button>
      </header>
      <section className="shelf-usage-results-toolbar" aria-label="제품별 사용 결과 검색 및 필터">
        <label className="shelf-usage-results-search">
          <input aria-label="제품명 또는 브랜드 검색" type="search" placeholder="제품명 또는 브랜드 검색" value={search} onChange={(event) => { setSearch(event.target.value); setVisibleCount(PAGE_SIZE); }} />
        </label>
        <CustomSelect label="사용 기록" value={recordFilter} options={RECORD_OPTIONS} onChange={(value) => { setRecordFilter(value); setVisibleCount(PAGE_SIZE); }} />
        <CustomSelect label="정렬" value={sort} options={SORT_OPTIONS} onChange={(value) => { setSort(value); setVisibleCount(PAGE_SIZE); }} />
      </section>
      {loadState === 'loading' && <StatusMessage>제품별 사용 결과를 불러오는 중입니다.</StatusMessage>}
      {loadState === 'error' && <><StatusMessage tone="error">{errorMessage}</StatusMessage><div><Button variant="secondary" onClick={() => setRetry((value) => value + 1)}>다시 시도</Button></div></>}
      {loadState === 'success' && (
        <>
          <p className="shelf-usage-results-count" role="status">{search.trim() || recordFilter !== 'all' ? '' : '총 '}{filteredItems.length}개 제품</p>
          {items.length === 0 ? (
            <EmptyState title="아직 등록된 제품이 없습니다." description="제품을 등록하면 사용 기록과 보유 현황을 확인할 수 있어요." action={<Button onClick={() => navigate('/products/new')}>제품 등록하기</Button>} />
          ) : filteredItems.length === 0 ? (
            <EmptyState title="조건에 맞는 제품이 없습니다." description="검색어나 사용 기록 필터를 변경해보세요." />
          ) : (
            <>
              <div className="shelf-stats-product-usage-list">
                {filteredItems.slice(0, visibleCount).map((item) => <ProductUsageResultCard item={item} key={item.productId} />)}
              </div>
              {visibleCount < filteredItems.length && <div className="shelf-stats-list-action"><Button variant="secondary" onClick={() => setVisibleCount((count) => count + PAGE_SIZE)}>더보기 ({Math.min(visibleCount, filteredItems.length)} / {filteredItems.length})</Button></div>}
            </>
          )}
        </>
      )}
    </main>
  );
}
