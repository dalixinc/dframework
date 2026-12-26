// Orbits in DFramework Web: the same tutorial as the desktop's (OrbitsView in dframework-orbits and
// dframework-orbits-fx). At the top the planet, the height and the sideways speed when the engines stop, typed or
// dragged; under them the circular orbital speed and escape velocity at that height, and which path the speed gives;
// then the rocket's path round the planet and the graph of its height against time, and the formulas, all on one
// screen with no scrolling. How it works opens the background.

import { useCallback, useId, useState } from 'react';
import { PLANETS, kilometresPerSecond, planet, readSpeed } from '../cartridges/escape/escape';
import type { Planet } from '../cartridges/escape/escape';
import { drawHeightGraph, drawPath } from '../cartridges/orbits/drawings';
import type { Orbit } from '../cartridges/orbits/orbits';
import {
  MAX_SPEED, TEXT, backgroundSections, circularSpeed, escapeVelocity, kilometres, orbit, readHeight, speedsText,
  verdictText, withSpeed,
} from '../cartridges/orbits/orbits';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

/** The speed slider moves in steps of 10 metres a second, up to 1.6 times escape velocity at the height. */
const SPEED_STEP = 10;
/** The height slider moves in steps of 10 kilometres, up to twice the planet's radius. */
const HEIGHT_STEP = 10_000;
const SPEED_RANGE = 1.6;

const heightMax = (p: Planet) => Math.round(2 * p.radius / HEIGHT_STEP);
const speedMax = (at: Orbit) => Math.round(SPEED_RANGE * escapeVelocity(at) / SPEED_STEP);

export function OrbitsScreen(_props: ScreenProps) {
  const id = useId();
  const [heightTyped, setHeightTyped] = useState('400');
  const [speedTyped, setSpeedTyped] = useState('7');
  const [at, setAt] = useState<Orbit>(() => orbit(planet('EARTH'), 400_000, 7_000));
  const [problem, setProblem] = useState('');
  const [backgroundOpen, setBackgroundOpen] = useState(false);

  const show = (next: Orbit) => {
    setAt(next);
    setProblem('');
  };

  const typed = (heightText: string, speedText: string) => {
    const height = readHeight(heightText);
    const speed = readSpeed(speedText);
    if (height.ok && speed.ok) {
      show(orbit(at.planet, height.metres, speed.metresPerSecond));
    } else {
      setProblem(!height.ok ? height.problem : !speed.ok ? speed.problem : '');
    }
  };

  const typeHeight = (text: string) => {
    setHeightTyped(text);
    typed(text, speedTyped);
  };

  const typeSpeed = (text: string) => {
    setSpeedTyped(text);
    typed(heightTyped, text);
  };

  const dragHeight = (value: number) => {
    const height = Math.round(value) * HEIGHT_STEP;
    setHeightTyped(kilometres(height));
    show(orbit(at.planet, height, at.speed));
  };

  const dragSpeed = (value: number) => {
    const next = withSpeed(at, Math.round(value) * SPEED_STEP);
    setSpeedTyped(kilometresPerSecond(next.speed));
    show(next);
  };

  // A new planet keeps the height and speed, so the same can be tried against each; a problem typed stays.
  const choose = (chosen: Planet) => setAt(orbit(chosen, at.height, at.speed));

  const setSpeed = (speed: number) => {
    const exactly = withSpeed(at, Math.min(MAX_SPEED, speed));
    setSpeedTyped(kilometresPerSecond(exactly.speed));
    if (!readHeight(heightTyped).ok) {
      setHeightTyped(kilometres(exactly.height));
    }
    show(exactly);
  };

  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const path = useCallback<Painter>((pen, w, h) => drawPath(pen, w, h, at), [at]);
  const graph = useCallback<Painter>((pen, w, h) => drawHeightGraph(pen, w, h, at), [at]);
  const verdict = verdictText(at);

  return (
    <section className="screen orbits-screen">
      <p className="relativity-intro">{TEXT.INTRO}</p>
      <div className="relativity-speed">
        <label htmlFor={`${id}-planet`}>{TEXT.PLANET_LABEL}:</label>
        <select id={`${id}-planet`} value={at.planet.id} onChange={(e) => choose(planet(e.target.value as Planet['id']))}>
          {PLANETS.map((p) => <option key={p.id} value={p.id}>{p.label}</option>)}
        </select>
        <label htmlFor={`${id}-height`} className="escape-speed-label">{TEXT.HEIGHT_LABEL}:</label>
        <input id={`${id}-height`} type="text" size={6} value={heightTyped} placeholder={TEXT.HEIGHT_PROMPT}
          title={TEXT.HEIGHT_HELP} aria-invalid={!readHeight(heightTyped).ok} aria-describedby={`${id}-verdict`}
          onChange={(e) => typeHeight(e.target.value)} />
        <input type="range" min={0} max={heightMax(at.planet)} aria-label={TEXT.HEIGHT_LABEL} title={TEXT.HEIGHT_HELP}
          value={Math.min(heightMax(at.planet), Math.round(at.height / HEIGHT_STEP))}
          onChange={(e) => dragHeight(Number(e.target.value))} />
      </div>
      <div className="relativity-speed">
        <label htmlFor={`${id}-speed`}>{TEXT.SPEED_LABEL}:</label>
        <input id={`${id}-speed`} type="text" size={6} value={speedTyped} placeholder={TEXT.SPEED_PROMPT}
          title={TEXT.SPEED_HELP} aria-invalid={!readSpeed(speedTyped).ok} aria-describedby={`${id}-verdict`}
          onChange={(e) => typeSpeed(e.target.value)} />
        <input type="range" min={0} max={speedMax(at)} aria-label={TEXT.SPEED_LABEL} title={TEXT.SPEED_HELP}
          value={Math.min(speedMax(at), Math.round(at.speed / SPEED_STEP))}
          onChange={(e) => dragSpeed(Number(e.target.value))} />
      </div>
      <div className="relativity-speed">
        <button type="button" onClick={() => setSpeed(circularSpeed(at))} title={TEXT.TO_CIRCULAR_HELP}>
          {TEXT.TO_CIRCULAR}
        </button>
        <button type="button" onClick={() => setSpeed(escapeVelocity(at))} title={TEXT.TO_ESCAPE_HELP}>
          {TEXT.TO_ESCAPE}
        </button>
        <button type="button" onClick={() => setBackgroundOpen(true)}
          title={`${TEXT.BACKGROUND_TITLE}, with the formulas worked through`}>{TEXT.BACKGROUND_BUTTON}</button>
      </div>
      <strong className="relativity-factor">{speedsText(at)}</strong>
      <p className="escape-verdict" id={`${id}-verdict`}>
        {problem ? <span className="problem" role="alert">{problem}</span> : verdict}
      </p>
      <div className="escape-pictures">
        <Drawing paint={path} label={`${TEXT.PATH_HEADING}: ${verdict}`} frame={0} />
        <Drawing paint={graph} label={TEXT.GRAPH_HEADING} frame={0} />
      </div>
      <p className="muted relativity-note">{TEXT.FORMULA}</p>
      {backgroundOpen
        && <Background title={TEXT.BACKGROUND_TITLE} sections={backgroundSections(at)} onClose={closeBackground} />}
    </section>
  );
}
