// The pieces DFramework Web's tutorials share, Special Relativity and Escape Velocity: a picture drawn with a Pen on
// a canvas the size of its box, in the theme's colours, and the How it works dialog.

import { useEffect, useId, useRef, useState } from 'react';
import type { Colours, Pen } from '../cartridges/relativity/drawings';
import { canvasPen } from '../cartridges/relativity/drawings';
import type { Section } from '../cartridges/relativity/relativity';

export type Painter = (pen: Pen, width: number, height: number) => void;

/** The page's colours, from the theme's CSS variables, so the pictures follow light and dark. */
export function colours(from: Element): Colours {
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
export function Drawing({ paint, label, frame }: { paint: Painter; label: string; frame: number }) {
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

/** How it works: a tutorial's background, in a dialog over its screen, closed with Close or Escape. */
export function Background({ title, sections, onClose }: { title: string; sections: Section[]; onClose: () => void }) {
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
  return (
    <div className="palette-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="relativity-background" role="dialog" aria-labelledby={titleId}>
        <h2 id={titleId}>{title}</h2>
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
