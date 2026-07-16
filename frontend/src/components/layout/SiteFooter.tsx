import { Link } from 'react-router-dom';

type SiteFooterProps = {
  className?: string;
};

export function SiteFooter({ className = '' }: SiteFooterProps) {
  const footerClassName = ['site-footer', className].filter(Boolean).join(' ');

  return (
    <footer className={footerClassName}>
      <div className="site-footer__summary">
        <strong>BeautyShelf</strong>
        <span>화장품, 샘플, 렌즈와 인공눈물까지 보유 제품 기준으로 관리하는 뷰티 인벤토리입니다.</span>
        <small>© 2026 BeautyShelf</small>
      </div>

      <div className="site-footer__details">
        <div>
          <strong>Service</strong>
          <Link to="/service-intro">서비스 소개</Link>
          <Link to="/products">내 화장품</Link>
          <Link to="/products/new">제품 등록</Link>
        </div>
        <div>
          <strong>Connect</strong>
          <Link to="/notifications">알림</Link>
          <Link to="/statistics">통계</Link>
          <Link to="/chatbot">카카오톡 챗봇</Link>
        </div>
        <div>
          <strong>Account</strong>
          <Link to="/login">로그인</Link>
          <Link to="/signup">회원가입</Link>
          <Link to="/mypage">마이페이지</Link>
        </div>
        <div>
          <strong>Info</strong>
          <span>개인정보 처리방침</span>
          <span>이용약관</span>
          <small>All rights reserved.</small>
        </div>
      </div>
    </footer>
  );
}
