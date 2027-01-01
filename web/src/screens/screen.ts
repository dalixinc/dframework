// What every screen is given by the app.

import type { IconCatalogue, IconColour, IconSet } from '../core/icons';
import type { LessonLinks } from '../cartridges/learning/lesson';
import type { Prefs } from '../core/prefs';

export interface ScreenProps {
  prefs: Prefs;
  setPrefs: (change: Partial<Prefs>) => void;
  catalogue: IconCatalogue;
  /** Addresses of icons for the current theme and icon set. */
  icons: {
    /** A large picture: a jewel in Spectrum Jewels, if there is one, otherwise flat. */
    large: (id: string, colour?: IconColour) => string;
    /** A flat icon for the current theme. */
    small: (id: string, colour?: IconColour) => string;
    set: IconSet;
    dark: boolean;
  };
  /** How a lesson finds the others that are here. */
  lessons?: LessonLinks;
}
