// Run before each test file: a clean page, address and storage after every test.

import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

afterEach(() => {
  if (typeof window === 'undefined') {
    return;   // a test file that runs in plain Node, such as the GPG check's
  }
  cleanup();
  window.localStorage.clear();
  window.location.hash = '';
  delete document.documentElement.dataset.theme;
});
