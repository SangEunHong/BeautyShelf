import type { HTMLAttributes, ReactNode } from 'react';

type CardVariant = 'default' | 'soft' | 'outlined';

type CardProps = HTMLAttributes<HTMLDivElement> & {
  children: ReactNode;
  variant?: CardVariant;
};

export function Card({ children, className = '', variant = 'default', ...props }: CardProps) {
  return (
    <div className={['ui-card', `ui-card--${variant}`, className].filter(Boolean).join(' ')} {...props}>
      {children}
    </div>
  );
}
