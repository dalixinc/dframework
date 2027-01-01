// One part of Sets and Numbers, as on the desktop (Board in dframework-sets-core). The words and exercises are the desktop's own file.

import { LessonBoard } from '../learning/board';
import type { LessonInfo } from '../learning/lesson';
import { lessonFile } from '../learning/lesson';
import { parseBackground } from '../relativity/relativity';

export type { Command, Key } from '../learning/board';

export const WORDS = lessonFile(__SETS_LESSON__);
export const background = () => parseBackground(__SETS_BACKGROUND__);
/** What the screen needs to know, except for the parts themselves. */
export const SETS: Omit<LessonInfo, 'boards'> = { id: 'com.dframework.sets', label: 'Mathematics, lesson 1', words: WORDS, background };

export abstract class Board extends LessonBoard {
  constructor(part: number) {
    super(WORDS, part);
  }
}
