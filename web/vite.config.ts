// Vite builds DFramework Web into dist/: plain HTML, CSS, JavaScript and icons, nothing for a server to run.
// defineConfig comes from Vitest so the same file can hold the tests' settings.
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  // Relative paths, so dist/ works at the root of a site or in any folder under it.
  base: './',
  build: {
    outDir: 'dist',
    // Under "assets", not a name starting with a dot: the D Server answers 404 for those.
    assetsDir: 'assets',
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{ts,tsx}'],
    setupFiles: ['src/testSetup.ts'],
  },
});
