// DPaint's one screen: what to do along the top, what to draw with on the left, and the picture. Each press and drag of
// the pointer goes to the server, one request at a time, and the pixels it sends back are shown.

import { useCallback, useEffect, useLayoutEffect, useRef, useState, type PointerEvent, type ReactNode } from 'react';
import { flatUrl } from '../core/icons';
import { PaintError, type Brush, type Gradient, type Info, type PaintApi, type Shadow, type Shown, type State, type Timing, type Words } from './api';
import { useLogin } from '../login/LoginGate';
import { hasWords, NO_PICTURE, readPictures, writePicture } from './clipboard';
import { canChoose, write, type Handle } from '../core/saving';
import { best, chooseToOpen, chooseWhereToSave, ENDINGS, kindOf, named } from './files';
import { download } from '../export/export';
import { FiltersDialog, GradientDialog, hex, NameDialog, Question, ShadowDialog, SizeDialog, TimingDialog, WordsDialog } from './Dialogs';
import { Frames, Layers } from './Layers';
import { Menu } from './Menu';

/** The icons are at the top of the site, a folder up from this page. */
const UP = '../';

export function Paint({ api, info, dark }: { api: PaintApi; info: Info; dark: boolean }) {
  const [state, setState] = useState<State | null>(null);
  const [brush, setBrush] = useState<Brush>({ tool: info.tools[0].id, colour: 0, thickness: 3, filled: false, matching: true, strength: 100, tolerance: 15 });
  const [zoom, setZoom] = useState(100);
  const [name, setName] = useState('');
  const [place, setPlace] = useState('');
  const [problem, setProblem] = useState('');
  /** What was last picked, in words. */
  const [picked, setPicked] = useState('');
  const [layers, setLayers] = useState(() => window.innerWidth > 640);
  const [playing, setPlaying] = useState(false);
  const [frames, setFrames] = useState(false);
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
  const login = useLogin();
  const wordsAt = useRef<{ x: number; y: number } | null>(null);
  const lastWords = useRef<Words>({ words: '', font: 'SansSerif', size: 36, bold: false, italic: false, outline: 0, outlineColour: 0xc62828 });
  const lastShadow = useRef<Shadow>({ colour: 0, ...Object.fromEntries(info.shadow.map((each) => [each.id, each.first])) });
  const lastGradient = useRef<Gradient>({ from: 0, to: 0xffffff, down: false, where: 'LAYER' });
  /** What has been said about what a file loses, so that it isn't said each time it's saved. */
  const told = useRef('');
  /** Where the pointer has been since the last request went. Each stroke has its own, as an earlier one's may still be waiting. */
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
  const inTurn = useCallback((work: () => Promise<Shown>, failed: (why: string, e: Error) => void = setProblem): Promise<boolean> => {
    const turn = queue.current.then(async () => {
      try {
        show(await work());
        setProblem('');
        return true;
      } catch (e) {
        failed((e as Error).message, e as Error);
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

  const animation = state?.animation ?? false;
  useEffect(() => {
    if (animation) {
      setFrames(true);
    }
  }, [animation]);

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
    new Promise<{ width: number; height: number; animation?: boolean } | null>((done) => {
      setDialog(<SizeDialog title={heading} was={was} scaling={scaling} onDone={(size) => {
        setDialog(null);
        done(size);
      }} />);
    });
  const say = (heading: string) => (why: string) => void ask(heading, why, 'OK');

  // ---- files -------------------------------------------------------------------------------

  /** Saves it, and says whether it's saved now. */
  const save = async (asNew: boolean): Promise<boolean> => {
    let target = asNew ? null : handle.current;
    let called = target?.name ?? name;
    if (!target && (canChoose() || asNew || !name || kindOf(name) === null)) {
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
    const kind = kindOf(called) ?? 'PNG';
    let cancelled = false;
    // All in one turn, so that anything painted meanwhile comes after it, and still counts as not saved.
    const done = await inTurn(async () => {
      const data = await api.file(id.current, kind);
      if (!target && canChoose()) {   // only now, as choosing a file empties it
        target = await chooseWhereToSave(called, kind, async () => await ask('Ready to Save', `${called} is ready.`, 'Choose Where…', 'Cancel') === 'Choose Where…');
        if (!target) {
          cancelled = true;
          throw new Error('Cancelled');
        }
        if (kindOf(target.name) !== kind) {
          throw new Error(`The name has to end in ${ENDINGS[kind]}, and ${target.name} doesn't. Nothing was saved.`);
        }
      }
      if (target) {
        await write(target, data);
        called = target.name;
      } else {
        called = named(called, kind);
        download(called, data);
      }
      handle.current = target;
      setName(called);
      return api.act(id.current, 'saved', { kind });
    }, (why) => cancelled || say("Can't Save")(why));
    const lost = done ? latest.current?.notice ?? '' : '';
    if (done && lost !== told.current) {
      told.current = lost;
      if (lost) {
        await ask(called, lost, 'OK');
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

  useEffect(() => {
    login.leaving.current = mayLeave;
    return () => { login.leaving.current = null; };
  });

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
    if (chosen) {
      await load(chosen.file, chosen.handle);
    }
  };

  const load = async (file: File, from: Handle | null, more = '') => {
    if (await inTurn(() => api.open(id.current, file), say(`Can't Open ${file.name}`))) {
      told.current = '';
      handle.current = kindOf(file.name) ? from : null;
      setName(file.name);
      setFrames(latest.current?.animation ?? false);
      fit();
      const notice = `${latest.current?.notice ?? ''} ${more}`.trim();
      if (notice) {
        say(file.name)(notice);
      }
    }
  };

  /** Opens the first of the files that were dropped on the page. */
  const openDropped = async (files: File[]) => {
    if (files.length && await mayLeave()) {
      await load(files[0], null, files.length < 2 ? ''
        : `DPaint has one picture open at a time, so only ${files[0].name} was opened.`);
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
      setFrames(size.animation ?? false);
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

  // ---- copying, pasting and turning --------------------------------------------------------

  /** Copies the selected part, or else the layer, and says whether it's on the clipboard. */
  const copy = async (heading = "Can't Copy"): Promise<boolean> => {
    const png = queue.current.then(() => api.copied(id.current));
    queue.current = png.catch(() => undefined);
    try {
      await writePicture(png);
      return true;
    } catch (e) {
      say(heading)((e as Error).message);
      return false;
    }
  };
  const cut = async () => {
    if (await copy("Can't Cut")) {
      await act('cut', undefined, say("Can't Cut"));
    }
  };

  /** Pastes each as a new layer, in the middle of what's seen, ready to be moved. */
  const pasteThese = async (pictures: Blob[]) => {
    const failed = say("Can't Paste");
    setPlaying(false);
    for (const each of pictures) {
      const view = scroll.current!.getBoundingClientRect();
      const [x, y] = inPicture(view.left + view.width / 2, view.top + view.height / 2);
      let question = '';
      let done = await inTurn(() => api.paste(id.current, each, { x, y }), (why, e) => {
        if (e instanceof PaintError && e.status === 409) {
          question = why;
        } else {
          failed(why);
        }
      });
      if (question) {
        const answer = await ask('Paste', question, 'Make It Larger', 'Keep Its Size', 'Cancel');
        done = answer !== 'Cancel' && await inTurn(() => api.paste(id.current, each, { x, y }, answer === 'Make It Larger'), failed);
      }
      if (!done) {
        return;
      }
      choose({ tool: 'SELECT' });   // which moves it
      setPicked('');
      if (latest.current?.notice) {
        await ask('Paste', latest.current.notice, 'OK');
      }
    }
  };
  const paste = async () => {
    try {
      await pasteThese(await readPictures());
    } catch (e) {
      say("Can't Paste")((e as Error).message);
    }
  };

  // ---- layers, words and filters -----------------------------------------------------------

  const change = (route: string, asked?: object) => void act(route, asked, say("Can't Change the Layers"));

  const reframe = (route: string, asked?: object) => void act(route, asked, say("Can't Change the Frames"));
  /** Asks how long frames are shown, and how often it's all played. */
  const time = async () => {
    setPlaying(false);
    await act('cancel');
    const now = latest.current;
    const timing = now && await new Promise<Timing | null>((done) => {
      setDialog(<TimingDialog state={now} onDone={(chosen) => {
        setDialog(null);
        done(chosen);
      }} />);
    });
    if (timing) {
      reframe('time', timing);
    }
  };

  /** Shows what's tried on the picture. While one is on its way, only the newest of the rest is kept. */
  const trying = (route: string) => {
    let wanted: object | null = null;
    return (tried: object) => {
      const waiting = wanted !== null;
      wanted = tried;
      if (!waiting) {
        void inTurn(() => {
          const asked = wanted ?? {};
          wanted = null;
          return api.act(id.current, route, asked);
        });
      }
    };
  };

  /** The side for a dialog that leaves this place, or what's selected, in sight. */
  const away = (x?: number) => {
    const now = latest.current;
    const middle = x ?? (now && now.marked.width > 0 ? now.marked.x + now.marked.width / 2 : 0);
    const left = canvas.current?.getBoundingClientRect().left ?? 0;
    return left + middle * zoom / 100 > window.innerWidth * 0.55 ? 'left' : 'right';
  };

  const writeAt = async (at: { x: number; y: number }) => {
    let words: Words | null = lastWords.current;
    const now = latest.current;
    if (now?.layers[now.layer].visible) {   // or else the server says why it can't be done
      const fonts = await api.fonts().catch(() => []);
      const attempt = trying('tryWords');
      words = await new Promise((done) => {
        setDialog(<WordsDialog side={away(at.x)} last={lastWords.current} fonts={fonts} thickest={info.thickestOutline}
          onTry={(typed) => attempt({ ...typed, colour: brush.colour, ...at })} onDone={(typed) => {
          setDialog(null);
          done(typed);
        }} />);
      });
    }
    if (words) {
      lastWords.current = words;
      await act('write', { ...words, colour: brush.colour, ...at }, say("Can't Write There"));
    } else {
      await act('cancel');
    }
  };

  /** Tries filters on the picture, or on the part that's marked. */
  const filter = async () => {
    const failed = say("Can't Change It");
    if (!await act('filter', {}, failed)) {
      return;
    }
    const now = latest.current!;
    const attempt = trying('filter');
    const every = await new Promise<boolean | null>((done) => {
      setDialog(<FiltersDialog side={away()} filters={info.filters} animated={now.layers[now.layer].animated} onTry={attempt}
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

  /** Tries a shadow of the selected part, or of what's on the layer. */
  const shadow = async () => {
    const failed = say("Can't Add a Shadow");
    if (!await act('shadow', lastShadow.current, failed)) {
      return;
    }
    const now = latest.current!;
    const kept = await new Promise<{ shadow: Shadow; every: boolean } | null>((done) => {
      setDialog(<ShadowDialog side={away()} kinds={info.shadow} last={lastShadow.current} part={now.selection}
        animated={!now.selection && now.layers[now.layer].animated} onTry={trying('shadow')} onDone={(chosen) => {
          setDialog(null);
          done(chosen);
        }} />);
    });
    if (kept) {
      lastShadow.current = kept.shadow;
    } else {
      await act('shadow', {}, failed);
    }
    await act('keepShadow', { every: kept?.every ?? false }, failed);
  };

  /** Fills the picture, the layer or the selected part with a blend of two colours. */
  const blend = async () => {
    setPlaying(false);
    const part = latest.current?.selection ?? false;
    const last = lastGradient.current;
    const where = part ? 'PART' : last.where === 'PART' ? 'LAYER' : last.where;
    const chosen = await new Promise<Gradient | null>((done) => {
      setDialog(<GradientDialog last={{ ...last, from: brush.colour, where }} wheres={info.gradient.wheres} part={part}
        onDone={(gradient) => {
          setDialog(null);
          done(gradient);
        }} />);
    });
    if (chosen) {
      lastGradient.current = chosen;
      await act('blend', chosen, say("Can't Fill It"));
    }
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
    let inside = false;
    for (const line of now?.selection ? now.outlines : []) {   // each line it's inside of puts it in, or in a hole
      for (let i = 0, last = line.length - 2; i < line.length; last = i, i += 2) {
        if ((line[i + 1] > y) !== (line[last + 1] > y)
          && x < line[i] + (line[last] - line[i]) * (y - line[i + 1]) / (line[last + 1] - line[i + 1])) {
          inside = !inside;
        }
      }
    }
    return inside;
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
    places.current = [];
    const [x, y] = inPicture(e.clientX, e.clientY);
    if (tool.picks) {
      pick(x, y);
      return;
    }
    wordsAt.current = brush.tool === 'TEXT' && !holds(x, y) ? { x, y } : null;
    void act('press', { ...brush, x, y });
  };
  /** Draws with the colour that's here from now on. While one is on its way, only the newest place is kept. */
  const pick = (x: number, y: number) => {
    const mine = places.current;
    const waiting = mine.length > 0;
    mine.splice(0, mine.length, x, y);
    if (!waiting) {
      void inTurn(() => {
        const [atX, atY] = mine.splice(0);
        return api.act(id.current, 'pick', { x: atX, y: atY });
      }).then((done) => {
        const there = done ? latest.current?.picked : undefined;
        if (there) {
          setPicked(there.words);
          if (there.colour >= 0) {
            choose({ colour: there.colour });
          }
        }
      });
    }
  };
  const move = (e: PointerEvent) => {
    const [x, y] = inPicture(e.clientX, e.clientY);
    const inside = state && x >= 0 && y >= 0 && x < state.width && y < state.height;
    setPlace(inside ? `${Math.floor(x)}, ${Math.floor(y)}` : '');
    if (!drawing.current) {
      e.currentTarget.classList.toggle('paint-move', tool.moves && holds(x, y));
      return;
    }
    if (tool.picks) {
      pick(x, y);
      return;
    }
    const mine = places.current;
    const first = mine.length === 0;
    const each = e.nativeEvent.getCoalescedEvents?.() ?? [];
    (each.length ? each : [e]).forEach((one) => mine.push(...inPicture(one.clientX, one.clientY)));
    if (first) {   // the rest go with it, if they come before its turn
      void inTurn(() => api.act(id.current, 'drag', { places: mine.splice(0) }));
    }
  };
  const up = () => {
    if (drawing.current) {
      drawing.current = false;
      if (tool.picks) {
        return;
      }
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
    if ((pressed === 'c' || pressed === 'x') && !e.shiftKey) {   // Ctrl+V comes as a paste event, with the picture
      if (!hasWords(e.target) && !window.getSelection()?.toString()) {
        e.preventDefault();
        if (!drawing.current && !e.repeat) {
          void (pressed === 'c' ? copy() : cut());
        }
      }
      return;
    }
    const what = pressed === 'o' ? open : pressed === 's' ? () => save(e.shiftKey)
      : pressed === 'y' || (pressed === 'z' && e.shiftKey) ? redo : pressed === 'z' ? undo : null;
    if (what) {
      e.preventDefault();
      if (!drawing.current) {
        void what();
      }
    }
  };
  const pasted = (e: ClipboardEvent) => {
    if (dialog || drawing.current || !id.current || hasWords(e.target)) {
      return;
    }
    e.preventDefault();
    const files = Array.from(e.clipboardData?.files ?? []);
    if (files.length) {
      void pasteThese(files);
    } else {
      say("Can't Paste")(NO_PICTURE);
    }
  };
  /** Without this, the browser would leave the page to show the file. */
  const dragged = (e: DragEvent) => {
    if (e.dataTransfer?.types.includes('Files')) {
      e.preventDefault();
      if (e.type === 'drop' && !dialog && !drawing.current && id.current) {
        void openDropped(Array.from(e.dataTransfer.files));
      }
    }
  };
  const keysNow = useRef(keys);
  const pastedNow = useRef(pasted);
  const draggedNow = useRef(dragged);
  useEffect(() => {
    keysNow.current = keys;
    pastedNow.current = pasted;
    draggedNow.current = dragged;
  });
  useEffect(() => {
    const pressed = (e: KeyboardEvent) => keysNow.current(e);
    const paste = (e: ClipboardEvent) => pastedNow.current(e);
    const drag = (e: DragEvent) => draggedNow.current(e);
    window.addEventListener('keydown', pressed);
    window.addEventListener('paste', paste);
    window.addEventListener('dragover', drag);
    window.addEventListener('drop', drag);
    return () => {
      window.removeEventListener('keydown', pressed);
      window.removeEventListener('paste', paste);
      window.removeEventListener('dragover', drag);
      window.removeEventListener('drop', drag);
    };
  }, []);

  // ---- the screen --------------------------------------------------------------------------

  const button = (words: string, icon: string, hint: string, run: () => void, off = false) => (
    <button type="button" title={hint} disabled={off || !state} onClick={run}>
      <img src={UP + flatUrl(icon, dark)} width={16} height={16} alt="" />{words}
    </button>
  );
  const amount = (name: string, hint: string, key: 'strength' | 'tolerance', least: number) => (
    <label className="paint-filled paint-amount" title={hint}>{name} {brush[key]}%
      <input type="range" min={least} max={100} value={brush[key]} aria-label={name} onChange={(e) => choose({ [key]: Number(e.target.value) })} />
    </label>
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
        <Menu words="Edit" icon={UP + flatUrl('copy', dark)} hint="Cut, copy and paste" off={!state} groups={[{ title: 'Edit', items: [
          { label: 'Cut', keys: 'Ctrl+X', run: () => void cut() },
          { label: 'Copy', keys: 'Ctrl+C', run: () => void copy() },
          { label: 'Paste', keys: 'Ctrl+V', run: () => void paste() },
        ] }]} />
        <Menu words="Turn" icon={UP + flatUrl('refresh', dark)} hint="Rotate or flip the picture, a layer or the selected part" off={!state}
          groups={info.turned.map((what) => ({ title: what.label, items: info.turns.map((how) => ({
            label: how.label, off: what.id === 'PART' && !state?.selection,
            run: () => void act('turn', { how: how.id, what: what.id }, say("Can't Turn It")),
          })) }))} />
        {button('Scale', 'expand', "Change the picture's width and height", () => void scale())}
        {button('Crop to it', 'success', 'Keep only the marked part (Enter)', crop, !marked)}
        <Menu words="Effects" icon={UP + flatUrl('theme', dark)} hint="Blur or pixelate a part to hide it, change its colours, or give it a shadow"
          off={!state} groups={[{ title: 'Effects', items: [
            { label: 'Filters, Blur and Pixelate…', run: () => void filter() },
            { label: 'Drop Shadow…', run: () => void shadow() },
          ] }]} />
        <button type="button" title="Show or hide the layers" aria-pressed={layers} onClick={() => setLayers(!layers)}>Layers</button>
        <button type="button" title="Show or hide the frames, to make or change an animation" aria-pressed={frames}
          onClick={() => {
            setPlaying(false);
            setFrames(!frames);
          }}>Frames</button>
      </div>

      <div className="paint-left">
        <div className="paint-tools" role="radiogroup" aria-label="Draw with">
          {info.tools.map((each) => (
            <label key={each.id} className="paint-tool" title={each.hint}>
              <input type="radio" name="tool" checked={each.id === brush.tool} onChange={() => {
                void act('cancel');
                setPicked('');
                choose({ tool: each.id });
              }} />
              <svg viewBox="0 0 20 20" width="20" height="20" aria-hidden="true"><path d={each.glyph} /></svg>
              <span>{each.label}</span>
            </label>
          ))}
          <button type="button" className="paint-tool" title={info.gradient.hint} aria-label="Gradient" disabled={!state} onClick={() => void blend()}>
            <svg viewBox="0 0 20 20" width="20" height="20" aria-hidden="true"><path d={info.gradient.glyph} /></svg>
            <span>Gradient</span>
          </button>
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
          ) : tool.strength ? amount('Strength', 'How solid the paint is: less is more see-through', 'strength', info.faintest)
            : tool.tolerance ? amount('Tolerance', 'How different a colour can be and still be selected', 'tolerance', 0) : (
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
          {state && state.outlines.length > 0 && (state.selection || !marked) && (
            <svg className="paint-outline" viewBox={`0 0 ${state.width} ${state.height}`} preserveAspectRatio="none" aria-hidden="true">
              {['paint-light', 'paint-dark'].map((each) => (
                <path key={each} className={each} d={state.outlines.map((line) => `M${line.join(' ')}Z`).join('')} />
              ))}
            </svg>
          )}
          {marked && !state?.selection && (
            <div className="paint-marked" style={{
              left: scaled(marked.x), top: scaled(marked.y), width: scaled(marked.width), height: scaled(marked.height),
            }} />
          )}
        </div>
      </div>

      {layers && state && <Layers state={state} change={change} />}
      {state && frames && (
        <Frames state={state} playing={playing} setPlaying={setPlaying} change={reframe} time={() => void time()}
          go={async (frame) => drawing.current || act('frame', { frame })} />
      )}

      <div className="paint-bottom">
        <span className="paint-about" role="status">
          {state ? `${title}${state.changed ? ', not saved' : ''}: ${size(state.width, state.height)}` : 'Starting…'}
          {marked && `. Marked: ${size(marked.width, marked.height)}`}
          {state?.hint && `. ${state.hint}`}
          {picked && `. ${picked}`}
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
