// Special Relativity in DFramework Web: the same tutorial as the desktop's (RelativityView in
// dframework-relativity and dframework-relativity-fx). At the top the speed, typed or dragged, with the Lorentz
// factor and the speed in metres a second; under it the rocket at rest and moving, the two clocks, and the two
// graphs, all on one screen with no scrolling. How it works opens the background, with the equations.

import { useCallback, useEffect, useId, useState } from 'react';
import { drawClocks, drawLength, drawLengthGraph, drawTimeGraph } from '../cartridges/relativity/drawings';
import type { Relativity } from '../cartridges/relativity/relativity';
import {
  TEXT, backgroundSections, fraction, lorentzFactorText, readSpeed, relativity, speedText,
} from '../cartridges/relativity/relativity';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

/** Where the slider stops: 0 to 0.999, in thousandths. Typing goes closer to 1. */
const SLIDER_STEPS = 1000;

export function RelativityScreen(_props: ScreenProps) {
  const speedId = useId();
  const [typed, setTyped] = useState('0.8');
  const [at, setAt] = useState<Relativity>(() => relativity(0.8));
  const [problem, setProblem] = useState('');
  const [started, setStarted] = useState(() => performance.now());
  const [frame, setFrame] = useState(0);
  const [backgroundOpen, setBackgroundOpen] = useState(false);

  // The clocks run while the screen is shown: a new frame every 40 milliseconds, as on the desktop.
  useEffect(() => {
    const timer = window.setInterval(() => setFrame((f) => f + 1), 40);
    return () => window.clearInterval(timer);
  }, []);

  const restart = useCallback(() => {
    setStarted(performance.now());
    setFrame((f) => f + 1);
  }, []);

  const show = (next: Relativity) => {
    setAt(next);
    setProblem('');
    restart();
  };

  const type = (text: string) => {
    setTyped(text);
    const result = readSpeed(text);
    if (result.ok) {
      show(result.at);
    } else {
      setProblem(result.problem);
    }
  };

  const drag = (value: number) => {
    const next = relativity(Math.round(value) / SLIDER_STEPS);
    setTyped(fraction(next.speed));
    show(next);
  };

  const restSeconds = Math.max(0, (performance.now() - started) / 1000);
  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const sliderValue = Math.min(SLIDER_STEPS - 1, Math.round(at.speed * SLIDER_STEPS));

  const length = useCallback<Painter>((pen, w, h) => drawLength(pen, w, h, at), [at]);
  const clocks = useCallback<Painter>((pen, w, h) => drawClocks(pen, w, h, at, restSeconds),
    // A new frame draws the clocks again; restSeconds is read as each frame is drawn.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [at, frame, started]);
  const lengthGraph = useCallback<Painter>((pen, w, h) => drawLengthGraph(pen, w, h, at), [at]);
  const timeGraph = useCallback<Painter>((pen, w, h) => drawTimeGraph(pen, w, h, at), [at]);

  return (
    <section className="screen relativity-screen">
      <p className="relativity-intro">{TEXT.INTRO}</p>
      <div className="relativity-speed">
        <label htmlFor={speedId}>{TEXT.SPEED_LABEL}:</label>
        <input id={speedId} type="text" size={8} value={typed} placeholder={TEXT.SPEED_PROMPT} title={TEXT.SPEED_HELP}
          aria-invalid={problem !== ''} aria-describedby={`${speedId}-numbers`}
          onChange={(e) => type(e.target.value)} />
        <input type="range" min={0} max={SLIDER_STEPS - 1} value={sliderValue} aria-label={TEXT.SPEED_LABEL}
          title={TEXT.SPEED_HELP} onChange={(e) => drag(Number(e.target.value))} />
        <button type="button" onClick={restart}>{TEXT.RESTART_CLOCKS}</button>
        <button type="button" onClick={() => setBackgroundOpen(true)}
          title={`${TEXT.BACKGROUND_TITLE}, with the equations and the Lorentz factor`}>{TEXT.BACKGROUND_BUTTON}</button>
      </div>
      <div className="relativity-numbers" id={`${speedId}-numbers`}>
        <strong className="relativity-factor">{lorentzFactorText(at)}</strong>
        {problem
          ? <span className="problem" role="alert">{problem}</span>
          : <span>{speedText(at)}</span>}
      </div>
      <div className="relativity-pictures">
        <Drawing paint={length} label={`${TEXT.LENGTH_HEADING}: ${TEXT.AT_REST} and ${TEXT.MOVING}`} frame={0} />
        <Drawing paint={clocks} label={`${TEXT.TIME_HEADING}: ${TEXT.CLOCK_AT_REST} and ${TEXT.MOVING_CLOCK}`} frame={frame} />
        <Drawing paint={lengthGraph} label={TEXT.LENGTH_GRAPH} frame={0} />
        <Drawing paint={timeGraph} label={TEXT.TIME_GRAPH} frame={0} />
      </div>
      <p className="muted relativity-note">{TEXT.GRAPHS_NOTE}</p>
      {backgroundOpen && <Background title={TEXT.BACKGROUND_TITLE} sections={backgroundSections(at)} onClose={closeBackground} />}
    </section>
  );
}
