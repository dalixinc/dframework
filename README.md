# DFramework

[![build](https://github.com/dalixinc/dframework/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/dalixinc/dframework/actions/workflows/build.yml?query=branch%3Amain)

A Swing metaframework that extends the standard Swing components to give a
better experience out of the box. First written in 2001, revived in 2026 for
Java 21.

## Documentation

- **[User Guide](docs/USER_GUIDE.md)**: what DFramework does and how to use
  every component, with examples.
- **[Technical Manual](docs/TECHNICAL_MANUAL.md)**: architecture, design
  decisions, the traps we hit, and conventions for contributors.
- **[Training deck](docs/training/)**: 23 slides with speaker notes, to
  introduce DFramework to a group, as PowerPoint (opens in LibreOffice
  Impress too) and PDF.

Both are also published together as the *DFramework Handbook*, a pair of
web pages generated from these files. To regenerate them after editing the
docs:

```sh
python3 docs/site/build_handbook.py   # writes build/handbook/index.html and technical-manual.html
```

The script needs the Python Markdown package. If it isn't installed, the
script downloads the pinned release itself and verifies its checksum, so
`pip` isn't required. The guide's Java examples are compiled by the
build (`UserGuideExamplesTest`), so they can't drift from the API.

## Modules

| Module | Contents |
|---|---|
| `dframework-core` | The toolkit-neutral logic both libraries share (`com.dframework.core`): validators, input filters, the audit log, command running, the AI assistant API, Export App Deck, and Erin's icon packs |
| `dframework-swing` | The Swing library (`com.dframework.swing`), built on core |
| `dframework-demo` | **Master Studio**, the workshop where DFramework is shown, tried and built on: Outlook-bar navigation, live theme switcher, validated fields |
| `dframework-dig-core` | DNS Dig's engine, with no user interface: the command line, input rules, the output parser and what it reports |
| `dframework-dig` | **DNS Dig**, a plugin for Swing: run `dig` lookups and see exactly what runs |
| `dframework-dig-fx` | **DNS Dig** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-git-core` | The Git Browser's engine, with no user interface: its read-only commands, input rules, parsers and what it reports |
| `dframework-git` | **Git Browser**, a plugin for Swing: explore a repository read-only, with a drawn commit graph and git's raw objects, and see exactly what runs |
| `dframework-git-fx` | **Git Browser** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-fx` | **DFramework for JavaFX** (early): `DStage`, live AtlantaFX themes, a `DTextField` sharing core's `Validator` and `InputFilter` with Swing, `DToast`, `DToggleSwitch`, `DCollapsiblePane`, a `DBusyPane` overlay for background work, a searchable `DTableView`/`DTablePane`, the `DCommandPalette`, the `DOutlookBar` and `DBreadcrumbBar`, a `DCommitGraph`, plugin hosting and the tool panes (`FxCommandPane`, `FxExplainPane`) |
| `dframework-fx-demo` | **Master Studio for JavaFX**, a modular app (`./gradlew :dframework-fx-demo:run`): an Outlook bar with validated fields, a searchable call log, a gallery of every icon, and every JavaFX plugin it finds |
| `dframework-apps-core` | App Manager's engine (Linux and Windows), with no user interface: which apps and services you're running, and the commands that quit, restart, reset or restore them |
| `dframework-apps` | **App Manager**, a plugin for Swing, like Windows 11's *Settings › Apps*: quit, force quit, restart or reset a misbehaving app, and restart the services behind sound and the clipboard |
| `dframework-apps-fx` | **App Manager** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-web-api` | DFramework Web's local API, with no user interface, for the Master Studios to serve on this computer only: Local dig, a server's certificate chain and the GPG keyring's list, each run with its Cartridge's own engine |
| `dframework-serve-core` | The D Server's engine, with no user interface: serves a folder with the JDK's own file server and reports each request |
| `dframework-serve` | **The D Server**, a plugin for Swing: serve a folder over HTTP, watch the requests arrive, and see the `jwebserver` command that does the same |
| `dframework-serve-fx` | **The D Server** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-ports-core` | Port Watch's engine (Linux and Windows), with no user interface: every TCP and UDP socket and the program that owns it, from `ss` or PowerShell |
| `dframework-ports` | **Port Watch**, a plugin for Swing: who is listening on which port and who they're talking to, one click from the owning app in App Manager |
| `dframework-ports-fx` | **Port Watch** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-certs-core` | The Certificate Inspector's engine, with no user interface: a server's TLS chain fetched with Java's own TLS, and Java's verdict on it in words |
| `dframework-certs` | **The Certificate Inspector**, a plugin for Swing: a server's whole certificate chain, who signed what, and when each certificate expires |
| `dframework-certs-fx` | **The Certificate Inspector** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-os-core` | OS Commander's engine (Linux, Windows and, less tested, macOS), with no user interface: what's in the computer, and 89 read-only operations kept in data files |
| `dframework-os` | **OS Commander**, a plugin for Swing: what's in this computer, what it's doing and what's gone wrong, in plain words, with the command behind every answer |
| `dframework-os-fx` | **OS Commander** for JavaFX: the same tool, settings, run history and audit history as the Swing plugin |
| `dframework-sig-core` | Signature Manager's engine, with no user interface: a download's hash worked out in pieces and compared, checksum files read, and its GPG signature checked with the gpg on this computer, without changing the keyring |
| `dframework-sig` | **Signature Manager**, a plugin for Swing: check a download's hash or GPG signature, and see the keys on your GPG keyring |
| `dframework-sig-fx` | **Signature Manager** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-connectors-core` | Connectors Demo's engine, with no user interface: SQL through JDBC (SQLite, PostgreSQL and MySQL drivers), read-only unless asked, a sample bookshop database, a sample REST API on 127.0.0.1 and a REST client |
| `dframework-connectors` | **Connectors Demo**, a plugin for Swing: query a sample database (or a MySQL or PostgreSQL server) and call a sample REST API, with the password never kept |
| `dframework-connectors-fx` | **Connectors Demo** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-substack-core` | Substack RSS reader's engine, with no user interface: a publication's address to its public feed, RSS read with no DTDs or external entities, post HTML to plain text, and the list, hidden publications and subject filter |
| `dframework-substack` | **Substack RSS reader**, a plugin for Swing: the public feeds of the Substack publications you add, with no sign-in, filtered by publication and subject |
| `dframework-substack-fx` | **Substack RSS reader** for JavaFX: the same tool, settings and audit history as the Swing plugin |
| `dframework-kb-core` | Knowledge Base's engine, with no user interface: the articles copied from the Image 7 knowledge base, and a reader for the Markdown they're written in |
| `dframework-kb` | **Knowledge Base** for Swing: *Control-M Knowledge*, *Java Knowledge* and *Security Knowledge*, in their own group on the Outlook bar, each opening its article |
| `dframework-kb-fx` | **Knowledge Base** for JavaFX: the same entries and articles |
| `dframework-relativity-core` | Special Relativity's engine, with no user interface: the Lorentz factor, length and time at a speed, the speed read from what's typed, and the pictures and graphs, drawn once for both toolkits |
| `dframework-relativity` | **Special Relativity** for Swing, in its own group, *Tutorials*: a visual tutorial of length contraction and time dilation at a speed you choose |
| `dframework-relativity-fx` | **Special Relativity** for JavaFX: the same screen |
| `dframework-escape-core` | Escape Velocity's engine, with no user interface: the planets, escape velocity, the rocket's path after its engines stop, the speed read from what's typed, and the picture and graph, drawn once for both toolkits with Special Relativity's pen |
| `dframework-escape` | **Escape Velocity** for Swing, under *Tutorials* after Special Relativity: choose a planet and the speed a rocket has when its engines stop, and see whether it falls back or keeps going away |
| `dframework-escape-fx` | **Escape Velocity** for JavaFX: the same screen |
| `dframework-spring-core` | Spring and Spring Boot's engine, with no user interface: the tour of four parts read from one text file, the place in each part, the background, and the picture, drawn once for both toolkits with Special Relativity's pen |
| `dframework-spring` | **Spring and Spring Boot** for Swing, under *Tutorials* after Escape Velocity: step through pictures of Spring, Spring Boot, and Spring Cloud Data Flow's streams and tasks |
| `dframework-spring-fx` | **Spring and Spring Boot** for JavaFX: the same screen |
| `dframework-orbits-core` | Orbits' engine, with no user interface: the rocket's path after its engines stop sideways above a planet (a fall back, a circle, an ellipse, a parabola or a hyperbola), circular orbital speed and escape velocity at that height, the height read from what's typed, and the pictures, drawn once for both toolkits with Special Relativity's pen; its planets and speed come from Escape Velocity's engine |
| `dframework-orbits` | **Orbits** for Swing, under *Tutorials* after Spring and Spring Boot: choose a planet, a height and a sideways speed, and see whether the rocket falls back, goes round or leaves |
| `dframework-orbits-fx` | **Orbits** for JavaFX: the same screen |
| `dframework-gravity-core` | General Relativity's engine, with no user interface: the four parts and the place in each, the lift, spacetime dipped by a mass, starlight bent past the Sun, and how fast clocks run at different heights, the words and background, and the pictures, drawn once for both toolkits with Special Relativity's pen; Earth, the Moon and the height read from what's typed come from Orbits' and Escape Velocity's engines |
| `dframework-gravity` | **General Relativity** for Swing, under *Tutorials* after Orbits: the equivalence principle, curved spacetime, light bending and gravitational time dilation, in four parts that each keep their place |
| `dframework-gravity-fx` | **General Relativity** for JavaFX: the same screen |
| `dframework-processor-core` | How a Processor Works' engine, with no user interface: a small processor (memory, the program counter, the instruction register, the control unit, two registers and the arithmetic unit) carrying out a short program one stage at a time, the place in each choice, the words and background, and the picture, drawn once for both toolkits with Special Relativity's pen |
| `dframework-processor` | **How a Processor Works** for Swing, under *Tutorials* after General Relativity: step through fetch, decode and execute for the whole program or one instruction, and watch memory, the registers and the program counter change |
| `dframework-processor-fx` | **How a Processor Works** for JavaFX: the same screen |
| `dframework-learning-core` | What the Image 7 Learning System's lessons share, with no user interface: each lesson's subject and place in the series, the file that its words and exercises are in, the parts a lesson is made of and the shapes they draw, exact fractions, the number line, rings that cross, practising with a hint first and then the reason, and the list of ideas that lessons share |
| `dframework-learning` | The one screen that every lesson uses in Swing, and the Cartridge that each lesson extends |
| `dframework-learning-fx` | The same for JavaFX |
| `dframework-sets-core` | Sets and Numbers' engine, with no user interface: sets of things, Venn diagrams with a name for every way to colour them, walks on a number line, fractions and their decimals, equations and their exact solutions, complex numbers, lists that never end, the map of the number sets, the exercises, the pictures, and every word its screens show |
| `dframework-sets` | **Sets and Numbers** for Swing, the first mathematics lesson, in its own group, *Learning System*: what a set is, Venn diagrams, the numbers from counting to complex, and how big infinity is, with things to drag, pictures to colour, and exercises |
| `dframework-sets-fx` | **Sets and Numbers** for JavaFX: the same screen |
| `dframework-towers-core` | Adding to Towers' engine, with no user interface: adding as sets, steps and groups, multiplying as rows of dots, fractions as part of a part, negatives as turning round, powers as dots copied again and again, towers with every digit worked out, the ladder in Knuth's arrows, the exercises, the pictures, and every word its screens show |
| `dframework-towers` | **Adding to Towers** for Swing, the second mathematics lesson: adding, multiplying, fractions and negative numbers, powers, towers of powers, and the ladder they all make |
| `dframework-towers-fx` | **Adding to Towers** for JavaFX: the same screen |
| `dframework-dscribbler-core` | DScribbler's engine, with no user interface: notebooks, sections and pages kept as plain text files, search, and the desk that Swing and JavaFX both draw |
| `dframework-dscribbler` | **DScribbler** for Swing, a note program as a standalone App Deck (`./gradlew :dframework-dscribbler:run`) |
| `dframework-dscribbler-fx` | **DScribbler** for JavaFX: the same App Deck, on the same notes (`DScribblerFx`) |
| `dframework-host` | What every App Deck's web version goes through on a cloud host, with no user interface: its web addresses, HTTPS, health check and limits |
| `dframework-dscribbler-web` | **DScribbler** for the web: a server for this computer only, on the JDK's own HTTP server, that opens the same notes and serves the browser version built from `web/dscribbler/index.html`. Both Master Studios start it with **Open in browser** |
| `dframework-dvisualiser-core` | DVisualiser's engine, with no user interface: reads equations, works out their values and the points to plot, chooses the ranges, and draws the graph with a pen each toolkit provides. Every version uses it |
| `dframework-dvisualiser` | **DVisualiser** for Swing, graphs of equations as a standalone App Deck (`./gradlew :dframework-dvisualiser:run`) |
| `dframework-dvisualiser-fx` | **DVisualiser** for JavaFX: the same App Deck, with the same graphs (`DVisualiserFx`) |
| `dframework-dvisualiser-web` | **DVisualiser** for the web: a server for this computer only, on the JDK's own HTTP server, that works the graphs out with the same engine and serves the browser version built from `web/dvisualiser/index.html`. Both Master Studios start it with **Open in browser** |
| `dframework-dpaint-core` | DPaint's engine, with no user interface: opens and saves pictures, layers and animations, draws, writes, fills, recolours, filters, crops, scales, and undoes it all. Every version uses it |
| `dframework-dpaint` | **DPaint** for Swing, a paint program as a standalone App Deck (`./gradlew :dframework-dpaint:run`) |
| `dframework-dpaint-fx` | **DPaint** for JavaFX: the same App Deck, painting with the same engine (`DPaintFx`) |
| `dframework-dpaint-web` | **DPaint** for the web: a server for this computer only, on the JDK's own HTTP server, that paints with the same engine and serves the browser version built from `web/dpaint/index.html`. Both Master Studios start it with **Open in browser** |
| `dframework-office-core` | The engine of Office, a small office suite that's being built, with no user interface. DVerba's part, the word processor's, is one model of a document, its pages, undo, find and replace, plain text and rich text files, and saving as PDF. DNumeri's, the spreadsheet's, is sheets, formulas, undo, and OpenDocument and CSV files |
| `dframework-office` | **Office** for Swing, a small office suite as a standalone App Deck: DVerba, the word processor, and DNumeri, the spreadsheet (`./gradlew :dframework-office:run`) |
| `dframework-office-fx` | **Office** for JavaFX: the same App Deck, with the same engine (`./gradlew :dframework-office-fx:run`) |
| `dframework-office-web` | **Office** for the web: a server for this computer only, on the JDK's own HTTP server, that keeps DVerba's documents and DNumeri's workbooks, works them out with the same engine, and serves the browser version built from `web/office/index.html`. Both Master Studios start it with **Open in browser** |
| `dframework-tracker-core` | Tracker Three's engine, with no user interface: Tracker Two's call tracker rebuilt from its Visual Basic 6 source. The 19 screens as pages either toolkit draws, the access levels, the SQLite database behind one connector, the sample data, password hashes, Java Preferences for settings, and seven JasperReports reports |
| `dframework-tracker` | **Tracker Three** for Swing, a standalone App Deck: the splash, the login, then the Logging, Reports and Admin groups, each item a Cartridge, showing only what the user's access level allows (`TrackerThreeApp`) |
| `dframework-tracker-fx` | **Tracker Three** for JavaFX: the same App Deck (`TrackerThreeFx`) |
| `dframework-tracker-web` | **Tracker Three** for the web: a server on the JDK's own HTTP server that keeps each browser's screens (the same pages, bar, database and hashed passwords) and serves the browser version built from `web/tracker/index.html`. It runs on its own, to deploy to a server (`tracker-three-web-VERSION.zip`), and both Master Studios start it with **Open in browser** |
| `dframework-builder-core` | Cartridge Builder's engine, with no user interface: a built Cartridge's design, its JSON file, the checks on it, and running its SQL and REST connectors through Connectors Demo's engine |
| `dframework-builder` | **Cartridge Builder** for Swing: drag DFramework's widgets onto a page, wire them to a SQL query or a REST request, try it, and save it as a file, in its own group, *Build*, on the Outlook bar; each Cartridge saved is on the bar too |
| `dframework-builder-fx` | **Cartridge Builder** for JavaFX: the same builder, files and checks, and each Cartridge saved is on the JavaFX bar too |
| `dframework-time-core` | Time in Java's engine, with no user interface: the lessons, the snippet runner (`javax.tools`, in memory), Java syntax colouring and what it reports |
| `dframework-time` | **Time in Java**, a plugin for talks: Java's date and time APIs from 1996 to today, then GPS and Einstein, every example compiled and run live |
| `dframework-time-fx` | **Time in Java** for JavaFX: the same lessons, settings and audit history as the Swing plugin |
| `web/` | **DFramework Web**, not a Gradle module: the dframework look in a browser, with React and TypeScript. The Outlook bar, palette, themes, toasts, Erin's icons, DNS Dig, Signature Manager and Certificate Inspector (all live) and Disk Doctor, built with npm. See [below](#dframework-web) |
| `dframework-ai` | The `AiAssistant` behind **Explain with AI** in the plugins, found at runtime in Swing and JavaFX apps alike: Claude (Anthropic Java SDK), or any model through OpenRouter when `OPENROUTER_API_KEY` is set, each with a Model dropdown |

JavaFX has begun: a spike (`dframework-fx`) proved the build, themes, shared
validation and packaging on JavaFX 21 LTS, and the shared logic now lives in
`dframework-core`, which uses neither toolkit. All three plugins have been
ported: DNS Dig, the Git Browser and Time in Java run in the JavaFX Master Studio,
each sharing its engine, settings and audit history with its Swing version.
App Manager, the D Server, Port Watch, the Certificate Inspector, OS Commander, Signature Manager, Connectors Demo and Substack RSS reader, the fourth to eleventh, were built for both toolkits from the start, and so were the Knowledge Base and the six Tutorials. JavaFX also has its own searchable
table, `DTableView`, filtering with the same syntax as `DTable`. The plan and
findings are in the Technical Manual's roadmap.

## Quick start

```java
ThemeManager.apply(DTheme.FLAT_LIGHT);

SwingUtilities.invokeLater(() -> DFrame.builder()
        .title("My App")
        .closeAction(CloseAction.CONFIRM_EXIT)   // asks "Are you sure?" first
        .content(new MyPanel())
        .size(800, 600)                          // omit to pack; centred either way
        .show());
```

### What's in the box

- **`DFrame`**: a `JFrame` with a fluent builder, centring, simple
  window-state control (`maximize()`, `minimize()`, `restore()`) and a
  configurable `CloseAction`: `EXIT`, `CONFIRM_EXIT`, `DISPOSE`,
  `CONFIRM_DISPOSE`, `HIDE` or `NOTHING`.
  - **Window icons:** an application-wide default
    (`DFrame.setDefaultIcon("com/myapp/logo.png")`), per-frame
    `setIcon(...)` from a classpath resource, file path, `Image` or `Icon`,
    and `useDefaultIcon()` to go back.
  - **Remembers where you left it:** `.rememberBounds("myapp.main")` saves
    position, size and maximised state between runs. If the saved spot is no
    longer on a connected monitor, the window opens in its default position
    instead. `WindowMemory` does the same for any window or dialog.
  - **Themed title bars:** `lafDecorated(true)` lets FlatLaf, Metal or
    Kunststoff draw the title bar (which shows the icon, unlike GNOME's). It
    falls back to the OS title bar if you switch to a theme that can't.
- **`MessageIcons`**: one call, `MessageIcons.use(MessageIcons.Style.ANIMATED)`,
  puts DFramework's classic spinning road-sign icons on *every*
  `JOptionPane` in the app, including plain `JOptionPane.showMessageDialog`
  calls. They survive theme switches. `Style.SPECTRUM` uses Erin's flat
  icons instead, light or dark to suit the theme, and `Style.LOOK_AND_FEEL`
  goes back to the theme's own.
- **`DTextField`** (rebuilt from 2007): a text field with input filtering,
  live validation and a focus highlight.
  - **Input filtering:** `field.setInputFilter(InputFilter.digits().and(InputFilter.maxLength(3)))`
    blocks keystrokes and pastes that would break the filter, with a beep.
    Filters: `digits`, `integer`, `maxLength`, `chars`, `regex`. Use a filter
    to keep bad input out, and a validator to judge the finished value.
  - **Paste tidying:** a paste copied from a terminal or a table is reduced
    to its first line, or first cell, and trimmed before the filter sees it,
    so a trailing newline doesn't get the whole paste rejected. Change it
    with `setPasteCleaner(...)`.
  - **Validation:** `field.setValidator(Validator.required().and(Validator.email()))`.
    Errors show as a red outline with the message in a tooltip, but only once
    the user has visited the field. Listen for `INPUT_VALID_PROPERTY` to
    enable an OK button. Built-in validators: `required`, `email`, `integer`,
    `integer(min, max)`, `maxLength`, `matches(regex, message)`, or your own
    lambda.
  - **Focus highlight:** the background turns pale yellow while focused.
    Change it with `setFocusBackground(color)`, or pass `null` to turn it off.
    If the colour would make the text unreadable (on a dark theme, say), the
    text switches to black or white.
  - **`FocusHighlighter`** brings the same highlight to any component, or to
    every text field in the app with `FocusHighlighter.enableGlobally(color)`.
- **`DOutlookBar`** (rebuilt from 2007, after the VB6 Tracker 2 design): an
  Outlook-style navigation bar. Groups stack as headers, and the open
  group's items show as large icons with captions. `applyClassicStyle()`
  recreates the original Windows XP khaki look.
  ```java
  DOutlookBar bar = new DOutlookBar();
  bar.addGroup("Logging").addItem("Log Call", icon, e -> cards.show(main, "log"));
  bar.addGroup("Reports").addItem("Customer\nGroups", icon, e -> ...);
  ```
  JavaFX has its twin, the same bar with `Image` icons and `Runnable` actions.
- **`DToggleSwitch`**: an animated on/off switch with an optional label, for Swing and JavaFX.
  It's a `JToggleButton`, so `isSelected()`, listeners, `Action`s and
  keyboard all work as usual. Uses the theme's accent colour unless you call
  `setOnColor(...)`.
- **`DToast`**: non-blocking notifications that slide into a corner of the
  window and fade away. They stack, pause on hover and close on click.
  ```java
  DToast.success(frame, "Saved");
  DToast.builder(frame).type(DToast.Type.WARNING).title("Deleted 3 calls")
          .message("They are in the bin for 30 days.").action("Undo", this::undo).show();
  ```
- **`DTable`** / **`DTablePanel`**: a `JTable` that's ready to use, with
  sorting, striped rows, an "empty" message and `packColumns()`. It also
  filters live as you type, highlighting matches in the cells. The filter
  syntax:
  - words: `acme printer` (all must match)
  - phrases: `"printer fault"`
  - exclusions: `-closed`
  - single columns: `status:open` or `pri:high`

  `DTablePanel` adds a search box (Ctrl+F) and a "12 of 300 rows" count:
  ```java
  DTablePanel calls = new DTablePanel(new DTable(callModel));
  ```
  In JavaFX, `DTableView` and `DTablePane` do the same, with the same
  syntax.
- **`DCommitGraph`**: a commit history drawn as a graph, like
  `git log --graph` but painted, with coloured lanes, curves at branches and
  merges, and badges for HEAD, branches, remote branches and tags. It isn't
  tied to git: give it `GraphCommit`s (id, parents, refs, subject, author,
  time). Double-click or Enter opens a commit; Ctrl+C copies its id.
  JavaFX has the same graph, laid out by the same code.
  ```java
  DCommitGraph graph = new DCommitGraph();
  graph.setCommits(commits);                          // children first
  graph.addOpenListener(commit -> show(commit.id()));
  ```
- **`DSearchField`**: a search box with a magnifier, a clear button, Esc to
  clear, and debounced `onSearch(...)` callbacks.
- **`DBusyPanel`**: wraps any component in a busy overlay. While it's up,
  the panel is dimmed and shows a spinner (or a progress ring when the work
  reports a percentage) and a message. Mouse and keyboard input to that
  panel is blocked; the rest of the window stays usable.
  ```java
  DBusyPanel busy = new DBusyPanel(callsScreen);
  busy.run("Loading calls…", progress -> repository.load(progress::setProgress), table::setModel);
  ```
  The work runs on a background thread, and the result is passed back on the
  Swing event thread. Esc can cancel it. The overlay waits briefly before
  appearing, so quick jobs don't flicker. JavaFX has the same overlay as
  `DBusyPane`, with the same `run`, `start` and `stop`.
- **`DBreadcrumbBar`**: a breadcrumb trail such as
  `Home › Reports › Customers`. Each earlier crumb is a link back to its
  level. When the bar is too narrow, middle crumbs fold into a "…" menu.
  `push`, `pop` and `setPath` build the trail; `addCrumbListener` reports
  clicks. JavaFX has the same bar, folding by the same rule.
- **`DCommandPalette`**: <kbd>Ctrl+Shift+P</kbd> or <kbd>F1</kbd> opens a searchable list
  of everything the app can do, as in modern editors. Fuzzy matching means
  `fdark` finds *Theme › FlatLaf Dark*. Recently used commands come first.
  It picks up every menu bar item, with its shortcut, so one line gives an
  existing app a palette:
  ```java
  DCommandPalette.install(frame)
          .addOutlookBar(nav)                                  // "Go to" every screen
          .addCommand(Command.of("Data", "Refresh", this::refresh));
  ```
  JavaFX has the same palette, ranked by the same core code, with every
  plugin's commands and a "Go to" for each tab.
- **`DContextMenu`**: right-click anywhere for Copy, Cut and Paste on the
  place under the pointer, then Command palette and About. It moves the
  focus there first. In Swing, JavaFX and DFramework Web, and built so a
  Cartridge can add items for the place under the pointer:
  ```java
  DContextMenu.install(frame, () -> showAbout(frame));
  ```
- **Plugins** (`DPlugin`, `DPluginHost`): self-contained apps that a host
  finds on the classpath and displays, in the spirit of ActiveX controls.
  Each starts only when first opened, a plugin that fails is contained in
  its own pane, and each gets its own saved settings and audit records.
  **DNS Dig** and the **Git Browser** are the first two. Both show the exact
  command behind every result ("Under the hood") and audit it. The Git
  Browser is strictly read-only. It offers common commands from a dropdown,
  a commit graph, and an object inspector (commits, trees, blobs) whose
  Object box lists recent objects, branches, tags and the graph's commits.
  **Time in Java** is a talk in a plugin. It covers 17 lessons, from
  `new Date(2026, 10, 10)` being November 3926 to the relativistic
  correction for GPS clocks. Each sets the pitfall beside its fix, and both
  are compiled and run live, so the presenter can edit them in front of an
  audience.
  **App Manager** is for apps that misbehave, on Linux and Windows. It
  lists what you're running and offers the usual fixes: quit, force quit,
  restart and reset (on Linux into a backup you can restore). It also
  restarts the background services behind sound, the clipboard and
  screenshots, and it won't touch the desktop itself.
  **The D Server** serves a folder over HTTP and lists each request as it
  arrives. It uses the JDK's own file server, so *Under the hood* shows the
  `jwebserver` command that does exactly the same. It keeps hidden files
  private, serves only this computer unless you choose to share on your
  network, and asks first.
  **Port Watch** lists the ports programs are listening on, who can reach
  each one, and the connections they have, from `ss` on Linux or
  PowerShell on Windows. *Keep watching* points out ports as they open, and
  **Show in App Manager** brings App Manager forward with the owning app
  selected. Plugins can open one another like this with `open` and
  `onRequest`, without depending on each other's code.
  **The Certificate Inspector** shows a server's whole TLS chain: who each
  certificate is for, who signed it, when it expires, and the trusted root
  it leads to. It checks the chain as an HTTPS client would but still shows
  one that fails, saying why in words (expired, wrong name, self-signed, a
  missing intermediate). *Under the hood* shows the `openssl s_client`
  command that shows the same chain.
  **OS Commander** shows what's in the computer, and runs 89 operations
  (48 for Linux, 31 for Windows, 10 for macOS) that say what
  it's doing and what's gone wrong. Each is explained in plain words, with
  the exact command, and can be run again from a history. It only looks
  unless you allow more, asks before every change, and never asks for
  administrator rights. The operations are data files, and you can add your
  own, which are checked and confirmed before they first run.
  **Signature Manager** checks a download against what its publisher gives:
  a hash (SHA-256 and ten others, with MD5 marked weak and deprecated),
  pasted or from a checksum file such as `SHA256SUMS`, or a GPG signature,
  checked with the gpg on the computer against your keyring or against the
  publisher's key file in a temporary keyring that's deleted afterwards. It
  never changes your keyring. Its *Keys* tab lists the keyring's keys, a key
  for a public key and a padlock for a private one.
  **Connectors Demo** tries two connectors: SQL, on a sample bookshop
  database in SQLite (or a MySQL or PostgreSQL server), read-only unless
  you allow changes, and REST, on a sample API that runs on this computer
  only. The password is never saved, shown or recorded.
  **Substack RSS reader** reads the public RSS feeds of the Substack
  publications you add by address, with no sign-in: hide and show
  publications, filter the posts by a word or part of one, and read a post as
  plain text, with a note when the feed gives only part of a paid post.
  **The Knowledge Base** is its own group on the Outlook bar. *Java
  Knowledge* opens Una's article on Java's history from Java 1.0 to Java 27,
  with a contents list to go to any heading; *Security Knowledge* opens Una's
  article on computer security's history from SSL to post-quantum TLS; and
  *Control-M Knowledge* opens Una's deep dive into BMC's Control-M, from its
  parts and scheduling to jobs as code, reading results and logs, and SFTP
  file transfer. The articles come from
  `dalixinc/image7-knowledge-base` and are copied in, so they open with no
  internet.
  **Cartridge Builder**, in its own group, *Build*, builds a Cartridge from
  DFramework's widgets with no code: drag fields, choices, switches,
  buttons, tables, outputs and Under the hood onto a page, wire the buttons
  to a SQL query or a REST request, try it straight away, and save it as a
  JSON file, which puts it on the Outlook bar beside the others, in the group
  and with the icon it names. What's typed is sent to the database as a
  value, never written into the SQL, and a key is read from an environment
  variable, never kept in the file. It's in both Master Studios, and the two read the
  same files, so a Cartridge built in either runs in both.
  **Special Relativity**, in its own group, *Tutorials*, is a visual
  tutorial of Einstein's special relativity. Type a speed, as a fraction of
  the speed of light, or drag the slider: a rocket at rest sits beside the
  same rocket moving, shorter along its direction of motion, and a clock at
  rest beside a moving clock that runs slower, with the Lorentz factor, and
  graphs of length and time against speed marking the speed chosen.
  **How it works** opens the background: special relativity's two ideas,
  the Lorentz factor and its equations, said in words, and the equations
  worked at the speed chosen. It's in DFramework Web too.
  **Escape Velocity**, the second of the *Tutorials*, shows that leaving a
  planet is about the speed a rocket reaches, not about keeping its engines
  running. Choose Earth, the Moon or Mars, and type or drag the speed the
  rocket has when its engines stop: the screen shows the planet's escape
  velocity, whether the speed is below, at or above it, the rocket's path
  rising and falling back or going away for ever, and a graph of its height
  against time with escape velocity marked. **How it works** explains why,
  and works the formula through for the planet chosen. It's in DFramework
  Web too.
  **Spring and Spring Boot**, the third, is a picture you step through in
  four parts: a web request moving through a Spring application, from the
  dispatcher to the database and back; what Spring Boot adds, from starters
  and auto-configuration to the embedded server, Actuator and one runnable
  jar; and Spring Cloud Data Flow's two kinds of work, a stream (a source,
  a processor and a sink, joined by a message broker) and a task (a short
  job that starts, works and finishes). Each step lights up the parts at
  work and shows the code that does it, and each part keeps its place while
  you look at another. **How it works** explains Spring, Spring Boot and
  Data Flow, and marks where you are. It's in DFramework Web too.
  **Orbits**, the fourth, shows that an orbit is falling around a planet:
  the rocket is always falling, but moving sideways fast enough that the
  ground curves away beneath it. Choose Earth, the Moon or Mars, a height,
  and the sideways speed when the engines stop: the screen shows the
  circular orbital speed and escape velocity at that height, and the path
  the speed gives, drawn round the planet to scale: falling back, a circle,
  an ellipse, a parabola or a hyperbola. A graph shows the height against
  time, with both speeds marked, and two buttons set the speed to either
  one. **How it works** explains why, and works both formulas through. It's
  in DFramework Web too.
  **General Relativity**, the fifth, shows gravity as the curving of space
  and time by mass, in four parts that each keep their place. In a closed
  lift, a dropped ball falls the same whether the lift stands on Earth or a
  rocket speeds it up far from any planet. A grid dips around the Moon,
  Earth, Jupiter or the Sun, and an object's straight path curves round it.
  Starlight passing the Sun bends, 1.75 seconds of arc at its edge, as
  measured in the eclipse of 1919. And a clock higher up runs faster: 45.7
  microseconds a day at satellite navigation's height. **How it works**
  explains each, and works the numbers for the part shown. It's in
  DFramework Web too.
  **How a Processor Works**, the sixth, shows a small processor carrying out
  a short program one instruction at a time. Every instruction goes through
  fetch, decode and execute, and then the program counter moves on: the
  parts at work light up, arrows show what moves, and a line says what just
  happened. Step through the whole program, which works out 6 + 4 and
  9 − 2, or choose one instruction: load, add, subtract, store or stop.
  **How it works** explains the cycle, the program counter and registers.
  It's in DFramework Web too.
  **Sets and Numbers** is the first lesson of the **Image 7 Learning
  System**, which has its own group on the Outlook bar. It's for someone
  starting from nothing. It has eight parts: **What is
  a set?**, where fruit is dragged in and out of a ring; **Venn diagrams**,
  where any part of two or three rings can be coloured, and the lesson says
  what you've made; **Counting to integers**, where a walk along a line runs
  out of numbers until there are zero and the negatives; **Rational
  numbers**, where there's always another fraction between any two;
  **Irrational and real**, a hunt for a fraction that's √2; **Algebraic
  numbers**, where you build equations and see what solves them; **Complex
  numbers**, where multiplying by i is a quarter turn; and **How big is
  infinity?**, with Cantor's diagonal. A map of the number sets grows as it
  goes, and you put numbers where they belong on it. Each part goes through its ideas in
  order, with exercises at three levels: a hint first, then the answer and
  why. Answers are compared exactly, so 2/4 is 1/2 and 0.999… is 1. It's in
  DFramework Web too.
  **Adding to Towers** is the second lesson, in six parts: **Adding**, as
  sets put together, steps along a line, and groups with brackets;
  **Multiplying**, as rows of dots to drag, turn round and cut; **Beyond
  counting**, where fractions multiply as part of a part, and a negative
  number turns you round; **Powers**, as dots copied again and again, down
  to 2⁰ = 1; **Tetration**, as towers worked out from the top, with all
  19,729 digits of five 2s; and **The ladder**, where every step is the one
  below again and again, for ever, in Knuth's arrows. **Same idea elsewhere** goes to
  the parts of other lessons that use the same idea, if they're there. It's
  in DFramework Web too.
  **Tracker Three** is a call tracker, rebuilt in Java from the Visual
  Basic 6 program Tracker Two, as an App Deck that runs on its own, in Swing
  and in JavaFX. After a splash and a login, its Outlook bar has Tracker
  Two's groups: **Logging** (Log Call, Open Call, My Calls, Time Sheet),
  **Reports** (seven, made with JasperReports) and **Admin** (users,
  customers, contacts, lists and settings). Each user sees only what their
  access level allows: Super User, Administrator, Team Leader or Worker. It
  keeps its data in one SQLite file, starting with made-up sample data, and
  stores passwords as hashes. Run it with
  `./gradlew :dframework-tracker:run`; the map of the old program is in
  [docs/tracker-three/MAP.md](docs/tracker-three/MAP.md). It runs in a
  browser too, with the same screens, bar and database: **App Decks ›
  Tracker Three › Open in browser** in either Master Studio, or on a server of its
  own ([docs/tracker-three/WEB.md](docs/tracker-three/WEB.md)).
  **DScribbler** is a note program inspired by Microsoft OneNote: a place to
  put down whatever you hear, read or think. Notebooks hold sections, sections
  hold pages of plain text, and all of them are on one screen. A page is saved
  as you type, a search looks through every page, and the notes are plain text
  files on your own computer. Paste a screenshot, or a PNG, GIF or JPEG
  file, and it goes on the page with the text; an animated GIF plays. It's an App Deck that
  runs on its own, in Swing (`./gradlew :dframework-dscribbler:run`), in JavaFX
  (`./gradlew :dframework-dscribbler-fx:run`) and in a browser, with the same
  notes: **App Decks › DScribbler › Open in browser** in either Master Studio.
  **DVisualiser** draws graphs. Type several equations, one under another, such
  as `y = x^2` or `y = a*x^2 + b*x + c`, and see them all on one graph, each in
  its own colour, drawn again as you type. Each letter has a box for its value,
  and the ranges of x and y can be typed, moved with arrows or left to be chosen.
  Its **Fourier** screen adds sine waves together, one at a time, into a square,
  sawtooth or triangle wave. It's an App Deck that runs on its own, in Swing
  (`./gradlew :dframework-dvisualiser:run`), in JavaFX
  (`./gradlew :dframework-dvisualiser-fx:run`) and in a browser: **App Decks ›
  DVisualiser › Open in browser** in either Master Studio. In Swing and JavaFX, a
  set of equations can be saved in a file and opened again.
  **DPaint** is a paint program. Open a PNG, JPEG, GIF or ORA, or start with a
  blank picture. Draw on it with a pencil, a soft brush, a spray can, an eraser, lines, arrows,
  rectangles and ellipses, write on it, work in layers, select a part by a rectangle, a lasso or its
  colour and move it, fill it with a colour or a gradient, recolour it, blur or
  pixelate it to hide a name or a face, sharpen or brighten it, give it a shadow, outline words, turn it or flip it, crop it, scale it and undo any of it. Paste a
  screenshot as a new layer, copy a part into another program, or drop a file on the window to open it. An animated GIF plays, and
  stays animated when it's saved, and you can make your own, frame by frame. **Export DPaint…** makes it into one zip that
  someone else can run, in a browser or on the desktop, with Java included if you like. It's an App Deck that runs on its own, in Swing
  (`./gradlew :dframework-dpaint:run`), in JavaFX
  (`./gradlew :dframework-dpaint-fx:run`) and in a browser: **App Decks ›
  DPaint › Open in browser** in either Master Studio.
  **Office** is a small office suite that's being built. For now it has **DVerba**, a word processor: formatting,
  headings, lists, links and pictures, several documents in tabs, find and replace, printing, plain and rich text files, and
  PDFs. **DNumeri** is a spreadsheet: formulas, several sheets, formats, sorting, and OpenDocument, CSV and PDF files. Office runs on its own, in Swing (`./gradlew :dframework-office:run`), in JavaFX
  (`./gradlew :dframework-office-fx:run`) and in a browser, with the same pages in all three: **App Decks ›
  Office › Open in browser** in either Master Studio.
  **Export…**, beside Open and Open in browser on each of these five's screens in
  Master Studio, makes it into one zip for someone else, in the same three kinds,
  with a how-to inside and none of your own data. Each can do it itself, too, from
  **Export** in its Outlook bar's **Admin** group, in a browser as well.
  All five have online help inside them: <kbd>F1</kbd>, a **Help** button, the
  Help menu, or **Help** on the Outlook bar. It's a few plain lines on each thing
  you can do, with links to the same subject in the User Guide, and needs no
  internet. It opens before you log in, too.
  DScribbler, DVisualiser, DPaint and Office can ask for a login, on a computer you share: **Login**, in the
  Outlook bar's **Admin** group. It's off until you turn it on. DPaint then gives each person their own pictures, and Office their own documents. Tracker
  Three always asks. A web version that other computers can reach always asks too.
  Any of the five can go **on a cloud host**, where people open a link, log in and use it with only a browser. One
  `Dockerfile` makes a container for all of them, and [docs/HOSTING.md](docs/HOSTING.md) takes you through Railway and AWS.
  **The Plugin Manager** (`DPluginManager`, `FxPluginManager`) lists what's
  installed, with versions, turns plugins on and off while the application
  runs, and changes the settings of those that describe them.
  **Applets** are whole applications described by one file: a name, a theme,
  the plugins on the bar and their settings, some of which can be fixed. The
  same file runs in Swing (`DApplet`) and JavaFX (`FxApplet`).
  [Disk Doctor](applets/disk-doctor.json) is one. **The Meta Creator**
  (`DMetaCreator`, `FxMetaCreator`) builds them on screen, checks them with the
  same rules, and saves the file. Its **Export App Deck…** hands one to
  someone else as a zip that runs without the Master Studios or Gradle: a Condensed
  Desktop Zip (only the jars it uses, for Java 21), a Self-Contained Native
  Zip (its own trimmed Java, by jlink and jpackage), or a Condensed Web Zip
  (DFramework Web opening straight into it).
  Plugins can also use an AI assistant (`AiAssistant`): with `dframework-ai`
  and an `ANTHROPIC_API_KEY`, Claude explains a result in plain English.
  With an `OPENROUTER_API_KEY` instead, the explanation goes through
  OpenRouter, to any company's models. Either way, a **Model** dropdown,
  narrowed as you type, chooses which model answers.
  The plugin API is shared by both toolkits: identity, lifecycle, settings,
  audit and AI live in `dframework-core`, and JavaFX apps host plugins with
  `FxPluginHost` (`FxPlugin`) just as Swing apps use `DPluginHost`. DNS Dig
  has both: its engine (`dframework-dig-core`) is shared, and each toolkit
  draws its own view.
- **Tool-plugin parts** (`CommandRunner`, `CommandLines`, `DCommandPane`,
  `DExplainPane`): run a program without a shell, show and copy the exact
  command line, list this session's history from the audit log, and ask an
  AI to explain the output. These are the pieces DNS Dig and the Git Browser
  are built from. JavaFX has the same panes (`FxCommandPane`,
  `FxExplainPane`), drawn from the same core logic, plus its own `DToast`.
- **`AuditLog`**: an append-only JSON Lines record of what the application
  did, in `~/.dframework/audit.log`, readable by its owner only.
- **`DCollapsiblePane`**: a titled section that folds away and remembers
  whether it was open. `DCollapsiblePane.splitBelow(main, details)` puts it
  under the main content in a draggable split. It takes up to a third of the
  height, and collapsing it gives the room back. JavaFX has its own
  `DCollapsiblePane`, a `TitledPane` with the same `rememberState` and
  `splitBelow`.
- **`ConfirmCloser`**: an "are you sure?" prompt that works as both a
  `WindowListener` and an `ActionListener`, so the close button and a
  *File → Exit* menu item ask the same question.
- **`DTheme` / `ThemeManager`**: installs FlatLaf (Light, Dark, IntelliJ,
  Darcula, macOS Light/Dark), the JDK look and feels (System, Metal, Ocean,
  Nimbus, GTK+, Motif, Windows, Aqua) and Kunststoff. Switching theme at
  runtime restyles every open window. `DTheme.available()` lists what works on
  the current platform.
- **`DResources`**: classpath-based loading of icons and localised messages.
- **Icons** (`DIcons`, `SwingIcons`, `FxIcons`): two icon packs by Erin,
  Image 7 Synthetics. 22 **Spectrum Jewels** for Outlook bars, and the 51
  flat icons of the **Spectrum Collection**, in light and dark, for menus,
  buttons, toasts and dialogs. Ask by id (`SwingIcons.small("save", 16)`)
  and get the right one for the theme, sharp on HiDPI screens. One setting
  switches the whole app between jewels, flat icons and the classic GIFs,
  and plugins name theirs with `iconId()`. Both Master Studios have it under
  *Theme › Icon Set*.
- **`DFramework.version()`**: the library's version, stamped by the build
  from `gradle.properties` (now 4.4.70). Both Master Studios show it at the right of
  the status bar, and so does DFramework Web's and in *Help › About DFramework*.

## DFramework Web

`web/` holds **DFramework Web**, a sibling of the Master Studios that runs in a
browser. It has the Outlook bar, breadcrumbs, command palette, light and dark
themes, toasts and Erin's Spectrum icons, with Disk Doctor read from the same
applet file the Master Studios use, and three live Cartridges: DNS Dig, Signature
Manager (hash and GPG signature checks, done in the browser, uploading
nothing) and Certificate Inspector (reading certificates in the browser).
Opened from a Master Studio, each can choose **Local** too, which does the work on
this computer through Master Studio: `dig`, inspecting a server, and listing your
GPG keyring.

It needs [Node.js](https://nodejs.org/) 24 or 26 (long-term support; not 25). From the top folder:

```sh
cd web
npm ci            # installs what package-lock.json lists
npm test          # 311 tests
npm run build     # makes web/dist, plain files any web server can serve
```

Then, in either Master Studio, **Web › DFramework Web › Open DFramework Web** serves
`web/dist` on this computer and opens your browser. `npm run dev` is the
quick way while changing it. See [`web/README.md`](web/README.md) and the
User Guide's [chapter 40](docs/USER_GUIDE.md#40-dframework-web-the-dframework-look-in-a-browser).

## Building

Requires JDK 21 (`JAVA_HOME` must point at it).

```sh
./gradlew build                      # compile, test, javadoc
./gradlew :dframework-demo:run       # launch Master Studio
./gradlew :dframework-fx-demo:run    # launch Master Studio for JavaFX
./gradlew :dframework-demo:run --args="--applet disk-doctor"   # an application made from one file
```

`DFrameTest` needs a display and skips itself when headless.

GitHub runs the same build on Linux, Windows and macOS for every pull
request, and checks DFramework Web when `web/` changes. The Technical Manual's
[Checks on GitHub](docs/TECHNICAL_MANUAL.md#checks-on-github) says how to
read it. Pushing a version tag, such as `v4.4.0`, puts the jars and Master Studios you can
run in a draft release: see [Releases](docs/TECHNICAL_MANUAL.md#releases).

## Third-party look and feels

[Kunststoff](http://www.incors.org/) (2004) isn't on Maven Central, so it is
vendored in `libs/` and added to the runtime classpath of Master Studio, Tracker
Three and DScribbler for Swing. A Swing App Deck exported from Master Studio has
it too. To use it in your own app, put `libs/kunststoff.jar` on the classpath; `DTheme.KUNSTSTOFF`
becomes available automatically.

## History

The original 2001–2012 sources (`DFrame`, `QCloser`, `DCloser`,
`DLookAndFeelManager`, `KnownLookAndFeels`, …) are preserved in the commit
*"Import original 2012 DFramework sources"* and in `dframework.zip`.
