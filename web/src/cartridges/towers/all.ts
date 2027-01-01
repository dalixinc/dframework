// Every part of Adding to Towers, in order.

import type { LessonInfo } from '../learning/lesson';
import { parseBackground } from '../relativity/relativity';
import { AddBoard } from './addBoard';
import { BeyondBoard } from './beyondBoard';
import { LadderBoard } from './ladderBoard';
import { MultiplyBoard } from './multiplyBoard';
import { PowerBoard } from './powerBoard';
import { TowerBoard } from './towerBoard';
import { WORDS } from './towersBoard';

export const TOWERS_LESSON: LessonInfo = {
  id: 'com.dframework.towers', label: 'Mathematics, lesson 2', words: WORDS,
  boards: () => [new AddBoard(), new MultiplyBoard(), new BeyondBoard(), new PowerBoard(), new TowerBoard(), new LadderBoard()],
  background: () => parseBackground(__TOWERS_BACKGROUND__),
};
