type ProductImageProps = {
  imageUrl: string | null;
  alt: string;
};

export function ProductImage({ alt, imageUrl }: ProductImageProps) {
  if (imageUrl) {
    return <img className="product-image" alt={alt} src={imageUrl} />;
  }

  return (
    <div className="product-image product-image--placeholder" aria-label={`${alt} 기본 이미지`}>
      <span />
    </div>
  );
}
