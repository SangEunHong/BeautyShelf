import type { ProductDetail, ProductUnit, UsageStatus } from '../api/productApi';
import type { StatusChangedProductUnit } from '../api/statisticsApi';
import { formatDeadlineDate, formatDdayValue } from './deadline';

export type ProductListFilterKey =
  | 'ALL'
  | 'UNOPENED'
  | 'IN_USE'
  | 'SAMPLE'
  | 'D_90'
  | 'D_60'
  | 'D_30'
  | 'D_7'
  | 'D_DAY'
  | 'FINISHED'
  | 'DISCARDED';

export type ProductCardBadge = {
  label: string;
  tone: 'neutral' | 'info' | 'success' | 'warning' | 'danger' | 'blush' | 'lavender';
};

export type ProductCardMetric = {
  label: string;
  title?: string;
  value: string;
};

export type ProductListCardViewModel = {
  accessibleLabel: string;
  badges: ProductCardBadge[];
  dDay: number | null;
  imageLabels: string[];
  key: string;
  metrics: ProductCardMetric[];
  product: ProductDetail;
  to: string;
  unit: ProductUnit | null;
  unitNo: number | null;
};

export type ProductStatusHistoryMap = Map<number, StatusChangedProductUnit>;

const activeStatuses = new Set<UsageStatus>(['UNOPENED', 'IN_USE']);

const statusLabels: Record<UsageStatus, string> = {
  UNOPENED: '미개봉',
  IN_USE: '사용중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

const filterLabels: Record<ProductListFilterKey, string> = {
  ALL: '전체',
  UNOPENED: '미개봉',
  IN_USE: '사용중',
  SAMPLE: '샘플',
  D_90: 'D-90',
  D_60: 'D-60',
  D_30: 'D-30',
  D_7: 'D-7',
  D_DAY: 'D-Day',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

function compareNullableDate(left: string | null | undefined, right: string | null | undefined) {
  if (left && right) return left.localeCompare(right);
  if (left) return -1;
  if (right) return 1;
  return 0;
}

function compareUnitDeadline(left: ProductUnit, right: ProductUnit) {
  return compareNullableDate(left.recommendedUseByDate, right.recommendedUseByDate)
    || compareNullableDate(left.expirationDate, right.expirationDate)
    || left.id - right.id;
}

function getProductName(product: ProductDetail) {
  return [product.brand?.trim(), product.productName.trim(), product.shadeName?.trim()]
    .filter(Boolean)
    .join(' ');
}

export function getCurrentOwnedUnits(product: ProductDetail) {
  return product.units.filter((unit) => activeStatuses.has(unit.usageStatus));
}

function getUnitsByStatus(product: ProductDetail, usageStatus: UsageStatus) {
  return product.units.filter((unit) => unit.usageStatus === usageStatus);
}

function getUnitNumber(product: ProductDetail, unit: ProductUnit | null) {
  if (!unit) return null;
  const index = [...product.units].sort((left, right) => left.id - right.id)
    .findIndex((candidate) => candidate.id === unit.id);
  return index >= 0 ? index + 1 : null;
}

function getCommonBadges(product: ProductDetail, currentOwnedCount: number) {
  const badges: ProductCardBadge[] = [];
  if (currentOwnedCount >= 2) {
    badges.push({ label: `복수 보유 ${currentOwnedCount}`, tone: 'blush' });
  }
  if (product.isRepurchaseProduct) {
    badges.push({ label: '재구매 제품', tone: 'warning' });
  }
  return badges;
}

function createCard(
  product: ProductDetail,
  unit: ProductUnit | null,
  key: string,
  imageLabels: string[],
  badges: ProductCardBadge[],
  metrics: ProductCardMetric[],
  linkUnit = false,
): ProductListCardViewModel {
  const unitNo = getUnitNumber(product, unit);
  const productName = getProductName(product);
  const dDay = unit && activeStatuses.has(unit.usageStatus) ? unit.dDay : null;
  const unitLabel = unitNo === null ? '' : ` 보유 제품 ${unitNo}`;
  const dDayLabel = dDay === null ? '' : `, ${formatDdayValue(dDay)}`;
  const statusLabel = unit ? `, ${statusLabels[unit.usageStatus]}` : '';

  return {
    accessibleLabel: `${productName}${unitLabel}${dDayLabel}${statusLabel}`,
    badges,
    dDay,
    imageLabels,
    key,
    metrics,
    product,
    to: linkUnit && unit ? `/products/${product.id}?unitId=${unit.id}` : `/products/${product.id}`,
    unit,
    unitNo,
  };
}

function getRepresentativeUnit(product: ProductDetail, units: ProductUnit[]) {
  const featuredUnit = product.featuredProductUnitId === null
    ? undefined
    : units.find((unit) => unit.id === product.featuredProductUnitId);
  if (featuredUnit) return featuredUnit;
  return [...units].sort(compareUnitDeadline)[0] ?? null;
}

function getLatestStatusUnit(
  units: ProductUnit[],
  statusHistory: ProductStatusHistoryMap,
) {
  return [...units].sort((left, right) => {
    const leftDate = statusHistory.get(left.id)?.statusChangedDate ?? left.updatedAt;
    const rightDate = statusHistory.get(right.id)?.statusChangedDate ?? right.updatedAt;
    return rightDate.localeCompare(leftDate) || right.id - left.id;
  })[0] ?? null;
}

function formatHistoryDate(value: string | null | undefined) {
  return value ? formatDeadlineDate(value.slice(0, 10)) : '기록 없음';
}

function createAllCard(product: ProductDetail) {
  const currentUnits = getCurrentOwnedUnits(product);
  const finishedCount = getUnitsByStatus(product, 'FINISHED').length;
  const discardedCount = getUnitsByStatus(product, 'DISCARDED').length;
  const representativeUnit = getRepresentativeUnit(product, currentUnits);
  const badges = getCommonBadges(product, currentUnits.length);
  if (finishedCount > 0) badges.push({ label: `사용완료 ${finishedCount}`, tone: 'success' });
  if (discardedCount > 0) badges.push({ label: `폐기 ${discardedCount}`, tone: 'danger' });

  return createCard(
    product,
    representativeUnit,
    `product-${product.id}`,
    [currentUnits.length > 0 ? `현재 보유 ${currentUnits.length}` : '현재 보유 없음', `전체 등록 ${product.units.length}`],
    badges,
    [
      { label: '현재 보유', value: String(currentUnits.length) },
      { label: '사용완료', value: String(finishedCount) },
      { label: '폐기', value: String(discardedCount) },
    ],
  );
}

function createStatusCard(
  product: ProductDetail,
  usageStatus: Extract<UsageStatus, 'UNOPENED' | 'IN_USE'>,
) {
  const units = getUnitsByStatus(product, usageStatus);
  if (units.length === 0) return null;
  const currentUnits = getCurrentOwnedUnits(product);
  const representativeUnit = getRepresentativeUnit(product, units);
  const badges = getCommonBadges(product, currentUnits.length);
  const imageLabel = usageStatus === 'UNOPENED' ? `미개봉 ${units.length}` : '사용중';
  const metrics = usageStatus === 'UNOPENED'
    ? [
      { label: '미개봉 수', value: String(units.length) },
      { label: '권장 사용기한', value: formatDeadlineDate(representativeUnit?.recommendedUseByDate) },
      { label: '유통기한', value: formatDeadlineDate(representativeUnit?.expirationDate) },
    ]
    : [
      { label: '권장 사용기한', value: formatDeadlineDate(representativeUnit?.recommendedUseByDate) },
      { label: '유통기한', value: formatDeadlineDate(representativeUnit?.expirationDate) },
      { label: '개봉일', value: representativeUnit?.openedDate ? formatDeadlineDate(representativeUnit.openedDate) : '기록 없음' },
    ];

  return createCard(
    product,
    representativeUnit,
    `product-${product.id}-${usageStatus.toLowerCase()}`,
    [imageLabel],
    badges,
    metrics,
  );
}

function createSampleCard(product: ProductDetail) {
  if (product.productType !== 'SAMPLE') return null;
  const currentUnits = getCurrentOwnedUnits(product);
  const representativeUnit = getRepresentativeUnit(product, currentUnits) ?? getRepresentativeUnit(product, product.units);
  return createCard(
    product,
    representativeUnit,
    `product-${product.id}-sample`,
    ['샘플'],
    getCommonBadges(product, currentUnits.length),
    [
      { label: '샘플 수', value: String(currentUnits.length) },
      { label: '권장 사용기한', value: formatDeadlineDate(representativeUnit?.recommendedUseByDate) },
      { label: '유통기한', value: formatDeadlineDate(representativeUnit?.expirationDate) },
    ],
  );
}

function createFinishedCard(product: ProductDetail, statusHistory: ProductStatusHistoryMap) {
  const units = getUnitsByStatus(product, 'FINISHED');
  if (units.length === 0) return null;
  const representativeUnit = getLatestStatusUnit(units, statusHistory);
  const history = representativeUnit ? statusHistory.get(representativeUnit.id) : undefined;
  const badges = getCommonBadges(product, getCurrentOwnedUnits(product).length);
  badges.push({ label: `사용완료 ${units.length}`, tone: 'success' });
  return createCard(
    product,
    representativeUnit,
    `product-${product.id}-finished`,
    ['사용완료'],
    badges,
    [
      { label: '사용 시작일', value: representativeUnit?.openedDate ? formatDeadlineDate(representativeUnit.openedDate) : '기록 없음' },
      { label: '사용완료 날짜', value: formatHistoryDate(history?.statusChangedDate ?? representativeUnit?.updatedAt) },
      { label: '전체 등록', value: String(product.units.length) },
    ],
  );
}

function createDiscardedCard(product: ProductDetail, statusHistory: ProductStatusHistoryMap) {
  const units = getUnitsByStatus(product, 'DISCARDED');
  if (units.length === 0) return null;
  const representativeUnit = getLatestStatusUnit(units, statusHistory);
  const history = representativeUnit ? statusHistory.get(representativeUnit.id) : undefined;
  const badges = getCommonBadges(product, getCurrentOwnedUnits(product).length);
  badges.push({ label: `폐기 ${units.length}`, tone: 'danger' });
  const discardReason = history?.discardReason?.trim() || '기록 없음';
  return createCard(
    product,
    representativeUnit,
    `product-${product.id}-discarded`,
    ['폐기'],
    badges,
    [
      { label: '폐기 날짜', value: formatHistoryDate(history?.statusChangedDate ?? representativeUnit?.updatedAt) },
      { label: '폐기 사유', title: discardReason, value: discardReason },
      { label: '전체 등록', value: String(product.units.length) },
    ],
  );
}

export function getDeadlineBucket(dDay: number | null | undefined): ProductListFilterKey | null {
  if (dDay === null || dDay === undefined) return null;
  if (dDay >= 61 && dDay <= 90) return 'D_90';
  if (dDay >= 31 && dDay <= 60) return 'D_60';
  if (dDay >= 8 && dDay <= 30) return 'D_30';
  if (dDay >= 2 && dDay <= 7) return 'D_7';
  if (dDay >= 0 && dDay <= 1) return 'D_DAY';
  return null;
}

function createDueCards(products: ProductDetail[], filter: ProductListFilterKey) {
  return products
    .flatMap((product) => {
      const currentOwnedCount = getCurrentOwnedUnits(product).length;
      return getCurrentOwnedUnits(product)
        .filter((unit) => getDeadlineBucket(unit.dDay) === filter)
        .map((unit) => createCard(
          product,
          unit,
          `product-${product.id}-unit-${unit.id}`,
          [`${filterLabels[filter]} 구간`],
          [
            { label: statusLabels[unit.usageStatus], tone: unit.usageStatus === 'IN_USE' ? 'blush' : 'neutral' },
            ...getCommonBadges(product, currentOwnedCount),
          ],
          [
            { label: '권장 사용기한', value: formatDeadlineDate(unit.recommendedUseByDate) },
            { label: '유통기한', value: formatDeadlineDate(unit.expirationDate) },
            { label: '기준 상태', value: statusLabels[unit.usageStatus] },
          ],
          true,
        ));
    })
    .sort((left, right) => {
      const leftUnit = left.unit!;
      const rightUnit = right.unit!;
      return leftUnit.dDay - rightUnit.dDay
        || compareNullableDate(leftUnit.recommendedUseByDate, rightUnit.recommendedUseByDate)
        || getProductName(left.product).localeCompare(getProductName(right.product), 'ko-KR')
        || leftUnit.id - rightUnit.id;
    });
}

export function isDueFilter(filter: ProductListFilterKey) {
  return filter === 'D_90'
    || filter === 'D_60'
    || filter === 'D_30'
    || filter === 'D_7'
    || filter === 'D_DAY';
}

export function buildProductListCards(
  products: ProductDetail[],
  filter: ProductListFilterKey,
  statusHistory: ProductStatusHistoryMap,
) {
  if (isDueFilter(filter)) {
    return createDueCards(products, filter);
  }

  return products.flatMap((product) => {
    let card: ProductListCardViewModel | null;
    if (filter === 'ALL') card = createAllCard(product);
    else if (filter === 'UNOPENED') card = createStatusCard(product, 'UNOPENED');
    else if (filter === 'IN_USE') card = createStatusCard(product, 'IN_USE');
    else if (filter === 'SAMPLE') card = createSampleCard(product);
    else if (filter === 'FINISHED') card = createFinishedCard(product, statusHistory);
    else card = createDiscardedCard(product, statusHistory);
    return card ? [card] : [];
  });
}
