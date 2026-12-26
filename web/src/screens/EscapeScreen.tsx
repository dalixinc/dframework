// Escape Velocity in DFramework Web: the same tutorial as the desktop's (EscapeView in dframework-escape and
// dframework-escape-fx). At the top the planet and the speed when the engines stop, typed or dragged; under them the
// planet's escape velocity and what happens at that speed; then the rocket's path and the graph of its height
// against time, and the formula, all on one screen with no scrolling. How it works opens the background.

import { useCallback, useId, useState } from 'react';
import { drawHeightGraph, drawPath } from '../cartridges/escape/drawings';
import type { Launch, Planet } from '../cartridges/escape/escape';
import {
  PLANETS, TEXT, backgroundSections, escapeVelocity, escapeVelocityText, kilometresPerSecond, launch, planet,
  readSpeed, verdictText,
} from '../cartridges/escape/escape';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

/** The slider moves in steps of 10 metres a second, up to twice the planet's escape velocity. */
const SLIDER_STEP = 10;

const sliderMax = (p: Planet) => Math.round(2 * escapeVelocity(p) / SLIDER_STEP);

export function EscapeScreen(_props: ScreenProps) {
  const id = useId();
  const [typed, setTyped] = useState('8');
  const [at, setAt] = useState<Launch>(() => launch(planet('EARTH'), 8_000));
  const [problem, setProblem] = useState('');
  const [backgroundOpen, setBackgroundOpen] = useState(false);

  const show = (next: Launch) => {
    setAt(next);
    setProblem('');
  };

  const type = (text: string) => {
    setTyped(text);
    const result = readSpeed(text);
    if (result.ok) {
      show(launch(at.planet, result.metresPerSecond));
    } else {
      setProblem(result.problem);
    }
  };

  const drag = (value: number) => {
    const next = launch(at.planet, Math.round(value) * SLIDER_STEP);
    setTyped(kilometresPerSecond(next.speed));
    show(next);
  };

  // A new planet keeps the speed, so the same speed can be tried against each; a problem typed stays.
  const choose = (chosen: Planet) => setAt(launch(chosen, at.speed));

  const toEscapeVelocity = () => {
    const exactly = launch(at.planet, escapeVelocity(at.planet));
    setTyped(kilometresPerSecond(exactly.speed));
    show(exactly);
  };

  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const sliderValue = Math.min(sliderMax(at.planet), Math.round(at.speed / SLIDER_STEP));
  const path = useCallback<Painter>((pen, w, h) => drawPath(pen, w, h, at), [at]);
  const graph = useCallback<Painter>((pen, w, h) => drawHeightGraph(pen, w, h, at), [at]);

  return (
    <section className="screen escape-screen">
      <p className="relativity-intro">{TEXT.INTRO}</p>
      <div className="relativity-speed">
        <label htmlFor={`${id}-planet`}>{TEXT.PLANET_LABEL}:</label>
        <select id={`${id}-planet`} value={at.planet.id} onChange={(e) => choose(planet(e.target.value as Planet['id']))}>
          {PLANETS.map((p) => <option key={p.id} value={p.id}>{p.label}</option>)}
        </select>
        <label htmlFor={`${id}-speed`} className="escape-speed-label">{TEXT.SPEED_LABEL}:</label>
        <input id={`${id}-speed`} type="text" size={6} value={typed} placeholder={TEXT.SPEED_PROMPT}
          title={TEXT.SPEED_HELP} aria-invalid={problem !== ''} aria-describedby={`${id}-verdict`}
          onChange={(e) => type(e.target.value)} />
      </div>
      <div className="relativity-speed">
        <input type="range" min={0} max={sliderMax(at.planet)} value={sliderValue} aria-label={TEXT.SPEED_LABEL}
          title={TEXT.SPEED_HELP} onChange={(e) => drag(Number(e.target.value))} />
        <button type="button" onClick={toEscapeVelocity} title={TEXT.TO_ESCAPE_VELOCITY_HELP}>
          {TEXT.TO_ESCAPE_VELOCITY}
        </button>
        <button type="button" onClick={() => setBackgroundOpen(true)}
          title={`${TEXT.BACKGROUND_TITLE}, with the formula worked through`}>{TEXT.BACKGROUND_BUTTON}</button>
      </div>
      <strong className="relativity-factor">{escapeVelocityText(at.planet)}</strong>
      <p className="escape-verdict" id={`${id}-verdict`}>
        {problem ? <span className="problem" role="alert">{problem}</span> : verdictText(at)}
      </p>
      <div className="escape-pictures">
        <Drawing paint={path} label={`${TEXT.PATH_HEADING}: ${verdictText(at)}`} frame={0} />
        <Drawing paint={graph} label={TEXT.GRAPH_HEADING} frame={0} />
      </div>
      <p className="muted relativity-note">{TEXT.FORMULA}</p>
      {backgroundOpen
        && <Background title={TEXT.BACKGROUND_TITLE} sections={backgroundSections(at)} onClose={closeBackground} />}
    </section>
  );
}
