import { FormEvent, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Category, getCategories } from '../api/categoryApi';
import { createProduct, ProductCreateRequest, ProductType, UsageStatus } from '../api/productApi';
import {
  getImageCandidates,
  ProductImageCandidate,
  registerProductImageUrl,
  selectProductImage,
} from '../api/productImageApi';
import { DirectImageUrlInput } from '../components/product/DirectImageUrlInput';
import { ImageCandidateCard } from '../components/product/ImageCandidateCard';
import { CustomSelect } from '../components/ui/CustomSelect';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';
import { initialUsageStatusOptions } from '../constants/usageStatus';

type UnitGroupInput = {
  expirationDate: string;
  quantity: number;
  usageStatus: InitialUsageStatus;
  openedDate: string;
};

type InitialUsageStatus = Extract<UsageStatus, 'UNOPENED' | 'IN_USE'>;

type OptionalProductField = 'defaultPrice' | 'defaultStorageLocation';

type CreateFormErrors = Partial<
  Record<
    | 'productType'
    | 'categoryId'
    | 'brand'
    | 'productName'
    | 'shadeName'
    | 'periodAfterOpeningMonths'
    | 'unitGroups',
    string
  >
>;

const optionalFieldLabels: Record<OptionalProductField, string> = {
  defaultPrice: '기본 가격',
  defaultStorageLocation: '기본 보관 위치',
};

const productTypeOptions = [
  { label: '일반', value: 'NORMAL' },
  { label: '샘플', value: 'SAMPLE' },
  { label: '아이제품', value: 'EYE_PRODUCT' },
];

const colorMakeupCategoryNames = ['쿠션', '파운데이션', '아이', '틴트', '립밤', '컨실러', '블러셔', '쉐딩', '파우더', '픽서'];

function flattenCategories(categories: Category[]) {
  return categories.flatMap((category) =>
    category.children.length > 0
      ? category.children.map((child) => ({ id: child.id, name: `${category.name} > ${child.name}` }))
      : [{ id: category.id, name: category.name }],
  );
}

function isColorMakeupCategory(categoryName: string) {
  const categoryParts = categoryName
    .split('>')
    .map((part) => part.trim())
    .filter(Boolean);
  const parentName = categoryParts[0] ?? categoryName.trim();
  const leafName = categoryParts[categoryParts.length - 1] ?? categoryName.trim();

  return parentName === '색조' || colorMakeupCategoryNames.some((name) => leafName === name || leafName.includes(name));
}

function getTodayDateString() {
  return new Date().toISOString().slice(0, 10);
}

function getFallbackImageType(categoryName: string) {
  if (/틴트|립|립밤/.test(categoryName)) {
    return 'lip';
  }
  if (/쿠션|파운데이션|컨실러|파우더/.test(categoryName)) {
    return 'compact';
  }
  if (/렌즈|안약|인공눈물/.test(categoryName)) {
    return 'eye';
  }
  if (/토너|세럼|앰플|크림|미스트|선크림|바디|샴푸|트리트먼트|헤어/.test(categoryName)) {
    return 'bottle';
  }
  return 'default';
}

function CategoryFallbackImage({ categoryName }: { categoryName: string }) {
  const fallbackType = getFallbackImageType(categoryName);

  return (
    <div className={`product-create-fallback-image product-create-fallback-image--${fallbackType}`}>
      <span />
    </div>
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
  const [visibleOptionalFields, setVisibleOptionalFields] = useState<Record<OptionalProductField, boolean>>({
    defaultPrice: false,
    defaultStorageLocation: false,
  });
  const [memo, setMemo] = useState('');
  const [unitGroups, setUnitGroups] = useState<UnitGroupInput[]>([
    { expirationDate: '', quantity: 1, usageStatus: 'UNOPENED', openedDate: '' },
  ]);
  const [imageCandidates, setImageCandidates] = useState<ProductImageCandidate[]>([]);
  const [selectedCandidate, setSelectedCandidate] = useState<ProductImageCandidate | null>(null);
  const [directImageUrl, setDirectImageUrl] = useState('');
  const [validatedDirectImageUrl, setValidatedDirectImageUrl] = useState<string | null>(null);
  const [hasSearchedImages, setHasSearchedImages] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<CreateFormErrors>({});

  const categoryOptions = useMemo(() => flattenCategories(categories), [categories]);
  const selectedCategoryName = useMemo(
    () => categoryOptions.find((category) => String(category.id) === categoryId)?.name ?? '',
    [categoryId, categoryOptions],
  );
  const requiresShadeName = useMemo(() => isColorMakeupCategory(selectedCategoryName), [selectedCategoryName]);

  useEffect(() => {
    getCategories()
      .then(setCategories)
      .catch(() => setErrorMessage('카테고리를 불러오지 못했습니다.'));
  }, []);

  useEffect(() => {
    if (!requiresShadeName) {
      setFieldErrors((current) => ({ ...current, shadeName: undefined }));
    }
  }, [requiresShadeName]);

  function updateQuantityFromGroups(groups: UnitGroupInput[]) {
    setQuantity(groups.reduce((sum, group) => sum + normalizeGroupQuantity(group.quantity), 0));
  }

  function normalizeGroupQuantity(value: number) {
    if (!Number.isFinite(value)) {
      return 1;
    }
    return Math.min(50, Math.max(1, Math.floor(value)));
  }

  function handleUnitGroupChange(index: number, nextValue: Partial<UnitGroupInput>) {
    setUnitGroups((current) => {
      const next = current.map((group, groupIndex) =>
        groupIndex === index
          ? normalizeUnitGroup({
              ...group,
              ...nextValue,
              quantity: nextValue.quantity === undefined ? group.quantity : normalizeGroupQuantity(nextValue.quantity),
            })
          : group,
      );
      updateQuantityFromGroups(next);
      return next;
    });
  }

  function normalizeUnitGroup(group: UnitGroupInput) {
    if (group.usageStatus === 'IN_USE' && !group.openedDate) {
      return { ...group, openedDate: getTodayDateString() };
    }

    if (group.usageStatus === 'UNOPENED') {
      return { ...group, openedDate: '' };
    }

    return group;
  }

  function addUnitGroup() {
    setUnitGroups((current) => {
      const next = [...current, { expirationDate: '', quantity: 1, usageStatus: 'UNOPENED' as InitialUsageStatus, openedDate: '' }];
      updateQuantityFromGroups(next);
      return next;
    });
  }

  function removeUnitGroup(index: number) {
    setUnitGroups((current) => {
      const next = current.length === 1 ? current : current.filter((_, groupIndex) => groupIndex !== index);
      updateQuantityFromGroups(next);
      return next;
    });
  }

  function showOptionalField(field: OptionalProductField) {
    setVisibleOptionalFields((current) => ({ ...current, [field]: true }));
  }

  function hideOptionalField(field: OptionalProductField) {
    setVisibleOptionalFields((current) => ({ ...current, [field]: false }));

    if (field === 'defaultPrice') {
      setDefaultPrice('');
    }
    if (field === 'defaultStorageLocation') {
      setDefaultStorageLocation('');
    }
  }

  function validateForm() {
    const nextErrors: CreateFormErrors = {};

    if (!productType) {
      nextErrors.productType = '타입을 선택해주세요.';
    }
    if (!categoryId) {
      nextErrors.categoryId = '카테고리를 선택해주세요.';
    }
    if (!brand.trim()) {
      nextErrors.brand = '브랜드를 입력해주세요.';
    }
    if (!productName.trim()) {
      nextErrors.productName = '제품명을 입력해주세요.';
    }
    if (requiresShadeName && !shadeName.trim()) {
      nextErrors.shadeName = '색상/호수를 입력해주세요.';
    }
    if (!periodAfterOpeningMonths) {
      nextErrors.periodAfterOpeningMonths = '개봉 후 사용기한개월을 입력해주세요.';
    }
    if (unitGroups.some((group) => !group.expirationDate)) {
      nextErrors.unitGroups = '유통기한을 입력해 주세요.';
    }
    if (unitGroups.some((group) => group.usageStatus === 'IN_USE' && !group.openedDate)) {
      nextErrors.unitGroups = '사용중으로 등록하려면 개봉일을 입력해 주세요.';
    }

    setFieldErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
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

    if (!validateForm()) {
      setErrorMessage('필수 정보를 확인해 주세요.');
      return;
    }

    const normalizedDirectImageUrl = directImageUrl.trim();
    if (normalizedDirectImageUrl && validatedDirectImageUrl !== normalizedDirectImageUrl) {
      setErrorMessage('직접 입력한 이미지 주소를 먼저 확인해 주세요.');
      return;
    }

    setIsSubmitting(true);

    const expandedUnits = unitGroups.flatMap((group) =>
      Array.from({ length: normalizeGroupQuantity(group.quantity) }, () => ({
        expirationDate: group.expirationDate,
        usageStatus: group.usageStatus,
        openedDate: group.usageStatus === 'IN_USE' ? group.openedDate : null,
        storageLocation:
          visibleOptionalFields.defaultStorageLocation && defaultStorageLocation ? defaultStorageLocation : null,
      })),
    );

    const request: ProductCreateRequest = {
      productType,
      brand: brand.trim(),
      productName: productName.trim(),
      shadeName: shadeName.trim() || null,
      categoryId: Number(categoryId),
      quantity: expandedUnits.length,
      periodAfterOpeningMonths: periodAfterOpeningMonths ? Number(periodAfterOpeningMonths) : null,
      defaultPrice: visibleOptionalFields.defaultPrice && defaultPrice ? Number(defaultPrice) : null,
      defaultStorageLocation:
        visibleOptionalFields.defaultStorageLocation && defaultStorageLocation ? defaultStorageLocation : null,
      memo: memo || null,
      units: expandedUnits,
    };

    try {
      let created = await createProduct(request);
      if (selectedCandidate) {
        created = await selectProductImage(created.id, {
          imageUrl: selectedCandidate.imageUrl,
          sourceUrl: selectedCandidate.sourceUrl,
          productId: selectedCandidate.productId,
        });
      } else if (validatedDirectImageUrl) {
        created = await registerProductImageUrl(created.id, { imageUrl: validatedDirectImageUrl });
      }

      navigate(`/products/${created.id}`);
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '제품을 등록하지 못했습니다.');
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="page page--product-create prototype-app-page">
      <PageTitle
        className="prototype-page-title prototype-page-title--create"
        description="제품 정보와 보유 수량을 입력하면, 같은 제품도 유통기한별로 따로 관리할 수 있어요."
        eyebrow="Product"
        title="제품 등록"
      />

      {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

      <form className="product-create-form product-create-form--prototype" onSubmit={handleSubmit}>
        <section className="product-create-card product-create-card--common">
          <div className="section-title-row">
            <div>
              <h2>제품 공통 정보</h2>
              <p>브랜드, 제품명, 색상처럼 같은 제품이 공유하는 정보를 입력해요.</p>
            </div>
          </div>

          <div className="form-grid">
              <CustomSelect
              className="product-create-select"
              label="타입 *"
              options={productTypeOptions}
              value={productType}
              onChange={(nextValue) => {
                setProductType(nextValue as ProductType);
                setFieldErrors((current) => ({ ...current, productType: undefined }));
              }}
            />
            {fieldErrors.productType && <p className="field-error">{fieldErrors.productType}</p>}
            <CustomSelect
              className="product-create-select product-create-category-select"
              label="카테고리 *"
              options={categoryOptions.map((category) => ({ label: category.name, value: String(category.id) }))}
              placeholder="선택"
              placement="bottom"
              value={categoryId}
              onChange={(nextValue) => {
                const nextCategoryName =
                  categoryOptions.find((category) => String(category.id) === nextValue)?.name ?? '';
                setCategoryId(nextValue);
                setFieldErrors((current) => ({
                  ...current,
                  categoryId: undefined,
                  shadeName: isColorMakeupCategory(nextCategoryName) ? current.shadeName : undefined,
                }));
              }}
            />
            {fieldErrors.categoryId && <p className="field-error">{fieldErrors.categoryId}</p>}
            <label>
              브랜드 *
              <input
                value={brand}
                onChange={(event) => {
                  setBrand(event.target.value);
                  setFieldErrors((current) => ({ ...current, brand: undefined }));
                }}
              />
              {fieldErrors.brand && <span className="field-error">{fieldErrors.brand}</span>}
            </label>
            <label>
              제품명 *
              <input
                required
                value={productName}
                onChange={(event) => {
                  setProductName(event.target.value);
                  setFieldErrors((current) => ({ ...current, productName: undefined }));
                }}
              />
              {fieldErrors.productName && <span className="field-error">{fieldErrors.productName}</span>}
            </label>
            <label>
              {requiresShadeName ? '색상/호수 *' : '색상/호수'}
              <input
                placeholder={requiresShadeName ? '예: 베어그레이프, 21N' : '필요한 경우 입력'}
                value={shadeName}
                onChange={(event) => {
                  setShadeName(event.target.value);
                  setFieldErrors((current) => ({ ...current, shadeName: undefined }));
                }}
              />
              {fieldErrors.shadeName && <span className="field-error">{fieldErrors.shadeName}</span>}
            </label>
            <label>
              개봉 후 사용기한개월 *
              <input
                min={0}
                type="number"
                value={periodAfterOpeningMonths}
                onChange={(event) => {
                  setPeriodAfterOpeningMonths(event.target.value);
                  setFieldErrors((current) => ({ ...current, periodAfterOpeningMonths: undefined }));
                }}
              />
              {fieldErrors.periodAfterOpeningMonths && (
                <span className="field-error">{fieldErrors.periodAfterOpeningMonths}</span>
              )}
            </label>
          </div>

          <label>
            메모
            <textarea value={memo} onChange={(event) => setMemo(event.target.value)} />
          </label>
        </section>

        <section className="product-create-card product-create-card--optional">
          <div className="optional-field-panel">
            <div className="optional-field-panel__header">
              <div>
                <p className="product-create-section-kicker">Optional</p>
                <h2>추가 정보</h2>
                <p>구매 가격이나 기본 보관 위치처럼 필요할 때만 남기고 싶은 정보를 추가해요.</p>
              </div>
              <div className="optional-field-panel__chips">
                {(Object.keys(optionalFieldLabels) as OptionalProductField[])
                  .filter((field) => !visibleOptionalFields[field])
                  .map((field) => (
                    <button key={field} type="button" onClick={() => showOptionalField(field)}>
                      + {optionalFieldLabels[field]}
                    </button>
                  ))}
              </div>
            </div>

            {visibleOptionalFields.defaultPrice && (
              <label className="optional-field">
                <span>
                  기본 가격
                  <button type="button" onClick={() => hideOptionalField('defaultPrice')}>
                    삭제
                  </button>
                </span>
                <input
                  min={0}
                  placeholder="예: 18000"
                  type="number"
                  value={defaultPrice}
                  onChange={(event) => setDefaultPrice(event.target.value)}
                />
              </label>
            )}

            {visibleOptionalFields.defaultStorageLocation && (
              <label className="optional-field">
                <span>
                  기본 보관 위치
                  <button type="button" onClick={() => hideOptionalField('defaultStorageLocation')}>
                    삭제
                  </button>
                </span>
                <input
                  placeholder="예: 화장대 첫 번째 서랍"
                  value={defaultStorageLocation}
                  onChange={(event) => setDefaultStorageLocation(event.target.value)}
                />
              </label>
            )}
          </div>
        </section>

        <section className="product-create-card product-create-card--units">
          <div className="section-title-row">
            <div>
              <h2>개별 보유 제품</h2>
              <p>같은 유통기한 제품은 개수만 입력해도 보유 제품이 개별로 생성됩니다.</p>
            </div>
            <label className="product-create-quantity">
              총 수량
              <input readOnly value={quantity} />
            </label>
          </div>

          <div className="product-create-unit-grid" aria-label="유통기한별 보유 수량">
            {unitGroups.map((group, index) => (
              <div className="product-create-unit-card product-create-unit-card--group" key={index}>
                <span>
                  <strong>{index + 1}</strong>
                  유통기한 그룹
                </span>
                <label>
                  유통기한
                  <input
                    required
                    type="date"
                    value={group.expirationDate}
                    onChange={(event) => handleUnitGroupChange(index, { expirationDate: event.target.value })}
                  />
                </label>
                <label>
                  개수
                  <input
                    max={50}
                    min={1}
                    required
                    type="number"
                    value={group.quantity}
                    onChange={(event) => handleUnitGroupChange(index, { quantity: Number(event.target.value) })}
                  />
                </label>
                <CustomSelect
                  className="product-create-select"
                  label="상태"
                  options={initialUsageStatusOptions}
                  value={group.usageStatus}
                  onChange={(nextValue) =>
                    handleUnitGroupChange(index, { usageStatus: nextValue as InitialUsageStatus })
                  }
                />
                {group.usageStatus === 'IN_USE' && (
                  <label>
                    개봉일
                    <input
                      required
                      type="date"
                      value={group.openedDate}
                      onChange={(event) => handleUnitGroupChange(index, { openedDate: event.target.value })}
                    />
                  </label>
                )}
                {unitGroups.length > 1 && (
                  <button type="button" onClick={() => removeUnitGroup(index)}>
                    삭제
                  </button>
                )}
              </div>
            ))}
          </div>
          {fieldErrors.unitGroups && <p className="field-error">{fieldErrors.unitGroups}</p>}

          <button className="product-create-add-group-button" type="button" onClick={addUnitGroup}>
            + 다른 유통기한 추가
          </button>
        </section>

        <section className="product-create-card product-create-card--image">
          <div className="section-title-row">
            <div>
              <h2>대표 이미지</h2>
              <p>외부 이미지 검색 서비스와 안전하게 연동하여 브랜드와 제품명 기준으로 후보를 가져옵니다.</p>
              <p>대표 이미지를 선택하지 않아도 카테고리에 맞는 기본 이미지가 표시돼요.</p>
            </div>
            <button disabled={!productName || isSearchingImages} type="button" onClick={handleSearchImages}>
              {isSearchingImages ? '검색 중' : '후보 검색'}
            </button>
          </div>

          <div className="product-create-image-layout">
            <div className="product-create-image-control">
              <div className="product-create-fallback-preview">
                {selectedCandidate?.imageUrl ? (
                  <img
                    alt="대표 이미지 미리보기"
                    src={selectedCandidate.imageUrl}
                    onError={(event) => {
                      event.currentTarget.style.display = 'none';
                    }}
                  />
                ) : (
                  <CategoryFallbackImage categoryName={selectedCategoryName} />
                )}
                <div>
                  <strong className="product-create-fallback-preview__title">
                    {selectedCandidate ? '대표 이미지 미리보기' : '기본 이미지 미리보기'}
                  </strong>
                  <span>{selectedCategoryName || '카테고리를 선택하면 기본 이미지가 맞춰져요.'}</span>
                </div>
              </div>

              <DirectImageUrlInput
                id="product-create-direct-image-url"
                value={directImageUrl}
                onChange={(nextValue) => {
                  setDirectImageUrl(nextValue);
                  setSelectedCandidate(null);
                  setValidatedDirectImageUrl(null);
                }}
                onValidationChange={setValidatedDirectImageUrl}
              />
            </div>

            <div className="product-create-image-results">
              {imageCandidates.length > 0 && (
                <>
                  {imageCandidates.length < 3 && (
                    <p className="image-candidate-count">조건에 맞는 후보 {imageCandidates.length}개를 찾았어요.</p>
                  )}
                  <div className="image-candidate-card-grid">
                  {imageCandidates.map((candidate) => (
                    <ImageCandidateCard
                      candidate={candidate}
                      key={`${candidate.productId}-${candidate.imageUrl}`}
                      selected={selectedCandidate?.imageUrl === candidate.imageUrl}
                      onSelect={(nextCandidate) => {
                        setSelectedCandidate(nextCandidate);
                        setDirectImageUrl('');
                        setValidatedDirectImageUrl(null);
                      }}
                    />
                  ))}
                  </div>
                </>
              )}

              {hasSearchedImages && !isSearchingImages && imageCandidates.length === 0 && !errorMessage && (
                <EmptyState
                  className="dashboard-empty-state product-create-image-empty"
                  description="직접 이미지 주소를 입력하거나 카테고리 기본 이미지를 사용할 수 있어요."
                  title="조건에 맞는 제품 이미지를 찾지 못했어요."
                />
              )}
            </div>
          </div>
        </section>

        <div className="product-create-actions">
          <div>
            <strong>제품 등록을 완료할까요?</strong>
            <span>입력한 수량만큼 보유 제품이 따로 만들어져서 각각 상태와 날짜를 관리할 수 있어요.</span>
          </div>
          <div className="product-create-actions__buttons">
            <button disabled={isSubmitting} type="submit">
              {isSubmitting ? '등록 중' : '제품 등록'}
            </button>
            <button type="button" onClick={() => navigate('/products')}>
              취소
            </button>
          </div>
        </div>
      </form>
    </main>
  );
}
