export type FilterChipOption<T extends string = string> = {
  key: T;
  label: string;
  disabled?: boolean;
};

type FilterChipsProps<T extends string = string> = {
  options: Array<FilterChipOption<T>>;
  value: T;
  onChange: (value: T) => void;
  ariaLabel?: string;
  className?: string;
};

export function FilterChips<T extends string = string>({
  ariaLabel = '필터',
  className = '',
  onChange,
  options,
  value,
}: FilterChipsProps<T>) {
  return (
    <div aria-label={ariaLabel} className={['ui-filter-chips', className].filter(Boolean).join(' ')} role="group">
      {options.map((option) => (
        <button
          aria-pressed={option.key === value}
          className={option.key === value ? 'ui-filter-chip is-active' : 'ui-filter-chip'}
          disabled={option.disabled}
          key={option.key}
          type="button"
          onClick={() => onChange(option.key)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
