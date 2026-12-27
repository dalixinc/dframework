// DPaint's windows: a picture's size, where to save it, and questions and messages.

import { useState, type ReactNode } from 'react';
import { kindOf, named } from './files';
import type { Kind } from './api';

export function Dialog({ title, onCancel, onSubmit, children }: {
  title: string;
  onCancel: () => void;
  onSubmit?: () => void;
  children: ReactNode;
}) {
  return (
    <div className="paint-veil" onKeyDown={(e) => {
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
  onDone: (size: { width: number; height: number } | null) => void;
}) {
  const [percent, setPercent] = useState(false);
  const [kept, setKept] = useState(scaling);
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
    <Dialog title={title} onCancel={() => onDone(null)} onSubmit={() => onDone({ width: pixels('width'), height: pixels('height') })}>
      {scaling && (
        <div className="paint-units">
          <label><input type="radio" name="units" checked={!percent} onChange={() => units(false)} /> Pixels</label>
          <label><input type="radio" name="units" checked={percent} onChange={() => units(true)} /> Percentage</label>
        </div>
      )}
      {box('width', 'Width')}
      {box('height', 'Height')}
      {scaling && (
        <label><input type="checkbox" checked={kept} onChange={(e) => keep(e.target.checked)} /> Keep the proportions</label>
      )}
      <p>{pixels('width')} × {pixels('height')} pixels</p>
      <div className="paint-buttons">
        <button type="submit">OK</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}

/** For a browser that saves only to the downloads folder: the name and the kind of file. */
export function NameDialog({ name, onDone }: { name: string; onDone: (name: string | null) => void }) {
  const [typed, setTyped] = useState(name.replace(/\.(png|jpe?g|jfif|gif)$/i, ''));
  const [kind, setKind] = useState<Kind>(kindOf(name) ?? 'PNG');
  return (
    <Dialog title="Save As" onCancel={() => onDone(null)} onSubmit={() => onDone(named(typed.trim() || 'picture', kind))}>
      <label className="paint-side">Name
        <input type="text" value={typed} autoFocus onChange={(e) => setTyped(e.target.value)} />
      </label>
      <div className="paint-units">
        <label><input type="radio" name="kind" checked={kind === 'PNG'} onChange={() => setKind('PNG')} /> PNG</label>
        <label><input type="radio" name="kind" checked={kind === 'JPEG'} onChange={() => setKind('JPEG')} /> JPEG</label>
      </div>
      <p>It’s saved to your downloads folder.</p>
      <div className="paint-buttons">
        <button type="submit">Save</button>
        <button type="button" onClick={() => onDone(null)}>Cancel</button>
      </div>
    </Dialog>
  );
}
