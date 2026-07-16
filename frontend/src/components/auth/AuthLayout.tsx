import type { ReactNode } from 'react';
import { GlobalStatusBar } from '../layout/GlobalStatusBar';
import { AuthHero } from './AuthHero';

type AuthLayoutProps = {
  children: ReactNode;
  eyebrow: string;
  title: string;
  description: string;
};

export function AuthLayout({ children }: AuthLayoutProps) {
  return (
    <main className="auth-screen">
      <GlobalStatusBar />
      <section className="auth-shell">
        <AuthHero />
        <section className="auth-form-panel">{children}</section>
      </section>
    </main>
  );
}
