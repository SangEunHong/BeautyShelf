import { Link } from 'react-router-dom';
import type { ProductUsageResult } from '../../api/statisticsApi';
import { Card } from '../ui/Card';

export function ProductUsageResultCard({ item }: { item: ProductUsageResult }) {
  return (
    <Link className="shelf-stats-product-link" to={`/products/${item.productId}`}>
      <Card variant="outlined" className="shelf-stats-product-usage-row">
        <div className="shelf-stats-product-heading">
          <strong>{[item.brand, item.productName, item.shadeName].filter(Boolean).join(' ')}</strong>
          <span>{item.usageRate === null ? '사용 기록 없음' : `사용율 ${item.usageRate.toLocaleString('ko-KR', { maximumFractionDigits: 1 })}%`}</span>
        </div>
        <p>전체 등록 {item.totalRegisteredCount}개 · 현재 보유 {item.currentHeldCount}개 · 사용완료 {item.finishedCount}개 · 폐기 {item.discardedCount}개{item.isRepurchaseProduct ? ' · 재구매 제품' : ''}</p>
        {item.usageRate !== null && (
          <div className="shelf-stats-progress" aria-hidden="true">
            <span style={{ width: `${item.usageRate}%` }} />
          </div>
        )}
      </Card>
    </Link>
  );
}
