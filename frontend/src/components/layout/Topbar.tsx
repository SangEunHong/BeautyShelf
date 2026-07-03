import { Link } from 'react-router-dom';

export function Topbar() {
  return (
    <header className="app-topbar">
      <label className="app-topbar__search">
        <span aria-hidden="true">⌕</span>
        <input aria-label="브랜드, 제품명, 카테고리 검색" placeholder="브랜드, 제품명, 카테고리 검색..." type="search" />
      </label>

      <div className="app-topbar__actions">
        <Link className="app-topbar__icon-button" to="/notifications" aria-label="알림">
          !
        </Link>
        <Link className="app-topbar__add-button" to="/products/new">
          + 제품 추가
        </Link>
      </div>
    </header>
  );
}
