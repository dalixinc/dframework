// The picture's layers, the top one first, and an animation's frames.

import { useEffect, useRef, useState } from 'react';
import type { State } from './api';

/** Asks the server to do something with the layers. */
type Change = (route: string, asked?: object) => void;

export function Layers({ state, change }: { state: State; change: Change }) {
  /** The layer whose name is being typed, and what's typed. */
  const [naming, setNaming] = useState<{ layer: number; name: string } | null>(null);
  const top = state.layers.length - 1;
  const on = state.layers[state.layer];
  const named = () => {
    if (naming) {
      setNaming(null);
      change('name', naming);
    }
  };
  const button = (words: string, hint: string, route: string, off = false, asked?: object) => (
    <button type="button" title={hint} disabled={off} onClick={() => change(route, asked)}>{words}</button>
  );
  return (
    <section className="paint-layers" aria-label="Layers">
      <h2>Layers</h2>
      <ul>
        {state.layers.map((layer, i) => (
          <li key={i} className={i === state.layer ? 'paint-chosen' : undefined}>
            <input type="checkbox" checked={layer.visible} aria-label={`Show ${layer.name}`}
              title="Show it or hide it" onChange={(e) => change('show', { layer: i, visible: e.target.checked })} />
            {naming?.layer === i ? (
              <input type="text" value={naming.name} aria-label="Layer's name" autoFocus onFocus={(e) => e.target.select()}
                onChange={(e) => setNaming({ layer: i, name: e.target.value })} onBlur={named}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    named();
                  } else if (e.key === 'Escape') {
                    setNaming(null);
                  }
                }} />
            ) : (
              <button type="button" aria-pressed={i === state.layer} title="Draw on this layer. Double-click to change its name"
                onClick={() => i !== state.layer && change('choose', { layer: i })}
                onKeyDown={(e) => e.key === 'F2' && setNaming({ layer: i, name: layer.name })}
                onDoubleClick={() => setNaming({ layer: i, name: layer.name })}>{layer.name}</button>
            )}
          </li>
        )).reverse()}
      </ul>
      <label>Opacity: {on.opacity}%
        <input type="range" min={0} max={100} value={on.opacity} title="How solid this layer is"
          onChange={(e) => change('fade', { layer: state.layer, opacity: Number(e.target.value) })} />
      </label>
      <div className="paint-layer-buttons">
        {button('Add', 'Add an empty layer above this one', 'add')}
        {button('Copy', 'Add a copy of this layer above it', 'copy')}
        {button('Up', 'Move this layer up', 'move', state.layer === top, { by: 1 })}
        {button('Down', 'Move this layer down', 'move', state.layer === 0, { by: -1 })}
        {button('Merge', 'Make this layer and the one below it into one', 'merge', state.layer === 0)}
        {button('Delete', 'Take this layer away', 'remove', top === 0)}
      </div>
    </section>
  );
}

/** Going from frame to frame, and playing them. A frame is shown before the next one's turn is counted. */
export function Frames({ state, playing, setPlaying, go }: {
  state: State;
  playing: boolean;
  setPlaying: (now: boolean) => void;
  go: (frame: number) => void;
}) {
  const next = useRef(go);
  useEffect(() => {
    next.current = go;
  });
  useEffect(() => {
    if (playing) {
      const wait = setTimeout(() => next.current(state.frame + 1), state.milliseconds);
      return () => clearTimeout(wait);
    }
  }, [playing, state]);
  const step = (to: number) => {
    setPlaying(false);
    go(to);
  };
  return (
    <div className="paint-frames" role="group" aria-label="Animation">
      <button type="button" aria-label="The frame before" title="The frame before" onClick={() => step(state.frame - 1)}>◀</button>
      <button type="button" className="paint-play" title="Play the animation" onClick={() => setPlaying(!playing)}>
        {playing ? 'Stop' : 'Play'}
      </button>
      <button type="button" aria-label="The next frame" title="The next frame" onClick={() => step(state.frame + 1)}>▶</button>
      <input type="range" min={1} max={state.frames} value={state.frame + 1} aria-label="Frame"
        onChange={(e) => step(Number(e.target.value) - 1)} />
      <span>Frame {state.frame + 1} of {state.frames}</span>
    </div>
  );
}
