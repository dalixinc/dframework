// Dividing a digit at a time, until nothing is left over or a remainder comes round again, as on the desktop (Division in
// dframework-sets-core).

export interface Division {
  /** What's divided, without any minus sign. */
  top: number;
  bottom: number;
  negative: boolean;
  /** The digits, starting with the whole part, and what's left over after each. */
  digits: number[];
  remainders: number[];
  /** The digits that repeat, or nothing if it stops. */
  block: string;
  /** The remainders that go round. */
  loop: number[];
  /** Such as 0.375, or 0.1818…, with enough of the digits to see what repeats. */
  decimal: string;
}

export function divide(top: number, bottom: number): Division {
  const digits: number[] = [];
  const remainders: number[] = [];
  let left = Math.abs(top);
  let from = -1;
  for (;;) {
    digits.push(Math.floor(left / bottom));
    const over = left % bottom;
    const before = remainders.indexOf(over);
    remainders.push(over);
    if (over === 0 || before >= 0) {
      from = over === 0 ? -1 : before;
      break;
    }
    left = over * 10;
  }
  const stops = from < 0;
  const block = stops ? '' : digits.slice(from + 1).join('');
  const whole = (top < 0 ? '−' : '') + digits[0];
  const decimal = stops ? whole + (digits.length > 1 ? `.${digits.slice(1).join('')}` : '')
    : `${whole}.${digits.slice(1, from + 1).join('')}${block.repeat(block.length === 1 ? 3 : 2)}…`;
  return { top: Math.abs(top), bottom, negative: top < 0, digits, remainders, block, loop: stops ? [] : remainders.slice(from, -1), decimal };
}
