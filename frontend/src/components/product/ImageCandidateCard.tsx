import { ProductImageCandidate } from '../../api/productImageApi';

type ImageCandidateCardProps = {
  candidate: ProductImageCandidate;
  selected: boolean;
  onSelect: (candidate: ProductImageCandidate) => void;
};

export function ImageCandidateCard({ candidate, onSelect, selected }: ImageCandidateCardProps) {
  return (
    <button
      className={selected ? 'image-candidate-card is-selected' : 'image-candidate-card'}
      aria-pressed={selected}
      type="button"
      onClick={() => onSelect(candidate)}
    >
      <img alt={candidate.title} src={candidate.imageUrl} />
      <span>{candidate.title}</span>
      <small>
        점수 {candidate.score}
        {candidate.mallName ? ` · ${candidate.mallName}` : ''}
      </small>
      {selected && <em>선택됨</em>}
    </button>
  );
}
