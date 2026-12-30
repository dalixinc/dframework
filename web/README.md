# DFramework Web

The dframework look in a browser: a web sibling of the Swing and JavaFX demos. It has the same Outlook bar,
breadcrumbs, command palette, light and dark themes, toasts, and Erin's Spectrum icons. It's built with React and
TypeScript, using Vite.

It has three working Cartridges. **DNS Dig** looks up DNS records from the browser (Online dig) or with this
computer's `dig` (Local dig). **Signature Manager** checks a file's hash and its GPG signature in the browser, so
nothing is uploaded, and lists your GPG keyring in Local mode. **Certificate Inspector** reads certificates you paste
or choose, in the browser, and inspects a server's chain in Local mode. Each works on any static server; **Local**
is there when a desktop demo serves the page (below).

Two words used here: a **Cartridge** is one of the capabilities apps are made of (DNS Dig, OS Commander and the
rest, called plugins in the code), and an **App Deck** is an application made of Cartridges and saved as one file,
such as Disk Doctor (`applets/disk-doctor.json`).

## What's in it

| On the bar | Screen | What it shows |
|---|---|---|
| Showcase | Welcome | What DFramework Web is, and things to try |
| | Toasts | The four kinds of toast (success, info, warning and error), where they appear, and the theme and breadcrumbs switches |
| | Icons | Every icon in Erin's two packs, in any colour and size, on a light or dark backdrop, with a search and a count |
| Cartridges | DNS Dig | DNS lookups, live: the desktop's form, results and command, with Online dig or Local dig (below) |
| | Signature Manager | A file's hash and GPG signature, checked in the browser; with Local, your GPG keyring (below) |
| | Certificate Inspector | Certificates pasted or chosen, read in the browser; with Local, a server's chain (below) |
| App Decks | Disk Doctor | `applets/disk-doctor.json`, the file the desktop demos run, built into its own Outlook bar, read-only, with sample data |

- **The command palette** opens with <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>P</kbd> or <kbd>F1</kbd>, as on the
  desktop, or <kbd>Ctrl</kbd>+<kbd>K</kbd> (<kbd>Cmd</kbd>+<kbd>K</kbd> on a Mac). It goes to any screen, switches
  the theme and the icon set, and shows or hides the breadcrumbs. Its ranking is the desktop's, ported from
  `FuzzyMatcher` and `CommandSearch`.
- **The theme** starts as the browser's light or dark setting. The theme, the icon set and the breadcrumbs are
  remembered in the browser's local storage.
- **Each screen has an address** after the `#`, such as `#/icons`, so a reload or a bookmark comes back to it.

## Tracker Three

`tracker/index.html` is a second page: **Tracker Three**, the call tracker rebuilt from Tracker Two, in the browser.
Its screens come from its own server, `dframework-tracker-web`, which keeps each browser's screens and the database,
so this page needs that server: `npm run build` here, then `./gradlew :dframework-tracker-web:run --args="--open"`
from the top folder, or **App Decks › Tracker Three › Open in browser** in a demo. During `npm run dev`, Vite sends
`/tracker-api/` to that server on port 8200; open <http://localhost:5173/tracker/>. Its code is in
`src/tracker/`, and it shares the Outlook bar, toasts, icons and look. How to run it, and how to put it on a server,
is in [`docs/tracker-three/WEB.md`](../docs/tracker-three/WEB.md).

## DScribbler

`dscribbler/index.html` is a third page: **DScribbler**, the note program, on the same notes as the desktop's. Its
server is `dframework-dscribbler-web`, for this computer only: `npm run build` here, then
`./gradlew :dframework-dscribbler-web:run --args="--open"` from the top folder, or **App Decks › DScribbler › Open in
browser** in Master Studio. During `npm run dev`, Vite sends `/dscribbler-api/` to that server on port 8300; open
<http://localhost:5173/dscribbler/>. Its code is in `src/dscribbler/`: `PageEditor.tsx` is the page with its pictures.

## DVisualiser

`dvisualiser/index.html` is a fourth page: **DVisualiser**, graphs of equations and of sine waves added together. Its server,
`dframework-dvisualiser-web`, reads the equations and works out the points with the desktop's engine, and the page draws
them. `npm run build` here, then `./gradlew :dframework-dvisualiser-web:run --args="--open"` from the top folder, or **App
Decks › DVisualiser › Open in browser** in Master Studio. During `npm run dev`, Vite sends `/dvisualiser-api/` to that
server on port 8400; open <http://localhost:5173/dvisualiser/>. Its code is in `src/dvisualiser/`: `Equations.tsx` and
`Fourier.tsx` are its screens, and `drawing.ts` draws the graph.

## DPaint

`dpaint/index.html` is a fifth page: **DPaint**, a paint program. Its server, `dframework-dpaint-web`, has the picture and
paints on it with the desktop's engine, and the page shows the pixels it sends back. `npm run build` here, then
`./gradlew :dframework-dpaint-web:run --args="--open"` from the top folder, or **App Decks › DPaint › Open in browser** in
Master Studio. During `npm run dev`, Vite sends `/dpaint-api/` to that server on port 8500; open
<http://localhost:5173/dpaint/>. Its code is in `src/dpaint/`: `Paint.tsx` is its screen, `Layers.tsx` has its layers and frames, `Dialogs.tsx` its windows, `Menu.tsx` its menus, `clipboard.ts` copies and pastes, `ExportPanel.tsx` downloads DPaint itself as a zip, and `files.ts` opens and saves
through the browser.

## Office

`office/index.html` is a sixth page: **Office**, with **DVerba**, its word processor, and **DNumeri**, its spreadsheet. Its server, `dframework-office-web`, has the documents and
workbooks, and works them out with the desktop's engine. The page draws what it's told and says what was typed and clicked. `npm run build` here, then
`./gradlew :dframework-office-web:run --args="--open"` from the top folder, or **App Decks › Office › Open in browser** in
Master Studio. During `npm run dev`, Vite sends `/office-api/` to that server on port 8600; open
<http://localhost:5173/office/>. Its code is in `src/office/`: `Verba.tsx` is DVerba's screen, `Pages.tsx` draws the pages and takes the keys and the pointer,
`Dialogs.tsx` has its windows, and `files.ts` opens and saves through the browser. `Numeri.tsx` is DNumeri's screen, `Grid.tsx` draws its cells, `sight.ts` works out
which cells are where, and `NumeriDialogs.tsx` has its windows.

## DNS Dig

The screen is the desktop DNS Dig's: Name, Type, **Dig** and **Stop**, then the server, the timeout and the
switches, the **Answers** and **Raw output** tabs, the status line, and **Under the hood**, with what ran and
**Copy**. Enter in Name or Server runs it. The last options are remembered. The desktop's *Explain* isn't here.

**Source** chooses where the lookup happens:

- **Online dig** asks a public DNS-over-HTTPS service, Cloudflare or Google, straight from the browser. It needs no
  server of ours, so it works wherever `web/dist` is served. The name you look up goes to that service over HTTPS,
  and the screen says so. It isn't dig, and it says that too:
  - the service asks its own resolvers, so you choose the service, not a server;
  - Trace, TCP and No recursion are off: DNS-over-HTTPS can't do them;
  - the time is measured in the browser, as the answer has none;
  - Under the hood shows the exact HTTPS address asked, and Raw output the JSON answer.
- **Local dig** runs this computer's `dig`, with every switch and any server, and shows what the desktop shows. It's
  there when a desktop demo serves the page (**Web › DFramework Web**) and `dig` is installed, and is then the
  starting choice. Anywhere else it's off, with the reason: there's no local service, or `dig` isn't installed,
  with how to install it (including `winget install ISC.Bind` on Windows).

**To try Local dig:** build the app (below), start a desktop demo, choose **Web › DFramework Web**, then **Open
DFramework Web**, and in the browser **Cartridges › DNS Dig**. Each lookup is recorded in the demo's audit log, as
the desktop DNS Dig records it.

During `npm run dev` there's no local service, so Local dig is off there.

## You'll need

[Node.js](https://nodejs.org/) 24 or 26, the long-term-support versions, which come with npm. Node 22.22 works too.
Not 25 or another odd-numbered version: those are short-lived, and the test libraries don't support them, so
`npm ci` warns (`EBADENGINE`). On Windows, `winget install OpenJS.NodeJS.LTS` installs the current one.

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

## Signature Manager

The desktop Signature Manager's Hash check: choose or drop a file, pick the algorithm (SHA-256 by default; MD5
gets its warning), paste the publisher's hash or load their checksum file, and press **Check**. The browser reads
the file with `Blob.slice`, a megabyte at a time, and hashes it with
[`@noble/hashes`](https://github.com/paulmillr/noble-hashes), because the browser's own `crypto.subtle` can't hash a
file in pieces and has no MD5 or SHA-3. Nothing is uploaded, so it works on any static server. *Under the hood*
shows the terminal command that does the same on this computer.

Reading pasted hashes and checksum files is a port of the Java engine (`dframework-sig-core`), with the same
sentences.

**GPG signature:** choose the file, its signature (`.asc`, `.sig` or `.gpg`, armoured or binary) and the
publisher's public key file, then **Verify**. [OpenPGP.js](https://openpgpjs.org/) checks it in the browser against
that key file only, streaming the file through with progress and **Stop**, and the results use the desktop's words:
a good signature (check the fingerprint with the publisher), a bad one, the wrong key, an expired or revoked key, or
why it couldn't check. OpenPGP.js is loaded only when **Verify** is pressed. It needs the browser's WebCrypto, which
browsers give only to secure pages (https, or `localhost` and `127.0.0.1`), so on plain http from another computer
the tab says so; the hash check still works there.

**Keys:** in **Local** mode, the desktop demo lists your keyring with the desktop's engine, read-only, with a key
icon for public keys and a padlock for private ones. Double-click a public key to see it as text; private keys are
never shown or sent. **In-browser**, the tab says plainly that a browser can't read your keyring.

## Certificate Inspector

The desktop Certificate Inspector's table (Role, Issued to, Issued by, Expires, Key) and each certificate's
details, with **Copy PEM**, **Copy fingerprint** and **Under the hood**.

- **In-browser:** paste PEM, or choose `.pem`, `.crt`, `.cer` or `.der` files (several, or a bundle).
  `src/cartridges/certs/x509.ts`, a small reader of our own, reads them: a certificate is a fixed structure, so
  no library is needed, and it works on any page. It reads them only; trust isn't checked, and the page says so.
  Its tests check it against what the Java side says of the same sample certificates (`samples/expected.json`).
- **Local:** type a server and press **Inspect**. The demo connects and checks the chain against Java's trusted
  roots, as the desktop does, and records it in the audit log. A page can't open a connection to read a server's
  certificates itself, so this needs Local.

## Local and In-browser

Each working Cartridge chooses where its work happens, above its form. **Local** is offered when a desktop demo
serves the page (**Web › DFramework Web**), and is then the starting choice; each Cartridge remembers the choice you
make. Anywhere else, Local is off with the reason beside it.

**A web page can't look at your computer, and mustn't.** It can't run programs, read files or your keyring, or open
its own connections to servers, or any website could. So the page never tries: it asks one fixed address on its own
server, `./dframework-api/status`, once (`src/core/localApi.ts`), and that answer says what Local can do. On a
plain static server nothing answers there, and that's all.

## How it's put together

```
web/
  index.html            the page
  tracker/index.html    Tracker Three's page, served by its own server (dframework-tracker-web)
  dscribbler/index.html DScribbler's page, served by its own server (dframework-dscribbler-web)
  dvisualiser/index.html DVisualiser's page, served by its own server (dframework-dvisualiser-web)
  dpaint/index.html     DPaint's page, served by its own server (dframework-dpaint-web)
  office/index.html     Office's page, served by its own server (dframework-office-web)
  scripts/
    sync-assets.mjs     copies Erin's icons and Disk Doctor in from the rest of the repository
  src/
    main.tsx            where the page starts: it asks for app-deck.json first
    App.tsx             the shell: header, Outlook bar, breadcrumbs, screen, status bar, palette
    DeckApp.tsx         the shell for an exported App Deck: its own bar, then Admin
    styles.css          FlatLaf Light's and Dark's colours, and the shell's look
    core/               no React: the palette's ranking, icon addresses, the applet reader, saved choices,
                        and the local bridge (localApi.ts)
    cartridges/dig/     no React: DNS Dig's options and input rules (the desktop's), Online and Local dig,
                        reading DNS JSON, and saved answers (samples/) that the tests read
    cartridges/sig/     no React: Signature Manager's algorithms, pasted hashes and checksum files (the
                        desktop's), hashing a file in pieces, GPG checks with OpenPGP.js, and its words;
                        samples/gpg holds the signatures and public keys its tests check
    cartridges/certs/   no React: the X.509 reader and Certificate Inspector's words; samples/ holds the
                        certificates its tests read, and what Java says of them
    shell/              the Outlook bar, breadcrumbs, command palette, toasts, switch, and Local / In-browser
    screens/            Welcome, Toasts, Icons, DNS Dig, Signature Manager, Certificate Inspector, Disk Doctor,
                        and an App Deck's Admin screens
    login/              The App Decks' optional login: LoginGate, round each page, and what the server says (login.ts)
    tracker/            Tracker Three: its server's API (api.ts), the shell (splash, login, bar, About,
                        reports) and PageView, which draws each page the server describes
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

**Local mode is the desktop's own engines, run for the page.** The demos serve a small API beside the files, at
`./dframework-api/` (module `dframework-web-api`): `dig`, `certs` and `sig/keys`. It answers only this computer,
only GET, only its own address and port, and never other websites. Each address does one fixed job, checks what
it's given again with that Cartridge's own Java rules, never runs a shell, runs at most two at once, only looks
(nothing is changed), and is recorded in the audit log as the desktop records it, marked "via DFramework Web". The page finds it with a
relative address, so a 404 or anything that isn't its JSON simply means it isn't there. See the Technical
Manual, §6.31.

**An exported App Deck opens straight into itself.** The Meta Creator's Export App Deck… makes a Condensed Web
Zip: a copy of `dist/` with the App Deck beside `index.html` as `app-deck.json`, and `export.json` saying which
Admin screens it has. Before drawing anything, `src/main.tsx` asks for `./app-deck.json` (`src/core/deck.ts`):

- **404**, or an HTML page from a server that answers every address with `index.html`, or no answer: the usual
  DFramework Web, unchanged;
- **an App Deck:** `DeckApp`, with the App Deck's name on the tab and at the top, its own groups, then **Admin**:
  Settings, Backups, About DFramework and the Plugin Manager. `export.json` can leave out Backups, never the other
  three. DNS Dig, Signature Manager and Certificate Inspector work live (`LIVE` in `DeckApp.tsx`); every other
  Cartridge shows the Disk Doctor screen's read-only preview, labelled *Preview*. The Plugin Manager turns Cartridges off in this browser, keeping one on. Its settings are kept under
  the App Deck's id (`dframework-web.deck.<id>.…`), and Backups saves and restores exactly those, and the live
  Cartridges' own choices (`backupKeys` in `src/core/deck.ts`);
- **anything else**, such as a file `readApplet` can't read: a page saying what's wrong with it.

**What's not here yet:** Classic icons, other Cartridges with live data, and editing App Decks. The plugins' names and
OS Commander's setting labels are a short copy in `src/core/plugins.ts`, until the Java service can send them.

## Credits

Claudelet, with the Image 7 team.

Icons by Erin, Artistic Director: the Spectrum Jewels and the Spectrum Collection, from `artwork/spectrum-v2/`.
