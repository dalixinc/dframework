// Lines one above another, with one chosen, and a note beside each, as on the desktop (Rows in dframework-towers-core).

import type { Pen } from '../relativity/drawings';
import { within } from './towersBoard';

export class Rows {
  private first = 0;
  private high = 0;

  /** If they don't all fit, the chosen one is kept in the middle. */
  draw(pen: Pen, width: number, height: number, all: number, chosen: number, textAt: number, noteAt: number,
    text: (row: number) => string, note: (row: number) => string) {
    this.high = Math.max(pen.lineHeight() + 3, height / all);
    const { high } = this;
    const fit = Math.max(1, Math.min(all, Math.floor(height / high + 0.01)));
    this.first = within(0, chosen - Math.floor(fit / 2), all - fit);
    for (let i = 0; i < fit; i++) {
      const row = this.first + i;
      const y = i * high;
      if (row === chosen) {
        const right = width - 4;
        const low = y + high - 1;
        pen.ink('accentFill');
        pen.polygon([4, right, right, 4], [y + 1, y + 1, low, low], true);
        pen.ink('accent');
        pen.polyline([4, right, right, 4, 4], [y + 1, y + 1, low, low, y + 1], 2.5);
      }
      const baseline = y + (high - pen.lineHeight()) / 2 + pen.ascent();
      pen.ink('text');
      pen.text(text(row), textAt, baseline, row === chosen);
      pen.ink(row === chosen ? 'text' : 'muted');
      pen.text(note(row), noteAt, baseline, false);
    }
  }

  get drawn(): boolean {
    return this.high > 0;
  }

  /** Which line is here. */
  at(y: number): number {
    return this.first + Math.floor(y / this.high);
  }
}
