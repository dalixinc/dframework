// Sets and Numbers in DFramework Web: the same lesson as the desktop's (SetsView in dframework-sets and
// dframework-sets-fx), on one screen: the parts, the ideas and exercises, the words, and a picture to play with.

import type { FormEvent, KeyboardEvent, PointerEvent } from 'react';
import { useCallback, useLayoutEffect, useRef, useState } from 'react';
import { LEVELS, isTyped } from '../cartridges/learning/learning';
import type { Board, Key } from '../cartridges/sets/board';
import { BACKGROUND_TITLE, LESSON_LABEL, WORDS, background } from '../cartridges/sets/board';
import { CountBoard } from '../cartridges/sets/countBoard';
import { FractionBoard } from '../cartridges/sets/fractionBoard';
import { SetBoard } from '../cartridges/sets/setBoard';
import { VennBoard } from '../cartridges/sets/vennBoard';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

const KEYS: Record<string, Key> = {
  ArrowLeft: 'left', ArrowRight: 'right', ArrowUp: 'up', ArrowDown: 'down', ' ': 'move', Enter: 'colour',
};

export function SetsScreen(_props: ScreenProps) {
  // The boards keep each part's place, and change where they are; `frame` counts the changes, to draw them.
  const [boards] = useState<Board[]>(() => [new SetBoard(), new VennBoard(), new CountBoard(), new FractionBoard()]);
  const [part, setPart] = useState(0);
  const [frame, setFrame] = useState(0);
  const [backgroundOpen, setBackgroundOpen] = useState(false);
  const board = boards[part];
  const { now } = board.practice;

  const act = (what: () => void) => {
    what();
    setFrame((was) => was + 1);
  };
  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const picture = useCallback<Painter>((pen, w, h) => board.paint(pen, w, h), [board]);
  const side = useCallback<Painter>((pen, w, h) => { board.paintSide(pen, w, h); }, [board]);

  // Room for the longest words at this width, so the picture never moves or changes size.
  const words = useRef<HTMLDivElement>(null);
  const measure = useRef<HTMLDivElement>(null);
  const [room, setRoom] = useState(0);
  const measuring = typeof ResizeObserver !== 'undefined';
  useLayoutEffect(() => {
    const box = words.current;
    const every = measure.current;
    if (!box || !every || typeof ResizeObserver === 'undefined') {
      return undefined;
    }
    const watch = new ResizeObserver(() => {
      setRoom(Math.ceil(Math.max(0, ...[...every.children].map((each) => each.getBoundingClientRect().height))));
    });
    watch.observe(box);
    return () => watch.disconnect();
  }, []);

  // In a narrow window, the parts that aren't open are only their numbers.
  const row = useRef<HTMLDivElement>(null);
  const full = useRef<HTMLDivElement>(null);
  const [narrow, setNarrow] = useState(false);
  useLayoutEffect(() => {
    if (!row.current || !full.current || !measuring) {
      return undefined;
    }
    const watch = new ResizeObserver(() => setNarrow(full.current!.offsetWidth > row.current!.clientWidth));
    watch.observe(row.current);
    watch.observe(full.current);
    return () => watch.disconnect();
  }, [measuring]);
  const name = (i: number) => `${i + 1}. ${boards[i].title()}`;

  const at = (e: PointerEvent<HTMLDivElement>): [number, number] => {
    const box = e.currentTarget.getBoundingClientRect();
    return [e.clientX - box.left, e.clientY - box.top];
  };
  const pressed = useRef(false);
  const press = (e: PointerEvent<HTMLDivElement>) => {
    if (e.button === 0) {
      pressed.current = true;
      // So a drag goes on past the edge. Not every browser has it for every pointer.
      e.currentTarget.setPointerCapture?.(e.pointerId);
      const where = at(e);
      act(() => board.press(...where));
    }
  };
  const drag = (e: PointerEvent<HTMLDivElement>) => {
    if (pressed.current) {
      const where = at(e);
      act(() => board.drag(...where));
    }
  };
  const release = (e: PointerEvent<HTMLDivElement>) => {
    if (pressed.current) {
      pressed.current = false;
      const where = at(e);
      act(() => board.release(...where));
    }
  };
  const key = (e: KeyboardEvent) => {
    const which = KEYS[e.key];
    if (which && !e.ctrlKey && !e.altKey && !e.metaKey) {
      e.preventDefault();
      act(() => board.key(which));
    }
  };
  const focus = (on: boolean) => act(() => boards.forEach((each) => { each.focused = on; }));
  const check = (e: FormEvent) => {
    e.preventDefault();
    act(() => board.check());
  };
  const shown = board.words();

  return (
    <section className="screen sets-screen">
      <div className="spring-parts sets-parts" ref={row}>
        {boards.map((each, i) => (
          <button key={each.part} type="button" aria-pressed={i === part} aria-label={name(i)}
            title={`${name(i)}. ${WORDS.say('part help')}`} onClick={() => setPart(i)}>
            {narrow && i !== part ? i + 1 : name(i)}
          </button>
        ))}
        <span className="spring-gap" />
        <button type="button" title={WORDS.say('reset help')} onClick={() => act(() => board.reset())}>{WORDS.say('reset')}</button>
        <button type="button" onClick={() => setBackgroundOpen(true)}>How it works</button>
        {measuring && (
          <div className="spring-parts sets-full" aria-hidden="true" ref={full}>
            {[...boards.map((_, i) => name(i)), WORDS.say('reset'), 'How it works'].map((each, i) => (
              <button key={each} type="button" tabIndex={-1} aria-pressed={i === part}>{each}</button>
            ))}
          </div>
        )}
      </div>
      <form className="sets-ideas" onSubmit={check}>
        <button type="button" disabled={!board.canGoBack()} onClick={() => act(() => board.back())}>‹ {WORDS.say('back')}</button>
        <span>{WORDS.say('step of', board.step, board.steps)}</span>
        <button type="button" disabled={!board.canGoOn()} onClick={() => act(() => board.next())}>{WORDS.say('next')} ›</button>
        <span className="sets-exercises">{WORDS.say('exercises')}:</span>
        {LEVELS.map(({ id, label }) => (
          <button key={id} type="button" aria-pressed={now?.level === id} title={WORDS.say('exercise help')}
            onClick={() => act(() => board.pick(id))}>{label}</button>
        ))}
        {now && isTyped(now) && (
          <label key={now.ask}>{WORDS.say('answer')}:{' '}
            <input type="text" size={8} autoFocus value={board.practice.typed}
              onChange={(e) => { const typed = e.target.value; act(() => board.practice.type(typed)); }} />
          </label>
        )}
        {now && <button type="submit">{WORDS.say('check')}</button>}
      </form>
      <div className="gravity-words sets-words" ref={words} style={room ? { minHeight: room } : undefined}>
        <div aria-live="polite">
          <strong>{shown.title}</strong>
          <p>{shown.text}</p>
        </div>
        <div className="gravity-measure" aria-hidden="true" ref={measure}>
          {measuring && boards.flatMap((each) => each.everyWords()).map((each, i) => (
            <div key={i}><strong>{each.title}</strong><p>{each.text}</p></div>
          ))}
        </div>
      </div>
      <div className="sets-pictures">
        <div className="sets-picture" role="group" tabIndex={0} aria-label={`${board.title()}. ${board.keys()}`}
          onPointerDown={press} onPointerMove={drag} onPointerUp={release} onPointerCancel={release}
          onKeyDown={key} onFocus={() => focus(true)} onBlur={() => focus(false)}>
          <Drawing paint={picture} label={board.title()} frame={frame} />
        </div>
        <Drawing paint={side} label={board.describe()} frame={frame} />
        <p className="sets-read" aria-live="polite">{board.describe()}</p>
      </div>
      <div className="sets-commands">
        {board.commands().map(({ label, help, on, run }) => (
          <button key={label} type="button" title={help} aria-pressed={on} onClick={() => act(run)}>{label}</button>
        ))}
      </div>
      <p className="muted relativity-note">{board.keys()} {LESSON_LABEL}.</p>
      {backgroundOpen && <Background title={BACKGROUND_TITLE} sections={background()} onClose={closeBackground} />}
    </section>
  );
}
