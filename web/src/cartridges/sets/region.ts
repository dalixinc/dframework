// The parts of a Venn diagram, and names for any way to colour them, as on the desktop (Venn in dframework-sets-core).
// A part is a number whose bits say which rings it's inside: 1 for A, 2 for B, 4 for C. A colouring has a bit for each
// part that's coloured. Everything is exact.

export const parts = (circles: number) => 1 << circles;
export const all = (circles: number) => (1 << parts(circles)) - 1;

/** The colouring that's all of one ring, 0 for A. */
export function circle(which: number, circles: number): number {
  let colours = 0;
  for (let part = 0; part < parts(circles); part++) {
    if ((part >> which) & 1) {
      colours |= 1 << part;
    }
  }
  return colours;
}

interface Name {
  colours: number;
  operator: string;
  text: string;
}

const UNION = '∪';
const INTERSECTION = '∩';
const WITHOUT = '∖';
const COMPLEMENT = '′';

const inside = (name: Name) => (name.operator === '' || name.operator === COMPLEMENT ? name.text : `(${name.text})`);

function apply(left: number, operator: string, right: number): number {
  switch (operator) {
    case UNION: return left | right;
    case INTERSECTION: return left & right;
    case WITHOUT: return left & ~right;
    default: throw new Error(`Can't read ${operator}`);
  }
}

function pair(left: Name, operator: string, right: Name): Name {
  const side = (name: Name) => (name.operator === operator && operator !== WITHOUT ? name.text : inside(name));
  return { colours: apply(left.colours, operator, right.colours), operator, text: `${side(left)} ${operator} ${side(right)}` };
}

/** Builds every expression from simpler ones, the simplest first, and keeps the first for each colouring. */
function simplest(circles: number): Name[] {
  const best: Name[] = [];
  const bySigns: Name[][] = [[]];
  const total = all(circles) + 1;
  const letter = (colours: number, text: string): Name => ({ colours, operator: '', text });
  const not = (of: Name): Name => ({ colours: all(circles) & ~of.colours, operator: COMPLEMENT, text: inside(of) + COMPLEMENT });
  let found = 0;
  for (let signs = 1; found < total; signs++) {
    const tries: Name[] = [];
    if (signs === 1) {
      for (let i = 0; i < circles; i++) {
        tries.push(letter(circle(i, circles), 'ABC'[i]));
      }
      tries.push(letter(0, '∅'), letter(all(circles), 'U'));
    } else {
      const simpler = bySigns[signs - 1];
      tries.push(...simpler.filter((each) => each.operator === UNION || each.operator === INTERSECTION).map(not));
      for (const operator of [UNION, INTERSECTION, WITHOUT]) {
        for (let left = 1; left < signs - 1; left++) {
          for (const a of bySigns[left]) {
            for (const b of bySigns[signs - 1 - left]) {
              tries.push(pair(a, operator, b));
            }
          }
        }
      }
      tries.push(...simpler.map(not));
    }
    const kept: Name[] = [];
    for (const each of tries) {
      if (!best[each.colours]) {
        best[each.colours] = each;
        kept.push(each);
        found++;
      }
    }
    bySigns.push(kept);
  }
  return best;
}

const made: Record<number, Name[]> = {};

/** The simplest name for a colouring. There are often others that are equal. */
export function nameOf(colours: number, circles: number): string {
  made[circles] ??= simplest(circles);
  return made[circles][colours].text;
}

/** What an expression colours. Signs are done from the left, and brackets say otherwise. */
export function read(expression: string, circles: number): number {
  const text = expression.replace(/ /g, '');
  let at = 0;
  const one = (): number => {
    const c = text[at++];
    let colours: number;
    if (c === '(') {
      colours = run();
      if (text[at++] !== ')') {
        throw new Error(`No ) in ${expression}`);
      }
    } else if (c !== undefined && 'ABC'.slice(0, circles).includes(c)) {
      colours = circle('ABC'.indexOf(c), circles);
    } else if (c === 'U') {
      colours = all(circles);
    } else if (c === '∅') {
      colours = 0;
    } else {
      throw new Error(`Can't read ${expression}`);
    }
    while (text[at] === COMPLEMENT) {
      at++;
      colours = all(circles) & ~colours;
    }
    return colours;
  };
  const run = (): number => {
    let colours = one();
    while (at < text.length && text[at] !== ')') {
      const operator = text[at++];
      colours = apply(colours, operator, one());
    }
    return colours;
  };
  const colours = run();
  if (at !== text.length) {
    throw new Error(`Can't read ${expression}`);
  }
  return colours;
}

/** Something that's in or out of some of the rings: the ones it's in, and the ones it says anything about. */
export interface Term {
  in: number;
  about: number;
}

function bits(of: number): number {
  let count = 0;
  for (let left = of; left; left >>= 1) {
    count += left & 1;
  }
  return count;
}

export function termColours(term: Term, circles: number): number {
  let colours = 0;
  for (let part = 0; part < parts(circles); part++) {
    if ((part & term.about) === term.in) {
      colours |= 1 << part;
    }
  }
  return colours;
}

/** The fewest terms that together are exactly this colouring, saying as little as they can. */
export function terms(colours: number, circles: number): Term[] {
  const usable: Term[] = [];
  const letters = parts(circles) - 1;
  for (let size = 0; size <= circles; size++) {
    for (let about = 0; about <= letters; about++) {
      for (let within = letters; within >= 0 && bits(about) === size; within--) {
        const term = { in: within, about };
        if ((within & ~about) === 0 && (termColours(term, circles) & ~colours) === 0) {
          usable.push(term);
        }
      }
    }
  }
  const cover = (from: number, many: number, left: number): Term[] | null => {
    if (left === 0) {
      return [];
    }
    if (many === 0) {
      return null;
    }
    for (let i = from; i < usable.length; i++) {
      const rest = cover(i + 1, many - 1, left & ~termColours(usable[i], circles));
      if (rest) {
        return [usable[i], ...rest];
      }
    }
    return null;
  };
  for (let many = 0; ; many++) {
    const found = cover(0, many, colours);
    if (found) {
      return found;
    }
  }
}
