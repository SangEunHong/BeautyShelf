import { postMultipartApi } from './client';

export type ProductOcrDetectedField = {
  value: string;
  confidence: string;
};

export type ProductOcrResponse = {
  rawText: string;
  provider: string;
  detectedFields: {
    brand: ProductOcrDetectedField | null;
    productName: ProductOcrDetectedField | null;
    shadeName: ProductOcrDetectedField | null;
    periodAfterOpeningMonths: ProductOcrDetectedField | null;
    expirationDate: ProductOcrDetectedField | null;
  };
  detectedCount: number;
};

export function analyzeProductImage(image: File) {
  const formData = new FormData();
  formData.append('image', image);
  return postMultipartApi<ProductOcrResponse>('/api/product-ocr/analyze', formData);
}
