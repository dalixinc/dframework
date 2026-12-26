// General Relativity's pictures in DFramework Web: each keeps inside its box for every choice and size, as the
// desktop's GravityDrawingsTest checks.

import { describe, expect, it } from 'vitest';
import type { Ink, Pen } from '../relativity/drawings';
import { depth, drawLeft, drawRight, objectPath } from './drawings';
import { BODIES, TEXT, body, everyChoice, startingPlace } from './gravity';
import type { Place } from './gravity';

function recording(width: number, height: number) {
  const words: string[] = [];
  const outside: string[] = [];
  // The middle of each star drawn, a polygon of 10 points, as y.
  const stars: number[] = [];
  const inside = (what: string, x: number, y: number) => {
    if (x < -0.5 || x > width + 0.5 || y < -0.5 || y > height + 0.5) {
      outside.push(`${what} at ${Math.round(x)}, ${Math.round(y)}`);
    }
  };
  const pen: Pen = {
    ink: (_ink: Ink) => {},
    line: (x1, y1, x2, y2) => { inside('line', x1, y1); inside('line', x2, y2); },
    polyline: (xs, ys) => xs.forEach((x, i) => inside('polyline', x, ys[i])),
    polygon: (xs, ys) => {
      if (xs.length === 10) {
        stars.push(ys.reduce((a, b) => a + b, 0) / ys.length);
      }
      xs.forEach((x, i) => inside('polygon', x, ys[i]));
    },
    oval: (x, y, w, h) => { inside('oval', x, y); inside('oval', x + w, y + h); },
    text: (text, x, y, bold) => {
      words.push(text);
      inside(`"${text}"`, x, y - 12);
      inside(`"${text}"`, x + pen.textWidth(text, bold), y);
    },
    textWidth: (text) => text.length * 6.5,
    lineHeight: () => 16,
    ascent: () => 12,
  };
  return { pen, words, outside, stars };
}

const at = (change: Partial<Place>): Place => ({ ...startingPlace(), ...change });
const drawn = (draw: typeof drawLeft, place: Place, w = 480, h = 300) => {
  const r = recording(w, h);
  draw(r.pen, w, h, place);
  return r;
};

describe("General Relativity's pictures", () => {
  it('keep inside their boxes for every choice and size', () => {
    for (const place of everyChoice()) {
      for (const [w, h] of [[200, 150], [360, 190], [480, 300], [900, 400], [300, 520]]) {
        expect(drawn(drawLeft, place, w, h).outside, `left, ${JSON.stringify(place)}, ${w}×${h}`).toEqual([]);
        expect(drawn(drawRight, place, w, h).outside, `right, ${JSON.stringify(place)}, ${w}×${h}`).toEqual([]);
      }
    }
  });

  it('show the same inside the lift, whichever way it is moving', () => {
    expect(drawn(drawRight, at({ lift: 'IN_ROCKET' })).words).toEqual(drawn(drawRight, at({ lift: 'ON_EARTH' })).words);
    expect(drawn(drawLeft, at({ lift: 'ON_EARTH' })).words.join(' ')).toContain(TEXT.GRAVITY_PULLS);
    expect(drawn(drawLeft, at({ lift: 'IN_ROCKET' })).words.join(' ')).toContain('speeds it up');
  });

  it('say what each part shows', () => {
    expect(drawn(drawLeft, at({ part: 'CURVED_SPACETIME' })).words).toContain(TEXT.FLAT_HEADING);
    expect(drawn(drawLeft, at({ part: 'LIGHT_BENDING' })).words)
      .toEqual(expect.arrayContaining([TEXT.RAY_HEADING, TEXT.THE_SUN, TEXT.TRUE_STAR, TEXT.SEEN_STAR]));
    expect(drawn(drawRight, at({ part: 'LIGHT_BENDING' })).words)
      .toEqual(expect.arrayContaining([TEXT.BEND_HEADING, TEXT.BEND_AXIS, '1.75']));
    expect(drawn(drawRight, at({ part: 'LIGHT_BENDING', closest: 3 })).words)
      .toEqual(expect.arrayContaining(["1.75 at the Sun's edge", '0.58']));
    expect(drawn(drawRight, at({ part: 'TIME_DILATION' })).words)
      .toEqual(expect.arrayContaining([TEXT.GAIN_HEADING, TEXT.GAIN_AXIS, TEXT.SATNAV, '45.7']));
  });

  it('draw starlight passing closer bent more', () => {
    for (const [w, h] of [[200, 150], [300, 200], [400, 280], [480, 300], [900, 400]]) {
      let last = Infinity;
      for (const closest of [1, 1.5, 2.5, 5, 10]) {
        const ray = drawn(drawLeft, at({ part: 'LIGHT_BENDING', closest }), w, h);
        expect(ray.stars, `${closest} at ${w}`).toHaveLength(2);
        // How far the star appears from where it really is.
        const moved = ray.stars[0] - ray.stars[1];
        expect(moved, `${closest} at ${w}`).toBeGreaterThan(0);
        expect(moved, `${closest} at ${w}`).toBeLessThan(last);
        last = moved;
      }
    }
    // At the Sun's edge, both stars are far enough apart to be named.
    expect(drawn(drawLeft, at({ part: 'LIGHT_BENDING' }), 400, 235).words)
      .toEqual(expect.arrayContaining([TEXT.TRUE_STAR, TEXT.SEEN_STAR]));
  });

  it('dip deeper, and curve the path more, for more mass', () => {
    const depths = BODIES.map(depth);
    expect([...depths].sort((a, b) => a - b)).toEqual(depths);
    expect(depth(body('SUN'))).toBe(1);
    const turn = (d: number) => {
      const p = objectPath(d);
      const [x0, z0] = p[0];
      const [x1, z1] = p[p.length - 1];
      return Math.abs(Math.atan2(z1 - z0, x1 - x0));
    };
    expect(turn(0)).toBeCloseTo(0, 6);
    expect(turn(depth(body('EARTH')))).toBeLessThan(turn(depth(body('SUN'))));
  });
});
