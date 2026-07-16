import { Link } from 'react-router-dom';
import { DateStatus, ProductSummary, ProductType } from '../../api/productApi';
import { Badge } from '../ui/Badge';
import { ProductImage } from './ProductImage';
import { ProductMetaGrid } from './ProductMetaGrid';
import { formatProductDisplayName } from '../../utils/productDisplayName';
import { formatDDay, formatDeadlineDate, resolveDeadlineBasis } from '../../utils/deadline';

const productTypeLabels: Record<ProductType, string> = {
  NORMAL: '일반',
  SAMPLE: '샘플',
  EYE_PRODUCT: '아이제품',
};

function getDdayTone(dDay: number | null) {
  if (dDay === null) {
    return 'neutral';
  }
  if (dDay < 0) {
    return 'danger';
  }
  if (dDay <= 30) {
    return 'warning';
  }
  return 'success';
}

function getDateStatusTone(dateStatus: DateStatus | null) {
  if (dateStatus === 'EXPIRED') {
    return 'danger';
  }
  if (dateStatus === 'EXPIRING') {
    return 'warning';
  }
  return 'success';
}

function getDateStatusLabel(dateStatus: DateStatus | null) {
  if (dateStatus === 'EXPIRED') {
    return '만료';
  }
  if (dateStatus === 'EXPIRING') {
    return '임박';
  }
  return '여유';
}

type ProductCardProps = {
  product: ProductSummary;
};

export function ProductCard({ product }: ProductCardProps) {
  const productTitle = formatProductDisplayName(product);
  const deadline = resolveDeadlineBasis({
    usageStatus: product.nearestUsageStatus,
    expirationDate: product.nearestExpirationDate,
    openedExpirationDate: product.nearestOpenedExpirationDate,
  });

  return (
    <Link className="product-card-link" to={`/products/${product.id}`}>
      <article className="product-card">
        <div className="product-card__badges">
          {deadline && <Badge tone={getDdayTone(product.nearestDDay)}>{formatDDay(deadline.targetDate)}</Badge>}
          {deadline && <Badge tone="lavender">{deadline.label}</Badge>}
          <Badge tone={getDateStatusTone(product.nearestDateStatus)}>{getDateStatusLabel(product.nearestDateStatus)}</Badge>
        </div>

        <ProductImage alt={product.productName} imageUrl={product.imageUrl} />

        <div className="product-card__body">
          <div>
            <p className="product-card__meta">
              {productTypeLabels[product.productType]} · {product.categoryName}
            </p>
            <h2 className="product-card__title" title={productTitle}>{productTitle}</h2>
          </div>

          <div className="badge-row">
            {product.productType === 'SAMPLE' && <Badge tone="lavender">샘플</Badge>}
            {product.productType === 'EYE_PRODUCT' && <Badge tone="info">아이제품</Badge>}
            {product.unopenedUnitCount > 0 && <Badge tone="neutral">미개봉 {product.unopenedUnitCount}</Badge>}
            {product.multipleOwned && <Badge tone="blush">복수보유</Badge>}
            {product.repurchase && <Badge tone="warning">재구매</Badge>}
          </div>
        </div>

        <ProductMetaGrid
          deadlineDate={deadline?.targetDate ?? null}
          deadlineLabel={deadline?.label ?? null}
          totalUnitCount={product.totalUnitCount}
          unopenedUnitCount={product.unopenedUnitCount}
        />
        {deadline?.label === '개봉 후 사용기한' && product.nearestExpirationDate && (
          <p className="product-card__secondary-deadline">
            유통기한 {formatDeadlineDate(product.nearestExpirationDate)} · {formatDDay(product.nearestExpirationDate)}
          </p>
        )}
      </article>
    </Link>
  );
}
