import type { ReactNode } from 'react';

type EmptyStateProps = {
  title: ReactNode;
  description?: ReactNode;
  action?: ReactNode;
  className?: string;
};

export function EmptyState({ action, className = '', description, title }: EmptyStateProps) {
  return (
    <section className={['ui-empty-state', className].filter(Boolean).join(' ')}>
      <div>
        <h2>{title}</h2>
        {description && <p>{description}</p>}
      </div>
      {action && <div className="ui-empty-state__action">{action}</div>}
    </section>
  );
}
