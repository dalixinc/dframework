// What a lesson's screen needs to know about it, as on the desktop (LessonInfo in dframework-learning-core).

import type { Section } from '../relativity/relativity';
import type { LessonBoard } from './board';
import { LessonFile } from './learning';

export interface LessonInfo {
  /** The Cartridge's id. */
  id: string;
  /** Such as "Mathematics, lesson 1". */
  label: string;
  words: LessonFile;
  boards: () => LessonBoard[];
  background: () => Section[];
}

/** A lesson's own file, along with the words that every lesson's screen uses. */
export const lessonFile = (text: string) => new LessonFile(`${__LEARNING_COMMON__}\n${text}`);

/** Where somebody has got to in a lesson. Its parts are made when it's first opened. */
export interface LessonPlace {
  part: number;
  boards: LessonBoard[] | null;
}

/** How a lesson finds the others in the same App Deck. */
export interface LessonLinks {
  /** Where they've got to in each lesson, by its id, until the page is closed. */
  places: Map<string, LessonPlace>;
  canOpen: (lesson: string) => boolean;
  /** Opens a lesson at a part, counted from 1. */
  open: (lesson: string, part: number) => void;
}
