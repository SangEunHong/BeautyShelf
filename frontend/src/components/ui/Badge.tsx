import type { HTMLAttributes, ReactNode } from 'react';

import { getDdayTone } from '../../utils/deadline';

type BadgeTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger' | 'blush' | 'lavender';

type BadgeProps = HTMLAttributes<HTMLSpanElement> & {
  children: ReactNode;
  tone?: BadgeTone;
};

export function Badge({ children, className = '', tone = 'neutral', ...props }: BadgeProps) {
  return (
    <span className={['ui-badge', `ui-badge--${tone}`, className].filter(Boolean).join(' ')} {...props}>
      {children}
    </span>
  );
}

type DdayBadgeProps = Omit<BadgeProps, 'tone'> & {
  dDay: number | null | undefined;
};

export function DdayBadge({ children, className = '', dDay, ...props }: DdayBadgeProps) {
  const tone = getDdayTone(dDay);

  return (
    <Badge className={['dday-tone', `dday-tone--${tone}`, className].filter(Boolean).join(' ')} {...props}>
      {children}
    </Badge>
  );
}
