import { getApi, postApi } from './client';
import { ProductDetail } from './productApi';

export type ProductImageCandidate = {
  title: string;
  imageUrl: string;
  sourceUrl: string | null;
  productId: string | null;
  mallName: string | null;
  score: number;
};

export type ProductImageSelectRequest = {
  imageUrl: string;
  sourceUrl?: string | null;
  productId?: string | null;
};

export type ProductImageUrlRequest = {
  imageUrl: string;
  sourceUrl?: string | null;
};

export type ProductImageUrlValidationResponse = {
  valid: boolean;
};

export function getImageCandidates(brand: string, productName: string, shadeName: string) {
  const params = new URLSearchParams();
  if (brand) {
    params.set('brand', brand);
  }
  params.set('productName', productName);
  if (shadeName) {
    params.set('shadeName', shadeName);
  }

  return getApi<ProductImageCandidate[]>(`/api/product-images/candidates?${params.toString()}`);
}

export function validateProductImageUrl(request: ProductImageUrlRequest) {
  return postApi<ProductImageUrlValidationResponse, ProductImageUrlRequest>('/api/product-images/validate-url', request);
}
export function selectProductImage(productId: number, request: ProductImageSelectRequest) {
  return postApi<ProductDetail, ProductImageSelectRequest>(`/api/products/${productId}/image/select`, request);
}

export function registerProductImageUrl(productId: number, request: ProductImageUrlRequest) {
  return postApi<ProductDetail, ProductImageUrlRequest>(`/api/products/${productId}/image/url`, request);
}
