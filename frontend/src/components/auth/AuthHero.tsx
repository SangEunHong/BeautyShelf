export function AuthHero() {
  return (
    <aside className="auth-art-panel" aria-label="BeautyShelf 소개">
      <div className="auth-art-panel__brand">BeautyShelf</div>

      <div className="auth-art-panel__copy">
        <span className="ui-badge ui-badge--lavender">Fresh beauty inventory</span>
        <h1>
          True to your
          <em>beauty routine.</em>
        </h1>
        <p>내 화장품 선반의 D-day, 개봉 후 사용기한과 임박 알림을 한곳에서 확인하세요.</p>
      </div>

      <div className="auth-art-panel__points">
        <div>
          <strong>보유 제품 관리</strong>
          <span>같은 제품도 유통기한과 개봉일을 따로 관리해요.</span>
        </div>
        <div>
          <strong>카카오톡 챗봇</strong>
          <span>연결 후 임박·만료 제품을 빠르게 확인해요.</span>
        </div>
      </div>
    </aside>
  );
}
