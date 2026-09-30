import { useEffect, useState } from 'react';
import { ProductUnit, UsageStatus } from '../../api/productApi';
import { usageStatusLabels, usageStatusOptions } from '../../constants/usageStatus';
import { formatDDay, formatDeadlineDate, getDdayTone } from '../../utils/deadline';
import { Badge, DdayBadge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { CustomSelect } from '../ui/CustomSelect';

function getUsageTone(usageStatus: UsageStatus) {
  if (usageStatus === 'IN_USE') return 'blush';
  if (usageStatus === 'FINISHED') return 'success';
  if (usageStatus === 'DISCARDED') return 'danger';
  return 'neutral';
}

function getDdayFromDate(date: string | null | undefined) {
  if (!date) return null;
  const target = new Date(`${date}T00:00:00`);
  if (Number.isNaN(target.getTime())) return null;
  const today = new Date();
  const startOfToday = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  return Math.round((target.getTime() - startOfToday.getTime()) / 86_400_000);
}

type ProductUnitCardProps = {
  isHighlighted?: boolean;
  isSelected: boolean;
  isSelectingDisplayUnit?: boolean;
  unit: ProductUnit;
  unitNo: number;
  onChange: <K extends keyof ProductUnit>(unitId: number, key: K, value: ProductUnit[K]) => void;
  onCommit: (unit: ProductUnit) => void | Promise<void>;
  onDelete: (unitId: number) => void;
  onSelectDisplayUnit: (unitId: number) => void;
  onStatusChange: (unit: ProductUnit, nextStatus: UsageStatus) => void;
};

export function ProductUnitCard({
  isHighlighted = false,
  isSelected,
  isSelectingDisplayUnit = false,
  onChange,
  onCommit,
  onDelete,
  onSelectDisplayUnit,
  onStatusChange,
  unit,
  unitNo,
}: ProductUnitCardProps) {
  const [isEditing, setIsEditing] = useState(false);
  const hasOpenedDeadline = Boolean(unit.openedExpirationDate);
  const canToggleDeadline = hasOpenedDeadline
    && Boolean(unit.expirationDate);
  const [deadlineView, setDeadlineView] = useState<'afterOpen' | 'expiration'>(() => (
    hasOpenedDeadline && unit.usageDeadlinePolicy === 'RECOMMENDED_DATE' ? 'afterOpen' : 'expiration'
  ));

  useEffect(() => {
    setDeadlineView(
      hasOpenedDeadline && unit.usageDeadlinePolicy === 'RECOMMENDED_DATE' ? 'afterOpen' : 'expiration',
    );
  }, [hasOpenedDeadline, unit.id, unit.usageDeadlinePolicy]);

  const showAfterOpen = hasOpenedDeadline && (canToggleDeadline
    ? deadlineView === 'afterOpen'
    : unit.usageDeadlinePolicy === 'RECOMMENDED_DATE');
  const displayedDeadline = showAfterOpen ? unit.openedExpirationDate : unit.expirationDate;
  const displayedDeadlineLabel = showAfterOpen ? '개봉 후 사용기한' : '유통기한';
  const displayedDday = getDdayFromDate(displayedDeadline);
  const displayedDdayTone = getDdayTone(displayedDday);
  const isCurrentlyHeld = unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE';
  const isExpiredByExpiration = (getDdayFromDate(unit.expirationDate) ?? 0) < 0;
  const canBeFeatured = isCurrentlyHeld && !isExpiredByExpiration;

  function handleDiscardExpiredUnit() {
    if (window.confirm('유통기한이 지난 보유 제품을 폐기 처리할까요?')) {
      onStatusChange(unit, 'DISCARDED');
    }
  }

  function handleDeadlineToggle() {
    if (!canToggleDeadline) return;
    setDeadlineView((current) => current === 'afterOpen' ? 'expiration' : 'afterOpen');
  }

  return (
    <article
      className={[
        'product-unit-card detail-unit',
        isSelected ? 'is-selected' : '',
        isHighlighted ? 'is-linked-highlight' : '',
      ].filter(Boolean).join(' ')}
      id={`unit-${unit.id}`}
      tabIndex={-1}
    >
      <div className="product-unit-card__header">
        <div>
          <p className="product-unit-card__eyebrow">보유 제품</p>
          <h3>보유 제품 #{unitNo}</h3>
        </div>
        <div className="badge-row">
          {isSelected && <Badge tone="lavender">현재 제품</Badge>}
          {unit.isExplicitRepurchase && (
            <Badge
              aria-label="별도로 다시 구매했다고 체크하여 추가한 제품"
              title="별도로 다시 구매했다고 체크하여 추가한 제품이에요."
              tone="warning"
            >
              별도 재구매
            </Badge>
          )}
          {displayedDeadline && <DdayBadge dDay={displayedDday}>{formatDDay(displayedDeadline)}</DdayBadge>}
          <Badge tone={getUsageTone(unit.usageStatus)}>{usageStatusLabels[unit.usageStatus]}</Badge>
        </div>
      </div>

      <div className="product-unit-card__deadline-wrap">
        {canToggleDeadline ? (
          <button
            aria-label={`${displayedDeadlineLabel} ${formatDeadlineDate(displayedDeadline)}. 다른 기한 보기`}
            className="product-unit-card__deadline product-unit-card__deadline--toggle"
            type="button"
            onClick={handleDeadlineToggle}
          >
            <span className="product-unit-card__deadline-label"><span aria-hidden="true">↔</span>{displayedDeadlineLabel}</span>
            <strong className={`product-unit-card__deadline-date product-unit-card__deadline-date--${displayedDdayTone}`}>
              {formatDeadlineDate(displayedDeadline)}
            </strong>
          </button>
        ) : (
          <div className="product-unit-card__deadline">
            <span className="product-unit-card__deadline-label">{displayedDeadlineLabel}</span>
            <strong className={`product-unit-card__deadline-date product-unit-card__deadline-date--${displayedDdayTone}`}>
              {formatDeadlineDate(displayedDeadline)}
            </strong>
          </div>
        )}
      </div>

      <dl className="product-unit-card__view-details">
        <div><dt>상태</dt><dd>{usageStatusLabels[unit.usageStatus]}</dd></div>
        <div><dt>개봉일</dt><dd>{unit.openedDate ? formatDeadlineDate(unit.openedDate) : '미개봉'}</dd></div>
        <div><dt>등록일</dt><dd>{formatDeadlineDate(unit.registeredDate)}</dd></div>
      </dl>

      {isEditing && (
        <div className="product-unit-card__form" aria-label="보유 제품 수정 정보">
        <CustomSelect
          label="상태"
          options={usageStatusOptions}
          value={unit.usageStatus}
          onChange={(nextValue) => onStatusChange(unit, nextValue as UsageStatus)}
        />
        <label>
          유통기한
          <input
            type="date"
            value={unit.expirationDate}
            onBlur={() => onCommit(unit)}
            onChange={(event) => onChange(unit.id, 'expirationDate', event.target.value)}
          />
        </label>
        <label>
          등록일
          <input readOnly value={unit.registeredDate} />
        </label>
        </div>
      )}

      <div className="product-unit-card__actions">
        <div className="product-unit-card__edit-actions">
          {isEditing ? (
            <>
              <Button type="button" onClick={() => { void onCommit(unit); setIsEditing(false); }}>저장</Button>
              <Button variant="secondary" type="button" onClick={() => setIsEditing(false)}>취소</Button>
            </>
          ) : (
            <Button variant="secondary" type="button" onClick={() => setIsEditing(true)}>수정</Button>
          )}
          {canBeFeatured && (
            <Button variant="secondary" className="product-unit-card__select-button" disabled={isSelected || isSelectingDisplayUnit} type="button" onClick={() => onSelectDisplayUnit(unit.id)}>
              {isSelected ? '현재 제품' : '상단에 표시'}
            </Button>
          )}
          {isCurrentlyHeld && isExpiredByExpiration && (
            <Button variant="danger" type="button" onClick={handleDiscardExpiredUnit}>폐기</Button>
          )}
          <Button variant="danger" type="button" onClick={() => onDelete(unit.id)}>
            삭제
          </Button>
        </div>
      </div>
    </article>
  );
}
