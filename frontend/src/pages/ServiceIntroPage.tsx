import { Link } from 'react-router-dom';
import '../styles/service-intro.css';

const features = [
  { icon: 'D', title: '실시간 D-day', description: '유통기한과 개봉 후 사용기한을 함께 비교해 권장 사용기한을 확인합니다.' },
  { icon: '□', title: '보유분 관리', description: '같은 제품을 여러 개 가지고 있어도 각 보유분의 기한과 상태를 따로 기록합니다.' },
  { icon: '○', title: '카카오 알림', description: '설정한 기준에 따라 임박하거나 만료된 제품의 알림을 확인합니다.' },
  { icon: '↗', title: '사용 통계', description: '보유 현황과 카테고리, 완료·폐기 결과를 실제 기록을 기준으로 살펴봅니다.' },
  { icon: '···', title: '챗봇 연결', description: '카카오 챗봇을 연결해 임박·만료 제품을 더 빠르게 조회합니다.' },
] as const;

export function ServiceIntroPage() {
  return (
    <main className="page service-intro-page">
      <header className="service-intro-page__header">
        <p>BEAUTYSHELF GUIDE</p>
        <h1>서비스 소개</h1>
        <span>내 화장품 선반을 더 정확하고 편하게 관리하는 방법을 확인해보세요.</span>
      </header>

      <section className="service-intro-hero" aria-labelledby="service-intro-title">
        <div className="service-intro-hero__rings" aria-hidden="true"><i /><i /><i /></div>
        <div className="service-intro-hero__content">
          <p>BEAUTYSHELF</p>
          <h2 id="service-intro-title">화장품을 더 스마트하게</h2>
          <span>
            화장대에 쌓여 있는 제품과 개봉 시점을 놓친 화장품을 보유분 단위로 기록하세요.
            BeautyShelf가 유통기한과 개봉 후 사용기한을 비교해 먼저 확인할 제품을 알려드립니다.
          </span>
        </div>
      </section>

      <section className="service-intro-features" aria-labelledby="service-feature-title">
        <div className="service-intro-features__heading">
          <p>CORE FEATURES</p>
          <h2 id="service-feature-title">BeautyShelf의 핵심 기능</h2>
        </div>
        <div className="service-intro-features__grid">
          {features.map((feature) => (
            <article className="ui-card service-intro-feature" key={feature.title}>
              <span aria-hidden="true">{feature.icon}</span>
              <h3>{feature.title}</h3>
              <p>{feature.description}</p>
            </article>
          ))}
        </div>
      </section>

      <section className="service-intro-start">
        <span className="service-intro-start__icon" aria-hidden="true">＋</span>
        <div>
          <h2>첫 번째 제품을 등록해보세요</h2>
          <p>브랜드명, 제품명과 보유분의 유통기한을 입력하면 D-day 추적이 바로 시작됩니다.</p>
        </div>
        <Link className="ui-button ui-button--primary ui-button--md" to="/products/new">제품 등록하기</Link>
      </section>
    </main>
  );
}
