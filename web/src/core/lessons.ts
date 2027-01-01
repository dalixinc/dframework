// Keeps where somebody has got to in each lesson while the page is open, and opens one lesson from another.

import { useMemo, useRef } from 'react';
import type { LessonLinks, LessonPlace } from '../cartridges/learning/lesson';

/** @param screenOf the screen that a lesson is on here, by the lesson's id, or undefined if it isn't here. */
export function useLessons(screenOf: (lesson: string) => string | undefined, go: (screen: string) => void): LessonLinks {
  const places = useRef(new Map<string, LessonPlace>()).current;
  return useMemo(() => ({
    places,
    canOpen: (lesson) => screenOf(lesson) !== undefined,
    open: (lesson, part) => {
      const screen = screenOf(lesson);
      if (screen !== undefined) {
        places.set(lesson, { boards: places.get(lesson)?.boards ?? null, part: part - 1 });
        go(screen);
      }
    },
  }), [places, screenOf, go]);
}
