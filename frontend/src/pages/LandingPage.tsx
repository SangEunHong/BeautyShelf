import { useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { getSavedUser, isAuthenticated } from '../auth/authStore';
import { AppFooter } from '../components/layout/AppFooter';

export function LandingPage() {
  const { pathname } = useLocation();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const navRef = useRef<HTMLElement>(null);
  const signedIn = Boolean(getSavedUser()) && isAuthenticated();
  const accountLink = signedIn ? '/mypage' : '/login';
  const accountLabel = signedIn ? '마이페이지' : '로그인';

  useEffect(() => {
    setMobileMenuOpen(false);

    if (pathname === '/service-intro') {
      window.requestAnimationFrame(() => {
        document.getElementById('service-intro')?.scrollIntoView({ block: 'start' });
      });
      return;
    }

    window.scrollTo({ top: 0 });
  }, [pathname]);

  useEffect(() => {
    if (!mobileMenuOpen) {
      return undefined;
    }

    const closeOnOutsideClick = (event: PointerEvent) => {
      if (!navRef.current?.contains(event.target as Node)) {
        setMobileMenuOpen(false);
      }
    };
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setMobileMenuOpen(false);
      }
    };

    document.addEventListener('pointerdown', closeOnOutsideClick);
    document.addEventListener('keydown', closeOnEscape);
    return () => {
      document.removeEventListener('pointerdown', closeOnOutsideClick);
      document.removeEventListener('keydown', closeOnEscape);
    };
  }, [mobileMenuOpen]);

  return (
    <main className={`landing-page${pathname === '/service-intro' ? ' landing-page--service-intro' : ''}`}>
      <nav ref={navRef} className="landing-nav" aria-label="BeautyShelf landing navigation">
        <Link className="landing-brand" to="/">
          <span className="landing-window-dots" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
          <strong>BeautyShelf</strong>
        </Link>

        <button
          type="button"
          className="public-nav-toggle"
          aria-label={mobileMenuOpen ? '메뉴 닫기' : '메뉴 열기'}
          aria-expanded={mobileMenuOpen}
          aria-controls="landing-mobile-menu"
          onClick={() => setMobileMenuOpen((open) => !open)}
        >
          <span />
          <span />
          <span />
        </button>

        <div
          id="landing-mobile-menu"
          className={`landing-nav__links${mobileMenuOpen ? ' is-open' : ''}`}
          onClick={() => setMobileMenuOpen(false)}
        >
          <Link to="/service-intro">서비스 소개</Link>
          <Link to="/dashboard">Dashboard</Link>
          <Link to="/products">Products</Link>
          <Link to="/products/new">Add Product</Link>
          <Link to="/chatbot">Kakao Bot</Link>
          <Link className="landing-login-link" to={accountLink}>
            {accountLabel}
          </Link>
        </div>
      </nav>

      <section className="landing-hero" aria-labelledby="landing-title">
        <p className="landing-pill">
          <span>New</span>
          <b className="landing-pill__copy">
            개봉 후 사용기한까지 챙기는
            <br className="landing-pill__mobile-break" />
            뷰티 인벤토리
          </b>
        </p>
        <h1 id="landing-title">
          <span className="landing-hero__line">
            Keep your <em>beauty</em>
          </span>
          <span className="landing-hero__line">
            <em>shelf</em>
          </span>
          <span className="landing-hero__line">fresh and safe.</span>
        </h1>
        <p>
          화장품, 샘플, 렌즈와 인공눈물까지 한 곳에서 관리하세요. BeautyShelf는 D-day, 개봉 후 사용기한,
          임박 알림, 카카오톡 챗봇 조회까지 연결합니다.
        </p>
      </section>

      <section className="landing-intro-card" id="service-intro" aria-labelledby="intro-title">
        <div className="landing-intro-copy">
          <p className="landing-pill landing-pill--left">
            <span>Intro</span>
            BeautyShelf 서비스 소개
          </p>
          <h2 id="intro-title">
            <span>화장품 유통기한,</span>
            <em>똑똑하게 관리하세요.</em>
          </h2>
          <p>
            BeautyShelf는 화장품, 샘플, 렌즈, 안약, 인공눈물까지 한 곳에서 관리하는 뷰티 인벤토리입니다.
            같은 제품을 여러 개 가지고 있어도 개별 유통기한과 개봉일을 따로 계산해 먼저 써야 할 제품을
            알려줍니다.
          </p>
          <div className="landing-feature-row">
            <article>
              <strong>보유 제품 기준</strong>
              <span>동일 제품 여러 개도 각각 관리</span>
            </article>
            <article>
              <strong>D-day 자동 계산</strong>
              <span>유통기한과 개봉 후 사용기한 비교</span>
            </article>
            <article>
              <strong>챗봇 빠른 조회</strong>
              <span>카카오톡에서 임박/만료 제품 확인</span>
            </article>
          </div>
        </div>

        <div className="landing-phone-wrap" aria-hidden="true">
          <div className="landing-phone">
            <div className="landing-phone__top">
              <strong>9:30</strong>
              <span>BeautyShelf</span>
            </div>
            <div className="landing-phone__tab">Week</div>
            <div className="landing-chart">
              <i />
              <i />
              <i />
              <i />
              <i />
            </div>
          </div>
          <div className="landing-phone__card">
            <strong>오늘의 우선순위</strong>
            <span>사용중 제품 중 D-day가 가장 짧은 제품을 먼저 보여줍니다.</span>
          </div>
          <div className="landing-phone__card landing-phone__card--owned">
            <strong>3개 보유</strong>
            <span>같은 틴트도 유통기한별로 개별 관리</span>
          </div>
        </div>
      </section>

      <section className="landing-step-grid" aria-label="BeautyShelf 사용 흐름">
        <article>
          <span>1</span>
          <h2>등록은 간단하게</h2>
          <p>브랜드, 제품명, 수량, 유통기한만 입력하면 제품 공통 정보와 개별 보유 제품이 함께 생성됩니다.</p>
        </article>
        <article>
          <span>2</span>
          <h2>기한은 정확하게</h2>
          <p>개봉일과 개봉 후 사용기한을 반영해 실제 사용 권장 기한을 자동으로 계산합니다.</p>
        </article>
        <article>
          <span>3</span>
          <h2>확인은 빠르게</h2>
          <p>웹앱 대시보드와 카카오톡 챗봇에서 임박 제품, 만료 제품, 사용중 제품을 바로 확인합니다.</p>
        </article>
      </section>

      <section className="landing-why" aria-labelledby="why-title">
        <article className="landing-why-copy">
          <h2 id="why-title">
            Why <em>BeautyShelf?</em>
          </h2>
          <p>
            화장품은 같은 제품을 여러 개 사두기도 하고, 샘플은 언제 받았는지 잊기 쉽고, 렌즈나 인공눈물은
            기한이 더 중요합니다. BeautyShelf는 단순 제품 목록이 아니라 실제 보유 단위별 사용 기한을
            관리하는 뷰티 인벤토리입니다.
          </p>
          <div className="landing-workflow-list">
            <div>
              <span>+</span>
              <strong>제품 등록</strong>
              <small>수량과 개별 유통기한 입력</small>
              <b>Product</b>
            </div>
            <div>
              <span>↘</span>
              <strong>기한 계산</strong>
              <small>유통기한과 개봉 후 사용기한 중 빠른 날짜 선택</small>
              <b>D-day</b>
            </div>
            <div>
              <span>!</span>
              <strong>알림 확인</strong>
              <small>임박/만료 제품을 웹앱과 챗봇에서 조회</small>
              <b>Alert</b>
            </div>
          </div>
        </article>

        <article className="landing-memory-card">
          <div>
            <h2>A shelf that remembers.</h2>
            <p>선반 위 제품처럼 보기 좋게, 관리 앱처럼 정확하게.</p>
            <p>BeautyShelf는 제품 이미지와 상태 배지를 함께 보여줍니다.</p>
          </div>
          <span>Fresh</span>
          <div className="landing-big-chart" aria-hidden="true">
            <i />
            <i />
            <i />
          </div>
        </article>
      </section>

      <section className="landing-cta">
        <div>
          <h2>
            <span className="landing-cta__line">오늘부터 내 화장품</span>{' '}
            <span className="landing-cta__line">선반을 정리해보세요.</span>
          </h2>
          <p>제품 등록 → 개별 기한 관리 → 알림 확인 → 카카오톡 조회까지 하나의 흐름으로 이어집니다.</p>
        </div>
        <Link to="/signup">가입하고 시작하기</Link>
      </section>

      <AppFooter />
    </main>
  );
}
