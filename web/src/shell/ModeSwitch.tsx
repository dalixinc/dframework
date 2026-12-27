// The Local / In-browser choice a Cartridge screen shows above its form, in the style of DNS Dig's Source choice.
// Local is offered only when the local bridge answers; otherwise it's turned off, with the reason beside it.

import { useEffect, useState } from 'react';
import { NO_BRIDGE, NO_LOCAL, bridge, effectiveMode, saveMode, savedMode, type Bridge, type Mode } from '../core/localApi';

export interface ModeSwitchProps {
  /** The Cartridge's id, under which its choice is remembered. */
  cartridge: string;
  mode: Mode;
  onChange: (mode: Mode) => void;
  /** Whether Local can be used, and if not, why not (null when it can). */
  localReason: string | null;
  /** What each choice does, said beside the choice. */
  notes: Record<Mode, string>;
  /** The choices' names. */
  labels?: Record<Mode, string>;
}

export function ModeSwitch({ cartridge, mode, onChange, localReason, notes, labels = { online: 'In-browser', local: 'Local' } }: ModeSwitchProps) {
  const name = `mode-${cartridge}`;
  const choose = (chosen: Mode) => {
    saveMode(cartridge, chosen);
    onChange(chosen);
  };
  return (
    <>
      <fieldset className="dig-source mode-switch">
        <legend>Mode</legend>
        <label>
          <input type="radio" name={name} checked={mode === 'online'} onChange={() => choose('online')} />
          {labels.online}
        </label>
        <label title={localReason ?? undefined}>
          <input type="radio" name={name} checked={mode === 'local'} disabled={localReason !== null}
            onChange={() => choose('local')} />
          {labels.local}
        </label>
        <span className="muted dig-source-note">{notes[mode]}</span>
      </fieldset>
      {localReason !== null && <p className="muted dig-local-reason">{localReason}</p>}
    </>
  );
}

/**
 * The bridge's answer and this Cartridge's mode: the one chosen last if it can be used, otherwise Local when the
 * bridge offers it, else In-browser. {@code offers} says whether the bridge offers this Cartridge's Local mode.
 */
export function useMode(cartridge: string, offers: (b: Bridge) => boolean): {
  bridge: Bridge; checked: boolean; mode: Mode; setMode: (m: Mode) => void; localReason: string | null;
} {
  const [found, setFound] = useState<Bridge>(NO_BRIDGE);
  const [checked, setChecked] = useState(false);
  const [chosen, setChosen] = useState<Mode | null>(() => savedMode(cartridge));
  useEffect(() => {
    let current = true;
    bridge().then((b) => {
      if (current) {
        setFound(b);
        setChecked(true);
      }
    });
    return () => {
      current = false;
    };
  }, []);
  const available = found.here && offers(found);
  const localReason = !checked ? 'Looking for the local bridge…'
    : !found.here ? NO_LOCAL
    : !offers(found) ? 'The Master Studio that opened this page doesn\'t offer this Cartridge\'s Local mode.' : null;
  return { bridge: found, checked, mode: effectiveMode(chosen, available), setMode: setChosen, localReason };
}
