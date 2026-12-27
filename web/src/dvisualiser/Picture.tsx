// What every screen of DVisualiser shows on its right: the legend and the graph.

import { useCallback, useLayoutEffect, useRef } from 'react';
import type { Drawing } from './api';
import { drawGraph } from './drawing';

export function Problem({ text }: { text: string | undefined }) {
  return text ? <p className="graph-problem problem" role="alert">{text}</p> : null;
}

/** The legend over the graph, and anything that's wrong over both. */
export function GraphSide({ answer, dark, problem }: { answer: Drawing | undefined; dark: boolean; problem: string }) {
  return (
    <div className="graph-right">
      <Problem text={problem} />
      <ul className="graph-legend" aria-label="Legend">
        {answer?.curves.map((curve, i) => curve.text && (
          <li key={i}><i style={{ background: dark ? curve.dark : curve.light }} />{curve.text}</li>
        ))}
      </ul>
      {answer && <Picture answer={answer} dark={dark} />}
    </div>
  );
}

/** The graph, on a canvas the size of the space it's given. */
function Picture({ answer, dark }: { answer: Drawing; dark: boolean }) {
  const holder = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);

  const draw = useCallback(() => {
    const paper = canvas.current!;
    const { clientWidth: width, clientHeight: height } = holder.current!;
    const sharp = window.devicePixelRatio || 1;
    paper.width = Math.round(width * sharp);
    paper.height = Math.round(height * sharp);
    const g = paper.getContext('2d');
    if (!g) {
      return;
    }
    g.scale(sharp, sharp);
    const style = getComputedStyle(paper);
    drawGraph(g, answer, width, height, {
      text: style.color, muted: style.getPropertyValue('--muted').trim(), grid: style.getPropertyValue('--graph-grid').trim(),
      paper: style.getPropertyValue('--field').trim(),
      font: `12px ${style.fontFamily}`, dark,
    });
  }, [answer, dark]);

  useLayoutEffect(() => {
    draw();
    if (typeof ResizeObserver === 'undefined') {
      return;
    }
    const watch = new ResizeObserver(draw);
    watch.observe(holder.current!);
    return () => watch.disconnect();
  }, [draw]);

  return (
    <div ref={holder} className="graph-picture">
      <canvas ref={canvas} role="img"
        aria-label={`Graph of ${answer.curves.map((c) => c.text).filter(Boolean).join(', ') || 'nothing yet'}`} />
    </div>
  );
}
