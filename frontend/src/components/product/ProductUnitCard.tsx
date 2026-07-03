import { ProductUnit, UsageStatus } from '../../api/productApi';
import { Badge } from '../ui/Badge';

const usageStatusLabels: Record<UsageStatus, string> = {
  UNOPENED: '미개봉',
  IN_USE: '사용중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

const dateStatusLabels = {
  SAFE: '여유',
  EXPIRING: '임박',
  EXPIRED: '만료',
};

function formatDday(dDay: number) {
  if (dDay === 0) {
    return 'D-day';
  }
  return dDay > 0 ? `D-${dDay}` : `D+${Math.abs(dDay)}`;
}

function getDdayTone(dDay: number) {
  if (dDay < 0) {
    return 'danger';
  }
  if (dDay <= 30) {
    return 'warning';
  }
  return 'success';
}

function getUsageTone(usageStatus: UsageStatus) {
  if (usageStatus === 'IN_USE') {
    return 'blush';
  }
  if (usageStatus === 'FINISHED') {
    return 'success';
  }
  if (usageStatus === 'DISCARDED') {
    return 'danger';
  }
  return 'neutral';
}

type ProductUnitCardProps = {
  unit: ProductUnit;
  unitNo: number;
  onChange: <K extends keyof ProductUnit>(unitId: number, key: K, value: ProductUnit[K]) => void;
  onDelete: (unitId: number) => void;
  onSave: (unit: ProductUnit) => void;
  onStatusAction: (action: 'open' | 'finish' | 'discard', unitId: number) => void;
};

export function ProductUnitCard({ onChange, onDelete, onSave, onStatusAction, unit, unitNo }: ProductUnitCardProps) {
  const canOpen = unit.usageStatus === 'UNOPENED';
  const canClose = unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE';

  return (
    <article className="product-unit-card">
      <div className="product-unit-card__header">
        <div>
          <p className="product-unit-card__eyebrow">ProductUnit</p>
          <h3>{unitNo}번 제품</h3>
        </div>
        <div className="badge-row">
          <Badge tone={getDdayTone(unit.dDay)}>{formatDday(unit.dDay)}</Badge>
          <Badge tone={getUsageTone(unit.usageStatus)}>{usageStatusLabels[unit.usageStatus]}</Badge>
          <Badge tone={unit.dateStatus === 'EXPIRED' ? 'danger' : unit.dateStatus === 'EXPIRING' ? 'warning' : 'success'}>
            {dateStatusLabels[unit.dateStatus]}
          </Badge>
        </div>
      </div>

      <div className="product-unit-card__dates">
        <div>
          <span>유통기한</span>
          <strong>{unit.expirationDate}</strong>
        </div>
        <div>
          <span>개봉일</span>
          <strong>{unit.openedDate ?? '-'}</strong>
        </div>
        <div>
          <span>개봉 후 만료일</span>
          <strong>{unit.openedExpirationDate ?? '-'}</strong>
        </div>
        <div>
          <span>권장 사용일</span>
          <strong>{unit.recommendedUseByDate}</strong>
        </div>
      </div>

      <div className="product-unit-card__form">
        <label>
          유통기한
          <input
            type="date"
            value={unit.expirationDate}
            onChange={(event) => onChange(unit.id, 'expirationDate', event.target.value)}
          />
        </label>
        <label>
          등록일
          <input readOnly value={unit.registeredDate} />
        </label>
        <label>
          보관 위치
          <input
            value={unit.storageLocation ?? ''}
            onChange={(event) => onChange(unit.id, 'storageLocation', event.target.value || null)}
          />
        </label>
        <label>
          메모
          <input value={unit.memo ?? ''} onChange={(event) => onChange(unit.id, 'memo', event.target.value || null)} />
        </label>
      </div>

      <div className="product-unit-card__actions">
        {canOpen && (
          <button type="button" onClick={() => onStatusAction('open', unit.id)}>
            개봉 처리
          </button>
        )}
        {canClose && (
          <>
            <button type="button" onClick={() => onStatusAction('finish', unit.id)}>
              사용완료
            </button>
            <button className="danger" type="button" onClick={() => onStatusAction('discard', unit.id)}>
              폐기
            </button>
          </>
        )}
        <button type="button" onClick={() => onSave(unit)}>
          수정 저장
        </button>
        <button className="danger" type="button" onClick={() => onDelete(unit.id)}>
          삭제
        </button>
      </div>
    </article>
  );
}
