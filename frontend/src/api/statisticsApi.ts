import { getApi } from './client';
import { UsageStatus } from './productApi';

export type BrandStatistics = {
  brand: string;
  productCount: number;
  unitCount: number;
};

export type CategoryStatistics = {
  categoryId: number;
  categoryName: string;
  productCount: number;
  unitCount: number;
};

export type StatusStatistics = {
  usageStatus: UsageStatus;
  unitCount: number;
};

export type ProductUsageResult = {
  productId: number;
  brand: string | null;
  productName: string;
  shadeName: string | null;
  totalRegisteredCount: number;
  currentHeldCount: number;
  finishedCount: number;
  discardedCount: number;
  usageRate: number | null;
  isRepurchaseProduct: boolean;
};

export type StatisticsSummary = {
  finishedUnitCount: number;
  discardedUnitCount: number;
  repurchasedProductCount: number;
  currentOwnedUnitCount: number;
  expiringSoonUnitCount: number;
  expiredUnitCount: number;
};

export type MonthlyUsageResult = {
  month: string;
  finishedCount: number;
  discardedCount: number;
};

export type CategoryUsageResult = {
  categoryId: number;
  categoryName: string;
  finishedCount: number;
  discardedCount: number;
  resultCount: number;
  usageRate: number | null;
};

export type StatusChangedProductUnit = {
  productUnitId: number;
  productId: number;
  brand: string | null;
  productName: string;
  shadeName: string | null;
  imageUrl: string | null;
  registeredDate: string;
  openedDate: string | null;
  statusChangedDate: string | null;
  expirationDate: string;
  usageStatus: UsageStatus;
  discardReason: string | null;
};

export function getBrandStatistics() {
  return getApi<BrandStatistics[]>('/api/statistics/brands');
}

export function getCategoryStatistics() {
  return getApi<CategoryStatistics[]>('/api/statistics/categories');
}

export function getFinishedStatistics() {
  return getApi<StatusStatistics>('/api/statistics/finished');
}

export function getDiscardedStatistics() {
  return getApi<StatusStatistics>('/api/statistics/discarded');
}

export function getProductUsageResults() {
  return getApi<ProductUsageResult[]>('/api/statistics/products/usage-results');
}

export function getStatisticsSummary() {
  return getApi<StatisticsSummary>('/api/statistics/summary');
}

export function getMonthlyUsageResults() {
  return getApi<MonthlyUsageResult[]>('/api/statistics/usage-results/monthly');
}

export function getCategoryUsageResults() {
  return getApi<CategoryUsageResult[]>('/api/statistics/usage-results/categories');
}

export function getFinishedProducts() {
  return getApi<StatusChangedProductUnit[]>('/api/statistics/finished/products');
}

export function getDiscardedProducts() {
  return getApi<StatusChangedProductUnit[]>('/api/statistics/discarded/products');
}
