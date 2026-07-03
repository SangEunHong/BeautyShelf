import type { ReactNode } from 'react';

type AuthLayoutProps = {
  children: ReactNode;
  eyebrow: string;
  title: string;
  description: string;
};

export function AuthLayout({ children, description, eyebrow, title }: AuthLayoutProps) {
  return (
    <main className="auth-screen">
      <section className="auth-shell">
        <aside className="auth-art-panel" aria-label="BeautyShelf 소개">
          <div className="auth-art-panel__brand">BeautyShelf</div>
          <div className="auth-art-panel__copy">
            <span className="ui-badge ui-badge--lavender">{eyebrow}</span>
            <h1>{title}</h1>
            <p>{description}</p>
          </div>
          <div className="auth-art-panel__points">
            <div>
              <strong>ProductUnit 관리</strong>
              <span>같은 제품도 개별 유통기한과 개봉일을 따로 관리합니다.</span>
            </div>
            <div>
              <strong>카카오톡 챗봇</strong>
              <span>연결 후 임박/만료 제품을 빠르게 확인합니다.</span>
            </div>
          </div>
        </aside>

        <section className="auth-form-panel">{children}</section>
      </section>
    </main>
  );
}
