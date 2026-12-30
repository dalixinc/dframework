// A document's pages, one under another. The server says what's on each, and this only draws it, and says what was typed and
// clicked. The words go into a box nobody sees, at the cursor, so that input methods and the clipboard work as in any page.

import { useCallback, useEffect, useLayoutEffect, useRef, useState, type ClipboardEvent, type KeyboardEvent, type PointerEvent } from 'react';
import type { Action, Box, Face, Op, PageDrawn, State } from './api';

/** Around each page, in pixels. */
const GAP = 14;
/** How many pixels a point is at 100%. */
export const FULL = 96 / 72;
const HOLD = 9;
/** How many points a centimetre is. */
const CM = 72 / 2.54;
const MAC = navigator.platform.startsWith('Mac');

export const css = (rgb: number) => `#${(rgb & 0xffffff).toString(16).padStart(6, '0')}`;

/** Fonts and pictures that have come from the server, for as long as this page is open. */
export class Stock {
  private readonly faces = new Map<number, Face>();
  private readonly pictures = new Map<string, HTMLImageElement>();
  /** Runs when something has arrived. */
  arrived = () => {};

  constructor(private readonly fontUrl: (n: number) => string, private readonly pictureUrl: (id: string, n: string) => string) {}

  need(faces: Face[]) {
    for (const face of faces) {
      if (!this.faces.has(face.n)) {
        this.faces.set(face.n, face);
        // A browser can only take the first font out of a file with several, so for the rest it looks for its own.
        if (face.index === 0 && typeof FontFace !== 'undefined') {
          new FontFace(`office-${face.n}`, `url(${this.fontUrl(face.n)})`).load().then((font) => {
            document.fonts.add(font);
            this.arrived();
          }, () => { /* its own font of that name will do */ });
        }
      }
    }
  }

  face = (n: number) => this.faces.get(n);

  /** Null until it's here. */
  picture(id: string, n: string): HTMLImageElement | null {
    let image = this.pictures.get(n);
    if (!image) {
      image = new Image();
      image.onload = () => this.arrived();
      image.src = this.pictureUrl(id, n);
      this.pictures.set(n, image);
    }
    return image.complete && image.naturalWidth > 0 ? image : null;
  }
}

export function draw(g: CanvasRenderingContext2D, ops: Op[], stock: Stock, id: string) {
  for (const op of ops) {
    if (op[0] === 'b') {
      g.fillStyle = css(op[5]);
      g.fillRect(op[1], op[2], op[3], op[4]);
    } else if (op[0] === 'p') {
      const picture = stock.picture(id, op[1]);
      if (picture) {
        g.drawImage(picture, op[2], op[3], op[4], op[5]);
      } else {
        g.fillStyle = '#ededed';
        g.fillRect(op[2], op[3], op[4], op[5]);
      }
    } else {
      const [, n, size, colour, base] = op;
      const face = stock.face(n);
      g.fillStyle = css(colour);
      g.font = `${size}px "office-${n}", "${face?.family.replace(/["\\]/g, '') ?? ''}", sans-serif`;
      for (let i = 5; i < op.length; i += 2) {
        const x = op[i] as number;
        const words = op[i + 1] as string;
        if (face?.lean) {
          g.save();
          g.transform(1, 0, -0.2, 1, x, base);
          g.fillText(words, 0, 0);
          g.restore();
        } else {
          g.fillText(words, x, base);
        }
        if (face?.thicken) {
          g.fillText(words, x + size / 30, base);
        }
      }
    }
  }
}

function Paper({ id, drawn, width, height, scale, stock, arrivals }: {
  id: string; drawn: PageDrawn; width: number; height: number; scale: number; stock: Stock; arrivals: number;
}) {
  const canvas = useRef<HTMLCanvasElement>(null);
  useLayoutEffect(() => {
    const paper = canvas.current!;
    const fine = scale * (window.devicePixelRatio || 1);
    paper.width = Math.round(width * fine);
    paper.height = Math.round(height * fine);
    const g = paper.getContext('2d');
    if (g) {
      g.scale(fine, fine);
      g.textBaseline = 'alphabetic';
      draw(g, drawn.ops, stock, id);
    }
  }, [id, drawn, width, height, scale, stock, arrivals]);
  return <canvas ref={canvas} aria-hidden="true" />;
}

/** Where a key takes the cursor, as on the desktop, or null. */
export function moveFor(e: { key: string; ctrlKey: boolean; altKey: boolean; metaKey: boolean }, mac = MAC): string | null {
  if (mac && e.metaKey) {
    return { ArrowLeft: 'LINE_START', ArrowRight: 'LINE_END', ArrowUp: 'START', ArrowDown: 'END', Home: 'START', End: 'END' }[e.key] ?? null;
  }
  if (mac ? e.altKey : e.ctrlKey) {
    return { ArrowLeft: 'WORD_LEFT', ArrowRight: 'WORD_RIGHT', Home: 'START', End: 'END' }[e.key] ?? null;
  }
  if (e.ctrlKey || e.altKey || e.metaKey) {
    return null;
  }
  return { ArrowLeft: 'LEFT', ArrowRight: 'RIGHT', ArrowUp: 'UP', ArrowDown: 'DOWN', Home: 'LINE_START', End: 'LINE_END', PageUp: 'SCREEN_UP', PageDown: 'SCREEN_DOWN' }[e.key] ?? null;
}

export interface PagesProps {
  state: State;
  /** The pages that have come so far, by number. */
  pages: Map<number, PageDrawn>;
  /** Percent, or 0 for as large as fits. */
  zoom: number;
  stock: Stock;
  arrivals: number;
  send: (...actions: Action[]) => void;
  /** Which pages show now. */
  onShowing: (first: number, last: number) => void;
  onPercent: (percent: number) => void;
  onCopy: (cut: boolean) => void;
  onPaste: (data: DataTransfer) => void;
  onDropped: (data: DataTransfer) => void;
}

export function Pages({ state, pages, zoom, stock, arrivals, send, onShowing, onPercent, onCopy, onPaste, onDropped }: PagesProps) {
  const scroll = useRef<HTMLDivElement>(null);
  const keys = useRef<HTMLTextAreaElement>(null);
  const [room, setRoom] = useState({ width: 700, height: 500, top: 0 });
  const [focused, setFocused] = useState(false);
  const [composing, setComposing] = useState('');
  /** The corner of a picture that's held, and how large it would be. */
  const held = useRef<{ corner: number; from: Box; x: number; y: number } | null>(null);
  const [outline, setOutline] = useState<Box | null>(null);
  const selecting = useRef(false);
  /** The last press, as a pointer event doesn't say how many clicks it makes. */
  const clicks = useRef({ n: 0, x: 0, y: 0, when: 0 });

  const { width, height } = state.page;
  const scale = zoom ? zoom / 100 * FULL : Math.min(FULL, Math.max(0.25, (room.width - 2 * GAP) / width));
  const step = height * scale + GAP;
  const first = Math.min(state.pages - 1, Math.max(0, Math.floor((room.top - GAP) / step)));
  const last = Math.min(state.pages - 1, Math.max(first, Math.floor((room.top + room.height) / step)));

  useEffect(() => onShowing(first, last), [first, last, onShowing]);
  useEffect(() => onPercent(Math.round(scale / FULL * 100)), [scale, onPercent]);

  const measure = useCallback(() => {
    const box = scroll.current;
    if (box) {
      setRoom((was) => was.width === box.clientWidth && was.height === box.clientHeight && was.top === box.scrollTop ? was
        : { width: box.clientWidth || 700, height: box.clientHeight || 500, top: box.scrollTop });
    }
  }, []);
  useLayoutEffect(() => {
    measure();
    if (typeof ResizeObserver === 'undefined') {
      return;
    }
    const watch = new ResizeObserver(measure);
    watch.observe(scroll.current!);
    return () => watch.disconnect();
  }, [measure]);

  // The cursor is kept in sight when it moves, but not when only the scroll bar does.
  const { caret } = state;
  useLayoutEffect(() => {
    const box = scroll.current!;
    const top = GAP + caret.page * step + caret.y * scale;
    const bottom = top + caret.height * scale;
    if (top - 12 < box.scrollTop) {
      box.scrollTop = Math.max(0, top - 12);
    } else if (bottom + 12 > box.scrollTop + box.clientHeight && box.clientHeight > 0) {
      box.scrollTop = bottom + 12 - box.clientHeight;
    }
    measure();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state.id, caret.page, caret.x, caret.y, scale]);

  // ---- the pointer -------------------------------------------------------------------------

  const at = (e: PointerEvent, page?: number) => {
    const box = scroll.current!.getBoundingClientRect();
    const y = e.clientY - box.top + scroll.current!.scrollTop;
    const n = page ?? Math.min(state.pages - 1, Math.max(0, Math.floor((y - GAP / 2) / step)));
    const left = Math.max(GAP, (room.width - width * scale) / 2);
    return { page: n, x: (e.clientX - box.left + scroll.current!.scrollLeft - left) / scale, y: (y - GAP - n * step) / scale };
  };

  const press = (e: PointerEvent) => {
    keys.current?.focus({ preventScroll: true });
    if (e.button === 2) {
      send({ do: 'menu', ...at(e) });
      return;
    }
    if (e.button !== 0) {
      return;
    }
    e.preventDefault();
    scroll.current!.setPointerCapture?.(e.pointerId);
    const corner = (e.target as HTMLElement).dataset.corner;
    if (corner !== undefined && state.picture) {
      const { x, y } = at(e, state.picture.page);
      held.current = { corner: Number(corner), from: state.picture.box, x, y };
      return;
    }
    const before = clicks.current;
    const near = e.timeStamp - before.when < 450 && Math.hypot(e.clientX - before.x, e.clientY - before.y) < 6 && !e.shiftKey;
    const n = near ? before.n % 3 + 1 : 1;
    clicks.current = { n, x: e.clientX, y: e.clientY, when: e.timeStamp };
    if (n === 3) {
      send({ do: 'paragraph', ...at(e) });
    } else if (n === 2) {
      send({ do: 'word', ...at(e) });
    } else {
      selecting.current = true;
      send({ do: 'click', ...at(e), extend: e.shiftKey });
    }
  };

  const drag = (e: PointerEvent) => {
    if (held.current && state.picture) {
      const { corner, from: [left, top, wide, high] } = held.current;
      const { x, y } = at(e, state.picture.page);
      const right = corner % 2 === 1;
      const below = corner >= 2;
      // It keeps its shape, and goes by whichever way it's been taken further.
      const across = right ? x - left : left + wide - x;
      const down = below ? y - top : top + high - y;
      const [, , leftSide, rightSide] = state.page.margins;
      const most = width - (leftSide + rightSide) * CM;
      const now = Math.min(most, Math.max(10, across, down * wide / high));
      const tall = now * high / wide;
      setOutline([right ? left : left + wide - now, below ? top : top + high - tall, now, tall]);
    } else if (selecting.current && e.buttons & 1) {
      send({ do: 'click', ...at(e), extend: true });
    }
  };

  const release = () => {
    if (held.current && outline) {
      send({ do: 'resize', width: outline[2] });
    }
    held.current = null;
    selecting.current = false;
    setOutline(null);
  };

  // ---- the keys ----------------------------------------------------------------------------

  const key = (e: KeyboardEvent) => {
    if (e.nativeEvent.isComposing) {
      return;
    }
    const move = moveFor(e);
    const none = !e.ctrlKey && !e.altKey && !e.metaKey;
    const word = MAC ? e.altKey : e.ctrlKey;
    let action: Action | null = null;
    if (move) {
      action = { do: 'move', to: move, extend: e.shiftKey, height: room.height / scale };
    } else if (e.key === 'Enter' && none) {
      action = { do: e.shiftKey ? 'line' : 'enter' };
    } else if (e.key === 'Tab' && none) {
      action = { do: 'tab', back: e.shiftKey };
    } else if (e.key === 'Escape' && none) {
      keys.current?.blur();   // so that Tab can go to the buttons
      return;
    } else if ((e.key === 'Backspace' || e.key === 'Delete' && !e.shiftKey) && (none || word)) {
      action = { do: 'delete', forward: e.key === 'Delete', word };
    }
    if (action) {
      e.preventDefault();
      e.stopPropagation();
      send(action);
    }
  };

  const typed = (text: string) => {
    if (keys.current) {
      keys.current.value = '';
    }
    if (text) {
      send({ do: 'type', text });
    }
  };

  const copy = (e: ClipboardEvent, cut: boolean) => {
    e.preventDefault();
    onCopy(cut);
  };

  const shown = [...pages.values()].filter((page) => page.n >= first && page.n <= last);
  const picture = outline ?? state.picture?.box;
  const place = ([x, y, w, h]: Box) => ({ left: x * scale, top: y * scale, width: w * scale, height: h * scale });
  return (
    <div ref={scroll} className="verba-scroll" onScroll={measure} onPointerDown={press} onPointerMove={drag} onPointerUp={release} onPointerCancel={release}
      onDragOver={(e) => e.preventDefault()}
      onDrop={(e) => {
        e.preventDefault();
        send({ do: 'click', ...at(e as unknown as PointerEvent), extend: false });
        onDropped(e.dataTransfer);
      }}>
      <div className="verba-stack" style={{ width: Math.max(room.width, width * scale + 2 * GAP), height: GAP + state.pages * step }}>
        {Array.from({ length: last - first + 1 }, (_, i) => first + i).map((n) => {
          const drawn = shown.find((page) => page.n === n);
          return (
            <div key={n} className="verba-page" style={{ left: Math.max(GAP, (room.width - width * scale) / 2), top: GAP + n * step, width: width * scale, height: height * scale }}>
              {drawn && <Paper id={state.id} drawn={drawn} width={width} height={height} scale={scale} stock={stock} arrivals={arrivals} />}
              {state.marked.filter((each) => each.page === n).flatMap((each) => each.boxes).map((box, i) => <div key={i} className="verba-marked" style={place(box)} />)}
              {state.picture?.page === n && picture && (
                <div className="verba-picture" style={place(picture)}>
                  {[0, 1, 2, 3].map((corner) => (
                    <div key={corner} data-corner={corner} className={corner === 0 || corner === 3 ? 'verba-corner' : 'verba-corner verba-up'} style={{
                      width: HOLD, height: HOLD, left: corner % 2 ? `calc(100% - ${HOLD / 2}px)` : -HOLD / 2, top: corner >= 2 ? `calc(100% - ${HOLD / 2}px)` : -HOLD / 2,
                    }} />
                  ))}
                </div>
              )}
              {caret.page === n && focused && !state.selected && !composing && (
                <div key={`${caret.x} ${caret.y} ${state.status}`} className="verba-caret" style={{ left: caret.x * scale, top: caret.y * scale, height: caret.height * scale }} />
              )}
            </div>
          );
        })}
        <textarea ref={keys} className={composing ? 'verba-keys verba-composing' : 'verba-keys'} aria-label="Document" aria-description={state.status}
          autoFocus autoCapitalize="sentences" autoComplete="off" spellCheck={false} rows={1}
          style={{
            left: Math.max(GAP, (room.width - width * scale) / 2) + caret.x * scale, top: GAP + caret.page * step + caret.y * scale,
            height: caret.height * scale, fontSize: caret.height * scale * 0.8,
          }}
          onFocus={() => setFocused(true)} onBlur={() => setFocused(false)} onKeyDown={key}
          onCompositionStart={() => setComposing(' ')} onCompositionUpdate={(e) => setComposing(e.data || ' ')}
          onCompositionEnd={(e) => {
            setComposing('');
            typed(e.data);
          }}
          onInput={(e) => !(e.nativeEvent as InputEvent).isComposing && typed(e.currentTarget.value)}
          onCopy={(e) => copy(e, false)} onCut={(e) => copy(e, true)}
          onPaste={(e) => {
            e.preventDefault();
            onPaste(e.clipboardData);
          }} />
      </div>
    </div>
  );
}
