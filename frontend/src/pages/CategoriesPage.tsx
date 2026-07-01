import { useEffect, useState } from 'react';
import { Category, getCategories } from '../api/categoryApi';

type LoadState = 'idle' | 'loading' | 'success' | 'error';

export function CategoriesPage() {
  const [categories, setCategories] = useState<Category[]>([]);
  const [loadState, setLoadState] = useState<LoadState>('idle');
  const [errorMessage, setErrorMessage] = useState('');

  useEffect(() => {
    setLoadState('loading');
    getCategories()
      .then((data) => {
        setCategories(data);
        setLoadState('success');
      })
      .catch((error: unknown) => {
        setErrorMessage(error instanceof Error ? error.message : '카테고리를 불러오지 못했습니다.');
        setLoadState('error');
      });
  }, []);

  return (
    <main className="page">
      <section className="page-header">
        <div>
          <p className="eyebrow">BeautyShelf</p>
          <h1>기본 카테고리</h1>
        </div>
        <button type="button" onClick={() => window.location.reload()}>
          새로고침
        </button>
      </section>

      {loadState === 'loading' && <p className="status">카테고리를 불러오는 중입니다.</p>}
      {loadState === 'error' && <p className="status error">{errorMessage}</p>}

      {loadState === 'success' && (
        <section className="category-grid" aria-label="카테고리 목록">
          {categories.map((category) => (
            <article className="category-card" key={category.id}>
              <h2>{category.name}</h2>
              <ul>
                {category.children.map((child) => (
                  <li key={child.id}>{child.name}</li>
                ))}
              </ul>
            </article>
          ))}
        </section>
      )}
    </main>
  );
}
