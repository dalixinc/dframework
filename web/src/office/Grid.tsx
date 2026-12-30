// A sheet's cells, with their headings. The server says what's in them, and this draws it, and says what was clicked. The sheet
// is white in every theme, as it is on paper. Scrolling only draws again: the server is asked once new cells come near.

import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState, type ClipboardEvent, type KeyboardEvent, type PointerEvent, type RefObject } from 'react';
import type { Action, Op } from './api';
import type { BookState } from './books';
import { draw, FULL, type Stock } from './Pages';
import { areaName, has, letters, meets, Pointing, Sight, wholeColumns, wholeRows, type Area, type Box, type Hit, type Laid, type Pane, type Words } from './sight';

const MAC = navigator.platform.startsWith('Mac');
const ROUND = '#1f6fd6';
const SHADE = 'rgb(31 111 214 / 18%)';
const HEADED = 'rgb(31 111 214 / 28%)';
/** How large the words in a cell are, in points, unless it says otherwise. */
const SIZE = 10;
const LINE = 1.4;
/** Browsers can't make a box as tall as a whole sheet, so this much of it is there at a time, in pixels. */
export const TALLEST = 8_000_000;
const EDGE = 50_000;
/** A part's rows and columns, as the server draws them. */
const BAND = 40;
const STRIP = 10;

/** How it's being typed: over what was there, when an arrow key finishes it, or within it, when that moves the cursor. */
export interface Typing { how: 'OVER' | 'WITHIN'; text: string }

export interface Drawn { area: Area; key: string; ops: Op[] }

export interface GridProps {
  state: BookState;
  laid: Laid;
  parts: Drawn[];
  /** Percent. */
  zoom: number;
  dark: boolean;
  stock: Stock;
  arrivals: number;
  scroll: [number, number];
  onScroll: (left: number, top: number) => void;
  /** Which rows and columns show now, and how many rows a screen is. */
  onSight: (rows: [number, number], columns: [number, number], screen: number) => void;
  typing: Typing | null;
  cell: RefObject<HTMLInputElement | null>;
  formula: RefObject<HTMLInputElement | null>;
  onType: (text: string, caret?: number) => void;
  /** Starts typing with this in the cell. */
  onBegin: (text: string) => void;
  onEdit: () => void;
  /** Puts what's typed in its cell, and then does these. */
  run: (...actions: Action[]) => void;
  onTypingKey: (e: KeyboardEvent) => boolean;
  onCopy: (cut: boolean) => void;
  onPaste: (data: DataTransfer) => void;
  onDropped: (files: File[]) => void;
  onMenu: (x: number, y: number) => void;
}

/** Where a key goes in the cells, or null. */
export function gridKey(e: { key: string; ctrlKey: boolean; altKey: boolean; metaKey: boolean; shiftKey: boolean }, screen: number, mac = MAC): Action | null {
  const main = mac ? e.metaKey : e.ctrlKey;
  const extend = e.shiftKey;
  if (e.altKey || (mac ? e.ctrlKey : e.metaKey)) {
    return null;
  }
  const arrow = { ArrowUp: 'UP', ArrowDown: 'DOWN', ArrowLeft: 'LEFT', ArrowRight: 'RIGHT' }[e.key];
  if (arrow) {
    return { do: 'move', to: main ? `FAR_${arrow}` : arrow, extend };
  }
  if (e.key === 'Home') {
    return { do: 'home', all: main, extend };
  }
  if (main) {
    return e.key === 'End' ? { do: 'end', extend } : null;
  }
  switch (e.key) {
    case 'PageUp': return { do: 'screen', rows: -screen, extend };
    case 'PageDown': return { do: 'screen', rows: screen, extend };
    case 'Enter': return { do: 'next', across: false, back: extend };
    case 'Tab': return { do: 'next', across: true, back: extend };
    case 'Delete': case 'Backspace': return { do: 'clear' };
    default: return null;
  }
}

/** Only what can be seen, as there can be much more in a part. */
const inSight = (ops: Op[], top: number, bottom: number) => ops.filter((op) => op[0] === 'w' ? op[4] + op[2] >= top && op[4] - op[2] * 1.5 <= bottom
  : op[0] !== 'b' || op[2] + op[4] >= top && op[2] <= bottom);

function paint(g: CanvasRenderingContext2D, sight: Sight, { state, parts, stock }: GridProps, colours: { back: string; fore: string }) {
  const clip = (box: Box) => {
    g.beginPath();
    g.rect(box.x, box.y, box.wide, box.high);
    g.clip();
  };
  const { scale } = sight;
  const panes = sight.panes();
  g.fillStyle = '#fff';
  g.fillRect(0, 0, sight.wide, sight.high);
  g.textBaseline = 'alphabetic';
  g.textAlign = 'left';
  for (const pane of panes) {
    for (const part of parts.filter((each) => meets(each.area, pane.area))) {
      const box = sight.box(pane, part.area);
      g.save();
      clip(pane.box);
      clip(box);
      g.translate(box.x, box.y);
      g.scale(scale, scale);
      draw(g, inSight(part.ops, (pane.box.y - box.y) / scale, (pane.box.y + pane.box.high - box.y) / scale), stock, state.id);
      g.restore();
    }
    g.save();
    clip(pane.box);
    selected(g, sight, pane, state);
    g.restore();
  }
  headings(g, sight, panes, state, colours);
}

/** As much of it as is seen, as a whole column is very long. */
function seen(box: Box, sight: Sight): [number, number, number, number] {
  const x = Math.max(box.x, -10);
  const y = Math.max(box.y, -10);
  return [x, y, Math.min(box.x + box.wide, sight.wide + 10) - x, Math.min(box.y + box.high, sight.high + 10) - y];
}

function selected(g: CanvasRenderingContext2D, sight: Sight, pane: Pane, state: BookState) {
  const { area, holding, row, column } = state;
  g.strokeStyle = ROUND;
  if (meets(area, pane.area)) {
    const all = seen(sight.box(pane, area), sight);
    if (areaName(area) !== areaName([row, column, row, column])) {
      g.fillStyle = SHADE;
      g.beginPath();
      g.rect(...all);
      if (has(pane.area, row, column)) {
        const one = sight.box(pane, [row, column, row, column]);
        g.rect(one.x, one.y, one.wide, one.high);
      }
      g.fill('evenodd');
    }
    g.lineWidth = 2;
    g.strokeRect(...all);
  }
  if (holding && meets(holding, pane.area)) {
    g.lineWidth = 1.5;
    g.setLineDash([5, 3]);
    g.strokeRect(...seen(sight.box(pane, holding), sight));
    g.setLineDash([]);
  }
}

function headings(g: CanvasRenderingContext2D, sight: Sight, panes: Pane[], { area, frozen }: BookState, { back, fore }: { back: string; fore: string }) {
  const { headWide, headHigh } = sight;
  g.fillStyle = back;
  g.fillRect(0, 0, sight.wide, headHigh);
  g.fillRect(0, 0, headWide, sight.high);
  g.font = `${9 * sight.scale}px sans-serif`;
  g.textAlign = 'center';
  g.textBaseline = 'middle';
  const heading = (box: Box, within: Box, words: string, on: boolean) => {
    g.save();
    for (const each of [within, box]) {
      g.beginPath();
      g.rect(each.x, each.y, each.wide, each.high);
      g.clip();
    }
    if (on) {
      g.fillStyle = HEADED;
      g.fillRect(box.x, box.y, box.wide, box.high);
    }
    g.fillStyle = fore;
    g.globalAlpha = 0.24;
    g.fillRect(box.x + box.wide - 1, box.y, 1, box.high);
    g.fillRect(box.x, box.y + box.high - 1, box.wide, 1);
    g.globalAlpha = 1;
    g.fillText(words, box.x + box.wide / 2, box.y + box.high / 2 + 0.5);
    g.restore();
  };
  for (const pane of panes) {
    const [top, left, bottom, right] = pane.area;
    if (pane.box.y <= headHigh + 0.01) {
      for (let column = left; column <= right; column++) {
        const box = sight.box(pane, [top, column, top, column]);
        heading({ ...box, y: 0, high: headHigh }, { ...pane.box, y: 0, high: headHigh }, letters(column), column >= area[1] && column <= area[3]);
      }
    }
    if (pane.box.x <= headWide + 0.01) {
      for (let row = top; row <= bottom; row++) {
        const box = sight.box(pane, [row, left, row, left]);
        if (box.high > 0.5) {
          heading({ ...box, x: 0, wide: headWide }, { ...pane.box, x: 0, wide: headWide }, String(row + 1), row >= area[0] && row <= area[2]);
        }
      }
    }
  }
  const last = panes.at(-1)?.box;   // the part that scrolls
  g.fillStyle = '#808080';
  if (last && frozen[0]) {
    g.fillRect(0, last.y - 1, sight.wide, 1.5);
  }
  if (last && frozen[1]) {
    g.fillRect(last.x - 1, 0, 1.5, sight.high);
  }
}

export function Grid(props: GridProps) {
  const { state, laid, parts, zoom, dark, arrivals, scroll, onScroll, onSight, typing, cell, formula, onType, onBegin, onEdit, run } = props;
  const box = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);
  const [room, setRoom] = useState({ wide: 700, high: 400 });
  /** How many pixels of the sheet are above the box that scrolls, as it can't hold them all. */
  const above = useRef(0);
  const clicks = useRef({ n: 0, x: 0, y: 0, when: 0 });
  const from = useRef<{ hit: Hit; at: number; was: number } | null>(null);
  const pointing = useRef(new Pointing());
  const points = useRef(false);
  const touch = useRef(false);

  const scale = zoom / 100 * FULL;
  const [left, top] = scroll;
  const sight = useMemo(() => new Sight(laid, scale, room.wide, room.high, left, top).scrolled(left, top), [laid, scale, room, left, top]);

  // ---- scrolling ---------------------------------------------------------------------------

  useLayoutEffect(() => {
    const measure = () => {
      const { clientWidth, clientHeight } = box.current!;
      setRoom((was) => was.wide === (clientWidth || 700) && was.high === (clientHeight || 400) ? was : { wide: clientWidth || 700, high: clientHeight || 400 });
    };
    measure();
    if (typeof ResizeObserver === 'undefined') {
      return;
    }
    const watch = new ResizeObserver(measure);
    watch.observe(box.current!);
    return () => watch.disconnect();
  }, []);

  const down = sight.top * scale;
  const near = down - above.current;
  if (near < (above.current > 0 ? EDGE : 0) || near > TALLEST - EDGE) {
    above.current = Math.max(0, down - TALLEST / 2);
  }
  const longest = sight.longest();
  const wide = room.wide + (longest.across - sight.seenAcross()) * scale;
  const high = room.high + Math.min(TALLEST, (longest.down - sight.seenDown()) * scale - above.current);
  useLayoutEffect(() => {
    const it = box.current!;
    if (Math.abs(it.scrollLeft - sight.left * scale) > 1) {
      it.scrollLeft = sight.left * scale;
    }
    if (Math.abs(it.scrollTop + above.current - sight.top * scale) > 1) {
      it.scrollTop = sight.top * scale - above.current;
    }
  }, [sight, scale, wide, high]);

  const scrolled = () => {
    const { scrollLeft, scrollTop } = box.current!;
    const across = Math.abs(scrollLeft - sight.left * scale) > 1 ? scrollLeft / scale : sight.left;
    const along = Math.abs(scrollTop + above.current - sight.top * scale) > 1 ? (scrollTop + above.current) / scale : sight.top;
    if (across !== sight.left || along !== sight.top) {
      onScroll(across, along);
    }
  };

  const [firstRow, firstColumn, lastRow, lastColumn] = sight.panes().at(-1)?.area ?? [0, 0, 0, 0];
  const screen = sight.screen();
  const near4 = [firstRow / BAND, lastRow / BAND, firstColumn / STRIP, lastColumn / STRIP].map(Math.floor).join();
  useEffect(() => {
    onSight([firstRow, lastRow], [firstColumn, lastColumn], screen);
    // Only once it comes near other parts.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [near4, screen, onSight]);

  // It's kept in sight when it moves, but not when only the scroll bar does.
  useLayoutEffect(() => {
    if (state.reveal) {
      const to = state.home && state.home.sheet === state.sheet ? sight.showing(state.home.row, state.home.column) : sight.showing(state.toRow, state.toColumn);
      if (to.left !== sight.left || to.top !== sight.top) {
        onScroll(to.left, to.top);
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state]);

  useLayoutEffect(() => {
    const paper = canvas.current!;
    const fine = window.devicePixelRatio || 1;
    paper.width = Math.round(room.wide * fine);
    paper.height = Math.round(room.high * fine);
    const g = paper.getContext('2d');
    if (g) {
      const style = getComputedStyle(paper);
      g.scale(fine, fine);
      paint(g, sight, props, { back: style.getPropertyValue('--bg') || '#eee', fore: style.color || '#000' });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [sight, state, parts, room, dark, arrivals]);

  // ---- the pointer -------------------------------------------------------------------------

  const place = (e: { clientX: number; clientY: number }) => {
    const edge = canvas.current!.getBoundingClientRect();
    return [e.clientX - edge.left, e.clientY - edge.top] as const;
  };
  const focus = () => cell.current?.focus({ preventScroll: true });

  const select = (hit: Hit, extend: boolean): Action => hit.on === 'CELL' ? { do: 'select', row: hit.row, column: hit.column, extend }
    : hit.on === 'CORNER' ? { do: 'all' } : hit.on.startsWith('ROW') ? { do: 'rows', row: hit.row, extend } : { do: 'columns', column: hit.column, extend };

  const within = ({ on, row, column }: Hit) => on === 'CORNER' ? wholeRows(state.area) && wholeColumns(state.area)
    : on.startsWith('ROW') ? wholeRows(state.area) && has(state.area, row, 0) : on.startsWith('COLUMN') ? wholeColumns(state.area) && has(state.area, 0, column) : has(state.area, row, column);

  const start = (e: PointerEvent) => {
    const [x, y] = place(e);
    const hit = sight.at(x, y);
    from.current = null;
    points.current = false;
    const typed = document.activeElement === formula.current ? formula.current : cell.current;
    if (hit.on === 'CELL' && typing?.text.startsWith('=') && typed) {
      const sheet = state.home && state.home.sheet !== state.sheet ? state.sheets[state.sheet].quoted : '';
      const placed = pointing.current.start({ text: typing.text, caret: typed.selectionStart ?? typing.text.length }, sheet, hit.row, hit.column);
      if (placed) {
        put(placed);
        from.current = { hit, at: 0, was: 0 };
        points.current = true;
        return;
      }
    }
    pointing.current.stop();
    focus();
    const before = clicks.current;
    const again = e.timeStamp - before.when < 450 && Math.hypot(x - before.x, y - before.y) < 6 && before.n === 1 && !e.shiftKey;
    clicks.current = { n: again ? 2 : 1, x, y, when: e.timeStamp };
    const across = hit.on === 'COLUMN_EDGE';
    if (across || hit.on === 'ROW_EDGE') {
      if (again) {
        run(across ? { do: 'fit', column: hit.column } : { do: 'height', row: hit.row, points: null });
      } else {
        from.current = { hit, at: across ? x : y, was: across ? laid.columns.size(hit.column) : laid.rows.size(hit.row) };
      }
    } else if (again && hit.on === 'CELL') {
      onEdit();
    } else {
      from.current = { hit, at: 0, was: 0 };
      run(select(hit, e.shiftKey));
    }
  };
  const put = (words: Words) => onType(words.text, words.caret);

  const press = (e: PointerEvent) => {
    if (e.target === cell.current) {
      return;   // it moves the cursor in what's typed
    }
    if (e.button === 0) {
      // A finger scrolls, so it's only a press once it's let go without having moved.
      touch.current = e.pointerType === 'touch';
      if (!touch.current) {
        e.preventDefault();
        canvas.current!.setPointerCapture?.(e.pointerId);
        start(e);
      }
    }
  };

  const drag = (e: PointerEvent) => {
    const [x, y] = place(e);
    if (!from.current || touch.current || !(e.buttons & 1)) {
      const { on } = sight.at(x, y);
      canvas.current!.style.cursor = on === 'COLUMN_EDGE' ? 'col-resize' : on === 'ROW_EDGE' ? 'row-resize' : on === 'CELL' ? '' : 'default';
      return;
    }
    const to = sight.nearest(x, y);
    if (points.current) {
      put(pointing.current.drag(to.row, to.column));
    } else if (!from.current.hit.on.endsWith('EDGE') && from.current.hit.on !== 'CORNER') {
      run(select({ ...to, on: from.current.hit.on }, true));
    }
  };

  const release = (e: PointerEvent) => {
    if (touch.current) {
      touch.current = false;
      start(e);
    }
    const was = from.current;
    from.current = null;
    if (was?.hit.on.endsWith('EDGE')) {
      const [x, y] = place(e);
      const across = was.hit.on === 'COLUMN_EDGE';
      const moved = ((across ? x : y) - was.at) / scale;
      if (Math.abs(moved) > 0.5) {
        run(across ? { do: 'width', column: was.hit.column, points: was.was + moved } : { do: 'height', row: was.hit.row, points: was.was + moved });
      }
    }
  };

  // ---- the keys ----------------------------------------------------------------------------

  const key = (e: KeyboardEvent) => {
    if (e.nativeEvent.isComposing) {
      return;
    }
    if (typing) {
      if (props.onTypingKey(e)) {
        e.preventDefault();
        e.stopPropagation();
      }
      return;
    }
    let action = gridKey(e, screen);
    if (e.key === ' ' && e.ctrlKey && !e.shiftKey && !e.altKey) {
      action = { do: 'columns', column: state.column };
    } else if (e.key === 'Escape') {
      if (state.holding) {
        action = { do: 'letGo' };
      } else {
        cell.current?.blur();   // so that Tab can go to the buttons
        return;
      }
    }
    if (action) {
      e.preventDefault();
      e.stopPropagation();
      run(action);
    } else if (e.key === 'F2') {
      e.preventDefault();
      onEdit();
    }
  };

  // What's typed is over its cell, or in the formula bar alone while that's out of sight.
  const { home } = state;
  const at = !home || home.sheet === state.sheet ? sight.cell(home?.row ?? state.row, home?.column ?? state.column) : null;
  useEffect(() => {
    if (typing && !at && document.activeElement === cell.current) {
      formula.current?.focus({ preventScroll: true });
    }
  });
  const width = useCallback((text: string) => {
    const g = canvas.current?.getContext('2d');
    if (!g) {
      return text.length * 7;
    }
    g.save();
    g.font = `${SIZE * scale}px sans-serif`;
    const measured = g.measureText(text).width;
    g.restore();
    return measured;
  }, [scale]);
  const x = at ? at.x - 1 : 0;
  const mine = (e: ClipboardEvent, does: () => void) => {
    if (!typing) {
      e.preventDefault();
      does();
    }
  };

  return (
    <div ref={box} className="numeri-scroll" onScroll={scrolled} tabIndex={-1}
      onDragOver={(e) => e.preventDefault()}
      onDrop={(e) => {
        e.preventDefault();
        props.onDropped([...e.dataTransfer.files]);
      }}>
      <div style={{ width: wide, height: high }}>
        <div className="numeri-screen" style={{ width: room.wide, height: room.high }} onPointerDown={press} onPointerMove={drag} onPointerUp={release}
          onPointerCancel={() => { from.current = null; touch.current = false; }}
          onContextMenu={(e) => {
            if (e.target === cell.current || e.shiftKey) {
              return;   // the browser's own
            }
            e.preventDefault();
            e.stopPropagation();
            const hit = sight.at(...place(e));
            run(...within(hit) ? [] : [select(hit, false)]);
            props.onMenu(e.clientX, e.clientY);
          }}>
          <canvas ref={canvas} aria-hidden="true" />
          <input ref={cell} type="text" className={typing && at ? 'numeri-typing' : 'numeri-typing numeri-idle'} autoComplete="off" spellCheck={false} autoCapitalize="none"
            aria-label={typing ? "What's in the cell" : `${state.place} ${state.cell}`} aria-description={state.status} value={typing?.text ?? ''}
            style={{
              left: x, top: at ? at.y - 1 : 0, height: at ? at.high + 2 : 16, fontSize: SIZE * scale, lineHeight: LINE,
              width: at ? Math.max(at.wide + 2, Math.min(typing ? width(typing.text) + 16 : 0, room.wide - x)) : 16,
            }}
            onKeyDown={key} onChange={(e) => typing ? onType(e.target.value) : e.target.value && onBegin(e.target.value)}
            onCopy={(e) => mine(e, () => props.onCopy(false))} onCut={(e) => mine(e, () => props.onCopy(true))} onPaste={(e) => mine(e, () => props.onPaste(e.clipboardData))} />
        </div>
      </div>
    </div>
  );
}
