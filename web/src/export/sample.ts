// A server's answers about its export, for the tests of the App Decks' pages.

import { vi } from 'vitest';
import type { ExportApi } from './export';

export const sampleExport = (name: string, id: string): ExportApi => ({
  exports: () => Promise.resolve({ title: `Export ${name}`, intro: `Make ${name} into one zip.`, kinds: [
    { id: 'WEB', label: 'Condensed Web Zip', sentence: 'In the browser.', cannot: '', warning: '', file: `${id}-web.zip` },
    { id: 'NATIVE', label: 'Self-Contained Native Zip', sentence: 'With Java.', cannot: "It can't be made from the browser.", warning: '', file: 'x.zip' },
  ] }),
  export: vi.fn(() => Promise.resolve(new Blob(['zip']))),
});
