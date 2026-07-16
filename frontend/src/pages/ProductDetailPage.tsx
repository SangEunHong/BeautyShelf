import { FormEvent, useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Category, getCategories } from '../api/categoryApi';
import {
  addProductUnits,
  deleteProduct,
  deleteProductUnit,
  discardProductUnit,
  finishProductUnit,
  getProduct,
  openProductUnit,
  ProductDetail,
  ProductType,
  ProductUnit,
  updateProduct,
  updateProductUnit,
  UsageStatus,
} from '../api/productApi';
import {
  getImageCandidates,
  ProductImageCandidate,
  registerProductImageUrl,
  selectProductImage,
} from '../api/productImageApi';
import { ProductImage } from '../components/product/ProductImage';
import { ProductUnitCard } from '../components/product/ProductUnitCard';
import { Badge } from '../components/ui/Badge';
import { CustomSelect } from '../components/ui/CustomSelect';
import { EmptyState } from '../components/ui/EmptyState';
import { PageTitle } from '../components/ui/PageTitle';
import { StatusMessage } from '../components/ui/StatusMessage';
import { initialUsageStatusOptions, usageStatusLabels, usageStatusOptions } from '../constants/usageStatus';
import { formatDDay, formatDeadlineDate, resolveDeadlineBasis } from '../utils/deadline';

const productTypeLabels: Record<ProductType, string> = {
  NORMAL: '일반',
  SAMPLE: '샘플',
  EYE_PRODUCT: '아이제품',
};

type OptionalProductField = 'defaultPrice' | 'defaultStorageLocation';

const optionalFieldLabels: Record<OptionalProductField, string> = {
  defaultPrice: '기본 가격',
  defaultStorageLocation: '기본 보관 위치',
};

const productTypeOptions = Object.entries(productTypeLabels).map(([value, label]) => ({ label, value }));

type InitialUsageStatus = Extract<UsageStatus, 'UNOPENED' | 'IN_USE'>;

function flattenCategories(categories: Category[]) {
  return categories.flatMap((category) =>
    category.children.length > 0
      ? category.children.map((child) => ({ id: child.id, name: `${category.name} > ${child.name}` }))
      : [{ id: category.id, name: category.name }],
  );
}

function getDdayTone(dDay: number | null) {
  if (dDay === null) {
    return 'neutral';
  }
  if (dDay < 0) {
    return 'danger';
  }
  if (dDay <= 30) {
    return 'warning';
  }
  return 'success';
}

function getVisibleOptionalFields(product: ProductDetail): Record<OptionalProductField, boolean> {
  return {
    defaultPrice: product.defaultPrice !== null,
    defaultStorageLocation: Boolean(product.defaultStorageLocation),
  };
}

function shouldUseShadeName(categoryName: string | null | undefined) {
  return Boolean(categoryName?.startsWith('색조'));
}

function buildImageSearchText(product: ProductDetail) {
  return [product.brand, product.productName, product.shadeName]
    .filter((value): value is string => Boolean(value?.trim()))
    .map((value) => value.trim())
    .join(' ');
}

function pickDisplayUnit(units: ProductUnit[]) {
  const activeUnits = units.filter((unit) => unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE');
  const byRecommendedUseByDate = [...activeUnits].sort((left, right) =>
    left.recommendedUseByDate.localeCompare(right.recommendedUseByDate),
  );
  return byRecommendedUseByDate[0]
    ?? units[0]
    ?? null;
}

function getTodayDateString() {
  return new Date().toISOString().slice(0, 10);
}

export function ProductDetailPage() {
  const { productId } = useParams();
  const navigate = useNavigate();
  const id = Number(productId);
  const [categories, setCategories] = useState<Category[]>([]);
  const [product, setProduct] = useState<ProductDetail | null>(null);
  const [errorMessage, setErrorMessage] = useState('');
  const [message, setMessage] = useState('');
  const [newExpirationDate, setNewExpirationDate] = useState('');
  const [newUnitQuantity, setNewUnitQuantity] = useState(1);
  const [newUnitUsageStatus, setNewUnitUsageStatus] = useState<InitialUsageStatus>('UNOPENED');
  const [newUnitOpenedDate, setNewUnitOpenedDate] = useState('');
  const [isAddingUnits, setIsAddingUnits] = useState(false);
  const [isEditingProduct, setIsEditingProduct] = useState(false);
  const [visibleOptionalFields, setVisibleOptionalFields] = useState<Record<OptionalProductField, boolean>>({
    defaultPrice: false,
    defaultStorageLocation: false,
  });
  const [imageCandidates, setImageCandidates] = useState<ProductImageCandidate[]>([]);
  const [directImageUrl, setDirectImageUrl] = useState('');
  const [isSearchingImages, setIsSearchingImages] = useState(false);
  const [hasSearchedImages, setHasSearchedImages] = useState(false);
  const [lastImageSearchText, setLastImageSearchText] = useState('');
  const [selectedDisplayUnitId, setSelectedDisplayUnitId] = useState<number | null>(null);
  const categoryOptions = useMemo(() => flattenCategories(categories), [categories]);

  const loadProduct = useCallback(async () => {
    const productData = await getProduct(id);
    setProduct(productData);
    setVisibleOptionalFields(getVisibleOptionalFields(productData));
  }, [id]);

  useEffect(() => {
    Promise.all([getProduct(id), getCategories()])
      .then(([productData, categoryData]) => {
        setProduct(productData);
        setVisibleOptionalFields(getVisibleOptionalFields(productData));
        setCategories(categoryData);
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '제품 정보를 불러오지 못했습니다.');
      });
  }, [id]);

  useEffect(() => {
    if (!product) {
      setSelectedDisplayUnitId(null);
      return;
    }

    setSelectedDisplayUnitId((current) => {
      if (current && product.units.some((unit) => unit.id === current)) {
        return current;
      }
      return pickDisplayUnit(product.units)?.id ?? null;
    });
  }, [product]);

  async function handleProductSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!product || !isEditingProduct) {
      return;
    }

    const selectedCategoryName =
      categoryOptions.find((category) => category.id === product.categoryId)?.name ?? product.categoryName;
    const shouldSaveShadeName = shouldUseShadeName(selectedCategoryName);
    const displayUnit = product.units.find((unit) => unit.id === selectedDisplayUnitId) ?? pickDisplayUnit(product.units);

    setErrorMessage('');
    setMessage('');

    try {
      await updateProduct(product.id, {
        productType: product.productType,
        brand: product.brand,
        productName: product.productName,
        shadeName: shouldSaveShadeName ? product.shadeName : null,
        categoryId: product.categoryId,
        periodAfterOpeningMonths: product.periodAfterOpeningMonths,
        defaultPrice: visibleOptionalFields.defaultPrice ? product.defaultPrice : null,
        defaultStorageLocation: visibleOptionalFields.defaultStorageLocation ? product.defaultStorageLocation : null,
        memo: product.memo,
      });

      if (displayUnit) {
        await updateProductUnit(displayUnit.id, {
          expirationDate: displayUnit.expirationDate,
          usageStatus: displayUnit.usageStatus,
          storageLocation: displayUnit.storageLocation,
          memo: displayUnit.memo,
        });
      }

      await loadProduct();
      setIsEditingProduct(false);
      setMessage('제품 정보가 저장되었습니다.');
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '제품 정보를 저장하지 못했습니다.');
    }
  }

  async function handleDeleteProduct() {
    if (!product || !window.confirm('제품과 개별 제품을 모두 삭제할까요?')) {
      return;
    }

    await deleteProduct(product.id);
    navigate('/products');
  }

  async function handleAddUnit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!product) {
      return;
    }

    setErrorMessage('');
    setMessage('');
    setIsAddingUnits(true);

    try {
      await addProductUnits(product.id, {
        expirationDate: newExpirationDate,
        quantity: newUnitQuantity,
        usageStatus: newUnitUsageStatus,
        openedDate: newUnitUsageStatus === 'IN_USE' ? newUnitOpenedDate : null,
        storageLocation: product.defaultStorageLocation,
      });
      setNewExpirationDate('');
      setNewUnitQuantity(1);
      setNewUnitUsageStatus('UNOPENED');
      setNewUnitOpenedDate('');
      await loadProduct();
      setMessage(`${newUnitQuantity}개의 동일 상품이 추가되었습니다.`);
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '동일 상품을 추가하지 못했습니다.');
    } finally {
      setIsAddingUnits(false);
    }
  }

  async function handleUnitSave(unit: ProductUnit) {
    await updateProductUnit(unit.id, {
      expirationDate: unit.expirationDate,
      usageStatus: unit.usageStatus,
      storageLocation: unit.storageLocation,
      memo: unit.memo,
    });
    await loadProduct();
    setMessage('개별 제품 정보가 저장되었습니다.');
  }

  async function handleUnitStatusChange(unit: ProductUnit, nextStatus: UsageStatus) {
    if (unit.usageStatus === nextStatus) {
      return;
    }

    updateUnitField(unit.id, 'usageStatus', nextStatus);
    setErrorMessage('');
    setMessage('');

    try {
      if (nextStatus === 'IN_USE' && unit.usageStatus === 'UNOPENED') {
        await openProductUnit(unit.id);
      } else if (nextStatus === 'FINISHED' && (unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE')) {
        await finishProductUnit(unit.id);
      } else if (nextStatus === 'DISCARDED' && (unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE')) {
        await discardProductUnit(unit.id);
      } else {
        await updateProductUnit(unit.id, {
          expirationDate: unit.expirationDate,
          usageStatus: nextStatus,
          storageLocation: unit.storageLocation,
          memo: unit.memo,
        });
      }

      await loadProduct();
      setMessage('보유 제품 상태가 저장되었습니다.');
    } catch (error: unknown) {
      await loadProduct();
      setErrorMessage(error instanceof Error ? error.message : '보유 제품 상태를 저장하지 못했습니다.');
    }
  }

  async function handleUnitDelete(unitId: number) {
    if (!window.confirm('개별 제품을 삭제할까요?')) {
      return;
    }

    await deleteProductUnit(unitId);
    await loadProduct();
  }

  async function handleSearchImages() {
    if (!product) {
      return;
    }

    setErrorMessage('');
    setIsSearchingImages(true);
    setHasSearchedImages(true);
    setImageCandidates([]);
    setLastImageSearchText(buildImageSearchText(product));
    try {
      const candidates = await getImageCandidates(product.brand ?? '', product.productName, product.shadeName ?? '');
      setImageCandidates(candidates);
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '이미지 후보를 불러오지 못했습니다.');
    } finally {
      setIsSearchingImages(false);
    }
  }

  async function handleSelectImage(candidate: ProductImageCandidate) {
    if (!product) {
      return;
    }

    const updated = await selectProductImage(product.id, {
      imageUrl: candidate.imageUrl,
      sourceUrl: candidate.sourceUrl,
      productId: candidate.productId,
    });
    setProduct(updated);
    setMessage('대표 이미지가 저장되었습니다.');
  }

  async function handleDirectImageSave() {
    if (!product || !directImageUrl) {
      return;
    }

    const updated = await registerProductImageUrl(product.id, { imageUrl: directImageUrl });
    setProduct(updated);
    setDirectImageUrl('');
    setMessage('직접 입력한 이미지 URL이 저장되었습니다.');
  }

  function updateProductField<K extends keyof ProductDetail>(key: K, value: ProductDetail[K]) {
    setProduct((current) => (current ? { ...current, [key]: value } : current));
  }

  function startProductEdit() {
    if (!product) {
      return;
    }
    setVisibleOptionalFields(getVisibleOptionalFields(product));
    setIsEditingProduct(true);
  }

  async function cancelProductEdit() {
    setIsEditingProduct(false);
    setErrorMessage('');
    setMessage('');
    await loadProduct();
  }

  function showOptionalField(field: OptionalProductField) {
    setVisibleOptionalFields((current) => ({ ...current, [field]: true }));
  }

  function hideOptionalField(field: OptionalProductField) {
    setVisibleOptionalFields((current) => ({ ...current, [field]: false }));

    if (field === 'defaultPrice') {
      updateProductField('defaultPrice', null);
    }
    if (field === 'defaultStorageLocation') {
      updateProductField('defaultStorageLocation', null);
    }
  }

  function updateUnitField<K extends keyof ProductUnit>(unitId: number, key: K, value: ProductUnit[K]) {
    setProduct((current) =>
      current
        ? {
            ...current,
            units: current.units.map((unit) => (unit.id === unitId ? { ...unit, [key]: value } : unit)),
          }
        : current,
    );
  }

  if (errorMessage && !product) {
    return (
      <main className="page page--product-detail prototype-app-page">
        <StatusMessage tone="error">{errorMessage}</StatusMessage>
        <Link to="/products">목록으로</Link>
      </main>
    );
  }

  if (!product) {
    return (
      <main className="page page--product-detail prototype-app-page">
        <StatusMessage>제품 정보를 불러오는 중입니다.</StatusMessage>
      </main>
    );
  }

  const selectedCategoryName =
    categoryOptions.find((category) => category.id === product.categoryId)?.name ?? product.categoryName;
  const showShadeNameField = shouldUseShadeName(selectedCategoryName);
  const displayUnit = product.units.find((unit) => unit.id === selectedDisplayUnitId) ?? pickDisplayUnit(product.units);
  const displayDeadline = displayUnit ? resolveDeadlineBasis(displayUnit) : null;

  return (
    <main className="page page--product-detail prototype-app-page">
      <PageTitle
        className="prototype-page-title prototype-page-title--detail"
        actions={
          <Link className="button-link" to="/products">
            목록
          </Link>
        }
        description="제품 정보와 실제 보유 중인 제품을 나누어 관리합니다. 같은 제품도 유통기한과 개봉일을 따로 기록할 수 있어요."
        eyebrow="Product Detail"
        title={product.productName}
      />

      {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}
      {message && <StatusMessage tone="success">{message}</StatusMessage>}

      <section className="product-detail-hero product-detail-hero--prototype">
        <form className="product-detail-info-card product-detail-info-card--product product-detail-combined-card" onSubmit={handleProductSubmit}>
          <div className="product-detail-combined-card__visual">
            <ProductImage alt={product.productName} imageUrl={product.imageUrl} />
            <div className="product-detail-visual-card__caption">
              <strong>{product.brand ?? 'BeautyShelf'}</strong>
              <span>{product.shadeName ? `${product.categoryName} · ${product.shadeName}` : product.categoryName}</span>
            </div>
          </div>

          <div className="product-detail-combined-card__content">
            <div className="section-title-row">
              <div>
                <p className="product-detail-section-kicker">Product</p>
                <h2>제품 공통 정보</h2>
                <p>브랜드, 제품명, 카테고리처럼 같은 제품이 공유하는 정보입니다.</p>
              </div>
              <div className="action-row product-detail-action-row">
                {!isEditingProduct && (
                  <button type="button" onClick={startProductEdit}>
                    수정
                  </button>
                )}
                {isEditingProduct && (
                  <>
                    <button type="submit">저장</button>
                    <button type="button" onClick={cancelProductEdit}>
                      취소
                    </button>
                  </>
                )}
                <button className="danger" type="button" onClick={handleDeleteProduct}>
                  제품 삭제
                </button>
              </div>
            </div>

            <div className="summary-strip">
              <span>보유 {product.totalUnitCount}개</span>
              <span>미개봉 {product.unopenedUnitCount}개</span>
              {displayDeadline && (
                <span>{displayDeadline.label} {formatDeadlineDate(displayDeadline.targetDate)}</span>
              )}
              {displayDeadline && (
                <Badge tone={getDdayTone(displayUnit?.dDay ?? null)}>{formatDDay(displayDeadline.targetDate)}</Badge>
              )}
              {displayUnit && <Badge tone="lavender">현재 제품 #{product.units.findIndex((unit) => unit.id === displayUnit.id) + 1}</Badge>}
              {product.multipleOwned && <Badge tone="blush">복수 보유</Badge>}
              {product.repurchase && <Badge tone="warning">재구매</Badge>}
            </div>

            <div className="form-grid">
              <CustomSelect
                disabled={!isEditingProduct}
                label="타입"
                options={productTypeOptions}
                value={product.productType}
                onChange={(nextValue) => updateProductField('productType', nextValue as ProductType)}
              />
              <label>
                브랜드
                <input
                  disabled={!isEditingProduct}
                  value={product.brand ?? ''}
                  onChange={(event) => updateProductField('brand', event.target.value || null)}
                />
              </label>
              <label>
                제품명
                <input
                  disabled={!isEditingProduct}
                  required
                  value={product.productName}
                  onChange={(event) => updateProductField('productName', event.target.value)}
                />
              </label>
              <CustomSelect
                disabled={!isEditingProduct}
                label="카테고리"
                options={categoryOptions.map((category) => ({ label: category.name, value: String(category.id) }))}
                value={String(product.categoryId)}
                onChange={(nextValue) => updateProductField('categoryId', Number(nextValue))}
              />
              {showShadeNameField && (
                <label>
                  색상/호수
                  <input
                    disabled={!isEditingProduct}
                    value={product.shadeName ?? ''}
                    onChange={(event) => updateProductField('shadeName', event.target.value || null)}
                  />
                </label>
              )}
              {displayUnit && (
                <CustomSelect
                  disabled={!isEditingProduct}
                  label="상태"
                  options={usageStatusOptions}
                  value={displayUnit.usageStatus}
                  onChange={(nextValue) => updateUnitField(displayUnit.id, 'usageStatus', nextValue as UsageStatus)}
                />
              )}
              <label>
                개봉 후 사용기한개월
                <input
                  disabled={!isEditingProduct}
                  min={0}
                  type="number"
                  value={product.periodAfterOpeningMonths ?? ''}
                  onChange={(event) =>
                    updateProductField(
                      'periodAfterOpeningMonths',
                      event.target.value ? Number(event.target.value) : null,
                    )
                  }
                />
              </label>
            </div>

            <div className="optional-field-panel product-detail-optional-panel product-detail-optional-panel--compact">
              <div className="optional-field-panel__header">
                <p className="product-create-section-kicker">Optional</p>
                {isEditingProduct && (
                  <div className="optional-field-panel__chips">
                    {(Object.keys(optionalFieldLabels) as OptionalProductField[])
                      .filter((field) => !visibleOptionalFields[field])
                      .map((field) => (
                        <button key={field} type="button" onClick={() => showOptionalField(field)}>
                          + {optionalFieldLabels[field]}
                        </button>
                      ))}
                  </div>
                )}
              </div>

              {!Object.values(visibleOptionalFields).some(Boolean) && (
                <p className="product-detail-optional-empty">
                  {isEditingProduct ? '기본 가격이나 기본 보관 위치가 필요하면 추가해 주세요.' : '등록된 선택 정보가 없습니다.'}
                </p>
              )}

              {visibleOptionalFields.defaultPrice && (
                <label className="optional-field">
                  <span>
                    기본 가격
                    {isEditingProduct && (
                      <button type="button" onClick={() => hideOptionalField('defaultPrice')}>
                        삭제
                      </button>
                    )}
                  </span>
                  <input
                    disabled={!isEditingProduct}
                    min={0}
                    placeholder="예: 18000"
                    type="number"
                    value={product.defaultPrice ?? ''}
                    onChange={(event) => updateProductField('defaultPrice', event.target.value ? Number(event.target.value) : null)}
                  />
                </label>
              )}

              {visibleOptionalFields.defaultStorageLocation && (
                <label className="optional-field">
                  <span>
                    기본 보관 위치
                    {isEditingProduct && (
                      <button type="button" onClick={() => hideOptionalField('defaultStorageLocation')}>
                        삭제
                      </button>
                    )}
                  </span>
                  <input
                    disabled={!isEditingProduct}
                    placeholder="예: 화장대 첫 번째 서랍"
                    value={product.defaultStorageLocation ?? ''}
                    onChange={(event) => updateProductField('defaultStorageLocation', event.target.value || null)}
                  />
                </label>
              )}
            </div>

            <label>
              메모
              <textarea
                disabled={!isEditingProduct}
                value={product.memo ?? ''}
                onChange={(event) => updateProductField('memo', event.target.value || null)}
              />
            </label>
          </div>
        </form>
      </section>

      <section className="product-detail-grid product-detail-grid--tools">
        <section className="product-detail-panel product-detail-panel--image">
          <div className="section-title-row">
            <div>
              <p className="product-detail-section-kicker">Image</p>
              <h2>대표 이미지</h2>
              <p>네이버 쇼핑 후보 또는 직접 이미지 URL을 대표 이미지로 저장합니다.</p>
            </div>
            <button disabled={isSearchingImages} type="button" onClick={handleSearchImages}>
              후보 검색
            </button>
          </div>

          {product.imageUrl ? (
            <div className="product-image-preview">
              <img alt={product.productName} src={product.imageUrl} />
              <div>
                <p>{product.imageSourceType === 'DIRECT' ? '직접 등록 이미지' : '네이버 쇼핑 후보 이미지'}</p>
                {product.imageSourceUrl && (
                  <a href={product.imageSourceUrl} rel="noreferrer" target="_blank">
                    출처 보기
                  </a>
                )}
              </div>
            </div>
          ) : (
            <p className="muted">대표 이미지가 아직 없습니다.</p>
          )}

          <div className="inline-form">
            <label>
              직접 이미지 URL
              <input value={directImageUrl} onChange={(event) => setDirectImageUrl(event.target.value)} />
            </label>
            <button disabled={!directImageUrl} type="button" onClick={handleDirectImageSave}>
              URL 저장
            </button>
          </div>

          {isSearchingImages && lastImageSearchText && (
            <div className="dashboard-empty-state product-detail-image-empty product-detail-image-searching">
              <h3>"{lastImageSearchText}" 이미지 검색중..</h3>
              <p>네이버 쇼핑에서 대표 이미지 후보를 찾고 있습니다.</p>
            </div>
          )}

          {!isSearchingImages && imageCandidates.length > 0 && (
            <div className="image-candidate-grid">
              {imageCandidates.map((candidate) => (
                <button
                  className="image-candidate"
                  key={`${candidate.productId}-${candidate.imageUrl}`}
                  type="button"
                  onClick={() => handleSelectImage(candidate)}
                >
                  <img alt={candidate.title} src={candidate.imageUrl} />
                  <span>{candidate.title}</span>
                  <small>점수 {candidate.score}</small>
                </button>
              ))}
            </div>
          )}

          {hasSearchedImages && !isSearchingImages && imageCandidates.length === 0 && !errorMessage && (
            <div className="dashboard-empty-state product-detail-image-empty">
              <h3>이미지 후보가 없습니다.</h3>
              <p>
                "{lastImageSearchText || '검색어 없음'}"로 검색했지만 후보가 없습니다. 외부 이미지 검색 연동 상태를
                확인하거나 검색어를 바꿔 다시 시도해 주세요.
              </p>
            </div>
          )}

          {false && hasSearchedImages && !isSearchingImages && imageCandidates.length === 0 && !errorMessage && (
            <EmptyState
              className="dashboard-empty-state product-detail-image-empty"
              description="외부 이미지 검색 연동 상태를 확인하거나, 검색어를 바꿔 다시 시도해 주세요."
              title="이미지 후보가 없습니다."
            />
          )}
        </section>

        <section className="product-detail-panel product-detail-panel--add-unit">
          <div className="section-title-row">
            <div>
              <p className="product-detail-section-kicker">Same Product</p>
              <h2>동일 상품 추가</h2>
              <p>같은 제품을 하나 더 보유하게 되었을 때 유통기한만 입력해 추가합니다. 등록일은 자동 저장됩니다.</p>
            </div>
          </div>

          <form className="inline-form" onSubmit={handleAddUnit}>
            <label>
              유통기한
              <input
                required
                type="date"
                value={newExpirationDate}
                onChange={(event) => setNewExpirationDate(event.target.value)}
              />
            </label>
            <label>
              개수
              <input
                max={50}
                min={1}
                required
                type="number"
                value={newUnitQuantity}
                onChange={(event) => {
                  const nextQuantity = Number(event.target.value);
                  setNewUnitQuantity(Number.isFinite(nextQuantity) ? Math.min(50, Math.max(1, nextQuantity)) : 1);
                }}
              />
            </label>
            <CustomSelect
              label="상태"
              options={initialUsageStatusOptions}
              value={newUnitUsageStatus}
              onChange={(nextValue) => {
                const nextStatus = nextValue as InitialUsageStatus;
                setNewUnitUsageStatus(nextStatus);
                setNewUnitOpenedDate(nextStatus === 'IN_USE' ? newUnitOpenedDate || getTodayDateString() : '');
              }}
            />
            {newUnitUsageStatus === 'IN_USE' && (
              <label>
                개봉일
                <input
                  required
                  type="date"
                  value={newUnitOpenedDate}
                  onChange={(event) => setNewUnitOpenedDate(event.target.value)}
                />
              </label>
            )}
            <button disabled={isAddingUnits} type="submit">
              {isAddingUnits ? '추가 중' : '동일 상품 추가'}
            </button>
          </form>
        </section>
      </section>

      <section className="product-detail-panel product-detail-panel--units">
        <div className="section-title-row">
          <div>
            <p className="product-detail-section-kicker">Owned Units</p>
            <h2>보유 제품 관리</h2>
            <p>같은 제품도 유통기한과 개봉일을 따로 관리해요.</p>
            <p className="product-detail-unit-count">
              보유 {product.totalUnitCount}개 / 미개봉 {product.unopenedUnitCount}개
            </p>
          </div>
        </div>

        {product.units.length === 0 ? (
          <EmptyState description="유통기한을 입력해 개별 제품을 추가해 주세요." title="등록된 보유 제품이 없습니다." />
        ) : (
          <div className="product-unit-card-grid">
            {product.units.map((unit, index) => (
              <ProductUnitCard
                isSelected={displayUnit?.id === unit.id}
                key={unit.id}
                unit={unit}
                unitNo={index + 1}
                onChange={updateUnitField}
                onCommit={handleUnitSave}
                onDelete={handleUnitDelete}
                onSelectDisplayUnit={setSelectedDisplayUnitId}
                onStatusChange={handleUnitStatusChange}
              />
            ))}
          </div>
        )}
      </section>
    </main>
  );
}
