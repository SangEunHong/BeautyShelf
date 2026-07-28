import type { ReactNode } from 'react';

type EmptyStateProps = {
  title: ReactNode;
  description?: ReactNode;
  action?: ReactNode;
  className?: string;
  helperText?: ReactNode;
  icon?: ReactNode;
};

export function EmptyState({ action, className = '', description, helperText, icon, title }: EmptyStateProps) {
  return (
    <section className={['ui-empty-state', className].filter(Boolean).join(' ')}>
      {icon && <div aria-hidden="true" className="ui-empty-state__icon">{icon}</div>}
      <div className="ui-empty-state__content">
        <h2>{title}</h2>
        {description && <p>{description}</p>}
      </div>
      {action && <div className="ui-empty-state__action">{action}</div>}
      {helperText && <small className="ui-empty-state__helper">{helperText}</small>}
    </section>
  );
}
