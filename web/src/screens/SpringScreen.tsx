// Spring and Spring Boot in DFramework Web: the same tutorial as the desktop's (SpringView in dframework-spring and
// dframework-spring-fx). At the top the four parts; in the middle the part's picture; under it the step, what it
// says and its line of code, with Back, Next and Start again, all on one screen with no scrolling. Each part keeps
// its step, so moving between parts never loses the place in the picture. How it works opens the background.

import { useCallback, useState } from 'react';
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
  const picture = useCallback<Painter>((pen, w, h) => { drawPicture(pen, w, h, part, step); }, [part, step]);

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
      <div className="spring-picture">
        <Drawing paint={picture} label={pictureLabel(place)} frame={0} />
      </div>
      <div className="spring-step">
        <div className="spring-step-heading">
          <strong aria-live="polite">{stepHeading(place)}</strong>
          <span className="spring-step-buttons">
            <button type="button" disabled={!hasBack(place)} onClick={() => setPlace(back(place))}>{TEXT.BACK}</button>
            <button type="button" disabled={!hasNext(place)} onClick={() => setPlace(next(place))}>{TEXT.NEXT}</button>
            <button type="button" disabled={!hasBack(place)} title={TEXT.START_AGAIN_HELP}
              onClick={() => setPlace(startAgain(place))}>{TEXT.START_AGAIN}</button>
          </span>
        </div>
        <p className="spring-says">{step.text}</p>
        {step.code && <p className="spring-code"><code>{codeText(step)}</code></p>}
      </div>
      {backgroundOpen && (
        <Background title={TEXT.BACKGROUND_TITLE} sections={backgroundSections(place)} onClose={closeBackground} />
      )}
    </section>
  );
}
