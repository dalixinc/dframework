# DFramework Web

The dframework look in a browser: a web sibling of the Swing and JavaFX demos. It has the same Outlook bar,
breadcrumbs, command palette, light and dark themes, toasts, and Erin's Spectrum icons. It's built with React and
TypeScript, using Vite.

This is the first version, a starter. It runs entirely in the browser and doesn't look at the computer. A later
version will talk to the Java side through a small JSON service.

## What's in it

| On the bar | Screen | What it shows |
|---|---|---|
| Showcase | Welcome | What DFramework Web is, and things to try |
| | Toasts | The four kinds of toast (success, info, warning and error), where they appear, and the theme and breadcrumbs switches |
| | Icons | Every icon in Erin's two packs, in any colour and size, on a light or dark backdrop, with a search and a count |
| Applets | Disk Doctor | `applets/disk-doctor.json`, the file the desktop demos run, built into its own Outlook bar, read-only, with sample data |

- **The command palette** opens with <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>P</kbd> or <kbd>F1</kbd>, as on the
  desktop, or <kbd>Ctrl</kbd>+<kbd>K</kbd> (<kbd>Cmd</kbd>+<kbd>K</kbd> on a Mac). It goes to any screen, switches
  the theme and the icon set, and shows or hides the breadcrumbs. Its ranking is the desktop's, ported from
  `FuzzyMatcher` and `CommandSearch`.
- **The theme** starts as the browser's light or dark setting. The theme, the icon set and the breadcrumbs are
  remembered in the browser's local storage.
- **Each screen has an address** after the `#`, such as `#/icons`, so a reload or a bookmark comes back to it.

## You'll need

[Node.js](https://nodejs.org/) 24 or later, which comes with npm. Node 22.22 works too.

## Steps

1. **Development.** In a terminal:

   ```sh
   cd web
   npm ci
   npm run dev
   ```

   Then open the address Vite prints, usually <http://localhost:5173/>. Changes to the code show at once.

2. **Build.** In a terminal:

   ```sh
   cd web
   npm run build
   ```

   The result is `web/dist/`: plain HTML, CSS, JavaScript and icons, with nothing for a server to run.

3. **Serve it with the D Server.**
   1. Start a desktop demo, from the top folder of the repository:
      `./gradlew :dframework-demo:run` (Swing) or `./gradlew :dframework-fx-demo:run` (JavaFX).
   2. Open **Plugins › D Server**.
   3. For **Folder**, give the full path of `web/dist/`, such as `/home/me/dframework/web/dist`. A path that
      doesn't start with `/` or `~` is taken from your home folder.
   4. Keep port 8000, press **Start**, then **Open in browser**.

4. **Serve it anywhere else.** Point any static web server at `web/dist/`, or copy the folder to one. It works at
   the top of a site or in a folder under it. For example, from the top folder of the repository:

   ```sh
   python3 -m http.server 8000 --directory web/dist
   ```

   and open <http://localhost:8000/>.

5. **Tests.** In a terminal:

   ```sh
   cd web
   npm test
   ```

## How it's put together

```
web/
  index.html            the page
  scripts/
    sync-assets.mjs     copies Erin's icons and Disk Doctor in from the rest of the repository
  src/
    main.tsx            where the page starts
    App.tsx             the shell: header, Outlook bar, breadcrumbs, screen, status bar, palette
    styles.css          FlatLaf Light's and Dark's colours, and the shell's look
    core/               no React: the palette's ranking, icon addresses, the applet reader, saved choices
    shell/              the Outlook bar, breadcrumbs, command palette, toasts and switch
    screens/            Welcome, Toasts, Icons and Disk Doctor
```

**Erin's icons aren't copied into the repository twice.** Before `dev`, `build` and `test`, npm runs
`scripts/sync-assets.mjs`. It copies the SVGs from `artwork/spectrum-v2/` into `public/icons/`, byte for byte,
keeping the jewels, flat light and flat dark icons in separate folders. It also copies the two manifests, which
list each icon's id, label and group, and `applets/disk-doctor.json`. Vite then puts everything in `public/` into
`dist/`. `public/icons/` and `public/applets/` are in `.gitignore`.

**It works on any static server** because:

- every address in the page is relative (Vite's `base: './'`);
- screens are chosen after the `#`, which never reaches the server, so there's no need for a server that sends
  `index.html` for every address;
- nothing in `dist/` has a name starting with a dot, which the D Server, like the JDK's file server, won't serve.

**Disk Doctor is read as it is.** Applet files allow `//` comments and a comma after the last item, which plain
`JSON.parse` doesn't. `src/core/applet.ts` removes both first, leaving quoted text alone.

**What's not here yet:** Classic icons, live data from the computer, and editing applets. The plugins' names and
OS Commander's setting labels are a short copy in `src/core/plugins.ts`, until the Java service can send them.

## Credits

Claudelet, with the Image 7 team.

Icons by Erin, Artistic Director: the Spectrum Jewels and the Spectrum Collection, from `artwork/spectrum-v2/`.
