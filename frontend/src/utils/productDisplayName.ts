export type ProductDisplayNameSource = {
  brand?: string | null;
  brandName?: string | null;
  productName?: string | null;
  shadeName?: string | null;
};

export function formatProductDisplayName(product: ProductDisplayNameSource) {
  const brand = product.brand?.trim() || product.brandName?.trim();
  const productName = product.productName?.trim();
  const shadeName = product.shadeName?.trim();
  const baseName = [brand, productName].filter(Boolean).join(' ');

  if (!baseName) {
    return '';
  }

  return shadeName ? `${baseName}(${shadeName})` : baseName;
}
