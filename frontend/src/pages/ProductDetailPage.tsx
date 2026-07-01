import { FormEvent, useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Category, getCategories } from '../api/categoryApi';
import {
  addProductUnit,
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
} from '../api/productApi';
import {
  getImageCandidates,
  ProductImageCandidate,
  registerProductImageUrl,
  selectProductImage,
} from '../api/productImageApi';

const productTypeLabels: Record<ProductType, string> = {
  NORMAL: '일반',
  SAMPLE: '샘플',
  EYE_PRODUCT: '아이제품',
};

const usageStatusLabels = {
  UNOPENED: '미개봉',
  IN_USE: '사용중',
  FINISHED: '사용완료',
  DISCARDED: '폐기',
};

const dateStatusLabels = {
  SAFE: '여유',
  EXPIRING: '임박',
  EXPIRED: '만료',
};

function flattenCategories(categories: Category[]) {
  return categories.flatMap((category) =>
    category.children.length > 0
      ? category.children.map((child) => ({ id: child.id, name: `${category.name} > ${child.name}` }))
      : [{ id: category.id, name: category.name }],
  );
}

function formatDday(dDay: number) {
  if (dDay === 0) {
    return 'D-day';
  }
  return dDay > 0 ? `D-${dDay}` : `D+${Math.abs(dDay)}`;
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
  const [isEditingProduct, setIsEditingProduct] = useState(false);
  const [imageCandidates, setImageCandidates] = useState<ProductImageCandidate[]>([]);
  const [directImageUrl, setDirectImageUrl] = useState('');
  const [isSearchingImages, setIsSearchingImages] = useState(false);
  const categoryOptions = useMemo(() => flattenCategories(categories), [categories]);

  const loadProduct = useCallback(async () => {
    const productData = await getProduct(id);
    setProduct(productData);
  }, [id]);

  useEffect(() => {
    Promise.all([getProduct(id), getCategories()])
      .then(([productData, categoryData]) => {
        setProduct(productData);
        setCategories(categoryData);
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '제품 정보를 불러오지 못했습니다.');
      });
  }, [id]);

  async function handleProductSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!product || !isEditingProduct) {
      return;
    }

    setErrorMessage('');
    setMessage('');

    try {
      const updated = await updateProduct(product.id, {
        productType: product.productType,
        brand: product.brand,
        productName: product.productName,
        shadeName: product.shadeName,
        categoryId: product.categoryId,
        periodAfterOpeningMonths: product.periodAfterOpeningMonths,
        defaultPrice: product.defaultPrice,
        defaultStorageLocation: product.defaultStorageLocation,
        memo: product.memo,
      });
      setProduct(updated);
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

    try {
      await addProductUnit(product.id, {
        expirationDate: newExpirationDate,
        storageLocation: product.defaultStorageLocation,
      });
      setNewExpirationDate('');
      await loadProduct();
      setMessage('개별 제품이 추가되었습니다.');
    } catch (error: unknown) {
      setErrorMessage(error instanceof Error ? error.message : '개별 제품을 추가하지 못했습니다.');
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

  async function handleStatusAction(action: 'open' | 'finish' | 'discard', unitId: number) {
    if (action === 'open') {
      await openProductUnit(unitId);
      setMessage('개봉 처리되었습니다.');
    }
    if (action === 'finish') {
      await finishProductUnit(unitId);
      setMessage('사용완료 처리되었습니다.');
    }
    if (action === 'discard') {
      await discardProductUnit(unitId);
      setMessage('폐기 처리되었습니다.');
    }
    await loadProduct();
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
      <main className="page">
        <p className="status error">{errorMessage}</p>
        <Link to="/products">목록으로</Link>
      </main>
    );
  }

  if (!product) {
    return (
      <main className="page">
        <p className="status">제품 정보를 불러오는 중입니다.</p>
      </main>
    );
  }

  return (
    <main className="page">
      <section className="page-header">
        <div>
          <p className="eyebrow">Product Detail</p>
          <h1>{product.productName}</h1>
        </div>
        <div className="action-row">
          <Link className="button-link" to="/products">
            목록
          </Link>
          <button className="danger" type="button" onClick={handleDeleteProduct}>
            제품 삭제
          </button>
        </div>
      </section>

      {errorMessage && <p className="status error">{errorMessage}</p>}
      {message && <p className="status success">{message}</p>}

      <form className="panel-form" onSubmit={handleProductSubmit}>
        <div className="section-title-row">
          <h2>제품 정보</h2>
          <div className="action-row">
            {!isEditingProduct && (
              <button type="button" onClick={() => setIsEditingProduct(true)}>
                수정
              </button>
            )}
            {isEditingProduct && (
              <>
                <button type="submit">저장</button>
                <button type="button" onClick={() => setIsEditingProduct(false)}>
                  취소
                </button>
              </>
            )}
          </div>
        </div>

        <div className="summary-strip">
          <span>보유 {product.totalUnitCount}개</span>
          <span>미개봉 {product.unopenedUnitCount}개</span>
          <span>권장 사용일 {product.nearestRecommendedUseByDate ?? '-'}</span>
          <span>{product.nearestDDay === null ? '-' : formatDday(product.nearestDDay)}</span>
          {product.multipleOwned && <span>복수 보유</span>}
          {product.repurchase && <span>재구매</span>}
        </div>

        <div className="form-grid">
          <label>
            타입
            <select
              disabled={!isEditingProduct}
              value={product.productType}
              onChange={(event) => updateProductField('productType', event.target.value as ProductType)}
            >
              {Object.entries(productTypeLabels).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </label>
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
          <label>
            색상/호수
            <input
              disabled={!isEditingProduct}
              value={product.shadeName ?? ''}
              onChange={(event) => updateProductField('shadeName', event.target.value || null)}
            />
          </label>
          <label>
            카테고리
            <select
              disabled={!isEditingProduct}
              required
              value={product.categoryId}
              onChange={(event) => updateProductField('categoryId', Number(event.target.value))}
            >
              {categoryOptions.map((category) => (
                <option key={category.id} value={category.id}>
                  {category.name}
                </option>
              ))}
            </select>
          </label>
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
          <label>
            기본 가격
            <input
              disabled={!isEditingProduct}
              min={0}
              type="number"
              value={product.defaultPrice ?? ''}
              onChange={(event) => updateProductField('defaultPrice', event.target.value ? Number(event.target.value) : null)}
            />
          </label>
          <label>
            기본 보관 위치
            <input
              disabled={!isEditingProduct}
              value={product.defaultStorageLocation ?? ''}
              onChange={(event) => updateProductField('defaultStorageLocation', event.target.value || null)}
            />
          </label>
        </div>
        <label>
          메모
          <textarea
            disabled={!isEditingProduct}
            value={product.memo ?? ''}
            onChange={(event) => updateProductField('memo', event.target.value || null)}
          />
        </label>
      </form>

      <section className="panel-form">
        <div className="section-title-row">
          <h2>대표 이미지</h2>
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
        {imageCandidates.length > 0 && (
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
      </section>

      <section className="panel-form">
        <div className="section-title-row">
          <h2>개별 제품</h2>
          <p>
            보유 {product.totalUnitCount}개 / 미개봉 {product.unopenedUnitCount}개
          </p>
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
          <button type="submit">개별 제품 추가</button>
        </form>

        <div className="unit-list">
          {product.units.map((unit) => (
            <article className="unit-row" key={unit.id}>
              <label>
                유통기한
                <input
                  type="date"
                  value={unit.expirationDate}
                  onChange={(event) => updateUnitField(unit.id, 'expirationDate', event.target.value)}
                />
              </label>
              <label>
                등록일
                <input readOnly value={unit.registeredDate} />
              </label>
              <label>
                개봉일
                <input readOnly value={unit.openedDate ?? '-'} />
              </label>
              <label>
                개봉 후 만료일
                <input readOnly value={unit.openedExpirationDate ?? '-'} />
              </label>
              <label>
                권장 사용일
                <input readOnly value={unit.recommendedUseByDate} />
              </label>
              <label>
                D-day
                <input readOnly value={formatDday(unit.dDay)} />
              </label>
              <label>
                상태
                <input readOnly value={`${usageStatusLabels[unit.usageStatus]} / ${dateStatusLabels[unit.dateStatus]}`} />
              </label>
              <label>
                보관 위치
                <input
                  value={unit.storageLocation ?? ''}
                  onChange={(event) => updateUnitField(unit.id, 'storageLocation', event.target.value || null)}
                />
              </label>
              <label>
                메모
                <input value={unit.memo ?? ''} onChange={(event) => updateUnitField(unit.id, 'memo', event.target.value || null)} />
              </label>
              <div className="unit-actions">
                {unit.usageStatus === 'UNOPENED' && (
                  <button type="button" onClick={() => handleStatusAction('open', unit.id)}>
                    개봉
                  </button>
                )}
                {(unit.usageStatus === 'UNOPENED' || unit.usageStatus === 'IN_USE') && (
                  <>
                    <button type="button" onClick={() => handleStatusAction('finish', unit.id)}>
                      사용완료
                    </button>
                    <button className="danger" type="button" onClick={() => handleStatusAction('discard', unit.id)}>
                      폐기
                    </button>
                  </>
                )}
                <button type="button" onClick={() => handleUnitSave(unit)}>
                  정보 저장
                </button>
                <button className="danger" type="button" onClick={() => handleUnitDelete(unit.id)}>
                  삭제
                </button>
              </div>
            </article>
          ))}
        </div>
      </section>
    </main>
  );
}
