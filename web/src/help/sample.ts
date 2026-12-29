// A short help, for the tests of the App Decks' pages.

import type { HelpPages } from './help';

export const sampleHelp = (name: string): HelpPages => ({
  title: `${name} Help`,
  guideTitle: 'User Guide',
  topics: [
    { kind: 'heading', level: 1, anchor: 'help', text: [{ kind: 'text', text: `${name} Help` }] },
    { kind: 'heading', level: 3, anchor: 'starting', text: [{ kind: 'text', text: 'Starting' }] },
    { kind: 'paragraph', text: [{ kind: 'text', text: 'How to start. ' },
      { kind: 'link', to: 'guide#more', children: [{ kind: 'text', text: 'More in the User Guide' }] }] },
  ],
  guide: [
    { kind: 'heading', level: 3, anchor: 'more', text: [{ kind: 'text', text: 'More about starting' }] },
  ],
});
