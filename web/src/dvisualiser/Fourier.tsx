// Fourier's idea, one step at a time: sine waves added together until they come close to another shape. The server works
// out the waves, as it does the equations.

import { useEffect, useState } from 'react';
import type { GraphApi, WavesAnswer } from './api';
import { GraphSide } from './Picture';

/** How long each sine wave is looked at before the next, while it's playing: as on the desktop. */
const STEP_MILLIS = 400;

export function Fourier({ api, dark, showing }: { api: GraphApi; dark: boolean; showing: boolean }) {
  const [shape, setShape] = useState('SQUARE');
  const [count, setCount] = useState(3);
  /** What's in the number box, which can be empty while it's typed in. */
  const [typed, setTyped] = useState('3');
  const [each, setEach] = useState(true);
  const [target, setTarget] = useState(true);
  const [playing, setPlaying] = useState(false);
  const [answer, setAnswer] = useState<WavesAnswer>();
  const [problem, setProblem] = useState('');
  const most = answer?.most ?? 50;

  useEffect(() => {
    const going = new AbortController();
    api.waves({ shape, count, each, target }, going.signal).then((now) => {
      if (!going.signal.aborted) {
        setAnswer(now);
        setProblem('');
      }
    }, (e: Error) => {
      if (!going.signal.aborted) {
        setProblem(e.message);
        setPlaying(false);
      }
    });
    return () => going.abort();
  }, [api, shape, count, each, target]);

  const choose = (wanted: number) => {
    const now = Math.min(most, Math.max(1, Math.round(wanted)));
    setCount(now);
    setTyped(String(now));
  };

  // It doesn't go on playing behind another screen.
  useEffect(() => {
    if (!showing) {
      setPlaying(false);
    }
  }, [showing]);

  useEffect(() => {
    if (!playing) {
      return;
    }
    if (count >= most) {
      setPlaying(false);
      return;
    }
    const next = setTimeout(() => {
      setCount(count + 1);
      setTyped(String(count + 1));
    }, STEP_MILLIS);
    return () => clearTimeout(next);
  }, [playing, count, most]);

  const playOrStop = () => {
    if (!playing && count >= most) {
      choose(1);   // from the first again
    }
    setPlaying(!playing);
  };

  return (
    <div className="graph-desk">
      <div className="graph-left">
        <h2><label htmlFor="shape">Shape</label></h2>
        <select id="shape" className="graph-shape" value={shape} onChange={(e) => setShape(e.target.value)}>
          {(answer?.shapes ?? [{ id: shape, label: 'Square wave' }]).map(({ id, label }) => (
            <option key={id} value={id}>{label}</option>
          ))}
        </select>

        <h2>How many sine waves</h2>
        <div className="graph-count">
          <input type="range" min={1} max={most} value={count} aria-label="Sine waves, as a slider"
            onChange={(e) => choose(Number(e.target.value))} />
          <input type="number" min={1} max={most} value={typed} aria-label="Sine waves"
            onChange={(e) => {
              if (e.target.value === '') {
                setTyped('');
              } else {
                choose(Number(e.target.value));
              }
            }}
            onBlur={() => setTyped(String(count))} />
        </div>
        <button type="button" title="Add the sine waves one at a time" onClick={playOrStop}>
          {playing ? 'Stop' : 'Play'}
        </button>
        <label className="graph-choice">
          <input type="checkbox" checked={each} onChange={(e) => setEach(e.target.checked)} />
          Show each sine wave
        </label>
        <label className="graph-choice">
          <input type="checkbox" checked={target} onChange={(e) => setTarget(e.target.checked)} />
          Show the shape they're making
        </label>

        <h2>The sum</h2>
        <p>{answer?.formula}</p>
        <h2>What to notice</h2>
        <p>{answer?.note}</p>
      </div>
      <GraphSide answer={answer} dark={dark} problem={problem} />
    </div>
  );
}
