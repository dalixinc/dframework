// Spring and Spring Boot in DFramework Web: the same tutorial as the desktop's (SpringView in dframework-spring and
// dframework-spring-fx). At the top the four parts; in the middle the part's picture; under it the step, what it
// says and its line of code, with Back, Next and Start again, all on one screen with no scrolling. Each part keeps
// its step, so moving between parts never loses the place in the picture. How it works opens the background.

import { useCallback, useLayoutEffect, useRef, useState } from 'react';
import { drawPicture } from '../cartridges/spring/drawings';
import type { Place } from '../cartridges/spring/spring';
import {
  TEXT, back, backgroundSections, choose, codeText, hasBack, hasNext, next, partButton, parts, pictureLabel,
  placePart, placeStep, startAgain, startingPlace, stepHeading,
} from '../cartridges/spring/spring';
import type { ScreenProps } from './screen';
import type { Painter } from './tutorial';
import { Background, Drawing } from './tutorial';

export function SpringScreen(_props: ScreenProps) {
  const [place, setPlace] = useState<Place>(() => startingPlace());
  const [backgroundOpen, setBackgroundOpen] = useState(false);
  const part = placePart(place);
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
    const cut = drawPicture(pen, w, h, part, step);
    if (pictureBox.current) {
      pictureBox.current.dataset.cutShort = String(cut);
    }
  }, [part, step]);

  return (
    <section className="screen spring-screen">
      <p className="relativity-intro">{TEXT.INTRO}</p>
      <div className="spring-parts" role="group" aria-label={TEXT.PARTS_LABEL}>
        <span>{TEXT.PARTS_LABEL}:</span>
        {parts().map((p, i) => (
          <button key={p.id} type="button" aria-pressed={i === place.part} title={TEXT.PARTS_HELP}
            onClick={() => setPlace(choose(place, i))}>{partButton(i, p)}</button>
        ))}
        <span className="spring-gap" />
        <button type="button" onClick={() => setBackgroundOpen(true)}
          title={`${TEXT.BACKGROUND_TITLE}, and where you are`}>{TEXT.BACKGROUND_BUTTON}</button>
      </div>
      <p className="muted relativity-note">{part.summary}</p>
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
        <p className="spring-says">{step.text}</p>
        <p className="spring-code"><code>{codeText(step) || '\u00a0'}</code></p>
        {/* Every step's words, out of sight at the same width, to measure the tallest: only where the page can
            watch its own width, so not in tests. */}
        <div className="spring-measure" aria-hidden="true" ref={measure}>
          {measuring && parts().flatMap((p) => p.steps).map((s, i) => (
            <div key={i}>
              <p className="spring-says">{s.text}</p>
              <p className="spring-code"><code>{codeText(s) || '\u00a0'}</code></p>
            </div>
          ))}
        </div>
      </div>
      {backgroundOpen && (
        <Background title={TEXT.BACKGROUND_TITLE} sections={backgroundSections(place)} onClose={closeBackground} />
      )}
    </section>
  );
}
