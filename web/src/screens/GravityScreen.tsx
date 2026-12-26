// General Relativity in DFramework Web: the same tutorial as the desktop's (GravityView in dframework-gravity and
// dframework-gravity-fx). At the top the four parts and How it works; under them the part's own choice: the lift,
// the mass, how close the starlight passes, or the higher clock's height; then the numbers and what they mean, the
// part's two pictures side by side, and its note, all on one screen with no scrolling. Each part keeps what was
// chosen in it, so moving between parts never loses the place.

import { useCallback, useId, useLayoutEffect, useRef, useState } from 'react';
import { drawLeft, drawRight } from '../cartridges/gravity/drawings';
import type { BodyId, Lift, Part, Place } from '../cartridges/gravity/gravity';
import {
  BODIES, CLOSEST, FURTHEST, MAX_HEIGHT, PARTS, SATNAV_HEIGHT, TEXT, backgroundSections, everyChoice, explainText,
  noteText, numbersText, partButton, partTitle, readDistance, startingPlace,
} from '../cartridges/gravity/gravity';
import { kilometres, readHeight } from '../cartridges/orbits/orbits';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

/** The starlight slider moves in hundredths of a Sun radius. */
const CLOSEST_STEP = 0.01;
/** The height slider moves in steps of 100 kilometres, up to 40,000, as on the desktop; higher can be typed. */
const HEIGHT_STEP = 100_000;
const HEIGHT_SLIDER_MOST = 40_000_000 / HEIGHT_STEP;

const radiiText = (radii: number) => String(Math.round(radii * 100) / 100);

export function GravityScreen(_props: ScreenProps) {
  const id = useId();
  const [place, setPlace] = useState<Place>(() => startingPlace());
  const [closestTyped, setClosestTyped] = useState(() => radiiText(startingPlace().closest));
  const [heightTyped, setHeightTyped] = useState(() => kilometres(startingPlace().height));
  // A problem with what's typed belongs to its part, and stays with it.
  const [problems, setProblems] = useState<Partial<Record<Part, string>>>({});
  const [backgroundOpen, setBackgroundOpen] = useState(false);
  const problem = problems[place.part] ?? '';

  const setProblem = (part: Part, text: string) => setProblems((was) => ({ ...was, [part]: text }));
  const change = (next: Partial<Place>) => setPlace((was) => ({ ...was, ...next }));

  const typeClosest = (text: string) => {
    setClosestTyped(text);
    const read = readDistance(text);
    if (read.ok) {
      change({ closest: read.sunRadii });
      setProblem('LIGHT_BENDING', '');
    } else {
      setProblem('LIGHT_BENDING', read.problem);
    }
  };

  const setClosest = (radii: number) => {
    const exactly = Math.min(FURTHEST, Math.max(CLOSEST, radii));
    setClosestTyped(radiiText(exactly));
    change({ closest: exactly });
    setProblem('LIGHT_BENDING', '');
  };

  const typeHeight = (text: string) => {
    setHeightTyped(text);
    const read = readHeight(text);
    if (read.ok) {
      change({ height: read.metres });
      setProblem('TIME_DILATION', '');
    } else {
      setProblem('TIME_DILATION', read.problem);
    }
  };

  const setHeight = (metres: number) => {
    const exactly = Math.min(MAX_HEIGHT, Math.max(0, metres));
    setHeightTyped(kilometres(exactly));
    change({ height: exactly });
    setProblem('TIME_DILATION', '');
  };

  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const left = useCallback<Painter>((pen, w, h) => drawLeft(pen, w, h, place), [place]);
  const right = useCallback<Painter>((pen, w, h) => drawRight(pen, w, h, place), [place]);

  // Room for the longest numbers and words any choice in any part has, measured again whenever the width or the
  // font changes, so the pictures keep their size from part to part.
  // The note under them keeps room for the longest of the four notes, the same way.
  const words = useRef<HTMLDivElement>(null);
  const measure = useRef<HTMLDivElement>(null);
  const notes = useRef<HTMLDivElement>(null);
  const [room, setRoom] = useState(0);
  const [noteRoom, setNoteRoom] = useState(0);
  const measuring = typeof ResizeObserver !== 'undefined';
  useLayoutEffect(() => {
    const box = words.current;
    const all = measure.current;
    const allNotes = notes.current;
    if (!box || !all || !allNotes) {
      return undefined;
    }
    const highest = (of: HTMLElement) => Math.ceil(Math.max(0, ...[...of.children].map((c) => c.getBoundingClientRect().height)));
    const tallest = () => {
      setRoom(highest(all));
      setNoteRoom(highest(allNotes));
    };
    tallest();
    if (typeof ResizeObserver === 'undefined') {
      return undefined;
    }
    const watch = new ResizeObserver(tallest);
    watch.observe(box);
    return () => watch.disconnect();
  }, []);

  const shown = (part: Part) => place.part === part;

  return (
    <section className="screen gravity-screen">
      <p className="relativity-intro">{TEXT.INTRO}</p>
      <div className="spring-parts" role="group" aria-label={TEXT.PARTS_LABEL}>
        <span>{TEXT.PARTS_LABEL}:</span>
        {PARTS.map((p) => (
          <button key={p} type="button" aria-pressed={p === place.part} title={TEXT.PARTS_HELP}
            onClick={() => change({ part: p })}>{partButton(p)}</button>
        ))}
        <span className="spring-gap" />
        <button type="button" onClick={() => setBackgroundOpen(true)}
          title={`${TEXT.BACKGROUND_TITLE}, and where you are`}>{TEXT.BACKGROUND_BUTTON}</button>
      </div>
      {/* Every part's choice in the same place, so the row keeps its height; only the part's own is shown. */}
      <div className="gravity-controls">
        <div className="relativity-speed" hidden={!shown('EQUIVALENCE')} role="group" aria-label={TEXT.LIFT_LABEL}>
          <span>{TEXT.LIFT_LABEL}:</span>
          {(['ON_EARTH', 'IN_ROCKET'] as Lift[]).map((lift) => (
            <button key={lift} type="button" aria-pressed={place.lift === lift} onClick={() => change({ lift })}>
              {lift === 'ON_EARTH' ? TEXT.ON_EARTH : TEXT.IN_ROCKET}
            </button>
          ))}
        </div>
        <div className="relativity-speed" hidden={!shown('CURVED_SPACETIME')}>
          <label htmlFor={`${id}-mass`}>{TEXT.MASS_LABEL}:</label>
          <select id={`${id}-mass`} value={place.body} onChange={(e) => change({ body: e.target.value as BodyId })}>
            {BODIES.map((b) => <option key={b.id} value={b.id}>{b.label}</option>)}
          </select>
        </div>
        <div className="relativity-speed" hidden={!shown('LIGHT_BENDING')}>
          <label htmlFor={`${id}-closest`}>{TEXT.CLOSEST_LABEL}:</label>
          <input id={`${id}-closest`} type="text" size={5} value={closestTyped} placeholder={TEXT.CLOSEST_PROMPT}
            title={TEXT.CLOSEST_HELP} aria-invalid={!readDistance(closestTyped).ok}
            aria-describedby={`${id}-numbers`} onChange={(e) => typeClosest(e.target.value)} />
          <input type="range" min={CLOSEST / CLOSEST_STEP} max={FURTHEST / CLOSEST_STEP} aria-label={TEXT.CLOSEST_LABEL}
            title={TEXT.CLOSEST_HELP} value={Math.round(place.closest / CLOSEST_STEP)}
            onChange={(e) => setClosest(Number(e.target.value) * CLOSEST_STEP)} />
          <button type="button" title={TEXT.TO_EDGE_HELP} onClick={() => setClosest(CLOSEST)}>{TEXT.TO_EDGE}</button>
        </div>
        <div className="relativity-speed" hidden={!shown('TIME_DILATION')}>
          <label htmlFor={`${id}-height`}>{TEXT.HEIGHT_LABEL}:</label>
          <input id={`${id}-height`} type="text" size={7} value={heightTyped} placeholder={TEXT.HEIGHT_PROMPT}
            title={TEXT.HEIGHT_HELP} aria-invalid={!readHeight(heightTyped).ok} aria-describedby={`${id}-numbers`}
            onChange={(e) => typeHeight(e.target.value)} />
          <input type="range" min={0} max={HEIGHT_SLIDER_MOST} aria-label={TEXT.HEIGHT_LABEL}
            title={TEXT.HEIGHT_HELP} value={Math.min(HEIGHT_SLIDER_MOST, Math.round(place.height / HEIGHT_STEP))}
            onChange={(e) => setHeight(Number(e.target.value) * HEIGHT_STEP)} />
          <button type="button" title={TEXT.TO_SATNAV_HELP} onClick={() => setHeight(SATNAV_HEIGHT)}>
            {TEXT.TO_SATNAV}
          </button>
        </div>
      </div>
      <div className="gravity-words" ref={words} style={room ? { minHeight: room } : undefined}>
        <strong className="relativity-factor" id={`${id}-numbers`} aria-live="polite">{numbersText(place)}</strong>
        <p>{problem ? <span className="problem" role="alert">{problem}</span> : explainText(place)}</p>
        {/* Every choice's words, out of sight at the same width, to measure the tallest: only where the page can
            watch its own width, so not in tests. */}
        <div className="gravity-measure" aria-hidden="true" ref={measure}>
          {measuring && everyChoice().map((p, i) => (
            <div key={i}>
              <strong className="relativity-factor">{numbersText(p)}</strong>
              <p>{explainText(p)}</p>
            </div>
          ))}
        </div>
      </div>
      <div className="escape-pictures">
        <Drawing paint={left} label={`${partTitle(place.part)}: ${numbersText(place)}`} frame={0} />
        <Drawing paint={right} label={`${partTitle(place.part)}: ${explainText(place)}`} frame={0} />
      </div>
      <div className="gravity-words" style={noteRoom ? { minHeight: noteRoom } : undefined}>
        <p className="muted relativity-note">{noteText(place.part)}</p>
        <div className="gravity-measure" aria-hidden="true" ref={notes}>
          {measuring && PARTS.map((p) => <p key={p} className="muted relativity-note">{noteText(p)}</p>)}
        </div>
      </div>
      {backgroundOpen && (
        <Background title={TEXT.BACKGROUND_TITLE} sections={backgroundSections(place)} onClose={closeBackground} />
      )}
    </section>
  );
}
