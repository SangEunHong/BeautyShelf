import type { ReactNode } from 'react';
import type { AppIconName } from '../ui/AppIcon';
import { AppIcon } from '../ui/AppIcon';

type MetricTone = 'lavender' | 'blush' | 'cream' | 'warning' | 'danger';

type MetricCardProps = {
  label: string;
  value: number | string;
  hint: ReactNode;
  tone?: MetricTone;
  iconName?: AppIconName;
};

export function MetricCard({ hint, iconName, label, tone = 'lavender', value }: MetricCardProps) {
  return (
    <article className={['dashboard-metric-card', `dashboard-metric-card--${tone}`].join(' ')}>
      <span className="dashboard-metric-card__label">{label}</span>
      {iconName && <span className="dashboard-metric-card__icon" aria-hidden="true"><AppIcon name={iconName} /></span>}
      <strong>{value}</strong>
      <span className="dashboard-metric-card__hint">{hint}</span>
    </article>
  );
}
