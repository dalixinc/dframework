// The command palette's ranking: a line-for-line port of FuzzyMatcher and CommandSearch in
// dframework-core (com.dframework.core.command), so the web palette orders commands as the desktop does.
// If one changes, change the other.

/** A successful match: higher scores are better; positions index into the text. */
export interface Match {
  score: number;
  positions: number[];
}

const MATCH = 1;
const WORD_START = 8;
const TEXT_START = 4;
const CONSECUTIVE = 5;
const GAP_START = 3;
const GAP_EXTENSION = 1;
const LEADING_GAP = 0.05;
const NONE = Number.NEGATIVE_INFINITY;

/**
 * How well {@code query} matches {@code text}, in the style of editors' command palettes: the query's characters
 * must appear in order, and matches score higher when they start words or run on. So "fdark" finds "FlatLaf Dark".
 * Returns null if they don't all appear in order. Spaces in the query are ignored; an empty query matches everything
 * with score 0.
 */
export function fuzzyMatch(query: string, text: string): Match | null {
  const q = query.replaceAll(' ', '').toLowerCase();
  const t = text.toLowerCase();
  const m = q.length;
  const n = t.length;
  if (m === 0) {
    return { score: 0, positions: [] };
  }
  if (m > n) {
    return null;
  }
  // score[i][j]: best score with q[i] matched at t[j]. from[i][j]: where q[i-1] matched on that best path.
  // run[i][j]: the bonus of the first character of the run ending at j, which letters continuing a run inherit,
  // so a whole word beats scattered word-initial letters.
  const score = Array.from({ length: m }, () => new Array<number>(n).fill(NONE));
  const from = Array.from({ length: m }, () => new Array<number>(n).fill(-1));
  const run = Array.from({ length: m }, () => new Array<number>(n).fill(0));
  for (let i = 0; i < m; i++) {
    // Skipping g >= 1 characters costs GAP_START + GAP_EXTENSION * (g - 1). For a predecessor at k <= j - 2 that is
    // linear in k, so a running maximum of score[i-1][k] + GAP_EXTENSION * k finds the best one at once.
    let bestGapped = NONE;
    let bestGappedAt = -1;
    for (let j = 0; j < n; j++) {
      if (i > 0 && j >= 2 && score[i - 1][j - 2] !== NONE) {
        const candidate = score[i - 1][j - 2] + GAP_EXTENSION * (j - 2);
        if (candidate > bestGapped) {
          bestGapped = candidate;
          bestGappedAt = j - 2;
        }
      }
      if (q[i] !== t[j]) {
        continue;
      }
      const boundary = (isWordStart(text, j) ? WORD_START : 0) + (j === 0 ? TEXT_START : 0);
      if (i === 0) {
        score[i][j] = MATCH + boundary - LEADING_GAP * j;
        from[i][j] = -1;
        run[i][j] = boundary;
        continue;
      }
      const viaGap = bestGapped === NONE ? NONE
        : bestGapped - GAP_EXTENSION * j + 2 * GAP_EXTENSION - GAP_START + MATCH + boundary;
      let viaConsecutive = NONE;
      let runBonus = boundary;
      if (j >= 1 && score[i - 1][j - 1] !== NONE) {
        runBonus = Math.max(boundary, run[i - 1][j - 1]);
        viaConsecutive = score[i - 1][j - 1] + MATCH + Math.max(runBonus, CONSECUTIVE);
      }
      if (viaConsecutive !== NONE && viaConsecutive >= viaGap) {
        score[i][j] = viaConsecutive;
        from[i][j] = j - 1;
        run[i][j] = runBonus;
      } else if (viaGap !== NONE) {
        score[i][j] = viaGap;
        from[i][j] = bestGappedAt;
        run[i][j] = boundary;
      }
    }
  }
  let end = -1;
  let best = NONE;
  for (let j = 0; j < n; j++) {
    if (score[m - 1][j] > best) {
      best = score[m - 1][j];
      end = j;
    }
  }
  if (end < 0) {
    return null;
  }
  const positions = new Array<number>(m);
  for (let i = m - 1, j = end; i >= 0; i--) {
    positions[i] = j;
    j = from[i][j];
  }
  return { score: best, positions };
}

/** The start of the text, after a separator, or a capital after a small letter (camelCase). */
function isWordStart(text: string, index: number): boolean {
  if (index === 0) {
    return true;
  }
  const prev = text[index - 1];
  const c = text[index];
  const isLetterOrDigit = (ch: string) => /[\p{L}\p{N}]/u.test(ch);
  const isLower = (ch: string) => ch !== ch.toUpperCase() && ch === ch.toLowerCase();
  const isUpper = (ch: string) => ch !== ch.toLowerCase() && ch === ch.toUpperCase();
  return !isLetterOrDigit(prev) || (isLower(prev) && isUpper(c));
}

/** One result. positions index the matched characters of the search text; empty for a blank query. */
export interface Hit<C> {
  command: C;
  positions: number[];
  recent: boolean;
}

/** How many recent commands are remembered. */
export const MAX_RECENT = 5;
const RECENT_BONUS = 3;

/**
 * Ranks commands for a query, as the desktop palettes do. A blank query lists the recent commands first, most
 * recent at the top, then the rest in alphabetical order. A query lists the matches, best first; recent ones get a
 * small bonus, and ties go to the shorter text. Commands are told apart by their search text, such as
 * "Theme › Dark", so commands rebuilt each time the palette opens are still recognised as recent.
 */
export class CommandSearch<C> {
  private readonly recentKeys: string[] = [];

  constructor(private readonly searchText: (command: C) => string) {}

  search(query: string, commands: readonly C[]): Hit<C>[] {
    if (query.trim() === '') {
      const results: Hit<C>[] = [];
      for (const key of this.recentKeys) {
        const command = commands.find((c) => this.searchText(c) === key);
        if (command !== undefined) {
          results.push({ command, positions: [], recent: true });
        }
      }
      commands
        .filter((c) => !this.recentKeys.includes(this.searchText(c)))
        .sort((a, b) => caseInsensitive(this.searchText(a), this.searchText(b)))
        .forEach((command) => results.push({ command, positions: [], recent: false }));
      return results;
    }
    const scored: { hit: Hit<C>; score: number; length: number }[] = [];
    for (const command of commands) {
      const text = this.searchText(command);
      const match = fuzzyMatch(query, text);
      if (match !== null) {
        const recent = this.recentKeys.includes(text);
        scored.push({
          hit: { command, positions: match.positions, recent },
          score: match.score + (recent ? RECENT_BONUS : 0),
          length: text.length,
        });
      }
    }
    // Array.sort is stable, like Java's, so equal commands keep their order.
    scored.sort((a, b) => b.score - a.score || a.length - b.length);
    return scored.map((s) => s.hit);
  }

  /** Notes that a command was run, so it ranks as recent. */
  remember(command: C): void {
    const key = this.searchText(command);
    const at = this.recentKeys.indexOf(key);
    if (at >= 0) {
      this.recentKeys.splice(at, 1);
    }
    this.recentKeys.unshift(key);
    this.recentKeys.length = Math.min(this.recentKeys.length, MAX_RECENT);
  }

  /** The recent commands' search texts, most recent first. */
  recent(): string[] {
    return [...this.recentKeys];
  }
}

/** Java's String.CASE_INSENSITIVE_ORDER, near enough for command names. */
function caseInsensitive(a: string, b: string): number {
  const x = a.toLowerCase();
  const y = b.toLowerCase();
  return x < y ? -1 : x > y ? 1 : 0;
}
