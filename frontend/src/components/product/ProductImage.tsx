import { useEffect, useState } from 'react';

type ProductImageProps = {
  imageUrl: string | null;
  alt: string;
  placeholderVariant?: 'default' | 'detail';
};

export function ProductImage({ alt, imageUrl, placeholderVariant = 'default' }: ProductImageProps) {
  const normalizedImageUrl = imageUrl?.trim() ?? '';
  const [imageLoadFailed, setImageLoadFailed] = useState(false);

  useEffect(() => {
    setImageLoadFailed(false);
  }, [normalizedImageUrl]);

  if (normalizedImageUrl && !imageLoadFailed) {
    return <img className="product-image" alt={alt} src={normalizedImageUrl} onError={() => setImageLoadFailed(true)} />;
  }

  if (placeholderVariant === 'detail') {
    return (
      <div className="product-image product-image--placeholder product-image--placeholder-detail" aria-label={`${alt} 기본 이미지`}>
        <div className="product-image__detail-placeholder">
          <span className="product-image__placeholder-shape" aria-hidden="true" />
          <p>등록된 대표 이미지가 없습니다.</p>
        </div>
      </div>
    );
  }

  return (
    <div className="product-image product-image--placeholder" aria-label={`${alt} 기본 이미지`}>
      <span className="product-image__placeholder-shape" />
    </div>
  );
}
