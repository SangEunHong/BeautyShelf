import { useState } from 'react';
import { ProductUnit, UsageStatus } from '../../api/productApi';
import { usageStatusLabels, usageStatusOptions } from '../../constants/usageStatus';
import { formatDDay, formatDeadlineDate, resolveDeadlineBasis } from '../../utils/deadline';
import { Badge, DdayBadge } from '../ui/Badge';
import { CustomSelect } from '../ui/CustomSelect';

function getUsageTone(usageStatus: UsageStatus) {
  if (usageStatus === 'IN_USE') return 'blush';
  if (usageStatus === 'FINISHED') return 'success';
  if (usageStatus === 'DISCARDED') return 'danger';
  return 'neutral';
}

type ProductUnitCardProps = {
  isHighlighted?: boolean;
  isSelected: boolean;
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
  onChange,
  onCommit,
  onDelete,
  onSelectDisplayUnit,
  onStatusChange,
  unit,
  unitNo,
}: ProductUnitCardProps) {
  const [isEditing, setIsEditing] = useState(false);
  const isUnopened = unit.usageStatus === 'UNOPENED';
  const isActive = isUnopened || unit.usageStatus === 'IN_USE';
  const deadline = resolveDeadlineBasis(unit);

  return (
    <article
      className={[
        'product-unit-card',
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
          {deadline && <DdayBadge dDay={unit.dDay}>{formatDDay(deadline.targetDate)}</DdayBadge>}
          {deadline && <Badge tone="lavender">{deadline.label}</Badge>}
          <Badge tone={getUsageTone(unit.usageStatus)}>{usageStatusLabels[unit.usageStatus]}</Badge>
        </div>
      </div>

      {isActive && (
        <div className="product-unit-card__deadline-summary" aria-label="보유 제품 기한 정보">
          {unit.usageStatus === 'IN_USE' && unit.openedExpirationDate && (
            <p>
              <span>개봉 후 사용기한</span>
              <strong>{formatDeadlineDate(unit.openedExpirationDate)} · {formatDDay(unit.openedExpirationDate)}</strong>
            </p>
          )}
          <p>
            <span>유통기한</span>
            <strong>{formatDeadlineDate(unit.expirationDate)} · {formatDDay(unit.expirationDate)}</strong>
          </p>
        </div>
      )}

      <dl className="product-unit-card__view-details">
        <div><dt>상태</dt><dd>{usageStatusLabels[unit.usageStatus]}</dd></div>
        <div><dt>유통기한</dt><dd>{formatDeadlineDate(unit.expirationDate)}</dd></div>
        <div><dt>개봉일</dt><dd>{unit.openedDate ? formatDeadlineDate(unit.openedDate) : '미개봉'}</dd></div>
        <div><dt>개봉 후 만료일</dt><dd>{unit.openedExpirationDate ? formatDeadlineDate(unit.openedExpirationDate) : '등록되지 않음'}</dd></div>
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
        {!isUnopened && (
          <label>
            메모
            <input
              value={unit.memo ?? ''}
              onBlur={() => onCommit(unit)}
              onChange={(event) => onChange(unit.id, 'memo', event.target.value || null)}
            />
          </label>
        )}
        </div>
      )}

      <div className="product-unit-card__actions">
        <div className="product-unit-card__edit-actions">
          {isEditing ? (
            <>
              <button type="button" onClick={() => { void onCommit(unit); setIsEditing(false); }}>저장</button>
              <button type="button" onClick={() => setIsEditing(false)}>취소</button>
            </>
          ) : (
            <button type="button" onClick={() => setIsEditing(true)}>수정</button>
          )}
          <button className="product-unit-card__select-button" disabled={isSelected} type="button" onClick={() => onSelectDisplayUnit(unit.id)}>
            {isSelected ? '현재 제품' : '상단에 표시'}
          </button>
          <button className="danger" type="button" onClick={() => onDelete(unit.id)}>
            삭제
          </button>
        </div>
      </div>
    </article>
  );
}
