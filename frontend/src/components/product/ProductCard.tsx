import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import type { ProductListCardViewModel } from '../../utils/productListView';
import { formatDDay, formatDeadlineDate, formatDdayValue, getDdayTone } from '../../utils/deadline';
import { Badge, DdayBadge } from '../ui/Badge';
import { Card } from '../ui/Card';
import { Button } from '../ui/Button';
import { ProductImage } from './ProductImage';

const productTypeLabels = {
  NORMAL: '일반',
  SAMPLE: '샘플',
  EYE_PRODUCT: '아이제품',
} as const;

type ProductCardProps = {
  card: ProductListCardViewModel;
  onReregister?: (productId: number) => void;
  onStatusDecision?: (
    card: ProductListCardViewModel,
    nextStatus: 'FINISHED' | 'DISCARDED',
  ) => void;
};

const usageStatusLabels = {
  UNOPENED: '미개봉',
  IN_USE: '사용 중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
} as const;

const usageStatusTones = {
  UNOPENED: 'lavender',
  IN_USE: 'success',
  FINISHED: 'neutral',
  DISCARDED: 'danger',
} as const;

function getDdayFromDate(targetDate: string | null | undefined) {
  if (!targetDate) return null;
  const [year, month, day] = targetDate.split('-').map(Number);
  const now = new Date();
  const today = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
  const target = Date.UTC(year, month - 1, day);
  return Math.floor((target - today) / 86_400_000);
}

export function ProductCard({ card, onReregister, onStatusDecision }: ProductCardProps) {
  const { product, unit } = card;
  const productTags = [...new Set([
    product.categoryName,
    productTypeLabels[product.productType],
    product.shadeName?.trim(),
    product.isRepurchaseProduct ? '재구매 제품' : null,
  ].filter((tag): tag is string => Boolean(tag)))];
  const supportingBadges = card.badges.filter((badge) => (
    badge.label !== '재구매 제품' && !badge.label.startsWith('복수 보유 ')
  ));
  const hasOpenedDeadline = unit?.usageStatus === 'IN_USE' && Boolean(unit.openedExpirationDate);
  const canToggleDeadline = hasOpenedDeadline
    && Boolean(unit?.expirationDate);
  const [deadlineView, setDeadlineView] = useState<'afterOpen' | 'expiration'>(() => (
    hasOpenedDeadline && unit?.usageDeadlinePolicy === 'RECOMMENDED_DATE' ? 'afterOpen' : 'expiration'
  ));

  useEffect(() => {
    setDeadlineView(
      hasOpenedDeadline && unit?.usageDeadlinePolicy === 'RECOMMENDED_DATE'
        ? 'afterOpen'
        : 'expiration',
    );
  }, [hasOpenedDeadline, unit?.id, unit?.usageDeadlinePolicy]);
  const isActiveUnit = unit?.usageStatus === 'UNOPENED' || unit?.usageStatus === 'IN_USE';
  const showAfterOpen = hasOpenedDeadline && deadlineView === 'afterOpen';
  const displayedDeadline = showAfterOpen ? unit?.openedExpirationDate : unit?.expirationDate;
  const displayedDeadlineLabel = showAfterOpen ? '개봉 후 사용기한' : '유통기한';
  const displayedDday = isActiveUnit ? getDdayFromDate(displayedDeadline) : card.dDay;
  const displayedDdayTone = getDdayTone(displayedDday);

  function handleDeadlineToggle() {
    if (!canToggleDeadline) return;
    setDeadlineView((current) => current === 'afterOpen' ? 'expiration' : 'afterOpen');
  }

  const deadlineContent = (
    <>
      <span className="catalog-card__deadline-label">
        {canToggleDeadline && <span aria-hidden="true">↔</span>}
        {displayedDeadlineLabel}
      </span>
      <strong className={`catalog-card__deadline-date catalog-card__deadline-date--${displayedDdayTone}`}>
        {formatDeadlineDate(displayedDeadline)}
      </strong>
    </>
  );

  return (
    <Card className="catalog-card">
      <Link aria-label={card.accessibleLabel} className="catalog-card__link" to={card.to}>
      <article className={unit ? 'catalog-card__content catalog-card__content--unit' : 'catalog-card__content'}>
        <div className="catalog-card__visual">
          <div className="catalog-card__dday">
            {displayedDday !== null && (
              <DdayBadge dDay={displayedDday}>
                {displayedDeadline ? formatDDay(displayedDeadline) : formatDdayValue(displayedDday)}
              </DdayBadge>
            )}
          </div>
          <div className="catalog-card__labels">
            {card.imageLabels.slice(0, 1).map((label) => (
              <Badge key={label} tone="lavender">{label}</Badge>
            ))}
          </div>
          <ProductImage alt={product.productName} imageUrl={product.imageUrl} />
        </div>

        <div className="catalog-card__body">
          <div className="catalog-card__identity">
            <div className="catalog-card__brand-row">
              {product.brand?.trim() && <p className="catalog-card__brand">{product.brand.trim()}</p>}
              {unit && (
                <Badge tone={usageStatusTones[unit.usageStatus]}>{usageStatusLabels[unit.usageStatus]}</Badge>
              )}
            </div>
            <h2 className="catalog-card__title" title={card.accessibleLabel}>
              {product.productName}
            </h2>
            <div className="catalog-card__tags">
              {productTags.map((tag) => <span key={tag}>{tag}</span>)}
              {supportingBadges.map((badge) => (
                <span className="catalog-card__tag--history" key={`${badge.tone}-${badge.label}`}>{badge.label}</span>
              ))}
            </div>
          </div>
        </div>

      </article>
      </Link>
      {isActiveUnit ? (
        <div className="catalog-card__deadline-wrap">
          {canToggleDeadline ? (
            <button
              aria-label={`${displayedDeadlineLabel} ${formatDeadlineDate(displayedDeadline)}. 다른 기한 보기`}
              className="catalog-card__deadline catalog-card__deadline--toggle"
              type="button"
              onClick={handleDeadlineToggle}
            >
              {deadlineContent}
            </button>
          ) : (
            <Link aria-label={`${displayedDeadlineLabel} ${formatDeadlineDate(displayedDeadline)}. 제품 상세 보기`} className="catalog-card__deadline" to={card.to}>
              {deadlineContent}
            </Link>
          )}
        </div>
      ) : (
        <Link aria-label={`${card.accessibleLabel} 상세 정보 보기`} className="catalog-card__metric-link" to={card.to}>
          <dl className="catalog-card__metrics">
            {card.metrics.map((metric) => (
              <div key={metric.label}>
                <dt>{metric.label}</dt>
                <dd title={metric.title}>{metric.value}</dd>
              </div>
            ))}
          </dl>
        </Link>
      )}
      {onReregister && (
        <Button
          className="catalog-card__reregister"
          variant="secondary"
          type="button"
          onClick={() => onReregister(product.id)}
        >
          다시 등록
        </Button>
      )}
      {onStatusDecision && unit && (
        <div className="catalog-card__decision-actions" aria-label="만료 보유분 상태 결정">
          <Button variant="secondary" type="button" onClick={() => onStatusDecision(card, 'FINISHED')}>사용 완료</Button>
          <Button variant="danger" type="button" onClick={() => onStatusDecision(card, 'DISCARDED')}>폐기</Button>
        </div>
      )}
    </Card>
  );
}
