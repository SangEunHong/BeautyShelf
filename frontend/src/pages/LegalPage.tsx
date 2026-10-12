import { Link } from 'react-router-dom';
import { PrivacyDocument, TermsDocument } from '../components/legal/LegalDocuments';
import { SiteFooter } from '../components/layout/SiteFooter';
import '../styles/legal.css';

export function LegalPage({ document }: { document: 'terms' | 'privacy' }) {
  const isPrivacy = document === 'privacy';
  return (
    <div className="legal-page">
      <header className="legal-page__header">
        <Link className="legal-page__brand" to="/">BeautyShelf</Link>
        <Link to="/signup">회원가입</Link>
      </header>
      <main className="legal-page__main">
        <p className="legal-page__eyebrow">BEAUTYSHELF POLICY</p>
        <h1>{isPrivacy ? 'BeautyShelf 개인정보 처리방침' : 'BeautyShelf 이용약관'}</h1>
        <p className="legal-page__intro">{isPrivacy
          ? '서비스에서 어떤 정보를 처리하고 어떻게 관리하는지 안내합니다.'
          : 'BeautyShelf를 이용할 때 필요한 기본 사항을 안내합니다.'}</p>
        {isPrivacy ? <PrivacyDocument /> : <TermsDocument />}
      </main>
      <div className="legal-page__footer"><SiteFooter /></div>
    </div>
  );
}
