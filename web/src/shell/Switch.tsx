// An on/off switch with its label, like DToggleSwitch.

export function Switch({ label, on, onChange }: { label: string; on: boolean; onChange: (on: boolean) => void }) {
  return (
    <button type="button" role="switch" aria-checked={on} className="switch" onClick={() => onChange(!on)}>
      <span className="switch-track" aria-hidden="true"><span className="switch-knob" /></span>
      <span>{label}</span>
    </button>
  );
}
