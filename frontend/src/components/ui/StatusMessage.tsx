import type { HTMLAttributes, ReactNode } from 'react';

type StatusTone = 'default' | 'success' | 'error' | 'warning';

type StatusMessageProps = HTMLAttributes<HTMLParagraphElement> & {
  children: ReactNode;
  tone?: StatusTone;
};

export function StatusMessage({ children, className = '', tone = 'default', ...props }: StatusMessageProps) {
  return (
    <p className={['ui-status-message', `ui-status-message--${tone}`, className].filter(Boolean).join(' ')} {...props}>
      {children}
    </p>
  );
}
