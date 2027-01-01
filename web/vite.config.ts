// Vite builds DFramework Web into dist/: plain HTML, CSS, JavaScript and icons, nothing for a server to run.
// defineConfig comes from Vitest so the same file can hold the tests' settings.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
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

// Special Relativity's background, read from the desktop's own file, so both say the same.
function relativityBackground(): string {
  return readFileSync(new URL(
    '../dframework-relativity-core/src/main/resources/com/dframework/relativity/background.txt', import.meta.url), 'utf8');
}

// Escape Velocity's, the same way.
function escapeBackground(): string {
  return readFileSync(new URL(
    '../dframework-escape-core/src/main/resources/com/dframework/escape/background.txt', import.meta.url), 'utf8');
}

// Spring and Spring Boot's tour and background, the same way.
function springFile(name: string): string {
  return readFileSync(new URL(
    `../dframework-spring-core/src/main/resources/com/dframework/spring/${name}`, import.meta.url), 'utf8');
}

// Orbits' background, the same way.
function orbitsBackground(): string {
  return readFileSync(new URL(
    '../dframework-orbits-core/src/main/resources/com/dframework/orbits/background.txt', import.meta.url), 'utf8');
}

// General Relativity's background, the same way.
function gravityBackground(): string {
  return readFileSync(new URL(
    '../dframework-gravity-core/src/main/resources/com/dframework/gravity/background.txt', import.meta.url), 'utf8');
}

// How a Processor Works' background, the same way.
function processorBackground(): string {
  return readFileSync(new URL(
    '../dframework-processor-core/src/main/resources/com/dframework/processor/background.txt', import.meta.url),
  'utf8');
}

// The Learning System's: the words that lessons share, and each lesson's words, exercises and background, the same way.
function lessonFile(lesson: 'learning' | 'sets' | 'towers', name: string): string {
  return readFileSync(new URL(
    `../dframework-${lesson}-core/src/main/resources/com/dframework/${lesson}/${name}`, import.meta.url), 'utf8');
}

export default defineConfig({
  plugins: [react()],
  // Relative paths, so dist/ works at the root of a site or in any folder under it.
  base: './',
  // Written into the code where it says __DFRAMEWORK_VERSION__ (declared in src/version.d.ts).
  define: {
    __DFRAMEWORK_VERSION__: JSON.stringify(dframeworkVersion()),
    __RELATIVITY_BACKGROUND__: JSON.stringify(relativityBackground()),
    __ESCAPE_BACKGROUND__: JSON.stringify(escapeBackground()),
    __SPRING_TOUR__: JSON.stringify(springFile('tour.txt')),
    __SPRING_BACKGROUND__: JSON.stringify(springFile('background.txt')),
    __ORBITS_BACKGROUND__: JSON.stringify(orbitsBackground()),
    __GRAVITY_BACKGROUND__: JSON.stringify(gravityBackground()),
    __PROCESSOR_BACKGROUND__: JSON.stringify(processorBackground()),
    __LEARNING_COMMON__: JSON.stringify(lessonFile('learning', 'common.txt')),
    __LEARNING_IDEAS__: JSON.stringify(lessonFile('learning', 'ideas.txt')),
    __SETS_LESSON__: JSON.stringify(lessonFile('sets', 'lesson.txt')),
    __SETS_BACKGROUND__: JSON.stringify(lessonFile('sets', 'background.txt')),
    __TOWERS_LESSON__: JSON.stringify(lessonFile('towers', 'lesson.txt')),
    __TOWERS_BACKGROUND__: JSON.stringify(lessonFile('towers', 'background.txt')),
  },
  build: {
    outDir: 'dist',
    // Six pages: DFramework Web, and the browser versions of Tracker Three (tracker/), DScribbler (dscribbler/),
    // DVisualiser (dvisualiser/), DPaint (dpaint/) and Office (office/), which their own servers serve.
    rolldownOptions: {
      input: {
        main: fileURLToPath(new URL('index.html', import.meta.url)),
        tracker: fileURLToPath(new URL('tracker/index.html', import.meta.url)),
        dscribbler: fileURLToPath(new URL('dscribbler/index.html', import.meta.url)),
        dvisualiser: fileURLToPath(new URL('dvisualiser/index.html', import.meta.url)),
        dpaint: fileURLToPath(new URL('dpaint/index.html', import.meta.url)),
        office: fileURLToPath(new URL('office/index.html', import.meta.url)),
      },
    },
    // Under "assets", not a name starting with a dot: the D Server answers 404 for those.
    assetsDir: 'assets',
  },
  // During npm run dev, these APIs are their Java servers': ./gradlew :dframework-tracker-web:run,
  // :dframework-dscribbler-web:run, :dframework-dvisualiser-web:run, :dframework-dpaint-web:run and :dframework-office-web:run.
  server: {
    proxy: {
      '/tracker-api': 'http://localhost:8200',
      '/dscribbler-api': 'http://localhost:8300',
      '/dvisualiser-api': 'http://localhost:8400',
      '/dpaint-api': 'http://localhost:8500',
      '/office-api': 'http://localhost:8600',
    },
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{ts,tsx}'],
    setupFiles: ['src/testSetup.ts'],
  },
});
