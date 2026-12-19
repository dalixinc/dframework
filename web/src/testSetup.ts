// Run before each test file: a clean page, address and storage after every test.

import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

afterEach(() => {
  cleanup();
  window.localStorage.clear();
  window.location.hash = '';
  delete document.documentElement.dataset.theme;
});
