import { useEffect, useId, useRef, useState } from 'react';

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
};

export function CustomSelect({
  className,
  disabled = false,
  label,
  onChange,
  options,
  placement = 'auto',
  placeholder = '선택',
  value,
}: CustomSelectProps) {
  const [open, setOpen] = useState(false);
  const [openUpward, setOpenUpward] = useState(false);
  const id = useId();
  const buttonRef = useRef<HTMLButtonElement>(null);
  const rootRef = useRef<HTMLDivElement>(null);
  const selectedOption = options.find((option) => option.value === value);

  useEffect(() => {
    function handleDocumentClick(event: MouseEvent) {
      if (!rootRef.current?.contains(event.target as Node)) {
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

    function handleEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setOpen(false);
        buttonRef.current?.focus();
      }
    }

    document.addEventListener('keydown', handleEscape);
    return () => document.removeEventListener('keydown', handleEscape);
  }, [open]);

  function handleSelect(nextValue: string) {
    onChange(nextValue);
    setOpen(false);
  }

  function handleToggle() {
    if (open) {
      setOpen(false);
      return;
    }

    if (placement === 'bottom') {
      setOpenUpward(false);
      setOpen(true);
      return;
    }

    const rect = buttonRef.current?.getBoundingClientRect();
    if (rect) {
      const estimatedMenuHeight = Math.min(280, (options.length * 44) + 16);
      const spaceBelow = window.innerHeight - rect.bottom;
      const spaceAbove = rect.top;
      setOpenUpward(spaceBelow < estimatedMenuHeight && spaceAbove > spaceBelow);
    }

    setOpen(true);
  }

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
      >
        <span>{selectedOption?.label ?? placeholder}</span>
        <span className="custom-select__chevron" aria-hidden="true" />
      </button>
      {open && !disabled && (
        <div
          className={openUpward ? 'custom-select__menu custom-select__menu--up' : 'custom-select__menu'}
          role="listbox"
          aria-labelledby={label ? `${id}-label` : undefined}
        >
          {options.map((option) => (
            <button
              aria-selected={option.value === value}
              className={option.value === value ? 'custom-select__option is-selected' : 'custom-select__option'}
              key={option.value}
              role="option"
              type="button"
              onClick={() => handleSelect(option.value)}
            >
              {option.label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
