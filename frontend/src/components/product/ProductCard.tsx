import { Link } from 'react-router-dom';
import type { ProductListCardViewModel } from '../../utils/productListView';
import { formatDdayValue } from '../../utils/deadline';
import { Badge, DdayBadge } from '../ui/Badge';
import { ProductImage } from './ProductImage';

const productTypeLabels = {
  NORMAL: '일반',
  SAMPLE: '샘플',
  EYE_PRODUCT: '아이제품',
} as const;

type ProductCardProps = {
  card: ProductListCardViewModel;
  onReregister?: (productId: number) => void;
};

export function ProductCard({ card, onReregister }: ProductCardProps) {
  const { product, unit } = card;
  const brandAndName = [product.brand?.trim(), product.productName.trim()]
    .filter(Boolean)
    .join(' ');

  return (
    <div className="product-card-shell">
      <Link aria-label={card.accessibleLabel} className="product-card-link" to={card.to}>
      <article className={unit ? 'product-card product-card--unit' : 'product-card'}>
        <div className="product-card__visual">
          <div className="product-card__badges">
            {card.dDay !== null && (
              <DdayBadge dDay={card.dDay}>{formatDdayValue(card.dDay)}</DdayBadge>
            )}
            {card.imageLabels.map((label) => (
              <Badge key={label} tone="lavender">{label}</Badge>
            ))}
          </div>
          <ProductImage alt={product.productName} imageUrl={product.imageUrl} />
        </div>

        <div className="product-card__body">
          <div>
            <p className="product-card__meta">
              {productTypeLabels[product.productType]} · {product.categoryName}
            </p>
            <h2 className="product-card__title" title={card.accessibleLabel}>
              {brandAndName}
            </h2>
            {(product.shadeName?.trim() || card.unitNo !== null) && (
              <p className="product-card__supporting">
                {product.shadeName?.trim() && <span>{product.shadeName.trim()}</span>}
                {card.unitNo !== null && <span>보유 제품 #{card.unitNo}</span>}
              </p>
            )}
          </div>

          {card.badges.length > 0 && (
            <div className="badge-row">
              {card.badges.map((badge) => (
                <Badge key={`${badge.tone}-${badge.label}`} tone={badge.tone}>{badge.label}</Badge>
              ))}
            </div>
          )}
        </div>

        <dl className="product-card-metrics">
          {card.metrics.map((metric) => (
            <div key={metric.label}>
              <dt>{metric.label}</dt>
              <dd className={metric.title ? 'is-clamped' : undefined} title={metric.title}>{metric.value}</dd>
            </div>
          ))}
        </dl>
      </article>
      </Link>
      {onReregister && (
        <button
          className="product-card__reregister"
          type="button"
          onClick={() => onReregister(product.id)}
        >
          다시 등록
        </button>
      )}
    </div>
  );
}
