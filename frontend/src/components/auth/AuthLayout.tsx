import type { ReactNode } from 'react';
import { GlobalStatusBar } from '../layout/GlobalStatusBar';
import { AuthHero } from './AuthHero';

type AuthLayoutProps = {
  children: ReactNode;
  eyebrow: string;
  title: string;
  description: string;
  standalone?: boolean;
};

export function AuthLayout({ children, standalone = false }: AuthLayoutProps) {
  return (
    <main className={`auth-screen${standalone ? ' auth-screen--standalone' : ''}`}>
      {!standalone && <GlobalStatusBar />}
      <section className="auth-shell">
        <AuthHero entry={standalone} />
        <section className="auth-form-panel">{children}</section>
      </section>
    </main>
  );
}
