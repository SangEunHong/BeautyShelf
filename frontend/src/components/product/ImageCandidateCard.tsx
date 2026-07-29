import { useState } from 'react';
import { ProductImageCandidate } from '../../api/productImageApi';

type ImageCandidateCardProps = {
  candidate: ProductImageCandidate;
  selected: boolean;
  onSelect: (candidate: ProductImageCandidate) => void;
};

export function ImageCandidateCard({ candidate, onSelect, selected }: ImageCandidateCardProps) {
  const [imageFailed, setImageFailed] = useState(false);
  const sourceName = candidate.mallName || candidate.title;

  return (
    <button
      className={selected ? 'image-candidate-card is-selected' : 'image-candidate-card'}
      aria-label={`${sourceName} 이미지${selected ? ', 선택됨' : ''}`}
      aria-pressed={selected}
      type="button"
      onClick={() => onSelect(candidate)}
    >
      {imageFailed ? (
        <div className="image-candidate-card__fallback" role="img" aria-label="이미지를 불러올 수 없음">
          이미지를 불러올 수 없어요
        </div>
      ) : (
        <img alt="" src={candidate.imageUrl} onError={() => setImageFailed(true)} />
      )}
      <small className="image-candidate-card__source">{sourceName}</small>
      {selected && <em>선택됨</em>}
    </button>
  );
}
