import { ChangeEvent, FormEvent, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Category, getCategories } from '../api/categoryApi';
import { createProduct, getDuplicateCandidates, ProductCreateRequest, ProductDuplicateCandidate, ProductType, UsageStatus } from '../api/productApi';
import { analyzeProductImage } from '../api/productOcrApi';
import { ApiRequestError, getApiErrorMessage } from '../api/client';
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
import { Button } from '../components/ui/Button';
import '../styles/product-create.css';
import { StatusMessage } from '../components/ui/StatusMessage';
import { initialUsageStatusOptions } from '../constants/usageStatus';
import { useToast } from '../feedback/useToast';

type UnitGroupInput = {
  expirationDate: string;
  usageStatus: InitialUsageStatus;
  openedDate: string;
};

type InitialUsageStatus = Extract<UsageStatus, 'UNOPENED' | 'IN_USE'>;
type CreateStep = 1 | 2 | 3;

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

const createSteps = [
  { step: 1, label: '제품 정보' },
  { step: 2, label: '이미지' },
  { step: 3, label: '보유분' },
] as const;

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

function normalizeDuplicateValue(value: string) {
  return value.trim().toLowerCase().replace(/\s+/g, ' ');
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
  const { showToast } = useToast();
  const wizardRef = useRef<HTMLDivElement>(null);
  const [currentStep, setCurrentStep] = useState<CreateStep>(1);
  const [categories, setCategories] = useState<Category[]>([]);
  const [errorMessage, setErrorMessage] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isSearchingImages, setIsSearchingImages] = useState(false);
  const [productType, setProductType] = useState<ProductType>('NORMAL');
  const [brand, setBrand] = useState('');
  const [productName, setProductName] = useState('');
  const [shadeName, setShadeName] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [categoryParentId, setCategoryParentId] = useState('');
  const [periodAfterOpeningMonths, setPeriodAfterOpeningMonths] = useState('');
  const [defaultPrice, setDefaultPrice] = useState('');
  const [defaultStorageLocation, setDefaultStorageLocation] = useState('');
  const [visibleOptionalFields, setVisibleOptionalFields] = useState<Record<OptionalProductField, boolean>>({
    defaultPrice: false,
    defaultStorageLocation: false,
  });
  const [unitGroups, setUnitGroups] = useState<UnitGroupInput[]>([
    { expirationDate: '', usageStatus: 'UNOPENED', openedDate: '' },
  ]);
  const [imageCandidates, setImageCandidates] = useState<ProductImageCandidate[]>([]);
  const [selectedCandidate, setSelectedCandidate] = useState<ProductImageCandidate | null>(null);
  const [directImageUrl, setDirectImageUrl] = useState('');
  const [validatedDirectImageUrl, setValidatedDirectImageUrl] = useState<string | null>(null);
  const [hasSearchedImages, setHasSearchedImages] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<CreateFormErrors>({});
  const [isOcrPopoverOpen, setIsOcrPopoverOpen] = useState(false);
  const [ocrFile, setOcrFile] = useState<File | null>(null);
  const [ocrPreviewUrl, setOcrPreviewUrl] = useState<string | null>(null);
  const [isAnalyzingOcr, setIsAnalyzingOcr] = useState(false);
  const [ocrAnalysisMessage, setOcrAnalysisMessage] = useState('');
  const [ocrShadeCandidate, setOcrShadeCandidate] = useState<string | null>(null);
  const [ocrExpirationDate, setOcrExpirationDate] = useState<string | null>(null);
  const [ocrExpirationApplied, setOcrExpirationApplied] = useState(false);
  const [ocrExpirationAutoFilled, setOcrExpirationAutoFilled] = useState(false);
  const [duplicateCandidates, setDuplicateCandidates] = useState<ProductDuplicateCandidate[]>([]);
  const [duplicateCandidateKey, setDuplicateCandidateKey] = useState<string | null>(null);
  const [duplicateCheckKey, setDuplicateCheckKey] = useState<string | null>(null);
  const [isCheckingDuplicates, setIsCheckingDuplicates] = useState(false);
  const ocrTriggerRef = useRef<HTMLButtonElement>(null);
  const ocrPopoverRef = useRef<HTMLDivElement>(null);
  const ocrLibraryInputRef = useRef<HTMLInputElement>(null);
  const ocrCameraInputRef = useRef<HTMLInputElement>(null);
  const ocrFileInputRef = useRef<HTMLInputElement>(null);

  const categoryOptions = useMemo(() => flattenCategories(categories), [categories]);
  const categoryParentOptions = useMemo(() => categories.filter((category) => category.children.length > 0), [categories]);
  const categoryChildOptions = useMemo(
    () => categoryParentOptions.find((category) => String(category.id) === categoryParentId)?.children ?? [],
    [categoryParentId, categoryParentOptions],
  );
  const selectedCategoryName = useMemo(
    () => categoryOptions.find((category) => String(category.id) === categoryId)?.name ?? '',
    [categoryId, categoryOptions],
  );
  const requiresShadeName = useMemo(() => isColorMakeupCategory(selectedCategoryName), [selectedCategoryName]);

  useEffect(() => {
    getCategories()
      .then(setCategories)
      .catch((error: unknown) => setErrorMessage(getApiErrorMessage(error, '카테고리를 불러오지 못했습니다.')));
  }, []);

  useEffect(() => {
    if (!requiresShadeName) {
      setFieldErrors((current) => ({ ...current, shadeName: undefined }));
    }
  }, [requiresShadeName]);

  useEffect(() => {
    function handlePointerDown(event: PointerEvent) {
      const target = event.target as Node;
      if (!ocrTriggerRef.current?.contains(target) && !ocrPopoverRef.current?.contains(target)) {
        setIsOcrPopoverOpen(false);
      }
    }
    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') setIsOcrPopoverOpen(false);
    }
    document.addEventListener('pointerdown', handlePointerDown);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, []);

  useEffect(() => {
    return () => {
      if (ocrPreviewUrl) URL.revokeObjectURL(ocrPreviewUrl);
    };
  }, [ocrPreviewUrl]);

  useEffect(() => {
    if (currentStep !== 3 || !ocrExpirationDate || ocrExpirationApplied) return;

    setOcrExpirationApplied(true);
    if (!unitGroups[0] || unitGroups[0].expirationDate.trim()) return;

    setUnitGroups((current) => current.map((group, index) => index === 0
      ? { ...group, expirationDate: ocrExpirationDate }
      : group));
    setOcrExpirationAutoFilled(true);
  }, [currentStep, ocrExpirationApplied, ocrExpirationDate, unitGroups]);

  function handleUnitGroupChange(index: number, nextValue: Partial<UnitGroupInput>) {
    if (index === 0 && Object.prototype.hasOwnProperty.call(nextValue, 'expirationDate')) {
      setOcrExpirationAutoFilled(false);
    }
    setUnitGroups((current) => {
      return current.map((group, groupIndex) =>
        groupIndex === index
          ? normalizeUnitGroup({
              ...group,
              ...nextValue,
            })
          : group,
      );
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
    setUnitGroups((current) => [
      ...current,
      { expirationDate: '', usageStatus: 'UNOPENED' as InitialUsageStatus, openedDate: '' },
    ]);
  }

  function removeUnitGroup(index: number) {
    setUnitGroups((current) => (
      current.length === 1 ? current : current.filter((_, groupIndex) => groupIndex !== index)
    ));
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

  function getProductInfoErrors() {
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

    return nextErrors;
  }

  function getDuplicateKey() {
    return [brand, productName, shadeName].map(normalizeDuplicateValue).join('|');
  }

  function resetDuplicateCheck() {
    setDuplicateCandidates([]);
    setDuplicateCandidateKey(null);
    setDuplicateCheckKey(null);
  }

  function getUnitGroupErrors() {
    const nextErrors: CreateFormErrors = {};

    if (unitGroups.some((group) => !group.expirationDate)) {
      nextErrors.unitGroups = '유통기한을 입력해 주세요.';
    }
    if (unitGroups.some((group) => group.usageStatus === 'IN_USE' && !group.openedDate)) {
      nextErrors.unitGroups = '사용중으로 등록하려면 개봉일을 입력해 주세요.';
    }

    return nextErrors;
  }

  function validateForm() {
    const nextErrors = {
      ...getProductInfoErrors(),
      ...getUnitGroupErrors(),
    };

    setFieldErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  }

  function moveToStep(nextStep: CreateStep) {
    setCurrentStep(nextStep);
    setErrorMessage('');
    wizardRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  async function handleNextStep() {
    if (currentStep === 1) {
      const nextErrors = getProductInfoErrors();
      setFieldErrors((current) => ({ ...current, ...nextErrors }));
      if (Object.keys(nextErrors).length > 0) {
        setErrorMessage('필수 제품 정보를 확인해 주세요.');
        wizardRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        return;
      }
      const duplicateKey = getDuplicateKey();
      if (duplicateCandidateKey === duplicateKey && duplicateCandidates.length > 0) {
        return;
      }
      if (duplicateCheckKey !== duplicateKey) {
        setIsCheckingDuplicates(true);
        try {
          const candidates = await getDuplicateCandidates({
            brand: brand.trim() || null,
            productName: productName.trim(),
            shadeName: shadeName.trim() || null,
          });
          setDuplicateCandidates(candidates);
          setDuplicateCandidateKey(candidates.length > 0 ? duplicateKey : null);
          setDuplicateCheckKey(duplicateKey);
          if (candidates.length > 0) return;
        } catch {
          // 중복 확인은 보조 경고이므로 조회 실패 시 기존 등록 흐름을 막지 않습니다.
          setDuplicateCandidates([]);
          setDuplicateCandidateKey(null);
          setDuplicateCheckKey(duplicateKey);
        } finally {
          setIsCheckingDuplicates(false);
        }
      }
      moveToStep(2);
      return;
    }

    if (currentStep === 2) {
      const normalizedDirectImageUrl = directImageUrl.trim();
      if (normalizedDirectImageUrl && validatedDirectImageUrl !== normalizedDirectImageUrl) {
        setErrorMessage('직접 입력한 이미지 주소를 먼저 확인해 주세요.');
        wizardRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        return;
      }
      moveToStep(3);
    }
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

  function handleOcrFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;

    if (file.size > 10 * 1024 * 1024) {
      setErrorMessage('10MB 이하의 이미지를 선택해주세요.');
      return;
    }
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      setErrorMessage('JPG, PNG, WEBP 이미지를 사용해주세요.');
      return;
    }

    setErrorMessage('');
    setOcrAnalysisMessage('');
    setOcrShadeCandidate(null);
    setOcrExpirationDate(null);
    setOcrFile(file);
    setOcrPreviewUrl(URL.createObjectURL(file));
    setIsOcrPopoverOpen(false);
  }

  function handleAnalyzeOcr() {
    if (!ocrFile || isAnalyzingOcr) return;

    setIsAnalyzingOcr(true);
    setOcrAnalysisMessage('사진에서 필요한 정보를 추출하는 중입니다...');
    analyzeProductImage(ocrFile)
      .then((result) => {
        const detected = result.detectedFields;
        let appliedCount = 0;
        const isEmpty = (value: string) => !value.trim();

        if (detected.brand?.value && isEmpty(brand)) {
          setBrand(detected.brand.value);
          appliedCount += 1;
        }
        if (detected.productName?.value && isEmpty(productName)) {
          setProductName(detected.productName.value);
          appliedCount += 1;
        }
        if (detected.periodAfterOpeningMonths?.value && isEmpty(periodAfterOpeningMonths)) {
          setPeriodAfterOpeningMonths(detected.periodAfterOpeningMonths.value);
          appliedCount += 1;
        }
        if (detected.shadeName?.value) {
          if (requiresShadeName && isEmpty(shadeName)) {
            setShadeName(detected.shadeName.value);
            appliedCount += 1;
          } else if (!categoryId) {
            setOcrShadeCandidate(detected.shadeName.value);
          }
        }
        setOcrExpirationDate(detected.expirationDate?.value || null);

        if (result.detectedCount === 0) {
          setOcrAnalysisMessage('사진에서 입력 가능한 제품 정보를 찾지 못했어요. 글자가 선명하게 보이도록 다시 촬영하거나 직접 입력해주세요.');
        } else if (appliedCount > 0) {
          setOcrAnalysisMessage(`사진에서 ${result.detectedCount}개의 정보를 찾았고, ${appliedCount}개의 빈 항목을 자동으로 채웠습니다. 내용이 정확한지 확인해주세요.`);
        } else {
          setOcrAnalysisMessage('사진에서 정보를 찾았지만 이미 입력된 항목은 변경하지 않았습니다.');
        }
      })
      .catch((error: unknown) => {
        const ocrLimitMessages: Record<string, string> = {
          OCR_RATE_LIMIT_EXCEEDED: '사진 자동입력을 너무 자주 사용하고 있습니다. 잠시 후 다시 시도해주세요.',
          OCR_DAILY_LIMIT_EXCEEDED: '오늘 사용할 수 있는 사진 자동입력 횟수를 모두 사용했습니다. 직접 입력하거나 내일 다시 이용해주세요.',
          OCR_GLOBAL_DAILY_LIMIT_EXCEEDED: '현재 사진 자동입력 사용량이 많습니다. 잠시 후 다시 이용해주세요.',
          OCR_GLOBAL_MONTHLY_LIMIT_EXCEEDED: '이번 달 사진 자동입력 사용량이 모두 소진되었습니다. 직접 입력하거나 다음 달 다시 이용해주세요.',
        };
        const code = error instanceof ApiRequestError ? error.code : '';
        setOcrAnalysisMessage(ocrLimitMessages[code] ?? getApiErrorMessage(error, '사진 정보를 분석하지 못했습니다. 다른 사진으로 다시 시도하거나 직접 입력해주세요.'));
      })
      .finally(() => setIsAnalyzingOcr(false));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage('');

    if (!validateForm()) {
      setErrorMessage('필수 정보를 확인해 주세요.');
      if (Object.keys(getProductInfoErrors()).length > 0) {
        setCurrentStep(1);
      }
      wizardRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
      return;
    }

    const normalizedDirectImageUrl = directImageUrl.trim();
    if (normalizedDirectImageUrl && validatedDirectImageUrl !== normalizedDirectImageUrl) {
      setErrorMessage('직접 입력한 이미지 주소를 먼저 확인해 주세요.');
      return;
    }

    setIsSubmitting(true);

    const expandedUnits = unitGroups.map((group) => ({
      expirationDate: group.expirationDate,
      usageStatus: group.usageStatus,
      openedDate: group.usageStatus === 'IN_USE' ? group.openedDate : null,
      storageLocation:
        visibleOptionalFields.defaultStorageLocation && defaultStorageLocation ? defaultStorageLocation : null,
    }));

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
      memo: null,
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

      showToast('제품이 등록되었습니다.');
      navigate(`/products/${created.id}`);
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '제품을 등록하지 못했습니다.');
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="page create-page">
      <header className="create-page__heading">
        <h1>제품 등록</h1>
        <p>제품 정보와 이미지를 확인하고, 실제 보유한 제품의 기한을 기록하세요.</p>
      </header>
      <div className="create-page__wizard" ref={wizardRef}>
        <nav className="create-page__sections" aria-label="제품 등록 진행 단계">
          <ol>
            {createSteps.map(({ step, label }) => {
              const state = step === currentStep ? 'current' : step < currentStep ? 'complete' : 'upcoming';
              return (
                <li className={`create-page__step create-page__step--${state}`} key={step} aria-current={state === 'current' ? 'step' : undefined}>
                  <span className="create-page__step-number" aria-hidden="true">{state === 'complete' ? '✓' : step}</span>
                  <span className="create-page__step-copy"><small>STEP {step}</small><strong>{label}</strong></span>
                </li>
              );
            })}
          </ol>
        </nav>

        {errorMessage && <StatusMessage tone="error">{errorMessage}</StatusMessage>}

        <form className="product-create-form" onSubmit={handleSubmit}>
          <div className="product-create-step" data-step="1" hidden={currentStep !== 1}>
              <section className="product-create-card product-create-card--common" id="create-info" aria-labelledby="create-info-title">
          <div className="section-title-row">
            <div>
              <h2 id="create-info-title"><span className="create-page__number">1</span>제품 정보 입력</h2>
              <p>브랜드, 제품명, 색상처럼 같은 제품이 공유하는 정보를 입력해요.</p>
            </div>
          </div>

          <div className="form-grid">
            <div className="create-page__field">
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
            </div>
            <div className="create-page__field">
            <CustomSelect
              className="product-create-select product-create-category-select"
              label="대분류 *"
              options={categoryParentOptions.map((category) => ({ label: category.name, value: String(category.id) }))}
              placeholder="선택"
              placement="bottom"
              value={categoryParentId}
              onChange={(nextValue) => {
                setCategoryParentId(nextValue);
                setCategoryId('');
                setFieldErrors((current) => ({
                  ...current,
                  categoryId: undefined,
                }));
              }}
            />
            {fieldErrors.categoryId && <p className="field-error">{fieldErrors.categoryId}</p>}
            </div>
            <div className="create-page__field">
              <CustomSelect
                className="product-create-select product-create-category-select"
                disabled={!categoryParentId}
                label="소분류 *"
                options={categoryChildOptions.map((category) => ({ label: category.name, value: String(category.id) }))}
                placeholder={categoryParentId ? '선택' : '대분류를 먼저 선택'}
                placement="bottom"
                value={categoryId}
                onChange={(nextValue) => {
                  const nextCategoryName = `${categoryParentOptions.find((category) => String(category.id) === categoryParentId)?.name ?? ''} > ${categoryChildOptions.find((category) => String(category.id) === nextValue)?.name ?? ''}`;
                  setCategoryId(nextValue);
                  if (isColorMakeupCategory(nextCategoryName) && !shadeName.trim() && ocrShadeCandidate) {
                    setShadeName(ocrShadeCandidate);
                    setOcrShadeCandidate(null);
                  }
                  setFieldErrors((current) => ({
                    ...current,
                    categoryId: undefined,
                    shadeName: isColorMakeupCategory(nextCategoryName) ? current.shadeName : undefined,
                  }));
                }}
              />
            </div>
            <label>
              브랜드 *
              <input
                value={brand}
                onChange={(event) => {
                  setBrand(event.target.value);
                  resetDuplicateCheck();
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
                  resetDuplicateCheck();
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
                  resetDuplicateCheck();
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

          <div className="product-create-ocr" ref={ocrPopoverRef} data-ocr-expiration-date={ocrExpirationDate ?? undefined}>
            <div className="product-create-ocr__intro">
              <div>
                <strong>사진으로 자동 입력</strong>
                <p>제품 상자 뒷면의 정보를 인식해 입력 가능한 항목을 자동으로 채워드립니다.</p>
                <p>자동입력은 100% 정확하지 않으니 한 번 더 확인해주세요!</p>
              </div>
              <div className="product-create-ocr__trigger-wrap">
                <button
                  ref={ocrTriggerRef}
                  type="button"
                  className="product-create-ocr__trigger"
                  aria-expanded={isOcrPopoverOpen}
                  onClick={() => setIsOcrPopoverOpen((open) => !open)}
                >
                  📷 사진으로 자동 입력
                </button>
                {isOcrPopoverOpen && (
                  <div className="product-create-ocr__popover" role="menu">
                    <button type="button" className="product-create-ocr__option product-create-ocr__option--mobile" onClick={() => ocrLibraryInputRef.current?.click()}>
                      <span>사진 보관함</span><span aria-hidden="true">🖼️</span>
                    </button>
                    <button type="button" className="product-create-ocr__option product-create-ocr__option--mobile" onClick={() => ocrCameraInputRef.current?.click()}>
                      <span>사진 찍기</span><span aria-hidden="true">📷</span>
                    </button>
                    <button type="button" className="product-create-ocr__option product-create-ocr__option--desktop" onClick={() => ocrLibraryInputRef.current?.click()}>
                      <span>이미지 선택</span><span aria-hidden="true">🖼️</span>
                    </button>
                    <button type="button" className="product-create-ocr__option" onClick={() => ocrFileInputRef.current?.click()}>
                      <span>파일 선택</span><span aria-hidden="true">📁</span>
                    </button>
                  </div>
                )}
              </div>
            </div>

            <input ref={ocrLibraryInputRef} className="product-create-ocr__input" type="file" accept="image/*" onChange={handleOcrFileChange} />
            <input ref={ocrCameraInputRef} className="product-create-ocr__input" type="file" accept="image/*" capture="environment" onChange={handleOcrFileChange} />
            <input ref={ocrFileInputRef} className="product-create-ocr__input" type="file" accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp" onChange={handleOcrFileChange} />

            {ocrFile && ocrPreviewUrl && (
              <div className="product-create-ocr__preview">
                <img src={ocrPreviewUrl} alt="선택한 제품 상자 미리보기" />
                <div className="product-create-ocr__preview-copy">
                  <strong>{ocrFile.name}</strong>
                  <span>선택한 사진을 확인한 뒤 정보를 분석할 수 있어요.</span>
                </div>
                <div className="product-create-ocr__preview-actions">
                  <button type="button" className="product-create-ocr__secondary" onClick={() => setIsOcrPopoverOpen(true)}>다른 사진 선택</button>
                  <button type="button" className="product-create-ocr__primary" disabled={isAnalyzingOcr} onClick={handleAnalyzeOcr}>
                    {isAnalyzingOcr ? '사진에서 정보를 추출하는 중입니다...' : '자동으로 채우기'}
                  </button>
                </div>
              </div>
            )}
            {ocrAnalysisMessage && <p className="product-create-ocr__message" role="status">{ocrAnalysisMessage}</p>}
            {ocrShadeCandidate && !shadeName.trim() && !requiresShadeName && (
              <p className="product-create-ocr__message product-create-ocr__shade-message" role="status">
                사진에서 색상/호수 &apos;{ocrShadeCandidate}&apos;도 찾았습니다. 색조 카테고리를 선택하면 자동으로 입력됩니다.
              </p>
            )}
          </div>

          {duplicateCandidateKey === getDuplicateKey() && duplicateCandidates.length > 0 && (
            <section className="product-create-duplicate-panel" aria-labelledby="duplicate-candidates-title">
              <div className="product-create-duplicate-panel__heading">
                <div>
                  <h2 id="duplicate-candidates-title">비슷한 제품이 이미 등록되어 있어요.</h2>
                  <p>등록하려는 제품과 같은 제품인지 확인해주세요.</p>
                </div>
                <button type="button" className="product-create-duplicate-panel__close" onClick={() => { setDuplicateCandidates([]); setDuplicateCandidateKey(null); setDuplicateCheckKey(null); }} aria-label="중복 후보 닫기">×</button>
              </div>
              <div className="product-create-duplicate-list">
                {duplicateCandidates.map((candidate) => (
                  <article className="product-create-duplicate-card" key={candidate.id}>
                    <div className="product-create-duplicate-card__image">
                      {candidate.imageUrl ? <img src={candidate.imageUrl} alt="기존 제품" /> : <span>이미지 없음</span>}
                    </div>
                    <div className="product-create-duplicate-card__body">
                      <strong>{candidate.brand || '브랜드 미입력'}</strong>
                      <span>{candidate.productName}</span>
                      {candidate.shadeName && <small>{candidate.shadeName}</small>}
                      <small>현재 보유 {candidate.currentHeldCount}개</small>
                    </div>
                    <div className="product-create-duplicate-card__actions">
                      <Button size="sm" variant="secondary" type="button" onClick={() => navigate(`/products/${candidate.id}`)}>기존 제품 보기</Button>
                    </div>
                  </article>
                ))}
              </div>
              <div className="product-create-duplicate-panel__footer">
                <Button size="sm" type="button" onClick={() => { setDuplicateCheckKey(getDuplicateKey()); setDuplicateCandidates([]); moveToStep(2); }}>그래도 새로 등록</Button>
              </div>
            </section>
          )}

          <div className="create-page__optional-inline" aria-labelledby="create-optional-title">
            <div className="optional-field-panel">
            <div className="optional-field-panel__header">
              <div>
                <p className="product-create-section-kicker">Optional</p>
                <h2 id="create-optional-title">추가 정보</h2>
                <p>구매 가격이나 기본 보관 위치처럼 필요할 때만 남기고 싶은 정보를 추가해요.</p>
              </div>
              <div className="optional-field-panel__chips">
                {(Object.keys(optionalFieldLabels) as OptionalProductField[])
                  .filter((field) => !visibleOptionalFields[field])
                  .map((field) => (
                    <Button variant="secondary" size="sm" key={field} type="button" onClick={() => showOptionalField(field)}>
                      + {optionalFieldLabels[field]}
                    </Button>
                  ))}
              </div>
            </div>

            {visibleOptionalFields.defaultPrice && (
              <label className="optional-field">
                <span>
                  기본 가격
                  <Button size="sm" variant="ghost" type="button" onClick={() => hideOptionalField('defaultPrice')}>
                    삭제
                  </Button>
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
                  <Button size="sm" variant="ghost" type="button" onClick={() => hideOptionalField('defaultStorageLocation')}>
                    삭제
                  </Button>
                </span>
                <input
                  placeholder="예: 화장대 첫 번째 서랍"
                  value={defaultStorageLocation}
                  onChange={(event) => setDefaultStorageLocation(event.target.value)}
                />
              </label>
            )}
          </div>
          </div>

          <div className="product-create-actions product-create-actions--single">
            <div className="product-create-actions__buttons">
              <Button disabled={isCheckingDuplicates} type="button" onClick={() => void handleNextStep()}>{isCheckingDuplicates ? '확인 중...' : '다음'}</Button>
            </div>
          </div>
              </section>
          </div>

          <div className="product-create-step" data-step="2" hidden={currentStep !== 2}>
              <section className="product-create-card product-create-card--image" id="create-image" aria-labelledby="create-image-title">
          <div className="section-title-row">
            <div>
              <h2 id="create-image-title"><span className="create-page__number">2</span>대표 이미지 설정</h2>
              <p>외부 이미지 검색 서비스와 안전하게 연동하여 브랜드와 제품명 기준으로 후보를 가져옵니다.</p>
              <p>대표 이미지를 선택하지 않아도 카테고리에 맞는 기본 이미지가 표시돼요.</p>
            </div>
            <Button disabled={!productName || isSearchingImages} type="button" onClick={handleSearchImages}>
              {isSearchingImages ? '검색 중' : '후보 검색'}
            </Button>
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
                    <p className="image-candidate-count">조건에 맞는 이미지 후보를 찾았어요.</p>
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
                  description="자동 검색에서 적합한 이미지를 찾지 못했어요. 직접 이미지 주소를 입력해 주세요."
                  title="이미지 후보가 없어요"
                />
              )}
            </div>
          </div>

          <div className="product-create-actions">
            <div className="product-create-actions__buttons">
              <Button variant="secondary" type="button" onClick={() => moveToStep(1)}>이전</Button>
              <Button type="button" onClick={handleNextStep}>다음</Button>
            </div>
          </div>
              </section>
          </div>

          <div className="product-create-step" data-step="3" hidden={currentStep !== 3}>
              <section className="product-create-card product-create-card--units" id="create-units" aria-labelledby="create-units-title">
          <div className="section-title-row">
            <div>
              <h2 id="create-units-title"><span className="create-page__number">3</span>보유분 등록</h2>
              <p>이 제품의 첫 번째 보유분을 등록하세요. 유통기한 그룹 하나가 보유 제품 한 개로 생성됩니다.</p>
            </div>
          </div>

          <div className="product-create-unit-grid" aria-label="유통기한별 보유 제품">
            {unitGroups.map((group, index) => (
              <div className="product-create-unit-card product-create-unit-card--group" key={index}>
                <span>
                  <strong>{index + 1}</strong>
                  유통기한 그룹
                </span>
                <CustomSelect
                  className="product-create-select"
                  label="초기 상태 *"
                  options={initialUsageStatusOptions}
                  value={group.usageStatus}
                  onChange={(nextValue) =>
                    handleUnitGroupChange(index, { usageStatus: nextValue as InitialUsageStatus })
                  }
                />
                <label>
                  <span className="product-create-unit-expiration-label">
                    유통기한 *
                    {index === 0 && ocrExpirationAutoFilled && (
                      <span className="product-create-ocr-badge">사진 인식</span>
                    )}
                  </span>
                  <input
                    required
                    type="date"
                    value={group.expirationDate}
                    onChange={(event) => handleUnitGroupChange(index, { expirationDate: event.target.value })}
                  />
                  {index === 0 && ocrExpirationAutoFilled && (
                    <span className="product-create-ocr-helper">
                      사진에서 인식한 유통기한입니다. 포장에 적힌 날짜와 한 번 더 확인해주세요.
                    </span>
                  )}
                </label>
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
                  <Button variant="danger" size="sm" type="button" onClick={() => removeUnitGroup(index)}>
                    삭제
                  </Button>
                )}
              </div>
            ))}
          </div>
          {fieldErrors.unitGroups && <p className="field-error">{fieldErrors.unitGroups}</p>}

          <Button variant="secondary" className="product-create-add-group-button" type="button" onClick={addUnitGroup}>
            + 다른 유통기한 추가
          </Button>

          <div className="product-create-actions">
            <div className="product-create-actions__buttons">
              <Button variant="secondary" type="button" onClick={() => moveToStep(2)}>이전</Button>
              <Button disabled={isSubmitting} type="submit">{isSubmitting ? '등록 중' : '제품 등록'}</Button>
            </div>
          </div>
              </section>
          </div>
        </form>
      </div>
    </main>
  );
}
