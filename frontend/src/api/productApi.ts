import { deleteApi, getApi, patchApi, postApi } from './client';

export type ProductType = 'NORMAL' | 'SAMPLE' | 'EYE_PRODUCT';
export type UsageStatus = 'UNOPENED' | 'IN_USE' | 'FINISHED' | 'DISCARDED';
export type DateStatus = 'SAFE' | 'EXPIRING' | 'EXPIRED';
export type ProductStatusFilter = UsageStatus | 'EXPIRING' | 'EXPIRED';
export type ProductImageSourceType = 'NAVER' | 'KAKAO' | 'DIRECT';
export type EffectiveDeadlineBasis = 'EXPIRATION_DATE' | 'OPENED_EXPIRATION_DATE';
export type UsageDeadlinePolicy = 'RECOMMENDED_DATE' | 'EXPIRATION_DATE';
export type ProductUnitRequest = {
  expirationDate: string;
  usageStatus?: UsageStatus | null;
  openedDate?: string | null;
  storageLocation?: string | null;
  memo?: string | null;
};

export type ProductUnitBulkCreateRequest = ProductUnitRequest & {
  quantity: number;
  countsAsRepurchase?: boolean;
};

export type ProductCreateRequest = {
  productType: ProductType;
  brand?: string | null;
  productName: string;
  shadeName?: string | null;
  categoryId: number;
  quantity: number;
  periodAfterOpeningMonths?: number | null;
  defaultPrice?: number | null;
  defaultStorageLocation?: string | null;
  memo?: string | null;
  units: ProductUnitRequest[];
};

export type ProductUpdateRequest = Omit<ProductCreateRequest, 'quantity' | 'units'>;

export type ProductUnitUpdateRequest = {
  expirationDate: string;
  usageStatus: UsageStatus;
  storageLocation?: string | null;
  memo?: string | null;
};

export type ProductUnit = {
  id: number;
  productId: number;
  expirationDate: string;
  registeredDate: string;
  openedDate: string | null;
  openedExpirationDate: string | null;
  recommendedUseByDate: string;
  effectiveDeadlineBasis: EffectiveDeadlineBasis;
  usageDeadlinePolicy: UsageDeadlinePolicy;
  dDay: number;
  dateStatus: DateStatus;
  usageStatus: UsageStatus;
  isExplicitRepurchase: boolean;
  storageLocation: string | null;
  memo: string | null;
  createdAt: string;
  updatedAt: string;
};

export type ProductSummary = {
  id: number;
  productType: ProductType;
  brand: string | null;
  productName: string;
  shadeName: string | null;
  categoryId: number;
  categoryName: string;
  periodAfterOpeningMonths: number | null;
  defaultPrice: number | null;
  defaultStorageLocation: string | null;
  memo: string | null;
  imageUrl: string | null;
  imageSourceType: ProductImageSourceType | null;
  imageSourceUrl: string | null;
  imageProductId: string | null;
  featuredProductUnitId: number | null;
  totalUnitCount: number;
  unopenedUnitCount: number;
  nearestRecommendedUseByDate: string | null;
  nearestDDay: number | null;
  nearestDateStatus: DateStatus | null;
  nearestUsageStatus: UsageStatus | null;
  nearestExpirationDate: string | null;
  nearestOpenedExpirationDate: string | null;
  nearestEffectiveDeadlineBasis: EffectiveDeadlineBasis | null;
  multipleOwned: boolean;
  totalRegisteredCount: number;
  currentHeldCount: number;
  finishedCount: number;
  discardedCount: number;
  usageRate: number | null;
  isRepurchaseProduct: boolean;
  createdAt: string;
  updatedAt: string;
};

export type ProductDetail = ProductSummary & {
  units: ProductUnit[];
};

export type ProductDuplicateCandidate = {
  id: number;
  brand: string | null;
  productName: string;
  shadeName: string | null;
  imageUrl: string | null;
  currentHeldCount: number;
};

export function createProduct(request: ProductCreateRequest) {
  return postApi<ProductDetail, ProductCreateRequest>('/api/products', request);
}

export function getDuplicateCandidates(request: { brand?: string | null; productName: string; shadeName?: string | null }) {
  return postApi<ProductDuplicateCandidate[], typeof request>('/api/products/duplicate-candidates', request);
}

export type ProductListParams = {
  status?: ProductStatusFilter;
  type?: ProductType;
  categoryId?: number;
  expiringWithinDays?: number;
};

export function getProducts(params: ProductListParams = {}) {
  const searchParams = new URLSearchParams();
  if (params.status) {
    searchParams.set('status', params.status);
  }
  if (params.type) {
    searchParams.set('type', params.type);
  }
  if (params.categoryId) {
    searchParams.set('categoryId', String(params.categoryId));
  }
  if (params.expiringWithinDays !== undefined) {
    searchParams.set('expiringWithinDays', String(params.expiringWithinDays));
  }

  const queryString = searchParams.toString();
  return getApi<ProductSummary[]>(`/api/products${queryString ? `?${queryString}` : ''}`);
}

export function getProduct(productId: number) {
  return getApi<ProductDetail>(`/api/products/${productId}`);
}

export function updateProduct(productId: number, request: ProductUpdateRequest) {
  return patchApi<ProductDetail, ProductUpdateRequest>(`/api/products/${productId}`, request);
}

export function selectFeaturedProductUnit(productId: number, unitId: number) {
  return patchApi<ProductDetail, Record<string, never>>(`/api/products/${productId}/featured-unit/${unitId}`, {});
}

export function updateProductUnitUsageDeadline(unitId: number, policy: UsageDeadlinePolicy) {
  return patchApi<ProductUnit, { policy: UsageDeadlinePolicy }>(`/api/product-units/${unitId}/usage-deadline`, { policy });
}

export function deleteProduct(productId: number) {
  return deleteApi<void>(`/api/products/${productId}`);
}

export function addProductUnit(productId: number, request: ProductUnitRequest) {
  return postApi<ProductUnit, ProductUnitRequest>(`/api/products/${productId}/units`, request);
}

export function addProductUnits(productId: number, request: ProductUnitBulkCreateRequest) {
  return postApi<ProductUnit[], ProductUnitBulkCreateRequest>(`/api/products/${productId}/units/bulk`, request);
}

export function getProductUnits(productId: number) {
  return getApi<ProductUnit[]>(`/api/products/${productId}/units`);
}

export function updateProductUnit(unitId: number, request: ProductUnitUpdateRequest) {
  return patchApi<ProductUnit, ProductUnitUpdateRequest>(`/api/product-units/${unitId}`, request);
}

export function openProductUnit(unitId: number) {
  return patchApi<ProductUnit, Record<string, never>>(`/api/product-units/${unitId}/open`, {});
}

export function finishProductUnit(unitId: number) {
  return patchApi<ProductUnit, Record<string, never>>(`/api/product-units/${unitId}/finish`, {});
}

export function discardProductUnit(unitId: number) {
  return patchApi<ProductUnit, Record<string, never>>(`/api/product-units/${unitId}/discard`, {});
}

export function deleteProductUnit(unitId: number) {
  return deleteApi<void>(`/api/product-units/${unitId}`);
}
