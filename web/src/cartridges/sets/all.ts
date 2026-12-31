// Every part of Sets and Numbers, in order.

import type { Board } from './board';
import { CountBoard } from './countBoard';
import { EquationBoard } from './equationBoard';
import { FractionBoard } from './fractionBoard';
import { InfinityBoard } from './infinityBoard';
import { PlaneBoard } from './planeBoard';
import { RealBoard } from './realBoard';
import { SetBoard } from './setBoard';
import { VennBoard } from './vennBoard';

export const allBoards = (): Board[] => [new SetBoard(), new VennBoard(), new CountBoard(), new FractionBoard(), new RealBoard(),
  new EquationBoard(), new PlaneBoard(), new InfinityBoard()];
