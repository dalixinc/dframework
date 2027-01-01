// One part of Adding to Towers, as on the desktop (TowersBoard in dframework-towers-core). The words and exercises are the
// desktop's own file.

import { Fraction } from '../learning/fraction';
import { isTyped } from '../learning/learning';
import { lessonFile } from '../learning/lesson';
import { ViewsBoard } from '../learning/viewsBoard';

export const WORDS = lessonFile(__TOWERS_LESSON__);

export abstract class TowersBoard extends ViewsBoard {
  constructor(part: number, views: string[]) {
    super(WORDS, part, views);
  }

  /** An exercise that's done in the picture only makes sense in the view it starts with. */
  protected keepsView(): boolean {
    const { now } = this.practice;
    return now !== null && !isTyped(now);
  }
}

/** With a proper minus sign. */
export const signed = (number: number) => String(new Fraction(number));
export const within = (least: number, number: number, most: number) => Math.max(least, Math.min(most, number));
/** Such as "1 step" or "3 steps". */
export const count = (name: string, many: number, ...others: (string | number)[]) =>
  WORDS.say(many === 1 ? `${name} 1` : name, signed(many), ...others);
/** Small and high up, as a power is written: 16 is ¹⁶. */
export const raised = (number: number | bigint) => String(number).replace(/\d/g, (digit) => '⁰¹²³⁴⁵⁶⁷⁸⁹'[Number(digit)]);
/** Such as "65,536". */
export const commas = (number: number | bigint) => String(number).replace(/\B(?=(\d{3})+$)/g, ',');
