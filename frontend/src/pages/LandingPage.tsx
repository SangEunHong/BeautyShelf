import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import '../styles/landing.css';

export function LandingPage() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const navRef = useRef<HTMLElement>(null);

  useEffect(() => {
    if (!mobileMenuOpen) return undefined;

    const closeOnOutsideClick = (event: PointerEvent) => {
      if (!navRef.current?.contains(event.target as Node)) setMobileMenuOpen(false);
    };
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setMobileMenuOpen(false);
    };

    document.addEventListener('pointerdown', closeOnOutsideClick);
    document.addEventListener('keydown', closeOnEscape);
    return () => {
      document.removeEventListener('pointerdown', closeOnOutsideClick);
      document.removeEventListener('keydown', closeOnEscape);
    };
  }, [mobileMenuOpen]);

  return (
    <main className="public-landing">
      <header className="public-landing__header">
        <nav ref={navRef} className="public-landing__nav" aria-label="BeautyShelf 공개 메뉴">
          <Link className="public-landing__brand" to="/">BeautyShelf</Link>
          <button
            aria-controls="public-landing-menu"
            aria-expanded={mobileMenuOpen}
            aria-label={mobileMenuOpen ? '메뉴 닫기' : '메뉴 열기'}
            className="public-landing__menu-button"
            onClick={() => setMobileMenuOpen((open) => !open)}
            type="button"
          >
            <span /><span /><span />
          </button>
          <div
            className={`public-landing__nav-actions${mobileMenuOpen ? ' is-open' : ''}`}
            id="public-landing-menu"
            onClick={() => setMobileMenuOpen(false)}
          >
            <Link className="public-landing__login" to="/login">로그인</Link>
            <Link className="public-landing__primary" to="/signup">무료 시작하기</Link>
          </div>
        </nav>
      </header>

      <section className="public-landing__hero" aria-labelledby="public-landing-title">
        <div className="public-landing__hero-copy">
          <p className="public-landing__eyebrow"><span />화장품 유통기한 관리 서비스</p>
          <h1 id="public-landing-title">화장대 위 화장품,<br /><em>제대로</em> 관리하세요</h1>
          <p className="public-landing__description">
            사놓고 개봉하지 못한 화장품까지 간편하게 등록하고 기한에 맞춰 사용하세요.
            유통기한, 개봉 후 사용기한과 실제 보유분 상태를 한곳에서 확인할 수 있습니다.
          </p>
          <div className="public-landing__hero-actions">
            <Link className="public-landing__primary" to="/signup">지금 시작하기 — 무료 <span>→</span></Link>
            <Link className="public-landing__secondary" to="/login">로그인</Link>
          </div>
          <small>신용카드 없이 무료로 시작 · 카카오 로그인 지원</small>
        </div>

        <div className="public-landing__visual" aria-label="BeautyShelf 제품 기한 관리 화면 예시">
          <div className="landing-phone-wrap" aria-hidden="true">
            <div className="landing-phone">
              <div className="landing-phone__top"><strong>9:30</strong><span>BeautyShelf</span></div>
              <div className="landing-phone__tab">Week</div>
              <div className="landing-chart"><i /><i /><i /><i /><i /></div>
            </div>
            <div className="landing-phone__card">
              <strong>오늘의 우선순위</strong>
              <span>사용 중인 제품 가운데 D-day가 가장 짧은 제품을 먼저 확인해요.</span>
            </div>
            <div className="landing-phone__card landing-phone__card--owned">
              <strong>보유분별 관리</strong>
              <span>같은 제품도 유통기한과 개봉일을 따로 관리해요.</span>
            </div>
          </div>
        </div>
      </section>

      <section className="public-landing__features" id="features" aria-labelledby="features-title">
        <div className="public-landing__section-heading">
          <p>WHY BEAUTYSHELF</p>
          <h2 id="features-title">BeautyShelf가 필요한 이유</h2>
          <span>한 곳에서 편하게 관리하고, 기한을 놓쳐 버리는 제품을 줄여보세요.</span>
        </div>
        <div className="public-landing__feature-grid">
          <article><span className="public-landing__feature-icon" aria-hidden="true">＋</span><h3>등록은 간단하게</h3><p>브랜드, 제품명과 유통기한을 입력하면 끝. 같은 제품이 여러 개여도 보유분마다 따로 기록합니다.</p></article>
          <article><span className="public-landing__feature-icon" aria-hidden="true">D</span><h3>기한은 정확하게</h3><p>유통기한과 개봉 후 사용기한을 비교해 실제 권장 사용기한을 자동으로 계산하고 D-day로 표시합니다.</p></article>
          <article><span className="public-landing__feature-icon" aria-hidden="true">↗</span><h3>확인은 빠르게</h3><p>대시보드와 알림, 사용 통계와 카카오 챗봇에서 임박하거나 만료된 제품을 빠르게 확인합니다.</p></article>
        </div>
      </section>

      <section className="public-landing__flow" aria-labelledby="flow-title">
        <div><p>ONE BEAUTY SHELF</p><h2 id="flow-title">제품 하나가 아닌<br />내가 가진 보유분을 관리해요.</h2></div>
        <ol>
          <li><span>01</span><strong>제품과 보유분 등록</strong><small>같은 제품도 개별 기한으로 기록</small></li>
          <li><span>02</span><strong>D-day 자동 계산</strong><small>개봉일과 사용기한을 함께 반영</small></li>
          <li><span>03</span><strong>알림과 통계 확인</strong><small>웹과 카카오 챗봇으로 빠르게 조회</small></li>
        </ol>
      </section>

      <section className="public-landing__cta">
        <div><p>YOUR BEAUTY ROUTINE, ORGANIZED</p><h2>오늘부터 내 화장품 선반을 정리해보세요.</h2><span>제품 등록부터 기한 관리, 알림과 통계까지 하나의 흐름으로 이어집니다.</span></div>
        <Link className="public-landing__primary" to="/signup">무료로 시작하기 <span>→</span></Link>
      </section>

      <footer className="public-landing__footer">
        <div><strong>BeautyShelf</strong><span>화장품 유통기한 관리 서비스</span></div>
        <nav aria-label="하단 메뉴"><a href="#features">서비스 특징</a><Link to="/login">로그인</Link><Link to="/signup">회원가입</Link><Link to="/privacy">개인정보 처리방침</Link><Link to="/terms">이용약관</Link></nav>
        <small>© 2026 BeautyShelf. All rights reserved.</small>
      </footer>
    </main>
  );
}
