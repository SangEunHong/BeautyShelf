import { ProductUnit, UsageStatus } from '../../api/productApi';
import { usageStatusLabels, usageStatusOptions } from '../../constants/usageStatus';
import { formatDDay, formatDeadlineDate, resolveDeadlineBasis } from '../../utils/deadline';
import { Badge } from '../ui/Badge';
import { CustomSelect } from '../ui/CustomSelect';

function getDdayTone(targetDate: string) {
  const label = formatDDay(targetDate);
  if (label.startsWith('D+')) return 'danger';
  const days = Number(label.replace('D-', ''));
  return Number.isFinite(days) && days <= 30 ? 'warning' : 'success';
}

function getUsageTone(usageStatus: UsageStatus) {
  if (usageStatus === 'IN_USE') return 'blush';
  if (usageStatus === 'FINISHED') return 'success';
  if (usageStatus === 'DISCARDED') return 'danger';
  return 'neutral';
}

type ProductUnitCardProps = {
  isSelected: boolean;
  unit: ProductUnit;
  unitNo: number;
  onChange: <K extends keyof ProductUnit>(unitId: number, key: K, value: ProductUnit[K]) => void;
  onCommit: (unit: ProductUnit) => void;
  onDelete: (unitId: number) => void;
  onSelectDisplayUnit: (unitId: number) => void;
  onStatusChange: (unit: ProductUnit, nextStatus: UsageStatus) => void;
};

export function ProductUnitCard({
  isSelected,
  onChange,
  onCommit,
  onDelete,
  onSelectDisplayUnit,
  onStatusChange,
  unit,
  unitNo,
}: ProductUnitCardProps) {
  const isUnopened = unit.usageStatus === 'UNOPENED';
  const isActive = isUnopened || unit.usageStatus === 'IN_USE';
  const deadline = resolveDeadlineBasis(unit);

  return (
    <article className={isSelected ? 'product-unit-card is-selected' : 'product-unit-card'}>
      <div className="product-unit-card__header">
        <div>
          <p className="product-unit-card__eyebrow">보유 제품</p>
          <h3>보유 제품 #{unitNo}</h3>
        </div>
        <div className="badge-row">
          {isSelected && <Badge tone="lavender">현재 제품</Badge>}
          {deadline && <Badge tone={getDdayTone(deadline.targetDate)}>{formatDDay(deadline.targetDate)}</Badge>}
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

      <div className="product-unit-card__actions">
        <button className="product-unit-card__select-button" disabled={isSelected} type="button" onClick={() => onSelectDisplayUnit(unit.id)}>
          {isSelected ? '현재 제품' : '상단에 표시'}
        </button>
        <button className="danger" type="button" onClick={() => onDelete(unit.id)}>
          삭제
        </button>
      </div>
    </article>
  );
}
