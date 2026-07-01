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

export type RepurchaseProduct = {
  productId: number;
  brand: string | null;
  productName: string;
  unitCount: number;
  registeredDateCount: number;
};

export type RepurchaseStatistics = {
  repurchaseProductCount: number;
  products: RepurchaseProduct[];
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

export function getRepurchaseStatistics() {
  return getApi<RepurchaseStatistics>('/api/statistics/repurchases');
}
