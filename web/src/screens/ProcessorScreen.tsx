// How a Processor Works in DFramework Web: the same tutorial as the desktop's (ProcessorView in dframework-processor
// and dframework-processor-fx). At the top the choices: the whole program, or one instruction; in the middle the
// processor and memory, with the stage shown lit; under it what just happened, with Back, Next and Start again above
// the picture, all on one screen with no scrolling. Each choice keeps its step. How it works opens the background.

import { useCallback, useLayoutEffect, useRef, useState } from 'react';
import { drawPicture } from '../cartridges/processor/drawings';
import type { Place } from '../cartridges/processor/processor';
import {
  TEXT, back, backgroundSections, choices, choose, hasBack, hasNext, next, pictureLabel, placeStep, startAgain,
  startingPlace, stepHeading,
} from '../cartridges/processor/processor';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

export function ProcessorScreen(_props: ScreenProps) {
  const [place, setPlace] = useState<Place>(() => startingPlace());
  const [backgroundOpen, setBackgroundOpen] = useState(false);
  const step = placeStep(place);

  const closeBackground = useCallback(() => setBackgroundOpen(false), []);
  const pictureBox = useRef<HTMLDivElement>(null);
  const words = useRef<HTMLDivElement>(null);
  const measure = useRef<HTMLDivElement>(null);
  const [room, setRoom] = useState(0);
  const measuring = typeof ResizeObserver !== 'undefined';
  // The tallest step's words at this width, measured again whenever the width or the font changes.
  useLayoutEffect(() => {
    const box = words.current;
    const all = measure.current;
    if (!box || !all) {
      return undefined;
    }
    const tallest = () => setRoom(Math.ceil(Math.max(0, ...[...all.children].map((c) => c.getBoundingClientRect().height))));
    tallest();
    if (typeof ResizeObserver === 'undefined') {
      return undefined;
    }
    const watch = new ResizeObserver(tallest);
    watch.observe(box);
    return () => watch.disconnect();
  }, []);
  // How many words the picture last had to cut short, on the page for checking it with the browser's own font.
  const picture = useCallback<Painter>((pen, w, h) => {
    const cut = drawPicture(pen, w, h, step);
    if (pictureBox.current) {
      pictureBox.current.dataset.cutShort = String(cut);
    }
  }, [step]);

  return (
    <section className="screen processor-screen">
      <p className="relativity-intro">{TEXT.INTRO}</p>
      <div className="spring-parts" role="group" aria-label={TEXT.CHOICES_LABEL}>
        <span>{TEXT.CHOICES_LABEL}:</span>
        {choices().map((c, i) => (
          <button key={c.name} type="button" aria-pressed={i === place.choice} title={`${c.help}. ${TEXT.CHOICES_HELP}`}
            onClick={() => setPlace(choose(place, i))}>{c.name}</button>
        ))}
        <span className="spring-gap" />
        <button type="button" onClick={() => setBackgroundOpen(true)}
          title={`${TEXT.BACKGROUND_TITLE}, and where you are`}>{TEXT.BACKGROUND_BUTTON}</button>
      </div>
      {/* Above the picture, so Back and Next stay where they are, however long a step's words. */}
      <div className="spring-step-heading">
        <strong aria-live="polite">{stepHeading(place)}</strong>
        <span className="spring-step-buttons">
          <button type="button" disabled={!hasBack(place)} onClick={() => setPlace(back(place))}>{TEXT.BACK}</button>
          <button type="button" disabled={!hasNext(place)} onClick={() => setPlace(next(place))}>{TEXT.NEXT}</button>
          <button type="button" disabled={!hasBack(place)} title={TEXT.START_AGAIN_HELP}
            onClick={() => setPlace(startAgain(place))}>{TEXT.START_AGAIN}</button>
        </span>
      </div>
      <div className="spring-picture" ref={pictureBox}>
        <Drawing paint={picture} label={pictureLabel(place)} frame={0} />
      </div>
      {/* Room for the longest step's words, so the picture keeps its size from step to step. */}
      <div className="spring-words" ref={words} style={room ? { minHeight: room } : undefined}>
        <p className="spring-says">{step.says}</p>
        {/* Every step's words, out of sight at the same width, to measure the tallest: only where the page can
            watch its own width, so not in tests. */}
        <div className="spring-measure" aria-hidden="true" ref={measure}>
          {measuring && choices().flatMap((c) => c.steps).map((s, i) => (
            <div key={i}><p className="spring-says">{s.says}</p></div>
          ))}
        </div>
      </div>
      {backgroundOpen && (
        <Background title={TEXT.BACKGROUND_TITLE} sections={backgroundSections(place)} onClose={closeBackground} />
      )}
    </section>
  );
}
