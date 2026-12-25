// Special Relativity in DFramework Web: the same tutorial as the desktop's (RelativityView in
// dframework-relativity and dframework-relativity-fx). At the top the speed, typed or dragged, with the Lorentz
// factor and the speed in metres a second; under it the rocket at rest and moving, the two clocks, and the two
// graphs, all on one screen with no scrolling. How it works opens the background, with the equations.

import { useCallback, useEffect, useId, useRef, useState } from 'react';
import type { Colours, Pen } from '../cartridges/relativity/drawings';
import { canvasPen, drawClocks, drawLength, drawLengthGraph, drawTimeGraph } from '../cartridges/relativity/drawings';
import type { Relativity, Section } from '../cartridges/relativity/relativity';
import {
  TEXT, backgroundSections, fraction, lorentzFactorText, readSpeed, relativity, speedText,
} from '../cartridges/relativity/relativity';
import type { ScreenProps } from './screen';

/** Where the slider stops: 0 to 0.999, in thousandths. Typing goes closer to 1. */
const SLIDER_STEPS = 1000;

type Painter = (pen: Pen, width: number, height: number) => void;

/** The page's colours, from the theme's CSS variables, so the pictures follow light and dark. */
function colours(from: Element): Colours {
  const style = getComputedStyle(from);
  const v = (name: string, otherwise: string) => style.getPropertyValue(name).trim() || otherwise;
  const accent = v('--accent', '#2675bf');
  return {
    text: v('--fg', '#000000'),
    muted: v('--muted', '#8c8c8c'),
    grid: v('--border', '#c2c2c2'),
    accent,
    accentFill: `color-mix(in srgb, ${accent} 24%, transparent)`,
  };
}

/** One picture: a canvas the size of its box, drawn again when it's resized or what it shows changes. */
function Drawing({ paint, label, frame }: { paint: Painter; label: string; frame: number }) {
  const box = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);
  const [size, setSize] = useState({ width: 0, height: 0 });

  useEffect(() => {
    const element = box.current;
    if (!element || typeof ResizeObserver === 'undefined') {
      return undefined;
    }
    const observer = new ResizeObserver(([entry]) => {
      setSize({ width: Math.floor(entry.contentRect.width), height: Math.floor(entry.contentRect.height) });
    });
    observer.observe(element);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const element = canvas.current;
    const g = element?.getContext('2d');
    if (!element || !g || size.width <= 0 || size.height <= 0) {
      return;
    }
    const scale = window.devicePixelRatio || 1;
    element.width = Math.round(size.width * scale);
    element.height = Math.round(size.height * scale);
    g.setTransform(scale, 0, 0, scale, 0, 0);
    g.clearRect(0, 0, size.width, size.height);
    const style = getComputedStyle(element);
    const fontSize = parseFloat(style.fontSize) || 13;
    paint(canvasPen(g, style.fontFamily || 'sans-serif', fontSize, colours(element)), size.width, size.height);
  }, [paint, size, frame]);

  return (
    <div className="relativity-drawing" ref={box}>
      <canvas ref={canvas} role="img" aria-label={label} style={{ width: size.width, height: size.height }} />
    </div>
  );
}

/** How it works: the background, its equations, and the equations at the speed chosen. */
function Background({ at, onClose }: { at: Relativity; onClose: () => void }) {
  const titleId = useId();
  const close = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    close.current?.focus();
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);
  const sections: Section[] = backgroundSections(at);
  return (
    <div className="palette-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="relativity-background" role="dialog" aria-labelledby={titleId}>
        <h2 id={titleId}>{TEXT.BACKGROUND_TITLE}</h2>
        <div className="relativity-background-text">
          {sections.map((section) => (
            <section key={section.heading}>
              <h3>{section.heading}</h3>
              {groupItems(section).map((part, i) => (Array.isArray(part)
                ? <ul key={i}>{part.map((item) => <li key={item}>{item}</li>)}</ul>
                : part.kind === 'equation'
                  ? <p key={i} className="relativity-equation">{part.text}</p>
                  : <p key={i}>{part.text}</p>))}
            </section>
          ))}
        </div>
        <div className="relativity-background-buttons">
          <button type="button" ref={close} onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  );
}

/** A section's parts, with items next to each other gathered into one list. */
function groupItems(section: Section): (Section['parts'][number] | string[])[] {
  const grouped: (Section['parts'][number] | string[])[] = [];
  for (const part of section.parts) {
    const last = grouped[grouped.length - 1];
    if (part.kind === 'item') {
      if (Array.isArray(last)) {
        last.push(part.text);
      } else {
        grouped.push([part.text]);
      }
    } else {
      grouped.push(part);
    }
  }
  return grouped;
}

export function RelativityScreen(_props: ScreenProps) {
  const speedId = useId();
  const [typed, setTyped] = useState('0.8');
  const [at, setAt] = useState<Relativity>(() => relativity(0.8));
  const [problem, setProblem] = useState('');
  const [started, setStarted] = useState(() => performance.now());
  const [frame, setFrame] = useState(0);
  const [backgroundOpen, setBackgroundOpen] = useState(false);

  // The clocks run while the screen is shown: a new frame every 40 milliseconds, as on the desktop.
  useEffect(() => {
    const timer = window.setInterval(() => setFrame((f) => f + 1), 40);
    return () => window.clearInterval(timer);
  }, []);

  const restart = useCallback(() => {
    setStarted(performance.now());
    setFrame((f) => f + 1);
  }, []);

  const show = (next: Relativity) => {
    setAt(next);
    setProblem('');
    restart();
  };

  const type = (text: string) => {
    setTyped(text);
    const result = readSpeed(text);
    if (result.ok) {
      show(result.at);
    } else {
      setProblem(result.problem);
    }
  };

  const drag = (value: number) => {
    const next = relativity(Math.round(value) / SLIDER_STEPS);
    setTyped(fraction(next.speed));
    show(next);
  };

  const restSeconds = Math.max(0, (performance.now() - started) / 1000);
  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const sliderValue = Math.min(SLIDER_STEPS - 1, Math.round(at.speed * SLIDER_STEPS));

  const length = useCallback<Painter>((pen, w, h) => drawLength(pen, w, h, at), [at]);
  const clocks = useCallback<Painter>((pen, w, h) => drawClocks(pen, w, h, at, restSeconds),
    // A new frame draws the clocks again; restSeconds is read as each frame is drawn.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [at, frame, started]);
  const lengthGraph = useCallback<Painter>((pen, w, h) => drawLengthGraph(pen, w, h, at), [at]);
  const timeGraph = useCallback<Painter>((pen, w, h) => drawTimeGraph(pen, w, h, at), [at]);

  return (
    <section className="screen relativity-screen">
      <p className="relativity-intro">{TEXT.INTRO}</p>
      <div className="relativity-speed">
        <label htmlFor={speedId}>{TEXT.SPEED_LABEL}:</label>
        <input id={speedId} type="text" size={8} value={typed} placeholder={TEXT.SPEED_PROMPT} title={TEXT.SPEED_HELP}
          aria-invalid={problem !== ''} aria-describedby={`${speedId}-numbers`}
          onChange={(e) => type(e.target.value)} />
        <input type="range" min={0} max={SLIDER_STEPS - 1} value={sliderValue} aria-label={TEXT.SPEED_LABEL}
          title={TEXT.SPEED_HELP} onChange={(e) => drag(Number(e.target.value))} />
        <button type="button" onClick={restart}>{TEXT.RESTART_CLOCKS}</button>
        <button type="button" onClick={() => setBackgroundOpen(true)}
          title={`${TEXT.BACKGROUND_TITLE}, with the equations and the Lorentz factor`}>{TEXT.BACKGROUND_BUTTON}</button>
      </div>
      <div className="relativity-numbers" id={`${speedId}-numbers`}>
        <strong className="relativity-factor">{lorentzFactorText(at)}</strong>
        {problem
          ? <span className="problem" role="alert">{problem}</span>
          : <span>{speedText(at)}</span>}
      </div>
      <div className="relativity-pictures">
        <Drawing paint={length} label={`${TEXT.LENGTH_HEADING}: ${TEXT.AT_REST} and ${TEXT.MOVING}`} frame={0} />
        <Drawing paint={clocks} label={`${TEXT.TIME_HEADING}: ${TEXT.CLOCK_AT_REST} and ${TEXT.MOVING_CLOCK}`} frame={frame} />
        <Drawing paint={lengthGraph} label={TEXT.LENGTH_GRAPH} frame={0} />
        <Drawing paint={timeGraph} label={TEXT.TIME_GRAPH} frame={0} />
      </div>
      <p className="muted relativity-note">{TEXT.GRAPHS_NOTE}</p>
      {backgroundOpen && <Background at={at} onClose={closeBackground} />}
    </section>
  );
}
