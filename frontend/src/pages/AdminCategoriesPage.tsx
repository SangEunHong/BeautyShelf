import { type RefObject, useCallback, useEffect, useRef, useState } from 'react';
import {
  createAdminCategory,
  deleteAdminCategory,
  getAdminCategories,
  reorderAdminCategories,
  updateAdminCategory,
  type AdminCategory,
} from '../api/adminApi';
import { ApiRequestError, getApiErrorMessage } from '../api/client';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { EmptyState } from '../components/ui/EmptyState';
import { StatusMessage } from '../components/ui/StatusMessage';
import '../styles/admin-categories.css';
import { AppIcon } from '../components/ui/AppIcon';

type CategoryModalMode = 'create-root' | 'create-child' | 'edit' | 'delete' | null;
type CategoryTarget = { category: AdminCategory; parent: AdminCategory | null } | null;

const systemCategoryRestriction = '서비스의 기본 분류로 사용되어 이름 변경, 비활성화 및 삭제가 제한됩니다.';

function getErrorMessage(error: unknown) {
  if (!(error instanceof ApiRequestError)) return '카테고리를 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.';
  const messages: Record<string, string> = {
    CATEGORY_NAME_DUPLICATED: '같은 형제 범위에 동일한 이름의 카테고리가 있습니다.',
    CATEGORY_DEPTH_EXCEEDED: '카테고리는 대분류와 소분류까지만 만들 수 있습니다.',
    CATEGORY_PARENT_INACTIVE: '비활성 대분류 아래에는 소분류를 만들거나 활성화할 수 없습니다.',
    CATEGORY_NOT_FOUND: '카테고리를 찾을 수 없습니다.',
    CATEGORY_HAS_CHILDREN: '하위 카테고리가 있어 삭제할 수 없습니다. 비활성화를 사용해 주세요.',
    CATEGORY_IN_USE: '제품에서 사용 중인 카테고리는 삭제할 수 없습니다. 비활성화를 사용해 주세요.',
    CATEGORY_PROTECTED: '시스템 기본 카테고리는 이름 변경, 비활성화 또는 삭제할 수 없습니다.',
    CATEGORY_ORDER_SCOPE_MISMATCH: '같은 형제 그룹의 카테고리만 함께 정렬할 수 있습니다.',
    INVALID_CATEGORY_ORDER: '카테고리 순서 정보를 확인해 주세요.',
    INVALID_CATEGORY_NAME: '카테고리 이름을 확인해 주세요.',
    EMPTY_CATEGORY_UPDATE: '변경할 카테고리 정보를 입력해 주세요.',
  };
  return messages[error.code] ?? (error.status === 401 ? '로그인 정보가 만료되었습니다. 다시 로그인해 주세요.' : getApiErrorMessage(error, '카테고리를 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.'));
}

function isProtectedCategory(category: AdminCategory, parent: AdminCategory | null) {
  return category.name === '미분류' && (category.parentId === null || parent?.name === '미분류');
}

function nextOrder(categories: AdminCategory[]) {
  return categories.reduce((max, category) => Math.max(max, category.displayOrder), -1) + 1;
}

function getCategoryIcon(name: string) {
  if (name.includes('색조')) return '💄';
  if (name.includes('헤어')) return '💇';
  if (name.includes('바디')) return '🧼';
  if (name.includes('렌즈') || name.includes('아이케어')) return '👁';
  if (name.includes('향수') || name.includes('프래그런스')) return '✨';
  if (name.includes('클렌')) return '🧴';
  return '💧';
}

function reorderTree(categories: AdminCategory[], parentId: number | null, ordered: AdminCategory[]) {
  if (parentId === null) return ordered;
  return categories.map((category) => category.id === parentId ? { ...category, children: ordered } : category);
}

export function AdminCategoriesPage() {
  const [categories, setCategories] = useState<AdminCategory[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState('');
  const [notice, setNotice] = useState('');
  const [modalMode, setModalMode] = useState<CategoryModalMode>(null);
  const [target, setTarget] = useState<CategoryTarget>(null);
  const [name, setName] = useState('');
  const [displayOrder, setDisplayOrder] = useState('0');
  const [active, setActive] = useState(true);
  const [modalError, setModalError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [orderingGroup, setOrderingGroup] = useState<string | null>(null);
  const [expandedCategories, setExpandedCategories] = useState<Record<number, boolean>>({});
  const nameRef = useRef<HTMLInputElement>(null);
  const triggerRef = useRef<HTMLButtonElement | null>(null);

  const loadCategories = useCallback(async () => {
    setLoading(true);
    setErrorMessage('');
    try {
      setCategories(await getAdminCategories());
    } catch (error) {
      setErrorMessage(getErrorMessage(error));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void loadCategories(); }, [loadCategories]);
  const closeModal = useCallback(() => {
    if (submitting) return;
    setModalMode(null);
    setModalError('');
    triggerRef.current?.focus();
  }, [submitting]);

  useEffect(() => { if (modalMode !== 'delete') nameRef.current?.focus(); }, [modalMode]);
  useEffect(() => {
    if (!modalMode || submitting) return undefined;
    function handleKeyDown(event: KeyboardEvent) { if (event.key === 'Escape') closeModal(); }
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [closeModal, modalMode, submitting]);

  function openCreateRoot(trigger: HTMLButtonElement) {
    triggerRef.current = trigger;
    setTarget(null); setName(''); setDisplayOrder(String(nextOrder(categories))); setActive(true); setModalError(''); setModalMode('create-root');
  }

  function openCreateChild(parent: AdminCategory, trigger: HTMLButtonElement) {
    triggerRef.current = trigger;
    setTarget({ category: parent, parent: null }); setName(''); setDisplayOrder(String(nextOrder(parent.children))); setActive(true); setModalError(''); setModalMode('create-child');
  }

  function openEdit(category: AdminCategory, parent: AdminCategory | null, trigger: HTMLButtonElement) {
    triggerRef.current = trigger;
    setTarget({ category, parent }); setName(category.name); setDisplayOrder(String(category.displayOrder)); setActive(category.active); setModalError(''); setModalMode('edit');
  }

  function openDelete(category: AdminCategory, parent: AdminCategory | null, trigger: HTMLButtonElement) {
    triggerRef.current = trigger;
    setTarget({ category, parent }); setModalError(''); setModalMode('delete');
  }

  async function handleSave() {
    const normalizedName = name.trim();
    const parsedOrder = Number(displayOrder);
    if (!normalizedName) { setModalError('카테고리 이름을 입력해 주세요.'); return; }
    if (!Number.isInteger(parsedOrder) || parsedOrder < 0) { setModalError('순서는 0 이상의 정수로 입력해 주세요.'); return; }
    if (normalizedName.length > 100) { setModalError('카테고리 이름은 100자 이하여야 합니다.'); return; }

    setSubmitting(true); setModalError('');
    try {
      if (modalMode === 'create-root') {
        await createAdminCategory({ parentId: null, name: normalizedName, displayOrder: parsedOrder });
        setNotice('대분류를 추가했습니다.');
      } else if (modalMode === 'create-child' && target?.category) {
        await createAdminCategory({ parentId: target.category.id, name: normalizedName, displayOrder: parsedOrder });
        setNotice('소분류를 추가했습니다.');
      } else if (modalMode === 'edit' && target) {
        await updateAdminCategory(target.category.id, { name: normalizedName, displayOrder: parsedOrder, active });
        setNotice(active ? '카테고리를 수정했습니다.' : '카테고리를 비활성화했습니다.');
      }
      setModalMode(null);
      await loadCategories();
    } catch (error) {
      setModalError(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDelete() {
    if (!target) return;
    setSubmitting(true); setModalError('');
    try {
      await deleteAdminCategory(target.category.id);
      setNotice('카테고리를 삭제했습니다.');
      setModalMode(null);
      await loadCategories();
    } catch (error) {
      setModalError(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  }

  async function moveCategory(parentId: number | null, siblings: AdminCategory[], index: number, direction: -1 | 1) {
    const nextIndex = index + direction;
    if (nextIndex < 0 || nextIndex >= siblings.length) return;
    const groupKey = parentId === null ? 'root' : String(parentId);
    const before = categories;
    const reordered = [...siblings];
    [reordered[index], reordered[nextIndex]] = [reordered[nextIndex], reordered[index]];
    const withOrders = reordered.map((category, order) => ({ ...category, displayOrder: order }));
    setOrderingGroup(groupKey);
    setCategories(reorderTree(categories, parentId, withOrders));
    try {
      await reorderAdminCategories({ parentId, items: withOrders.map((category) => ({ id: category.id, displayOrder: category.displayOrder })) });
      setNotice('카테고리 순서를 변경했습니다.');
      await loadCategories();
    } catch (error) {
      setCategories(before);
      setErrorMessage(getErrorMessage(error));
    } finally {
      setOrderingGroup(null);
    }
  }

  const parentInactive = modalMode === 'edit' && target?.parent && !target.parent.active;
  const targetProtected = target ? isProtectedCategory(target.category, target.parent) : false;
  const visibleCategories = categories.filter((category) => category.name !== '미분류');

  return (
    <section className="page admin-page admin-categories-page">
      {!loading && !errorMessage && <div className="admin-category-summary"><span><label>대분류</label><strong>{categories.length}개</strong></span><i /><span><label>소분류</label><strong>{categories.reduce((sum, category) => sum + category.children.length, 0)}개</strong></span><i /><span><label>노출 중</label><strong>{categories.filter((category) => category.active).length + categories.reduce((sum, category) => sum + category.children.filter((child) => child.active).length, 0)}개</strong></span><i /><span><label>연결 제품</label><strong>{categories.reduce((sum, category) => sum + category.productCount + category.children.reduce((childSum, child) => childSum + child.productCount, 0), 0)}개</strong></span><em><svg aria-hidden="true" className="admin-category-summary__lock" viewBox="0 0 20 20"><path d="M6.25 8V6.5a3.75 3.75 0 1 1 7.5 0V8h.5A1.75 1.75 0 0 1 16 9.75v6.5A1.75 1.75 0 0 1 14.25 18h-8.5A1.75 1.75 0 0 1 4 16.25v-6.5A1.75 1.75 0 0 1 5.75 8h.5Zm1.5 0h4.5V6.5a2.25 2.25 0 1 0-4.5 0V8Z" /></svg>내부 코드 수정 불가</em></div>}
      {notice && <StatusMessage className="admin-page-notice" tone="success">{notice}</StatusMessage>}
      {loading && <div className="admin-category-skeleton" aria-label="카테고리를 불러오는 중"><i /><i /><i /></div>}
      {!loading && errorMessage && <StatusMessage role="alert" tone="error">{errorMessage}<Button variant="ghost" onClick={() => void loadCategories()}>다시 시도</Button></StatusMessage>}
      {!loading && !errorMessage && visibleCategories.length === 0 && <EmptyState className="ui-empty-state--compact" description="대분류를 추가해 제품 등록에 사용할 카테고리를 구성해 주세요." title="등록된 카테고리가 없어요" action={<Button onClick={(event) => openCreateRoot(event.currentTarget)}>대분류 추가</Button>} />}
      {!loading && !errorMessage && visibleCategories.length > 0 && <div className="admin-category-list"><div className="admin-category-list__head"><span>카테고리명 / 내부 코드</span><span>제품</span><span>노출</span><span>순서</span><span>관리</span></div>{visibleCategories.map((category, index) => <CategoryCard key={category.id} category={category} childOrdering={orderingGroup === String(category.id)} index={index} siblings={categories} ordering={orderingGroup === 'root'} expanded={expandedCategories[category.id] ?? true} onToggle={() => setExpandedCategories((current) => ({ ...current, [category.id]: !(current[category.id] ?? true) }))} onAddChild={openCreateChild} onDelete={openDelete} onEdit={openEdit} onMove={moveCategory} />)}</div>}

      {modalMode && <div className="admin-modal-backdrop" role="presentation" onMouseDown={closeModal}>
        <section aria-modal="true" aria-labelledby="admin-category-modal-title" className="admin-status-modal admin-category-modal" role="dialog" onMouseDown={(event) => event.stopPropagation()}>
          {modalMode === 'delete' ? <DeleteModal target={target} protectedCategory={targetProtected} submitting={submitting} error={modalError} onCancel={closeModal} onDelete={() => void handleDelete()} /> : <CategoryFormModal active={active} displayOrder={displayOrder} error={modalError} isParent={target?.category.parentId === null} mode={modalMode} name={name} parentInactive={Boolean(parentInactive)} protectedCategory={targetProtected} submitting={submitting} inputRef={nameRef} wasActive={target?.category.active ?? true} onActiveChange={setActive} onCancel={closeModal} onDisplayOrderChange={setDisplayOrder} onNameChange={setName} onSubmit={() => void handleSave()} />}
        </section>
      </div>}
    </section>
  );
}

type CategoryCardProps = {
  category: AdminCategory;
  childOrdering: boolean;
  index: number;
  siblings: AdminCategory[];
  ordering: boolean;
  expanded: boolean;
  onToggle: () => void;
  onAddChild: (parent: AdminCategory, trigger: HTMLButtonElement) => void;
  onDelete: (category: AdminCategory, parent: AdminCategory | null, trigger: HTMLButtonElement) => void;
  onEdit: (category: AdminCategory, parent: AdminCategory | null, trigger: HTMLButtonElement) => void;
  onMove: (parentId: number | null, siblings: AdminCategory[], index: number, direction: -1 | 1) => void;
};

function CategoryCard({ category, childOrdering, index, siblings, ordering, expanded, onToggle, onEdit, onMove }: CategoryCardProps) {
  const protectedCategory = isProtectedCategory(category, null);
  const restrictionId = `system-category-restriction-${category.id}`;
  return (
    <article className={category.active ? 'admin-category-card' : 'admin-category-card is-inactive'}>
      <div className="admin-category-card__header">
        <div className="admin-category-card__name"><button className="admin-category-expand" type="button" aria-expanded={expanded} onClick={onToggle}>{expanded ? '⌄' : '›'}</button><span className="admin-category-icon" aria-hidden="true">{getCategoryIcon(category.name)}</span><h2>{category.name}</h2><small>{category.children.length}개 소분류</small>{protectedCategory && <Badge tone="lavender">시스템</Badge>}</div>
        <span>{category.productCount.toLocaleString()}개</span>
        <button className={category.active ? 'admin-category-toggle is-on' : 'admin-category-toggle'} type="button" role="switch" aria-checked={category.active} aria-label={`${category.name} 노출 ${category.active ? '끄기' : '켜기'}`} onClick={(event) => onEdit(category, null, event.currentTarget)}><span /></button>
        <OrderButtons disabled={ordering} index={index} length={siblings.length} onMove={(direction) => onMove(null, siblings, index, direction)} />
        <div className="admin-category-card__actions"><Button aria-describedby={protectedCategory ? restrictionId : undefined} aria-label="표시명 수정" disabled={protectedCategory} size="sm" title="표시명 수정" variant="ghost" onClick={(event) => onEdit(category, null, event.currentTarget)}><AppIcon name="edit" /></Button></div>
      </div>
      {protectedCategory && <p className="admin-category-card__system-note" id={restrictionId}>{systemCategoryRestriction}</p>}
      {!category.active && <p className="admin-category-card__hint">비활성 대분류는 신규 제품 등록에서 선택할 수 없으며, 하위 소분류도 함께 비활성화됩니다.</p>}
      {expanded && <div className="admin-category-children">
        {category.children.length === 0 ? <p className="admin-category-children__empty">등록된 소분류가 없습니다.</p> : category.children.map((child, childIndex) => <CategoryChild key={child.id} category={child} index={childIndex} siblings={category.children} parent={category} ordering={childOrdering} onEdit={onEdit} onMove={onMove} />)}
      </div>}
    </article>
  );
}

function CategoryChild({ category, index, siblings, parent, ordering, onEdit, onMove }: Omit<CategoryCardProps, 'onAddChild' | 'category' | 'childOrdering' | 'index' | 'siblings' | 'ordering' | 'expanded' | 'onToggle' | 'onDelete'> & { category: AdminCategory; index: number; siblings: AdminCategory[]; parent: AdminCategory; ordering: boolean }) {
  const protectedCategory = isProtectedCategory(category, parent);
  const restrictionId = `system-category-restriction-${category.id}`;
  return (
    <div className={category.active ? 'admin-category-child' : 'admin-category-child is-inactive'}>
      <div className="admin-category-child__info">
        <div className="admin-category-child__name-row">
          <strong>{category.name}</strong>
          {protectedCategory && <Badge tone="lavender">시스템 기본</Badge>}
          {!protectedCategory && <Badge tone={category.active ? 'success' : 'warning'}>{category.active ? '사용 중' : '숨김'}</Badge>}
        </div>
      </div>
      <span>{category.productCount.toLocaleString()}개</span><button className={category.active ? 'admin-category-toggle is-on' : 'admin-category-toggle'} type="button" role="switch" aria-checked={category.active} aria-label={`${category.name} 노출 ${category.active ? '끄기' : '켜기'}`} onClick={(event) => onEdit(category, parent, event.currentTarget)}><span /></button><OrderButtons disabled={ordering} index={index} length={siblings.length} onMove={(direction) => onMove(parent.id, siblings, index, direction)} />
      {protectedCategory && <span className="sr-only" id={restrictionId}>{systemCategoryRestriction}</span>}
      <div className="admin-category-child__actions"><Button aria-describedby={protectedCategory ? restrictionId : undefined} aria-label="표시명 수정" disabled={protectedCategory} size="sm" title="표시명 수정" variant="ghost" onClick={(event) => onEdit(category, parent, event.currentTarget)}><AppIcon name="edit" /></Button></div>
    </div>
  );
}

function OrderButtons({ disabled, index, length, onMove }: { disabled: boolean; index: number; length: number; onMove: (direction: -1 | 1) => void }) {
  return <span className="admin-order-buttons"><Button aria-label="위로 이동" title="위로 이동" disabled={disabled || index === 0} size="sm" variant="ghost" onClick={() => onMove(-1)}><span aria-hidden="true">↑</span></Button><Button aria-label="아래로 이동" title="아래로 이동" disabled={disabled || index === length - 1} size="sm" variant="ghost" onClick={() => onMove(1)}><span aria-hidden="true">↓</span></Button></span>;
}

type CategoryFormModalProps = {
  active: boolean;
  displayOrder: string;
  error: string;
  inputRef: RefObject<HTMLInputElement>;
  isParent: boolean;
  mode: Exclude<CategoryModalMode, 'delete' | null>;
  name: string;
  parentInactive: boolean;
  protectedCategory: boolean;
  submitting: boolean;
  wasActive: boolean;
  onActiveChange: (value: boolean) => void;
  onCancel: () => void;
  onDisplayOrderChange: (value: string) => void;
  onNameChange: (value: string) => void;
  onSubmit: () => void;
};

function CategoryFormModal({ active, displayOrder, error, inputRef, isParent, mode, name, parentInactive, protectedCategory, submitting, wasActive, onActiveChange, onCancel, onDisplayOrderChange, onNameChange, onSubmit }: CategoryFormModalProps) {
  const isCreate = mode === 'create-root' || mode === 'create-child';
  const title = mode === 'create-root' ? '대분류 추가' : mode === 'create-child' ? '소분류 추가' : '카테고리 수정';
  return <><p className="ui-eyebrow">CATEGORY</p><h2 id="admin-category-modal-title">{title}</h2>{mode === 'create-child' && <p>활성 대분류 아래에 소분류를 추가합니다.</p>}{mode === 'edit' && isParent && !active && <p>하위 활성 소분류도 함께 비활성화됩니다. 기존 제품 데이터는 삭제되지 않으며 신규 제품 등록 선택지에서만 제외됩니다.</p>}{mode === 'edit' && isParent && !wasActive && active && <p>대분류만 활성화됩니다. 하위 소분류는 자동으로 활성화되지 않습니다.</p>}<label className="admin-status-modal__field">카테고리 이름<input ref={inputRef} disabled={protectedCategory} maxLength={100} value={name} onChange={(event) => onNameChange(event.target.value)} /></label><label className="admin-status-modal__field">노출 순서<input min="0" type="number" value={displayOrder} onChange={(event) => onDisplayOrderChange(event.target.value)} /></label>{!isCreate && <label className="admin-category-modal__toggle"><input checked={active} disabled={protectedCategory || parentInactive} type="checkbox" onChange={(event) => onActiveChange(event.target.checked)} /><span>카테고리 활성화</span></label>}{parentInactive && <StatusMessage tone="warning">비활성 대분류 아래의 소분류는 활성화할 수 없습니다.</StatusMessage>}{protectedCategory && <StatusMessage tone="warning">{systemCategoryRestriction}</StatusMessage>}{error && <StatusMessage role="alert" tone="error">{error}</StatusMessage>}<div className="admin-status-modal__actions"><Button disabled={submitting} variant="secondary" onClick={onCancel}>취소</Button><Button disabled={submitting || !name.trim() || (parentInactive && active) || protectedCategory} onClick={onSubmit}>{submitting ? '처리 중...' : isCreate ? '추가하기' : '저장하기'}</Button></div></>;
}

function DeleteModal({ error, protectedCategory, submitting, target, onCancel, onDelete }: { error: string; protectedCategory: boolean; submitting: boolean; target: CategoryTarget; onCancel: () => void; onDelete: () => void }) {
  return <><p className="ui-eyebrow">CATEGORY DELETE</p><h2 id="admin-category-modal-title">카테고리 삭제</h2><p><strong>{target?.category.name}</strong> 카테고리를 삭제합니다. 사용 중인 카테고리 또는 하위 카테고리가 있으면 삭제할 수 없으며, 이 경우 비활성화를 사용해 주세요.</p>{protectedCategory && <StatusMessage tone="warning">{systemCategoryRestriction}</StatusMessage>}{error && <StatusMessage role="alert" tone="error">{error}</StatusMessage>}<div className="admin-status-modal__actions"><Button disabled={submitting} variant="secondary" onClick={onCancel}>취소</Button><Button disabled={submitting || protectedCategory} variant="danger" onClick={onDelete}>{submitting ? '삭제 중...' : '삭제하기'}</Button></div></>;
}
