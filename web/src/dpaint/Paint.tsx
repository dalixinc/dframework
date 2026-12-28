// DPaint's one screen: what to do along the top, what to draw with on the left, and the picture. Each press and drag of
// the pointer goes to the server, one request at a time, and the pixels it sends back are shown.

import { useCallback, useEffect, useLayoutEffect, useRef, useState, type PointerEvent, type ReactNode } from 'react';
import { flatUrl } from '../core/icons';
import type { Brush, Info, PaintApi, Shown, State, Words } from './api';
import { best, canChoose, chooseToOpen, chooseWhereToSave, download, kindOf, named, write, type Handle } from './files';
import { FiltersDialog, NameDialog, Question, SizeDialog, WordsDialog } from './Dialogs';
import { Frames, Layers } from './Layers';

/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';
const hex = (rgb: number) => `#${rgb.toString(16).padStart(6, '0')}`;

export function Paint({ api, info, dark }: { api: PaintApi; info: Info; dark: boolean }) {
  const [state, setState] = useState<State | null>(null);
  const [brush, setBrush] = useState<Brush>({ tool: info.tools[0].id, colour: 0, thickness: 3, filled: false, matching: true });
  const [zoom, setZoom] = useState(100);
  const [name, setName] = useState('');
  const [place, setPlace] = useState('');
  const [problem, setProblem] = useState('');
  const [layers, setLayers] = useState(() => window.innerWidth > 640);
  const [playing, setPlaying] = useState(false);
  const [dialog, setDialog] = useState<ReactNode>(null);

  const canvas = useRef<HTMLCanvasElement>(null);
  const scroll = useRef<HTMLDivElement>(null);
  const id = useRef('');
  const latest = useRef<State | null>(null);
  const handle = useRef<Handle | null>(null);
  /** Requests wait for the one before. */
  const queue = useRef<Promise<unknown>>(Promise.resolve());
  const drawing = useRef(false);
  /** Where words will go once the button is let go. */
  const wordsAt = useRef<{ x: number; y: number } | null>(null);
  const lastWords = useRef<Words>({ words: '', font: 'SansSerif', size: 36, bold: false, italic: false });
  /** What has been said about what a file loses, so that it isn't said each time it's saved. */
  const told = useRef('');
  /** Where the pointer has been since the last request went. */
  const places = useRef<number[]>([]);
  /** The place in the picture to keep still while it's zoomed, and where that is in the window. */
  const still = useRef<{ x: number; y: number; left: number; top: number } | null>(null);

  const tool = info.tools.find((each) => each.id === brush.tool)!;

  const show = useCallback(({ state: now, pixels }: Shown) => {
    const paper = canvas.current;
    if (paper) {
      if (paper.width !== now.width || paper.height !== now.height) {
        paper.width = now.width;
        paper.height = now.height;
      }
      if (now.area.width > 0 && now.area.height > 0) {
        paper.getContext('2d')?.putImageData(new ImageData(pixels, now.area.width, now.area.height), now.area.x, now.area.y);
      }
    }
    latest.current = now;
    setState(now);
  }, []);

  /** Does this once everything before it is done. Resolves to whether it worked. */
  const inTurn = useCallback((work: () => Promise<Shown>, failed: (why: string) => void = setProblem): Promise<boolean> => {
    const turn = queue.current.then(async () => {
      try {
        show(await work());
        setProblem('');
        return true;
      } catch (e) {
        failed((e as Error).message);
        return false;
      }
    });
    queue.current = turn;
    return turn;
  }, [show]);
  const act = useCallback((route: string, asked?: object, failed?: (why: string) => void) => {
    if (route !== 'frame' && route !== 'here') {
      setPlaying(false);
    }
    return inTurn(() => api.act(id.current, route, asked), failed);
  }, [api, inTurn]);

  useEffect(() => {
    let gone = false;
    const mine = { id: '' };
    void inTurn(async () => {
      const first = await api.start();
      mine.id = first.state.id;
      if (gone) {
        api.close(mine.id);
      } else {
        id.current = mine.id;
      }
      return first;
    });
    const here = setInterval(() => id.current && !drawing.current && void act('here'), 60_000);
    const leave = () => mine.id && api.close(mine.id);
    // The browser can bring back a page as it was, but its picture has been let go.
    const back = (e: PageTransitionEvent) => e.persisted && location.reload();
    window.addEventListener('pagehide', leave);
    window.addEventListener('pageshow', back);
    return () => {
      gone = true;
      clearInterval(here);
      leave();
      window.removeEventListener('pagehide', leave);
      window.removeEventListener('pageshow', back);
    };
  }, [api, act, inTurn]);

  useEffect(() => {
    const ask = (e: BeforeUnloadEvent) => {
      if (latest.current?.changed) {
        e.preventDefault();
      }
    };
    window.addEventListener('beforeunload', ask);
    return () => window.removeEventListener('beforeunload', ask);
  }, []);

  const title = name || 'Untitled';
  useEffect(() => {
    document.title = `${state?.changed ? '• ' : ''}${title} - DPaint`;
  }, [title, state?.changed]);

  // ---- asking ------------------------------------------------------------------------------

  const ask = useCallback((heading: string, words: string, ...answers: string[]) => new Promise<string>((done) => {
    setDialog(<Question title={heading} words={words} answers={answers} onAnswer={(answer) => {
      setDialog(null);
      done(answer);
    }} />);
  }), []);
  const askSize = (heading: string, was: { width: number; height: number }, scaling: boolean) =>
    new Promise<{ width: number; height: number } | null>((done) => {
      setDialog(<SizeDialog title={heading} was={was} scaling={scaling} onDone={(size) => {
        setDialog(null);
        done(size);
      }} />);
    });
  const say = (heading: string) => (why: string) => void ask(heading, why, 'OK');

  // ---- files -------------------------------------------------------------------------------

  /** Saves it, and says whether it's saved now. */
  const save = async (asNew: boolean): Promise<boolean> => {
    let to = asNew ? null : handle.current;
    let called = name;
    try {
      if (!to && canChoose()) {
        to = await chooseWhereToSave(name || 'picture', best(latest.current, name));
        if (!to) {
          return false;
        }
      } else if (!to && (asNew || !name || kindOf(name) === null)) {
        const typed = await new Promise<string | null>((done) => {
          setDialog(<NameDialog name={name} best={best(latest.current, name)} onDone={(now) => {
            setDialog(null);
            done(now);
          }} />);
        });
        if (!typed) {
          return false;
        }
        called = typed;
      }
    } catch (e) {
      say("Can't Save")((e as Error).message);
      return false;
    }
    const target = to;
    const kind = kindOf(target?.name ?? called) ?? 'PNG';
    const done = await inTurn(async () => {
      const data = await api.file(id.current, kind);
      if (target) {
        await write(target, data);
        handle.current = target;
        setName(target.name);
      } else {
        download(named(called, kind), data);
        setName(named(called, kind));
      }
      return api.act(id.current, 'saved', { kind });
    }, say("Can't Save"));
    const lost = done ? latest.current?.notice ?? '' : '';
    if (done && lost !== told.current) {
      told.current = lost;
      if (lost) {
        await ask(target?.name ?? named(called, kind), lost, 'OK');
      }
    }
    return done;
  };

  /** Whether the picture can go: it's saved, or it doesn't need to be. */
  const mayLeave = async () => {
    await act('cancel');
    if (!latest.current?.changed) {
      return true;
    }
    const answer = await ask('Not Saved', `Save the changes to ${title}?`, 'Save', "Don't Save", 'Cancel');
    return answer === 'Save' ? save(false) : answer === "Don't Save";
  };

  const open = async () => {
    if (!await mayLeave()) {
      return;
    }
    let chosen: Awaited<ReturnType<typeof chooseToOpen>>;
    try {
      chosen = await chooseToOpen();
    } catch (e) {
      say("Can't Open It")((e as Error).message);
      return;
    }
    if (chosen && await inTurn(() => api.open(id.current, chosen.file), say(`Can't Open ${chosen.file.name}`))) {
      told.current = '';
      handle.current = kindOf(chosen.file.name) ? chosen.handle : null;
      setName(chosen.file.name);
      fit();
      if (latest.current?.notice) {
        say(chosen.file.name)(latest.current.notice);
      }
    }
  };

  const startNew = async () => {
    if (!await mayLeave()) {
      return;
    }
    const size = await askSize('New Picture', { width: 800, height: 600 }, false);
    if (size && await act('new', size, say("Can't Start It"))) {
      handle.current = null;
      told.current = '';
      setName('');
      zoomTo(100);
    }
  };

  const scale = async () => {
    await act('cancel');
    const size = latest.current && await askSize('Scale the Picture', latest.current, true);
    if (size) {
      await act('scale', size, say("Can't Scale"));
    }
  };

  // ---- layers, words and filters -----------------------------------------------------------

  const change = (route: string, asked?: object) => void act(route, asked, say("Can't Change the Layers"));

  const writeAt = async (at: { x: number; y: number }) => {
    let words: Words | null = lastWords.current;
    const now = latest.current;
    if (now?.layers[now.layer].visible) {   // or else the server says why it can't be done
      const fonts = await api.fonts().catch(() => []);
      words = await new Promise((done) => {
        setDialog(<WordsDialog last={lastWords.current} fonts={fonts} onDone={(typed) => {
          setDialog(null);
          done(typed);
        }} />);
      });
    }
    if (words) {
      lastWords.current = words;
      await act('write', { ...words, colour: brush.colour, ...at }, say("Can't Write There"));
    }
  };

  /** Tries filters on the picture, or on the part that's marked. */
  const filter = async () => {
    const failed = say("Can't Change It");
    if (!await act('filter', {}, failed)) {
      return;
    }
    const now = latest.current!;
    let wanted: object | null = null;
    const every = await new Promise<boolean | null>((done) => {
      // While one is on its way, only the newest of the rest is kept.
      const attempt = (amounts: object) => {
        const waiting = wanted !== null;
        wanted = amounts;
        if (!waiting) {
          void inTurn(() => {
            const asked = wanted ?? {};
            wanted = null;
            return api.act(id.current, 'filter', asked);
          });
        }
      };
      setDialog(<FiltersDialog filters={info.filters} animated={now.layers[now.layer].animated} onTry={attempt}
        onDone={(kept) => {
          setDialog(null);
          done(kept);
        }} />);
    });
    if (every === null) {
      await act('filter', {}, failed);
    }
    await act('keep', { every: every === true }, failed);
  };

  // ---- the pointer -------------------------------------------------------------------------

  const inPicture = (x: number, y: number): [number, number] => {
    const box = canvas.current!.getBoundingClientRect();
    // The middle of a pixel, as on the desktop, so that thin lines are as sharp.
    return [(Math.floor(x - box.left) + 0.5) * 100 / zoom, (Math.floor(y - box.top) + 0.5) * 100 / zoom];
  };

  /** Whether this place is in the part that can be moved. */
  const holds = (x: number, y: number) => {
    const now = latest.current;
    return !!now?.selection && x >= now.marked.x && y >= now.marked.y && x < now.marked.x + now.marked.width
      && y < now.marked.y + now.marked.height;
  };
  const down = (e: PointerEvent) => {
    if (e.button !== 0 || drawing.current || !id.current) {
      return;
    }
    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch {
      // It has been lifted already.
    }
    drawing.current = true;
    const [x, y] = inPicture(e.clientX, e.clientY);
    wordsAt.current = brush.tool === 'TEXT' && !holds(x, y) ? { x, y } : null;
    void act('press', { ...brush, x, y });
  };
  const move = (e: PointerEvent) => {
    const [x, y] = inPicture(e.clientX, e.clientY);
    const inside = state && x >= 0 && y >= 0 && x < state.width && y < state.height;
    setPlace(inside ? `${Math.floor(x)}, ${Math.floor(y)}` : '');
    if (!drawing.current) {
      e.currentTarget.classList.toggle('paint-move', tool.moves && holds(x, y));
      return;
    }
    const first = places.current.length === 0;
    const each = e.nativeEvent.getCoalescedEvents?.() ?? [];
    (each.length ? each : [e]).forEach((one) => places.current.push(...inPicture(one.clientX, one.clientY)));
    if (first) {   // the rest go with it, if they come before its turn
      void inTurn(() => {
        const now = places.current;
        places.current = [];
        return api.act(id.current, 'drag', { places: now });
      });
    }
  };
  const up = () => {
    if (drawing.current) {
      drawing.current = false;
      const at = wordsAt.current;
      wordsAt.current = null;
      void act('release').then((done) => done && at ? writeAt(at) : undefined);
    }
  };

  const choose = (now: Partial<Brush>) => setBrush((was) => ({ ...was, ...now }));

  // ---- zooming -----------------------------------------------------------------------------

  /** Zooms, and keeps this place in the window still, or else the middle. */
  const zoomTo = useCallback((to: number, at?: { x: number; y: number }) => {
    const view = scroll.current;
    const paper = canvas.current;
    if (view && paper) {
      const window = view.getBoundingClientRect();
      const box = paper.getBoundingClientRect();
      const left = at ? at.x - window.left : view.clientWidth / 2;
      const top = at ? at.y - window.top : view.clientHeight / 2;
      still.current = {
        x: (window.left + left - box.left) / (box.width || 1), y: (window.top + top - box.top) / (box.height || 1), left, top,
      };
    }
    setZoom(to);
  }, []);
  useLayoutEffect(() => {
    const view = scroll.current;
    const paper = canvas.current;
    if (still.current && view && paper) {
      const { x, y, left, top } = still.current;
      const window = view.getBoundingClientRect();
      const box = paper.getBoundingClientRect();
      view.scrollLeft += box.left + x * box.width - window.left - left;
      view.scrollTop += box.top + y * box.height - window.top - top;
      still.current = null;
    }
  }, [zoom]);
  const larger = useCallback((now: number) => info.zooms.find((step) => step > now) ?? now, [info]);
  const smaller = useCallback((now: number) => [...info.zooms].reverse().find((step) => step < now) ?? now, [info]);
  const fit = useCallback(() => {
    const view = scroll.current;
    const now = latest.current;
    if (view && now) {
      const most = 100 * Math.min((view.clientWidth - 18) / now.width, (view.clientHeight - 18) / now.height);
      zoomTo(Math.max(1, Math.min(100, Math.floor(most))));
    }
  }, [zoomTo]);
  // A narrow window starts with the whole picture in sight.
  const ready = state !== null;
  useEffect(() => {
    if (ready) {
      fit();
    }
  }, [ready, fit]);

  // React's own wheel listener can't stop the browser zooming the whole page.
  useEffect(() => {
    const view = scroll.current!;
    const wheel = (e: WheelEvent) => {
      if (e.ctrlKey || e.metaKey) {
        e.preventDefault();
        if (e.deltaY !== 0) {
          zoomTo(e.deltaY < 0 ? larger(zoom) : smaller(zoom), { x: e.clientX, y: e.clientY });
        }
      }
    };
    view.addEventListener('wheel', wheel, { passive: false });
    return () => view.removeEventListener('wheel', wheel);
  }, [zoom, zoomTo, larger, smaller]);

  // ---- keys --------------------------------------------------------------------------------

  const undo = () => void act('undo');
  const redo = () => void act('redo');
  const crop = () => void act('crop', undefined, say("Can't Crop"));
  const keys = (e: KeyboardEvent) => {
    if (dialog) {
      return;
    }
    const typing = e.target instanceof HTMLElement && e.target.matches('input:not([type=radio], [type=checkbox]), textarea, select');
    if ((e.key === 'Delete' || e.key === 'Backspace') && !typing && state?.selection && !drawing.current) {
      e.preventDefault();
      void act('clear', undefined, say("Can't Delete It"));
      return;
    }
    if ((!e.ctrlKey && !e.metaKey) || e.altKey) {
      return;
    }
    const pressed = e.key.toLowerCase();
    const what = pressed === 'o' ? open : pressed === 's' ? () => save(e.shiftKey)
      : pressed === 'y' || (pressed === 'z' && e.shiftKey) ? redo : pressed === 'z' ? undo : null;
    if (what) {
      e.preventDefault();
      if (!drawing.current) {
        void what();
      }
    }
  };
  const keysNow = useRef(keys);
  useEffect(() => {
    keysNow.current = keys;
  });
  useEffect(() => {
    const pressed = (e: KeyboardEvent) => keysNow.current(e);
    window.addEventListener('keydown', pressed);
    return () => window.removeEventListener('keydown', pressed);
  }, []);

  // ---- the screen --------------------------------------------------------------------------

  const button = (words: string, icon: string, hint: string, run: () => void, off = false) => (
    <button type="button" title={hint} disabled={off || !state} onClick={run}>
      <img src={UP + flatUrl(icon, dark)} width={16} height={16} alt="" />{words}
    </button>
  );
  const marked = state && state.marked.width > 0 && state.marked.height > 0 ? state.marked : null;
  const size = (width: number, height: number) => `${width} × ${height} pixels`;
  const scaled = (side: number) => side * zoom / 100;

  return (
    <div className="paint-desk">
      <div className="paint-top" role="toolbar" aria-label="Picture">
        {button('New', 'new', 'Start a blank picture', () => void startNew())}
        {button('Open', 'open', 'Open a PNG, JPEG, GIF or ORA (Ctrl+O)', () => void open())}
        {button('Save', 'save', 'Save it (Ctrl+S)', () => void save(false))}
        {button('Save as', 'save', 'Save it as a PNG, JPEG, GIF or ORA (Ctrl+Shift+S)', () => void save(true))}
        <span className="paint-gap" />
        {button('Undo', 'undo', 'Undo the last change (Ctrl+Z)', undo, !state?.undo)}
        {button('Redo', 'redo', 'Make it again (Ctrl+Y)', redo, !state?.redo)}
        <span className="paint-gap" />
        {button('Scale', 'expand', "Change the picture's width and height", () => void scale())}
        {button('Crop to it', 'success', 'Keep only the marked part (Enter)', crop, !marked)}
        {button('Filters', 'theme', 'Change the brightness, contrast and colour, or blur or sharpen it', () => void filter())}
        <button type="button" title="Show or hide the layers" aria-pressed={layers} onClick={() => setLayers(!layers)}>Layers</button>
      </div>

      <div className="paint-left">
        <div className="paint-tools" role="radiogroup" aria-label="Draw with">
          {info.tools.map((each) => (
            <label key={each.id} className="paint-tool" title={each.hint}>
              <input type="radio" name="tool" checked={each.id === brush.tool} onChange={() => {
                void act('cancel');
                choose({ tool: each.id });
              }} />
              <svg viewBox="0 0 20 20" width="20" height="20" aria-hidden="true"><path d={each.glyph} /></svg>
              <span>{each.label}</span>
            </label>
          ))}
        </div>
        <div className="paint-how">
          <label className="paint-thick">Thickness
            <input type="range" min={1} max={info.thickest} value={brush.thickness} disabled={!tool.thickness}
              onChange={(e) => choose({ thickness: Number(e.target.value) })} />
          </label>
          <input type="number" min={1} max={info.thickest} value={brush.thickness} disabled={!tool.thickness}
            aria-label="Thickness, in pixels" onChange={(e) => {
              if (e.target.value !== '') {
                choose({ thickness: Math.max(1, Math.min(info.thickest, Math.round(Number(e.target.value)))) });
              }
            }} />
          {tool.matches ? (
            <label className="paint-filled" title="Recolour only what's like the colour where you start">
              <input type="checkbox" checked={brush.matching} onChange={(e) => choose({ matching: e.target.checked })} /> Similar colours only
            </label>
          ) : (
            <label className="paint-filled">
              <input type="checkbox" checked={brush.filled} disabled={!tool.fills}
                onChange={(e) => choose({ filled: e.target.checked })} /> Filled in
            </label>
          )}
          <label className="paint-colour" title="The chosen colour. Click for any other">Colour
            <input type="color" value={hex(brush.colour)} onChange={(e) => choose({ colour: parseInt(e.target.value.slice(1), 16) })} />
          </label>
          <div className="paint-palette">
            {info.colours.map((each) => (
              <button key={each} type="button" style={{ background: each }} title={each} aria-label={`Colour ${each}`}
                aria-pressed={each.toLowerCase() === hex(brush.colour)}
                onClick={() => choose({ colour: parseInt(each.slice(1), 16) })} />
            ))}
          </div>
        </div>
      </div>

      <div className="paint-scroll" ref={scroll}>
        <div className="paint-sheet" style={state ? { width: scaled(state.width), height: scaled(state.height) } : undefined}>
          <canvas ref={canvas} tabIndex={0} aria-label="Picture" role="img" width={1} height={1}
            style={{ imageRendering: zoom >= 100 ? 'pixelated' : 'auto' }}
            onPointerDown={down} onPointerMove={move} onPointerUp={up} onPointerCancel={up}
            onPointerLeave={() => setPlace('')}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && marked && !state?.selection) {
                crop();
              } else if (e.key === 'Escape') {
                drawing.current = false;
                void act('cancel');
              }
            }} />
          {marked && (
            <div className={state?.selection ? 'paint-marked paint-selected' : 'paint-marked'} style={{
              left: scaled(marked.x), top: scaled(marked.y), width: scaled(marked.width), height: scaled(marked.height),
            }} />
          )}
        </div>
      </div>

      {layers && state && <Layers state={state} change={change} />}
      {state && state.frames > 1 && (
        <Frames state={state} playing={playing} setPlaying={setPlaying} go={(frame) => {
          if (!drawing.current) {
            void act('frame', { frame });
          }
        }} />
      )}

      <div className="paint-bottom">
        <span className="paint-about" role="status">
          {state ? `${title}${state.changed ? ', not saved' : ''}: ${size(state.width, state.height)}` : 'Starting…'}
          {marked && `. Marked: ${size(marked.width, marked.height)}`}
          {state?.hint && `. ${state.hint}`}
        </span>
        {problem && <span className="paint-problem" role="alert">{problem}</span>}
        <span className="paint-place">{place}</span>
        <button type="button" aria-label="Zoom out" title="Zoom out (Ctrl and the wheel)" onClick={() => zoomTo(smaller(zoom))}>−</button>
        <button type="button" className="paint-zoom" title="Back to 100%" onClick={() => zoomTo(100)}>{zoom}%</button>
        <button type="button" aria-label="Zoom in" title="Zoom in (Ctrl and the wheel)" onClick={() => zoomTo(larger(zoom))}>+</button>
        <button type="button" title="Show the whole picture" onClick={fit}>Fit</button>
      </div>
      {dialog}
    </div>
  );
}
