// Vite builds DFramework Web into dist/: plain HTML, CSS, JavaScript and icons, nothing for a server to run.
// defineConfig comes from Vitest so the same file can hold the tests' settings.
import { readFileSync } from 'node:fs';
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// DFramework's version, read from the same gradle.properties the desktop's jars are stamped from, so the
// web status bar always shows the version this copy was built from. A build that can't find it says so.
function dframeworkVersion(): string {
  try {
    const properties = readFileSync(new URL('../gradle.properties', import.meta.url), 'utf8');
    return /^version=(.+)$/m.exec(properties)?.[1].trim() ?? 'unknown';
  } catch {
    return 'unknown';
  }
}

export default defineConfig({
  plugins: [react()],
  // Relative paths, so dist/ works at the root of a site or in any folder under it.
  base: './',
  // Written into the code where it says __DFRAMEWORK_VERSION__ (declared in src/version.d.ts).
  define: {
    __DFRAMEWORK_VERSION__: JSON.stringify(dframeworkVersion()),
  },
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
