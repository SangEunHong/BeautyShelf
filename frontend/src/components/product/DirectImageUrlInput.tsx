import { useEffect, useId, useState } from 'react';
import { validateProductImageUrl } from '../../api/productImageApi';
import { Button } from '../ui/Button';
import { StatusMessage } from '../ui/StatusMessage';

type DirectImageUrlInputProps = {
  id?: string;
  value: string;
  disabled?: boolean;
  onChange: (value: string) => void;
  onValidationChange: (validatedUrl: string | null) => void;
};

export function DirectImageUrlInput({
  id,
  value,
  disabled = false,
  onChange,
  onValidationChange,
}: DirectImageUrlInputProps) {
  const generatedId = useId();
  const inputId = id ?? `direct-image-url-${generatedId}`;
  const helpId = `${inputId}-help`;
  const errorId = `${inputId}-error`;
  const [validatedUrl, setValidatedUrl] = useState<string | null>(null);
  const [isValidating, setIsValidating] = useState(false);
  const [validationError, setValidationError] = useState('');
  const [previewFailed, setPreviewFailed] = useState(false);

  useEffect(() => {
    if (validatedUrl !== null && validatedUrl !== value.trim()) {
      setValidatedUrl(null);
      setPreviewFailed(false);
      onValidationChange(null);
    }
  }, [onValidationChange, validatedUrl, value]);

  async function handleValidate() {
    const imageUrl = value.trim();
    if (!imageUrl) {
      setValidationError('이미지 주소를 입력해 주세요.');
      return;
    }

    setIsValidating(true);
    setValidationError('');
    setPreviewFailed(false);
    onValidationChange(null);
    try {
      await validateProductImageUrl({ imageUrl });
      setValidatedUrl(imageUrl);
      onValidationChange(imageUrl);
    } catch (error: unknown) {
      setValidatedUrl(null);
      setValidationError(error instanceof Error ? error.message : '이미지 주소를 확인하지 못했습니다.');
    } finally {
      setIsValidating(false);
    }
  }

  function handleClear() {
    setValidatedUrl(null);
    setValidationError('');
    setPreviewFailed(false);
    onValidationChange(null);
    onChange('');
  }

  return (
    <div className="direct-image-url-field">
      <label htmlFor={inputId}>직접 이미지 주소 입력</label>
      <p className="direct-image-url-field__help" id={helpId}>
        상품 페이지가 아닌 이미지 파일 자체의 주소를 입력해 주세요. 이미지를 우클릭한 뒤 ‘이미지 주소 복사’를 선택하면 확인할 수 있어요.
      </p>
      <div className="direct-image-url-field__controls">
        <input
          aria-describedby={[helpId, validationError ? errorId : ''].filter(Boolean).join(' ')}
          aria-invalid={Boolean(validationError)}
          disabled={disabled || isValidating}
          id={inputId}
          inputMode="url"
          placeholder="https://example.com/images/product.jpg"
          type="url"
          value={value}
          onChange={(event) => {
            setValidationError('');
            setPreviewFailed(false);
            onChange(event.target.value);
          }}
        />
        <Button disabled={disabled || isValidating || !value.trim()} size="sm" variant="secondary" onClick={() => void handleValidate()}>
          {isValidating ? '확인 중...' : '이미지 확인'}
        </Button>
      </div>
      <p className="direct-image-url-field__note">
        웹페이지 주소가 아니라 브라우저에서 이미지 하나만 열리는 주소여야 합니다.
      </p>
      {validationError && <StatusMessage id={errorId} aria-live="assertive" tone="error">{validationError}</StatusMessage>}
      {validatedUrl && (
        <div className="direct-image-url-preview" aria-live="polite">
          <span>직접 입력한 이미지</span>
          {previewFailed ? (
            <p>이미지를 불러올 수 없습니다. 주소를 다시 확인해 주세요.</p>
          ) : (
            <img alt="직접 입력한 제품 이미지 미리보기" src={validatedUrl} onError={() => {
              setPreviewFailed(true);
              onValidationChange(null);
            }} />
          )}
          <Button size="sm" variant="ghost" onClick={handleClear}>제거</Button>
        </div>
      )}
      <p className="direct-image-url-field__caution">
        외부 이미지 주소는 원본 사이트의 변경이나 삭제에 따라 나중에 표시되지 않을 수 있어요.
      </p>
    </div>
  );
}
