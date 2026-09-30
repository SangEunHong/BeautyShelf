import { CSSProperties, FormEvent, useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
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
  selectFeaturedProductUnit,
  updateProductUnitUsageDeadline,
  UsageDeadlinePolicy,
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
import { DirectImageUrlInput } from '../components/product/DirectImageUrlInput';
import { ImageCandidateCard } from '../components/product/ImageCandidateCard';
import { ProductImage } from '../components/product/ProductImage';
import { ProductUnitCard } from '../components/product/ProductUnitCard';
import { DeadlineDecisionPanel } from '../components/notification/DeadlineDecisionPanel';
import { AppIcon } from '../components/ui/AppIcon';
import { Button } from '../components/ui/Button';
import { CustomSelect } from '../components/ui/CustomSelect';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import { initialUsageStatusOptions, usageStatusOptions } from '../constants/usageStatus';
import { useToast } from '../feedback/useToast';
import { formatDDay, formatDeadlineDate, getDdayTone } from '../utils/deadline';

import '../styles/product-detail.css';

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

function pickDisplayUnit(product: ProductDetail) {
  const featuredUnit = product.featuredProductUnitId === null
    ? undefined
    : product.units.find((unit) => unit.id === product.featuredProductUnitId
      && (unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE'));
  if (featuredUnit) return featuredUnit;
  const activeUnits = product.units.filter((unit) => unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE');
  const byRecommendedUseByDate = [...activeUnits].sort((left, right) =>
    left.recommendedUseByDate.localeCompare(right.recommendedUseByDate)
    || left.expirationDate.localeCompare(right.expirationDate)
    || left.id - right.id,
  );
  return byRecommendedUseByDate[0]
    ?? product.units[0]
    ?? null;
}

function getTodayDateString() {
  return new Date().toISOString().slice(0, 10);
}

function getDdayFromDate(date: string | null | undefined) {
  if (!date) return null;
  const target = new Date(`${date}T00:00:00`);
  if (Number.isNaN(target.getTime())) return null;

  const today = new Date();
  const startOfToday = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  return Math.round((target.getTime() - startOfToday.getTime()) / 86_400_000);
}

function getProductDetailTitle(brand: string | null, productName: string) {
  const normalizedBrand = brand?.trim() ?? '';
  const normalizedProductName = productName.trim();

  return normalizedBrand && normalizedBrand !== normalizedProductName
    ? `${normalizedBrand} ${normalizedProductName}`
    : normalizedProductName;
}

export function ProductDetailPage() {
  const { productId } = useParams();
  const [searchParams] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();
  const { showToast } = useToast();
  const id = Number(productId);
  const linkedUnitId = Number(searchParams.get('unitId'));
  const [categories, setCategories] = useState<Category[]>([]);
  const [product, setProduct] = useState<ProductDetail | null>(null);
  const [errorMessage, setErrorMessage] = useState('');
  const [message, setMessage] = useState('');
  const [newExpirationDate, setNewExpirationDate] = useState('');
  const [newUnitQuantity, setNewUnitQuantity] = useState(1);
  const [newUnitUsageStatus, setNewUnitUsageStatus] = useState<InitialUsageStatus>('UNOPENED');
  const [newUnitOpenedDate, setNewUnitOpenedDate] = useState('');
  const [countsAsRepurchase, setCountsAsRepurchase] = useState(false);
  const [isAddingUnits, setIsAddingUnits] = useState(false);
  const [isEditingProduct, setIsEditingProduct] = useState(false);
  const [visibleOptionalFields, setVisibleOptionalFields] = useState<Record<OptionalProductField, boolean>>({
    defaultPrice: false,
    defaultStorageLocation: false,
  });
  const [imageCandidates, setImageCandidates] = useState<ProductImageCandidate[]>([]);
  const [directImageUrl, setDirectImageUrl] = useState('');
  const [validatedDirectImageUrl, setValidatedDirectImageUrl] = useState<string | null>(null);
  const [isSearchingImages, setIsSearchingImages] = useState(false);
  const [hasSearchedImages, setHasSearchedImages] = useState(false);
  const [lastImageSearchText, setLastImageSearchText] = useState('');
  const [isImageModalOpen, setIsImageModalOpen] = useState(false);
  const [selectedImageCandidate, setSelectedImageCandidate] = useState<ProductImageCandidate | null>(null);
  const [imageModalError, setImageModalError] = useState('');
  const [isSavingImage, setIsSavingImage] = useState(false);
  const [selectedDisplayUnitId, setSelectedDisplayUnitId] = useState<number | null>(null);
  const [categoryParentId, setCategoryParentId] = useState('');
  const [isSelectingDisplayUnitId, setIsSelectingDisplayUnitId] = useState<number | null>(null);
  const [detailDeadlineView, setDetailDeadlineView] = useState<'afterOpen' | 'expiration'>('expiration');
  const [isDeadlineDecisionOpen, setIsDeadlineDecisionOpen] = useState(false);
  const [isDeadlineDecisionPending, setIsDeadlineDecisionPending] = useState(false);
  const [highlightedUnitId, setHighlightedUnitId] = useState<number | null>(null);
  const [ownedUnitsRowHeight, setOwnedUnitsRowHeight] = useState<number | null>(null);
  const imageModalTriggerRef = useRef<HTMLButtonElement>(null);
  const imageModalSearchRef = useRef<HTMLButtonElement>(null);
  const ownedUnitsGridRef = useRef<HTMLDivElement>(null);
  const sameProductAddRef = useRef<HTMLElement>(null);
  const categoryOptions = useMemo(() => flattenCategories(categories), [categories]);
  const categoryParentOptions = useMemo(() => categories.filter((category) => category.children.length > 0), [categories]);
  const categoryChildOptions = useMemo(
    () => categoryParentOptions.find((category) => String(category.id) === categoryParentId)?.children ?? [],
    [categoryParentId, categoryParentOptions],
  );

  const loadProduct = useCallback(async () => {
    const productData = await getProduct(id);
    setProduct(productData);
    setVisibleOptionalFields(getVisibleOptionalFields(productData));
  }, [id]);

  useLayoutEffect(() => {
    const grid = ownedUnitsGridRef.current;
    if (!grid) {
      setOwnedUnitsRowHeight(null);
      return;
    }

    const measureFirstRow = () => {
      const cards = Array.from(grid.children).filter((child): child is HTMLElement => child instanceof HTMLElement);
      if (cards.length === 0) {
        setOwnedUnitsRowHeight(null);
        return;
      }

      const firstRowTop = cards[0].offsetTop;
      const firstRowHeight = Math.ceil(Math.max(
        ...cards
          .filter((card) => Math.abs(card.offsetTop - firstRowTop) < 2)
          .map((card) => card.getBoundingClientRect().height),
      ));
      setOwnedUnitsRowHeight((current) => (current === firstRowHeight ? current : firstRowHeight));
    };

    const observer = new ResizeObserver(measureFirstRow);
    observer.observe(grid);
    Array.from(grid.children).forEach((card) => observer.observe(card));
    window.addEventListener('resize', measureFirstRow);
    measureFirstRow();

    return () => {
      observer.disconnect();
      window.removeEventListener('resize', measureFirstRow);
    };
  }, [product?.units]);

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

    setSelectedDisplayUnitId(pickDisplayUnit(product)?.id ?? null);
  }, [product]);

  useEffect(() => {
    const displayUnit = product?.units.find((unit) => unit.id === selectedDisplayUnitId)
      ?? (product ? pickDisplayUnit(product) : null);
    setDetailDeadlineView(
      displayUnit?.usageDeadlinePolicy === 'RECOMMENDED_DATE' && displayUnit.openedExpirationDate
        ? 'afterOpen'
        : 'expiration',
    );
  }, [product, selectedDisplayUnitId]);

  useEffect(() => {
    if (!product || !Number.isInteger(linkedUnitId) || linkedUnitId <= 0) {
      return undefined;
    }
    if (!product.units.some((unit) => unit.id === linkedUnitId)) {
      return undefined;
    }

    setSelectedDisplayUnitId(linkedUnitId);
    setHighlightedUnitId(linkedUnitId);
    const scrollTimer = window.setTimeout(() => {
      const target = document.getElementById(`unit-${linkedUnitId}`);
      target?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      target?.focus({ preventScroll: true });
    }, 80);
    const highlightTimer = window.setTimeout(() => setHighlightedUnitId(null), 2400);

    return () => {
      window.clearTimeout(scrollTimer);
      window.clearTimeout(highlightTimer);
    };
  }, [linkedUnitId, product]);

  useEffect(() => {
    if (location.hash !== '#same-product-add' || product?.id !== id) {
      return;
    }

    sameProductAddRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }, [id, location.hash, product?.id]);

  useEffect(() => {
    if (!isImageModalOpen) {
      return undefined;
    }

    const focusTimer = window.setTimeout(() => imageModalSearchRef.current?.focus(), 0);
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !isSavingImage) {
        setIsImageModalOpen(false);
        window.requestAnimationFrame(() => imageModalTriggerRef.current?.focus());
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isImageModalOpen, isSavingImage]);

  async function handleProductSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!product || !isEditingProduct) {
      return;
    }

    const selectedCategoryName =
      categoryOptions.find((category) => category.id === product.categoryId)?.name ?? product.categoryName;
    const shouldSaveShadeName = shouldUseShadeName(selectedCategoryName);
    const displayUnit = product.units.find((unit) => unit.id === selectedDisplayUnitId) ?? pickDisplayUnit(product);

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
      showToast('제품 정보가 수정되었습니다.');
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '제품 정보를 저장하지 못했습니다.');
    }
  }

  async function handleDeleteProduct() {
    if (!product || !window.confirm('제품과 개별 제품을 모두 삭제할까요?')) {
      return;
    }

    await deleteProduct(product.id);
    showToast('제품이 삭제되었습니다.');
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
        countsAsRepurchase,
      });
      setNewExpirationDate('');
      setNewUnitQuantity(1);
      setNewUnitUsageStatus('UNOPENED');
      setNewUnitOpenedDate('');
      setCountsAsRepurchase(false);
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

  async function handleSelectDisplayUnit(unitId: number) {
    if (!product || isSelectingDisplayUnitId !== null) return;

    setErrorMessage('');
    setMessage('');
    setIsSelectingDisplayUnitId(unitId);
    try {
      const updatedProduct = await selectFeaturedProductUnit(product.id, unitId);
      setProduct(updatedProduct);
      setVisibleOptionalFields(getVisibleOptionalFields(updatedProduct));
      setSelectedDisplayUnitId(unitId);
      showToast('상단에 표시할 보유 제품을 변경했습니다.');
    } catch {
      setErrorMessage('사용완료되었거나 폐기된 보유 제품은 상단에 표시할 수 없습니다.');
    } finally {
      setIsSelectingDisplayUnitId(null);
    }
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
      if (nextStatus === 'FINISHED') {
        showToast('사용완료 처리되었습니다.');
      } else if (nextStatus === 'DISCARDED') {
        showToast('폐기 처리되었습니다.');
      } else {
        setMessage('보유 제품 상태가 저장되었습니다.');
      }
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

    setImageModalError('');
    setIsSearchingImages(true);
    setHasSearchedImages(true);
    setImageCandidates([]);
    setLastImageSearchText(buildImageSearchText(product));
    try {
      const candidates = await getImageCandidates(product.brand ?? '', product.productName, product.shadeName ?? '');
      setImageCandidates(candidates);
    } catch (error: unknown) {
      setImageModalError(error instanceof Error ? error.message : '이미지 후보를 불러오지 못했습니다.');
    } finally {
      setIsSearchingImages(false);
    }
  }

  function openImageModal() {
    setSelectedImageCandidate(null);
    setDirectImageUrl('');
    setValidatedDirectImageUrl(null);
    setImageCandidates([]);
    setHasSearchedImages(false);
    setLastImageSearchText('');
    setImageModalError('');
    setIsImageModalOpen(true);
  }

  function closeImageModal() {
    if (isSavingImage) {
      return;
    }
    setIsImageModalOpen(false);
    window.requestAnimationFrame(() => imageModalTriggerRef.current?.focus());
  }

  function handleImageCandidateSelect(candidate: ProductImageCandidate) {
    setSelectedImageCandidate(candidate);
    setDirectImageUrl('');
    setValidatedDirectImageUrl(null);
  }

  async function handleImageSave() {
    if (!product) {
      return;
    }

    const imageUrl = directImageUrl.trim();
    if (!selectedImageCandidate && !imageUrl) {
      return;
    }

    if (!selectedImageCandidate && validatedDirectImageUrl !== imageUrl) {
      setImageModalError('직접 입력한 이미지 주소를 먼저 확인해 주세요.');
      return;
    }

    setIsSavingImage(true);
    setImageModalError('');
    try {
      const updated = selectedImageCandidate
        ? await selectProductImage(product.id, {
            imageUrl: selectedImageCandidate.imageUrl,
            sourceUrl: selectedImageCandidate.sourceUrl,
            productId: selectedImageCandidate.productId,
          })
        : await registerProductImageUrl(product.id, { imageUrl });
      setProduct(updated);
      setMessage('대표 이미지가 저장되었습니다.');
      setIsImageModalOpen(false);
      window.requestAnimationFrame(() => imageModalTriggerRef.current?.focus());
    } catch (error: unknown) {
      setImageModalError(error instanceof Error ? error.message : '대표 이미지를 저장하지 못했습니다.');
    } finally {
      setIsSavingImage(false);
    }
  }

  // The legacy panel remains mounted only as a non-visible compatibility surface.
  // Its controls share the modal's selection and save handlers until the page markup is retired.
  function handleSelectImage(candidate: ProductImageCandidate) {
    handleImageCandidateSelect(candidate);
  }

  function handleDirectImageSave() {
    void handleImageSave();
  }

  function updateProductField<K extends keyof ProductDetail>(key: K, value: ProductDetail[K]) {
    setProduct((current) => (current ? { ...current, [key]: value } : current));
  }

  function startProductEdit() {
    if (!product) {
      return;
    }
    setVisibleOptionalFields(getVisibleOptionalFields(product));
    const parent = categoryParentOptions.find((category) => category.children.some((child) => child.id === product.categoryId));
    setCategoryParentId(parent ? String(parent.id) : '');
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
      <main className="page detail-page">
        <StatusMessage tone="error">{errorMessage}</StatusMessage>
        <Link to="/products">목록으로</Link>
      </main>
    );
  }

  if (!product) {
    return (
      <main className="page detail-page">
        <StatusMessage>제품 정보를 불러오는 중입니다.</StatusMessage>
      </main>
    );
  }

  const selectedCategoryName =
    categoryOptions.find((category) => category.id === product.categoryId)?.name ?? product.categoryName;
  const showShadeNameField = shouldUseShadeName(selectedCategoryName);
  const displayUnit = product.units.find((unit) => unit.id === selectedDisplayUnitId) ?? pickDisplayUnit(product);
  const hasAdditionalInfo = product.defaultPrice !== null || Boolean(product.defaultStorageLocation?.trim());
  const hasOpenedDeadline = Boolean(displayUnit?.openedExpirationDate);
  const canToggleDetailDeadline = hasOpenedDeadline
    && Boolean(displayUnit?.expirationDate);
  const showAfterOpenDeadline = hasOpenedDeadline && detailDeadlineView === 'afterOpen';
  const detailDeadline = showAfterOpenDeadline ? displayUnit?.openedExpirationDate : displayUnit?.expirationDate;
  const detailDeadlineLabel = showAfterOpenDeadline ? '개봉 후 사용기한 만료일' : '유통기한';
  const detailDeadlineTone = getDdayTone(getDdayFromDate(detailDeadline));
  const canEditDeadlinePolicy = hasOpenedDeadline && Boolean(displayUnit?.expirationDate);

  function toggleDetailDeadline() {
    if (!canToggleDetailDeadline) return;
    setDetailDeadlineView((current) => current === 'afterOpen' ? 'expiration' : 'afterOpen');
  }

  async function handleDeadlinePolicyChange(policy: UsageDeadlinePolicy) {
    if (!displayUnit) return;

    setIsDeadlineDecisionPending(true);
    try {
      await updateProductUnitUsageDeadline(displayUnit.id, policy);
      await loadProduct();
    } finally {
      setIsDeadlineDecisionPending(false);
    }
  }

  return (
    <main className="page detail-page">
      <header className="detail-page__heading">
        <div>
          <Link className="detail-page__back" to="/products">‹ 내 화장품</Link>
          {product.brand?.trim() && <p className="detail-page__brand">{product.brand.trim()}</p>}
          <h1 title={getProductDetailTitle(product.brand, product.productName)}>{product.productName}</h1>
        </div>
        <div className="product-detail-page-actions">
          {isEditingProduct ? (
            <>
              <Button form="product-detail-edit-form" type="submit">저장</Button>
              <Button variant="secondary" onClick={cancelProductEdit}>취소</Button>
            </>
          ) : (
            <Button aria-label="제품 정보 수정" className="product-detail-page-actions__icon-button" title="수정" variant="secondary" onClick={startProductEdit}>
              <AppIcon name="edit" />
            </Button>
          )}
          <Button aria-label="제품 삭제" className="product-detail-page-actions__icon-button" title="삭제" variant="secondary" onClick={handleDeleteProduct}>
            <AppIcon name="trash" />
          </Button>
        </div>
      </header>

      {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}
      {message && <StatusMessage tone="success">{message}</StatusMessage>}

      <section className="product-detail-hero product-detail-hero--prototype">
        <form className={isEditingProduct ? 'product-detail-info-card product-detail-info-card--product product-detail-combined-card is-editing' : 'product-detail-info-card product-detail-info-card--product product-detail-combined-card'} id="product-detail-edit-form" onSubmit={handleProductSubmit}>
          {!isEditingProduct && (
            <div className="product-detail-combined-card__visual">
              <ProductImage alt={product.productName} imageUrl={product.imageUrl} placeholderVariant="detail" />
              <Button ref={imageModalTriggerRef} className="product-detail-image-edit-button" variant="secondary" type="button" onClick={openImageModal}>
                {product.imageUrl ? '대표 이미지 수정' : '대표 이미지 등록'}
              </Button>
            </div>
          )}

          <div className="product-detail-combined-card__content">
            <div className="section-title-row">
              <div>
                <p className="product-detail-section-kicker">Product</p>
                <h2>{isEditingProduct ? '제품 정보 수정' : '제품 정보'}</h2>
                <p>브랜드, 제품명, 카테고리처럼 같은 제품이 공유하는 정보입니다.</p>
              </div>
            </div>

            {isEditingProduct ? (
              <>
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
                label="대분류"
                options={categoryParentOptions.map((category) => ({ label: category.name, value: String(category.id) }))}
                value={categoryParentId}
                onChange={(nextValue) => { setCategoryParentId(nextValue); updateProductField('categoryId', 0); }}
              />
              <CustomSelect
                disabled={!isEditingProduct || !categoryParentId}
                label="소분류"
                options={categoryChildOptions.map((category) => ({ label: category.name, value: String(category.id) }))}
                placeholder={categoryParentId ? '선택' : '대분류를 먼저 선택'}
                value={categoryChildOptions.some((category) => category.id === product.categoryId) ? String(product.categoryId) : ''}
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
                        <Button key={field} type="button" onClick={() => showOptionalField(field)}>
                          + {optionalFieldLabels[field]}
                        </Button>
                      ))}
                  </div>
                )}
              </div>

              {visibleOptionalFields.defaultPrice && (
                <label className="optional-field">
                  <span>
                    기본 가격
                    {isEditingProduct && (
                      <Button type="button" onClick={() => hideOptionalField('defaultPrice')}>
                        삭제
                      </Button>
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
                      <Button type="button" onClick={() => hideOptionalField('defaultStorageLocation')}>
                        삭제
                      </Button>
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

              </>
            ) : (
              <>
                <dl className="product-detail-readonly-grid">
                  <div><dt>브랜드</dt><dd>{product.brand?.trim() || '등록되지 않음'}</dd></div>
                  <div><dt>제품명</dt><dd>{product.productName.trim()}</dd></div>
                  <div><dt>카테고리</dt><dd>{selectedCategoryName || '등록되지 않음'}</dd></div>
                  <div><dt>타입</dt><dd>{productTypeLabels[product.productType]}</dd></div>
                  <div><dt>색상/호수</dt><dd>{product.shadeName?.trim() || '등록되지 않음'}</dd></div>
                  <div><dt>개봉 후 사용기한</dt><dd>{product.periodAfterOpeningMonths ? `${product.periodAfterOpeningMonths}개월` : '등록되지 않음'}</dd></div>
                </dl>
                {hasAdditionalInfo && (
                  <section className="product-detail-additional-info" aria-labelledby="product-detail-additional-title">
                    <div className="product-detail-additional-info__heading">
                      <p className="product-detail-section-kicker">Additional</p>
                      <h3 id="product-detail-additional-title">추가 정보</h3>
                    </div>
                    <dl>
                      {product.defaultPrice !== null && <div><dt>기본 가격</dt><dd>{`${product.defaultPrice.toLocaleString()}원`}</dd></div>}
                      {product.defaultStorageLocation?.trim() && <div><dt>기본 보관 위치</dt><dd>{product.defaultStorageLocation.trim()}</dd></div>}
                    </dl>
                  </section>
                )}
                <div className="product-detail-summary-strip" aria-label="보유 수량">
                  <span className="product-detail-summary-strip__count">보유분 <strong>{product.totalUnitCount}개</strong></span>
                  <span className="product-detail-summary-strip__count">미개봉 <strong>{product.unopenedUnitCount}개</strong></span>
                </div>
              </>
            )}
          </div>
        </form>
      </section>

      {displayUnit && detailDeadline && (
        <div className={`product-detail-deadline-wrap product-detail-deadline-wrap--${detailDeadlineTone}`}>
          {canToggleDetailDeadline ? (
            <button
              aria-label={`${detailDeadlineLabel} ${formatDeadlineDate(detailDeadline)}. 다른 기한 보기`}
              className="product-detail-deadline product-detail-deadline--toggle"
              type="button"
              onClick={toggleDetailDeadline}
            >
              <span className="product-detail-deadline__label"><span aria-hidden="true">↔</span>{detailDeadlineLabel}</span>
              <strong className={`product-detail-deadline__date product-detail-deadline__date--${detailDeadlineTone}`}>
                {formatDeadlineDate(detailDeadline)}
              </strong>
              <span className={`product-detail-deadline__dday product-detail-deadline__dday--${detailDeadlineTone}`}>
                <span aria-hidden="true" className="product-detail-deadline__dday-dot" />
                {formatDDay(detailDeadline)}
              </span>
            </button>
          ) : (
            <div className="product-detail-deadline">
              <span className="product-detail-deadline__label">{detailDeadlineLabel}</span>
              <strong className={`product-detail-deadline__date product-detail-deadline__date--${detailDeadlineTone}`}>
                {formatDeadlineDate(detailDeadline)}
              </strong>
              <span className={`product-detail-deadline__dday product-detail-deadline__dday--${detailDeadlineTone}`}>
                <span aria-hidden="true" className="product-detail-deadline__dday-dot" />
                {formatDDay(detailDeadline)}
              </span>
            </div>
          )}
          {canEditDeadlinePolicy && (
            <Button
              aria-label="기본 기한 기준 수정"
              className="product-detail-deadline__edit-button"
              title="기본 기한 기준 수정"
              variant="secondary"
              type="button"
              onClick={() => setIsDeadlineDecisionOpen(true)}
            >
              <AppIcon name="edit" />
            </Button>
          )}
        </div>
      )}
      {displayUnit && isDeadlineDecisionOpen && (
        <div className="product-detail-deadline-decision">
          <DeadlineDecisionPanel
            defaultPolicy={displayUnit.usageDeadlinePolicy}
            expirationDate={displayUnit.expirationDate}
            isPending={isDeadlineDecisionPending}
            recommendedUseByDate={displayUnit.openedExpirationDate ?? displayUnit.recommendedUseByDate}
            onClose={() => setIsDeadlineDecisionOpen(false)}
            onConfirm={handleDeadlinePolicyChange}
          />
        </div>
      )}

      <section className="product-detail-panel product-detail-panel--units">
        <div className="section-title-row">
          <div>
            <p className="product-detail-section-kicker">Owned Units</p>
            <h2>보유 제품 관리</h2>
            <p>같은 제품도 유통기한과 개봉일을 따로 관리해요.</p>
          </div>
        </div>

        {product.units.length === 0 ? (
          <EmptyState description="유통기한을 입력해 개별 제품을 추가해 주세요." title="등록된 보유 제품이 없습니다." />
        ) : (
          <div
            className="owned-units-scroll"
            style={ownedUnitsRowHeight ? ({ '--owned-units-row-height': `${ownedUnitsRowHeight}px` } as CSSProperties) : undefined}
          >
            <div className="product-unit-card-grid" ref={ownedUnitsGridRef}>
              {product.units.map((unit, index) => (
                <ProductUnitCard
                  isHighlighted={highlightedUnitId === unit.id}
                  isSelected={displayUnit?.id === unit.id}
                  isSelectingDisplayUnit={isSelectingDisplayUnitId !== null}
                  key={unit.id}
                  unit={unit}
                  unitNo={index + 1}
                  onChange={updateUnitField}
                  onCommit={handleUnitSave}
                  onDelete={handleUnitDelete}
                  onSelectDisplayUnit={handleSelectDisplayUnit}
                  onStatusChange={handleUnitStatusChange}
                />
              ))}
            </div>
          </div>
        )}
      </section>

      <section className="product-detail-grid product-detail-grid--tools">
        <section className="product-detail-panel product-detail-panel--image product-detail-panel--image-legacy">
          <div className="section-title-row">
            <div>
              <p className="product-detail-section-kicker">Image</p>
              <h2>대표 이미지</h2>
              <p>카카오 이미지 후보 또는 직접 이미지 URL을 대표 이미지로 저장합니다.</p>
            </div>
            <Button disabled={isSearchingImages} type="button" onClick={handleSearchImages}>
              후보 검색
            </Button>
          </div>

          {product.imageUrl ? (
            <div className="product-image-preview">
              <img alt={product.productName} src={product.imageUrl} />
              <div>
                <p>{product.imageSourceType === 'DIRECT'
                  ? '직접 등록 이미지'
                  : product.imageSourceType === 'NAVER'
                    ? '네이버 쇼핑 후보 이미지'
                    : '카카오 이미지 후보'}</p>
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
            <Button disabled={!directImageUrl} type="button" onClick={handleDirectImageSave}>
              URL 저장
            </Button>
          </div>

          {isSearchingImages && lastImageSearchText && (
            <div className="dashboard-empty-state product-detail-image-empty product-detail-image-searching">
              <h3>"{lastImageSearchText}" 이미지 검색중..</h3>
              <p>카카오에서 대표 이미지 후보를 찾고 있습니다.</p>
            </div>
          )}

          {!isSearchingImages && imageCandidates.length > 0 && (
            <div className="image-candidate-grid">
              {imageCandidates.map((candidate) => (
                <ImageCandidateCard
                  candidate={candidate}
                  key={`${candidate.productId}-${candidate.imageUrl}`}
                  selected={selectedImageCandidate?.imageUrl === candidate.imageUrl}
                  onSelect={handleSelectImage}
                />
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

        </section>

        <section className="product-detail-panel product-detail-panel--add-unit" id="same-product-add" ref={sameProductAddRef}>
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
            <label className="same-product-repurchase-check">
              <input
                checked={countsAsRepurchase}
                type="checkbox"
                onChange={(event) => setCountsAsRepurchase(event.target.checked)}
              />
              <span>
                <strong>이번 제품은 별도로 다시 구매했어요</strong>
                <small>1+1, 사은품, 본품에 포함된 리필은 체크하지 않아요.</small>
              </span>
            </label>
            <Button disabled={isAddingUnits} type="submit">
              {isAddingUnits ? '추가 중' : '동일 상품 추가'}
            </Button>
          </form>
        </section>
      </section>

      {isImageModalOpen && (
        <div
          className="product-image-modal-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) {
              closeImageModal();
            }
          }}
        >
          <section
            aria-describedby="product-image-modal-description"
            aria-labelledby="product-image-modal-title"
            aria-modal="true"
            className="product-image-modal"
            role="dialog"
          >
            <div className="product-image-modal__header">
              <p className="product-detail-section-kicker">Product image</p>
              <h2 id="product-image-modal-title">{product.imageUrl ? '대표 이미지 수정' : '대표 이미지 등록'}</h2>
              <p id="product-image-modal-description">후보 이미지를 선택하거나 이미지 파일 자체의 주소를 확인한 뒤 저장해 주세요.</p>
            </div>

            <section className="product-image-modal__current" aria-label="현재 대표 이미지">
              <p>현재 대표 이미지</p>
              <ProductImage alt={`${product.productName} 대표 이미지`} imageUrl={product.imageUrl} />
            </section>

            <section className="product-image-modal__candidates" aria-labelledby="product-image-candidates-title">
              <div className="product-image-modal__section-heading">
                <div>
                  <h3 id="product-image-candidates-title">카카오 이미지 후보</h3>
                  <p>제품명과 브랜드를 기준으로 기존 검색어를 사용합니다.</p>
                </div>
                <Button ref={imageModalSearchRef} disabled={isSearchingImages || isSavingImage} size="sm" variant="secondary" onClick={handleSearchImages}>
                  {isSearchingImages ? '검색 중...' : '후보 검색'}
                </Button>
              </div>

              {isSearchingImages && <p className="product-image-modal__hint" aria-live="polite">"{lastImageSearchText}" 이미지 후보를 찾고 있습니다.</p>}
              {!isSearchingImages && imageCandidates.length > 0 && (
                <>
                  {imageCandidates.length < 3 && (
                    <p className="image-candidate-count">조건에 맞는 이미지 후보를 찾았어요.</p>
                  )}
                  <div className="image-candidate-grid product-image-modal__candidate-grid">
                  {imageCandidates.map((candidate) => (
                    <ImageCandidateCard
                      candidate={candidate}
                      key={`${candidate.productId}-${candidate.imageUrl}`}
                      selected={selectedImageCandidate?.imageUrl === candidate.imageUrl}
                      onSelect={handleImageCandidateSelect}
                    />
                  ))}
                  </div>
                </>
              )}
              {hasSearchedImages && !isSearchingImages && imageCandidates.length === 0 && !imageModalError && (
                <p className="product-image-modal__hint">자동 검색에서 적합한 이미지를 찾지 못했어요. 직접 이미지 주소를 입력해 주세요.</p>
              )}
            </section>

            <section className="product-image-modal__direct" aria-labelledby="product-image-url-title">
              <h3 id="product-image-url-title">직접 이미지 주소</h3>
              <DirectImageUrlInput
                disabled={isSavingImage}
                id="product-image-direct-url"
                value={directImageUrl}
                onChange={(nextValue) => {
                  setDirectImageUrl(nextValue);
                  setSelectedImageCandidate(null);
                  setValidatedDirectImageUrl(null);
                }}
                onValidationChange={setValidatedDirectImageUrl}
              />
            </section>
            {imageModalError && <StatusMessage aria-live="assertive" tone="error">{imageModalError}</StatusMessage>}

            <div className="product-image-modal__actions">
              <Button disabled={isSavingImage} variant="secondary" onClick={closeImageModal}>취소</Button>
              <Button disabled={isSavingImage || (!selectedImageCandidate && !validatedDirectImageUrl)} onClick={() => void handleImageSave()}>
                {isSavingImage ? '이미지 저장 중...' : '이미지 저장'}
              </Button>
            </div>
          </section>
        </div>
      )}
    </main>
  );
}
