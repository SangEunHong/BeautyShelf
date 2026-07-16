import { formatDeadlineDate } from '../../utils/deadline';

type ProductMetaGridProps = {
  totalUnitCount: number;
  unopenedUnitCount: number;
  deadlineDate: string | null;
  deadlineLabel: string | null;
};

export function ProductMetaGrid({ deadlineDate, deadlineLabel, totalUnitCount, unopenedUnitCount }: ProductMetaGridProps) {
  return (
    <div className="product-meta-grid">
      <div>
        <b>{totalUnitCount}</b>
        <span>보유</span>
      </div>
      <div>
        <b>{unopenedUnitCount}</b>
        <span>미개봉</span>
      </div>
      <div>
        <b>{formatDeadlineDate(deadlineDate)}</b>
        <span>{deadlineLabel ?? '기한 정보'}</span>
      </div>
    </div>
  );
}
