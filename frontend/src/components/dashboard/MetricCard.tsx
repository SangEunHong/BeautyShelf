import type { ReactNode } from 'react';

type MetricTone = 'lavender' | 'blush' | 'cream' | 'warning' | 'danger';

type MetricCardProps = {
  label: string;
  value: number | string;
  hint: ReactNode;
  tone?: MetricTone;
};

export function MetricCard({ hint, label, tone = 'lavender', value }: MetricCardProps) {
  return (
    <article className={['dashboard-metric-card', `dashboard-metric-card--${tone}`].join(' ')}>
      <span className="dashboard-metric-card__label">{label}</span>
      <strong>{value}</strong>
      <span className="dashboard-metric-card__hint">{hint}</span>
    </article>
  );
}
