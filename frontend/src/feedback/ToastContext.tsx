import { ReactNode, useCallback, useMemo, useState } from 'react';
import { ToastContext } from './toastStore';

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<{ id: number; message: string } | null>(null);

  const showToast = useCallback((message: string) => {
    const id = Date.now();
    setToast({ id, message });
    window.setTimeout(() => {
      setToast((current) => current?.id === id ? null : current);
    }, 3000);
  }, []);

  const value = useMemo(() => ({ showToast }), [showToast]);

  return (
    <ToastContext.Provider value={value}>
      {children}
      {toast && (
        <div aria-atomic="true" aria-live="polite" className="ui-toast-viewport" role="status">
          <p className="ui-toast" key={toast.id}>{toast.message}</p>
        </div>
      )}
    </ToastContext.Provider>
  );
}
