import type { ReactNode } from 'react';

type PageTitleProps = {
  title: ReactNode;
  eyebrow?: ReactNode;
  description?: ReactNode;
  actions?: ReactNode;
  className?: string;
};

export function PageTitle({ actions, className = '', description, eyebrow, title }: PageTitleProps) {
  return (
    <section className={['ui-page-title', className].filter(Boolean).join(' ')}>
      <div>
        {eyebrow && <p className="ui-eyebrow">{eyebrow}</p>}
        <h1 className="page-heading__title">{title}</h1>
        {description && <p className="ui-page-title__description">{description}</p>}
      </div>
      {actions && <div className="ui-page-title__actions">{actions}</div>}
    </section>
  );
}
