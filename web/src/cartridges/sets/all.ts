// Every part of Sets and Numbers, in order.

import type { LessonBoard } from '../learning/board';
import type { LessonInfo } from '../learning/lesson';
import { SETS } from './board';
import { CountBoard } from './countBoard';
import { EquationBoard } from './equationBoard';
import { FractionBoard } from './fractionBoard';
import { InfinityBoard } from './infinityBoard';
import { PlaneBoard } from './planeBoard';
import { RealBoard } from './realBoard';
import { SetBoard } from './setBoard';
import { VennBoard } from './vennBoard';

export const allBoards = (): LessonBoard[] => [new SetBoard(), new VennBoard(), new CountBoard(), new FractionBoard(), new RealBoard(),
  new EquationBoard(), new PlaneBoard(), new InfinityBoard()];

export const SETS_LESSON: LessonInfo = { ...SETS, boards: allBoards };
