import { useEffect, useRef, useState } from 'react';
import { SiteFooter } from './SiteFooter';

export function AppFooter() {
  const sentinelRef = useRef<HTMLDivElement | null>(null);
  const [expanded, setExpanded] = useState(false);

  useEffect(() => {
    const sentinel = sentinelRef.current;
    if (!sentinel) {
      return undefined;
    }

    const observer = new IntersectionObserver(
      ([entry]) => {
        const isScrollable = document.documentElement.scrollHeight > window.innerHeight + 80;
        setExpanded(isScrollable && entry.isIntersecting);
      },
      {
        root: null,
        rootMargin: '0px 0px -10px 0px',
        threshold: 0,
      },
    );

    observer.observe(sentinel);

    return () => {
      observer.disconnect();
    };
  }, []);

  return (
    <div className="app-footer-frame">
      <div className={expanded ? 'app-footer is-expanded' : 'app-footer'}>
        <SiteFooter />
      </div>
      <div ref={sentinelRef} className="app-footer-sentinel" aria-hidden="true" />
    </div>
  );
}
