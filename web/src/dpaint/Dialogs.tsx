// DPaint's windows: a picture's size, where to save it, words, filters, and questions and messages.

import { useState, type ReactNode } from 'react';
import { canChoose } from '../core/saving';
import { bare, KINDS, named } from './files';
import type { Choice, Filter, Gradient, Kind, Shadow, State, Timing, Words } from './api';

/** A colour as a browser writes it. */
export const hex = (rgb: number) => `#${rgb.toString(16).padStart(6, '0')}`;

/** Which side of the window something is at. */
export type Side = 'left' | 'right';

export function Dialog({ title, aside, onCancel, onSubmit, children }: {
  title: string;
  /** At this side, with the picture left in sight. */
  aside?: Side;
  onCancel: () => void;
  onSubmit?: () => void;
  children: ReactNode;
}) {
  return (
    <div className={aside ? `paint-veil paint-aside paint-aside-${aside}` : 'paint-veil'} onKeyDown={(e) => {
      e.stopPropagation();
      if (e.key === 'Escape') {
        onCancel();
      }
    }}>
      <form className="paint-window" role="dialog" aria-modal="true" aria-label={title} onSubmit={(e) => {
        e.preventDefault();
        onSubmit?.();
      }}>
        <h2>{title}</h2>
        {children}
      </form>
    </div>
  );
}

/** One or more buttons under some words. The first is what Enter does, and Escape is the last. */
export function Question({ title, words, answers, onAnswer }: {
  title: string;
  words: string;
  answers: string[];
  onAnswer: (answer: string) => void;
}) {
  return (
    <Dialog title={title} onCancel={() => onAnswer(answers[answers.length - 1])}>
      <p>{words}</p>
      <div className="paint-buttons">
        {answers.map((answer, i) => (
          <button key={answer} type="button" autoFocus={i === 0} onClick={() => onAnswer(answer)}>{answer}</button>
        ))}
      </div>
    </Dialog>
  );
}

const whole = (side: number) => side <= 0 ? 0 : Math.max(1, Math.round(side));

/** A width and a height, for a new picture or to scale this one. The same rules as the desktop's NewSize. */
export function SizeDialog({ title, was, scaling, onDone }: {
  title: string;
  was: { width: number; height: number };
  scaling: boolean;
  onDone: (size: { width: number; height: number; animation?: boolean } | null) => void;
}) {
  const [percent, setPercent] = useState(false);
  const [kept, setKept] = useState(scaling);
  const [animation, setAnimation] = useState(false);
  const [typed, setTyped] = useState({ width: String(was.width), height: String(was.height) });
  const pixels = (side: 'width' | 'height') => whole(Number(typed[side]) * (percent ? was[side] / 100 : 1));
  const tidy = (value: number) => String(percent ? Math.round(value * 100) / 100 : whole(value));

  const change = (side: 'width' | 'height', value: string) => {
    const other = side === 'width' ? 'height' : 'width';
    const next = { ...typed, [side]: value };
    if (kept) {
      next[other] = tidy(percent ? Number(value) : Number(value) * was[other] / was[side]);
    }
    setTyped(next);
  };
  const units = (now: boolean) => {
    const shown = (side: 'width' | 'height') =>
      now ? String(Math.round(10_000 * pixels(side) / was[side]) / 100) : String(pixels(side));
    if (now !== percent) {
      setTyped({ width: shown('width'), height: shown('height') });
      setPercent(now);
    }
  };
  const keep = (now: boolean) => {
    setKept(now);
    if (now) {
      setTyped({ ...typed, height: tidy(percent ? Number(typed.width) : pixels('width') * was.height / was.width) });
    }
  };
  const box = (side: 'width' | 'height', label: string) => (
    <label className="paint-side">{label}
      <input type="number" min={0} step="any" required value={typed[side]} autoFocus={side === 'width'}
        onFocus={(e) => e.target.select()} onChange={(e) => change(side, e.target.value)} />
      {percent ? '%' : 'pixels'}
    </label>
  );
  return (
    <Dialog title={title} onCancel={() => onDone(null)} onSubmit={() =>
      onDone({ width: pixels('width'), height: pixels('height'), ...(animation ? { animation } : {}) })}>
      {scaling && (
        <div className="paint-units">
          <label><input type="radio" name="units" checked={!percent} onChange={() => units(false)} /> Pixels</label>
          <label><input type="radio" name="units" checked={percent} onChange={() => units(true)} /> Percentage</label>
        </div>
      )}
      {box('width', 'Width')}
      {box('height', 'Height')}
      {scaling ? (
        <label><input type="checkbox" checked={kept} onChange={(e) => keep(e.target.checked)} /> Keep the proportions</label>
      ) : (
        <label><input type="checkbox" checked={animation} onChange={(e) => setAnimation(e.target.checked)} /> An animation, with frames</label>
      )}
      <p>{pixels('width')} × {pixels('height')} pixels</p>
      <div className="paint-buttons">
        <button type="submit">OK</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}

/** How long frames are shown, and how often an animation repeats. The limits are Timing.java's. */
export function TimingDialog({ state, onDone }: { state: State; onDone: (timing: Timing | null) => void }) {
  const [seconds, setSeconds] = useState(String(state.milliseconds / 1000));
  const [every, setEvery] = useState(false);
  const [percent, setPercent] = useState('100');
  const [forever, setForever] = useState(state.repeats === 0);
  const [times, setTimes] = useState(String(Math.max(0, state.repeats)));
  return (
    <Dialog title="Speed and Repeats" onCancel={() => onDone(null)} onSubmit={() =>
      onDone({ seconds: Number(seconds), every, percent: Number(percent), forever, times: Number(times) })}>
      <label className="paint-side paint-time">Show this frame for
        <input type="number" min={0.02} max={655.35} step={0.01} required autoFocus value={seconds}
          onFocus={(e) => e.target.select()} onChange={(e) => setSeconds(e.target.value)} />
        seconds
      </label>
      <label><input type="checkbox" checked={every} disabled={state.frames === 1}
        onChange={(e) => setEvery(e.target.checked)} /> Show every frame for this long</label>
      <label className="paint-side paint-time" title="200 is twice as fast">Speed of it all
        <input type="number" min={10} max={1000} step={1} required value={percent} onChange={(e) => setPercent(e.target.value)} />
        %
      </label>
      <div className="paint-units" role="radiogroup" aria-label="Repeat it">
        <label><input type="radio" name="repeats" checked={forever} onChange={() => setForever(true)} /> Repeat for ever</label>
        <label><input type="radio" name="repeats" checked={!forever} onChange={() => setForever(false)} /> Repeat a number of times</label>
      </div>
      {!forever && (
        <label className="paint-side paint-time">Times after the first
          <input type="number" min={0} max={65535} step={1} required value={times} onChange={(e) => setTimes(e.target.value)} />
        </label>
      )}
      <div className="paint-buttons">
        <button type="submit">OK</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}

/** A gradient's two colours, which way they blend, and what they fill. */
export function GradientDialog({ last, wheres, part, onDone }: {
  last: Gradient;
  wheres: Choice[];
  /** Whether a part is selected. */
  part: boolean;
  onDone: (gradient: Gradient | null) => void;
}) {
  const [now, setNow] = useState(last);
  const change = (some: Partial<Gradient>) => setNow((was) => ({ ...was, ...some }));
  const colour = (side: 'from' | 'to', label: string) => (
    <label className="paint-side">{label}
      <input type="color" value={hex(now[side])} onChange={(e) => change({ [side]: parseInt(e.target.value.slice(1), 16) })} />
    </label>
  );
  return (
    <Dialog title="Gradient" onCancel={() => onDone(null)} onSubmit={() => onDone(now)}>
      {colour('from', 'From')}
      {colour('to', 'To')}
      <div className="paint-sample" style={{ background: `linear-gradient(${now.down ? 'to bottom' : 'to right'}, ${hex(now.from)}, ${hex(now.to)})` }} />
      <div className="paint-units" role="radiogroup" aria-label="Which way">
        <label><input type="radio" name="way" checked={!now.down} onChange={() => change({ down: false })} /> Across</label>
        <label><input type="radio" name="way" checked={now.down} onChange={() => change({ down: true })} /> Down</label>
      </div>
      <div className="paint-wheres" role="radiogroup" aria-label="Fill">
        {wheres.map((where) => (
          <label key={where.id}><input type="radio" name="where" checked={now.where === where.id} disabled={where.id === 'PART' && !part}
            onChange={() => change({ where: where.id })} /> {where.label}</label>
        ))}
      </div>
      <div className="paint-buttons">
        <button type="submit" autoFocus>OK</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}

/** For a browser that saves only to the downloads folder: the name and the kind of file. */
export function NameDialog({ name, best, onDone }: { name: string; best: Kind; onDone: (name: string | null) => void }) {
  const [typed, setTyped] = useState(bare(name));
  const [kind, setKind] = useState<Kind>(best);
  return (
    <Dialog title="Save As" onCancel={() => onDone(null)} onSubmit={() => onDone(named(typed.trim() || 'picture', kind))}>
      <label className="paint-side">Name
        <input type="text" value={typed} autoFocus onChange={(e) => setTyped(e.target.value)} />
      </label>
      <div className="paint-units">
        {(Object.keys(KINDS) as Kind[]).map((each) => (
          <label key={each} title={KINDS[each].description}>
            <input type="radio" name="kind" checked={kind === each} onChange={() => setKind(each)} /> {each}
          </label>
        ))}
      </div>
      <p>{canChoose() ? 'Next, choose where it goes.' : 'It’s saved to your downloads folder.'}</p>
      <div className="paint-buttons">
        <button type="submit">{canChoose() ? 'Next…' : 'Save'}</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}

/** The sizes words can have, in pixels: Words.java's. */
const SMALLEST = 6;
const LARGEST = 500;

/** Words to put on the picture, and how they look. */
export function WordsDialog({ side, last, fonts, thickest, onTry, onDone }: {
  side: Side;
  last: Words;
  fonts: string[];
  /** The thickest outline. */
  thickest: number;
  /** Shows them on the picture as they're typed. */
  onTry: (words: Words) => void;
  onDone: (words: Words | null) => void;
}) {
  const [words, setWords] = useState(last);
  const [size, setSize] = useState(String(last.size));
  const [outline, setOutline] = useState(String(last.outline));
  const all = (now: Words, sized: string, outlined: string) => ({ ...now, size: Math.round(Number(sized)), outline: Math.round(Number(outlined)) });
  const attempt = (now: Words, sized: string, outlined: string) => {
    if (Number(sized) >= SMALLEST) {   // not while a number is half typed
      onTry(all(now, sized, outlined));
    }
  };
  const change = (some: Partial<Words>) => {
    const now = { ...words, ...some };
    setWords(now);
    attempt(now, size, outline);
  };
  return (
    <Dialog title="Text" aside={side} onCancel={() => onDone(null)} onSubmit={() => onDone(all(words, size, outline))}>
      <div className="paint-look">
        <select value={words.font} aria-label="Font" onChange={(e) => change({ font: e.target.value })}>
          {(fonts.includes(words.font) ? fonts : [words.font, ...fonts]).map((font) => <option key={font}>{font}</option>)}
        </select>
        <label><input type="number" min={SMALLEST} max={LARGEST} required value={size} aria-label="Size, in pixels"
          onChange={(e) => {
            setSize(e.target.value);
            attempt(words, e.target.value, outline);
          }} /> pixels</label>
        <label><input type="checkbox" checked={words.bold} onChange={(e) => change({ bold: e.target.checked })} /> Bold</label>
        <label><input type="checkbox" checked={words.italic} onChange={(e) => change({ italic: e.target.checked })} /> Italic</label>
      </div>
      <div className="paint-look">
        <label title="How thick a line to draw round each letter, or 0 for none">Outline <input type="number" min={0} max={thickest}
          required value={outline} aria-label="Outline, in pixels" onChange={(e) => {
            setOutline(e.target.value);
            attempt(words, size, e.target.value);
          }} /> pixels</label>
        <input type="color" aria-label="The outline’s colour" value={hex(words.outlineColour)}
          onChange={(e) => change({ outlineColour: parseInt(e.target.value.slice(1), 16) })} />
      </div>
      <textarea rows={4} aria-label="Words" autoFocus value={words.words} onChange={(e) => change({ words: e.target.value })}
        style={{
          fontFamily: words.font === 'SansSerif' ? 'sans-serif' : `"${words.font.replace(/["\\]/g, '')}", ${words.font === 'Monospaced' ? 'monospace' : 'serif'}`,
          fontWeight: words.bold ? 'bold' : 'normal', fontStyle: words.italic ? 'italic' : 'normal',
        }} />
      <p>They’re in the chosen colour. You can drag them into place.</p>
      <div className="paint-buttons">
        <button type="submit">OK</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}

/** A slider for each of some amounts. */
function Sliders({ kinds, amounts, onChange }: {
  kinds: Filter[];
  amounts: Record<string, number>;
  onChange: (amounts: Record<string, number>) => void;
}) {
  return kinds.map((each, i) => (
    <label key={each.id} className="paint-filter">{each.label}
      <input type="range" min={each.least} max={each.most} value={amounts[each.id]} autoFocus={i === 0}
        onChange={(e) => onChange({ ...amounts, [each.id]: Number(e.target.value) })} />
      <output>{amounts[each.id]}</output>
    </label>
  ));
}

function EveryFrame({ every, onChange }: { every: boolean; onChange: (every: boolean) => void }) {
  return <label><input type="checkbox" checked={every} onChange={(e) => onChange(e.target.checked)} /> Every frame, not only this one</label>;
}

/** Where a shadow falls, and how it looks. The picture shows it as it's changed. */
export function ShadowDialog({ side, kinds, last, part, animated, onTry, onDone }: {
  side: Side;
  kinds: Filter[];
  last: Shadow;
  /** Whether it's for the selected part, rather than the layer. */
  part: boolean;
  animated: boolean;
  onTry: (shadow: Shadow) => void;
  /** The one to keep, and whether to do it on every frame, or null to keep none. */
  onDone: (kept: { shadow: Shadow; every: boolean } | null) => void;
}) {
  const [shadow, setShadow] = useState(last);
  const [every, setEvery] = useState(true);
  const attempt = (now: Shadow) => {
    setShadow(now);
    onTry(now);
  };
  return (
    <Dialog title={part ? 'Shadow of the Selected Part' : 'Shadow of This Layer'} aside={side} onCancel={() => onDone(null)}
      onSubmit={() => onDone({ shadow, every: animated && every })}>
      <Sliders kinds={kinds} amounts={shadow} onChange={attempt} />
      <label className="paint-filter">Colour
        <input type="color" value={hex(shadow.colour)} onChange={(e) => attempt({ ...shadow, colour: parseInt(e.target.value.slice(1), 16) })} />
      </label>
      {animated && <EveryFrame every={every} onChange={setEvery} />}
      <div className="paint-buttons">
        <button type="submit">OK</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}

/** A slider for each filter. The picture shows how it looks as they're moved. */
export function FiltersDialog({ side, filters, animated, onTry, onDone }: {
  side: Side;
  filters: Filter[];
  animated: boolean;
  onTry: (amounts: Record<string, number>) => void;
  /** Whether to keep them on every frame, or null to keep none. */
  onDone: (every: boolean | null) => void;
}) {
  const none = Object.fromEntries(filters.map((each) => [each.id, 0]));
  const [amounts, setAmounts] = useState<Record<string, number>>(none);
  const [every, setEvery] = useState(true);
  const attempt = (now: Record<string, number>) => {
    setAmounts(now);
    onTry(now);
  };
  return (
    <Dialog title="Filters" aside={side} onCancel={() => onDone(null)} onSubmit={() => onDone(animated && every)}>
      <Sliders kinds={filters} amounts={amounts} onChange={attempt} />
      {animated && <EveryFrame every={every} onChange={setEvery} />}
      <div className="paint-buttons">
        <button type="button" onClick={() => attempt(none)}>Set them all to 0</button>
        <button type="submit">OK</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}
