import { useEffect, useId, useRef, useState } from 'react';
import { CustomSelect } from './CustomSelect';
import { formatNotificationTime } from './notificationTimeFormat';

const hourOptions = Array.from({ length: 12 }, (_, index) => ({
  value: String(index + 1), label: `${index + 1}시`,
}));
const minuteOptions = Array.from({ length: 60 }, (_, index) => ({
  value: String(index).padStart(2, '0'), label: `${String(index).padStart(2, '0')}분`,
}));

type NotificationTimePickerProps = {
  value: string;
  onChange: (value: string) => void;
};

export function NotificationTimePicker({ value, onChange }: NotificationTimePickerProps) {
  const id = useId();
  const [open, setOpen] = useState(false);
  const [period, setPeriod] = useState<'AM' | 'PM'>('AM');
  const [hour, setHour] = useState('7');
  const [minute, setMinute] = useState('00');
  const triggerRef = useRef<HTMLButtonElement>(null);
  const firstPeriodRef = useRef<HTMLButtonElement>(null);

  function close() {
    setOpen(false);
    triggerRef.current?.focus();
  }

  function openPicker() {
    const [storedHour, storedMinute] = value.split(':').map(Number);
    const validHour = Number.isInteger(storedHour) && storedHour >= 0 && storedHour <= 23 ? storedHour : 7;
    setPeriod(validHour < 12 ? 'AM' : 'PM');
    setHour(String(validHour % 12 || 12));
    setMinute(Number.isInteger(storedMinute) && storedMinute >= 0 && storedMinute <= 59
      ? String(storedMinute).padStart(2, '0') : '00');
    setOpen(true);
  }

  useEffect(() => {
    if (!open) return undefined;
    firstPeriodRef.current?.focus();
    function onEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault();
        setOpen(false);
        triggerRef.current?.focus();
      }
    }
    document.addEventListener('keydown', onEscape);
    return () => document.removeEventListener('keydown', onEscape);
  }, [open]);

  function apply() {
    const hour24 = (Number(hour) % 12) + (period === 'PM' ? 12 : 0);
    onChange(`${String(hour24).padStart(2, '0')}:${minute}`);
    close();
  }

  return (
    <div className="account-time-picker">
      <button aria-controls={`${id}-picker`} aria-expanded={open} aria-label={`알림 받을 시간, ${formatNotificationTime(value)}`}
        className="account-time-picker__trigger" onClick={() => open ? close() : openPicker()} ref={triggerRef} type="button">
        <span>{formatNotificationTime(value)}</span><span aria-hidden="true">◷</span>
      </button>
      {open && <div aria-label="알림 받을 시간 선택" className="account-time-picker__popover" id={`${id}-picker`} role="group">
        <div aria-label="오전 또는 오후" className="account-time-picker__period" role="group">
          <button aria-pressed={period === 'AM'} className={period === 'AM' ? 'is-selected' : ''}
            onClick={() => setPeriod('AM')} ref={firstPeriodRef} type="button">오전</button>
          <button aria-pressed={period === 'PM'} className={period === 'PM' ? 'is-selected' : ''}
            onClick={() => setPeriod('PM')} type="button">오후</button>
        </div>
        <div className="account-time-picker__fields">
          <CustomSelect label="시간" options={hourOptions} value={hour} onChange={setHour} />
          <CustomSelect label="분" options={minuteOptions} value={minute} onChange={setMinute} />
        </div>
        <div className="account-time-picker__actions">
          <button onClick={close} type="button">취소</button>
          <button className="is-primary" onClick={apply} type="button">적용</button>
        </div>
      </div>}
    </div>
  );
}
