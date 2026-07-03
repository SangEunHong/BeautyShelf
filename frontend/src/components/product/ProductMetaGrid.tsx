type ProductMetaGridProps = {
  totalUnitCount: number;
  unopenedUnitCount: number;
  nearestRecommendedUseByDate: string | null;
};

export function ProductMetaGrid({ nearestRecommendedUseByDate, totalUnitCount, unopenedUnitCount }: ProductMetaGridProps) {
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
        <b>{nearestRecommendedUseByDate ?? '-'}</b>
        <span>권장기한</span>
      </div>
    </div>
  );
}
