// Toasts, like DToast on the desktop: a card with a coloured stripe, an icon, a title and a message, in a stack
// at one corner. Each fades after four seconds unless it's sticky, pauses while the mouse is over it, and closes
// when clicked.

import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react';

export type ToastType = 'info' | 'success' | 'warning' | 'error';

export type ToastPosition = 'top-left' | 'top-center' | 'top-right' | 'bottom-left' | 'bottom-center' | 'bottom-right';

export const TOAST_POSITIONS: ToastPosition[] =
  ['top-left', 'top-center', 'top-right', 'bottom-left', 'bottom-center', 'bottom-right'];

export interface ToastOptions {
  type?: ToastType;
  title?: string;
  message: string;
  /** A button such as "Undo": pressing it runs run() and closes the toast. */
  action?: { label: string; run: () => void };
  /** How long it stays, in milliseconds; null keeps it until closed. Four seconds, as on the desktop. */
  duration?: number | null;
  position?: ToastPosition;
}

interface Toast extends Required<Pick<ToastOptions, 'type' | 'message' | 'position'>> {
  id: number;
  title?: string;
  action?: ToastOptions['action'];
  duration: number | null;
}

/** Shows a toast. Also info(), success(), warning() and error() for a plain message. */
export interface Toaster {
  show(options: ToastOptions): void;
  info(message: string): void;
  success(message: string): void;
  warning(message: string): void;
  error(message: string): void;
}

const ToastContext = createContext<Toaster | null>(null);

/** The toaster for this page. Only inside a {@link ToastProvider}. */
export function useToast(): Toaster {
  const toaster = useContext(ToastContext);
  if (toaster === null) {
    throw new Error('useToast needs a ToastProvider around it.');
  }
  return toaster;
}

const DEFAULT_DURATION = 4000;

/** Holds the toasts and shows them over everything inside it. */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([]);
  const nextId = useRef(1);

  const close = useCallback((id: number) => setToasts((all) => all.filter((t) => t.id !== id)), []);

  const show = useCallback((options: ToastOptions) => {
    const toast: Toast = {
      id: nextId.current++,
      type: options.type ?? 'info',
      title: options.title,
      message: options.message,
      action: options.action,
      duration: options.duration === undefined ? DEFAULT_DURATION : options.duration,
      position: options.position ?? 'bottom-right',
    };
    setToasts((all) => [...all, toast]);
  }, []);

  const [toaster] = useState<Toaster>(() => ({
    show,
    info: (message) => show({ type: 'info', message }),
    success: (message) => show({ type: 'success', message }),
    warning: (message) => show({ type: 'warning', message }),
    error: (message) => show({ type: 'error', message }),
  }));

  return (
    <ToastContext.Provider value={toaster}>
      {children}
      {TOAST_POSITIONS.map((position) => {
        const here = toasts.filter((t) => t.position === position);
        if (here.length === 0) {
          return null;
        }
        // Newest nearest the corner: at the bottom of a bottom stack, at the top of a top one.
        const ordered = position.startsWith('top') ? [...here].reverse() : here;
        return (
          <div key={position} className={`toast-stack toast-${position}`} role="status" aria-live="polite">
            {ordered.map((t) => <ToastCard key={t.id} toast={t} onClose={() => close(t.id)} />)}
          </div>
        );
      })}
    </ToastContext.Provider>
  );
}

function ToastCard({ toast, onClose }: { toast: Toast; onClose: () => void }) {
  const [paused, setPaused] = useState(false);
  // The time left, kept across pauses: hovering stops the clock, leaving starts it again.
  const remaining = useRef(toast.duration);

  useEffect(() => {
    if (paused || remaining.current === null) {
      return undefined;
    }
    const started = Date.now();
    const timer = window.setTimeout(onClose, remaining.current);
    return () => {
      window.clearTimeout(timer);
      if (remaining.current !== null) {
        remaining.current = Math.max(0, remaining.current - (Date.now() - started));
      }
    };
  }, [paused, onClose]);

  return (
    <div
      className={`toast toast-type-${toast.type}`}
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onClick={onClose}
      data-testid="toast"
    >
      <TypeIcon type={toast.type} />
      <div className="toast-text">
        {toast.title && <div className="toast-title">{toast.title}</div>}
        <div>{toast.message}</div>
      </div>
      {toast.action && (
        <button
          type="button"
          className="toast-action"
          onClick={(e) => {
            e.stopPropagation();
            toast.action?.run();
            onClose();
          }}
        >
          {toast.action.label}
        </button>
      )}
      <button type="button" className="toast-close" aria-label="Close" onClick={onClose}>×</button>
    </div>
  );
}

/** The type's sign, drawn as DToast draws it: a circle (a triangle for warnings) with a white mark. */
function TypeIcon({ type }: { type: ToastType }) {
  const mark = { stroke: 'white', strokeWidth: 2, strokeLinecap: 'round' as const, strokeLinejoin: 'round' as const, fill: 'none' };
  return (
    <svg className="toast-icon" width="18" height="18" viewBox="0 0 18 18" aria-hidden="true">
      {type === 'warning'
        ? <path d="M9 1 L17 16 L1 16 Z" className="toast-accent-fill" />
        : <circle cx="9" cy="9" r="9" className="toast-accent-fill" />}
      {type === 'info' && <><line x1="9" y1="8.1" x2="9" y2="13" {...mark} /><circle cx="9" cy="5.2" r="1.3" fill="white" /></>}
      {type === 'success' && <path d="M5 9.4 L7.9 12.2 L13 6.5" {...mark} />}
      {type === 'warning' && <><line x1="9" y1="6.8" x2="9" y2="11.2" {...mark} /><circle cx="9" cy="13.6" r="1.2" fill="white" /></>}
      {type === 'error' && <path d="M6 6 L12 12 M12 6 L6 12" {...mark} />}
    </svg>
  );
}
