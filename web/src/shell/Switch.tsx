// An on/off switch with its label, like DToggleSwitch. A disabled switch can't be changed; its title says why.

export function Switch({ label, on, onChange, disabled = false, title }: {
  label: string;
  on: boolean;
  onChange: (on: boolean) => void;
  disabled?: boolean;
  /** Shown when the pointer rests on it: what it does, or why it's off. */
  title?: string;
}) {
  return (
    <button type="button" role="switch" aria-checked={on} className="switch" disabled={disabled} title={title}
      onClick={() => onChange(!on)}>
      <span className="switch-track" aria-hidden="true"><span className="switch-knob" /></span>
      <span>{label}</span>
    </button>
  );
}
