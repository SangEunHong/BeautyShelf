import { useEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { SiteFooter } from './SiteFooter';

const DESKTOP_FOOTER_BREAKPOINT = 768;
const DESKTOP_EXPAND_RATIO = 0.9;
const DESKTOP_COLLAPSE_RATIO = 0.1;
const DESKTOP_SUMMARY_BOTTOM_CLEARANCE = 20;
const PAGE_BOTTOM_TOLERANCE = 6;
const TOUCH_SWIPE_THRESHOLD = 10;

type ScrollDirection = 'down' | 'up' | null;

function isEditableTarget(target: EventTarget | null) {
  return target instanceof Element && target.matches('input, textarea, select, [contenteditable="true"]');
}

function isAtPageBottom() {
  return window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - PAGE_BOTTOM_TOLERANCE;
}

export function AppFooter() {
  const { pathname } = useLocation();
  const summaryRef = useRef<HTMLDivElement | null>(null);
  const expandedRef = useRef(false);
  const previousScrollYRef = useRef(0);
  const atPageBottomRef = useRef(false);
  const touchStartYRef = useRef<number | null>(null);
  const touchStartedAtBottomRef = useRef(false);
  const desktopRatioRef = useRef(0);
  const desktopSummaryRectRef = useRef<DOMRectReadOnly | null>(null);
  const desktopDirectionRef = useRef<ScrollDirection>(null);
  const desktopHasScrolledRef = useRef(false);
  const readyRef = useRef(false);
  const [expanded, setExpanded] = useState(false);
  const [isDesktopFooter, setIsDesktopFooter] = useState(() => window.innerWidth >= DESKTOP_FOOTER_BREAKPOINT);

  useEffect(() => {
    const mediaQuery = window.matchMedia(`(min-width: ${DESKTOP_FOOTER_BREAKPOINT}px)`);
    const updateViewportMode = () => setIsDesktopFooter(mediaQuery.matches);

    updateViewportMode();
    mediaQuery.addEventListener('change', updateViewportMode);
    return () => mediaQuery.removeEventListener('change', updateViewportMode);
  }, []);

  useEffect(() => {
    let firstFrame = 0;
    let secondFrame = 0;

    expandedRef.current = false;
    setExpanded(false);
    previousScrollYRef.current = window.scrollY;
    atPageBottomRef.current = false;
    touchStartYRef.current = null;
    touchStartedAtBottomRef.current = false;
    desktopRatioRef.current = 0;
    desktopSummaryRectRef.current = null;
    desktopDirectionRef.current = null;
    desktopHasScrolledRef.current = false;
    readyRef.current = false;

    // Keep the existing route scroll behavior, then begin footer input tracking.
    firstFrame = window.requestAnimationFrame(() => {
      secondFrame = window.requestAnimationFrame(() => {
        previousScrollYRef.current = window.scrollY;
        atPageBottomRef.current = isAtPageBottom();
        readyRef.current = true;
      });
    });

    return () => {
      window.cancelAnimationFrame(firstFrame);
      window.cancelAnimationFrame(secondFrame);
    };
  }, [isDesktopFooter, pathname]);

  useEffect(() => {
    if (isDesktopFooter) return undefined;

    let animationFrame = 0;

    const setExpandedSafely = (nextExpanded: boolean) => {
      if (expandedRef.current === nextExpanded) return;
      expandedRef.current = nextExpanded;
      setExpanded(nextExpanded);
    };

    const tryExpandFromBottomInput = () => {
      if (!readyRef.current || expandedRef.current || !atPageBottomRef.current || !isAtPageBottom()) return;
      setExpandedSafely(true);
      atPageBottomRef.current = false;
    };

    const checkCollapseAfterUpwardScroll = () => {
      animationFrame = 0;
      if (!expandedRef.current) return;

      const summary = summaryRef.current;
      if (summary && summary.getBoundingClientRect().top >= window.innerHeight + 8) {
        setExpandedSafely(false);
      }
    };

    const handleScroll = () => {
      const currentScrollY = window.scrollY;
      const scrollingUp = currentScrollY < previousScrollYRef.current;

      previousScrollYRef.current = currentScrollY;
      atPageBottomRef.current = isAtPageBottom();

      if (!readyRef.current || !expandedRef.current || !scrollingUp || animationFrame) return;
      animationFrame = window.requestAnimationFrame(checkCollapseAfterUpwardScroll);
    };

    const handleWheel = (event: WheelEvent) => {
      if (event.deltaY > 0) tryExpandFromBottomInput();
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (isEditableTarget(event.target)) return;
      if (['ArrowDown', 'PageDown', 'End', ' ', 'Spacebar'].includes(event.key)) {
        tryExpandFromBottomInput();
      }
    };

    const handleTouchStart = (event: TouchEvent) => {
      const touch = event.touches[0];
      if (!touch) return;

      touchStartYRef.current = touch.clientY;
      touchStartedAtBottomRef.current = atPageBottomRef.current && isAtPageBottom();
    };

    const handleTouchEnd = (event: TouchEvent) => {
      const startY = touchStartYRef.current;
      const touch = event.changedTouches[0];
      touchStartYRef.current = null;

      if (!touch || startY === null || !touchStartedAtBottomRef.current) return;
      touchStartedAtBottomRef.current = false;

      if (startY - touch.clientY >= TOUCH_SWIPE_THRESHOLD) {
        tryExpandFromBottomInput();
      }
    };

    window.addEventListener('scroll', handleScroll, { passive: true });
    window.addEventListener('wheel', handleWheel, { passive: true });
    window.addEventListener('keydown', handleKeyDown);
    window.addEventListener('touchstart', handleTouchStart, { passive: true });
    window.addEventListener('touchend', handleTouchEnd, { passive: true });

    return () => {
      window.removeEventListener('scroll', handleScroll);
      window.removeEventListener('wheel', handleWheel);
      window.removeEventListener('keydown', handleKeyDown);
      window.removeEventListener('touchstart', handleTouchStart);
      window.removeEventListener('touchend', handleTouchEnd);
      window.cancelAnimationFrame(animationFrame);
    };
  }, [isDesktopFooter, pathname]);

  useEffect(() => {
    if (!isDesktopFooter) return undefined;

    const summary = summaryRef.current;
    if (!summary) return undefined;

    let animationFrame = 0;

    const setExpandedSafely = (nextExpanded: boolean) => {
      if (expandedRef.current === nextExpanded) return;
      expandedRef.current = nextExpanded;
      setExpanded(nextExpanded);
    };

    const updateDesktopFooter = () => {
      animationFrame = 0;
      if (!readyRef.current || !desktopHasScrolledRef.current) return;

      const direction = desktopDirectionRef.current;
      const summaryRect = desktopSummaryRectRef.current;
      if (!direction || !summaryRect) return;

      const hasSummaryBottomClearance = summaryRect.bottom <= window.innerHeight - DESKTOP_SUMMARY_BOTTOM_CLEARANCE;
      if (
        !expandedRef.current &&
        direction === 'down' &&
        desktopRatioRef.current >= DESKTOP_EXPAND_RATIO &&
        hasSummaryBottomClearance
      ) {
        setExpandedSafely(true);
        return;
      }

      const footerMovedBelowViewport = summaryRect.top >= window.innerHeight + 8;
      if (
        expandedRef.current &&
        direction === 'up' &&
        desktopRatioRef.current <= DESKTOP_COLLAPSE_RATIO &&
        footerMovedBelowViewport
      ) {
        setExpandedSafely(false);
      }
    };

    const scheduleDesktopUpdate = () => {
      if (!animationFrame) {
        animationFrame = window.requestAnimationFrame(updateDesktopFooter);
      }
    };

    const observer = new IntersectionObserver(
      ([entry]) => {
        desktopRatioRef.current = entry.intersectionRatio;
        desktopSummaryRectRef.current = entry.boundingClientRect;
        scheduleDesktopUpdate();
      },
      {
        root: null,
        rootMargin: '0px 0px -16px 0px',
        threshold: [0, 0.1, 0.25, 0.5, 0.65, 0.75, 0.9, 1],
      },
    );

    const handleScroll = () => {
      const currentScrollY = window.scrollY;
      const scrollDelta = currentScrollY - previousScrollYRef.current;

      previousScrollYRef.current = currentScrollY;
      if (!readyRef.current || Math.abs(scrollDelta) < 1) return;

      desktopHasScrolledRef.current = true;
      desktopDirectionRef.current = scrollDelta > 0 ? 'down' : 'up';
      desktopSummaryRectRef.current = summary.getBoundingClientRect();
      scheduleDesktopUpdate();
    };

    observer.observe(summary);
    window.addEventListener('scroll', handleScroll, { passive: true });

    return () => {
      observer.disconnect();
      window.removeEventListener('scroll', handleScroll);
      window.cancelAnimationFrame(animationFrame);
    };
  }, [isDesktopFooter, pathname]);

  return (
    <div className={expanded ? 'app-footer-frame is-expanded' : 'app-footer-frame'}>
      <div className={expanded ? 'app-footer is-expanded' : 'app-footer'}>
        <SiteFooter detailsHidden={!expanded} summaryRef={summaryRef} />
      </div>
    </div>
  );
}
