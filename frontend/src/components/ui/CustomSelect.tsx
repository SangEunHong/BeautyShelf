import { useEffect, useId, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import type { CSSProperties, KeyboardEvent as ReactKeyboardEvent } from 'react';

export type CustomSelectOption = {
  label: string;
  value: string;
};

type CustomSelectProps = {
  className?: string;
  disabled?: boolean;
  label?: string;
  options: CustomSelectOption[];
  placeholder?: string;
  value: string;
  onChange: (value: string) => void;
  placement?: 'auto' | 'bottom';
  mobilePlacement?: 'bottom';
};

type MenuPosition = {
  left: number;
  maxHeight: number;
  top: number;
  width: number;
};

export function CustomSelect({
  className,
  disabled = false,
  label,
  onChange,
  options,
  placement = 'auto',
  mobilePlacement,
  placeholder = '선택',
  value,
}: CustomSelectProps) {
  const [open, setOpen] = useState(false);
  const [menuPosition, setMenuPosition] = useState<MenuPosition | null>(null);
  const id = useId();
  const buttonRef = useRef<HTMLButtonElement>(null);
  const menuRef = useRef<HTMLDivElement>(null);
  const optionRefs = useRef<Array<HTMLButtonElement | null>>([]);
  const rootRef = useRef<HTMLDivElement>(null);
  const selectedOption = options.find((option) => option.value === value);

  useEffect(() => {
    function handleDocumentClick(event: MouseEvent) {
      const target = event.target as Node;
      if (!rootRef.current?.contains(target) && !menuRef.current?.contains(target)) {
        setOpen(false);
      }
    }

    document.addEventListener('mousedown', handleDocumentClick);
    return () => document.removeEventListener('mousedown', handleDocumentClick);
  }, []);

  useEffect(() => {
    if (!open) {
      return undefined;
    }

    const selectedIndex = Math.max(0, options.findIndex((option) => option.value === value));
    const frame = window.requestAnimationFrame(() => optionRefs.current[selectedIndex]?.focus());

    function handleEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setOpen(false);
        buttonRef.current?.focus();
      }
    }

    document.addEventListener('keydown', handleEscape);
    return () => {
      window.cancelAnimationFrame(frame);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [open, options, value]);

  useEffect(() => {
    if (!open) {
      return undefined;
    }

    function updateMenuPosition() {
      const rect = buttonRef.current?.getBoundingClientRect();
      if (!rect) {
        return;
      }

      const viewportPadding = 8;
      const gap = 8;
      const estimatedMenuHeight = Math.min(280, (options.length * 46) + 16);
      const spaceBelow = window.innerHeight - rect.bottom - viewportPadding;
      const spaceAbove = rect.top - viewportPadding;
      const effectivePlacement = window.matchMedia('(max-width: 639px)').matches
        ? mobilePlacement ?? placement
        : placement;
      const openUpward = effectivePlacement === 'auto' && spaceBelow < estimatedMenuHeight && spaceAbove > spaceBelow;
      const maxHeight = Math.max(44, Math.min(280, (openUpward ? spaceAbove : spaceBelow) - gap));
      const width = Math.min(rect.width, window.innerWidth - (viewportPadding * 2));
      const left = Math.min(Math.max(viewportPadding, rect.left), window.innerWidth - width - viewportPadding);
      const top = openUpward
        ? Math.max(viewportPadding, rect.top - gap - maxHeight)
        : Math.min(window.innerHeight - viewportPadding - maxHeight, rect.bottom + gap);

      setMenuPosition({ left, maxHeight, top, width });
    }

    updateMenuPosition();
    window.addEventListener('resize', updateMenuPosition);
    window.addEventListener('scroll', updateMenuPosition, true);
    return () => {
      window.removeEventListener('resize', updateMenuPosition);
      window.removeEventListener('scroll', updateMenuPosition, true);
    };
  }, [open, options.length, placement, mobilePlacement]);

  function handleSelect(nextValue: string) {
    onChange(nextValue);
    setOpen(false);
  }

  function handleToggle() {
    if (open) {
      setOpen(false);
      return;
    }

    setOpen(true);
  }

  function handleTriggerKeyDown(event: ReactKeyboardEvent<HTMLButtonElement>) {
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (!open) {
        setOpen(true);
      }
    }
  }

  function handleOptionKeyDown(event: ReactKeyboardEvent<HTMLButtonElement>, index: number) {
    if (event.key === 'Escape') {
      event.preventDefault();
      setOpen(false);
      buttonRef.current?.focus();
      return;
    }

    let nextIndex: number | null = null;
    if (event.key === 'ArrowDown') {
      nextIndex = (index + 1) % options.length;
    } else if (event.key === 'ArrowUp') {
      nextIndex = (index - 1 + options.length) % options.length;
    } else if (event.key === 'Home') {
      nextIndex = 0;
    } else if (event.key === 'End') {
      nextIndex = options.length - 1;
    }

    if (nextIndex !== null) {
      event.preventDefault();
      optionRefs.current[nextIndex]?.focus();
    }
  }

  const menuStyle: CSSProperties | undefined = menuPosition
    ? {
        left: menuPosition.left,
        maxHeight: menuPosition.maxHeight,
        top: menuPosition.top,
        width: menuPosition.width,
      }
    : undefined;

  return (
    <div className={['custom-select', className, open ? 'is-open' : ''].filter(Boolean).join(' ')} ref={rootRef}>
      {label && (
        <span className="custom-select__label" id={`${id}-label`}>
          {label}
        </span>
      )}
      <button
        aria-expanded={open}
        aria-haspopup="listbox"
        aria-labelledby={label ? `${id}-label ${id}-button` : `${id}-button`}
        className="custom-select__button"
        disabled={disabled}
        id={`${id}-button`}
        ref={buttonRef}
        type="button"
        onClick={handleToggle}
        onKeyDown={handleTriggerKeyDown}
      >
        <span>{selectedOption?.label ?? placeholder}</span>
        <span className="custom-select__chevron" aria-hidden="true" />
      </button>
      {open && !disabled && menuPosition && createPortal(
        <div
          className="custom-select__menu custom-select__menu--portal"
          ref={menuRef}
          role="listbox"
          aria-labelledby={label ? `${id}-label` : undefined}
          style={menuStyle}
        >
          {options.map((option, index) => (
            <button
              aria-selected={option.value === value}
              className={option.value === value ? 'custom-select__option is-selected' : 'custom-select__option'}
              key={option.value}
              ref={(element) => {
                optionRefs.current[index] = element;
              }}
              role="option"
              type="button"
              onClick={() => handleSelect(option.value)}
              onKeyDown={(event) => handleOptionKeyDown(event, index)}
            >
              {option.label}
            </button>
          ))}
        </div>
      , document.body)}
    </div>
  );
}
