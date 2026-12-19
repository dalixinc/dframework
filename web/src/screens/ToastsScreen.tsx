// Toasts: a button for each kind, as on the desktop's Toasts screen, with the same samples and choices.

import { useState } from 'react';
import { Switch } from '../shell/Switch';
import { TOAST_POSITIONS, useToast, type ToastPosition, type ToastType } from '../shell/Toasts';
import type { ScreenProps } from './screen';

/** The desktop's samples: a title and a message for each kind. */
const SAMPLES: Record<ToastType, [string, string]> = {
  success: ['Saved', 'Your changes to call #1042 have been saved.'],
  info: ['New call logged', 'Customer Acme Ltd reported a printer fault.'],
  warning: ['Heads up', 'The server will restart at 18:00 for maintenance.'],
  error: ["Couldn't connect", 'localhost (tracker2sqlb) is not responding. Retrying in 30 seconds.'],
};

const TYPES: ToastType[] = ['success', 'info', 'warning', 'error'];

/** "bottom-right" as "Bottom right". */
function positionName(position: ToastPosition): string {
  const words = position.replace('-', ' ');
  return words[0].toUpperCase() + words.slice(1);
}

export function ToastsScreen({ prefs, setPrefs }: ScreenProps) {
  const toast = useToast();
  const [position, setPosition] = useState<ToastPosition>('bottom-right');
  const [withTitle, setWithTitle] = useState(true);
  const [withUndo, setWithUndo] = useState(false);
  const [sticky, setSticky] = useState(false);

  const show = (type: ToastType) => toast.show({
    type,
    title: withTitle ? SAMPLES[type][0] : undefined,
    message: SAMPLES[type][1],
    action: withUndo ? { label: 'Undo', run: () => toast.show({ type: 'info', message: 'Undone.', position }) } : undefined,
    duration: sticky ? null : undefined,
    position,
  });

  const burst = () => {
    for (let i = 1; i <= 5; i++) {
      toast.show({ type: TYPES[i % 4], message: `Notification ${i} of 5`, duration: (2 + i) * 1000, position });
    }
  };

  return (
    <section className="screen">
      <fieldset className="panel">
        <legend>Toast notifications</legend>
        <div className="form-row">
          <span className="form-label">Show</span>
          <div className="buttons">
            {TYPES.map((type) => (
              <button key={type} type="button" onClick={() => show(type)}>
                {type[0].toUpperCase() + type.slice(1)}
              </button>
            ))}
            <button type="button" onClick={burst}>Burst of 5</button>
          </div>
        </div>
        <div className="form-row">
          <label className="form-label" htmlFor="toast-position">Position</label>
          <select id="toast-position" value={position} onChange={(e) => setPosition(e.target.value as ToastPosition)}>
            {TOAST_POSITIONS.map((p) => <option key={p} value={p}>{positionName(p)}</option>)}
          </select>
        </div>
        <div className="form-row">
          <span className="form-label">Options</span>
          <div className="buttons">
            <Switch label="Title" on={withTitle} onChange={setWithTitle} />
            <Switch label="Undo button" on={withUndo} onChange={setWithUndo} />
            <Switch label="Stay until closed" on={sticky} onChange={setSticky} />
          </div>
        </div>
      </fieldset>

      <fieldset className="panel">
        <legend>The look</legend>
        <p className="muted">The same choices as at the top right, and in the command palette.</p>
        <div className="form-row">
          <span className="form-label">Theme</span>
          <Switch label="Dark" on={prefs.theme === 'dark'} onChange={(dark) => setPrefs({ theme: dark ? 'dark' : 'light' })} />
        </div>
        <div className="form-row">
          <span className="form-label">Breadcrumbs</span>
          <Switch label="Show the trail above each screen" on={prefs.breadcrumbs}
            onChange={(breadcrumbs) => setPrefs({ breadcrumbs })} />
        </div>
      </fieldset>
    </section>
  );
}
