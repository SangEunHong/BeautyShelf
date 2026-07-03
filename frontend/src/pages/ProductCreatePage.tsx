import { FormEvent, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Category, getCategories } from '../api/categoryApi';
import { createProduct, ProductCreateRequest, ProductType } from '../api/productApi';
import {
  getImageCandidates,
  ProductImageCandidate,
  registerProductImageUrl,
  selectProductImage,
} from '../api/productImageApi';
import { ImageCandidateCard } from '../components/product/ImageCandidateCard';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';

type UnitInput = {
  expirationDate: string;
};

function flattenCategories(categories: Category[]) {
  return categories.flatMap((category) =>
    category.children.length > 0
      ? category.children.map((child) => ({ id: child.id, name: `${category.name} > ${child.name}` }))
      : [{ id: category.id, name: category.name }],
  );
}

export function ProductCreatePage() {
  const navigate = useNavigate();
  const [categories, setCategories] = useState<Category[]>([]);
  const [errorMessage, setErrorMessage] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isSearchingImages, setIsSearchingImages] = useState(false);
  const [productType, setProductType] = useState<ProductType>('NORMAL');
  const [brand, setBrand] = useState('');
  const [productName, setProductName] = useState('');
  const [shadeName, setShadeName] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [quantity, setQuantity] = useState(1);
  const [periodAfterOpeningMonths, setPeriodAfterOpeningMonths] = useState('');
  const [defaultPrice, setDefaultPrice] = useState('');
  const [defaultStorageLocation, setDefaultStorageLocation] = useState('');
  const [memo, setMemo] = useState('');
  const [units, setUnits] = useState<UnitInput[]>([{ expirationDate: '' }]);
  const [imageCandidates, setImageCandidates] = useState<ProductImageCandidate[]>([]);
  const [selectedCandidate, setSelectedCandidate] = useState<ProductImageCandidate | null>(null);
  const [directImageUrl, setDirectImageUrl] = useState('');
  const [hasSearchedImages, setHasSearchedImages] = useState(false);

  const categoryOptions = useMemo(() => flattenCategories(categories), [categories]);

  useEffect(() => {
    getCategories()
      .then(setCategories)
      .catch(() => setErrorMessage('카테고리를 불러오지 못했습니다.'));
  }, []);

  function handleQuantityChange(value: number) {
    const nextQuantity = Math.max(1, value);
    setQuantity(nextQuantity);
    setUnits((current) => {
      const next = [...current];
      while (next.length < nextQuantity) {
        next.push({ expirationDate: '' });
      }
      return next.slice(0, nextQuantity);
    });
  }

  function handleUnitChange(index: number, expirationDate: string) {
    setUnits((current) => current.map((unit, unitIndex) => (unitIndex === index ? { expirationDate } : unit)));
  }

  async function handleSearchImages() {
    setErrorMessage('');
    setIsSearchingImages(true);
    setSelectedCandidate(null);
    setHasSearchedImages(true);

    try {
      const candidates = await getImageCandidates(brand, productName, shadeName);
      setImageCandidates(candidates);
    } catch (error: unknown) {
      setImageCandidates([]);
      setErrorMessage(error instanceof Error ? error.message : '이미지 후보를 불러오지 못했습니다.');
    } finally {
      setIsSearchingImages(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage('');
    setIsSubmitting(true);

    const request: ProductCreateRequest = {
      productType,
      brand: brand || null,
      productName,
      shadeName: shadeName || null,
      categoryId: Number(categoryId),
      quantity,
      periodAfterOpeningMonths: periodAfterOpeningMonths ? Number(periodAfterOpeningMonths) : null,
      defaultPrice: defaultPrice ? Number(defaultPrice) : null,
      defaultStorageLocation: defaultStorageLocation || null,
      memo: memo || null,
      units: units.map((unit) => ({
        expirationDate: unit.expirationDate,
        storageLocation: defaultStorageLocation || null,
      })),
    };

    try {
      let created = await createProduct(request);
      if (selectedCandidate) {
        created = await selectProductImage(created.id, {
          imageUrl: selectedCandidate.imageUrl,
          sourceUrl: selectedCandidate.sourceUrl,
          productId: selectedCandidate.productId,
        });
      } else if (directImageUrl) {
        created = await registerProductImageUrl(created.id, { imageUrl: directImageUrl });
      }

      navigate(`/products/${created.id}`);
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '제품을 등록하지 못했습니다.');
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="page">
      <PageTitle
        actions={
          <button type="button" onClick={() => navigate('/products')}>
            취소
          </button>
        }
        description="제품 공통 정보는 Product에, 수량만큼 입력한 유통기한은 각각 ProductUnit에 저장됩니다."
        eyebrow="Product"
        title="제품 등록"
      />

      {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      <form className="product-create-form" onSubmit={handleSubmit}>
        <section className="product-create-card">
          <div className="section-title-row">
            <div>
              <h2>제품 공통 정보</h2>
              <p>브랜드, 제품명, 카테고리처럼 같은 제품이 공유하는 정보입니다.</p>
            </div>
          </div>

          <div className="form-grid">
            <label>
              타입
              <select value={productType} onChange={(event) => setProductType(event.target.value as ProductType)}>
                <option value="NORMAL">일반</option>
                <option value="SAMPLE">샘플</option>
                <option value="EYE_PRODUCT">아이제품</option>
              </select>
            </label>
            <label>
              카테고리
              <select required value={categoryId} onChange={(event) => setCategoryId(event.target.value)}>
                <option value="">선택</option>
                {categoryOptions.map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              브랜드
              <input value={brand} onChange={(event) => setBrand(event.target.value)} />
            </label>
            <label>
              제품명
              <input required value={productName} onChange={(event) => setProductName(event.target.value)} />
            </label>
            <label>
              색상/호수
              <input value={shadeName} onChange={(event) => setShadeName(event.target.value)} />
            </label>
            <label>
              개봉 후 사용기한개월
              <input
                min={0}
                type="number"
                value={periodAfterOpeningMonths}
                onChange={(event) => setPeriodAfterOpeningMonths(event.target.value)}
              />
            </label>
            <label>
              기본 가격
              <input min={0} type="number" value={defaultPrice} onChange={(event) => setDefaultPrice(event.target.value)} />
            </label>
            <label>
              기본 보관 위치
              <input value={defaultStorageLocation} onChange={(event) => setDefaultStorageLocation(event.target.value)} />
            </label>
          </div>

          <label>
            메모
            <textarea value={memo} onChange={(event) => setMemo(event.target.value)} />
          </label>
        </section>

        <section className="product-create-card">
          <div className="section-title-row">
            <div>
              <h2>개별 보유 제품</h2>
              <p>수량을 바꾸면 ProductUnit 유통기한 입력칸도 같은 개수로 맞춰집니다.</p>
            </div>
            <label className="product-create-quantity">
              수량
              <input
                min={1}
                required
                type="number"
                value={quantity}
                onChange={(event) => handleQuantityChange(Number(event.target.value))}
              />
            </label>
          </div>

          <div className="product-create-unit-grid" aria-label="개별 제품 유통기한">
            {units.map((unit, index) => (
              <label className="product-create-unit-card" key={index}>
                <span>{index + 1}번 ProductUnit</span>
                <input
                  required
                  type="date"
                  value={unit.expirationDate}
                  onChange={(event) => handleUnitChange(index, event.target.value)}
                />
              </label>
            ))}
          </div>
        </section>

        <section className="product-create-card">
          <div className="section-title-row">
            <div>
              <h2>대표 이미지</h2>
              <p>브랜드, 제품명, 색상/호수로 백엔드가 네이버 쇼핑 후보를 검색합니다.</p>
            </div>
            <button disabled={!productName || isSearchingImages} type="button" onClick={handleSearchImages}>
              {isSearchingImages ? '검색 중' : '후보 검색'}
            </button>
          </div>

          <label>
            직접 이미지 URL
            <input
              value={directImageUrl}
              onChange={(event) => {
                setDirectImageUrl(event.target.value);
                setSelectedCandidate(null);
              }}
            />
          </label>

          {(selectedCandidate || directImageUrl) && (
            <div className="selected-image-summary">
              <strong>선택된 이미지</strong>
              <span>{selectedCandidate ? selectedCandidate.title : directImageUrl}</span>
            </div>
          )}

          {imageCandidates.length > 0 && (
            <div className="image-candidate-card-grid">
              {imageCandidates.map((candidate) => (
                <ImageCandidateCard
                  candidate={candidate}
                  key={`${candidate.productId}-${candidate.imageUrl}`}
                  selected={selectedCandidate?.imageUrl === candidate.imageUrl}
                  onSelect={(nextCandidate) => {
                    setSelectedCandidate(nextCandidate);
                    setDirectImageUrl('');
                  }}
                />
              ))}
            </div>
          )}

          {hasSearchedImages && !isSearchingImages && imageCandidates.length === 0 && !errorMessage && (
            <EmptyState
              className="dashboard-empty-state"
              description="검색어를 조금 바꾸거나 직접 이미지 URL을 입력해 주세요."
              title="이미지 후보가 없습니다."
            />
          )}
        </section>

        <div className="product-create-actions">
          <button disabled={isSubmitting} type="submit">
            {isSubmitting ? '등록 중' : '제품 등록'}
          </button>
          <button type="button" onClick={() => navigate('/products')}>
            취소
          </button>
        </div>
      </form>
    </main>
  );
}
