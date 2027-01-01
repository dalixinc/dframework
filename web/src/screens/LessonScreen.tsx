// A lesson of the Image 7 Learning System in DFramework Web, as on the desktop (LessonView in dframework-learning and
// dframework-learning-fx), on one screen: the parts, the ideas and exercises, the words, and a picture to play with.

import type { FormEvent, KeyboardEvent, PointerEvent, ReactNode } from 'react';
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { LEVELS, isTyped } from '../cartridges/learning/learning';
import type { Key } from '../cartridges/learning/board';
import type { LessonInfo, LessonPlace } from '../cartridges/learning/lesson';
import type { Place } from '../cartridges/learning/sharedIdeas';
import { ideasFrom, placeLabel } from '../cartridges/learning/sharedIdeas';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

const KEYS: Record<string, Key> = {
  ArrowLeft: 'left', ArrowRight: 'right', ArrowUp: 'up', ArrowDown: 'down', ' ': 'move', Enter: 'colour',
};

export function LessonScreen({ lesson, lessons }: ScreenProps & { lesson: LessonInfo }) {
  const WORDS = lesson.words;
  // The boards keep each part's place, and change where they are; `frame` counts the changes, to draw them. The app keeps them while
  // another screen is open.
  const [place] = useState<LessonPlace>(() => {
    const kept = lessons?.places.get(lesson.id) ?? { part: 0, boards: null };
    kept.boards ??= lesson.boards();
    lessons?.places.set(lesson.id, kept);
    return kept;
  });
  const boards = place.boards!;
  const [part, showPart] = useState(place.part);
  const setPart = (which: number) => {
    place.part = which;
    showPart(which);
  };
  const [frame, setFrame] = useState(0);
  const [backgroundOpen, setBackgroundOpen] = useState(false);
  const board = boards[part];
  const { now } = board.practice;

  const act = (what: () => void) => {
    what();
    setFrame((was) => was + 1);
  };
  const closeElsewhere = useCallback(() => setElsewhereOpen(false), []);
  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const picture = useCallback<Painter>((pen, w, h) => board.paint(pen, w, h), [board]);
  const side = useCallback<Painter>((pen, w, h) => { board.paintSide(pen, w, h); }, [board]);

  // Room for the longest words at this width, so the picture never moves or changes size.
  const words = useRef<HTMLDivElement>(null);
  const measure = useRef<HTMLDivElement>(null);
  const [room, setRoom] = useState(0);
  const ideas = ideasFrom(lesson.id, (id) => lessons?.canOpen(id) ?? false);
  const [elsewhereOpen, setElsewhereOpen] = useState(false);
  // The buttons and the line of keys keep room for their longest, for the same reason.
  const everyCommands = [...new Map(boards.flatMap((each) => each.everyCommands()).map((each) => [each.join(), each])).values()];
  const everyKeys = [...new Set(boards.flatMap((each) => each.everyKeys()))];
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
  const goTo = (to: Place) => {
    setElsewhereOpen(false);
    if (to.lesson === lesson.id) {
      setPart(to.part - 1);
    } else {
      lessons?.open(to.lesson, to.part);
    }
  };

  return (
    <section className="screen lesson-screen">
      <div className="spring-parts lesson-parts" ref={row}>
        {boards.map((each, i) => (
          <button key={each.part} type="button" aria-pressed={i === part} aria-label={name(i)}
            title={`${name(i)}. ${WORDS.say('part help')}`} onClick={() => setPart(i)}>
            {narrow && i !== part ? i + 1 : name(i)}
          </button>
        ))}
        <span className="spring-gap" />
        {ideas.length > 0 && (
          <button type="button" aria-haspopup="dialog" aria-expanded={elsewhereOpen} aria-label={WORDS.say('elsewhere')}
            title={WORDS.say('elsewhere help')} onClick={() => setElsewhereOpen(!elsewhereOpen)}>
            {WORDS.say(narrow ? 'elsewhere short' : 'elsewhere')}
          </button>
        )}
        <button type="button" title={WORDS.say('reset help')} onClick={() => act(() => board.reset())}>{WORDS.say('reset')}</button>
        <button type="button" onClick={() => setBackgroundOpen(true)}>How it works</button>
        {measuring && (
          <div className="spring-parts lesson-full" aria-hidden="true" ref={full}>
            {[...boards.map((_, i) => name(i)), ...(ideas.length ? [WORDS.say('elsewhere')] : []), WORDS.say('reset'), 'How it works'].map((each, i) => (
              <button key={each} type="button" tabIndex={-1} aria-pressed={i === part}>{each}</button>
            ))}
          </div>
        )}
      </div>
      {elsewhereOpen && ideas.length > 0 && (
        <Elsewhere title={WORDS.say('elsewhere')} onClose={closeElsewhere}>
          {ideas.map((idea) => (
            <div key={idea.name} role="group" aria-label={idea.name}>
              <strong>{idea.name}</strong>
              {idea.places.map((to) => {
                const here = to.lesson === lesson.id && to.part === board.part;
                return (
                  <button key={`${to.lesson} ${to.part}`} type="button" disabled={here} onClick={() => goTo(to)}>
                    {here ? WORDS.say('here', placeLabel(to)) : placeLabel(to)}
                  </button>
                );
              })}
            </div>
          ))}
        </Elsewhere>
      )}
      <div className="lesson-room">
        <form className="lesson-ideas" onSubmit={check}>
          <button type="button" disabled={!board.canGoBack()} onClick={() => act(() => board.back())}>‹ {WORDS.say('back')}</button>
          <span>{WORDS.say('step of', board.step, board.steps)}</span>
          <button type="button" disabled={!board.canGoOn()} onClick={() => act(() => board.next())}>{WORDS.say('next')} ›</button>
          <span className="lesson-exercises">{WORDS.say('exercises')}:</span>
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
        {measuring && (
          // The longest this row gets, never shown, so a second line always has its room.
          <div className="lesson-ideas" aria-hidden="true">
            {[`‹ ${WORDS.say('back')}`, `${WORDS.say('next')} ›`].map((each) => <button key={each} type="button" tabIndex={-1}>{each}</button>)}
            <span>{WORDS.say('step of', board.steps, board.steps)}</span>
            <span className="lesson-exercises">{WORDS.say('exercises')}:</span>
            {LEVELS.map(({ id, label }) => <button key={id} type="button" tabIndex={-1} aria-pressed>{label}</button>)}
            <span>{WORDS.say('answer')}:{' '}<input type="text" size={8} tabIndex={-1} readOnly /></span>
            <button type="button" tabIndex={-1}>{WORDS.say('check')}</button>
          </div>
        )}
      </div>
      <div className="gravity-words lesson-words" ref={words} style={room ? { minHeight: room } : undefined}>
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
      <div className="lesson-pictures">
        <div className="lesson-picture" role="group" tabIndex={0} aria-label={`${board.title()}. ${board.keys()}`}
          onPointerDown={press} onPointerMove={drag} onPointerUp={release} onPointerCancel={release}
          onKeyDown={key} onFocus={() => focus(true)} onBlur={() => focus(false)}>
          <Drawing paint={picture} label={board.title()} frame={frame} />
        </div>
        <Drawing paint={side} label={board.describe()} frame={frame} />
        <p className="lesson-read" aria-live="polite">{board.describe()}</p>
      </div>
      <div className="lesson-room">
        <div className="lesson-commands">
          {board.commands().map(({ label, help, on, run }) => (
            <button key={label} type="button" title={help} aria-pressed={on} onClick={() => act(run)}>{label}</button>
          ))}
        </div>
        {measuring && everyCommands.map((labels) => (
          <div key={labels.join()} className="lesson-commands" aria-hidden="true">
            {labels.map((each) => <button key={each} type="button" tabIndex={-1} aria-pressed>{each}</button>)}
          </div>
        ))}
      </div>
      <div className="lesson-room">
        <p className="muted relativity-note">{board.keys()} {lesson.label}.</p>
        {measuring && everyKeys.map((each) => <p key={each} className="muted relativity-note" aria-hidden="true">{each} {lesson.label}.</p>)}
      </div>
      {backgroundOpen && <Background title={WORDS.say('background title')} sections={lesson.background()} onClose={closeBackground} />}
    </section>
  );
}

/** A list that closes when Escape is pressed, or anything outside it. */
function Elsewhere({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const panel = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const before = document.activeElement;
    panel.current?.querySelector<HTMLButtonElement>('button:not(:disabled)')?.focus();
    const onKey = (e: globalThis.KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose();
        (before as HTMLElement | null)?.focus?.();
      }
    };
    const onPress = (e: globalThis.PointerEvent) => {
      const at = e.target as Element;
      // The button that opened it closes it itself.
      if (!panel.current?.contains(at) && !at.closest?.('[aria-haspopup="dialog"]')) {
        onClose();
      }
    };
    window.addEventListener('keydown', onKey);
    window.addEventListener('pointerdown', onPress);
    return () => {
      window.removeEventListener('keydown', onKey);
      window.removeEventListener('pointerdown', onPress);
    };
  }, [onClose]);
  return <div className="lesson-elsewhere"><div role="dialog" aria-label={title} ref={panel}>{children}</div></div>;
}
