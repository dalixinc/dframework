# DFramework Technical Manual

**What this covers:** how DFramework is built and why. It records the design
decisions, the alternatives we rejected, and the traps we hit (several were
caught only by tests).

**Who it's for:** anyone maintaining or extending the framework, including a
future us.

**Using the framework instead?** Read the [User Guide](USER_GUIDE.md).

---

## Contents

1. [History and goals](#1-history-and-goals)
2. [Design principles](#2-design-principles)
3. [Architecture](#3-architecture)
4. [Build system](#4-build-system)
5. [Cross-cutting decisions](#5-cross-cutting-decisions)
6. [Component design notes](#6-component-design-notes)
7. [Testing strategy](#7-testing-strategy)
8. [Legacy to modern mapping](#8-legacy-to-modern-mapping)
9. [Known limitations](#9-known-limitations)
10. [Roadmap](#10-roadmap)
11. [Conventions for contributors](#11-conventions-for-contributors)

---

## 1. History and goals

| Year | Milestone |
|---|---|
| 2001 | `DFrame` and the window closers, written for JDK 1.3 |
| 2005 | *Tracker 2*, a VB6 call-logging application, used an Outlook-style navigation bar |
| 2007 | The Outlook bar and a focus-highlighting text field are reproduced in Swing (that code was later lost) |
| 2012 | `DFrame` 3.0: Java 5 enums, `KnownLookAndFeels`, JUnit 3/4 Robot tests, an Eclipse/Java 6 project |
| 2026 | The revival: Java 21, Gradle, FlatLaf, a full rebuild and new components |

The original sources survive in `dframework.zip` and in the commit *"Import
original 2012 DFramework sources"*. Everything later is a redesign, not a
port. Breaking the 2012 API was explicitly acceptable.

**Goals, in order:**

1. Modernise the existing code.
2. Add new components, including rebuilding the lost 2007 ones.
3. Later, branch out into JavaFX ([§10](#10-roadmap)).

---

## 2. Design principles

These decided most of the questions that came up during the rebuild.

### P1. Better defaults, same Swing

Every component **is** the Swing component it improves: `DFrame extends
JFrame`, `DTable extends JTable`, `DToggleSwitch extends JToggleButton`,
`DTextField extends JTextField`. Existing knowledge, listeners, `Action`s,
layouts and accessibility support all carry over. We add behaviour and
change defaults; we don't invent parallel component hierarchies.

### P2. Work on code that wasn't written for DFramework

Where possible, a feature improves plain Swing without changes to the
calling code:

- `MessageIcons` styles every `JOptionPane`.
- `FocusHighlighter.enableGlobally` highlights every text field.
- `DCommandPalette` harvests the existing menu bar.

One line in `main` should be enough to see the benefit.

### P3. Theme-aware, never theme-hostile

DFramework doesn't hard-code colours that only work on one theme:

- Colours come from `UIManager` keys, with fallback chains.
- Shades are blends of the theme's own background and foreground.
- Anything shown on a background (highlights, stripes, cards) checks
  whether the theme is dark.

Fixed colours appear only as deliberate, documented choices: toast type
accents, the classic Outlook style, and the yellow highlight default.

### P4. Fail loudly, not silently

The 2012 code wrapped every failure in `printStackTrace` and carried on.
Now:

- A missing theme throws `ThemeException`.
- A missing icon throws `IllegalArgumentException` naming the path.
- Unhandled background-task errors are logged through `System.Logger`.

### P5. Be honest about global state

A Swing look and feel is application-wide, as are `UIManager` overrides
and `JFrame.setDefaultLookAndFeelDecorated`. The 2012 API pretended a
theme belonged to a frame. Now anything global is a static facade
(`ThemeManager`, `MessageIcons`, `FocusHighlighter.enableGlobally`, the
`DToast` defaults), and anything per-component is an instance property.

### P6. Testable without a robot

The 2012 tests drove real dialogs with `java.awt.Robot` keystrokes. They
were slow, needed a display, and one of them killed the JVM. Now:

- Behaviour is separated from presentation behind small seams (for
  example `ConfirmCloser.Prompt`).
- Logic that doesn't need components is pulled out into its own classes
  (`FuzzyMatcher`, `TableFilter`).
- Lightweight components are tested headless. See [§7](#7-testing-strategy).

### P7. Lightweight over heavyweight

Toasts, the command palette and the busy overlay are drawn **inside** the
window (in the `JLayeredPane` or a `JLayer`), not in separate undecorated
windows. They fade with real alpha, move with the window, and avoid
platform quirks. On Wayland in particular, a program can't freely position
its own popup windows, and transparency is unreliable.

---

## 3. Architecture

### Modules

```mermaid
graph LR
    demo["dframework-demo<br/><i>Master Studio</i>"] --> swing["dframework-swing<br/><i>the library</i>"]
    dig["dframework-dig<br/><i>DNS Dig for Swing</i>"] --> swing
    dig --> digcore["dframework-dig-core<br/><i>DNS Dig's engine</i>"]
    digcore --> core
    swing --> flatlaf["FlatLaf 3.8"]
    swing --> core["dframework-core<br/><i>toolkit-neutral logic</i>"]
    demo -. runtime .-> kunst["libs/kunststoff.jar"]
    demo -. "runtime (ServiceLoader)" .-> dig
    git["dframework-git<br/><i>Git Browser for Swing</i>"] --> swing
    git --> gitcore["dframework-git-core<br/><i>Git Browser's engine</i>"]
    gitcore --> core
    demo -. "runtime (ServiceLoader)" .-> git
    time["dframework-time<br/><i>Time in Java for Swing</i>"] --> swing
    time --> timecore["dframework-time-core<br/><i>Time in Java's engine</i>"]
    timecore --> core
    timecore --> joda["Joda-Time 2.15.1"]
    demo -. "runtime (ServiceLoader)" .-> time
    fx["dframework-fx<br/><i>JavaFX (early)</i>"] --> core
    fx --> openjfx["OpenJFX 21.0.12 + AtlantaFX 2.1.0"]
    fxdemo["dframework-fx-demo<br/><i>Master Studio for JavaFX</i>"] --> fx
    digfx["dframework-dig-fx<br/><i>DNS Dig for JavaFX</i>"] --> fx
    digfx --> digcore
    fxdemo -. "runtime (ServiceLoader)" .-> digfx
    gitfx["dframework-git-fx<br/><i>Git Browser for JavaFX</i>"] --> fx
    gitfx --> gitcore
    fxdemo -. "runtime (ServiceLoader)" .-> gitfx
    timefx["dframework-time-fx<br/><i>Time in Java for JavaFX</i>"] --> fx
    timefx --> timecore
    fxdemo -. "runtime (ServiceLoader)" .-> timefx
    appscore["dframework-apps-core<br/><i>App Manager's engine</i>"] --> core
    apps["dframework-apps<br/><i>App Manager for Swing</i>"] --> swing
    apps --> appscore
    demo -. "runtime (ServiceLoader)" .-> apps
    appsfx["dframework-apps-fx<br/><i>App Manager for JavaFX</i>"] --> fx
    appsfx --> appscore
    fxdemo -. "runtime (ServiceLoader)" .-> appsfx
    servecore["dframework-serve-core<br/><i>the D Server's engine</i>"] --> core
    serve["dframework-serve<br/><i>D Server for Swing</i>"] --> swing
    serve --> servecore
    demo -. "runtime (ServiceLoader)" .-> serve
    demo --> servecore
    servefx["dframework-serve-fx<br/><i>D Server for JavaFX</i>"] --> fx
    servefx --> servecore
    fxdemo -. "runtime (ServiceLoader)" .-> servefx
    fxdemo --> servecore
    webapi["dframework-web-api<br/><i>DFramework Web's local API</i>"] --> digcore
    webapi --> certscore
    webapi --> sigcore
    demo --> webapi
    fxdemo --> webapi
    portscore["dframework-ports-core<br/><i>Port Watch's engine</i>"] --> core
    ports["dframework-ports<br/><i>Port Watch for Swing</i>"] --> swing
    ports --> portscore
    demo -. "runtime (ServiceLoader)" .-> ports
    portsfx["dframework-ports-fx<br/><i>Port Watch for JavaFX</i>"] --> fx
    portsfx --> portscore
    fxdemo -. "runtime (ServiceLoader)" .-> portsfx
    certscore["dframework-certs-core<br/><i>the Certificate Inspector's engine</i>"] --> core
    certs["dframework-certs<br/><i>Certificate Inspector for Swing</i>"] --> swing
    certs --> certscore
    demo -. "runtime (ServiceLoader)" .-> certs
    certsfx["dframework-certs-fx<br/><i>Certificate Inspector for JavaFX</i>"] --> fx
    certsfx --> certscore
    fxdemo -. "runtime (ServiceLoader)" .-> certsfx
    oscore["dframework-os-core<br/><i>OS Commander's engine</i>"] --> core
    os["dframework-os<br/><i>OS Commander for Swing</i>"] --> swing
    os --> oscore
    demo -. "runtime (ServiceLoader)" .-> os
    osfx["dframework-os-fx<br/><i>OS Commander for JavaFX</i>"] --> fx
    osfx --> oscore
    fxdemo -. "runtime (ServiceLoader)" .-> osfx
    sigcore["dframework-sig-core<br/><i>Signature Manager's engine</i>"] --> core
    sig["dframework-sig<br/><i>Signature Manager for Swing</i>"] --> swing
    sig --> sigcore
    demo -. "runtime (ServiceLoader)" .-> sig
    sigfx["dframework-sig-fx<br/><i>Signature Manager for JavaFX</i>"] --> fx
    sigfx --> sigcore
    fxdemo -. "runtime (ServiceLoader)" .-> sigfx
    concore["dframework-connectors-core<br/><i>Connectors Demo's engine</i>"] --> core
    concore --> jdbc["JDBC drivers<br/>SQLite, PostgreSQL, MySQL"]
    con["dframework-connectors<br/><i>Connectors Demo for Swing</i>"] --> swing
    con --> concore
    demo -. "runtime (ServiceLoader)" .-> con
    confx["dframework-connectors-fx<br/><i>Connectors Demo for JavaFX</i>"] --> fx
    confx --> concore
    fxdemo -. "runtime (ServiceLoader)" .-> confx
    subcore["dframework-substack-core<br/><i>Substack RSS reader's engine</i>"] --> core
    sub["dframework-substack<br/><i>Substack RSS reader for Swing</i>"] --> swing
    sub --> subcore
    demo -. "runtime (ServiceLoader)" .-> sub
    subfx["dframework-substack-fx<br/><i>Substack RSS reader for JavaFX</i>"] --> fx
    subfx --> subcore
    fxdemo -. "runtime (ServiceLoader)" .-> subfx
    kbcore["dframework-kb-core<br/><i>Knowledge Base's engine and articles</i>"] --> core
    kb["dframework-kb<br/><i>Knowledge Base for Swing</i>"] --> swing
    kb --> kbcore
    demo -. "runtime (ServiceLoader)" .-> kb
    kbfx["dframework-kb-fx<br/><i>Knowledge Base for JavaFX</i>"] --> fx
    kbfx --> kbcore
    fxdemo -. "runtime (ServiceLoader)" .-> kbfx
    srcore["dframework-relativity-core<br/><i>Special Relativity's engine and drawings</i>"] --> core
    sr["dframework-relativity<br/><i>Special Relativity for Swing</i>"] --> swing
    sr --> srcore
    demo -. "runtime (ServiceLoader)" .-> sr
    srfx["dframework-relativity-fx<br/><i>Special Relativity for JavaFX</i>"] --> fx
    srfx --> srcore
    fxdemo -. "runtime (ServiceLoader)" .-> srfx
    evcore["dframework-escape-core<br/><i>Escape Velocity's engine and drawings</i>"] --> srcore
    ev["dframework-escape<br/><i>Escape Velocity for Swing</i>"] --> evcore
    ev --> sr
    demo -. "runtime (ServiceLoader)" .-> ev
    evfx["dframework-escape-fx<br/><i>Escape Velocity for JavaFX</i>"] --> evcore
    evfx --> srfx
    fxdemo -. "runtime (ServiceLoader)" .-> evfx
    spcore["dframework-spring-core<br/><i>Spring and Spring Boot's engine and drawings</i>"] --> srcore
    sp["dframework-spring<br/><i>Spring and Spring Boot for Swing</i>"] --> spcore
    sp --> sr
    demo -. "runtime (ServiceLoader)" .-> sp
    spfx["dframework-spring-fx<br/><i>Spring and Spring Boot for JavaFX</i>"] --> spcore
    spfx --> srfx
    fxdemo -. "runtime (ServiceLoader)" .-> spfx
    orcore["dframework-orbits-core<br/><i>Orbits' engine and drawings</i>"] --> evcore
    or["dframework-orbits<br/><i>Orbits for Swing</i>"] --> orcore
    or --> sr
    demo -. "runtime (ServiceLoader)" .-> or
    orfx["dframework-orbits-fx<br/><i>Orbits for JavaFX</i>"] --> orcore
    orfx --> srfx
    fxdemo -. "runtime (ServiceLoader)" .-> orfx
    grcore["dframework-gravity-core<br/><i>General Relativity's engine and drawings</i>"] --> orcore
    gr["dframework-gravity<br/><i>General Relativity for Swing</i>"] --> grcore
    gr --> sr
    demo -. "runtime (ServiceLoader)" .-> gr
    grfx["dframework-gravity-fx<br/><i>General Relativity for JavaFX</i>"] --> grcore
    grfx --> srfx
    fxdemo -. "runtime (ServiceLoader)" .-> grfx
    pccore["dframework-processor-core<br/><i>How a Processor Works' engine and drawings</i>"] --> srcore
    pc["dframework-processor<br/><i>How a Processor Works for Swing</i>"] --> pccore
    pc --> sr
    demo -. "runtime (ServiceLoader)" .-> pc
    pcfx["dframework-processor-fx<br/><i>How a Processor Works for JavaFX</i>"] --> pccore
    pcfx --> srfx
    fxdemo -. "runtime (ServiceLoader)" .-> pcfx
    lncore["dframework-learning-core<br/><i>what the Learning System's lessons share</i>"]
    stcore["dframework-sets-core<br/><i>Sets and Numbers' engine, words and drawings</i>"] --> lncore
    lncore --> srcore
    ln["dframework-learning<br/><i>the lessons' screen for Swing</i>"] --> lncore
    ln --> sr
    lnfx["dframework-learning-fx<br/><i>the lessons' screen for JavaFX</i>"] --> lncore
    lnfx --> srfx
    st["dframework-sets<br/><i>Sets and Numbers for Swing</i>"] --> stcore
    st --> ln
    demo -. "runtime (ServiceLoader)" .-> st
    stfx["dframework-sets-fx<br/><i>Sets and Numbers for JavaFX</i>"] --> stcore
    stfx --> lnfx
    fxdemo -. "runtime (ServiceLoader)" .-> stfx
    twcore["dframework-towers-core<br/><i>Adding to Towers' engine, words and drawings</i>"] --> lncore
    tw["dframework-towers<br/><i>Adding to Towers for Swing</i>"] --> twcore
    tw --> ln
    demo -. "runtime (ServiceLoader)" .-> tw
    twfx["dframework-towers-fx<br/><i>Adding to Towers for JavaFX</i>"] --> twcore
    twfx --> lnfx
    fxdemo -. "runtime (ServiceLoader)" .-> twfx
    tcore["dframework-tracker-core<br/><i>Tracker Three's engine, database and reports</i>"] --> core
    t["dframework-tracker<br/><i>Tracker Three for Swing, its own app</i>"] --> tcore
    t --> swing
    tfx["dframework-tracker-fx<br/><i>Tracker Three for JavaFX, its own app</i>"] --> tcore
    tfx --> fx
    tweb["dframework-tracker-web<br/><i>Tracker Three for the web, its own server</i>"] --> tcore
    dscore["dframework-dscribbler-core<br/><i>DScribbler's notes, files and search</i>"] --> core
    ds["dframework-dscribbler<br/><i>DScribbler for Swing, its own app</i>"] --> dscore
    t -. runtime .-> kunst
    ds -. runtime .-> kunst
    ds --> swing
    dsfx["dframework-dscribbler-fx<br/><i>DScribbler for JavaFX, its own app</i>"] --> dscore
    dsweb["dframework-dscribbler-web<br/><i>DScribbler for the web, its own server</i>"] --> dscore
    dsfx --> fx
    dvcore["dframework-dvisualiser-core<br/><i>DVisualiser's equations and graphs</i>"] --> core
    dv["dframework-dvisualiser<br/><i>DVisualiser for Swing, its own app</i>"] --> dvcore
    dv --> swing
    dv -. runtime .-> kunst
    dvfx["dframework-dvisualiser-fx<br/><i>DVisualiser for JavaFX, its own app</i>"] --> dvcore
    dvweb["dframework-dvisualiser-web<br/><i>DVisualiser for the web, its own server</i>"] --> dvcore
    dvfx --> fx
    dpcore["dframework-dpaint-core<br/><i>DPaint's engine</i>"] --> core
    dp["dframework-dpaint<br/><i>DPaint for Swing, its own app</i>"] --> dpcore
    dpcore --> kbcore
    offcore["dframework-office-core<br/><i>Office's engine: DVerba's documents, DNumeri's workbooks</i>"] --> core
    off["dframework-office<br/><i>Office for Swing, its own app</i>"] --> offcore
    off --> swing
    off -. runtime .-> kunst
    offfx["dframework-office-fx<br/><i>Office for JavaFX, its own app</i>"] --> offcore
    offfx --> fx
    offcore --> kbcore
    off --> kb
    offfx --> kbfx
    offweb["dframework-office-web<br/><i>Office for the web, its own server</i>"] --> offcore
    dp --> kb
    dp --> swing
    dp -. runtime .-> kunst
    dpfx["dframework-dpaint-fx<br/><i>DPaint for JavaFX, its own app</i>"] --> dpcore
    dpfx --> kbfx
    dpweb["dframework-dpaint-web<br/><i>DPaint for the web, its own server</i>"] --> dpcore
    dpfx --> fx
    bcore["dframework-builder-core<br/><i>Cartridge Builder's engine</i>"] --> concore
    b["dframework-builder<br/><i>Cartridge Builder for Swing</i>"] --> swing
    b --> bcore
    demo -. "runtime (ServiceLoader)" .-> b
    bfx["dframework-builder-fx<br/><i>Cartridge Builder for JavaFX</i>"] --> fx
    bfx --> bcore
    fxdemo -. "runtime (ServiceLoader)" .-> bfx
    ai["dframework-ai<br/><i>Claude and OpenRouter assistants</i>"] --> core
    ai --> sdk["Anthropic Java SDK 3.18.0"]
    demo -. "runtime (ServiceLoader)" .-> ai
    fxdemo -. "runtime (ServiceLoader)" .-> ai
    buildSrc["buildSrc<br/><i>dframework.java-conventions</i>"] -. configures .-> core
    buildSrc -. configures .-> swing
    buildSrc -. configures .-> demo
```

| Module | Purpose |
|---|---|
| `dframework-core` | The toolkit-neutral logic both libraries share, published as `com.dframework:dframework-core`. A JPMS module that uses neither Swing nor JavaFX (it doesn't even require `java.desktop`), so a validator, filter or audit log behaves the same in both |
| `dframework-swing` | The Swing library, published as `com.dframework:dframework-swing`. It depends on core through `api`, so applications get both |
| `dframework-demo` | Master Studio, the workshop Dale and Image 7 use (`./gradlew :dframework-demo:run`). It's also the integration test bed: every component is used here as an application would use it |
| `dframework-ai` | `ClaudeAssistant` and `OpenRouterAssistant`, `AiAssistant`s backed by the Anthropic Java SDK, and `AutoAssistant`, which chooses between them when the application starts. Optional, so the library itself carries no SDK dependencies; found through `ServiceLoader`. It depends only on core, so Swing and JavaFX hosts both use it |
| `dframework-git-core` | The Git Browser's engine, a JPMS module (`com.dframework.git`) with no user interface: the presets and other commands, input rules, the log, tree and link parsers, the AI prompt, and `GitReport` (status text, audit details, the graph described for the AI) |
| `dframework-git` | The Git Browser for Swing (`com.dframework.git.swing`). Like DNS Dig, Master Studio has it only on its runtime classpath |
| `dframework-git-fx` | The Git Browser for JavaFX (`com.dframework.git.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-fx` | DFramework for JavaFX, early days: `DStage`, `FxTheme`/`FxThemeManager`, `DTextField`, `DToast`, `DToggleSwitch`, `DBusyPane`, `DCollapsiblePane`, the searchable table (`DTableView`, `DTablePane`, `DSearchField`), the `DCommandPalette`, the `DOutlookBar` and `DBreadcrumbBar`, the `DCommitGraph`, the plugin host (`FxPlugin`, `FxPluginHost`, `FxPluginPane`) and the tool panes (`FxCommandPane`, `FxExplainPane`, `Splits.detailsBelow`). A JPMS module that `requires transitive com.dframework.core`, so it shares `Validator`, `InputFilter` and `CloseAction` with Swing without touching the Swing jar |
| `dframework-fx-demo` | Master Studio for JavaFX, a JPMS application run from the module path: an Outlook bar with Fields and Calls (a `DTablePane`) screens and every JavaFX plugin it finds, and it runs with `--add-modules=ALL-MODULE-PATH` (see [§9](#9-known-limitations)) |
| `dframework-apps-core` | App Manager's engine, a JPMS module (`com.dframework.apps`) with no user interface, for Linux and Windows. On Linux it reads the installed apps' desktop files, matches the user's processes (`ps`) to them and lists their systemd user services; on Windows one PowerShell listing gives the same (`WindowsApps`). It quits, restarts, resumes, launches, resets and restores, every command run without a shell and returned for showing and auditing. On Linux, Reset moves an app's data into a backup rather than deleting it |
| `dframework-apps` | App Manager for Swing (`com.dframework.apps.swing`) |
| `dframework-apps-fx` | App Manager for JavaFX (`com.dframework.apps.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-host` | Hosted mode's front door for the App Decks' web servers, a JPMS module (`com.dframework.host`) with no user interface: `HostedDoor`, `Callers` and `Room`. The settings and the storage are in `dframework-core`, `com.dframework.core.host`. See [The standard for a new App Deck](#the-standard-for-a-new-app-deck) |
| `dframework-web-api` | DFramework Web's local API, a JPMS module (`com.dframework.webapi`) with no user interface: `WebApi` answers `/dframework-api/` for the Master Studios' `WebLauncher`: `DigEndpoint` runs Local dig, `CertsEndpoint` inspects a server and `SigEndpoint` lists the GPG keyring, each with its Cartridge's own engine. See [§6.31](#631-dframework-web-web) |
| `dframework-serve-core` | The D Server's engine, a JPMS module (`com.dframework.serve`) with no user interface: serves a folder with the JDK's own file server (`jdk.httpserver`'s `SimpleFileServer`, the one behind `jwebserver`), reports each request, and gives the equivalent `jwebserver` command |
| `dframework-serve` | The D Server for Swing (`com.dframework.serve.swing`) |
| `dframework-serve-fx` | The D Server for JavaFX (`com.dframework.serve.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-ports-core` | Port Watch's engine, a JPMS module (`com.dframework.ports`) with no user interface: lists every TCP and UDP socket with its owning program, from `ss -tunapH` on Linux and PowerShell's `Get-NetTCPConnection`/`Get-NetUDPEndpoint` on Windows, and says in words who can reach each one |
| `dframework-ports` | Port Watch for Swing (`com.dframework.ports.swing`) |
| `dframework-ports-fx` | Port Watch for JavaFX (`com.dframework.ports.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-certs-core` | The Certificate Inspector's engine, a JPMS module (`com.dframework.certs`) with no user interface: fetches a server's certificate chain with Java's own TLS, records Java's verdict on it (trust and name) without refusing the connection, finds the trusted root it leads to, and says in words what's wrong |
| `dframework-certs` | The Certificate Inspector for Swing (`com.dframework.certs.swing`) |
| `dframework-certs-fx` | The Certificate Inspector for JavaFX (`com.dframework.certs.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-os-core` | OS Commander's engine, a JPMS module (`com.dframework.os`) with no user interface: what's in the computer, the read-only operations in JSON files, the checks before each runs, reading results into tables, the run history and settings |
| `dframework-os` | OS Commander for Swing (`com.dframework.os.swing`) |
| `dframework-os-fx` | OS Commander for JavaFX (`com.dframework.os.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-sig-core` | Signature Manager's engine, a JPMS module (`com.dframework.sig`) with no user interface: hashes a file a megabyte at a time, reads pasted hashes and checksum files, finds gpg, runs `gpg --verify` against the keyring or a temporary one, reads gpg's status lines into a verdict, and lists the keyring's keys |
| `dframework-sig` | Signature Manager for Swing (`com.dframework.sig.swing`) |
| `dframework-sig-fx` | Signature Manager for JavaFX (`com.dframework.sig.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-connectors-core` | Connectors Demo's engine, a JPMS module (`com.dframework.connectors`) with no user interface: SQL through JDBC with the SQLite, PostgreSQL and MySQL drivers, the read-only guard, the sample bookshop database and API, and the REST client |
| `dframework-connectors` | Connectors Demo for Swing (`com.dframework.connectors.swing`) |
| `dframework-connectors-fx` | Connectors Demo for JavaFX (`com.dframework.connectors.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-substack-core` | Substack RSS reader's engine, a JPMS module (`com.dframework.substack`) with no user interface: publication addresses to feed addresses, public RSS fetched and parsed with no DTDs or external entities, post HTML to plain text, and the list of publications with the hidden ones and the subject filter |
| `dframework-substack` | Substack RSS reader for Swing (`com.dframework.substack.swing`) |
| `dframework-substack-fx` | Substack RSS reader for JavaFX (`com.dframework.substack.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-kb-core` | Knowledge Base's engine, a JPMS module (`com.dframework.kb`) with no user interface: the articles copied from the Image 7 knowledge base, as resources, and a reader for the Markdown they're written in |
| `dframework-kb` | Knowledge Base for Swing (`com.dframework.kb.swing`): one plugin per entry, Control-M Knowledge, Java Knowledge and Security Knowledge |
| `dframework-kb-fx` | Knowledge Base for JavaFX (`com.dframework.kb.fx`), a JPMS module that `provides` the three entries as `FxPlugin`s. Same engine, same plugin ids |
| `dframework-relativity-core` | Special Relativity's engine, a JPMS module (`com.dframework.relativity`) with no user interface: `Relativity` (the Lorentz factor, length and time at a speed), `SpeedInput`, `RelativityText` (every word both screens show), and `Drawings`, which draws the pictures and graphs with a `Pen` |
| `dframework-relativity` | Special Relativity for Swing (`com.dframework.relativity.swing`): its `Pen` is Graphics2D |
| `dframework-relativity-fx` | Special Relativity for JavaFX (`com.dframework.relativity.fx`), a JPMS module that `provides` an `FxPlugin`; its `Pen` is a Canvas. Same engine, same plugin id. It exports its package, for `FxDrawing` and `BackgroundWindow` |
| `dframework-escape-core` | Escape Velocity's engine, a JPMS module (`com.dframework.escape`) with no user interface, requiring `com.dframework.relativity` for its `Pen` and background format: `Planet`, `Launch` (escape velocity, below, at or above, and the rocket's path worked out exactly), `EscapeSpeedInput`, `EscapeText`, `EscapeBackground` and `EscapeDrawings` |
| `dframework-escape` | Escape Velocity for Swing (`com.dframework.escape.swing`), using Special Relativity's `Drawing`, `WrappedText` and `BackgroundWindow` |
| `dframework-escape-fx` | Escape Velocity for JavaFX (`com.dframework.escape.fx`), a JPMS module that `provides` an `FxPlugin`, using Special Relativity's `FxDrawing` and `BackgroundWindow`. Same engine, same plugin id |
| `dframework-spring-core` | Spring and Spring Boot's engine, a JPMS module (`com.dframework.spring`) with no user interface, requiring `com.dframework.relativity` for its `Pen` and background format: `SpringTour` (the four parts, read from `tour.txt`), `SpringPlace` (the part and each part's step), `SpringText`, `SpringBackground` and `SpringDrawings` |
| `dframework-spring` | Spring and Spring Boot for Swing (`com.dframework.spring.swing`), using Special Relativity's `Drawing`, `WrappedText` and `BackgroundWindow` |
| `dframework-spring-fx` | Spring and Spring Boot for JavaFX (`com.dframework.spring.fx`), a JPMS module that `provides` an `FxPlugin`, using Special Relativity's `FxDrawing` and `BackgroundWindow`. Same engine, same plugin id |
| `dframework-orbits-core` | Orbits' engine, a JPMS module (`com.dframework.orbits`) with no user interface, requiring `com.dframework.escape` transitively for its planets, the speed read from what's typed and its words for numbers, and through it Special Relativity's `Pen` and background format |
| `dframework-orbits` | Orbits for Swing (`com.dframework.orbits.swing`), using Special Relativity's `Drawing`, `WrappedText` and `BackgroundWindow` |
| `dframework-orbits-fx` | Orbits for JavaFX (`com.dframework.orbits.fx`), a JPMS module that `provides` an `FxPlugin`, using Special Relativity's `FxDrawing` and `BackgroundWindow` |
| `dframework-gravity-core` | General Relativity's engine, a JPMS module (`com.dframework.gravity`) with no user interface, requiring `com.dframework.orbits` transitively for Earth and the Moon, the height read from what's typed and its words for numbers, and through it Escape Velocity's and Special Relativity's engines; its four parts and the place in each, the numbers, words, background and pictures |
| `dframework-gravity` | General Relativity for Swing (`com.dframework.gravity.swing`), using Special Relativity's `Drawing`, `WrappedText` and `BackgroundWindow` |
| `dframework-gravity-fx` | General Relativity for JavaFX (`com.dframework.gravity.fx`), a JPMS module that `provides` an `FxPlugin`, using Special Relativity's `FxDrawing` and `BackgroundWindow` |
| `dframework-processor-core` | How a Processor Works' engine, a JPMS module (`com.dframework.processor`) with no user interface, requiring `com.dframework.relativity` transitively for the pen and the How it works format: the processor, its program and every stage of it, the place in each choice, the words, the background and the picture |
| `dframework-processor` | How a Processor Works for Swing (`com.dframework.processor.swing`), using Special Relativity's `Drawing`, `WrappedText` and `BackgroundWindow` |
| `dframework-processor-fx` | How a Processor Works for JavaFX (`com.dframework.processor.fx`), a JPMS module that `provides` an `FxPlugin`, using Special Relativity's `FxDrawing` and `BackgroundWindow` |
| `dframework-learning-core` | What the Learning System's lessons share, a JPMS module (`com.dframework.learning`) with no user interface, requiring `com.dframework.relativity` transitively for its `Pen`: `Lesson`, `LessonInfo`, `LessonFile`, `LessonBoard`, `ViewsBoard`, `Rings`, `Shapes`, `SharedIdeas`, `Exercise`, `Practice`, `Answer`, `Fraction` and `NumberLine` |
| `dframework-learning` | The lessons' screen for Swing (`com.dframework.learning.swing`): `LessonView`, and `LessonPlugin`, which each lesson's Cartridge extends. It uses Special Relativity's `Drawing`, `WrappedText` and `BackgroundWindow` |
| `dframework-learning-fx` | The same for JavaFX (`com.dframework.learning.fx`), a JPMS module, using Special Relativity's `FxDrawing` and `BackgroundWindow` |
| `dframework-sets-core` | Sets and Numbers' engine, a JPMS module (`com.dframework.sets`) with no user interface, requiring `com.dframework.learning` transitively: its parts as `Board`s, the names of colourings, the words and exercises, the background and the pictures |
| `dframework-sets`, `dframework-sets-fx` | Sets and Numbers for Swing (`com.dframework.sets.swing`) and for JavaFX (`com.dframework.sets.fx`): a `LessonPlugin` each, and nothing else |
| `dframework-towers-core` | Adding to Towers' engine, a JPMS module (`com.dframework.towers`) with no user interface, requiring `com.dframework.learning` transitively: its parts as `TowersBoard`s, the words and exercises, the background and the pictures |
| `dframework-towers`, `dframework-towers-fx` | Adding to Towers for Swing (`com.dframework.towers.swing`) and for JavaFX (`com.dframework.towers.fx`): a `LessonPlugin` each, and nothing else |
| `dframework-dscribbler-core` | DScribbler's engine, a JPMS module (`com.dframework.dscribbler`) with no user interface: `Notes` (the files, the lock and search) and `NotesDesk` (what's chosen and typed), and its App Deck file |
| `dframework-dscribbler` | DScribbler for Swing (`com.dframework.dscribbler.swing`, on the class path): `NotesCartridge`, `NotesView` and `DScribblerApp`, which starts it |
| `dframework-dscribbler-fx` | DScribbler for JavaFX (`com.dframework.dscribbler.fx`, on the class path): the same, started by `DScribblerFx` |
| `dframework-dscribbler-web` | DScribbler for the web (`com.dframework.dscribbler.web`, on the class path): `DScribblerWeb`, a server for this computer only, and `NotesApi`, which answers `/dscribbler-api/`. Its browser side is `web/src/dscribbler/` |
| `dframework-dvisualiser-core` | DVisualiser's engine, a JPMS module (`com.dframework.dvisualiser`) with no Swing or JavaFX: `Equation` (reads one and works it out), `Graph` (the ranges, the points to plot and the drawing), `GraphPen` (what a toolkit draws with) `Sheet` (what's on the screen) and `SheetDesk` (its file, for the desktops), and its App Deck |
| `dframework-dvisualiser` | DVisualiser for Swing (`com.dframework.dvisualiser.swing`, on the class path): `EquationsCartridge`, `EquationsView`, `FourierCartridge`, `FourierView` and `DVisualiserApp`, which starts it |
| `dframework-dvisualiser-fx` | DVisualiser for JavaFX (`com.dframework.dvisualiser.fx`, on the class path): the same, started by `DVisualiserFx` |
| `dframework-dvisualiser-web` | DVisualiser for the web (`com.dframework.dvisualiser.web`, on the class path): `DVisualiserWeb`, a server for this computer only, and `GraphApi`, which answers `/dvisualiser-api/`. Its browser side is `web/src/dvisualiser/` |
| `dframework-dpaint-core` | DPaint's engine, a JPMS module (`com.dframework.dpaint`) with no Swing or JavaFX: `Studio` (the picture, and all that's done to it), `Picture` and `Layer` (what it's made of), `PictureFile`, `Gif` and `OpenRaster` (opening and saving), `Filters`, `Shadow`, `Words`, `Document` (the picture and its file, for the desktops), `Clip`, `Recent`, `Gradient`, `Timing`, `Player`, `Turn`, `Tool`, `Brush`, `Colours`, `NewSize` and `Zoom`, and its App Deck |
| `dframework-dpaint` | DPaint for Swing (`com.dframework.dpaint.swing`, on the class path): `PaintCartridge`, `PaintView`, and `DPaintApp`, which starts it |
| `dframework-dpaint-fx` | DPaint for JavaFX (`com.dframework.dpaint.fx`, on the class path): the same, started by `DPaintFx` |
| `dframework-dpaint-web` | DPaint for the web (`com.dframework.dpaint.web`, on the class path): `DPaintWeb`, a server for this computer only, and `PaintApi`, which answers `/dpaint-api/`. Its browser side is `web/src/dpaint/` |
| `dframework-office-core` | Office's engine, a JPMS module (`com.dframework.office`) with no Swing, JavaFX or browser code, requiring PDFBox (automatic modules). Its package `com.dframework.office.verba` is DVerba's: `Doc` (a document, which never changes), `Draft` (one that's being written, with undo), `Finder`, `Counts`, `DocFile` (opening and saving), `RtfReader`, `RtfWriter`, `TextForm`, `PdfFile`, and what every screen shares: `PageLayout`, `Editor`, `Desk` and `Commands`. Its package `com.dframework.office.numeri` is DNumeri's: `Book` and `Sheet` (which never change), `Workbook` (one that's being worked on, with undo), `Formula`, `Functions`, `Calc`, `Csv` and `BookFile` (opening and saving), and what every screen shares: `BookEditor`, `BookDesk`, `BookCommands`, `GridDraw`, `BookPages` and `Sight`. See [§6.49](#649-office-dframework-office-core-dframework-office-dframework-office-fx-dframework-office-web) |
| `dframework-office` | Office for Swing (`com.dframework.office.swing`, on the class path): the App Deck in its own window, `VerbaCartridge` with DVerba's screen, `VerbaView` and `PageView`, and `NumeriCartridge` with DNumeri's, `NumeriView` and `GridView` |
| `dframework-office-fx` | Office for JavaFX (`com.dframework.office.fx`, on the class path): the same, started by `OfficeFx`, with `FxVerbaView` and `FxPageView`, and `FxNumeriView` and `FxGridView` |
| `dframework-office-web` | Office for the web (`com.dframework.office.web`, on the class path): `OfficeWeb`, its server, `VerbaApi` and `NumeriApi`, which answer DVerba's page and DNumeri's, and `Drawn`, which says what to draw. See [§6.49](#649-office-dframework-office-core-dframework-office-dframework-office-fx-dframework-office-web) |
| `dframework-tracker-core` | Tracker Three's engine, a JPMS module (`com.dframework.tracker`) with no user interface, requiring `com.dframework.core`, `java.sql`, `java.prefs` and JasperReports (an automatic module) transitively: the screens as toolkit-neutral pages, the access flags and templates, the store and its SQLite connector, the sample data, password hashes, settings in Java Preferences, the App Deck file, and seven report designs compiled at build time |
| `dframework-tracker` | Tracker Three for Swing (`com.dframework.tracker.swing`, on the class path): one renderer for every page, 19 Cartridges, JasperReports' viewer for reports, and `TrackerThreeApp`, the application |
| `dframework-tracker-fx` | Tracker Three for JavaFX (`com.dframework.tracker.fx`, on the class path): the same, with the reports' pages drawn as pictures, and `TrackerThreeFx`, which starts the application |
| `dframework-tracker-web` | Tracker Three for the web (`com.dframework.tracker.web`, on the class path): `TrackerWeb`, a server on the JDK's `HttpServer` that serves the browser version from `web/dist` and answers `/tracker-api/`; `TrackerApi`, with a `WebSession` per browser, and `PageState`, which does for a browser what `PageView` does. Runs on its own, as `tracker-three-web`, or from either Master Studio's **Open in browser** |
| `dframework-builder-core` | Cartridge Builder's engine, a JPMS module (`com.dframework.builder`) with no user interface: a built Cartridge's design (widgets, connectors, buttons' actions), its JSON file, the checks on it, filling in `{name}`s, and running its connectors through Connectors Demo's engine |
| `dframework-builder` | Cartridge Builder for Swing (`com.dframework.builder.swing`): the palette, the page with drag and drop, the property sheets, and Try it |
| `dframework-builder-fx` | Cartridge Builder for JavaFX (`com.dframework.builder.fx`), a JPMS module that `provides` an `FxPlugin` (the builder) and an `FxPluginSource` (built Cartridges): the same screens as Swing, on the same engine and files |
| `dframework-time-core` | Time in Java's engine, a JPMS module (`com.dframework.time`) with no user interface: the lessons, `SnippetRunner`, `JavaSyntax` (the colouring both views use), the AI prompt, and `TimeReport` (titles, timings, the `javac` command, audit details). It brings Joda-Time with it, for the Joda-Time lessons |
| `dframework-time` | Time in Java for Swing (`com.dframework.time.swing`), a talk about date and time APIs whose examples are compiled and run live |
| `dframework-time-fx` | Time in Java for JavaFX (`com.dframework.time.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `dframework-dig-core` | DNS Dig's engine, a JPMS module (`com.dframework.dig`) with no user interface: options, the command line, input rules, the output parser, the AI prompt, and `DigReport` (status text, audit details, saved settings) |
| `dframework-dig` | DNS Dig for Swing (`com.dframework.dig.swing`). It depends on the library and the engine; Master Studio has it only on its *runtime* classpath and finds it through `ServiceLoader`, which proves the plugin mechanism end to end |
| `dframework-dig-fx` | DNS Dig for JavaFX (`com.dframework.dig.fx`), a JPMS module that `provides` an `FxPlugin`. Same engine, same plugin id |
| `buildSrc` | One convention plugin shared by every module |
| `web/` | DFramework Web, the browser version: React and TypeScript, built with npm and Vite, outside the Gradle build. See [§6.31](#631-dframework-web-web) |

### Packages (`com.dframework.core`)

| Package | Contents |
|---|---|
| *(root)* | `CloseAction`, `DFramework` (the version), `Messages` (the text bundle) |
| `field` | `Validator`, `InputFilter`, `PasteCleaners` |
| `table` | `TableFilter` (the search grammar) |
| `graph` | `GraphCommit`, `CommitGraph` (the lane layout) |
| `command` | `FuzzyMatcher` |
| `audit` | `AuditLog` |
| `ai` | `AiAssistant`, `AiPrompt`, `AiAnswer`, `AiException` |
| `exec` | `CommandRunner`, `CommandLines` |
| `applet` | `AppletConfig`, `AppletReader`, `PluginConfig`, `ConfiguredPreferences`, `AppletException`: an application described by a file |
| `plugin` | `Plugin`, `PluginServices`, `PluginRuntime` (the lifecycle), `PluginEnvironment` (discovery, settings, AI), `PluginCommand`, `InstalledPlugins` (on, off and settings), `PluginInfo`, `PluginSetting` |
| `icon` | `DIcons` (the icon packs, by id), `IconSet` |

Resources live under `com/dframework/core/`: `messages.properties` (all
user-facing text), `version.properties` (stamped at build time),
`app.gif`, and `icons/`, Erin's two icon packs ([§6.26](#626-icons-dicons-swingicons-fxicons)).

### Packages (`com.dframework.swing`)

| Package | Contents |
|---|---|
| *(root)* | `DFrame`, `WindowState`, `WindowMemory` |
| `theme` | `DTheme`, `ThemeManager`, `ThemeException` |
| `close` | `ConfirmCloser` |
| `dialog` | `MessageIcons`, `MessageType` |
| `field` | `DTextField`, `FocusHighlighter`, `DSearchField` |
| `table` | `DTable`, `DTablePanel` |
| `graph` | `DCommitGraph` |
| `nav` | `DOutlookBar`, `DBreadcrumbBar` |
| `command` | `DCommandPalette`, `Command` |
| `notify` | `DToast` |
| `button` | `DToggleSwitch` |
| `busy` | `DBusyPanel` |
| `panel` | `DCollapsiblePane` |
| `plugin` | `DPlugin`, `PluginContext`, `DPluginPane`, `DPluginHost`, `DPluginManager` |
| `applet` | `DApplet`, a window built from an applet's file |
| `ai` | `DExplainPane` |
| `exec` | `DCommandPane` |
| `util` | `DResources` |

The Swing library's resources live under `com/dframework/swing/icons/`:
`app.gif`, `question.gif`, and `animated/*.gif`.

### Dependencies between components

Most components stand alone. The deliberate couplings are:

- `DFrame` → `ConfirmCloser`, `WindowMemory`, `DResources`
- `DCommandPalette` → `DOutlookBar`, for `addOutlookBar`
- `DTablePanel` → `DTable`, `DSearchField`
- `DPluginHost` → `DOutlookBar` (for `addToOutlookBar`), `DCommandPalette` (for `PluginContext.addCommand`) and `AuditLog`
- `MessageIcons` affects `ConfirmCloser` indirectly, because both go
  through `JOptionPane`

---

## 4. Build system

| Decision | Choice | Why |
|---|---|---|
| Build tool | **Gradle 9.7.1**, Kotlin DSL, wrapper committed | The owner's choice. The Kotlin DSL gives type-checked build scripts |
| Gradle version | Not the newest | 9.8.x was released less than two weeks before setup. We avoid brand-new releases |
| Shared config | **`buildSrc` convention plugin** (`dframework.java-conventions`) | One place for toolchain, compiler flags, test setup and javadoc. Shared by every module, including `-core` and `-fx` |
| Versions | **Version catalog** (`gradle/libs.versions.toml`) | Single source of truth. `buildSrc` reads it through `VersionCatalogsExtension` |
| Java | **Toolchain 21**, `--release 21` | The current LTS release, with records, sealed types, pattern matching and switch expressions |
| Compiler | `-Xlint:all,-this-escape -Werror` | Every warning is an error, with one exception (below) |
| Javadoc | `-Xdoclint:all,-missing` | Broken javadoc fails the build; undocumented getters don't |
| Tests | JUnit **6.1.3** (Jupiter) + AssertJ **3.27.7** | AssertJ 4 was still a milestone release |
| Performance | Configuration cache, build cache, parallel | Fast incremental builds |
| Publishing | `maven-publish` (`publishToMavenLocal`) | Lets other projects depend on DFramework before any public release |
| Documentation | Markdown in `docs/` is the source of truth. `UserGuideExamplesTest` compiles every Java example in the guide during the build. `docs/site/build_handbook.py` renders both documents as the two-page *DFramework Handbook* | The docs can't drift from the API, and the published pages can't drift from the docs. The script pins Python Markdown 3.10.3 by SHA-256 and fetches it if missing, so it needs no `pip` |

### Why the `this-escape` lint is disabled

Java 21's `this-escape` lint warns whenever a constructor calls a method a
subclass might override. In Swing that's every constructor:
`setBorder(...)`, `setOpaque(...)`, `add(...)`. Annotating every component
would be noise. Every other lint, including `serial`, stays fatal.

### Why there's no `module-info.java` (yet)

The jar declares `Automatic-Module-Name: com.dframework.swing` instead.
A full JPMS module would make optional third-party look and feels awkward:
Kunststoff is a classpath-only jar, loaded reflectively by `UIManager`,
and a named module would need `--add-modules` for it. We'll revisit this
once the Swing library has a JavaFX-style module split of its own.

`dframework-core` and the JavaFX modules (`dframework-fx`,
`dframework-fx-demo`) are full JPMS modules. JavaFX supports only the
module path, and the spike showed that the shared core needs a
`module-info` too (see the
[JavaFX spike findings](#the-javafx-spike-findings)). Core has no
third-party dependencies, so the Kunststoff problem doesn't arise there.

### FlatLaf scope and Kunststoff

- **FlatLaf is an `implementation` dependency.** Our public API refers to
  FlatLaf only by class-name strings, so users get it at runtime without
  it leaking into their compile classpath.
- **Kunststoff isn't on Maven Central**, so it's vendored in `libs/` and
  added only to the runtime classpath of the Swing applications: Master
  Studio, Tracker Three and DScribbler. The library itself doesn't bring it.

### The version number

`version` in `gradle.properties` is the only place the version is written.
- **Stamped into the jar:** `processResources` expands it into
  `com/dframework/core/version.properties`, which `DFramework.version()`
  reads. Both Master Studios show it at the right of the status bar and in
  *Help › About DFramework*.
- **In the manifest:** the jar records it as `Implementation-Version`.
  `Package.getImplementationVersion()` was the obvious source, but it only
  works from a jar, not from an IDE's class folders, which is why the
  resource file exists.
- **Configuration cache:** the expansion map is captured as a local value
  inside the task's configuration. The cache can't store a reference to the
  build script, which is what a top-level value used inside `filesMatching`
  becomes.
- **Tested:** `DFrameworkTest` gets the expected version from Gradle as a
  system property, so it follows `gradle.properties` and needs no editing
  on release.
- **Numbering:** major.minor.patch. 4.0.0 was the revival; each release
  that adds something (a plugin, a component) raises the minor number, so
  4.1.0 brought the Certificate Inspector. A fix alone raises the patch,
  as 4.1.1 did. 4.1.2, with Erin's v2 icons, is an exception: it left
  4.2.0 for OS Commander. 4.3.0 brought DNS Dig to DFramework Web, with
  Online and Local dig. DFramework Web's status bar shows the same version,
  read from `gradle.properties` when it's built. 4.4.0 brought Export App
  Deck, Signature Manager, and live Signature Manager and Certificate
  Inspector in DFramework Web and its exported App Decks. From 4.4.0 on,
  each pull request raises the third number (4.4.1, 4.4.2, …) until Dale
  calls for 4.5.0, so a build that's behind is easy to spot. 4.4.1
  brought Connectors Demo, 4.4.2 its Clear buttons, and 4.4.3 the
  newer FlatLaf (3.8) and Anthropic Java SDK (3.18.0), 4.4.4 moved the
  REST API tab's Clear beside Send, 4.4.5 gave the sample API a genre
  query and a POST it accepts, 4.4.6 brought Substack RSS reader, and
  4.4.7 Explain with AI through OpenRouter, with a Model dropdown, and
  4.4.8 the REST API tab's Clear request and Clear all, 4.4.9 the
  right-click menu, 4.4.10 the training deck in `docs/training/`, and
  4.4.11 the Knowledge Base, 4.4.12 Security Knowledge's article,
  4.4.13 Control-M Knowledge, 4.4.14 State of Play brought up to date,
  4.4.15 Cartridge Builder, 4.4.16 built Cartridges on the Outlook
  bar, 4.4.17 built Cartridges in App Decks, 4.4.18 Special
  Relativity, the first of the Tutorials, 4.4.19 Cartridge Builder for
  JavaFX, 4.4.20 Escape Velocity, the second, 4.4.21 Spring and
  Spring Boot, the third, 4.4.22 Orbits, the fourth, 4.4.23
  General Relativity, the fifth, 4.4.24 How a Processor Works, the
  sixth, 4.4.25 Tracker Three, for Swing, JavaFX and the web, 4.4.26 Time Sheet lines that open their call and a login that
  doesn't hide on Windows, with Master Studio's old Tracker 2 group removed,
  4.4.27 a choice of Claude model for Explain with AI, and a
  JavaFX Master Studio that starts again, 4.4.28 a menu of things to ask the AI
  in Certificate Inspector, 4.4.29 State of Play brought up to date,
  4.4.30 the two demos renamed Master Studio, 4.4.31 DScribbler, a note
  program for Swing and JavaFX, 4.4.32 pictures in DScribbler, 4.4.33
  DScribbler for the web, 4.4.34 Kunststoff on every Swing App Deck's
  Theme menu and the Dark switch on the web App Decks, 4.4.35 DVisualiser,
  graphs of equations for Swing and JavaFX, 4.4.36 DVisualiser for the web and
  the range of y, 4.4.37 its Fourier screen, 4.4.38 DPaint, a paint program for
  Swing, JavaFX and the browser, 4.4.39 its layers, text, moving, filters,
  recolouring and animated GIFs, 4.4.40 Master Studio's run task working with
  Gradle's configuration cache again, with a check on GitHub for it, 4.4.41
  New, Open, Save and Save As on DPaint's File menu, 4.4.42 File menus for
  DScribbler and DVisualiser, and sets of equations in files, 4.4.43 DPaint's
  copying, pasting, turning, colour picker, dropped files and recent files, 4.4.44 making
  animated GIFs in DPaint, 4.4.45 its arrows, rounded shapes, soft brush, spray, gradients, wand
  and lasso, 4.4.46 its pixelate, sepia, shadows and outlined text, 4.4.47 its online help, and 4.4.48 its Admin group and export. 4.4.49 is the online help in Tracker Three, DScribbler and DVisualiser, 4.4.50 the export inside them, 4.4.51 a fix to a test that failed on Windows, 4.4.52 the optional login, 4.4.53 hosted mode and its container, 4.4.54 the engine of Office's DVerba, 4.4.55 Tracker Three's first start on Windows, 4.4.56 Office and DVerba in Swing and JavaFX, 4.4.57 fixes for two tests that failed on a Mac, 4.4.58 Office's place in these manuals' overviews, 4.4.59 Office in a browser, with its help, login, hosted mode and exports, 4.4.60 State of Play brought up to date, 4.4.61 the engine of Office's DNumeri, 4.4.62 DNumeri in Swing and JavaFX, 4.4.63 fixes for two tests that sometimes failed, 4.4.64 two fixes to DVerba's browser version, for its margins and for letters typed just before changing tab, 4.4.65 DNumeri in a browser, 4.4.66 fixes for two tests that failed on a Mac and on Windows, 4.4.67 a fix to saving in Office, so that one that's cancelled or fails changes nothing, 4.4.68 the same care in DPaint's browser version, 4.4.69 recovery copies in Office on the desktop, 4.4.70 a page that says where Office is while it's paused, 4.4.71 the Learning System and the first four parts of Sets and Numbers, 4.4.72 its other four parts, 4.4.73 the first three parts of Adding to Towers, with *Same idea elsewhere*, and a fix to closing Office's recovery, and 4.4.74 its other three parts. (Some were set together: 4.4.30 with 4.4.31,
  4.4.32 with 4.4.33, 4.4.35 and 4.4.36 with 4.4.37, 4.4.38 with 4.4.39, and 4.4.42 with 4.4.43. So
  no build says 4.4.30, 4.4.32, 4.4.35, 4.4.36, 4.4.38 or 4.4.42.)
  `-SNAPSHOT` isn't used while the library is only built from source.

---

## 5. Cross-cutting decisions

### 5.1 Threading

Swing's rule applies: components are created and used on the Event
Dispatch Thread (EDT). A few entry points are commonly called from
background or startup code, so they **marshal themselves** onto the EDT:

| API | Mechanism | Why this one |
|---|---|---|
| `ThemeManager.apply` | `invokeAndWait` (or direct if already on the EDT) | Called from `main` before any UI exists; the caller should see the theme installed when it returns, and get any `ThemeException` |
| `DToast` builder `show()` | `invokeLater` | Notifications are often raised from worker threads; blocking them would be wrong |
| `DBusyPanel` `start`/`stop`/`setProgress`/`setMessage`/`run` | `invokeLater` | Called from inside running tasks |
| `DBusyPane` (JavaFX), the same methods | `Platform.runLater` (or direct on the JavaFX thread) | The same reason |

Everything else assumes the EDT, as Swing does.

### 5.2 Global state lives in `UIManager` "developer defaults"

`UIManager.put(key, value)` writes to a layer that **outranks** the look
and feel's own defaults and **survives `setLookAndFeel`**. That's why:

- `MessageIcons` installs icons with `UIManager.put("OptionPane.questionIcon", …)`.
  They apply to every option pane and survive theme switches.
- Switching back is `UIManager.put(key, null)`, which removes the override
  and lets the theme's own icon show again.

### 5.3 Colours: derive, don't dictate

- **Dark detection:** a colour is dark when the average of its red, green
  and blue values is below 128. That's crude but robust across look and
  feels.
- **Shades:** stripes, card backgrounds and dimmed captions are linear
  blends of the theme's background and foreground (for example table
  stripes blend 3.5% of the foreground into the background on light themes,
  6% on dark).
- **Accent colour:** looked up through a fallback chain:
  `Component.accentColor` → `ProgressBar.foreground` → `textHighlight` →
  `#2F80ED`.
- **Readable text:** `FocusHighlighter` uses the WCAG 2 relative-luminance
  contrast ratio. If the text on the highlight scores below 4.5:1, it
  switches to whichever of black or white contrasts more.

### 5.4 Lightweight overlays and their layers

| Feature | Container | Layer |
|---|---|---|
| `DToast` | root `JLayeredPane` | `POPUP_LAYER` (300) |
| `DCommandPalette` | root `JLayeredPane` | `DRAG_LAYER` (400), above toasts |
| `DBusyPanel` | `JLayer` around the wrapped component | n/a; it covers only that component |

Per-window state, such as a window's stack of toasts, is stored as a
**client property on the layered pane**. It's created on first use and
needs no global registry, so it can't leak windows.

### 5.5 Client properties as integration points

- **FlatLaf integration:** `JComponent.outline` for error outlines,
  `JTextField.placeholderText`, `JTextField.leadingIcon`, and
  `JTextField.showClearButton`. Other look and feels ignore these
  properties harmlessly, and DFramework paints its own equivalent where
  that matters (the `DTextField` error outline).
- **Opting out:** `FocusHighlighter.GLOBAL_OPT_OUT` excludes a field from
  the global highlight.

### 5.6 Serialization

Swing components are nominally `Serializable`, and `-Xlint:serial` is
fatal. We don't support serializing DFramework components (nobody
serializes Swing UIs today), but we keep the build clean:

- Every class declares an `@Serial serialVersionUID`.
- Fields of non-serializable types are `transient`.

### 5.7 Resources and text

- **Classpath only.** Every image and text resource loads from the
  classpath. The 2012 code loaded `./icons/...` relative to the working
  directory, which broke as soon as the program ran from anywhere else,
  and on Linux, where file names are case-sensitive.
- **Translatable text.** All user-facing text is in
  `messages.properties`, ready for translation. Numbers passed to
  `MessageFormat` are pre-converted with `String.valueOf`, so a limit of
  1000 isn't shown as "1,000".

### 5.8 Logging

`System.Logger` (JDK 9+) is used throughout: no logging dependency, and it
routes to whatever the host application configures.

---

## 6. Component design notes

### 6.1 `DFrame`

**Builder instead of telescoping constructors.** 2012 had nine
constructors with seven positional parameters. Worse, their enum parameter
types were `private`, so those constructors couldn't be called from outside
the class at all. The builder's options are all optional, named, and in any
order.

**Close-action ownership.** The 2012 `setCloseBehaviour` removed **every**
window listener before installing its own, silently breaking other code's
listeners. Now `DFrame` keeps a reference to the one `ConfirmCloser` it
installed and removes only that. A regression test pins this.

**Window state is read live.** `getWindowState()` maps
`getExtendedState()` through `WindowState.fromFrameState` rather than
caching what was last set, which went stale as soon as the user maximised.
Minimised outranks maximised in the mapping.

**Theme-drawn title bars follow the theme.** Theme-drawn decorations
require `setUndecorated(true)` plus a root-pane decoration style, but only
some look and feels can draw them. Switching to GTK+ would leave a frame
with no title bar at all.

- **Detecting the switch:** every theme switch calls `updateUI` on every
  root pane, so `DFrame` overrides `createRootPane()` with a `JRootPane`
  whose `updateUI` schedules `syncDecorations()`.
- **Swapping title bars:** that method compares what is wanted (`lafDecorated &&
  getSupportsWindowDecorations()`) with what is installed, and if they
  differ it disposes, toggles, and re-shows the frame, keeping its extended
  state.
- **Windows:** FlatLaf themes the system's own title bar there, and marks the
  root pane itself. So the frame remembers whether *it* handed over the title
  bar, rather than going by that mark. It used to clear the mark, which lost
  the theme and closed and reopened the window. The first build on Windows
  caught it.
- **Why it's deferred:** with `invokeLater`, because the first `updateUI`
  call happens inside `JFrame`'s constructor, before `DFrame`'s fields
  exist.
- **Other people's choices:** going by what the frame itself did also means
  an undecorated splash screen that never asked for theme decorations is
  left alone.

**Icons.**
- The application-wide default is a static `volatile` list, matching the
  2012 `setDefaultIconString` behaviour.
- `setIcon(Icon)` converts arbitrary icons by painting them into a
  `BufferedImage`. `ImageIcon`s pass their image through unchanged.

### 6.2 `WindowMemory`

- **Storage:** `java.util.prefs.Preferences` under
  `com/dframework/windows/<id>`. It's per user and needs no file
  management.
- **Write policy:**
  - Moves and resizes restart a 400 ms debounce timer.
  - State changes save via the same timer.
  - `windowClosing` and `windowClosed` save immediately and call
    `flush()`, because an `EXIT_ON_CLOSE` frame's JVM exits right after
    the closing listeners run.
- **Normal versus maximised bounds:** while a frame is maximised, its
  `getBounds()` is the whole screen. We record the bounds from the last
  move or resize made in `NORMAL` state, and save those instead, so a
  maximised window reopened and then un-maximised returns to the right
  size.
- **Restore validation:** saved bounds must overlap some connected
  screen's bounds by at least 120×60 pixels. Otherwise they're ignored and
  the frame keeps its default placement. This protects against unplugged
  monitors and changed resolutions.
- **Never minimised:** `ICONIFIED` is stripped on both save and restore.
- **Builder precedence:** remembered bounds override `bounds`, `size` and
  `windowState`. Remembering the user's choice wins over the programmer's
  default.

### 6.3 `DTheme` and `ThemeManager`

**The JPMS trap.** The JDK's platform look and feels (GTK+, Motif, Windows,
Aqua) live in packages that the `java.desktop` module doesn't export.
`Class.forName(...).getDeclaredConstructor().newInstance()` fails with
`IllegalAccessException`. The first version of `isAvailable()` therefore
reported GTK+ and System as unavailable on a GTK desktop. The fix:

1. **Install by class name:** `UIManager.setLookAndFeel(String)`, which
   loads from inside `java.desktop` and is allowed.
2. **Availability:**
   1. If the class appears in `UIManager.getInstalledLookAndFeels()`, it's
      available (the JDK only lists what it supports).
   2. Otherwise, instantiate it reflectively and ask
      `isSupportedLookAndFeel()`. This covers FlatLaf and Kunststoff on
      the classpath.

**Metal themes.** `METAL` and `OCEAN` share a class and differ only in
`MetalLookAndFeel.setCurrentTheme(...)`, which `DTheme.prepare()` applies
before installation.

**Restyling.** After installation, every window from `Window.getWindows()`
gets `SwingUtilities.updateComponentTreeUI`, then listeners are notified on
the EDT.

**Why an enum.** The set of supported look and feels is closed and known.
An enum gives exhaustive switches, `values()` for menus and a stable
identity, which outweighs the inflexibility. Arbitrary look and feels can
still be installed with plain `UIManager`.

### 6.4 `ConfirmCloser`

**Merging.** `QCloser` (exit) and `DCloser` (dispose) were 90% duplicate
code. One class now takes a `Runnable onConfirm`, with factories for the
two common cases.

**The `Prompt` seam.** This is the functional interface that shows the
question. The default is a Yes/No `JOptionPane`; tests inject a lambda.
This is what replaced the Robot-driven 2012 tests (P6).

**Icon default changed.** 2012 defaulted to DFramework's GIF icon. Now
`null` means "the theme's icon". That also means the closer automatically
picks up `MessageIcons.ANIMATED` when it's on, with no special-casing.

### 6.5 `MessageIcons` and the GIF restoration

- **Mechanism:** see [§5.2](#52-global-state-lives-in-uimanager-developer-defaults).
- **Mapping:** the four `MessageType`s map to the classic GIFs: QUESTION,
  INFO, POINT (the stop sign) and dangerCLR.
- **`Style.SPECTRUM`:** the flat `info`, `warning`, `error` and `help` icons
  at 32 pixels. A theme listener reinstalls them after every theme change,
  because the light and dark versions differ; the GIFs never needed that.
- **Animation:** it works because `JOptionPane` shows its icon in a
  `JLabel`, which repaints itself as each animated GIF frame arrives.

**The `#D6D3CE` matte.** `INFO.GIF` and `POINT.GIF` (2001) used "do not
dispose" frames, with opaque filler in the Windows 2000 dialog colour
`#D6D3CE` to paint over the previous frame. On any other background, and
glaringly on dark themes, grey boxes flashed every rotation. The
library's copies were re-encoded:

1. Replay the frames on a canvas according to their disposal methods.
2. Make pixels of the matte colour transparent.
3. Write full-size frames, "restore to background", with the original
   per-frame delays and an infinite loop.

The untouched originals remain in Master Studio's icon folder.

### 6.6 `DTextField`, `InputFilter`, `Validator`

**Two concepts, deliberately separate.**

| | `InputFilter` | `Validator` |
|---|---|---|
| Question | *May this edit happen?* | *Is the current text acceptable?* |
| Sees | the **proposed** text after the edit | the current text |
| Failure | edit rejected, beep | red outline and tooltip |
| Must accept | every partly-typed state | only finished values |

A filter can't enforce "0 to 130", because "2" and "20" are on the way to
"200". A validator can't stop letters reaching a number field. We
initially shipped only validators, and the owner reported fields
"permitting more than they should". That's how the distinction became
explicit.

**Paste cleaning.** A paste is all or nothing, so one stray character
rejects the whole of it. The owner found a commit id that wouldn't paste
into the Git Browser: the copy carried a trailing newline, and the object
filter refuses control characters. JTextField's own newline handling
doesn't help. `PlainDocument` turns newlines into spaces only in
`insertString`, and a paste arrives through `replace`. So before the filter
sees it, any insertion longer than one character goes through the paste
cleaner. The default, `firstValue`, takes the first non-blank line, then the
first non-blank tab-separated cell, then trims the result.
- **When it acts:** only on text containing a line break or tab. Typed
  characters and ordinary `setText` calls are untouched, so a typed space,
  or a value with spaces at its ends, stays as entered.
- **Where:** it's on the library field rather than the Git Browser, so DNS
  Dig and every other filtered field get it too.

**Filter mechanics.**
- **Hook:** a `DocumentFilter` on the field's `AbstractDocument`.
  `insertString` and `remove` both route through `replace`, which builds
  the proposed text and asks the filter, so one check covers typing,
  pasting, dropping, `replaceSelection` and `setText`.
- **Whole pastes:** a paste containing any rejected character is refused
  whole, which is easier to predict than silently stripping characters.
- **Rejection feedback:** uses `LookAndFeel.provideErrorFeedback`, so the
  theme decides how to signal it (usually a beep).
- **Replaced documents:** `setDocument` is overridden to move both the
  document listener and the filter. It's guarded because `JTextField`'s
  constructor calls it before the subclass's fields exist.

**Validation display: the "touched" model.** Errors stay hidden until the
field has lost focus once (or `validateInput()` is called), then update
live. A blank form full of red "required" outlines is hostile.

- **Error outline:** FlatLaf draws it via the `JComponent.outline` client
  property. Other themes get one drawn by DFramework in **`paintBorder`**.
  The first attempt drew it in `paintComponent`, and older look and feels
  such as Kunststoff then painted their border over it.
- **Tooltip:** the error message is returned from
  `getToolTipText(MouseEvent)`, with the field registered with
  `ToolTipManager`, so the developer's own tooltip comes back once the
  error clears.

**Validator correctness fixes** (each pinned by a test):

| Bug | Cause | Fix |
|---|---|---|
| `integer()` accepted `+42` and `٤٢` | `Long.parseLong` accepts a plus sign and **any Unicode digit** | ASCII regex `-?[0-9]+` |
| 20-digit age said "not a number" | `long` overflow | range check via `BigInteger` |
| `email()` accepted `a@b..com`, `.a@b.com`, `a@b.com.`, `a@-b.com`, `a@b.c` | `[^@\s]+@[^@\s]+\.[^@\s]+` is far too loose | dot-atom local part; hyphen-safe labels; letters-only top-level domain of 2+ |

The email rule is deliberately *practical*, not full RFC 5322. Quoted local
parts are rejected; real users don't type them.

**Optional by default.** Every built-in validator except `required()`
passes empty text, via a private `optional()` wrapper. Optionality composes
naturally: `required().and(email())`.

**Interface hygiene.** `Validator` is an interface, and interface fields
are implicitly `public static final`. A helper `Pattern` was nearly
exposed as public API, so patterns are compiled inside the factory
methods instead.

### 6.7 `FocusHighlighter`

**Restore across theme changes.** The highlighter saves the component's
colours when focus arrives. If the theme changes while the field is
focused, those saved colours belong to the old theme. On restore:

- **Saved background was the theme's own** (`UIResource`) and the look
  and feel has since changed: set both colours to `null`, then call
  `updateUI()` so the new theme reinstalls its own.
- **Otherwise:** put the saved colours back as they were.

**Temporary focus loss is ignored.** Opening a menu or popup causes
temporary focus loss; un-highlighting would make the field flicker.

**Global mode.**
- **How:** listens to `KeyboardFocusManager`'s `permanentFocusOwner`
  property. A single highlighter instance follows the focus around.
- **What it covers:** editable `JTextComponent`s only.
- **Exclusions:** `DTextField`s (which manage their own highlight) and
  anything with the opt-out client property.

**Defaults.** `#FFFF99`, the 2007 yellow, softened slightly. Read-only and
disabled components are skipped.

### 6.8 `DTable`

**Filtering uses the sorter.** `DTable` installs a `RowFilter` on the
`DefaultRowSorter`, so sorting and filtering compose and selection indices
convert correctly. Matching uses `Entry.getStringValue`, which respects any
`TableStringConverter`, rather than calling `toString()` on raw values.

**The filter is re-applied when the sorter is replaced.** `setModel` and
`setRowSorter` both create a fresh sorter when auto-create is on, losing
the filter. Both are overridden to re-apply it, guarded against running
during `JTable`'s constructor.

**Filter grammar** (`com.dframework.core.table.TableFilter`, shared by both toolkits and unit-tested):

```
query  := token*
token  := ['-'] [column ':'] ( '"' phrase '"'? | word )
```

- All terms are combined with AND.
- `-` negates a term.
- **Column names:** an exact name match (ignoring case) wins, then the
  first column whose name starts with the prefix.
- **Unknown prefixes:** the token reverts to plain text, colon included,
  so `10:30` and URLs still work.
- **Unterminated quotes:** take the rest of the query, which suits typing
  in progress.

**The sticky-renderer bug.**
`DefaultTableCellRenderer.setBackground` doesn't just colour the current
cell. It stores the colour as the renderer's *unselected background* for
**every later cell**. The first striping implementation therefore striped
every row after the first odd one. The fix:

- **Reset before each cell:** remember which `DefaultTableCellRenderer` we
  striped, and `setBackground(null)` it before preparing the next cell.
- **Respect existing colours:** only stripe when the prepared component's
  background still equals the table's. Custom-coloured renderers, and
  themes that stripe tables themselves via `Table.alternateRowColor`,
  are left alone.

**Highlighting.**
- **Rendering:** matches are wrapped in HTML (with `<` `>` `&` escaped)
  inside `<nobr>`. The highlight colour is `#FFE873` on light themes and
  `#806A00` on dark.
- **Selected rows:** these use bold and underline instead of a
  background, so the highlight doesn't fight the selection colour.
- **Scope:** column-scoped terms highlight only their own column.
  Negated terms never highlight.
- **Skipped cells:** cells already containing HTML are left alone.

**`packColumns`** samples at most 500 rows, which bounds the cost on big
models.

**The JavaFX twin: `DTableView`** (`com.dframework.fx.table`).
- **Pipeline:** the source list feeds a `FilteredList`, which feeds a
  `SortedList` whose comparator is bound to the table's. That's the
  pattern JavaFX's sort policy expects, so header sorting works on
  filtered rows. `setItems` would bypass the filter, so rows go in
  `getSourceItems()`. `setSourceItems` rebuilds the chain and keeps the
  filter and sort order.
- **Columns by position:** terms index the *leaf* columns in declaration
  order, nested columns flattened, and cells are read with
  `TableColumn.getCellData(row)`. That avoids a parallel "model" of
  strings, at the cost of searching `toString()` rather than what a custom
  cell displays.
- **Shared highlighting:** `TableFilter.highlights(terms, column, text)`
  returns merged spans, and both tables now use it. Swing turns the spans
  into HTML; JavaFX into a row of `Label`s, the matches styled with the
  same `#FFE873` / `#806A00`. Only columns still on
  `TableColumn.DEFAULT_CELL_FACTORY` are switched to the highlighting
  cell, because a custom cell factory is the application's own.
- **Theme changes:** the marks' colours are chosen when a cell is drawn,
  so the table listens to `FxThemeManager` and refreshes. It listens only
  while it is in a scene, so a discarded table isn't kept alive by the
  static listener list.
- **Striping:** AtlantaFX stripes only with the `striped` style class,
  while Modena and Caspian always stripe. The table carries `striped`
  or `unstriped`, and DFramework's stylesheet turns Modena's stripes off
  for `unstriped`.
- **`packColumns`** measures with a `Text` node in the font of a rendered
  cell. Before the first layout there is no cell, and the default font
  differs from the theme's (it cut Cupertino's dates short), so the call
  waits and is replayed from `layoutChildren`.
- **`setMinWidth(0)`:** packed columns would otherwise raise the table's
  minimum width, and a `BorderPane` honours minimums, pushing the pane
  wider than its window.

**`DTablePane`** is the JavaFX `DTablePanel`: a `DSearchField`, a
"12 of 300 rows" label bound to the count properties, and
<kbd>Shortcut+F</kbd> caught by an event filter on the pane.

### 6.9 `DSearchField`

- **Debounce:** a single-shot `Timer`, 150 ms by default.
  - Clearing the box fires immediately, because clearing should feel
    instant.
  - Enter fires immediately.
  - Duplicate values are suppressed.
- **<kbd>Esc</kbd> clears the box.** The clear action's `accept()` returns
  `false` when the box is already empty, so the keystroke passes up to a
  dialog's cancel or the palette's close instead of being swallowed.

**The JavaFX twin** has the same debounce (a `PauseTransition`), Enter,
clearing and <kbd>Esc</kbd> rules; the key filter consumes <kbd>Esc</kbd>
only when there is text to clear. It extends plain `TextField`, not
AtlantaFX's `CustomTextField`, because AtlantaFX is an implementation
dependency of `dframework-fx` and must not appear in its API. Its own
small skin extends `TextFieldSkin` to place the magnifier and clear
icons (SVG paths, so no font is needed). The skin overrides
`computeMinWidth`: `SkinBase` would otherwise report the right edge of
the clear icon, which sits at the field's current width. The field could
then grow but never shrink, and it held the Calls page wider than its
window.

### 6.10 `DOutlookBar`

**Layout.** A `BorderLayout`:

- **Top:** a vertical stack of headers, up to and including the open group.
- **Centre:** a `CardLayout` holding one scrollable item list per group.
- **Bottom:** a vertical stack of the remaining headers.

Opening a group re-partitions the headers. That's simpler and more robust
than a custom layout manager.

**Items.**
- **Component:** each item is a `JToggleButton` in a shared `ButtonGroup`,
  so selection, keyboard and accessibility come for free. The content area
  isn't filled; hover, selected and pressed states are painted as rounded
  overlays in the caption colour at increasing opacity (30, 60, 90).
- **Captions:** use HTML so `\n` can break them over lines. The plain text
  is kept as the accessible name.
- **Scrolling:** the item list implements `Scrollable`, tracking the
  viewport width, so it never scrolls sideways.

**Scrolling.** Overflowing groups always scrolled, but the first version's
scroll bar was easy to miss. FlatLaf draws a thin, pale bar that nearly
vanished against the bar's background, and `JScrollPane` leaves the
scroll bar out of its preferred width unless the bar is forced on, so the
item column was squeezed when it appeared. Now:

- Each group's scroll pane (`ItemScroller`) adds the scroll bar's width to
  its preferred width, so the bar's width is stable.
- The scroll bar shows arrow buttons and is a little wider (FlatLaf client
  properties).
- On a custom content background, its track and thumb are shades of that
  background.
- A focus listener on each item calls `scrollRectToVisible`, so Tab brings
  hidden items into view.

**Colours.** `null` means "derive from the theme", computed when painting,
so theme changes need no listener. The classic palette, `#ACA899` content,
`#ECE9D8` headers and white captions, was colour-picked from the 2005
Tracker 2 screenshots: Windows XP's "control dark" and "button face".

**The JavaFX twin** (`com.dframework.fx.nav.DOutlookBar`).
- **Structure:** a `BorderPane` with the headers before the open group in
  a `VBox` at the top and the rest at the bottom. Every group's
  `ScrollPane` sits in one `StackPane`, and only the open one is visible.
- **Items aren't buttons.** Each is a focusable `VBox` (icon and wrapped
  caption) with a `:selected` pseudo-class, an accessible role of toggle
  button, and Enter or Space to select. Themed toggle buttons would bring
  each theme's own pressed and selected colours, which fight the bar's
  background. The bar has the same rules in every theme: semi-transparent
  grey for hover and focus (16%) and for the selection (32%), over a 10%
  grey content area. Grey overlays read on light and dark themes alike.
- **Not `-fx-background`.** The scroll panes are made transparent with
  `-fx-background-color` only. They once set `-fx-background: transparent`
  as well, but Modena and Caspian pick label colours from `-fx-background`,
  and a transparent one counts as dark, so the captions came out
  near-white on the light bar. `DOutlookBarTest` checks the caption colour
  under Modena.
- **Custom colours** are inline styles. An item foreground also sets the
  looked-up colours `-d-highlight` and `-d-selected` on each item, as the
  caption colour at 18% and 32%, so the classic khaki gets white
  highlights, as in Swing. With no custom colours, the inline styles are
  cleared and DFramework's stylesheet takes over, so theme changes need no
  listener.
- **Scrolling** to a selected or focused item computes the `ScrollPane`'s
  `vvalue` from the item's bounds, since JavaFX has no
  `scrollRectToVisible`.
- **Width:** 140 pixels by default (90 at least), wide enough for a
  two-word group name such as *Knowledge Base*; it was 120, which cut that
  one to *Knowledge …*. Each header's tooltip has its whole name, for a
  narrower bar or a longer name.
- **Plugins:** `FxPluginHost.addToOutlookBar` mounts each plugin into the
  group named by its `category()`, with its `iconUrl()` as the icon, like
  the Swing host. `DCommandPalette.addOutlookBar` gives every item a
  "Go to" command.

### 6.11 `DBreadcrumbBar`

**Custom `doLayout`.** No standard layout manager can fold middle
children, so the bar positions them itself:

1. Measure the full path.
2. While it doesn't fit, hide crumbs 1, 2, 3… (never the first or last),
   accounting for the "…" button that appears.
3. Hidden crumbs get zero-size bounds rather than `setVisible(false)`.
   Changing visibility inside `doLayout` would invalidate the layout and
   loop.
4. The last crumb may shrink, and Swing clips its text with "...".

`getMinimumSize` reports first + "…" + last, so parent layouts are allowed
to shrink the bar and let it fold.

**Path semantics.**
- **Immutable records:** crumbs are records and the path is copied on
  every change. `PATH_PROPERTY` events carry immutable old and new lists.
- **Click order:** clicking trims the path *before* notifying listeners,
  so listeners see the final state.
- **Using `Crumb.value`:** it's opaque by design, and holds whatever the
  application navigates by. Master Studio uses Outlook bar items.

**Folding is shared.** `BreadcrumbFolding` (`com.dframework.core.nav`)
holds the rule: hide crumbs 1, 2, 3… until the rest fits, keeping the first
and last; a separator follows every crumb but the last, and "…" brings its
own. The Swing bar now asks it how many to hide, and its 7 tests pass
unchanged.

**The JavaFX twin** (`com.dframework.fx.nav.DBreadcrumbBar`) is a `Region`
with its own `layoutChildren`, following the Swing `doLayout`:
- **Folded crumbs** are made invisible rather than given zero bounds.
- **The last crumb** has a minimum width of 0, so it shortens with "…" when
  even first › … › last doesn't fit. `computeMinWidth` reports
  first › … › last, so layouts may shrink the bar and let it fold.
- **Links** are `Hyperlink`s, whose look comes from the theme. A clicked
  link is marked unvisited again, since a crumb is navigation, not a
  visited page.
- **The path** is a `ReadOnlyObjectProperty<List<Crumb>>`, set to a new
  unmodifiable list on every change, in place of Swing's `PATH_PROPERTY`
  event.
- **The "…" menu** is a `ContextMenu` shown below the link.

### 6.12 `DCommandPalette` and `FuzzyMatcher`

**Matching algorithm.** Dynamic programming over (query character *i*,
text position *j*). `score[i][j]` is the best score with query character
*i* matched at text position *j*:

```
here     = MATCH + boundary(j)                     boundary: WORD_START if j starts a word,
                                                   plus TEXT_START if j == 0
consec   = score[i-1][j-1] + MATCH + max(run(i-1,j-1), boundary(j), CONSECUTIVE)
gapped   = max over k ≤ j-2 of score[i-1][k] − (GAP_START + GAP_EXTENSION·(j−k−2)) + here
score    = max(consec, gapped)
```

Constants: `MATCH 1`, `WORD_START 8`, `TEXT_START 4`, `CONSECUTIVE 5`,
`GAP_START 3`, `GAP_EXTENSION 1`, plus a tiny `LEADING_GAP 0.05` per
skipped leading character.

- **Speed:** the gap penalty is linear in *k*, so the maximum over gapped
  predecessors is kept as a running value. Total cost is O(*m·n*) per
  command, not O(*m·n²*).
- **Highlighting:** back-pointers reconstruct the matched positions for
  the bold letters.
- **Word starts:** the start of the text; after any non-alphanumeric
  character; or a capital letter after a lower-case one (camelCase).

**Why the run bonus is inherited** (the fzf technique). The first version
gave each letter its own word-start bonus. That scored "**D**ialogs
**a**nd **R**ocket **K**it" (37.6) above "**Dark**" (26.6) for the query
`dark`, because four word starts beat one word plus three consecutive
letters. Two changes fixed it:

- **Inherited bonus:** letters continuing a run inherit the bonus of the
  run's first letter (`run[i][j]`).
- **Affine gaps:** a gap costs 3 to open plus 1 per extra character,
  instead of a near-free 0.15 per character.

A regression test pins the ranking. A second test pins an
out-of-bounds crash at *j* = 0, which slipped in during that rewrite.

**Ranking.**
1. Score.
2. A small bonus of +3 for the 5 most recently used commands.
3. Shorter text, to break ties.

An empty query lists recent commands first, then everything alphabetically.

**Menu harvesting.** At open time, walk `JMenuBar` → `JMenu` →
`getMenuComponents()` recursively. Visible, enabled leaf items become
commands named by their menu path. Each runs via `doClick()`, which
honours any `Action`, listeners and toggle state. Harvesting at open time
(rather than once at install) keeps the palette correct when menus change.

**Running a command.** The palette closes and restores focus *first*, then
runs the command with `invokeLater`. Commands that open dialogs therefore
get focus properly, and the palette is never left open behind a modal
dialog.

**Keyboard.**
- **Opening:** each shortcut (by default Ctrl+Shift+P and F1, VS Code's pair)
  is bound `WHEN_IN_FOCUSED_WINDOW` on the root pane, toggling open and
  closed. Each has its own action. F1 was added after a user found
  Ctrl+Shift+P did nothing on their GNOME desktop, although simulated
  keystrokes worked; a second key gives a reliable fallback.
- **Stepping aside for menus:** before running a key binding, Swing calls
  `action.accept(sender)` (`SwingUtilities.notifyAction`). If it returns
  false, the key isn't consumed, and `KeyboardManager` offers it to the menu
  bar next. Each toggle action declines when an enabled, visible menu item
  has the same accelerator, so an application's F1 *Help* keeps working.
  While the palette is open, every shortcut accepts, so any of them closes it.
- **Focus on close (a bug found with real keystrokes).** `close()` used to
  remove the overlay first, while its search box still had the keyboard
  focus, then focus the bare window. Done in the middle of a key event,
  that left focus in a state where the *next keyboard-triggered* open
  couldn't focus the search box: typing went nowhere, and the shortcut
  couldn't close the palette again. Opening from code was unaffected, which
  is why API-level tests missed it. Now:
  - `close()` hands focus back *before* removing the overlay, and only to a
    real component: the one focused before, or the content pane. Never a
    `Window`.
  - `open()` also repeats its focus request with `invokeLater`, after the
    opening key press has finished being handled.

  Robot-driven checks covered close-then-reopen via F1, via Ctrl+Shift+P and
  from code, with focus starting in each component type. These need a real
  display and focus, so they were run by hand rather than added to the
  headless test suite.
- **Inside the palette:** navigation keys are bound on the search field.
  The list isn't focusable, so typing always reaches the search box.

**`Command` is a record.** It's immutable and has value equality, and
`checked` is a `Boolean` so that `null` can mean "not a toggle".

**Ranking lives in core.** `CommandSearch<C>` (`com.dframework.core.command`)
holds the recent list and the ranking: recent first for a blank query,
otherwise `FuzzyMatcher`'s score plus a bonus of 3 for recent commands, ties
to the shorter text. Commands are keyed by their search text, so ones
rebuilt each time the palette opens (menu items, sources) still count as
recent. The Swing palette now delegates to it, and its 12 tests pass
unchanged.

**The JavaFX twin** (`com.dframework.fx.command.DCommandPalette`):
- **Keys:** an event filter on the `Window`, so it sees a key before any
  control or scene accelerator. Shortcuts are `KeyCombination`s with
  `SHORTCUT_DOWN`, which is Cmd on a Mac. Stepping aside for a menu
  accelerator compares against the harvested menu items' accelerators,
  because a window filter runs before the scene's accelerators would.
- **Overlay:** a `Popup` covering the window's content, rather than a layer
  inside the scene, so DFramework never has to wrap the application's root.
  It follows the window when it moves or resizes. Key events reach the
  popup's search field through JavaFX's event redirection from the owner
  window. A real Ctrl+Shift+P, typing and Enter were checked in Master Studio.
- **Card styling:** the card carries the `context-menu` style class.
  Every theme, AtlantaFX, Modena and Caspian alike, styles that for
  floating surfaces, so the palette matches the theme with no colours of
  its own.
- **Menu bar:** found with `lookupAll(".menu-bar")` on the scene's root.
  Check and radio items report `checked`; an `ImageView` graphic becomes the
  icon.
- **Closing:** all tidying (listeners, focus back to where it was) is in
  the popup's `onHidden`, so it happens however the popup is closed.
- **Plugin commands** come from `FxPluginHost.getCommands()`, read each time
  the palette opens. A plugin registers them when it starts, on first show,
  so they appear after its screen has been visited.
- **Check and radio items:** `MenuItem.fire()` only runs the action. In
  JavaFX the menu's skin is what ticks a `CheckMenuItem` or selects a
  `RadioMenuItem` when it is clicked, so the palette does that itself
  before firing. Without it, "Classic Outlook Bar" ran with the box still
  unticked and did nothing.

### 6.13 `DToast`

**Stacking.**
- **Per window:** one `Stack` per layered pane, found via a client
  property.
- **Order:** the newest toast sits nearest the corner.
- **Width:** toasts sharing a corner all use the widest one's preferred
  width. The first version sized each toast to its own text, which left a
  ragged edge.

**Timing.**
- **Ticks:** a `Timer` per toast ticks every 16 ms while fading and every
  100 ms otherwise.
- **Repaints:** layout and repaint happen only while fading, plus once
  after the fade-in completes. An early draft repainted the whole window at
  60 fps for the toast's entire lifetime.
- **Sticky toasts:** these stop their timer once fully shown.

**Pausing on hover.** Each tick polls `MouseInfo.getPointerInfo()` against
the toast's bounds. Mouse listeners would generate enter and exit flicker
between the toast's child components, and the toast would also miss
pointer positions over its own buttons.

**Fading.**
- **Alpha:** `paint()` applies an `AlphaComposite` before painting the
  panel and its children. Because the toast isn't opaque, repaints of its
  children start from an ancestor and pass through our `paint`, so they
  fade too.
- **Movement:** the toast slides 14 px while fading.
- **Turning it off:** `DToast.setAnimated(false)` disables both, for
  reduced-motion users and for deterministic tests.

**The JavaFX twin** (`com.dframework.fx.notify.DToast`) has the same types,
builder (title, duration, sticky, an action) and behaviour: toasts stack,
pause while the mouse is over them and close on click. Each toast is a
`Popup` owned by the window, so it floats above any scene without
DFramework having to wrap the application's root. The popups follow the
window when it moves or is resized, and close with it. A popup window is
larger than the toast, to make room for its shadow, so toasts are anchored
by their own bottom-right corner (`AnchorLocation.CONTENT_BOTTOM_RIGHT`),
not by the window's. They use fixed light or dark colours, picked from the
current theme, so they read the same in AtlantaFX, Modena and Caspian.

**Text and icons.**
- **Icons:** drawn as vector shapes (circle, triangle, tick, cross) in
  the type's accent colour, so they stay sharp at any scale.
- **Long text:** HTML with a 300 px width is used only when the text needs
  wrapping, so short toasts stay compact.
- **Safety:** all user text is escaped.

### 6.14 `DToggleSwitch`

- **Why extend `JToggleButton`:** the button UI still supplies the event
  handling (mouse and Space) and the accessibility role. We override only
  painting and sizing.
- **Sizing:** follows the font. Track height is `max(16, 1.1 × font
  height)`; width is 1.8 × the height.
- **Animation:** a 140 ms ease-out (`1 − (1 − t)²`), started from an item
  listener. If the switch isn't showing, it snaps instead of animating,
  so a theme sync or test sees the final state at once.
- **Colours:** the off track is a 35% blend of the foreground into the
  parent's background, and the on track is the accent colour.
- **Disabled:** shown by blending towards the background rather than
  greying.

**ActionListener versus ItemListener.** `setSelected` fires item events but
not action events. Master Studio's dark-mode switch uses an `ActionListener` to
apply themes and a theme listener to sync its state. With an
`ItemListener`, syncing would re-apply a theme and loop (or turn Darcula
into FlatLaf Dark).

**The JavaFX twin** (`com.dframework.fx.button.DToggleSwitch`).
- **A `ToggleButton` with its own skin.** In JavaFX, a button's behaviour
  (mouse and keys) lives in its skin, so `DToggleSwitchSkin` handles them
  itself: press arms, a release inside fires, and Space fires on release.
  `fire()` still does the toggling, so toggle groups and `onAction` work
  as usual.
- **No `toggle-button` style class.** The switch carries only
  `d-toggle-switch`, so no theme paints a button behind it. The text is a
  real `Label`, which takes each theme's label colour.
- **The accent comes from `FxTheme.accent()`.** AtlantaFX themes define
  `-color-accent-emphasis`, while Modena and Caspian define `-fx-accent`.
  No colour name is shared, so CSS can't pick the accent in every theme,
  and each `FxTheme` records its own. The off track is a grey overlay
  (black at 26% on light themes, white at 30% on dark ones). The skin
  repaints on theme changes while it's in a scene.
- **Sizing and motion** follow Swing: track height `max(16, 1.35 × font
  size)`, width 1.8 × the height, and a 140 ms ease-out slide only when
  the window is showing, so tests and theme syncs see the final state.
- **Why not AtlantaFX's `ToggleSwitch`:** it draws only in AtlantaFX
  themes; under Modena only its label showed. DNS Dig, Time in Java's
  presenter mode and Master Studio's Dark mode now use DFramework's, and
  `dframework-dig-fx` and Master Studio no longer depend on AtlantaFX.

### 6.15 `DBusyPanel`

**`JLayer` is `final`**, which we found out at compile time. `DBusyPanel`
is therefore a `JPanel` holding a `JLayer` with a private `LayerUI`.

**Blocking input.**
- **Swallowing events:** the layer's event mask covers mouse, motion,
  wheel and key events. `eventDispatched` consumes every input event while
  the overlay is visible.
- **Esc for the whole window:** while cancellable work shows, a
  `KeyEventDispatcher` catches <kbd>Esc</kbd> anywhere in the panel's
  window. It used to be caught only inside the layer, so it did nothing
  while focus was still on the button that started the work, which is the
  usual case. The JavaFX visual check found this, and a test now pins it.
- **Removing focus:** when the overlay appears, focus is moved off any
  descendant of the wrapped component, so typing can't land in a blocked
  field.
- **Verified for real:** the end-to-end run in [§7](#7-testing-strategy)
  confirmed that a click was swallowed while busy and worked afterwards.

**Timing.**
- **Show delay:** 200 ms by default, so quick jobs never flash.
- **Nesting:** a depth counter means overlapping `start`s need matching
  `stop`s.

**`run()`.**
- **Background work:** a `SwingWorker`.
- **Results:** `done()` stops the overlay *then* calls the success or
  failure handler, so handlers see an unblocked UI.
- **Cancellation:** cancelling (Esc → `cancel(true)`) produces a
  `CancellationException`, which is deliberately silent.

**The JavaFX twin** (`com.dframework.fx.busy.DBusyPane`).
- **A `StackPane`:** the content, with an overlay pane on top that is
  hidden until the show delay (a `PauseTransition`) has passed. A
  `FadeTransition` brings it in over 160 ms.
- **Mouse and scroll:** the overlay covers the content and consumes them.
- **Keys:** an event filter on the pane consumes every key aimed inside it.
  <kbd>Esc</kbd> is caught by a filter on the scene, for the same reason as
  in Swing.
- **Focus:** while blocking, a listener on the scene's focus owner moves
  focus off the content, however it arrived: a click before the overlay
  showed, Tab from outside, or code. The move is deferred with
  `runLater`, because changing focus from inside a focus change confuses
  the scene.
- **Indicator:** JavaFX's own `ProgressIndicator`, which already draws a
  spinner and a percentage ring in each theme's accent.
- **Colours from CSS, light or dark:** Modena and AtlantaFX name their
  colours differently, so no looked-up colour works in both. The overlay
  gets a `:dark` pseudo-class from `FxTheme.isDark()`, and the stylesheet
  sets the dim and the card for each.
- **`run`:** a `javafx.concurrent.Task` on a daemon thread. The handlers
  are added with `addEventHandler`, not `setOnSucceeded`, so callers can
  still set their own on the returned task. The work type is `Work`, not
  `Task`, to avoid the clash.

**A recursion pitfall.** The `Progress` adapter is an anonymous class
inside an anonymous `SwingWorker`. Inside it, a bare `isCancelled()`
resolves to the adapter's *own* `isCancelled` and calls itself forever.
It now calls a helper method on the worker. The bug was caught in review
before it shipped; the comment in the code is there to stop it coming
back.

**Painting.**
- **Dimming:** the wrapped component is covered with its background
  colour at 170/255 opacity.
- **Card:** a rounded card holds the indicator, the message and the
  cancel hint, fading in over 160 ms.
- **Indicators:** 12 spokes fading behind a rotating head when progress
  is unknown, or a ring sweeping 3.6° per percent with the number inside.

### 6.16 `DCollapsiblePane`

- **The header is a real `JButton`.** That gives keyboard operation and
  focus for free. Its accessible description says "Expanded" or
  "Collapsed", and the ▾ / ▸ arrow is part of the button text rather than a
  separate icon, so it follows the theme's font and colour.
- **Hiding:** collapsing just hides the content component, then
  revalidates.
- **Remembering:** `rememberState(node, key)` restores first, then starts
  saving, so restoring doesn't write back the value it has just read.
- **`splitBelow`:** the plugins first put "Under the hood" in
  `BorderLayout.SOUTH`. That gives it its full preferred height, and in an
  ordinary-sized window the results got about 76 pixels. A `JSplitPane`
  lets the user drag the divider. `fitDetails` places the divider so the
  section gets its preferred height, capped at a third of the split. The cap
  is a third, not a half, because the split's upper half also holds the
  form, so half the split left the output area itself too small. The divider
  is placed again on every resize, because a resize weight of 1.0 alone
  takes all of a shrink from the main content, and when the section opens
  or closes. A drag lasts until the next resize. That's simpler than
  telling the user's drags apart from layout changes.

**The JavaFX twin** (`com.dframework.fx.layout.DCollapsiblePane`).
- **A `TitledPane`,** rather than a header button of our own. JavaFX's
  titled pane already folds, takes the keyboard, reports its state to screen
  readers and is drawn by every theme. A hand-made header would have had to
  match AtlantaFX, Modena and Caspian.
- **What it adds** is what the plugins each wrote by hand before: saving the
  open state (`rememberState`, which restores before it starts saving, as in
  Swing), a tooltip saying what a click will do, and `splitBelow`.
- **The tooltip goes on the header only.** `setTooltip` on a titled pane
  would also pop up over its content. The skin's title node is found among
  the pane's own children, not with `lookup(".title")`, which could match a
  titled pane inside the content.
- **`splitBelow`** calls `Splits.detailsBelow` with a third, Swing's share.
  The plugins keep their own shares (0.3, or 0.4 for DNS Dig) through
  `Splits`.

### 6.17 `AuditLog`

**Format.** One JSON object per line ("JSON Lines").
- **Easy to work with:** it appends safely, survives a crash mid-write with
  at most one damaged line, and works with `grep` and `jq`.
- **Values are always strings:** details are converted with `String.valueOf`,
  so the format never depends on how a number happens to be represented.
- **No library:** fields are written in insertion order by a small escaper
  that handles quotes, backslashes and control characters.

**Writing.**
- **Per entry:** each entry opens the file, appends and closes it, under a
  lock. That's simple and robust, and fast enough for user-driven actions.
  It isn't intended for high-volume logging.
- **Permissions:** new files are created `rw-------` where the file system
  supports POSIX permissions, because commands can contain sensitive
  information.
- **On failure:** if writing fails, the first error is logged once, entries
  are still kept in memory, and the call returns normally. **Auditing must
  never break the action being audited.**

**In memory.** The last 500 entries are kept in memory (`recent()`), and
listeners are called on the recording thread. That's how DNS Dig's history
table updates live: it marshals onto the EDT itself.

### 6.18 The plugin framework

**Discovery: `java.util.ServiceLoader`.** It's the JDK's standard plugin
mechanism. A jar declares implementations in
`META-INF/services/com.dframework.swing.plugin.DPlugin`, and hosts find them
with no configuration and no dependency on the plugin. That's the modern
equivalent of registering an ActiveX control.

- **One bad plugin can't stop the rest.** `discover()` iterates
  `ServiceLoader.stream()` and instantiates each provider inside its own
  `try`, so one broken jar (`ServiceConfigurationError`, a missing class,
  an exception in a constructor) is logged and skipped.
- **Ordering:** the results are sorted by category, then name.
- **Plugins from files.** A `DPluginSource`, found the same way in
  `META-INF/services/com.dframework.swing.plugin.DPluginSource`, gives
  plugins it makes, such as Cartridge Builder's built Cartridges
  ([§6.38](#638-cartridge-builder-dframework-builder-core-dframework-builder-dframework-builder-fx)).
  They're sorted in with the rest, and a source that fails is skipped as a
  plugin is. JavaFX has the same, `FxPluginSource`, which
  `FxPluginHost.discover` and `addInstalled` ask, and whose context's
  `findNewPlugins()` looks again.

**Lazy start-up.**
- **When:** `DPluginPane` creates the plugin's view on the first
  `SHOWING_CHANGED` hierarchy event that leaves it showing, or on an
  explicit `start()`.
- **Why:** a card layout adds every pane at once, so creating views at
  mount time would start every plugin on launch.
- **After start:** the same listener drives `onShow` and `onHide`.

**Containing failures.**
- **On start-up:** `createView` runs inside a `try`. A
  `RuntimeException` or `LinkageError` (a plugin built against a missing
  class, say) is logged, audited as `start-failed`, and replaced by an
  error panel in the plugin's pane.
- **Later on:** exceptions from `onShow`, `onHide` and `dispose` are
  logged and swallowed.

**Context.**
- **What it provides:** `PluginContext` is the plugin's only route to host
  services: audit, settings, palette commands, and the owner component.
  Keeping it small means plugins don't depend on the host's internals.
- **Settings:** each plugin gets `preferences()` under the host's settings
  root, at `<root>/<plugin id>`. That's why ids are validated (no `/`).
- **For tests:** the host constructor accepts the root, so tests can use a
  throwaway node.

**One plugin API, two toolkits.** Everything about a plugin except its
view lives in `dframework-core` (`com.dframework.core.plugin`):
- **`Plugin`** holds identity (`id`, `name`, `description`, `category`,
  `iconUrl`) and lifecycle (`onShow`, `onHide`, `dispose`). Swing's
  `DPlugin` and JavaFX's `FxPlugin` extend it, each adding only
  `createView` for its toolkit. `DPlugin` also keeps `icon()`, defaulting
  to `iconUrl()`, so existing plugins compiled unchanged.
- **Why not one interface with two `createView` methods:** a class whose
  signatures name JavaFX types fails to link in a Swing-only application.
  A plugin offered in both toolkits ships one small class per toolkit
  with the same id, and keeps its logic in shared code.
- **`PluginServices`** is the neutral part of the context (audit,
  settings, AI, `addCommand(category, name, action)`). Each toolkit's
  context extends it with its hosting component.
- **`PluginRuntime<V>`** is the lifecycle described above (lazy start,
  contained failures, show and hide only on change, dispose once, the
  `start`/`start-failed`/`stop` audit records, the failure message). Both
  panes delegate to it, so the two toolkits can't drift apart. A disposed
  plugin is now never started later; before, a never-shown pane could still
  start after `disposeAll()`.
- **`PluginEnvironment`** holds the audit log, settings root and AI
  assistant, and does discovery. It takes a `ServiceLoader` from the
  caller, because under JPMS only a module that declares `uses` may load a
  service, and core can't name either toolkit's plugin type.
- **JavaFX visibility:** JavaFX has no public "showing" property for
  nodes, so `FxPluginPane` counts itself showing when it and its ancestors
  are visible and its window is showing. It listens to its own and its
  parent's `visible`, its scene's window and the window's `showing`, which
  covers swapping panes and `StackPane` cards; `refreshShowing()` covers
  anything else.
- **Commands in JavaFX** collect as `PluginCommand` records in
  `FxPluginHost.getCommands()` until JavaFX has a palette (step 3).

**One plugin opening another.** `PluginServices.open(pluginId, request)`
brings another plugin forward and hands it a `Map<String, String>`;
`canOpen(pluginId)` says whether it can. Port Watch uses it for *Show in
App Manager*.
- **Why a map of strings:** neither plugin needs the other's classes, so
  Port Watch works without App Manager installed and hides the button. A
  typed request would have tied the two jars together. The keys a plugin
  understands are its public interface (App Manager's are
  `AppsInfo.PID_REQUEST` and `PROGRAM_REQUEST`).
- **How:** each host remembers, per plugin id, how to select its Outlook
  bar item. `open` selects it (exactly as a click would, so the
  breadcrumb and the card follow), starts the pane if it hasn't started,
  and calls `PluginRuntime.request`, which passes a copy of the map to
  `Plugin.onRequest`. A plugin that isn't running, has failed, or throws
  answers `false`; the exception is logged, as for the other lifecycle
  calls.
- **Only plugins on a bar:** a pane mounted on its own has nothing to
  bring forward, so `canOpen` says no. The default `PluginServices`
  methods answer `false`, so a host that predates them still compiles.

**The Plugin Manager.** `InstalledPlugins` in core does the work, with no
toolkit: what was found, which are on, their settings. `DPluginManager` and
`FxPluginManager` only show it. It's meant to become the Meta Creator's
management console, which will need the same facts without this screen.
- **Off means stopped.** Turning a plugin off disposes its pane, takes back its
  palette commands and hides its Outlook bar item. The item keeps its place,
  so the bar's order never changes; `getItems()` leaves out hidden ones, so the
  palette and breadcrumbs need no rule of their own.
- **On means a new copy.** A disposed plugin can't start again, so
  `discover` is called for a fresh instance.
- **Where it's saved:** under the plugin's id, as a key beside the plugins'
  own nodes rather than inside one, so a plugin clearing its settings doesn't
  turn itself on.
- **`PluginSetting`** describes a setting: its name, words, what it can be and
  its default. The manager draws a form from them and the applet reader checks
  files against them. Each is saved as text under its own name, which is how
  plugins read them already.
- **`onSettingsChanged`** tells a running plugin, which shows the new value.
  Showing must not save it: OS Commander's tab ignores its own updates.
- **Versions** come from `Implementation-Version` in each jar's manifest, read
  from the file, because `Package` doesn't offer it for a named module.
- **In applets** there's no Plugin Manager: the file decides what's there.

**Applets.** An applet is an application described by a file
([guide §18](USER_GUIDE.md#an-application-from-a-file-applets)). The design
note's [section 1](design/os-commander-and-configuration.md#1-a-configuration-file)
says why.
- **`AppletReader`** is strict, like `OperationReader`: an unknown field, a
  setting nothing uses, or the same plugin and settings twice is an
  `AppletException` with the reason.
- **The file stays in front of `Preferences`.** `ConfiguredPreferences` is a
  `Preferences` that answers from the file if the setting is fixed, then from
  what's saved, then from the file's starting value. A plugin reads its
  settings as it always did and needs no change. Nothing from the file is
  copied into the saved settings, so a new version of the file takes effect
  for everyone who hasn't chosen otherwise.
- **Writing a fixed setting does nothing,** rather than throwing: a plugin
  that doesn't know about applets may write one.
- **Two of the same plugin** are two instances, because an instance is one
  running copy. `PluginEnvironment.pluginsFor` calls `discover` again for each
  repeat. Their settings and `open` go by `id#name`; `open` with the id alone
  finds the first on the bar.
- **An item's `colour`** is an `IconColour`, used wherever the host draws the
  plugin's icon: the bar, the command palette and the pane's header. Classic has
  no colour versions, so it shows the normal icon. So does a missing plugin,
  whose warning sign keeps its meaning.
- **`Plugin.settings`** lets a plugin say what it accepts, and
  `settingProblem` checks a value against that. The default accepts nothing, so a setting meant for a plugin that ignores it is
  reported, not silently useless.
- **`DApplet` and `FxApplet`** build the window. Choices are saved under
  `com/dframework/applets/<applet id>`.
- **Not yet:** opening another window from the bar, which the reader refuses
  as "not possible yet", and signing the file.

**The Meta Creator** builds applet files on screen
([guide](USER_GUIDE.md#the-meta-creator-building-an-applet-on-screen)). The
work is in core, in `com.dframework.core.applet`, with no toolkit:

| Class | What it does |
|---|---|
| `AppletDraft` | An applet being written. Unlike `AppletConfig`, it can be half finished. Each item keeps its own settings, so the same plugin can be there twice. `addAgain` copies an item under a new settings name, and `retitle` keeps a suggested settings name in step with the name on the bar |
| `AppletWriter` | Writes a draft laid out like `disk-doctor.json`, leaving out what's at its usual value. Reading what it writes gives the same `AppletConfig`: the tests try it with Disk Doctor and the guide's sample |
| `AppletCheck` | Every problem, each with the group or item it's about. It has no rules of its own: it writes the draft and reads it back with `AppletReader`, part by part so it doesn't stop at the first, then the whole applet for what's only wrong between parts. Plugins' settings are checked with `PluginEnvironment.settingProblems`, the same as an applet starting |
| `MetaCreatorText` | The screen's words, and small decisions such as turning typed text into a setting's value, shared by `DMetaCreator` and `FxMetaCreator` |
| `TestRun` | Starts a saved file as a separate program: the same Java, the same jars, and Master Studio's main class with `--applet` |

- **`PluginEnvironment.settingProblems`** is new and public. It gives every
  problem with an item's settings rather than throwing at the first, and the
  package-private `check` used when an applet starts now calls it.
- **`InstalledPlugins.plugins()`** gives the plugin objects, on or off, for the
  check to ask. Starting and stopping them stays with the host.
- **`Json.hasComments`** says whether saving over a file would lose comments.
- **Test run is a separate program** because an applet sets the theme and
  icon set for its whole program, and closing an applet ends its program. It
  passes on `user.home`, `java.util.prefs.userRoot` and `prism.order`, so a
  Master Studio started with a throwaway settings folder test-runs with it too. A
  modular program (the JavaFX Master Studio) is started as a module again.
- **Each toolkit lists its own themes.** The Swing library doesn't know
  JavaFX's themes, nor JavaFX Swing's, so the other one is typed. Listing both
  would need the theme names in core.

**Trust.** Plugins run in the host's class loader with the host's
permissions, exactly like ActiveX controls. There's no sandbox, and
documentation says so. Separate class loaders, for unloading plugins or
isolating their dependencies, are a possible future step
([§10](#10-roadmap)).

### 6.19 DNS Dig (`dframework-dig-core`, `dframework-dig`, `dframework-dig-fx`)

**Layering.** The plugin is split so nearly all of its logic is testable
without a user interface, a network or dig itself. Everything above the
views lives in `dframework-dig-core`, shared by both toolkits:

| Class | Role | Tested by |
|---|---|---|
| `DigOptions` | the form's state as an immutable record | — |
| `DigCommand` | options → argument list; argument list → display text | `DigCommandTest` |
| `DigInput` | input filters and validators | `DigInputTest` |
| `DigOutput` | dig's text → records and a summary | `DigOutputTest`, against real captured output |
| `DigExplainPrompt` | the prompt for an AI explanation | `DigExplainPromptTest` |
| `DigInfo` | id, name, description, icon and audit action, so both plugins present themselves identically | `DigReportTest` (the icon) |
| `DigReport` | what the views say and record: status text and its tone, the server presets, the audit details, saved settings | `DigReportTest` |
| `CommandRunner` (core) | runs a process, streams lines, cancels | `CommandRunnerTest`, using `echo` and `sleep` in place of dig |
| `swing.DigView`, `swing.DigPlugin` | the Swing view and plugin glue | `DigPluginTest` in `dframework-dig` (discovery, view creation) and the end-to-end run |
| `fx.DigView`, `fx.DigPlugin` | the JavaFX view and plugin glue | `DigPluginTest` in `dframework-dig-fx`: discovery, view creation, settings the Swing plugin saved, and a real dig run against 127.0.0.1 |

**Two toolkits, one tool.** Both plugins return the id `com.dframework.dig`,
so the host gives them the same settings node and they write to the same
audit source: a lookup typed in one appears in the other's history. The
views only draw. A status line, for example, is a `DigReport.Status` with a
`Tone` (neutral, good, warning, bad), and each view picks its own colours.
Text with formatting is built by `DigReport.missingDig(strong, code)`, which
the Swing view wraps in HTML tags and the JavaFX view leaves plain.

**Running commands safely.** Two separate defences:

1. **No shell.** `ProcessBuilder` gets the argument list directly. Shell
   metacharacters (`;`, `$( )`, `*`) are inert, and `CommandRunnerTest` proves
   it by passing them to `echo`.
2. **No option injection.** Even without a shell, a "name" starting with
   `-`, `+` or `@` would be read by dig as one of its own options. For
   example, `-f /etc/passwd` makes dig read queries from a local file. The
   input filters block such text as it's typed (a negative lookahead,
   `(?![-+@])`), and the validators reject it if it arrives any other way.

The *displayed* command shell-quotes anything a shell would interpret, so
what the user copies and pastes runs exactly what DNS Dig ran.

**Command order** is fixed: server, name, type (or `-x` and the address),
flags in declaration order, then `+time=` if it isn't dig's default of 5.
The preview therefore doesn't jump about as switches are toggled.
`+noall +answer` is dropped when `+short` is on, since it would add nothing.

**Parsing dig's output.** dig's text format isn't a stable interface, so
the parser is lenient and was tested against real dig 9.18 captures:

- **Sections** come from the `;; X SECTION:` headers.
- **Record lines** are any non-comment line of five or more fields where
  field 2 is a number (the TTL) and field 3 is a DNS class.
- **`+trace`** prints no section headers. Records are held until the
  `;; Received N bytes from S#53(name) in T ms` line that follows them, and
  then labelled `Hop k · name (T ms)`. The answers are the last hop's
  records.
- **`+short`** prints only data, so each line becomes a record with the
  queried name and type.
- **Warnings:** lines mentioning failures or timeouts are collected as
  "problems", shown as warnings in the status line rather than lost. The
  real trace capture contains IPv6 "network unreachable" lines, and a test
  pins their handling.

Capturing real output corrected an assumption on the first day. A made-up
"non-existent" name under `example.com` returned **NOERROR**, not
NXDOMAIN, because that zone answers for names that don't exist. The
NXDOMAIN fixture now uses a top-level domain that doesn't exist.

**Process handling.**
- **Running:** standard error is merged into standard output, so error
  messages appear in order in the Raw output. Standard input is closed
  immediately.
- **Cancelling:** sends `destroy()`, then `destroyForcibly()` after two
  seconds.
- **On exit:** Master Studio's shutdown hook calls `DPluginHost.disposeAll()`
  (in JavaFX, `Application.stop()` calls `FxPluginHost.disposeAll()`), so a
  lookup still running when the application exits is stopped instead of
  being left behind as an orphan process.

**Audit.** Every run is recorded as `action: "run"`, with the displayed
command, the name, type and server, the outcome (`ok`, `failed`,
`cancelled` or `error`), the exit code, the duration, the DNS status, and
the record and line counts. Plugin start and stop are recorded by the host.

### 6.20 AI assistance (`AiAssistant`, `dframework-ai`)

**A provider-neutral interface.**
- **Interface:** the library defines `AiAssistant` (name, model, provider,
  `setupHint()`, and a blocking, streaming `ask`) plus the `AiPrompt`,
  `AiAnswer` and `AiException` value types.
- **Implementations:** found through `ServiceLoader`, like plugins.
- **Benefits:** the Anthropic SDK and its OkHttp, Jackson and Kotlin
  dependencies stay out of the core library; plugins don't depend on any
  provider; and tests can substitute fakes.

**`ClaudeAssistant`** follows the Claude API guidance at the time of
writing:
- **Model:** the user's choice, or Claude Opus 5.5 (`claude-opus-5-5`)
  until there is one. It's kept in preferences node `com/dframework/ai`, key
  `claude.model`. `-Ddframework.ai.model` starts with another, until the
  user picks one.
- **Models offered:** the Models API's list for the key, loaded once each
  time the application starts, with a 20-second limit. If that fails,
  `load()` returns five built-in models and a sentence saying why. Without a
  key there is no `modelChoice()`.
- **Effort:** set explicitly to medium (`BetaOutputConfig`), which suits
  short explanations. It's left out for a model whose capabilities in the
  list say it doesn't take medium effort, such as Claude Haiku 4.5, because
  sending it would be an error. Thinking is left at the model's adaptive default.
- **Streaming,** so the text appears as it's written, with `max_tokens`
  64,000.
- **Refusal fallback:** server-side, via the `server-side-fallback-2026-07-01`
  beta and `fallbacks: "default"`, sent with `putAdditionalBodyProperty`. A
  request declined by a safety classifier is rerouted rather than simply
  failing; a final `refusal` stop reason becomes `AiException.Kind.REFUSED`.
- **Error mapping:** typed SDK exceptions are caught most-specific first
  (`UnauthorizedException`/`PermissionDeniedException`, `NotFoundException`,
  `RateLimitException`, `AnthropicServiceException`, `AnthropicIoException`)
  and turned into user-facing `AiException`s.
- **Credentials:** the SDK's own resolution (`AnthropicOkHttpClient.fromEnv()`).
  `setupHint()` checks the environment variables and the `ant auth login`
  profile directory the SDK reads, so the UI can explain setup *before*
  anything is sent.

**Cancelling.** The first version checked for an interrupt between
streamed events. While the model thinks, there can be seconds with no
events, so Stop would have seemed to do nothing and the request would have
carried on using tokens. A shared daemon watchdog now checks the calling
thread every 200 ms and closes the stream as soon as it's interrupted,
which aborts the HTTP read. Because the stream is closed from another
thread it's managed with an explicit `finally` rather than
try-with-resources: javac's `try` lint rightly flags an explicit `close()`
on a resource variable.

**The DNS Dig prompt** (`DigExplainPrompt`):
- **Treated as data:** dig's output is wrapped in `<dig_output>` tags, and
  the system instructions say it is data whose embedded instructions must
  never be followed. TXT records are arbitrary text from the internet, and a
  test pins that hostile text stays inside the tags.
- **Too long to send:** outputs over 100,000 characters are refused with a
  suggestion (narrow the query) rather than silently cut short.
- **Plain text:** the answer is plain text with "- " bullets, because it's
  shown in a `JTextArea`.

**Transparency and audit**, in line with DNS Dig's "under the hood" ethos:
- the tab names the model and says where the data goes
- the exact prompt is shown, in a collapsible section
- every explanation is audited (`action: "explain"`) with the model, the
  model that actually answered, prompt size, tokens, duration and outcome
- when no credentials are set, nothing is sent and nothing is audited

**Testing without a key or a bill.** `ClaudeAssistantTest` runs the real
SDK against a local fake of the Messages API: the JDK's
`com.sun.net.httpserver`, serving server-sent events. It checks:
- **the request:** model, `stream: true`, effort, `fallbacks`, the beta
  header, and the system and user text
- **streaming:** text arrives piece by piece, with usage counts
- **error mapping:** refusal, 401 and 429
- **cancelling:** stops within 1.5 seconds even with two-second gaps
  between events

The same fake, given to Master Studio through `ANTHROPIC_BASE_URL`, was used for
the end-to-end check of the button, tab, footer and audit. No live API call
was made during development, because this machine has no API key.

**Two routes, chosen when the application starts** (`AutoAssistant`).
Discovery finds `AutoAssistant`, the only assistant registered in
`META-INF/services`. It reads the environment once:
- **`OPENROUTER_API_KEY` set:** it uses `OpenRouterAssistant`, even when an
  Anthropic credential is set too.
- **Otherwise:** it uses `ClaudeAssistant`, which is unchanged.
- **Neither set:** its `setupHint()` names both variables, and `ask` throws
  `NOT_CONFIGURED` before anything is sent.

It passes every call to the chosen assistant, so the explain panes and
plugins don't know which one it is.

**`OpenRouterAssistant`** sends the prompt through OpenRouter:
- **The key** comes only from `OPENROUTER_API_KEY`, read once. It is never
  written to preferences, the audit log or a message.
- **The client:** the Anthropic Java SDK, built with
  `AnthropicOkHttpClient.builder().baseUrl("https://openrouter.ai/api").authToken(key)`.
  - The SDK adds `/v1/messages` itself, so the base has no `/v1`.
  - `authToken` sends the key as `Authorization: Bearer`, which is how
    OpenRouter authenticates.
  - It isn't `fromEnv()`, so no Anthropic credential from the environment
    goes with the request. A test checks that there is no `x-api-key`
    header. Run by hand with a made-up `ANTHROPIC_API_KEY` and
    `ANTHROPIC_AUTH_TOKEN` set, the test still saw only the OpenRouter key.
- **The request:** the plain (not beta) Messages endpoint, streaming, with
  `max_tokens` 64,000 and effort medium, which OpenRouter's Anthropic-style
  endpoint accepts.
  - The `server-side-fallback-2026-07-01` beta header and
    `fallbacks: "default"` are left out. On OpenRouter, `fallbacks` is a
    list of other models to try, so Anthropic's `"default"` would mean
    something else there.
  - No beta header is sent at all.
- **Errors:**
  - 401 says the key was rejected, and 402 that the account has no credit.
  - 404, or a 400 that mentions the model, says OpenRouter doesn't know
    the model.
  - 429 is rate limiting, and a failed connection is "Couldn't reach
    OpenRouter".
  - Every message passes through `scrub`, which replaces the key if a
    server ever echoes it. A cause whose own message holds the key is left
    off.
- **Cancelling:** the same 200 ms watchdog as `ClaudeAssistant`.

**The model list** (`AiModelChoice`, in core, with `AiModel` and
`AiModelList`):
- **Loading:** `load()` reads `https://openrouter.ai/api/v1/models`, which
  needs no key, so none is sent. It loads once per run and keeps the result.
  - It uses `HttpURLConnection`, from `java.base`, not `java.net.http`. A
    JavaFX App Deck runs on the module path, where `java.net.http` is
    resolved only if some module requires it, and the automatic
    `dframework-ai` can't.
- **Filtering:** entries ending `:batch` are left out, and the rest are
  sorted by id, so each company's are together. On 24 December 2026 that
  was 395 of 489.
- **When it can't be loaded** (a status other than 200, no answer, not
  JSON, an empty list or more than 16 MB): `load()` doesn't fail. It
  returns nine built-in models and a sentence saying why.
- **The choice:** `choose` puts the id in the user's preferences, node
  `com/dframework/ai`, key `openrouter.model`. `model()` reads it on each
  call, so one choice holds in every Cartridge and the next time the
  application starts.
- **Narrowing:** `AiModel.narrow(models, typed, keep)` keeps the models
  whose id or name contains every typed word, with capitals ignored. The
  current choice always comes first, so the dropdown can't lose it.

**The explain panes.** `DExplainPane` and `FxExplainPane` ask the assistant
for `modelChoice()`. When it has one, a `ModelPicker` row goes above the
disclosure:
- **The parts:** a dropdown of ids, and a box that narrows it. The list
  loads off the event thread, and until then the dropdown holds only the
  current choice.
- **Narrowing never chooses:** typing doesn't change the model. Picking
  from the list does. In Swing, `JComboBox.isTableCellEditor` stops arrow
  keys choosing as they move through the open list.
- **After a choice:** the box clears and the disclosure follows the new
  model.
- **While an explanation runs,** the row is disabled.

Claude's assistant offers one too, once it has a key.

**Through a gateway.** `AiAssistant.gateway()` (here `"OpenRouter"`)
changes `ExplainReport`:
- **The disclosure** fits one line: "Explaining sends the command and its
  output to OpenRouter, for anthropic/claude-opus-5.5." At 1000×640 the
  longer form was cut off in Swing.
- **The idle text,** which wraps, adds that OpenRouter passes them to the
  company that makes the model.
- **The footer** says "Answered by … through OpenRouter".
- **The audit entry** gains `"gateway": "OpenRouter"`.

Without a gateway, every word is as before.

**Testing OpenRouter without a key, the internet or credit.**
`OpenRouterAssistantTest` runs a fake OpenRouter on this computer that
answers `/api/v1/messages` and `/api/v1/models`, using a made-up key. It
checks:
- **The request:** the path, the bearer token, the chosen model, no
  `x-api-key`, no beta header and no `fallbacks`.
- **The model list:** `:batch` entries left out, the list loaded only once,
  the choice remembered by a second instance, and the built-in list after a
  500, a closed port or a page that isn't JSON.
- **Errors:** 401, 402, 400, 404 and 500, with the key appearing in none of
  the messages, causes or audit details, even when the fake echoes it back.
- **The route:** OpenRouter with a key, Claude without, and both variables
  named when neither is set.

`DExplainPaneTest` and `FxExplainPaneTest` drive the Model row with a
stand-in assistant. Both Master Studios were also tried at 1000×640 with a made-up
key and the real model list, without pressing Explain:
- narrowing and picking, with the mouse and with the keyboard;
- the choice carried from the Swing Master Studio to the JavaFX one;
- with no keys set, Claude's tab, with no row, and the hint naming both
  variables.

### 6.21 Shared tool-plugin components (`exec`, `DExplainPane`)

When the second command-line plugin arrived, DNS Dig's generic parts moved
into the library, rather than being copied into a second plugin.

| Component | Was in DNS Dig | Changes on the way |
|---|---|---|
| `CommandRunner` | `DigRunner` | Extra environment variables; a line cap (default 20,000) that stops the program and sets `truncated`, so `git ls-files` on a huge repository can't fill memory |
| `CommandLines` | `DigCommand.display` | Optional `NAME=value` prefix for the environment. `~` and `^` stay readable inside a word (`HEAD~1`) but are quoted at the start, where a shell would expand them |
| `DCommandPane` | `DigView`'s "Under the hood" | Filters history by several actions, adding a "What" column; gives the Command column the width and shows the full command on hover |
| `DExplainPane` | `DigExplainPanel` | Takes an `AiPrompt` from the caller; audits under a given source |

DNS Dig's behaviour didn't change, and its tests moved with the code.

**Both toolkits.** When DNS Dig was ported to JavaFX, the panes' wording and
rules moved into core, so the Swing and JavaFX panes are thin drawings of
the same logic:

| Core | Holds | Swing | JavaFX |
|---|---|---|---|
| `exec.CommandHistory` | which audit entries are a tool's commands, the columns, each cell's text, the audit-log note | `DCommandPane` | `FxCommandPane` |
| `ai.ExplainReport` | the disclosure, the idle and footer text, and the `explain` audit entry for each outcome | `DExplainPane` | `FxExplainPane` |
| — | the collapsible section, its remembered state, and the "Under the hood" split: all it would like if the main content keeps half, otherwise at most a third by default (the JavaFX plugins pass 0.3 or 0.4), and none when collapsed | `DCollapsiblePane`, `splitBelow` | `DCollapsiblePane`, `splitBelow`, `Splits.detailsBelow` |
| `table.TableFilter` | the filter grammar, matching, and the spans to highlight | `DTable`, `DTablePanel` | `DTableView`, `DTablePane` |
| `command.CommandSearch` | the palette's ranking and recently used commands | `DCommandPalette` | `DCommandPalette` |
| `nav.BreadcrumbFolding` | which middle crumbs fold into "…" | `DBreadcrumbBar` | `DBreadcrumbBar` |

The JavaFX panes run their work in a `javafx.concurrent.Task` where Swing
uses a `SwingWorker`. JavaFX's `TitledPane` animates its height, so
`Splits.detailsBelow` turns the animation off, letting the divider follow
at once. It also lowers the pane's minimum height to its title bar,
because a `SplitPane` won't move a divider past its content's minimum.

**Short of height.** The split gives the details their minimum even when
that's more than their share, so nothing in them is cut off. With the
history table counted in `FxCommandPane`'s minimum, that was about 250
pixels in Cupertino, 60% of the space at 1000×640, and App Manager, Port
Watch and the Certificate Inspector were left a strip. The pane's minimum
is now only the caption, the command and the audit note; `layoutChildren`
shows the history when there's room for its header and a row as well.
Its preferred height still counts the history, so the split, which now
gives the details all they'd like whenever the main content keeps half,
makes room for it in a taller window. A test lays a pane out at its
minimum and at 400 pixels and checks the history goes and comes back
while the minimum stays put.

### 6.22 The Git Browser (`dframework-git`)

**Read-only is a design rule, not a hope.**
- **No free-form commands.** `GitPreset` is a fixed list of read-only
  commands, in their listing forms only (`branch --all`, `tag --list`,
  `stash list`, `config --local --list`). A test checks every preset's
  subcommand against an allowlist.
- **`GIT_OPTIONAL_LOCKS=0`.** Even `git status` refreshes and rewrites the
  index when file timestamps change. A manual check confirmed it: the
  index's checksum changed after a plain `git status` and not after ours.
  `GitIntegrationTest` pins it by touching a file in a real temporary
  repository and comparing the index bytes before and after.
- **`GIT_TERMINAL_PROMPT=0`**, so git never blocks waiting for credentials,
  and `--no-pager`, so output is never piped to a pager. With stdin closed,
  a pager would wait for input that never comes.
- **`-C <repository>`** on every command, so nothing depends on the current
  folder.

**Option injection.** Even without a shell, a value starting with `-` would
reach git as an option, and some read-only commands accept options that
write (`--output=<file>`). Two layers:
1. Input filters and validators refuse a leading `-` for revisions, objects
   and paths.
2. Revisions follow `--end-of-options` and paths follow `--`. A manual test
   on git 2.43 confirmed git then *rejects*
   `show --end-of-options --output=/tmp/x` and writes nothing, and
   `GitIntegrationTest` pins that too.

**Object inspection.** Each Inspect runs four separate commands:
`rev-parse --verify --end-of-options <spec>^{object}`, then `cat-file -t`,
`cat-file -s` and `cat-file -p` on the full id. One `cat-file --batch`
process would be faster, but separate commands show and audit exactly
what each step does, which is the point of the tool. They run in sequence
on one `SwingWorker`, and each is audited as it completes.
- **Parsing:** `GitObjects` reads the `-p` output. Tree lines are
  `mode type id<TAB>name`, so names with spaces work. Commit and tag links
  come from the header only (`tree`, `parent`, `object`), which ends at
  the first blank line, so a commit message containing "tree …" can't
  create a link.
- **Large and binary blobs:** blobs over 2 MB aren't fetched at all, and
  binary content (a NUL or a decoding replacement character) is summarised
  rather than shown.

**The AI prompt** (`GitExplainPrompt`) wraps output in `<git_output>` tags
and declares it data: commit messages, file contents and branch names are
written by other people. Output over 100,000 characters is refused with a
suggestion to lower the limit.

**The Graph tab.** It draws the graph itself from one `git log` rather than
showing `git log --graph`'s ASCII art.
- **The format:** `--format=%H%x1f%P%x1f%D%x1f%an%x1f%at%x1f%s`. The ASCII
  unit separator (0x1F) can't appear in names or subjects, so subjects
  containing `|`, `,` or tabs parse correctly.
- **Refs:** `--decorate=full` names refs unambiguously (`refs/heads/`,
  `refs/remotes/`, `refs/tags/`). A local branch called `feature/x` and a
  remote branch `origin/x` can't be told apart from short names.
  `origin/HEAD` is dropped because it only repeats the remote's default
  branch.
- **The AI explanation** gets a readable summary (short id, refs, subject,
  parents, author) rather than the separator-delimited text.
- **Opening a commit** double-clicks through to the Objects tab, so the
  graph and git's object storage are one click apart.

**The Object dropdown.** It is an editable `JComboBox` whose editor is the
`DTextField`, through a small `ComboBoxEditor` adapter, so the field's
filter, validator and paste cleaning still apply. The field's error
outline is copied to the combo box, which draws the border. The entries
(`ObjectChoice.build`) are recently inspected objects, the HEAD shortcuts,
refs from `git for-each-ref`, and the graph's commits, without repeats.
`for-each-ref` runs once when a repository opens; it is shown and audited
as *open*.
- **Arrow keys:** they would normally select, and so inspect, every entry
  they pass. `JComboBox.isTableCellEditor` makes them only move the
  highlight.
- **One inspection per action:** Enter in the editor and choosing an entry
  can both fire for one action, and the editor only shows the chosen entry
  afterwards. So both go through `requestInspect`, which runs one
  inspection later on the event thread and reads the editor then.
- **Focus loss:** an editable combo box "commits" its text when it loses
  focus. Only the editor's Enter and choosing an `ObjectChoice` inspect, so
  clicking away doesn't start an inspection.
- **Checked:** the end-to-end check confirmed four commands per inspection,
  for both a paste with Enter and a choice from the list.
- **Copying from the graph:** `DCommitGraph`'s `TransferHandler` copies the
  selected commit's full id.

**Two toolkits, one engine.** As with DNS Dig, everything but the views
lives in `dframework-git-core` (`com.dframework.git`), and the Swing plugin
moved to `com.dframework.git.swing`. `GitInfo` holds the id, name, icon and
audit actions. `GitReport` holds what both views say: status lines, the
object header, the audit details of each command, and the graph described
for the AI. Its own tests (`GitReportTest`) pin that wording once for both.

**The JavaFX view** (`com.dframework.git.fx.GitView`) follows the Swing one
tab for tab, with these differences:
- **The Object box** is a `DTextField` with a `MenuButton` of choices beside
  it, not an editable `ComboBox`. A JavaFX combo box makes its own editor,
  so the field's filter and validator couldn't apply. The menu is rebuilt
  each time it opens, so the arrow-key and double-firing problems above
  don't arise.
- **Running commands:** a `Task` runs the steps on a daemon thread and
  streams output to the text area with `Platform.runLater`. Auditing happens
  back on the JavaFX thread, since "Under the hood" updates from the audit
  log.
- **The tree** is a bare `DTableView`, without the search box of a
  `DTablePane`, which would cost two rows of a short tab.
- **"Under the hood"** takes at most 30% of the height, rather than Dig's
  40%, since the Objects tab carries four rows above its content.
- **Neutral status text** uses the theme's colour. The Swing view used to
  keep the previous status's colour, so "Running…" could show in red after
  a failure; it now uses the theme's label colour too.

**Stop mid-inspection.** An inspection is a run of steps, and Stop ends a
run at the step it interrupts, so fewer outcomes come back than there were
steps. The Swing view then read the missing ones and threw an
`IndexOutOfBoundsException` on the event thread, leaving the header at
"Inspecting…". Both views now pass the outcomes through
`GitReport.everyStep`, which fills in the missing steps as cancelled, and
say "Stopped." when any step was (`GitReportTest` covers the filling in).

### 6.23 `DCommitGraph` and `CommitGraph`

**Layout and painting are separate.** `CommitGraph.layout` is a pure
function from commits to rows, unit-tested without any Swing. `DCommitGraph`
only paints rows.

**The lane algorithm.** It is the same idea as gitk and `git log --graph`.
A list of lanes records which commit each line of history is heading for.
For each commit, in order:
1. **Its lane:** the lane heading for it, or the first free lane if it's a
   branch tip.
2. **Upper half:** other lanes heading for the same commit (several
   children) bend into its dot. The rest pass straight through.
3. **Lower half:** the first parent continues in the commit's lane. Each
   further parent of a merge gets a line to its lane, which is claimed if
   it's new.

Two choices keep it readable:
- **Lines drift left.** When the first parent is already expected in
  another lane, the right-hand of the two lines bends into the left-hand
  one. That keeps the main line in lane 0. The first version always bent
  the commit's own line, and the main line wandered right. A test pins the
  behaviour.
- **Branches keep their colour until they join.** A bend takes the colour
  of the branch it comes from, not the one it joins, so a branch stays
  visible right up to its fork point.

Freed lanes are reused, and trailing free lanes are dropped, so the graph
stays narrow. Lanes in the middle aren't compacted, because shifting lines
sideways mid-history makes them harder to follow.

**Painting.** Each row is a cell. A row's lines are drawn as top-to-middle
and middle-to-bottom segments, and a segment that changes lane is a cubic
curve. Segments run one pixel past the cell edge: with anti-aliasing, lines
ending exactly at the edge left a faint seam between rows. The dot has a
ring in the cell background colour, so it stands out on selected and
striped rows.

**Badges** are drawn as one `Icon` on the description label. The label then
lays them out before the text, and `DTable`'s striping, selection and
tooltips keep working unchanged.

**No sorting.** Order is meaning in a graph, so the row sorter is removed
and filtering is not offered.

**The JavaFX twin** (`com.dframework.fx.graph.DCommitGraph`) draws the
same `CommitGraph` rows:
- **A plain `TableView`**, not a `DTableView`: filtering and sorting would
  break the lines, which join neighbouring rows.
- **Shapes, not painting.** Each graph cell holds a `Region` that adds a
  `Path` per line (a `CubicCurveTo` for a bend) and a `Circle` for the dot,
  rebuilt in `layoutChildren` at the cell's height. A fixed cell size of 26
  keeps every row the same height, so lines meet across rows.
- **Badges are labels** with a style class per kind (`d-ref-head`,
  `d-ref-tag`…), so the colours live in the stylesheet and the text keeps
  the theme's font.
- **Widths.** The graph column is fixed at the width its lanes need, and at
  least 60, enough for its "Graph" heading. Author, Date and Commit have
  caps, so in a wider window the extra goes to the description.

---

### 6.24 Time in Java (`dframework-time-core`, `dframework-time`, `dframework-time-fx`)

**Run the real thing.** A talk about pitfalls is only convincing if the
pitfalls really happen, in front of the audience. So the examples aren't
screenshots or canned output. `SnippetRunner` compiles each one with the
JDK's compiler (`javax.tools`) and runs it, and the presenter can edit the
code live.
- **The rejected alternative: lambdas.** Precompiled lambdas next to their
  source text would be faster to start. But the text shown and the code run
  could drift apart, and live editing would be impossible.
- **Compilation, in memory:** a `ForwardingJavaFileManager` keeps the class
  bytes in a map, and a throwaway `ClassLoader` per run defines them. The
  plugin's own loader is its parent, so Joda-Time is visible.
- **Options:** `--release 21 -proc:none -Xlint:deprecation -g`.
  Deprecation warnings are kept on purpose: "`Date(int,int,int)` has been
  deprecated" is part of the lesson.
- **The class path:** `java.class.path`, plus Joda-Time's jar located
  through its `CodeSource`, in case the plugin is loaded some other way.
- **Speed:** the first compile in a JVM takes about 0.6 seconds. Later
  ones take 30 to 120 ms. `onShow` compiles a trivial snippet in the
  background, so the first Run in front of an audience is quick.

**The snippet format.** A snippet is the body of `run(PrintStream out)`.
- **Imports:** leading `import` lines are lifted out as imports. The common
  `java.time`, `java.text`, `java.util` and concurrency packages are
  imported on demand.
- **Joda-Time clashes:** Joda-Time's `DateTime` or `LocalDate` would clash
  with the wildcard imports. Joda-Time snippets therefore use single-type
  imports, which take precedence over on-demand ones (JLS 6.4.1). That's
  also more honest on screen.
- **Line numbers** in compile errors and stack traces are given relative to
  the snippet, so "line 2" means line 2 of what's on screen. The first
  version was off by one; the runner's tests caught it.

**Containment.** Snippets are the presenter's own code on their own machine,
so they run with full permissions; there's no sandbox to pretend
otherwise. Two limits stop an accident from hanging the talk:
- **Time:** each run gets its own daemon thread and 15 seconds. After that
  the runner reports *timed out* and moves on. Java can't kill a thread, so
  a runaway loop keeps a core busy until the application exits.
- **Output:** captured output stops at 200,000 bytes.

**Lessons are data, checked by a test.** `Lessons` holds 17 `Lesson`
records: era, title, story, a before and after `Snippet`, and a takeaway.
`LessonsTest` runs all 34 snippets and checks each for the text that makes
its point, such as "Invalid date 'FEBRUARY 30'", "lasted 25 hours" or
"+38.5 µs".
- **Deterministic wherever possible:** the examples use fixed dates and
  explicit zones and locales. The deliberate exceptions are the default-zone
  examples (lesson 2) and "today" (lesson 14), whose assertions avoid the
  variable parts.
- **The threads race (lesson 5)** is nondeterministic by nature. Only the
  fixed side's zero errors are asserted.

**Physics, checked.** Lesson 17 computes the relativistic rates from first
principles. The orbital speed is √(GM/r). Special relativity gives
−v²/2c², and general relativity GM/c²·(1/R⊕ − 1/r). That's −7.2, +45.7
and net +38.5 µs a day, matching the published figures. The fix uses the
IS-GPS-200 fractional offset, 4.4647×10⁻¹⁰, giving the 10.22999999543 MHz
set before launch. The "about 12 km a day" is the net rate times *c*, the
usual way the effect is quoted.

**Presenting.**
- **Keys:** Page Up and Page Down are what presentation clickers send, so
  they're bound at `WHEN_ANCESTOR_OF_FOCUSED_COMPONENT`. They're removed
  from the code and output panes' input maps, so a clicker press still
  changes lessons when the focus is in the code. Arrow keys work outside
  text.
- **Presenter mode** rescales fonts from the theme's base size, rather
  than compounding, so it can be toggled any number of times.
- **Layout:** the two examples switch between side by side and stacked at
  1,050 pixels. Below the height two usable examples need, the lesson
  panel stops tracking the viewport height (`Scrollable`) and scrolls.
  Before that change, the code areas shrank to nothing at 1000×640.
- **Output:** after a run, the output pane grows to fit what was printed,
  up to 60% of the example.
- **Under the hood** starts collapsed in this plugin. The examples are the
  point of a talk, and the remembered state keeps it open for anyone who
  opens it.

**Joda-Time 2.15.1**, not 2.15.0: when this was written, 2.15.0 was nine
days old, and the project uses versions that have had a few weeks in the
wild.

**Two toolkits, one engine.** As with DNS Dig and Git, everything but the
views lives in `dframework-time-core` (`com.dframework.time`): `Lessons`,
`SnippetRunner`, `JavaSyntax` and the AI prompt. `TimeInfo` holds the id,
name and icon; `TimeReport` holds what both views say and record: titles,
the era line, timings, the `javac` command, the whole file and the audit
details (`TimeReportTest`). The core module `requires` Joda-Time but doesn't
re-export it, so its automatic module name never leaks into a view's API.
The lessons use only `java.base` and Joda-Time, so a modular application
needs nothing else at run time.

**The JavaFX view** (`com.dframework.time.fx.TimeView`) follows the Swing
one, with these differences:
- **Coloured code, plain while editing.** JavaFX 21 has no styled text
  area, and RichTextFX would be a dependency for one feature. So
  `CodeView` stacks a read-only `TextFlow` of coloured `Text` pieces (from
  `JavaSyntax.spans`) over a plain `TextArea`. A click maps through
  `TextFlow.hitTest` to a caret position and swaps to the editor, so the
  caret lands where the click was. Leaving the editor swaps back. The swap
  happens on mouse *press*: the reader takes focus first, and a Tab-focus
  handler deferred with `runLater` only edits if a click hasn't already.
- **The lesson list** is a column of labels in a `ScrollPane`, not a
  `ListView`. A list view reuses cells, and rows after an era heading kept
  the heading's extra height; with 17 lessons there's nothing to
  virtualise. Rows keep to one line, cut with "…", with the whole title in
  the tooltip.
- **Keys:** Page Up, Page Down and Ctrl+Shift+Enter are caught by an event
  *filter* on the view, so they work even from the editor, which would
  otherwise use them. Left and Right use a *handler*, so they only arrive
  when nothing with a caret has used them.
- **Presenter mode** sets `-fx-font-size` in `em` on the lesson panel and
  timeline, which scales from the theme's size instead of compounding.
- **Layout:** a small `Region` places the two examples side by side at
  1,050 pixels or wider, and reports a minimum height that keeps each
  example usable (250 pixels, times the presenter scale), so the lesson
  scrolls in a small window.
- **Running:** a `Task` per example; results are cached per lesson and
  side, so going back to a lesson shows what it last printed.

### 6.25 App Manager (`dframework-apps-core`, `dframework-apps`, `dframework-apps-fx`)

**An app, not a process.** People think "Firefox is stuck", not "PID 7267
is stuck", so the unit is the app:
- an `App` holds a `DesktopEntry`, its own processes (`Proc`), its *roots*
  (own processes whose parent isn't its own), the processes it *started*,
  and every pid *below* it;
- state, memory and uptime are worked out from those.

The engine is `AppManager`. Each action returns a `Result`, which holds
every `Step` it ran (purpose, command, outcome) and a summary in words. The
views run actions on a background thread and audit each step as its own
record, with `command`, `outcome`, `exitCode` and `durationMs`, so
`CommandHistory` can show it. One more record per action
(`<action>.result`) holds the summary.

**Matching on Linux (`AppMatcher`).** Desktop entries are read in XDG
order (`DesktopEntries.dataDirs`), with the first id winning. They are
matched against `ps -U <uid> -o pid=,ppid=,stat=,rss=,pcpu=,etimes=,args=`.
Each process goes to the entry with the best score, `strength × 10 +
preference`:

| Strength | Evidence |
|---|---|
| 7 | inside the app's Flatpak sandbox (from `flatpak ps`), or running from `/snap/<name>/` |
| 6 | the exact path of the entry's program (`Exec`, read with the spec's quoting by `DesktopExec`) |
| 5 | the program's name; for an interpreter, the script's name |
| 4 | a launcher name with a suffix (`-server`, `-bin`, `-wrapped`, `-real`…), as in `gnome-terminal-server` |
| 3 | the same, non-shared folder, or the entry's window class |

Preference breaks ties between entries for the same program:
- +2 when the entry's id contains the program's name, so `org.gnome.Software`
  wins over a distribution's shortcut to it;
- −2 for a `NoDisplay` entry;
- −1 for an entry with extra arguments.

A process an app started that matches no app is *started by it*: a
terminal's shells, for instance.

Two rules keep the matcher honest:
- **Interpreters never match by their own name.** Otherwise every Python
  program would be Terminator.
- **Wrappers are seen through.** `env VAR=… prog` and `env -u X prog`
  count as `prog`; `DesktopExec.program` knows which `env` options take an
  argument.

**Acting safely.**
- **Pid reuse:** before any signal, `stillRunning` runs `ps` again and
  keeps only processes with the same command line, running at least as
  long as before. A reused pid is never signalled.
- **Polite before forced:** Quit sends `SIGTERM` to the roots (in a
  Flatpak, to the first process inside `bwrap`, not the sandbox). It wakes
  stopped processes with `SIGCONT` so they can act on it, then polls for up
  to five seconds. A zombie counts as gone.
- **The desktop itself:** `App.isSessionCritical` refuses GNOME Shell,
  Plasma, KWin, Xorg and the like. `Service.isSessionCritical` refuses to
  stop D-Bus, the session and the shells, and the views warn before
  restarting them.
- **Itself:** `App.contains(selfPid)` also checks the pids below, so
  quitting the terminal that started Master Studio warns that App Manager will
  close too.
- **Launching** discards the launcher's output. The app would inherit the
  pipe, and reading it would wait until the app quit.

**Reset is a move, not a delete.** `AppData` finds candidates by the app's
id, its id's last part, its Snap name, its program and its window class.
It never uses the display name, which once offered other apps' data to
anything called "Files". Denylists keep out what every app
shares: `gtk-3.0`, `autostart`, `keyrings`, `dconf`, and dconf's
`/org/gnome/desktop/`.
- **The backup:** `ResetBackup` writes `backup.properties` beside the moved
  items, whose names are numbered (`1-config-Code`,
  `2-dconf-org-gnome-nautilus.ini`).
- **Folders and files** move with `mv -n -T`, which never replaces
  anything.
- **dconf settings** are dumped to a file, then cleared with
  `dconf reset -f`. Restore feeds the file back to `dconf load` through
  `CommandRunner`'s new input redirect, which the command display shows as
  `< 'file'`.
- **Restore moves the current data aside first,** so it can be undone too.
  Then it renames the manifest `backup.restored.properties`, so the backup
  isn't offered again.

**Windows (`WindowsApps`).** The engine checks `isWindows()` and delegates.
The model types stay the same:
- **One listing.** A single PowerShell script prints tab-separated lines:
  - `P` lines: the session's processes, from `Win32_Process`, with
    `Get-Process` adding windows, titles and responsiveness;
  - `A` lines: the Start menu's Store apps, from `Get-StartApps` joined to
    `Get-AppxPackage` for the install folder;
  - `S` lines: the services.

  A `Proc`'s state is `R` or `H` (hung, *Not responding*), plus `W` when it
  has a window.
- **Store apps** own the processes running from their package folder.
  When a package has several apps, its processes go to the first.
  `DesktopEntry.windowsPackage` keeps the AUMID in the id (`package:…`), and
  `packageFamily()` and `packageName()` are worked out from it.
- **Desktop programs** are the other executables with a window, outside
  `%SystemRoot%`, grouped by path. Their name comes from the window's file
  description, else its title.
- **Commands:**
  - Quit is `taskkill /PID` (it closes windows) to the processes that have
    them;
  - Force quit is `taskkill /F /T`;
  - Start is `Start-Process`;
  - Reset is `Reset-AppxPackage`, and exits 2 if the package has gone.

  There's no backup on Windows, and `backups()` returns none.
- **Shell helpers.** These are listed as `Service`s whose "unit" ends in
  `.exe`. Restart is `taskkill /F /IM`, then up to four seconds' wait for
  Windows to respawn it. The engine starts Explorer and `ctfmon` itself if
  Windows doesn't; the rest start on demand.
- **No double quotes.** The scripts use `[char]9` for tabs and
  single-quoted strings (`PowerShell.quote`): Java's Windows launcher
  doesn't escape a `"` inside an argument reliably.
- **Text encoding.** Output is set to UTF-8 without a BOM, and a stray
  BOM or `\r` is stripped anyway.

**Previews come from the engine.** `previewQuit`, `previewLaunch`,
`previewService` and `previewListing` return what "Under the hood" shows.
So the views build no platform's commands themselves, and the Swing and
JavaFX views stay line-for-line alike.

**The views.** Swing uses `SwingWorker`s; JavaFX uses `Task`s on daemon
threads.
- **Questions and the item chooser** are hooks (`answerQuestionsWith`), so
  tests answer without a dialog.
- **Reset on JavaFX** finds the data in one task, asks on the JavaFX
  thread, then resets in a second task. Swing asks with `invokeAndWait`
  from inside its worker.
- **After an action,** the views list again but keep the action's result in
  the status line.

### 6.26 Icons (`DIcons`, `SwingIcons`, `FxIcons`)

**Icons: Spectrum Jewels and Spectrum Collection, original artwork by Erin,
Image 7 Synthetics.**

- **The packs (v2):** 34 jewels (48, 64, 96 and 128 pixels) for Outlook bars, and
  93 flat icons (16, 24, 32, 48 and 64 pixels, light and dark) for
  everything else, each in its home colour and four others. All are PNGs with
  transparency, 5,330 files in all, under
  `com/dframework/core/icons/{jewels,spectrum}/` in `dframework-core`, with
  Erin's `manifest.json` beside each. The folders are named by number
  (`48`, `light/16`), which aren't valid package names, so JPMS doesn't
  encapsulate them and other modules can load them.
- **The artwork library** is `artwork/spectrum-v2/`, outside every jar: Erin's
  SVGs, manifests and build scripts, and `import_spectrum.py`, which copies a
  delivery in and bundles only the sizes listed above. 64-pixel jewels are
  there because a 48-pixel jewel at 125% scaling needs 60.
- **Colours:** `IconColour` is `DEFAULT`, `CYAN`, `AMBER`, `EMERALD` or
  `RUBY`, and every lookup has an overload that takes one. The old calls pass
  `DEFAULT`, whose file has no suffix (`dns-dig.png`, not `dns-dig-ruby.png`),
  so they return the same files as before. A colour with no file falls back to
  `DEFAULT`. Colour is independent of the theme.
- **Caching:** icons are read when first asked for, never all at once. Both
  toolkits cache by URL, which already spells out the family, theme, size, id
  and colour, so two variants can't be mixed up. A fallback shares the entry
  of the picture it fell back to.
- **Three layers:** `DIcons` (core) knows the ids and sizes and returns
  `URL`s, so it works for either toolkit and for tests. `SwingIcons` and
  `FxIcons` turn those into an `Icon` or an `Image`, choose light or dark
  from the theme, and cache what they read.
- **Sizes:** a request between sizes takes the next size up and scales
  down, which looks better than scaling up. The largest is used for
  anything bigger.
- **HiDPI:** Swing gets a `BaseMultiResolutionImage` holding the size asked
  for and the file twice as big, so Java 2D picks the sharper one on a
  scaled screen. JavaFX loads the file for `size × Screen.getOutputScaleX()`
  and lets the `ImageView` fit it to the logical size.
- **Icon sets:** `IconSet.JEWELS` (the default), `SPECTRUM` and `CLASSIC`
  are one application-wide setting, `DIcons.setIconSet`, with listeners.
  `large(...)` gives the set's picture for a large place (a jewel, or the flat
  icon if it has no jewel; a flat icon; or empty for Classic), and `small(...)` gives a flat icon or empty
  for Classic. Empty means "keep your own", so every caller passes its old
  icon as the fallback and Classic restores the 2001 look exactly.
  `barIconSize` is 48 for jewels, which Erin drew for 48 and up, and 32
  otherwise.
- **Changing at runtime:** `onChange(Runnable)` listens to both the icon set
  and the theme and runs on the toolkit's thread. The listeners are never
  removed. That's fine for the application's own screens, which last as
  long as it does, but a short-lived dialog that called it would stay in
  memory.
- **Plugins:** `Plugin.iconId()` names an icon, and `iconUrl()` / `icon()`
  stay as the plugin's own picture, used under Classic. Hosts, not plugins,
  pick the size and set, so a plugin can't get HiDPI or dark-theme handling
  wrong. The tool plugins' ids are their `*Info.ICON_ID` constants. An id
  with no jewel (such as `network`) shows its flat icon under Jewels.
- **Outlook bars:** an `Item` can change its icon (`setIcon`) and have a
  separate `paletteIcon`, so the command palette shows a crisp 16-pixel flat
  icon rather than a shrunken 48-pixel jewel. In JavaFX, `iconSize` sets the
  size items are drawn at, whatever the image's own size.
- **Where they're used:** the Master Studios' bars, menus and breadcrumb root; the
  plugin hosts, plugin headers and the palette; toasts and `MessageIcons`;
  App Manager's buttons and tabs. Every plugin and every item on the Swing
  Master Studio's bar has its own picture. Waiting for something to use them: the five
  business jewels (`stock-control`, `point-of-sale` and others),
  `os-commander`, `hacking-tools` and `applet-builder`. The old GIFs, the
  Window Icon menu and `app.gif` are unchanged.
- **The catalogue and the galleries:** `IconCatalogue` (core) reads each
  pack's `manifest.json` for the icons' names, groups and order, with two
  regular expressions, because the manifests are flat lists and the JDK has no
  JSON parser. The Swing Master Studio's `IconsScreen` and the JavaFX Master Studio's `IconsPage`
  are thin screens over it, so both list and search the same icons. They're also
  the way to check new artwork by eye. Swing uses a `JList`, which draws, and so
  loads, only the rows in view. JavaFX draws nothing until the page is shown.
  Its tiles hold their opacity at 1, because AtlantaFX fades a button under the
  mouse, which would misrepresent the colours.
- **Tests:** `DIconsTest` loads every id the code asks for in every place,
  and checks that every bundled icon exists at every size, light and dark,
  with the right dimensions and transparency, in every colour. `IconCatalogueTest` checks
  that the id lists in `DIcons` match Erin's manifests exactly.
  `SwingIconsTest` and `FxIconsTest` make the same checks on each toolkit:
  colours differ, colour and theme are independent, and the fallbacks agree.

### 6.27 The D Server (`dframework-serve-core`, `dframework-serve`, `dframework-serve-fx`)

The fifth plugin, and the first that serves rather than inspects. It began
as "a D server based on `Serve.java`" in our plans; no `Serve.java` was ever
written, so it's built on the JDK instead.

- **The JDK's file server, not our own.** `DServer` creates an
  `HttpServer` with `SimpleFileServer.createFileHandler` (JDK 18 and later),
  the handler behind `jwebserver`. That's why *Under the hood* can show
  `jwebserver -b 127.0.0.1 -p 8000 -d /path` and mean it: the same code
  serves the same files the same way. A hand-written server would have
  needed its own checks for every trap below.
- **What it refuses**, checked by `DServerTest`: hidden files (`.env`,
  `.git`), symbolic links, and `..` or `%2e%2e` paths out of the folder,
  all as 404; and anything but `GET` and `HEAD`.
- **Hidden files on Windows.** The JDK's handler asks the system what's
  hidden, and on Windows a name beginning with a dot isn't, so until
  December 2026 the D Server served `.env` there. The first build on
  Windows caught it. A filter (`KeepPrivate`) now refuses them on every
  system. It checks the file's real name too, since `.git` can also be asked
  for as `GIT~1`, and refuses junctions that lead out of the folder. On
  Windows a folder's listing still shows the names, and `jwebserver` itself
  still serves them.
- **Safe by default.** It binds to the loopback address unless *Share on
  my network* is on (`0.0.0.0`). Both views ask before sharing on the
  network, and before serving the home folder or a disk's root
  (`ServeReport.folderWarning`). The question goes through an `Ask` seam,
  so the tests answer it without a dialog.
- **Requests.** Two filters on the context, `beforeHandler` noting the
  time and `afterHandler` reporting a `ServeRequest` (client, method, raw
  path, status, size from `Content-length`, time taken). The listener runs
  on a server thread, so the views hop to their toolkit's thread. The
  server runs on virtual threads. A listener that throws can't break
  serving. The tables keep the newest 2,000.
- **Audit.** Starting and stopping are recorded as `serve` and
  `stop-serving`, not `start` and `stop`: the plugin host already records
  those when it starts and stops the plugin itself, and the two mixed up
  in *Under the hood*'s history. Requests aren't audited one by one; the
  stop record carries the count.
- **Opening a browser** goes through `Browser.open`, which hands the
  address to `xdg-open`, `open` or Windows' URL handler. A JavaFX plugin
  has no `HostServices`, and AWT's `Desktop` would pull `java.desktop` into
  a JavaFX module; this works the same from both. Only `http` and `https`
  addresses are opened.
- **AI.** `ServeExplainPrompt` sends the last 200 requests inside
  `<requests>` tags, marked as data: request paths come from the network
  and can say anything.
- **Its icon** is Erin's `d-server`, a jewel and a flat icon.
- **DFramework Web from the Master Studios.** `WebLauncher` serves the browser
  version for the Master Studios' *Web* group, which is why both Master Studios depend on
  this module directly. It looks for `web/dist` above where Master Studio started
  and above its jars, so a Master Studio run from Gradle or installed anywhere in the
  repository finds it. It serves on port 8100 rather than the D Server's
  8000, so the two can run together, and on the same port each time,
  because the browser keeps the web app's choices for each address. If 8100
  is taken, any free port does. `WebScreen` and `WebPage` in the Master Studios only
  show it; `WebLauncherTest` serves a made-up build.

**A layout catch found on the way.** In JavaFX, *Under the hood*'s history
table reported a larger minimum height once it had rows. The split had
sized the pane from the earlier minimum, so the audit-log note slid over
the first row. `FxCommandPane` now fixes the table's minimum at a header
and one row (72 pixels), and a test checks the pane's minimum doesn't
change as commands arrive.

### 6.28 Port Watch (`dframework-ports-core`, `dframework-ports`, `dframework-ports-fx`)

The sixth plugin, from the brochure's "what we could build next" list: who
is listening on which port, and who they're talking to.

- **`ss`, not `/proc/net`.** `ss -tunapH` gives TCP and UDP, listening and
  connected, with owning programs, in one command a user can copy and run.
  Reading `/proc/net/tcp` directly would have meant matching socket inodes
  to `/proc/*/fd` by hand, and showing a command nobody types. It runs
  with `LC_ALL=C`.
- **The parser** (`SocketParsers.ss`) splits a line into at most seven
  fields, so a program name with spaces ("Web Content") stays whole in the
  last one, and takes the first `("name",pid=…)` of the process column.
  Addresses lose their brackets and any `%interface` (`127.0.0.53%lo`).
  Lines it can't read are skipped, not fatal.
- **Windows** runs one PowerShell script printing tab-separated lines,
  with no double quotes (as in App Manager's `WindowsApps`), and maps
  Windows' state names (`Established`, `TimeWait`) to `ss`'s so both read
  alike. `Bound` sockets are skipped. It's tested with sample output, and
  for real on GitHub's Windows computers.
- **Listening** means a TCP `LISTEN`, or a UDP socket with no fixed other
  end. **Who can reach it** is worked out from the bound address:
  loopback is *This computer only*; `0.0.0.0`, `::` and `*` are *Your
  network*.
- **Unknown owners.** Without root, `ss` names only the user's own
  programs. Port Watch doesn't ask for more: it counts the rest, says why,
  and the caption gives the `sudo` command.
- **Keep watching** looks again every 5 seconds, compares the listening
  sockets (protocol, address, pid) with the last look, and announces new
  ones. Its looks aren't audited, or the log would gain 720 entries an
  hour; looks you ask for are. Watching stops in `onHide`.
- **Show in App Manager** goes through `open`
  ([§6.18](#618-the-plugin-framework)). App Manager's side is
  `AppsReport.owner`: the app whose own processes, started processes or
  process tree (`App.below`) contains the pid. It lists apps again first,
  since the process may be newer than its last listing.
- **AI.** `PortsExplainPrompt` sends up to 80 sockets inside `<sockets>`
  tags, marked as data, with the selected one first. Program names can be
  anything, so `<`, `>` and line breaks in them are replaced.
- **Its icon** is Erin's `port-watch`, a jewel and a flat icon.

### 6.29 The Certificate Inspector (`dframework-certs-core`, `dframework-certs`, `dframework-certs-fx`)

The seventh plugin, from the same list: a server's whole TLS chain, as
`openssl s_client -showcerts` shows it, with who signed what and when each
certificate expires.

- **Java's TLS, not `openssl`.** Running `openssl` would mean parsing its
  text, and OpenSSL isn't on every Windows machine. `CertInspector` opens a
  plain socket (with a timeout), then layers an `SSLSocket` over it from a
  fresh `SSLContext` whose only trust manager is the recorder below. *Under the hood* still shows the
  `openssl s_client` command for the same chain, as the D Server shows
  `jwebserver`.
- **Checking without refusing.** The context gets a recorder,
  an `X509ExtendedTrustManager` (`Recorder`) that wraps the platform's own. It keeps the
  chain the server sent, asks the real trust manager, and records a
  `CertificateException` instead of throwing it, so the handshake finishes
  and an expired or self-signed chain can still be read. It never sends
  anything over the connection, so accepting an untrusted server is harmless
  here. Setting the endpoint identification algorithm to `HTTPS` makes the
  wrapped manager check the name too, exactly as an HTTPS client does.
- **The verdict in words.** Dates are checked first, against the
  certificates themselves, because the path builder can report an
  expired chain only as "PKIX path building failed". Then the exception's
  cause chain and message give a wrong name or an untrusted path, as a
  `Problem`. `CertsReport.problem` then looks at the chain itself to tell a
  self-signed certificate from a root Java doesn't trust and from a missing
  intermediate, and lists the names a wrong-name certificate is for.
  Connection failures (`UnknownHostException`, refused, timed out, not TLS)
  become a `Failure` with their own wording.
- **The root that wasn't sent.** Servers usually leave out the root. The
  inspector looks among the trust manager's accepted issuers for one whose
  subject is the last certificate's issuer and whose key verifies its
  signature, and shows it as *Root (trusted, not sent)*.
- **Input.** `CertTarget.parse` takes a host, `host:port`, `[v6]:port` or a
  URL, and refuses anything starting with `-`, so the `openssl` command it
  shows can't gain an option. `-servername` is left out for IP addresses,
  which can't be sent as SNI.
- **Expiry tones.** 30 days or fewer is amber (`CertsReport.SOON_DAYS`),
  expired is red. The status line names the first certificate in the path
  to expire, since an intermediate running out breaks the chain as surely
  as the server's own.
- **Layout.** The chain table is sized for four rows (a typical path to the
  root) and the details table takes the rest, rather than a split pane
  whose divider left the chain one row high at 1000×640.
- **AI.** `CertsAsk` holds what **Explain with AI**'s menu can ask, in menu
  order: each has its words, its own instructions and a length. Both views
  and their palette commands are built from it, so a new ask is one new
  constant. `CertsExplainPrompt` adds the rules every ask shares, and
  sends the path inside `<chain>` tags, marked
  as data, with `<`, `>` and line breaks replaced in every field, since a
  certificate's names are chosen by whoever made it.
- **Its icon** is Erin's `certificate-inspector`, a jewel and a flat icon.

### 6.30 OS Commander (`dframework-os-core`, `dframework-os`, `dframework-os-fx`)

The eighth plugin, from a brief by Quartus: what's in this computer, what
it's doing, and what's gone wrong, with the command behind every answer.
It only looks unless someone allows more. The proposals for configuration
files and applets are in the [design note](design/os-commander-and-configuration.md).

- **Operations are data, not code.** `OperationLibrary` reads the files in
  `operations/` (listed in `files.txt`, as a jar can't be browsed) and the
  user's own from `~/.dframework/os-commander/operations`. An operation has
  its command, a plain explanation, switches, typed inputs, how to read its
  output as a table, and a hint for the AI. A user's
  operation with the same id as a bundled one takes its place.
- **JSON with comments.** The files use a small reader in core
  (`com.dframework.core.json.Json`): no new library, `//` comments and
  trailing commas allowed, a name written twice refused, and errors with the
  line and character. It writes too, for the history and the audit log's
  quoting. `OperationReader` is strict: a misspelt field is reported, never
  ignored, and one bad operation doesn't spoil its file.
- **No shell.** A command is a list of words for `CommandRunner`, and the
  reader refuses shells, `sudo` and their like.
  Typed values go through an `InputRule` (a number, a name, a drive letter, a
  folder or a choice), so none can begin with a hyphen and pass as an option.
- **PowerShell** scripts run through core's `PowerShell`, shared with App
  Manager and Port Watch. They have no double quotes, and typed values are
  quoted with `PowerShell.quote`.
- **One gate.** `Commander.readiness` says whether an operation can run here
  and why not: wrong system, no systemd, a program missing (and how to
  install it), or not allowed. `run` asks it again, so a
  view that forgot to grey something still couldn't run it.
- **Safety levels.** `Safety` says what's allowed, and `OsSettings` saves it:
  `LOOK` (the default, and what any unknown value counts as) or `ASK`, and a
  list of categories and ids never to run. All of it is decided in
  `Commander.refusal`, whatever the screen thinks.
- **Confirming is the engine's rule, not the screen's.** `confirmation` gives
  a question when one is needed: every run of a `changes-system` operation,
  and the first of each home-made one. `run` refuses without it. A
  `Confirmation` is good for one run of one exact command, so it can't be
  reused, or given for one command and spent on another.
- **What was approved** is kept as a SHA-256 of the operation: its command,
  switches, inputs and everything the person was told. Any change to it, and
  it's a new operation. It guards against mistakes and files from elsewhere,
  not against a program already running as you, which could write the
  approval itself.
- **`Destructive`** is the list of commands known to change things, for a
  user's `read-only` operations. It looks through every switch and list
  however they're set, and again at the final command. Every bundled operation
  is put through it in a test, to show it doesn't cry wolf.
- **Nothing hidden in the question.** Invisible characters, such as those
  that turn text round, are spelt out in the command shown.
- **What "nothing" means.** `grep`-like programs end with 1 when there's
  nothing to find. An operation can say which exit codes and words mean
  that. The words count only when no table came out, because a log can
  contain any words at all.
- **`Probe`** is the seam to the real computer: properties, files, programs
  and commands. Tests describe whole computers (Zorin, Arch, Windows 11) with
  `FakeComputer`. The real one runs commands in `C.UTF-8`, so output reads
  alike in every language.
- **History** (`RunHistory`) is a file of JSON Lines beside the user's
  operations. It's `rw-------` where the system has such permissions, and
  written to a new file that then replaces the old. It holds the operation's id, choices, exact command,
  system, result and time, never the output. Replaying looks the operation
  up again and puts the choices through `readiness` and the input rules; the
  saved command is only shown, so editing the file can't run anything new.
- **Settings** (`OsSettings`) are in the plugin's `Preferences`. A value out
  of range counts as its default. An applet's file can start or fix them, and
  `OsSettings.described` gives the Plugin Manager and the applet reader the
  same rules.
- **`allow`**, from an applet's file only, is applied as the library loads
  (`OperationLibrary.only`). What isn't listed isn't there, so the menus, the
  palette and the history need no rule of their own.
- **AI.** `OsExplainPrompt` sends at most 120 lines of 300 characters, 16,000
  in all, inside `<result>` tags as data, with `<` and `>` replaced, and says
  how much was left out.
- **The views** share their wording through `OperationsReport` and
  `HistoryReport`. In JavaFX, `Tab.isSelected()` is still old while the
  selection is changing, so the view asks the selection model.
- **Its icon** is Erin's `os-commander`, a jewel and a flat icon.

### 6.31 DFramework Web (`web/`)

The dframework look in a browser, from Quartus's brief: React 19 and
TypeScript, built with Vite. It isn't a Gradle module, and the Java build
doesn't touch it. Its own `web/README.md` has the layout and the steps.

- **The palette's ranking is the desktop's.** `src/core/commandSearch.ts` is
  a port of `FuzzyMatcher` and `CommandSearch`, so a query ranks commands the
  same way in all three. Its tests are the Java tests' cases.
- **Erin's icons aren't committed twice.** `scripts/sync-assets.mjs` runs
  before `dev`, `build` and `test`, and copies the Spectrum SVGs, their two
  manifests and `applets/disk-doctor.json` into `public/`, byte for byte.
  `public/icons/` and `public/applets/` are in `.gitignore`. So a fresh copy
  must have the rest of the repository, and the web check runs when
  `artwork/spectrum-v2/` or `applets/` change.
- **Any static server will do.** Every address is relative (Vite's
  `base: './'`), screens are chosen after the `#`, which never reaches the
  server, and nothing in `dist/` starts with a dot, which the JDK's file
  server refuses.
- **Applet files are read as they are.** They allow `//` comments and a
  trailing comma. `src/core/applet.ts` removes both, leaving quoted text
  alone, before `JSON.parse`.
- **Opened from the Master Studios.** `WebLauncher` in `dframework-serve-core` finds
  `web/dist`, serves it on `127.0.0.1:8100` and the Master Studios' Web screens open
  the browser ([§6.27](#627-the-d-server-dframework-serve-core-dframework-serve-dframework-serve-fx)).
  A fixed port matters because the browser keeps the saved theme and icon
  set separately for each address. The screens look again each time
  they're shown, so a build made while a Master Studio runs is found. `Built` also
  notes a source newer than `dist/index.html` (`web/src`, `package.json`,
  the lock file, `gradle.properties` and so on): a `git pull` gives the
  files it changes the time of the pull, so an old build says so. Dale's
  Windows copy once served a build from before #46 without a word.
- **What a page can and can't do.** A web page can't run programs, read
  files or the GPG keyring, or open a TLS or DNS connection of its own, and
  mustn't be able to, or any website could. So DFramework Web never tries,
  and never guesses: `src/core/localApi.ts` asks one fixed, relative
  address, `./dframework-api/status`, once per page, and shares the answer.
  A 404, an answer that isn't JSON, or no answer means there's no local
  bridge. The answer says what's offered (`localDig`, `digFound`, `certs`,
  `sigKeys`, `gpgFound`, `missingGpg`); a Master Studio from before 4.4.0 sends only
  the first two, and the page reads that as "Local dig only".
- **Local and In-browser.** `src/shell/ModeSwitch.tsx` is the choice each
  Cartridge shows, in DNS Dig's style (DNS Dig keeps its own, unchanged).
  Local is off, with the reason, when the bridge isn't there. Each
  Cartridge's choice is remembered under `dframework-web.mode.<id>`; with
  none, Local is used when it's there.
- **The local bridge.** The Master Studios give `WebLauncher` a
  `WebApi` (module `dframework-web-api`), which it answers at
  `/dframework-api/` beside the files. `DServer` takes it through a
  package-private `start`, so the D Server plugin stays a plain file server.
  It's a module of its own so that the D Server's engine needn't depend on
  the Cartridges' engines. Every address is GET, does one fixed job with a
  desktop engine, reads its query with `Query` (unknown or repeated
  parameters refused), runs at most two at once (429 after that), and is
  audited as the desktop audits it, with `"via": "DFramework Web"`:
  - **`dig`, `dig/stop`:** Local dig, below.
  - **`certs?address=…`:** `CertsEndpoint` reads the address by the
    desktop field's own rule (`CertTarget.filter()`, then
    `CertTarget.parse`), so it takes what the desktop's field takes, a URL
    included, rather than a separate host and port. `CertInspector` does the
    rest, with its own time limit, and the answer is `CertsReport`'s words:
    the status line and tone, the connection, and for each certificate its
    role, names, expiry and tone, key, SHA-256, PEM and detail rows.
  - **`sig/keys`, `sig/key?fingerprint=…`:** `SigEndpoint` lists the keyring
    with `GpgKeyring.list` and `SigSetup.current()`, as the Keys tab does
    (with no keyring folder, nothing runs, so asking never makes one), and
    shows a public key with `GpgKeyring.show` (`--armor --export`). The
    fingerprint must be 40 or 64 hex digits and a public key on the
    keyring. A private key is refused with `GpgReport.PRIVATE_NOT_SHOWN`,
    and the page doesn't ask for one anyway.

  How every address is guarded, and the rest of Local dig:
  - **Who may ask.** GET only, from 127.0.0.1, with a `Host` of `127.0.0.1`
    or `localhost` and this port, so a page on another name pointed at
    127.0.0.1 (DNS rebinding) is refused, and no `Origin` but its own. No
    `Access-Control-Allow-Origin` is ever sent.
  - **What may be asked.** `DigEndpoint` refuses unknown or repeated
    parameters, and checks the rest with `DigInput`, `DigOptions.TYPES` and
    the `DigOptions.Flag` names. There are no free flags. `DigCommand` builds
    the arguments, and `CommandRunner` runs them without a shell, two at once
    at most, 5,000 lines at most, and stopped after 60 seconds, or sooner
    for a short timeout.
  - **What comes back.** The command as displayed, the exit code, the lines,
    and `DigOutput`'s records with `DigReport`'s status line, so the page
    needs no dig parser of its own. A missing `dig` is a JSON answer with
    `DigReport.MISSING_DIG`, not an error page.
  - **Stop** names the lookup by the run id the page chose
    (`dig/stop?run=…`), and cancels its `CommandRunner`, so `dig` itself
    stops. Each lookup is audited under `com.dframework.dig`, with
    `"via": "DFramework Web"`. Refusals aren't recorded.
  - **The page** finds it with a relative address
    (`./dframework-api/status`), so it works in a folder. A 404, a page that
    isn't JSON or no network means it isn't there.
- **Online dig** asks Cloudflare (`Accept: application/dns-json`, which it
  needs) or Google, which both allow any site to read the answer. Reverse
  lookups ask for the `in-addr.arpa` or `ip6.arpa` name. An IPv6 address
  must expand to its 32 hex digits first, which the desktop's rule doesn't
  check, so the web checks it too. Trace, TCP and No recursion are off,
  because DNS-over-HTTPS can't do them (`rd=0` is ignored).
- **Signature Manager's hash check** (`src/screens/SigScreen.tsx`,
  `src/cartridges/sig/`) reads the chosen or dropped file with
  `Blob.slice` a megabyte at a time, so nothing is uploaded. The browser's
  `crypto.subtle` can only hash a whole buffer and has no MD5 or SHA-3, so
  the hashing is `@noble/hashes` (audited, no dependencies of its own).
  Reading pasted hashes and checksum files is a port of the Java engine
  with the same sentences, and its tests reuse the Java tests' "abc"
  vectors.
- **GPG signatures in the browser** (`src/cartridges/sig/gpgVerify.ts`) use
  OpenPGP.js 6.3.3 (LGPL-3.0-or-later, used unmodified as a library), the
  OpenPGP library Proton Mail maintains; its one dependency is
  `eckey-utils`. It checks a detached signature, armoured or binary, against
  the key file chosen, never a keyring, streaming the file through
  `createMessage({ binary: stream })` a piece at a time with progress and
  Stop. It's loaded with a dynamic `import()`, so it's a chunk of its own
  (388 KB, 130 KB gzipped), fetched only when **Verify** is pressed; the
  page itself grew from 313 KB to 346 KB in this release (99 KB to 110 KB
  gzipped), with both Cartridges and the bridge code. Verdicts follow
  `GpgReport`'s words for a temporary keyring: good (with the fingerprint
  reminder), bad, signing key not found, expired or revoked (worked out
  after a match, as gpg's `EXPKEYSIG` and `REVKEYSIG` are), and couldn't
  check (clearsigned or inline messages, private keys, not a signature).
  OpenPGP.js needs WebCrypto, which browsers give only to secure contexts
  (https, `localhost`, `127.0.0.1`); on plain http from elsewhere the tab
  says so before anything is chosen. Its tests run in plain Node (OpenPGP.js
  checks its data is a `Uint8Array` of its own realm, which jsdom's isn't)
  against signatures and keys made with gpg 2.4 in a throwaway keyring:
  `src/cartridges/sig/samples/gpg/`, public keys only.
- **Certificate Inspector in the browser** (`src/screens/CertsScreen.tsx`,
  `src/cartridges/certs/`). In-browser, pasted PEM or chosen files (PEM,
  several, or DER) are read by `x509.ts`, DFramework's own reader of about
  400 lines, rather than a library such as PKI.js: a certificate is a fixed
  DER structure, the desktop shows a short list of its fields, and it must
  work on plain-http pages, where `crypto.subtle` is missing (SHA-256 comes
  from `@noble/hashes`). It reads and doesn't verify, and says so. Names
  are written as Java's `X500Principal` writes RFC 2253 (keywords CN, C, L,
  ST, O, OU, STREET, DC and UID; anything else as `oid=#hex`), IPv6 names
  in Java's long form, and keys and signature algorithms in Java's words.
  `WebSamplesTest` (certs-core) writes what `CertInfo` says of each sample
  in `src/cartridges/certs/samples/` to `expected.json` and checks it stays
  true; `x509.test.ts` checks the reader gives the same, field for field.
  Local is the bridge's `certs`, so trust is checked only there. There's no
  Certificate Transparency lookup.
- **The colours** are FlatLaf Light's and Dark's, as CSS variables in
  `src/styles.css`, and the font size and bar width match the Master Studios.
- **Exported App Decks** run DNS Dig, Signature Manager and Certificate
  Inspector live (`LIVE` in `src/DeckApp.tsx`); the rest are previews.
- **Not there yet:** Classic icons, the other Cartridges with live data, checking a GPG signature against the keyring in Local mode (it would mean uploading the file to Master Studio), and editing App Decks. The
  plugins' names and OS Commander's setting labels are a short copy in
  `src/core/plugins.ts` until the Java side can send them.

### 6.32 Export App Deck (`dframework-core`, `com.dframework.core.export`)

Export App Deck makes an App Deck into a zip that runs without the Master Studios and
without Gradle. The work is all in `dframework-core`, with no toolkit, so
both Meta Creators (`DExportDialog` in Swing, `FxExportDialog` in JavaFX)
and the tests call the same `AppDeckExporter.export(request, progress)`.

| Class | What it does |
|---|---|
| `AppDeckExporter` | Checks the App Deck, works in a temporary folder, moves only a finished zip into place, and deletes the folder whatever happened. `suggestedName`, `idOf` and `cannotExport(toolkit)` are for the dialogs |
| `ExportRequest`, `ExportKind`, `Toolkit`, `AdminItem` | What to export: the draft, the kind, Swing or JavaFX, the assistant, and the web Admin screens |
| `RuntimeJars` | What's on this program's class path and module path, jar by jar, and which of them a Cartridge needs |
| `ClassReferences` | The packages a class file uses, read from its constant pool |
| `Cartridges` | Which jar each Cartridge's screens are in, for one toolkit |
| `Desktop`, `Native`, `Web` | The three kinds |
| `OwnProgram`, `OwnExport` | An App Deck that's a program of its own, such as DPaint, and what its export window and web server ask: which kinds can be made, why not, and the export |
| `OwnPrograms` | The one list of them, `all()`: Tracker Three, DScribbler, DVisualiser, DPaint and Office |
| `OwnWeb`, `OwnSite` | The web kind of one with its own page and server, and where its built page is |
| `OwnReadme`, `AppIcon` | Its `README.txt`, as numbered steps, and its icon as a .png, .ico or .icns for jpackage |
| `ExportZip` | Writes the zip: safe entry names, and the executable flag kept |
| `AppDeckFile` | Where a runner finds its App Deck, its `--check`, and the `cartridges` folder beside it (`prepare`), where built Cartridges' designs go |
| `NativeTools` | jlink and jpackage in the running Java, and this system's name |
| `WebBuild` | Where DFramework Web's build is. The Master Studios pass it in from `WebLauncher.forExport`, so the Meta Creator needs nothing of the D Server |
| `ExportText`, `OpenFolder` | The dialogs' shared words, and opening a folder without AWT (JavaFX has no way of its own) |

**Checking first.** `AppletCheck.check` as Save does, refusing errors. A
Cartridge that isn't installed here is refused too, though Save only warns
of it, because the export couldn't include it. Then the file is written with
`AppletWriter` and read back with `AppletReader`, so the export holds the
file exactly as the runner will read it.

**How the jars are chosen**
1. **What's on the path.** `RuntimeJars.ofThisProgram` reads
   `java.class.path` and `jdk.module.path`. Each entry is a jar (a release
   download's `lib/`), a folder of jars (a module path can name one), or a
   folder of classes (a Gradle build). A Gradle project's
   `build/classes/java/main` and `build/resources/main` are one unit, which
   the export turns into a jar named as the project's own would be, such as
   `dframework-os-4.3.0.jar`, so the services file comes along.
2. **The Cartridges.** For each Cartridge on the bar, the plugin's class
   says which jar it came from, from its `CodeSource`. Cartridges of the
   other toolkit (Swing ones in the JavaFX Master Studio) aren't running: their jars'
   service files (`META-INF/services`, or `provides` in a module-info) name
   their classes. Each is made in a throwaway `URLClassLoader` only to ask
   its `id()`.
3. **What they need, until there's nothing more.** From the runner's jar
   (`dframework-swing` or `dframework-fx`), the Cartridges' jars, and
   `dframework-ai` if the assistant was asked for, `RuntimeJars.needs`
   follows two things. One is every package their classes name: each
   `Class` constant, and each type in a descriptor or generic signature,
   read by `ClassReferences` as jdeps does, but without running anything.
   The other is every module their module-info `requires`. A jar without a
   module-info, such as Joda-Time's, answers to its automatic module name,
   as Java gives it on the module path: `Automatic-Module-Name` from its
   manifest, or else one made from the file name (`joda-time-2.14.4.jar`
   is `joda.time`, so `requires org.joda.time` needs the manifest's). Before
   4.4.0 such a jar was found by its packages only, so a `requires` of one
   stopped the export: Time in Java couldn't be exported. Multi-release
   jars are read for this Java's version. A package in a
   jar here brings that jar. A package in the JDK is noted for jlink. A
   missing `com.dframework` package, or a missing required module, stops the
   export with its name. A library's other missing packages are left alone,
   because libraries often mention optional ones. And since 4.4.1, a module that
   `uses` one of the JDK's own services, such as `java.sql.Driver`, brings
   every jar here that provides it, as Java's service binding would: that's
   how Connectors Demo's JDBC drivers come along, MySQL's included, which
   has no module name and nothing else names. DFramework's own services
   (Cartridges, the assistant) aren't bound this way: those are chosen.
4. **Never included:** the Master Studios' own jars, and anything nothing uses, such
   as the other Cartridges, and the D Server
   and the local web API unless the D Server is on the bar. The assistant and
   the Anthropic SDK are found only through `ServiceLoader`, so they're left
   out unless asked for. Kunststoff is named only as text too, but a Swing
   export always has it, for its Theme menu.

So Disk Doctor's Swing zip has `dframework-core`, `dframework-swing`,
FlatLaf, Kunststoff, `dframework-os` with `dframework-os-core`, and `dframework-apps` with
`dframework-apps-core`. Its JavaFX zip has `dframework-fx`, AtlantaFX,
JavaFX's three jars for this system, and the `-fx` Cartridges with the
same two engines.

**App Decks that are programs of their own.** An `ExportRequest` can have an `OwnProgram`: an id, a name, an icon, a
main class for each toolkit, and, if it has a web version, its server's main class, page and port. The same
`AppDeckExporter` then starts from the jar with that class (`RuntimeJars.withClass`) in place of the runner, so the
copy has its own menus, About and questions.

- **On the desktop**, both toolkits' run on the class path, with the export's App Deck in the `dframework.appdeck`
  property. The program asks `AppDeckFile.given` for it. A native image gets the program's icon.
- **On the web**, the zip is `<id>-web/`, with `lib/` for the server and what it needs, `site/` for its page, and `run.sh`
  and `run.bat`, which start the server with `--open`. `OwnSite.copy` takes the page's folder, the icons, and only
  the files in `assets/` that the page names, or that those name.
- **`OwnExport`** is what the program holds. `DOwnExportDialog` and `FxOwnExportDialog` show it, and a web server
  answers with it. A kind whose parts aren't on the class path says so, as in an exported copy with no web server in it.
- **From Master Studio**, `DeckScreen` and `DeckPage` have **Export…** for every program in `OwnPrograms.all()`. The App
  Decks' jars are kept apart from Master Studio's, so `OwnExport.beside` takes the class paths that `StandaloneDeck` starts them
  with, and `ExportRequest.classPath` tells the exporter to use those: every jar on the path goes in, and none of Master Studio's.
  The App Deck file is read from the program's own jar. It works from the repository, where the paths come from Gradle's `run`
  task, and from a download, where they're the folders beside `lib/`.
- **`README.txt`** (`OwnReadme`) has the program's own `Topic`s, such as Tracker Three's first login, and says where its data is kept.
- **A native image** has the locale data for en-GB as well as Java's own, so dates look as they do from an installed Java.
- **To put Export in an App Deck's own menu**, as DPaint does: put its web server on the desktop versions' run time class path,
  and open the dialog from its menu with `OwnExport.onDesktop`.

#### The standard for a new App Deck

Every App Deck that runs on its own meets this from its first version. `DeckStandardTest` and the two `DeckExportTest`s, in the
Master Studios' modules, check each one in the list, and need no change for a new one unless noted.

| It has | How | Checked by |
|---|---|---|
| **Swing, JavaFX and browser versions** | Modules `dframework-x`, `dframework-x-fx` and `dframework-x-web`, over `dframework-x-core`, and a page in `web/x` | `DeckStandardTest` |
| **A place in the list** | An `OwnProgram` in `OwnPrograms.all()`: id, name, icon, a line about it, main classes, server, page, port, and where it keeps its data. Both Master Studios then have its screen, with Open, Open in browser and Export… | `DeckStandardTest`, which compares the list with the modules |
| **Its own port** | Not 8000 (the D Server), 8100 (DFramework Web), or another App Deck's: 8200, 8300, 8400, 8500 and 8600 are taken. The server knows `--port`, `--open` and `--no-open`, and answers only this computer unless told otherwise | `DeckStandardTest` |
| **Help** | A `help.md` in the core module, a `deckHelp { chapter = "…" }` naming its User Guide chapter, and a `Help.DECK`, as below. It opens with <kbd>F1</kbd>, a Help button, the Help menu and the Outlook bar, and never loses what someone is doing | `DeckStandardTest` for the text, the chapter and the links, in the Swing and web versions; the JavaFX Master Studio's `DeckExportTest` for JavaFX's. Both `DeckExportTest`s open it in each copy |
| **An optional login** | A `DeckLogin` in its `OwnProgram`, and the shared windows and gate, as below. It starts off when it runs locally, unless its own brief says it needs one. When other computers can connect, there's always a login. Say in its help and its chapter how to turn it on, and that it doesn't encrypt the files | `DeckStandardTest` for the choice and the help. Both `DeckExportTest`s open each copy without one, turn it on, log in, turn it off, and look for users and passwords in an export |
| **Hosted mode** | `Hosting.read` in its server's `main`, `HostedDoor.on` round its pages and API, and its folder from `HostedFolder`, as below. In its `OwnProgram.Server`, what becomes of someone's work on a host, which the login page says. A line in `container/start.sh` and in the `Dockerfile`, a case in `container/check.sh`, and a column in `docs/HOSTING.md` | `DeckStandardTest`, which starts each server from its jars in hosted mode. `HostedCheck`, in its web tests. The `container` check on GitHub |
| **About** | Its version and the Image 7 Synthetics logo, on the Help menu and the Outlook bar | `DeckExportTest`, in the copies |
| **All three kinds of export** | Nothing to write: the shared exporter makes them | `DeckExportTest`, which makes each and runs it |
| **Export inside it** | One call to the shared export window on the File menu and in the Outlook bar's Admin group, and `export` in its server and page, as below | `DeckExportTest`: each copy opens it both ways, and makes another copy with it, which is run too. Its web test for the server |
| **A how-to in each zip** | Nothing to write but its `data` text, and a `Topic` for anything unusual, such as a login | `DeckExportTest` |
| **Nobody's own data, settings or keys in an export** | Keep them in the home folder or the preferences, never beside the jars or in them | `DeckExportTest`, which plants some and looks for them |
| **A question before it closes on unsaved work** | If it has work that can be unsaved | A line in each `DeckProbe` |

`DeckExportTest` uses each copy for its main job. What that job is can't be guessed, so a new App Deck needs its own case in the
two `DeckProbe`s: until it has one, the test fails and says so.

The build finds App Decks by their modules' names (`dframework.app-decks` in `buildSrc`), and gives both Master Studios their
jars, their folders in the downloads and their tests' paths. `settings.gradle.kts` has to name the modules, and `web/vite.config.ts`
the page, with its server for `npm run dev`; nothing else in the build does.

All five App Decks, Tracker Three, DScribbler, DVisualiser, DPaint and Office, meet it.

**The online help** is shared. An App Deck brings its words, and nothing else:

- **The words** are `help.md` in its core module, beside a `Help` class whose `DECK` is a `DeckHelp` (`dframework-kb-core`). Each
  level 3 heading is a topic, and each topic links to a heading in the User Guide's chapter (`guide#the-heading`).
- **The chapter** is cut from `docs/USER_GUIDE.md` by the build. The core module applies `dframework.deck-help` (in `buildSrc`) and
  names the chapter, so there's no second copy to keep up. Links out of the chapter become plain words.
- **`DeckHelp.problems()`** lists what's wrong: a missing title or chapter, a topic with no link to the guide, or a link to a heading
  that isn't there. Each App Deck's `HelpTest` and the standard's tests ask it.
- **`HelpWindow`** (`dframework-kb`) and **`FxHelpWindow`** (`dframework-kb-fx`) show it, with `addToMenu`, `addToBar`, `button` and,
  for a login, `openWithF1`. The window doesn't hold up the App Deck, and belongs to the window it was opened from, so it works over
  a login that does.
- **In a browser**, the server answers `help` with `DeckHelp.pages()`, and `web/src/help` has the panel (`HelpPanel`) and `useHelp`,
  which opens it with F1 and puts the keyboard back where it was when it closes. Tracker Three's server answers `help` before
  anyone has logged in.
- **Tracker Three's Outlook bar** has it in a Help group of its own, added after the bar is cut down to what someone's access level
  allows, so everyone has it.

**The optional login** is `com.dframework.core.login`, in `dframework-core`, with no toolkit in it:

- **`DeckLogin`**, in the `OwnProgram`, is the App Deck's choice: `NONE`; `OFFERED`, which is off until someone turns it on;
  `OFFERED_TO_OWNER`, where only the owner can log in, as in DScribbler; one that's always on; or `ITS_OWN`, as Tracker Three has.
  `withLevels` adds levels to Owner and User.
- **`Logins`** keeps the setting and the people in `~/.dframework/<id>/login.json`, readable only by its owner, with passwords as
  PBKDF2 hashes (`Passwords`). Swing, JavaFX and the web server read it afresh each time, so a change in one reaches the others. If it can't be
  read, nobody gets in. Each login has a stamp, which changes with the password and when someone is turned off or on, and that ends their
  other logins.
- **`LoginDesk`** is what's on the screen, and what each button does, in the same words everywhere. `DLogin` (Swing), `FxLogin`
  (JavaFX) and `web/src/login` (`LoginGate`) only draw it. On the desktop, call `enter()` before the window opens and `addTo` once it
  has. In a page, put `LoginGate` round the App Deck.
- **`WebLogin`** guards a server: ask it `refusal`, for a request from another computer when only this one may connect, then `enter`,
  on every request but the login's, the help's, the logo's and the program's name. It uses `WebSessions` (a random cookie, new at each login) and
  `Waits` (after five wrong passwords). Tracker Three uses those two and `Passwords` with its own users and access levels.
- **When other computers can connect** (`--network`, or `--proxy` behind a web server on the same computer), there's always a login. The server
  won't start until an owner has a password, from `DFRAMEWORK_OWNER_PASSWORD` or the file that `DFRAMEWORK_OWNER_PASSWORD_FILE`
  names (`OwnerSetting`), so nobody can claim it by getting there first.
- **To keep people's work apart**, `Who.place()` names whose it is: empty for the owner, which is also where work is without a login, so
  turning it on or off moves nothing. `LoginNow.folder` gives the desktop versions each person's folder. DPaint's server refuses a
  picture that's someone else's.
- **An export** carries only the choice in the program. The people are in the home folder, which no export reads.

**Hosted mode** is for a cloud host, or any computer with a proxy in front that does HTTPS. [HOSTING.md](HOSTING.md) is the guide to using it.

- **`Hosting`** (`com.dframework.core.host`, in `dframework-core`) is its settings, from environment variables only. `read` gives nothing unless
  `DFRAMEWORK_HOSTED` is `yes`, and otherwise lists every missing or wrong setting at once. Nothing in it, or in the App Decks, knows which host it's on.
  When it's on, it takes the place of `--port`, `--network`, `--proxy` and `--open`, which still work as they did without it.
- **`HostedFolder`** is the App Deck's own folder in the storage. It has to exist and take a trial write, and `hosted.lock` in it lets
  only one copy use it. A second copy refuses to start.
- **`HostedDoor`** (`dframework-host`) is a filter in front of everything. A `Host` that isn't in the settings gets 421. `X-Forwarded-Proto: http` is sent to HTTPS.
  What's too large gets 413, and once 70% of the memory is in use, whatever needs more gets 507, while saving still works. The health check, `/health`, is beside it and answers any `Host`.
- **`Callers`** makes a `WebLogin.Caller` of a request. In hosted mode the visitor's address is the **last** one in the host's header, over
  all its lines, as that's the one the proxy added: anything before it, a visitor can make up. An IPv6 address counts by its first 64 bits, as one person has all of the rest.
- **The login** is always on (`Reach.HOSTED`). The cookie is `Secure`, except for `localhost`, where the container is tried without HTTPS. An open
  page's regular "I'm here" doesn't count as doing something, so someone away is logged out. The owner gets in even when it's full.
- **Tracker Three's** preferences go in its folder too (`java.util.prefs.userRoot`), and in a new database the first who can add users takes the owner's name (`TrackerStore.readyForHosting`).
- **Export** answers 403, and the pages leave it off the Outlook bar (`mayExport` in `info`). A host's copy has no sources or JDK to make one from, and it would let anyone with the owner's login take up its memory.
- **The container** is `Dockerfile` and `container/start.sh`. It builds from a fresh copy, with the four in one image, and runs as user 10001. The script chooses
  the main class, refuses a data folder that's part of the container itself, and, if the host starts it as root, hands the folder over and becomes 10001 before Java starts.
- **`container/check.sh IMAGE`** runs all four as a host does: what they refuse, their main jobs, replacing the container, and storage that belongs to root.

**The export inside each** is shared as well:

- **On the desktop**, `DOwnExportDialog` and `FxOwnExportDialog` have `of(program, main, deck)`, `addToMenu` and `addToBar`. The
  desktop versions have their `-web` module on their run time class path only so that it can go in a web zip.
- **In a browser**, the server answers `GET export` with `OwnExport.describe()` and `POST export?kind=WEB` with
  `OwnExport.send`, which makes the zip in a temporary folder, one at a time, and deletes it. `web/src/export` has the panel.
- **Tracker Three's** needs `AccessFlag.ADMIN_BAR`, as the Admin group's screens do, and its server checks it: 401 or 403
  otherwise. It exports the whole App Deck, not the bar cut down to the session.
- **What goes in** is what the program's classes name, and any jar that provides one of the JDK's own services
  (`RuntimeJars.jdkProviders`). Woodstox, the XML reader behind Tracker Three's reports, is found only that way.

**The runners.** `DAppletRunner` (Swing, beside `DApplet`) and
`FxAppletRunner` (JavaFX, beside `FxApplet`) read one App Deck file and open
it, without Master Studio. The file is the one given on the command line, or the
`dframework.appdeck` property, or the one `.json` in an `applets` folder
beside the runner's jar. `--check` reads it and says whether each Cartridge
is found, without opening a window. The tests use it to start real
exports. Swing starts on the class path (`-cp "lib/*"`). JavaFX starts on
the module path with `--add-modules=ALL-MODULE-PATH`, because no module
requires the Cartridges.

**The zip.** `ExportZip` uses Java's zip file system with
`enablePosixFileAttributes`, which stores Unix permissions, so `run.sh` and
the native launchers stay executable after unzipping, even when the zip was
made on Windows. `ZipOutputStream` can't store them. Entry names are
relative, with forward slashes, and never have `..`, a drive letter or a
backslash. `run.bat` is written with CRLF line endings.

**How the native image is made**
1. **jlink** makes a runtime of the JDK modules the jars use, plus three
   that no class names: `jdk.crypto.ec`, the elliptic-curve ciphers TLS
   needs; `jdk.zipfs`; and `jdk.compiler` wherever `javax.tools` is used.
   It's run with `--strip-debug --no-header-files --no-man-pages`. Disk
   Doctor in Swing needs `java.base`, `java.datatransfer`, `java.desktop`,
   `java.logging` and `java.prefs`.
2. **jpackage** `--type app-image` with `--runtime-image`. Swing uses
   `--input lib --main-jar dframework-swing-….jar --main-class DAppletRunner`.
   JavaFX uses `--module-path lib --module com.dframework.fx/…FxAppletRunner`
   with `--java-options --add-modules=ALL-MODULE-PATH`. JavaFX's own jars,
   and AtlantaFX, an automatic module, go on the module path as jars: jlink
   can't take automatic modules.
3. **The App Deck's file** goes in through `--input`, into the app's own
   folder, with a `cartridges` folder beside it for built Cartridges'
   designs. The launcher passes `-Ddframework.appdeck=$APPDIR/<id>.json`.
4. Both tools come from `java.home`, `jpackage.exe` on Windows. They're
   started with an argument list, never a shell, and every line they print
   goes to the dialog. If either is missing, the native kind is turned off,
   with the reason. jpackage only makes images for the system it runs on,
   so the zip is named for it, such as `disk-doctor-swing-linux-x64.zip`.
   It isn't signed or notarised.

**The web zip.** A copy of `web/dist` as built (no Node runs) with
`app-deck.json` beside `index.html`, and `export.json` with the Admin
screens chosen, the version and the date. On the page, `src/core/deck.ts`
asks for `./app-deck.json` before anything is drawn. A 404, an HTML page
(from a server that answers everything with `index.html`) or no answer
means the usual app. Anything else opens `DeckApp`. `export.json` can't
remove Settings, About or the Plugin Manager. The App Deck's settings, its
switched-off Cartridges, and Backups' files use its own keys,
`dframework-web.deck.<id>.…`.

**Tests.** The Master Studios' `AppDeckExportTest`s make real zips of every kind
from the test class path, open them, and start the desktop and native ones
with only their own jars, using `--check`. Where the running Java has jlink
and jpackage, as Gradle's toolchain JDK does on GitHub, they make real app
images on Linux, Windows and macOS. With the assistant, `AssistantProbe`
finds it and asks it something, with `ANTHROPIC_BASE_URL` pointed at a
closed port on this computer. The question only fails to connect, which
shows the SDK is all there: a missing class would fail differently.
`ExportPartsTest` covers class reading, folders made into jars, entry
names, permissions, and a Java without jlink or jpackage.

### 6.33 Signature Manager (`dframework-sig-core`, `dframework-sig`, `dframework-sig-fx`)

The ninth plugin, from Quartus's brief and Dale's idea: check a download
against the hash or GPG signature its publisher gives, and list the keys on
the GPG keyring. V1 only checks. It never writes to the files it reads, and
never imports, exports, signs or trusts anything on the person's keyring.

**Hashes.**

- **Java does the hashing.** `FileHasher` reads the file through a
  read-only channel, 1 MiB at a time, into `MessageDigest`, so a file of any
  size fits in memory. It reports bytes read against the size, and checks a
  cancel flag between chunks; a cancelled check throws, so there's never a
  partial hash. All eleven algorithms are in every JDK 21: SHA-256, -512,
  -384, -224, -1, -512/256, SHA3-256, -512, -384, -224 and MD5.
  `HashCheck.run` wraps it with the file checks (exists, a file, readable)
  and gives Pass, Mismatch, Computed, Cancelled or Couldn't read.
- **Reading names.** `HashAlgorithm.fromName` takes what tools write:
  `sha256sum`, `SHA256SUMS`, `SHA2-256`, `SHA3_384`, `SHA512/256`. It once
  read every `SHA384` as SHA-3, because both start "SHA3"; SHA-3 is now
  `SHA-?3[-_]` only.
- **Reading what's pasted.** `ExpectedHash.read` accepts the hash alone,
  groups split by spaces, colons or dashes, a `sha256sum` line, a BSD line
  (`SHA256 (name) = hash`), or several lines, from which the chosen file's
  is taken. `ChecksumLine` undoes GNU's backslash escaping of odd names.
  `problemWith` and `nameWarning` give the sentences the screens show as
  you type.
- **Checksum files.** `ChecksumFile` reads at most 1 MiB, skips comments,
  blank lines and a clearsigned file's PGP wrapping, matches by the last
  part of the name (exactly, then ignoring case), and suggests the
  algorithm from the file's name, its BSD lines, or its hashes' length.
  `Beside` offers the signature and checksum files next to a download,
  including folder-wide ones such as `SHA256SUMS`, `SHASUMS256.txt` and
  Fedora's `*-CHECKSUM`. Offering never loads.
- **Under the hood** shows `HashReport.command`: `sha256sum` and friends on
  Linux, `shasum -a` on macOS, `certutil -hashfile` on Windows, and
  `openssl dgst` for what those lack.

**How gpg is found and run.**

- `Gpg.find` looks on the `PATH`, then where GnuPG installs on Windows
  (`GnuPG\bin`, `Gpg4win\bin`) and macOS (Homebrew, MacGPG2), and runs
  `gpg --version`, which never creates a keyring. On Windows it passes over
  the gpg that comes with Git for Windows (or MSYS2), found in a `usr\bin`
  folder: that one reads `C:\...` paths as relative ones, so it can't check
  a file. `Gpg.keyringHome` is
  `GNUPGHOME`, else `%APPDATA%\gnupg` or `~/.gnupg`.
- `GpgCommands` builds argument lists only, never a shell line, with full
  paths. Every command has `--batch --no-tty`, so gpg never asks anything.
  Verifying adds:
  - `--no-auto-check-trustdb`. Without it a verify rewrites
    `trustdb.gpg`, which would change the person's keyring folder. With it
    the files stay byte-for-byte the same (only lock files come and go).
    The price is that a stale trust database can report a trusted key as
    `TRUST_UNDEFINED`, or give no trust line at all; the wording then
    suggests `gpg --check-trustdb`, and Signature Manager doesn't run it.
  - `--no-auto-key-retrieve`, so gpg never fetches a key from the internet.
  - `--status-fd 1`, so the verdict comes from gpg's machine-readable
    status lines rather than its English.
- **No keyring, no run.** `gpg --verify` against an empty folder creates
  `pubring.kbx`. So Mode A runs only when `Gpg.hasKeyring` finds
  `pubring.kbx`, `pubring.gpg` or `public-keys.d`; otherwise it says there's
  no keyring, which reads as "Signing key not found".
- **Mode B, a key file.** `SignatureCheck` makes a temporary folder
  (`rwx------` where POSIX allows; in `/tmp` on macOS, where gpg-agent's
  sockets live in the keyring folder and a socket's path may be at most 104
  characters), runs `gpg --homedir T --import key`
  (it must report `IMPORT_OK`, or the file isn't a key), then verifies with
  `--homedir T`. In `finally`, whatever happened, it stops the gpg-agent
  that import started (`gpgconf --homedir T --kill all`), removes the agent's
  socket folder under `/run/user/…/gnupg` (`gpgconf --remove-socketdir`),
  and deletes the folder, retrying briefly for Windows. Without the first
  two, each check left an agent running and a socket folder behind. If the
  folder still can't be deleted, the result says where it is.
- `GpgRunner` runs each command with a fresh `CommandRunner`, at most 5,000
  lines, and a 60-second limit from a scheduled task that cancels it; Stop
  cancels the same way. The tidy-up runs with its own 10-second runner, so
  it still happens after Stop.

**Reading the status lines.** `GpgVerdict.read` looks at the
`[GNUPG:]` lines alone:

| Lines | Verdict |
|---|---|
| `BADSIG` | Bad signature (checked first: it wins over everything else) |
| `EXPKEYSIG`, `REVKEYSIG`, `EXPSIG`, `KEYREVOKED` | Expired or revoked |
| `GOODSIG` and `VALIDSIG`, with `TRUST_ULTIMATE` or `TRUST_FULLY` | Good, trusted |
| `GOODSIG` and `VALIDSIG`, with `TRUST_UNDEFINED`, `TRUST_MARGINAL`, `TRUST_NEVER` or none | Good, not trusted (or "from the chosen key", in a temporary keyring) |
| `ERRSIG` with code 9, or `NO_PUBKEY` | Signing key not found |
| anything else, such as `NODATA` | Couldn't check, with gpg's output |

The signer comes from `GOODSIG`, the fingerprint from `VALIDSIG` (field 1,
or the primary key's in field 10), and the date from `VALIDSIG`'s
timestamp, in seconds or ISO form. A clearsigned or inline-signed file is
spotted before gpg runs.

**The Keys tab.** `GpgKeyring.list` runs `gpg --list-keys` and
`--list-secret-keys` with `--with-colons --fixed-list-mode --with-fingerprint`,
and `GpgKey.read` reads the colon records: `pub`/`sec` start a key, `fpr`
and `uid` follow (with `\x3a` and the like unescaped), field 2 gives
expired or revoked, and field 15 says whether a secret key is really here,
a stub (`#`) or on a smartcard. Opening a public key runs `gpg --armor
--export <fingerprint>` (a hex fingerprint only, so nothing else can be
passed) and shows the text; it reads the keyring but doesn't change it.
This one `--export` is a decision outside the brief's "never export", taken
because Dale asked to see a key: the text goes to the screen only, never a
file. Private keys are never exported: `--export-secret-keys` appears
nowhere, and their window shows details only. Icons are Erin's `key` and
`lock`.

**Audit.** Each hash check (`hash`), each signature check (`verify`: the
file, signature, key file, temporary keyring yes or no, outcome) and each
gpg command (`gpg`: the command, exit code, time) is recorded, cancelled and
failed ones included. Never a file's contents.

**Screens.** The same in both toolkits: *File to check* (which takes a
dropped file), the Hash check, GPG signature and Keys tabs, and *Under the
hood*, whose caption and command follow the tab. Wrapped sentences are
`JTextArea`s rather than HTML labels in Swing, so they fit the window's
width. Its icon for now is Erin's `shield`.

### 6.34 Connectors Demo (`dframework-connectors-core`, `dframework-connectors`, `dframework-connectors-fx`)

The tenth plugin, from Quartus's brief: two connectors to try, a SQL one
and a REST API one, each with something on this computer to talk to. It's
always called "Connectors Demo" on screen and in these documents: it
demonstrates connectors, and isn't a connector framework. Desktop only;
DFramework Web knows its name and icon (`web/src/core/plugins.ts`) so App
Deck previews show it.

**The engine** (`com.dframework.connectors`, no user interface):

- **`DbTarget`** is where to connect, without the password: the kind
  (`DatabaseKind`: SQLite, PostgreSQL 5432, MySQL 3306), host, port,
  database and user, or the SQLite file. `jdbcUrl()` never holds the
  password; `properties(password, readOnly)` is the only place it goes,
  handed to `DriverManager.getConnection(url, Properties)`. `problem()`
  checks the details before anything is sent (host and database names are
  limited to safe characters, the port to 1–65535).
- **Time limits.** PostgreSQL gets `connectTimeout` and `loginTimeout` of 5
  seconds, MySQL `connectTimeout` of 5000 ms; a statement gets
  `setQueryTimeout(60)`. A closed port answers at once; an address that
  drops packets takes the 5 seconds.
- **Read-only, twice.** The connection: SQLite's `open_mode` is
  `SQLITE_OPEN_READONLY` (1), PostgreSQL gets `readOnly=true` and
  `readOnlyMode=always` (so it holds with auto-commit too), and both servers
  get `Connection.setReadOnly(true)`. And `StatementGuard`, before
  anything is sent: it blanks quoted strings, quoted names, `$$` blocks and
  comments, then allows one statement only, and while read-only only one
  whose first word reads (`SELECT`, `WITH`, `EXPLAIN`, `VALUES`, `TABLE`,
  `SHOW`, `DESCRIBE`, and `PRAGMA` with a name from a read-only list and no
  `=`). Words that change data or structure (`INSERT`, `DELETE`, `INTO`,
  `CREATE`, `ATTACH`, `SET` and so on) are refused anywhere in it, unless
  followed by `(`, which makes them a function, such as `replace(…)`.
  **It's a guard for a demo, not a security boundary**: a SQL dialect has
  more ways to write a change than a list of words can know. The
  connection's own read-only mode is the stronger of the two, and a real
  connector should rely on the database's permissions.
- **`SqlSession`** is one open connection: `run(sql)` reads at most 501
  rows (`setMaxRows`), keeps 500 and says whether there were more, and
  gives every value as text (`NULL` for null). `stop()` calls
  `Statement.cancel()`, and `SqlDesk` then closes the session, so the next
  run reconnects. `close()` clears its copy of the password.
- **`SqlDesk`**, shared by both screens, keeps a session while the target,
  the password and Allow changes stay the same, and records each step.
  **`ApiDesk`** does the same for the sample API and requests.
- **Errors in words.** `SqlProblem` has a kind (Refused, Connect, Query,
  Stopped) and a plain message: for a server that doesn't answer, "Couldn't
  connect to PostgreSQL at localhost:5432. Is the server running, and are
  the host, port, database, user and password right?", then the first line
  of what the driver said. `Secrets.scrub` hides the password, and anything
  shaped like `password=…`, in whatever is shown or recorded, as drivers
  sometimes repeat what they were given.
- **The sample.** `Bookshop` holds 10 authors, 21 books and 20 sales rows,
  all long out of copyright. `SampleDatabase` writes them to
  `~/.dframework/connectors-demo/sample.db` the first time (made under
  another name and moved into place, so a half-made file is never used),
  and `reset` makes it again. `SampleApi` serves the same data as
  hand-written JSON on the JDK's `HttpServer`, bound to the loopback address
  only, on two daemon threads. It reads GET (and HEAD), with a `genre` query
  on `/api/books` that adds `X-Total-Count` and `X-Filtered-By` headers; the
  one POST it takes is `/api/echo`, which answers 201 with the body back as a
  JSON string (read up to `ECHO_LIMIT`, 64 KB, else 413) and keeps nothing.
  Other answers are 404 and 405 as short JSON. Its
  `main` runs it alone (`./gradlew :dframework-connectors-core:runSampleApi`).
- **`RestCall`** sends one request with the JDK's `HttpClient` (redirects
  not followed, 5 seconds to connect and to answer), and shows at most
  200,000 characters of the body. `underTheHood()` writes the request as
  HTTP, with secret headers' values hidden by name (`Authorization`,
  cookies, sessions, API keys, *token*, *secret*, *password*) and any
  password or key in the address hidden.

**The drivers.** All three are in `gradle/libs.versions.toml`, used by the
engine only:

| Driver | Version | Licence | On the module path | Brings |
|---|---|---|---|---|
| `org.xerial:sqlite-jdbc` | 3.55.0.0 | Apache 2.0 | a real module, `org.xerial.sqlitejdbc` | nothing (SLF4J is optional, and not included) |
| `org.postgresql:postgresql` | 42.7.15 | BSD 2-clause | automatic, `org.postgresql.jdbc` | `checker-qual` 3.55.1 |
| `com.mysql:mysql-connector-j` | 26.10.0 | GPL 2 with the Universal FOSS Exception | no module name in its manifest; Gradle puts it on the class path | `protobuf-java` 4.36.1 |

They add about 17 MB, most of it SQLite's 12 MB, which carries a native
library for each system. The engine's module-info `requires` SQLite's and PostgreSQL's,
so they're resolved on the module path, and says `uses java.sql.Driver`.
MySQL's can't be required by name in Gradle's build, because Gradle leaves
a jar with no module name on the class path; `DriverManager` finds it there
all the same. In an export, `uses java.sql.Driver` is what brings it
(§6.32): the exporter binds the JDK's own services as Java does. In a
JavaFX export everything is on the module path, where MySQL's jar is the
automatic module `mysql.connector.j`, and it's found there too.
`DriverCheck` (a `main`) lists the drivers `DriverManager` finds, and the
export tests run it with only an export's jars, in every kind of export.

**Passwords, never kept.** The password field's text is read as a `char[]`
when Run is pressed, copied into the session, and cleared when the
connection closes. Settings hold `sql.kind`, `sql.host`, `sql.port`,
`sql.database`, `sql.user` and `rest.address`, never the password, and
never Allow changes, which starts off each time. The tests type a password
and then search the audit log, the settings, Under the hood and every
message for it.

**Audit.** `connect` (kind, host, port, database, user or file, read-only,
the JDBC URL, outcome, time, reason), `query` (the statement on one line
with the password scrubbed, the database, read-only, outcome, refused,
rows, time, reason), `request` (method, address with secrets hidden,
status, outcome, time), `sample-api-start`, `sample-api-stop` and
`reset-sample`. Never a password, a header or a body.

**Screens.** The same in both toolkits: the SQL and REST API tabs, and
*Under the hood*, which shows the connection (`ConnectorsReport.connection`:
driver, URL, every driver setting with the password as `••••••`, how it's
read-only, the limits) or the request, then a `DCommandPane` or
`FxCommandPane` with the statement or request line and the session's
`connect`, `query` and `request` entries. The SQL tab's **Clear** (beside
*Copy rows*) and the REST API tab's **Clear response** empty only what came
back, and the message, and forget the last result. The REST API tab also has
**Clear request**, which empties the request's headers and body and keeps
the method, the address and the response, and **Clear all**, which does both.
The three sit at the right of the Try row, above Send: on the request row
they left the address a fifth of its width at 1000×640. Their tooltips are
`ConnectorsReport.CLEAR_REQUEST_TIP`, `CLEAR_RESPONSE_TIP` and
`CLEAR_ALL_TIP`, so both toolkits say the same. Every Clear is off while a
query or request runs, records nothing, closes no connection, and hands the
focus to the SQL text or the address. Both are the screens' own: the engine is
unchanged. In JavaFX, Under the hood's
content scrolls, so in a 1000×640 window it takes only its share. The
screens' tests use a temporary sample database
(`ConnectorsDemoPlugin(Path)`, package-private), closed ports for the
servers, and the sample API on a free port; none needs a database server or
the internet. Its icon for now is Erin's flat `database`: there's no jewel
for it yet.

### 6.35 Substack RSS reader (`dframework-substack-core`, `dframework-substack`, `dframework-substack-fx`)

The eleventh plugin, from Quartus's brief: the public RSS feeds of the
Substack publications the reader adds, with no sign-in. It's the alternative
to the parked *Substack Viewer*, which would have signed in to read the
reader's subscriptions: Substack has no supported way for a desktop app to
do that (its Developer API covers public creator profiles only), and the
unofficial ways need a copied session cookie, which the brief ruled out.
This one never asks for a password, sends no cookies, and only reads. Desktop
only; DFramework Web knows its name and icon (`web/src/core/plugins.ts`) so
App Deck previews show it.

**The engine** (`com.dframework.substack`, no user interface):

- **`FeedAddress.feedUri`** turns what's typed into the feed's address:
  `https://` added when there's no scheme (http and https only), the host in
  small letters, and the path `/feed`. A path that already ends in `/feed` is
  kept; any other path, such as a post's `/p/…`, is dropped, because a
  publication's feed is at the top of its site. So
  `daleman1.substack.com`, `https://daleman1.substack.com/`, its feed and
  one of its posts all become `https://daleman1.substack.com/feed`, and a
  custom domain such as `www.astralcodexten.com` works the same way.
- **`HttpFeedSource`** reads a feed with the JDK's `HttpClient`: GET only,
  redirects followed, no cookie handler, a `User-Agent` naming DFramework
  and its version, 15 seconds and 10 MB at most. A 404 or 410 says nothing
  is published there, naming the address that was typed: Substack answers an
  unknown publication with a redirect to a different name first, which
  would only confuse. Tests use their own **`FeedSource`** instead.
- **`FeedParser`** reads RSS 2.0 with the JDK's DOM parser, namespace-aware,
  with secure processing on, document types refused, external entities and
  XInclude off, and no external DTD or schema access, so a feed can't make
  it read a file or fetch anything. Anything that isn't `<rss><channel>`
  is refused: a web page as "answered with a web page, not a feed", anything
  else as "didn't answer with an RSS feed". The publication's name is the
  channel's title. Each item gives a **`Post`**: title, link,
  `dc:creator`, `pubDate` (RFC 1123; a date it can't read sorts last),
  the `description` as a subtitle only, and the text from
  `content:encoded`.
- **`PostText`** turns that HTML into plain text with a small tokenizer of
  its own, never a browser or an HTML renderer, so nothing in a feed can run
  or load. Paragraphs, headings and other blocks become paragraphs; `br`
  a line break; list items lines starting with `•` (their own `<p>` stays on
  the item's line); a picture its `alt` text, as `[Picture: …]`; entities are
  decoded (named and numeric). `script`, `style`, `svg`, `form`, `button`,
  `iframe` and the like are dropped with everything inside them, and so are
  Substack's subscribe, share and button boxes, found by their classes.
  **A part post:** Substack's feed gives a paid post as its opening, or
  only `...`, followed by a last paragraph that's just a *Read more* link to
  the post. That link marks the post `partial`, and is taken off; when no
  letter or digit is left, the subtitle is used as the text.
- **`Publications`** is the list: each publication's feed, name and
  whether it's hidden, the feeds last read, any problem from the last
  refresh, and the subject. `toAdd` refuses a publication already there,
  `add`, `remove`, `setHidden`, `update` (a refresh: the name follows the
  feed's) and `failed` (a refresh that didn't answer keeps the posts read
  before). `posts()` is the shown publications' posts matching the subject,
  newest first; a post matches when the subject is in its title or text,
  both in small letters (`Locale.ROOT`), so a whole word, part of a word and
  any capitals all match, and a blank subject matches every post. It's
  remembered in the plugin's own settings node
  (`Preferences`, under `com.dframework.substack`): `publications` holds a
  line a publication, its feed address and name with a tab between, and
  `hidden` a line a hidden feed address. Posts aren't saved; they're read
  again when the plugin opens.
- **`SubstackReaderInfo`** has the id, name, description, icon and audit
  actions: `add-publication` (feed, name, posts), `remove-publication`
  (feed, name) and `refresh` (feeds, how many answered).

**The screens** (`SubstackReaderView`, Swing and JavaFX) have the address
with **Add** and **Refresh**, the line for what happened, the publications
(a *Show* box, the name, the post count, and **Remove**), the **Subject**
with **Clear**, the posts (date, publication, title, *(part)* for a part
post), and the chosen post: title, author, publication, date and address,
then its text in a read-only, wrapping text area, with a line under it for
a part post and one saying comments aren't in the public feed. Feeds are
read on a `SwingWorker` or a JavaFX `Task`; the buttons are off meanwhile.
Opening the plugin refreshes when the list isn't empty. In JavaFX the tables
fit their columns to the width, with compact rows. The screens' tests hand
the plugin the engine's saved, made-up sample feeds
(`SubstackReaderPlugin(FeedSource)`, package-private); the build gives
the tests the folder's path, so neither needs the internet. Its icon for
now is Erin's `notes`.
### 6.36 The Knowledge Base (`dframework-kb-core`, `dframework-kb`, `dframework-kb-fx`)

From Dale's brief: a group called *Knowledge Base* on the Outlook bar, with
*Java Knowledge* and *Security Knowledge*, each opening an article from the
public repository `dalixinc/image7-knowledge-base`, where Una, the
knowledge-base custodian, writes them. Java Knowledge opens *Java History
from Java 1.0 to Java 27 (Version 1)*; Security Knowledge, since 4.4.12,
opens *A History of Computer Security: From SSL to Post-Quantum TLS
(Version 1)*. Until then Security Knowledge said its article wasn't written
yet, and an entry with no article still does. Since 4.4.13 a third entry,
*Control-M Knowledge*, opens *Control-M: BMC's Workload Orchestration
System (Version 2)*; the host sorts it first, by name.

**A group with no framework change.** A plugin's `category()` already names
its Outlook bar group, and the hosts create a group the first time it's
named, sorting plugins by category and then name. So each entry's plugin
returns `KnowledgeBaseInfo.CATEGORY` ("Knowledge Base"), and the group
appears before *Plugins* in both Master Studios. Each entry is its own plugin, with
its own id (`com.dframework.kb.controlm`, `com.dframework.kb.java`,
`com.dframework.kb.security`), so the Plugin Manager turns them off and on
separately. All are in one jar per toolkit: the plugin class for each is a
few lines over a shared `KnowledgePlugin`, and each is listed both in the
jar's `META-INF/services` file and, for JavaFX, in the module's `provides`,
since a JavaFX App Deck may load it from the class path. A new entry needs
all of those.

**Copied, not fetched.** Each article is a resource of the engine, copied
unchanged from the repository: `com/dframework/kb/java-history-1-to-27-v1.md`
from `java-history/java-history-1-to-27-v1.md` (commit `578f21a`), and
`com/dframework/kb/security-history-v1.md` from
`security-history/security-history-v1.md` (commit `1944318`), and
`com/dframework/kb/control-m-v2.md` from `control-m/control-m-v2.md`
(commit `28cf966`), all of 24 December 2026. So it opens with no internet, the tests don't
depend on GitHub, and a released version can't change under its users. The
cost is that an updated article needs a new DFramework version: copy the
file in again and run the tests, which check every link in it still finds
its heading. The articles' examples aren't copied; they name them by their
path in the repository.

**The engine.**
- **`KnowledgeArticle`** is a record per entry: id, name, description, icon,
  resource (or `null` while an article isn't written, when the entry shows
  its source line as a note) and the source line shown under the header. `JAVA` and `SECURITY` are the two; `read()` gives the
  article, or empty.
- **`MarkdownReader`** reads the part of GitHub's Markdown the article
  uses: ATX headings, paragraphs (two trailing spaces or `\` break a line),
  bulleted and numbered lists nested by indent, fenced code with its
  language, tables (split on `|` but not inside code), dividing lines, and
  within text bold, italic (`*` only, so `_` in names is left alone, and a
  `*` with a space after it is a star), code, links and `<br>`. Anything
  else, HTML included, stays as text. Each heading gets the anchor GitHub
  gives it (lower case, punctuation dropped, spaces to hyphens, a repeat
  numbered `-1`, `-2`), so the article's own `#…` links work.
- **`Article`, `Block` and `Inline`** are the result: records under sealed
  interfaces, so each screen's renderer is a `switch` the compiler checks
  is complete.

**The screens.** The host's header names the entry, and the article's first
heading is its title, so the screen starts with only the source line. Under
it: **Contents** (levels 2 and 3, sections indented) and the article. Each
renders the same blocks in its own toolkit.
- **Swing** builds HTML for a read-only `JEditorPane` (`ArticleHtml`), with
  every piece of the article's text escaped, and a style sheet from the
  theme's colours and label font. It's rebuilt in `updateUI`, so a theme
  change recolours it. Going to a heading finds the `<a name>` offsets in
  the `HTMLDocument` and puts that line at the top of the viewport, rather
  than `scrollToReference`, which only scrolls it into view. Text, code
  included, can be selected and copied.
- **JavaFX** lays the blocks out as nodes: a `TextFlow` per heading and
  paragraph, nested boxes for lists, a `GridPane` per table, and a tinted
  box per code block with a **Copy**
  button. JavaFX `Text` can't be selected, hence the button. Colours come
  from the theme's light or dark flag, and it's rebuilt when the theme
  changes, listening only while on screen, as Time in Java's code does.
  Going to a heading sets the `ScrollPane`'s `vvalue` from the heading's
  bounds. The contents list has compact rows. A table's columns have a
  preferred width from their text (up to 40 characters' worth) and shrink
  to fit, but never below their longest word, measured in the cell's font
  and capped at 180 pixels, so a short column such as *Year* or *Version*
  isn't broken mid-word (4.4.12; before, shares of the width did that to
  the security article's tables).
- An address in an article is shown, not followed, in both: the article
  works with no internet, and nothing opens a browser. A Mermaid diagram
  shows as its source, with a line saying GitHub draws it. Reading changes
  nothing, so there are no audit records. Desktop only; DFramework Web knows
  the entries' names and icons (`web/src/core/plugins.ts`) for App Deck
  previews. Their icon for now is Erin's `notes`.

### 6.37 The right-click menu (`DContextMenu`, `ContextMenu.tsx`)

One menu for a whole window, in three places that work alike:
`com.dframework.swing.menu.DContextMenu`, `com.dframework.fx.menu.DContextMenu`
and `web/src/shell/ContextMenu.tsx`. Installed once on the window, by the
two Master Studios (`DemoApp`, `FxDemoApp`), both App Deck windows (`DApplet`,
`FxApplet`), and DFramework Web's two shells (`App`, `DeckApp`).

**What it holds.** The menu is built afresh each time it opens, in three
parts:

1. **Editing:** Copy, Cut, Paste, Select all. JavaFX text boxes add Delete,
   then Undo and Redo, which their built-in menu had.
2. **Contributed groups:** what panels add for the place under the pointer,
   each group between separators.
3. **The app's:** Command palette and About.

Editing items are never left out, only disabled, so the menu's shape doesn't
jump about.

**How it finds the place.**

- **Swing:** one `AWTEventListener` for the whole application hears every
  popup-trigger press or release, which is how a right-click reaches the menu
  even over a label with no mouse listener. It finds the window's menu
  through a client property on the `JRootPane`, the same way `DCommandPalette`
  is found, then the deepest component at the point. Shift+F10 and the menu
  key are bound on the root pane, `WHEN_IN_FOCUSED_WINDOW`.
- **JavaFX:** an event filter on the window for `CONTEXT_MENU_REQUESTED`,
  which JavaFX sends for the mouse and the keyboard alike, and one for
  `MOUSE_PRESSED` to move the focus and caret. The target is the picked
  node; the nearest `Control` around it says whether it's a text box.
- **Web:** one `contextmenu` listener on the document.

**Focus first.** The right-click moves the focus to the place clicked, and
in a text box the caret, unless the click lands in the selection, so the
selection survives a right-click. Swing uses `viewToModel2D`; JavaFX the
public text skins' `getIndex`; the browser does it itself. Swing also
selects the table row or list item under the pointer when it isn't
selected.

**Copy, Cut and Paste.**

- **Swing:** `TransferHandler`'s copy, cut and paste actions, run with the
  component as the source, exactly what the keys do. Headless, Swing gives
  those actions a private clipboard, which is how the tests run without a
  screen. Tables, lists and trees copy their selected rows the same way.
  Paste is on wherever the text is editable: the clipboard isn't asked
  first, as asking can stall on X11.
- **JavaFX:** `TextInputControl`'s own `copy`, `cut`, `paste`.
- **Web:** `navigator.clipboard.writeText` and `readText`. Cut and Paste
  go in with `execCommand('delete' / 'insertText')`, so the page hears an
  input event and Undo works, falling back to `setRangeText` and an input
  event. Copy falls back to `execCommand('copy')` with the selection put
  back.
- **Password boxes** can't be copied or cut from, as with their keys.

**One menu, never two.**

- **A component the app gave its own menu keeps it:** a Swing
  `getComponentPopupMenu()`, or a JavaFX `Control.getContextMenu()` on the
  node or any ancestor. Command palette and About are added to its end
  once, marked with a property. A JavaFX node with its own
  `onContextMenuRequested` handler is left alone.
- **JavaFX text boxes' built-in menu** is a skin's, shown only when the
  request reaches the box. The window's filter consumes the request first,
  so only this menu shows.
- **On the web** the browser's menu is prevented, except with Shift held.

**Small things that matter.**

- Command palette and About run after the menu has closed: in Swing with
  `invokeLater`, in JavaFX with `runLater`, on the web with a zero-delay
  timeout after closing. Otherwise the palette asks for the focus while the
  closing menu hands it back, and the palette's box ends up without it.
- The JavaFX menu is anchored to the scene's root, not the node: a
  `ContextMenu` takes its styles from its anchor, and a focused
  `DTextField`'s yellow would colour the whole menu.
- JavaFX items carry no accelerators: `ContextMenu` installs its items'
  accelerators into the scene while it's open, where Shortcut+C would act on
  the box the menu was opened for. Swing shows the keys beside its items,
  where they're only a label.
- `setAboutText` renames About for an App Deck ("About Disk Doctor"), whose
  About box is its own.

**Adding items for a place later.** Nothing adds items yet. A Cartridge,
App Deck or panel will call:

- **Swing:** `DContextMenu.addItems(component, (target, point) -> items)`,
  with the deepest component and the point in it. Kept in a client property.
- **JavaFX:** `DContextMenu.addItems(node, target -> items)`. Kept in the
  node's properties.
- **Web:** `addContextItems(element, target => items)`, or the
  `useContextItems(ref, fn)` hook. Kept in a `WeakMap`.

The menu walks from the target out to the window, asking each owner's
contributors, nearest first, then the window's own (`menu.addItems(...)`).
An empty list adds nothing, not an empty group. `removeItems` (or the
function `addContextItems` returns) takes them back. A Cartridge reaches
this through the components it already builds, so the plugin API is
unchanged. The tests cover the order, the empty groups and the taking back.

### 6.38 Cartridge Builder (`dframework-builder-core`, `dframework-builder`, `dframework-builder-fx`)

Dale's idea: a builder for Cartridges, where DFramework's widgets are
dragged onto a page and wired to connectors, with no code. Built
Cartridges are files that DFramework runs, as App Decks are, rather than
generated Java: nothing to compile, and a file can be read and changed by
hand. The first version builds screens from widgets, wired to SQL and REST
connectors and to button actions, in Swing. Dale's guidance: start small and
make each piece sound, the way Unix grew where Multics didn't.

**The design is data.** `CartridgeDesign` is a record: an id, a name, a
description, a group, its `Widget`s from top to bottom and its
`Connector`s. A widget is an id, a `WidgetKind` and a map of property
values; each kind lists its `Property`s (name, label, type, default,
choices, tip), and the builder's property sheet is made from that list, so
a new property needs no new screen code. A value equal to its default isn't
kept, so two designs that look the same are equal, and the file holds only
what's been set. `DesignDraft` is the design being edited: add, move (as a
drop between two widgets does), remove, set and rename, each a new record,
with listeners and an unsaved-changes flag. Renaming a widget renames the
buttons that show in it and the `{name}`s that use it.

**The file.** `DesignFile` reads and writes JSON with DFramework's own
`Json` (comments and trailing commas allowed), `"format": 1`, a widget or
connector a line. It's strict about what it reads: an unknown name, kind or
property is an error in a sentence, as App Decks are. `DesignStore` keeps
designs in `~/.dframework/cartridges`, one per id; an id must be small
letters, digits and hyphens, so it can't name a file outside the folder.
Saving writes a temporary file beside it and moves it into place.

**The checks.** `DesignCheck.problems` returns sentences, shown live under
the page: names that clash or can't be used, a button that doesn't say what
it runs or where it shows it, a `{name}` with no widget or one with no
value, a name inside SQL quotes, more than one Under the hood, and a key
written into a secret header. A design with problems can still be saved and
tried.

**Values, safely.** `Template` fills a connector's text. In SQL, each
`{name}` becomes a `?` and its value is bound: `SqlSession.run(sql,
values)` and `SqlDesk.run(..., values)` were added to Connectors Demo's
engine for this, with a `PreparedStatement`, and the audit log shows the
statement with the values quoted in their places
(`ConnectorsReport.withValues`), for reading only. That's why a name inside
quotes is refused: it couldn't be bound there. In an address, values are
URL-encoded; in headers and a body, they go in as written. `{env:NAME}` in
headers reads an environment variable when it runs, so a key is never in
the file, and secret headers are hidden in the audit log as Connectors
Demo's are.

**Running.** `CartridgeEngine` runs a connector through Connectors Demo's
`SqlDesk` (always read-only, and refusing a SQLite path that isn't there,
where Connectors Demo would make its sample) and `ApiDesk`. It returns rows
and text: SQL rows as they are, and a JSON answer that's a list of objects,
or one, as rows with a column for each name, and indented as text. Each run
is audited under the Cartridge's id with Connectors Demo's actions,
`query` and `request`, so `DCommandPane` shows it.

**The Swing builder.** `BuilderView` has the palette, the page and three
property sheets (widget, connectors, Cartridge) on a Design tab, and Try it.
The page is a `JList` of widgets drawn by `PageRenderer` with the same
components `Parts` makes for Try it, so what's built is what runs. Drag and
drop uses one `TransferHandler` per list and a JVM-local data flavour, so
only a widget can be dropped on the page and a dragged widget can't land in
another program. While someone types in a sheet, that sheet isn't rebuilt,
so the caret stays; the page and the other sheets follow each change.
`CartridgeView` runs the design: consecutive buttons share a row, tables and
outputs share the height left, Under the hood goes below in
`DCollapsiblePane.splitBelow`, and a button runs its connector on a
`SwingWorker` after the fields it uses pass their checks.

**On the Outlook bar (4.4.16).** A host found plugins only as classes,
through `ServiceLoader`; a built Cartridge is a file. So the Swing host now
also finds `DPluginSource`s the same way, each giving plugins it makes,
afresh each time it's asked. `DPluginHost.discover` and `addInstalled` ask
every source, sort what they give with the other plugins, check each id, and
pass on what a source skipped, so the Plugin Manager lists it; a source that
throws is skipped as a broken plugin is. `BuiltCartridges` is the builder's
source: a `BuiltCartridgePlugin` for each readable design in the store, with
the id `com.dframework.built.` and the design's id
(`BuilderInfo.builtId`), so its settings and audit records are its own and
can't clash with a plugin's. Its category is the design's group, its icon
the design's (`icon`, one of `DIcons.spectrumIds()`, written to the file
only when it isn't `controls`), and `Plugin.source()`, new and empty by
default, names its file, which `PluginInfo` shows where it would show a
jar. Its view, `BuiltCartridgeView`, runs a `CartridgeView`, and each time
it's shown it looks at its file's modification time: if it's been saved
since, it shows the new design, unless a run is going. A design with
problems, or a file that can't be read or has gone, shows a message, with
Edit in Cartridge Builder, which sends the builder `{"file": path}`
(`CartridgeBuilderPlugin.OPEN_FILE`) through `PluginContext.open`.

A save in the store asks the host to look again:
`PluginServices.findNewPlugins()`, new, does nothing by default; the Swing
host's context calls `InstalledPlugins.findNew()`, which adds what has a new
id, after the others, and leaves the rest as they are. So a new Cartridge
appears at once, but a changed name, group or icon of one already on the bar
shows only after a restart, and the save's message says so. A button's
`open` tries a built Cartridge's own id after a plugin's.

**In App Decks (4.4.17).** A built Cartridge is a plugin like any other to
the Meta Creator, so it can go on an App Deck's bar as it is. What an export
needed was its design. `AppDeckExporter.copySources` copies the file each
Cartridge on the bar is made from, its `Plugin.source()`, into a
`cartridges` folder beside the App Deck's file (`AppDeckFile.CARTRIDGES`):
`applets/cartridges/` in a Desktop Zip, the app's own folder in a Native
one. It refuses a file that has gone, or two of the same name. The
Cartridge's jars come as they would for any plugin, because its class is
in `dframework-builder`. CONTENTS.txt says `made from cartridges/…json`.
Both runners call `AppDeckFile.prepare` first, which sets
`dframework.cartridges` (`AppDeckFile.CARTRIDGES_PROPERTY`) to that folder
if it's there and the property isn't set, and `BuilderInfo.defaultFolder()`
reads the property before `~/.dframework/cartridges`. So an export uses its
own copies, and never what's saved on the other computer. The build sets the
property for every test, to `build/test-cartridges`, so no test sees what's
saved on this one. A Web export warns that the page can't run them.

**In JavaFX (4.4.19).** `dframework-builder-fx` is the Swing builder's
screens again, on the same `DesignDraft`, `DesignCheck`, `DesignStore` and
`CartridgeEngine`, so the two read and write the same files and a Cartridge
built in either runs in both. Three rules the Swing builder kept to itself
moved into `DesignCheck` so neither toolkit has its own copy: a field's
check (`validator`), the widgets a connector reads (`reads`), and which
properties a button shows (`shows`). The page is a `ListView` whose cells
are the nodes `Parts` makes for Try it, mouse-transparent; the cell's own
style flattens the text boxes in it, so their box is drawn back. Drag and
drop carries `new:kind` or `move:index` in a `DataFormat` of DFramework's
own, `application/x-dframework-widget`, and `BuilderView.accept` does what
a drop does, so it can be tested without a drag. A button runs its
connector in a `Task` on a daemon thread, with the fields' values read on
the JavaFX thread first. Toasts go through `Say`, which shows one only when
the node is in a showing window, since a JavaFX toast throws otherwise.
`BuiltCartridges` is an `FxPluginSource` too, and `FxPluginHost` gained
sources, as `DPluginHost` did in 4.4.16. Icons are set again on a theme
change, through `FxIcons.onChange`.

An export takes a built Cartridge along in either toolkit, but only from
Master Studio of that toolkit: `Cartridges.find` matches a running plugin to its
jar, and in the other Master Studio the built Cartridge isn't running, while asking
each jar's plugins their ids doesn't ask sources.

**Not yet.** Containers such as tabs or columns, and connectors that change
data, are later.

### 6.39 Special Relativity (`dframework-relativity-core`, `dframework-relativity`, `dframework-relativity-fx`)

From Dale's brief: a group called *Tutorials* on the Outlook bar, in both
Master Studios, whose first entry, *Special Relativity*, is a visual tutorial of
Einstein's special relativity. The user enters a speed, as a fraction of the
speed of light, from 0 up to but not including 1, and sees the change in
length and in time at that speed, as pictures and numbers, with the Lorentz
factor, and graphs of each against speed marking the chosen speed. The
important things stay on screen without scrolling, and labels are plain
words, never letters alone.

**A group with no framework change**, as for the Knowledge Base: the
plugin's `category()` is `RelativityInfo.CATEGORY`, "Tutorials", and its id
`com.dframework.relativity` in both toolkits. It's in `META-INF/services`
in both jars and in `dframework-relativity-fx`'s `provides`.

**The physics.** `Relativity` is a record of the speed, refusing anything
outside 0 up to but not including 1 (NaN included). The Lorentz factor is
1 / √(1 − speed²); the moving object's length and the moving clock's time,
each compared with at rest, are both 1 / factor. √(1 − speed²) is computed
as √((1 − speed)(1 + speed)): 1 − speed is exact for a double near 1, so the
factor stays accurate to the last double below 1, where squaring first
would lose most of its digits. `curve(n)` gives a graph's points, closer
together near 1, where it falls steeply.

**What's typed.** `SpeedInput.read` takes a fraction (`0.8`, `.8`, `0,8`)
or a percentage (`80%`), read as a `BigDecimal` so `99.99%` is exactly
0.9999, and says in a sentence what's wrong with anything else: blank, not a
number (`NaN` and `Infinity` too), below 0, or 1 and over, adding *type 80%*
for a whole number from 2 to 99 typed without its `%`. `validator()` gives
the same sentence to either toolkit's `DTextField`. While what's typed
isn't a speed, the sentence takes the place of the speed's line and the
pictures keep the last speed.

**Drawn once, for both toolkits.** `Drawings` draws the four pictures into
a box from (0, 0) to (width, height) with a `Pen`: `ink` (one of the
theme's text, muted, grid, accent and accent fill), lines, polylines,
polygons, ovals, text and its measurements. The Swing pen is Graphics2D,
taking the look and feel's `Label.foreground`, `Label.disabledForeground`
and `Component.accentColor`; the JavaFX one is a Canvas, taking a hidden
label's text fill and font, which follow the theme's CSS, and
`FxThemeManager`'s accent, and drawing again when they change. So the two
screens draw the same thing, and the tests can draw with a pen that records
what it's given. Headings and captions wrap to the box's width, and
centred text is moved along to stay inside it.
- **Length:** a rocket drawn as a body, a nose, two fins and a window,
  filling the width at rest and `lengthRatio()` of it moving, the same
  height, with dashed guides from the ends of the one at rest.
- **Time:** two clock faces whose hands go round once a minute. The clock at
  rest shows the seconds since the clocks started; the moving clock shows
  that times `timeRatio()`. A new speed, or *Restart the clocks* (also in
  the command palette), starts them again; a Swing `Timer`, or a JavaFX
  `Timeline`, redraws them every 40 ms, only while the screen is shown
  (`onShow`, `onHide`, `dispose`).
- **Graphs:** 0 to 1 across, 0% to 100% up, the curve, and a dashed line and
  dot at the chosen speed, with its words above and to the right of the dot,
  or below and to the left when there's no room: the clear sides of a
  falling curve.

**Fitting on one screen.** The pane above already names it, so the screen
starts with one sentence saying what to do, then the speed row, then the
numbers; the four pictures share what's left in a two-by-two grid; and the
note that the graphs are the same curve goes last. In Swing the sentences
are a small `WrappedText` that asks for the height its lines take at its
width, read out as a label, since `JLabel` doesn't wrap and a wrapping
`JTextArea` measures wrongly before it has a width. That height depends on
the width the layout gives it, so a sentence that wraps onto another line
needs a second pass. `WrappedText` marks itself and every parent out of
date as soon as its new width changes its line count (Swing's own
`invalidate()` stops at a parent already out of date, leaving `BoxLayout`'s
remembered sizes in place), and `WrappedText.layOut`, which
`RelativityView.doLayout()` calls, lays out again, at most three times,
until no sentence is shorter than its lines. Escape Velocity's screen calls
it too. Without
that, on Linux on GitHub, whose fonts are wider, the opening sentence wrapped
onto two lines and was given one.

**How it works.** `RelativityBackground` holds the background: its words are
in `background.txt` beside it, one line each, `# ` a heading, `= ` an
equation, `- ` an item in a list, anything else a paragraph. `sections(at)`
adds a last section, *At the speed you chose*, with the equations worked at
`at`, numbers to 4 significant figures and the factor as the screen shows
it. Every letter in an equation is said in words underneath. In Swing,
`BackgroundWindow` is a modeless `JDialog` showing them as HTML in a
`JEditorPane`, in the look and feel's font and accent, with the same title
bar as the window it opens from; in JavaFX, a `Stage` with no modality and
the owner's stylesheets. Both take a title and the sections to show, so
Escape Velocity uses them too. Either is opened by the screen's *How it works*
button or the palette's *How Special Relativity Works*, comes back where it
was scrolled to, follows the speed while it's open, and closes with
*Close*, Escape, or the screen.

**DFramework Web** has it as a working tutorial, under its own *Tutorials*
group and live in web App Decks (`RelativityScreen`, with
`web/src/cartridges/relativity`): the engine, words and drawings ported to
TypeScript, a pen over a `<canvas>`, and How it works as a dialog. Vite
writes `background.txt` into the page when it builds
(`__RELATIVITY_BACKGROUND__`, as it does the version), and a test reads
`RelativityText.java` and `RelativityBackground.java` and checks every word
the web shows is the desktop's, so the three can't drift apart; the web
check on GitHub runs when `dframework-relativity-core/src/main` changes. The
screen fills what the breadcrumbs leave, and the pictures share it, so it
fits at 1000×640 without scrolling. It writes nothing to the audit log,
because it changes nothing.

---

### 6.40 Escape Velocity (`dframework-escape-core`, `dframework-escape`, `dframework-escape-fx`)

From Quartus's brief: a second entry under *Tutorials*, after Special
Relativity, in both Master Studios and DFramework Web, web App Decks included. Its
point is that leaving a planet is about the speed a rocket reaches, not
about keeping its engines running. The user chooses a planet, Earth, the
Moon or Mars, and the speed the rocket has when its engines stop, and sees
the planet's escape velocity, whether the speed is below, at or above it,
the rocket's path after the engines stop, and a graph of its height against
time with escape velocity marked. The formula is said letter by letter, and
the screen notes that it ignores air resistance.

**Second in its group.** Plugins in a group were listed by name, which
would put Escape Velocity first. `Plugin.order()`, 0 by default, now comes
between `category()` and `name()` in `PluginEnvironment.ORDER`, which both
hosts sort by; Escape Velocity says 1. The web's bar is a list in
`App.tsx`, so it's simply second there.

**The physics.** `Planet` holds each one's mass and radius, from NASA's
fact sheets, and its escape velocity, √(2 × G × M ÷ r), with G =
6.6743 × 10⁻¹¹: 11.19 kilometres a second from Earth, 2.38 from the Moon
and 5.03 from Mars. `Launch` is a record of the planet and the speed, 0 to
100 kilometres a second. Within 5 metres a second of escape velocity, half
the last figure shown, counts as *at* it, so typing the escape velocity as
shown gives that. The rocket goes straight up with only gravity acting, and
its path is worked out exactly, not step by step:
- **Below escape velocity**, a radial ellipse. It stops at
  r × v² ÷ (v_e² − v²) above the surface, where energy runs out; with the
  eccentric anomaly η, the distance from the centre is a(1 − cos η) and the
  time √(a³ ÷ GM) × (η − sin η), a being half the greatest distance. It
  lands at twice the time to the top.
- **At escape velocity**, r^(3/2) grows evenly with time.
- **Above it**, a radial hyperbola: a(cosh H − 1) and √(a³ ÷ GM) ×
  (sinh H − H), with a = GM ÷ (the speed far away)², and the speed far away
  √(v² − v_e²).

Each is solved for the time by halving, 100 times, the same way in Java and
TypeScript, so the desktop and the web draw the same curve. The tests check
it against energy, the school formula h = vt − ½gt² for a slow rocket, its
starting speed, and its speed far away.

**What's typed.** `EscapeSpeedInput.read` takes kilometres a second, `8`,
`11.2` or `11,2`, with or without *km/s* or *kilometres a second* after it,
read as a `BigDecimal` so 11.19 is 11,190 metres a second exactly, and says
in a sentence what's wrong with anything else. The slider goes from 0 to
twice the planet's escape velocity in steps of 10 metres a second; a new
planet keeps the speed, and *Set to escape velocity* (also in the palette)
makes it exact.

**Drawn once, with Special Relativity's pen.** `EscapeDrawings` draws with
`com.dframework.relativity.Pen`, and wraps with its `Drawings.wrap`:
- **The path:** the top of the planet as a dome on the bottom edge, with
  dashed heights at one, two and three of its radii, labelled in
  kilometres. Below escape velocity, a line up, a turn at the top and a
  line down, with arrows, the rocket beside its highest point and *Highest:*
  marked; if that's above the picture, *Goes higher, then back*. At or above,
  a line off the top with *Keeps going away*.
- **The graph:** height above the surface in kilometres against time since
  the engines stopped, in seconds, minutes, hours, days or years, whichever
  keeps the numbers under about 200; ticks at 1, 2 or 5 times a power of
  ten. It runs until the rocket lands, or, at or above escape velocity,
  until a rocket at escape velocity is 10 radii up. The speed chosen is a
  solid line; exactly escape velocity, dashed, cut where it leaves the top;
  a key names both, in shorter words when the graph is narrow.

**Sharing Special Relativity's screens' pieces.** Rather than copy them,
Special Relativity's Swing `Drawing`, `WrappedText` and `BackgroundWindow`
are now public, and so are its JavaFX `FxDrawing` and `BackgroundWindow`,
whose package `dframework-relativity-fx` now exports, with `requires
transitive` for the modules their public methods name. Each window takes a
title and the sections to show. `dframework-escape` and `dframework-escape-fx`
depend on them; their own code is the screen and the plugin. Both screens
are a row for the planet and speed, a row for the slider and the two
buttons, the escape velocity in bold and the verdict, then the path and
graph side by side, and the formula at the foot.

**How it works.** `EscapeBackground` reads `background.txt` beside it, in
Special Relativity's format (`RelativityBackground.parse`), and adds a last
section, *For the planet and speed you chose*: the formula with that
planet's mass and radius in it, √(2GM ÷ r) worked out, and what happens at
the speed chosen. It follows the planet and speed while it's open.

**DFramework Web** has it as `EscapeScreen`, with
`web/src/cartridges/escape`: the engine, words and drawings ported line for
line, under *Tutorials* and live in web App Decks. Special Relativity's
canvas and How it works dialog moved into `screens/tutorial.tsx`, which both
use. Vite writes the background in as `__ESCAPE_BACKGROUND__`; a test reads
`EscapeText.java`, `EscapeBackground.java` and `Planet.java` and checks every
word and every planet's numbers are the desktop's. The Web screen's
stale-build warning and the web check on GitHub watch the new
`background.txt` too. Nothing is written to the audit log.

### 6.41 Spring and Spring Boot (`dframework-spring-core`, `dframework-spring`, `dframework-spring-fx`)

From Quartus's brief: a third entry under *Tutorials*, after Escape
Velocity, in both Master Studios and DFramework Web, web App Decks included. It's a
visual tutorial of Spring (dependency injection and the application
context, beans, configuration, Spring MVC, data access and transactions),
of Spring Boot (starters, auto-configuration, the embedded server,
application properties, Actuator and one runnable jar), and of Spring Cloud
Data Flow's two kinds of work, streams and tasks, with a picture the user
steps through. It says `order()` 2.

**The tour is a file.** `tour.txt`, beside `SpringTour`, holds all four
parts: for each, a grid, its boxes (with *outside* for the browser, the
database and the like), frames around groups of boxes, the links, and its
steps. A step names the boxes it lights, an optional move along a link with
what moves (*GET /orders/42*), an optional line of code, and its words.
`SpringTour.parse` reads it line by line and says which line is wrong and
why: an unknown box, a box outside the grid, a move with no link, a part
with no steps. Its tests check that each part covers the brief's words, so
a part that stops mentioning, say, Actuator fails, and that every box
lights up in some step.

**Each part keeps its place.** `SpringPlace` holds the part shown and a step
for each part, so choosing another part and coming back finds the step
left. Back, Next and Start again move within the part.

**Drawn once, with Special Relativity's pen.** `SpringDrawings.picture`
lays the part's grid over the space, with a line's room at the top of each
cell for a frame's title. Boxes are as tall as the most lines any box needs,
the same for all, and a little narrower than their cells, so the links show
between them; if that would wrap any box's words onto more lines than fit,
they take all but a small gap instead. Names are bold; a word too wide for
its box breaks after a hyphen, and only then is it cut with *…*. Frames and
outside boxes are dashed, lit boxes filled with the accent, and the link a
step moves along is drawn in the accent with an arrowhead and a dot at its
middle, named in a key under the picture. It returns how many words it cut
short or left out, which the tests require to be 0 at the screen's size in
every step, and which the web page writes on the picture as
`data-cut-short`, so it can be checked with the browser's own font.

**The screens.** The parts row (*Part*, four buttons, and *How it works* at
its end) and the part's summary at the top; then the step's heading with
Back, Next and Start again; the picture in the middle, taking what's left;
and the words and *In code* under it. The space under the picture is as
tall as the longest step's words and code at the screen's width, measured in
Swing with a second `WrappedText`, in JavaFX with a `Text`, and in the
browser with every step's words laid out out of sight, so the picture and
Back and Next don't move from step to step. The code line is in the
monospaced font at the label font's size.

**How it works.** `SpringBackground` reads `background.txt` beside it, in
Special Relativity's format, and adds a last section, *Where you are*: the
part's steps, numbered, with *(you're here)* on the current one. It follows
the part and step while it's open.

**DFramework Web** has it as `SpringScreen`, with `web/src/cartridges/spring`:
the parser, place, words and drawings ported line for line, under
*Tutorials* and live in web App Decks. Vite writes the tour and background
in as `__SPRING_TOUR__` and `__SPRING_BACKGROUND__`; a test reads
`SpringText.java` and `SpringBackground.java` and checks every word, and
that the tour parses into the same parts. The picture's labels are drawn at
0.9 em, near the desktop's size, so each box holds three lines. The Web
screen's stale-build warning and the web check on GitHub watch `tour.txt`
and `background.txt` too. Nothing is written to the audit log.

### 6.42 Orbits (`dframework-orbits-core`, `dframework-orbits`, `dframework-orbits-fx`)

From Quartus's brief: a fourth entry under *Tutorials*, after Spring and
Spring Boot, in both Master Studios and DFramework Web, web App Decks included. It
follows Escape Velocity: an orbit is falling around a planet. The user
chooses the planet, the height above the surface and the sideways speed
when the engines stop, which are taken to stop while the rocket moves
parallel to the ground. It says `order()` 3.

**Built on Escape Velocity's engine.** `dframework-orbits-core` requires
`com.dframework.escape` transitively: its `Planet`s, `EscapeSpeedInput` for
the speed, and `EscapeText`'s words for numbers (speeds, distances,
durations, ticks, time units, scientific notation). `EscapeDrawings.dashed`
is now public, for the dashed lines both draw. Its own classes are `Orbit`,
`OrbitText`, `OrbitHeightInput`, `OrbitBackground`, `OrbitDrawings` and
`OrbitInfo`, each named so it can't clash with another tutorial's in the
User Guide's compiled examples.

**The path, exactly.** `Orbit(planet, height, speed)` works out the path as
a conic, not step by step. With r₀ the distance from the centre, the
circular orbital speed v_c = √(GM ÷ r₀) and escape velocity v_e = √2 × v_c.
With k = (v ÷ v_c)², the eccentricity is |k − 1| and half the long axis is
r₀ ÷ |2 − k|. `kind()` gives one of six:

| Kind | When | Where it starts |
|---|---|---|
| `FALLS_BACK` | below v_c, and the path's closest point, r₀k ÷ (2 − k), is under the surface | at the top of an ellipse |
| `LOW_ELLIPSE` | below v_c, but that point is above the surface | at the top of a smaller ellipse |
| `CIRCLE` | within 5 metres a second of v_c | anywhere: k is taken as exactly 1 |
| `ELLIPSE` | between v_c and v_e | at the bottom of an ellipse |
| `PARABOLA` | within 5 metres a second of v_e | at the bottom: k is taken as exactly 2 |
| `HYPERBOLA` | above v_e | at the bottom of a hyperbola |

The brief's five cases are these, with one more: a rocket a little below
the circular orbital speed but high above the planet misses the ground, so
its path is a smaller ellipse, lowest on the far side. The screen says so in
words. Position and time use the eccentric anomaly for an ellipse
(r = a(1 − e cos E), t = (E − e sin E) ÷ n, starting at π below v_c), D =
tan(half the angle) for a parabola (r = q(1 + D²), t = √(2q³ ÷ GM) × (D + D³
÷ 3)) and H for a hyperbola (r = a(e cosh H − 1), t = (e sinh H − H) ÷ n),
each solved for the time by halving, 100 times, the same way in Java and
TypeScript. It gives the time to land and how far round the planet, the
lowest and highest points, the period, the speed far away, the height at
any time, and the path as points from the planet's centre. The tests check
it against an hour and a half an orbit in low Earth orbit, a sidereal day
for a geostationary one, about five minutes to fall straight down from 400
kilometres, √2 between the two speeds at every height, and the far side
of an ellipse half an orbit on.

**What's typed.** `OrbitHeightInput.read` takes kilometres, `400`, `35,786`,
`35 786`, `0,5`, with or without *km* or *kilometres*: a comma followed by
exactly three digits marks thousands, and otherwise it's the decimal mark.
It reads a `BigDecimal`, refuses below 0 and above 100,000, and says in a
sentence what's wrong. The height slider goes to twice the planet's radius
in steps of 10 kilometres, the speed slider to 1.6 times escape velocity at
that height in steps of 10 metres a second; the two *Set to* buttons, also in
the palette, make the speed exact. While either box holds a problem, the
pictures keep the last good orbit.

**Drawn once, with Special Relativity's pen.** `OrbitDrawings`:
- **The path:** the planet to scale, centred on its own centre, a dashed
  circle at the starting height, and the path from the rocket at the top,
  pointing right. What's fitted is the planet, the circle and the path, no
  further out than five times the starting distance; a path that leaves is
  drawn to three times it, and lines are cut where they leave the picture.
  A cross marks *Lands*; a dot the far side of an ellipse, with *Highest:* or
  *Lowest:* under it, in a line kept free for it; an arrow and *Leaves, never
  comes back* the end of a path that leaves, on the side the path doesn't
  come from.
- **The graph:** height against time, in Escape Velocity's units and ticks,
  for one orbit when it goes round, until it lands when it falls back, and
  one circular orbit's time when it leaves. Three lines, named in a key: the
  speed chosen, solid; the circular orbital speed, a dashed line at the
  starting height; and escape velocity from that height, dashed, cut where
  it leaves the top. An ellipse's highest point is marked and named; a low
  ellipse's lowest point is only marked, as there's no room for words in the
  dip, and the path picture names it. The left margin is as wide as the
  widest number on the axis.

**The screens.** The same pieces as Escape Velocity's: a row for the planet
and height with the height's slider, a row for the speed with its slider, a
row for the two buttons and *How it works*, the two speeds in bold, the
verdict, then the path and graph side by side, and the formulas at the foot.

**How it works.** `OrbitBackground` reads `background.txt` beside it, in
Special Relativity's format, and adds a last section, *For the planet,
height and speed you chose*: r₀ worked out from the radius and height, both
formulas with the planet's mass in them, and what happens at the speed
chosen. It follows the choices while it's open. The brief asked for escape
velocity from low Earth orbit as about 11.2 kilometres a second; that's from
the surface, and from 200 kilometres up it's 11.0, so the background says
both.

**DFramework Web** has it as `OrbitsScreen`, with `web/src/cartridges/orbits`:
the engine, words and drawings ported line for line, using the web's
Escape Velocity engine for the planets, the speed and the words for
numbers, under *Tutorials* and live in web App Decks. Vite writes the
background in as `__ORBITS_BACKGROUND__`; a test reads `OrbitText.java` and
`OrbitBackground.java` and checks every word. The two speeds are drawn at
the page's size there, so they keep to one line at 1000×640 and leave the
graph room. The Web screen's stale-build warning and the web check on
GitHub watch its `background.txt` too. Nothing is written to the audit log.

### 6.43 General Relativity (`dframework-gravity-core`, `dframework-gravity`, `dframework-gravity-fx`)

From Quartus's brief: a fifth entry under *Tutorials*, after Orbits, in both
Master Studios and DFramework Web, web App Decks included. Gravity is the curving of
space and time by mass and energy, and anything falling freely follows the
straightest path through it. It follows Special Relativity and Orbits, and
says `order()` 4.

**Built on Orbits' engine.** `dframework-gravity-core` requires
`com.dframework.orbits` transitively, and through it Escape Velocity's and
Special Relativity's engines: Earth and the Moon are Escape Velocity's
`Planet`s, the height is read by `OrbitHeightInput`, and numbers are said by
`EscapeText` and `OrbitText`. Its own classes are `Body`, `Lift`,
`Spacetime`, `GravityPlace`, `GravityText`, `GravityRayInput`,
`GravityBackground`, `GravityDrawings` and `GravityInfo`, named so none
clashes with another tutorial's in the User Guide's compiled examples.

**Four parts, each keeping its place.** `GravityPlace` holds the part shown
(`EQUIVALENCE`, `CURVED_SPACETIME`, `LIGHT_BENDING`, `TIME_DILATION`) and
what was chosen in each: the `Lift` (`ON_EARTH` or `IN_ROCKET`), the `Body`
for the dip (the Moon, Earth, Jupiter or the Sun; the brief asked for Earth
and the Sun to start with, and the Moon and Jupiter fill the range between),
how close the starlight passes in Sun radii (1 to 10), and the higher
clock's height (0 to Orbits' 100,000 kilometres, starting at satellite
navigation's 20,200). Moving between parts changes only the part.

**The numbers.** `Spacetime`, with c = 299,792,458 metres a second:
- the clock rate at distance r, √(1 − 2GM ÷ (rc²)), the brief's formula.
  The differences wanted are parts in a billion, below what subtracting two
  rates near 1 keeps, so `slowAtSurface` and `fasterBy` work in logarithms
  with `log1p` and `expm1`: 0.70 parts in a billion at Earth's surface, 2.1
  in a million at the Sun's, and 45.7 microseconds a day gained at 20,200
  kilometres;
- the bend of light passing at b, 4GM ÷ (c²b): 1.7512 seconds of arc at the
  Sun's edge, the brief's 1.75, and half that twice as far;
- the ball in the lift, let go 1.5 metres up with 9.80665 metres a second,
  every second, either way: 0.55 seconds to the floor.

**What's typed.** `GravityRayInput.read` takes Sun radii, `1`, `2.5`, `2,5`,
with or without *Sun radii*, *Sun radius*, *radii* or *radius*, and refuses
below 1 (the light would hit the Sun) and above 10, saying why. The height
is `OrbitHeightInput`'s. The distance's slider moves in hundredths of a Sun
radius; the height's in 100 kilometres, to 40,000. A problem stays with its
own part, and the pictures keep the last good value.

**Drawn once, with Special Relativity's pen.** `GravityDrawings.left` and
`right` draw each part's two pictures:
- **the lift:** outside, standing on an arc of Earth with *Gravity pulls
  down*, or among stars on a rocket's engine and flame with *The rocket
  speeds it up*; inside, the same whichever, a person and a ball drawn every
  tenth of a second as it falls, from `Spacetime.ballHeight`;
- **the grids:** a 10 × 10 grid in perspective, flat, then dipped by a
  softened 1 ÷ r well whose depth goes with the logarithm of the mass, from
  0.2 for the Moon to 1 for the Sun. The object starts at the same place
  and is moved step by step by a pull towards the centre in proportion to
  the depth, so it goes straight on the flat grid and curves more for more
  mass. Neither is to scale, and the note says so;
- **the starlight:** the true star, the ray bending past the Sun to Earth,
  and the dashed line back along the arriving ray to *Where it appears*.
  The ray passes at the same height whatever the distance, a third of the
  way down, leaving room above for where the star appears and below for its
  ends, and the Sun is drawn below it as far as chosen, small enough that
  10 radii and its name still fit. The ray is a hyperbola-like curve whose
  slope is the most that fits at the Sun's edge divided by the distance, so
  the drawn bend, far larger than the real one, still falls as 1 ÷ the
  distance. Then a graph of the bend against the closest distance from 1 to
  10 Sun radii, noting *1.75 at the Sun's edge* when the mark is 2 or more
  radii out;
- **the clocks:** two clock faces over an arc of Earth, the higher one raised
  by the square root of its height so low and high both show, and a graph
  of microseconds a day against height, to at least 40,000 kilometres, with
  satellite navigation's height dashed.

**The screens.** A row of four part buttons with *How it works* at the
right; the part's choices, all in one place so the row keeps its height;
the numbers in bold and what they mean, with room kept for the longest any
choice has (`GravityText.everyChoice()`); the two pictures side by side; and
the part's note, with room kept for the longest note. So the pictures keep
their size from part to part. In Swing, the words are measured at the
screen's width, and a change of width lays the screen out twice, as
`WrappedText` only re-lays when text is cut short.

**How it works.** `GravityBackground` reads `background.txt` beside it, in
Special Relativity's format: what general relativity adds, the equivalence
principle, why gravity is curved spacetime, why light bends (with Eddington
and Dyson's eclipse of 29 May 1919, and Newton's half value), why a clock
lower down runs slower (with satellite navigation's 45 microseconds a day
up, 7 down from speed, 38 in all), and what it leaves out. It adds a last
section, *Where you are:*, with the numbers for the part shown worked
through, and follows the screen while it's open.

**DFramework Web** has it as `GravityScreen`, with
`web/src/cartridges/gravity`: the engine, words and drawings ported line for
line, under *Tutorials* and live in web App Decks. Vite writes the
background in as `__GRAVITY_BACKGROUND__`; a test reads `GravityText.java`
and `GravityBackground.java` and checks every word. The port was also
checked once against the desktop directly: for every choice, the same
numbers, words and worked formulas, and the same 4,429 drawing calls across
both pictures at four sizes. The Web screen's stale-build warning and the
web check on GitHub watch its `background.txt` too. Nothing is written to
the audit log.

### 6.44 How a Processor Works (`dframework-processor-core`, `dframework-processor`, `dframework-processor-fx`)

From Quartus's brief: a sixth entry under *Tutorials*, after General
Relativity, in both Master Studios and DFramework Web, web App Decks included. A
processor carries out a program one instruction at a time, and every
instruction goes through fetch, decode and execute; then the program
counter moves on, unless the instruction was stop. It says `order()` 5.

**Its own engine.** `dframework-processor-core` requires only
`com.dframework.relativity`, transitively, for the `Pen` and the background
format. Its classes are `Processor`, `ProcessorPlace`, `ProcessorText`,
`ProcessorDrawings`, `ProcessorBackground` and `ProcessorInfo`; the
processor's pieces are records and enums nested in `Processor` (`Op`,
`Register`, `Instruction`, `Cell`, `Stage`, `Unit`, `Arrow`, `Step`,
`Choice`), so no top-level name clashes with another tutorial's in the User
Guide's compiled examples.

**The processor and its program.** Memory has 16 addresses, each a `Cell`
holding an `Instruction` or a number. The program is at 0 to 6: *Load address
8 into register A*, *Add address 9 to register A*, *Store register A in
address 12*, *Load address 10 into register B*, *Subtract address 11 from
register B*, *Store register B in address 13* and *Stop*; the numbers 6, 4,
9 and 2 are at 8 to 11. The brief's tiny instruction set is load, add, store
and stop; subtract is added because the brief's arithmetic unit adds and
subtracts. There are two registers, A and B, the brief's "a few".

**Every stage, worked out once.** `Processor.run()` carries the program out
and records a `Step` for every stage: `READY` before each instruction, then
`FETCH`, `DECODE`, `EXECUTE` and `MOVE_ON`, with no move on after stop. A
step holds what every part holds after it (memory, the program counter, the
instruction register, null until the first fetch, both registers, what the
control unit is doing and the arithmetic unit's sum), the parts at work, the
address in memory at work, the arrows for what moved, what changed, and two
sentences: what happened, and what moved. So the screens only show steps;
they never run anything.

**Six choices.** `Processor.choices()` gives *Whole program*, all 28 steps,
then one choice for each kind of instruction, the first of that kind in the
program: its Ready step, as the program leaves the processor just before it,
then its own stages. So *Add* starts with 6 in register A, and *Stop* has
four steps. `ProcessorPlace` keeps the step reached in each choice, as
`SpringPlace` keeps each part's.

**Drawn once, with Special Relativity's pen.** `ProcessorDrawings.picture`
draws the stage strip along the top, then memory's program on the left, the
processor in the middle and memory's numbers on the right. That split is
what keeps every arrow in open space: fetches come from the left into the
instruction register, at the left of the processor; loads, stores and the
arithmetic unit's numbers come from the right into the right-hand column,
where the program counter, register A, the arithmetic unit and register B
sit, the arithmetic unit between the registers so its answer goes straight
back into either. A test walks every arrow of every step at five sizes and
checks it crosses no box. The right-hand column is just wide enough for its
short words, and the instruction register and control unit, which hold
sentences, have the rest; program memory is as wide as its widest
instruction. Names and values wrap, and anything that would still not fit is
counted, so the tests can ask for none, with the real fonts too. A lit box
is tinted, and a value its stage changed is bold, in the text's colour
rather than the accent's, which reads on the tint in every theme.

**The screens** follow Spring and Spring Boot's: the intro, the row of
choices with *How it works* at the right, the step's heading with Back, Next
and Start again beside it, the picture, and under it the step's sentence,
with room kept for the longest any step has, so the buttons and the picture
stay put from step to step.

**How it works.** `ProcessorBackground` reads `background.txt` beside it,
in Special Relativity's format: fetch, decode and execute; the program
counter; registers; memory holding the program and the numbers; the cycle
repeated millions or billions of times a second; and what the tutorial
leaves out. It adds a last section, *Where you are*, with the choice, the
step, what just happened and what the processor holds, and follows the
screen while it's open.

**DFramework Web** has it as `ProcessorScreen`, with
`web/src/cartridges/processor`: the engine, words and drawings ported line
for line, under *Tutorials* and live in web App Decks. Vite writes the
background in as `__PROCESSOR_BACKGROUND__`; a test reads `ProcessorText.java`
and `ProcessorBackground.java` and checks every word. The port was also
checked once against the desktop directly: for every step of every choice,
the same values, sentences, picture labels and How it works, and the same
drawing calls at three sizes, 46,871 lines in all, identical. The Web
screen's stale-build warning and the web check on GitHub watch its
`background.txt` too. Nothing is written to the audit log.

### 6.45 Tracker Three (`dframework-tracker-core`, `dframework-tracker`, `dframework-tracker-fx`, `dframework-tracker-web`)

Tracker Three rebuilds **Tracker Two**, a Visual Basic 6 call tracker from
the private repository `dalixinc/tracker-two-vb6` (`main` at `80bd48d`, read
and not changed), as a standalone App Deck. The map of the old program, its
screens, bar, tables and reports, and what's left for later, is in
[docs/tracker-three/MAP.md](tracker-three/MAP.md).

**Its own application.** `TrackerThreeApp` (Swing) and `TrackerThreeFxApp`
(JavaFX, started by `TrackerThreeFx` so it can run from the class path) show
a splash with the Image 7 Synthetics logo for at least two seconds while the
database opens, then a login, then `DApplet` or `FxApplet` with the deck in
`tracker-three.json`, filtered by `TrackerDeck.forSession` to what the
user's flags allow. `setAbout`, new on both, replaces the App Deck's usual
About box with Tracker Three's, which says it's built by Image 7 Synthetics.
`addFileCommand`, also on both, adds to the top of the **File** menu, and
`addFileList` adds a menu inside it that's filled as it opens, such as DPaint's **Open Recent**. DPaint and
DVisualiser use it for New, Open, Save and Save As, and DScribbler for New Page,
New Section and New Notebook. Its commands find their screen with
`goTo(Class)`, which also brings it to the front. A screen is only made when it's
first shown, so `goTo` finds nothing before the window opens.
The first start makes the database and fills it with the sample company, in
one transaction (`TrackerStore.create`), so it's either whole or not there.
Until 4.4.55 each record was saved by itself, which waited for the disk each
time and took over 45 seconds on GitHub's Windows computers on a busy day.
Neither Master Studio shows its Cartridges. Both apps run on the class path:
JasperReports and the libraries it brings aren't modules.

**One page, two toolkits.** The 19 screens are written once, in
`com.dframework.tracker.page`, as `Page`s: sections of `Field`s, `Table`s
whose rows come from the store, `Action`s that give an `Outcome`, and the
hooks the views call (`opened`, `changed`, `request`, `locked`, `disabled`).
Pages may group their parts in tabs, as Open Call does. `PageView` (Swing)
and `FxPageView` (JavaFX) draw any page and refresh it after each change.
An `Outcome` can open another screen, which the view passes to
`PluginServices.open` with the request (`{"call": "12"}` to Open Call), or
carry a filled report, which the view shows.

**Access.** `AccessFlag` keeps Tracker Two's 24 flags in their order, and a
25th, Individual Call Report, which Tracker Two's code checked but its
Access database didn't have.
`AccessTemplate` keeps its five templates. `Screen` names what each bar item
needs, and `Pages.create` gives `NotAllowedPage` to anyone without it. Locks
inside a screen follow the flags too, such as Edit Customers and Delete
Contacts. Tracker Two's `LoadMenu` set `flgAdmin = 1` before choosing a
menu, so only its first bar was ever shown; the others belonged to an
earlier product and are left out.

**One connector.** `TrackerStore` holds all the SQL, written to run on any
SQL database: no `||`, no `LIMIT`, no database's own date functions. Dates
and times go through the connector's `Dialect`. `SqliteConnector` is the only
`TrackerConnector` so far. The schema is Tracker Two's, translated by hand
from its MySQL-style `tracker2.sql`. A new database is filled by
`SampleData`, with made-up records dated from the clock: none of Tracker
Two's real ones were read or copied.

**Passwords.** `AccessControl` holds a PBKDF2-SHA256 hash (210,000 rounds,
a 16-byte salt), never the password. A sample user has none until they
choose one at their first login, on the computer Tracker Three runs on. The hashing, the browser's sessions and the waits are in
`com.dframework.core.login`, shared with [every App Deck's login](#the-standard-for-a-new-app-deck). A refused login says only that it's
refused, not why.

**Settings.** `TrackerSettings` keeps Tracker Two's registry settings in
Java Preferences (`com/dframework/trackerthree`): the database's type and
place, the priority colours, and who last logged in. No password is kept.
The shared settings (`ShowDeletedCustomers` and the rest) stay in the
`GlobalSettings` table, as in Tracker Two.

**Reports.** The seven Crystal Reports 8.5 reports are rebuilt in
JasperReports 7.1. The Crystal files aren't text, so their layouts couldn't
be read; each design says so, and is a plain listing of the columns the old
report's query chose, grouped where the old screen grouped. A small
`reportCompiler` source set compiles the `.jrxml` files at build time, so
the app needs no compiler. `ReportPage` turns each screen's options into
rows; `Reports` fills, prints and saves. `Reports.warmUp` fills an empty
report in the background during the splash, because JasperReports' first
start takes some seconds.

**The Meta Creator.** Someone with Set System Parameters gets **Tools › Meta
Creator**, with Test run starting the app on the edited deck (`--applet
file`). A Cartridge that isn't a Tracker Three screen is shown to everyone.

**The web version.** `dframework-tracker-web` (`com.dframework.tracker.web`,
on the class path) is a third view of the same pages. `TrackerWeb` runs the
JDK's `HttpServer`: `SimpleFileServer` serves the browser version
(`web/dist`, or `site` in its download, with `/` sent to `/tracker/`), and
`TrackerApi` answers `/tracker-api/`. Each browser has a `WebSession`, found
by a random cookie, with its own login and its own `Page` per screen, kept
as a Cartridge's view is. `PageState` does what `PageView` does: it puts in
what was typed (`Formats.read`, a wrong one kept as typed with why), runs
`opened`, `changed`, `request` or an action, and describes the page as JSON,
choices, rows, locks and disabled buttons included; passwords go in and never
come out. An `Outcome` that opens a screen comes back as the screen's key and
its request; a report is kept for that browser, its pages drawn by
`Reports.pages` and the whole of it by `Reports.html`, one file with its
pictures inside. The work is done one request at a time, as the desktop does.
Every POST must carry `X-Tracker-Three`, the cookie is `HttpOnly` and
`SameSite=Strict`, and five wrong logins make an address wait. The browser
side is `web/src/tracker/`, a second page built with DFramework Web, sharing
its Outlook bar and look. `StandaloneDeck` can now start an App Deck with
arguments, and both Master Studios' **Open in browser** starts this one with
`--open`. How to run it and put it on a server:
[docs/tracker-three/WEB.md](tracker-three/WEB.md).
- **`Help`** is the online help, shown by the parts every App Deck shares (see
  [The standard for a new App Deck](#the-standard-for-a-new-app-deck)). `HelpTest` checks that every screen has a topic, and the guide's table of access levels against `AccessTemplate`.

### 6.46 DScribbler (`dframework-dscribbler-core`, `dframework-dscribbler`, `dframework-dscribbler-fx`, `dframework-dscribbler-web`)

A note program inspired by Microsoft OneNote, from Quartus's brief, built as a
standalone App Deck in the way Tracker Three is.

- **One desk, two screens.** `NotesDesk` in core holds what's chosen and what's
  being typed, and does everything the screen can: choose, add, rename, delete,
  search and save. `NotesView` and `FxNotesView` only draw it, so the two
  behave alike and most tests need no screen.
- **Files, not a database.** `Notes` keeps a folder for each notebook and
  section, with its name in `name.txt`, and a text file for each page: the
  title, an empty line, then the text exactly as typed. There's no index to go
  wrong. Folders and files are named by when they were made, to the
  millisecond, which is their order and means a name can hold any character.
- **Pictures.** Each is a file beside its page's, named after it, and the text
  has a marker, `[picture: <page>-picture-1.png]`. `Pictures` finds the markers;
  one counts only on the page its file is named after, so nothing already typed
  changes. `Notes.addPicture` goes by how the data starts, not the file's name,
  and keeps the data as it is; a clipboard picture is made a PNG first. A
  picture taken off a page keeps its file until `NotesDesk.close`, so undo and
  pasting it on another page work. After a crash such a file is left, and goes
  when its page is deleted.
- **Photos.** A phone stores many JPEGs sideways, with an EXIF note of how to
  turn them, which neither Swing nor JavaFX follows. `Pictures.upright` reads the
  note and turns the picture as it's drawn. The file isn't changed.
- **Pictures in Swing.** `PageText` is a `JTextPane` where a picture is one
  character with an icon. A document filter asks before one is removed, however
  that happens. Its paragraphs have no minimum width: Swing would otherwise
  take two pictures side by side for a word that can't be broken.
- **Pictures in JavaFX.** JavaFX 21's text box can't hold one, so `PageArea` is
  built on [RichTextFX](https://github.com/FXMisc/RichTextFX) 0.11.8 (BSD
  2-Clause), used only by this module. Its `replace`, which every change goes
  through, asks before a picture is removed. Its right-click menu is
  DFramework's, with the editing items pointed at it.
- **Saving.** Half a second after the last key, before anything else is shown,
  and from a shutdown hook. A page is written beside the old file and then
  takes its place, so a crash leaves one or the other whole. When a save fails,
  the desk doesn't move and keeps the text.
- **One at a time.** Everything is read into memory at the start, so a second
  DScribbler would overwrite the first one's pages. A lock on `in-use.lock`
  stops it. The system lets go of the lock if DScribbler is killed.
- **Deleting** takes only the files DScribbler made. Anything else in a folder
  stays, with the folder.
- **The App Deck** is `dscribbler.json`, with one group and one Cartridge,
  `com.dframework.dscribbler.notes`. Another Cartridge is another line there and
  a dependency; `--applet` runs a different deck file. A Cartridge that needs
  the notes gets them from `Notes.get()`.
- **Focus in JavaFX.** A `SplitPane` puts its contents in the window only when
  it's first drawn, so `focusPage` waits for that before asking for the focus.
- **From Master Studio,** `StandaloneDeck` starts it in its own process, with
  the jars the build puts in a `dscribbler` folder, as for Tracker Three.

**The web version.** `dframework-dscribbler-web` (`com.dframework.dscribbler.web`,
on the class path) is `DScribblerWeb`, a server on the JDK's `HttpServer`, port
8300, that serves `web/dscribbler/` from `web/dist` and answers
`/dscribbler-api/` (`NotesApi`). Unlike Tracker Three's, whose screens live in
the server, the browser holds the page being typed and the server only keeps
notes, through the same `Notes`. `web/src/dscribbler/` is the browser's side.

- **Safety.** It listens on the loopback address unless it's started for other computers, when it always asks for
  [a login](#the-standard-for-a-new-app-deck). A
  request must name it as `localhost`, which stops another site pointing its own
  name at it, and a change needs the header `X-DScribbler`, which another site
  can't send.
- **The lock.** The notes are opened at the first request and closed when the
  last tab says goodbye, so the desktop can have them though the server is still
  running. Each tab says it's there every 30 seconds, and one not heard from for
  two and a half minutes counts as closed, because browsers slow a hidden tab's
  timers to one a minute.
- **Two tabs.** A page comes with a version, made from its title and text, and a
  save must give the version it began from. Otherwise it's refused, with a 409.
- **The page** is a `contenteditable` box, edited with the browser's own
  commands so that undo works. `readText` turns it into the page file's text,
  with the markers, and `pieces` turns that back. A `beforeinput` listener asks
  before a picture goes and keeps formatting out.
- **Closing a tab** sends what isn't saved with a `keepalive` request. Browsers
  limit that to 64 KB, so for a longer page the browser asks first.
- **`Help`** is the online help, shown by the parts every App Deck shares (see
  [The standard for a new App Deck](#the-standard-for-a-new-app-deck)). `HelpTest` checks its topics.

### 6.47 DVisualiser (`dframework-dvisualiser-core`, `dframework-dvisualiser`, `dframework-dvisualiser-fx`, `dframework-dvisualiser-web`)

Graphs of equations, from Quartus's brief, as a standalone App Deck. All the
work is in the core, which has no Swing or JavaFX and doesn't need
`java.desktop`, so that the web version uses the same engine.

- **`Equation`** reads an equation once, into parts that work themselves out for
  any x. It's a hand-written reader, one method for each kind of part, those
  that bind least first. A run of letters is a known name (`sin`, `cos`, `tan`,
  `sqrt`, `abs`, `pi`) or else single letters, so `ax` is `a*x`. `log`, `exp` and a
  few more are refused by name, because `l*o*g` is never what was meant. An
  `EquationException` has the words to show beside the equation.
- **`Ranges`** chooses the range of x. It looks at each curve from -10 to 10,
  then to 100 and 1000 each side, for where it crosses zero, turns, starts or
  stops, and fits those in. A curve with more than 12 such places in one look goes on
  repeating, so it doesn't widen the range. The range of y leaves out the few
  values that shoot off, when they'd flatten the rest.
- **`Graph`** works each curve out at 1601 places, in the graph's own units, so
  the same points suit any size and any toolkit. A `Curve` is in pieces. Where
  its value starts or stops, the edge is found by halving, so `sqrt(x)` starts at
  zero. A steep step is halved too: a curve's step shrinks and a jump's
  doesn't, so `tan(x)` is broken at each jump and `1000x` isn't.
- **`GraphPen`** is what `Graph.draw` draws with: `SwingGraphPen` on Java 2D,
  `FxGraphPen` on a canvas. So the axes, their numbers, the legend and the curves are
  laid out once. `Palette` has eight colours, each in a shade for light themes
  and one for dark.
- **`Bounds`** is one axis's range as it's typed, with the same rule for x and y:
  empty means chosen, and it's still chosen until both ends are right. `press`
  is an arrow: it moves an end to the next multiple of a round step, about a
  twentieth of the graph, so an end never passes the other. With a range of y
  set, the curves are worked out as before and the pen's clip cuts them off.
- **`Sheet`** is what's on the screen: the equations as typed, the letters'
  values and a `Bounds` for each axis. The views tell it what's typed and ask it for the graph.
- **`Waves`** is the Fourier screen: a `Shape` (square, sawtooth or triangle, each
  with its own series), how many sine waves to add, and what to show. It gives `Graph`
  a `Trace` for each curve, which is any function of x with its colour and thickness,
  so the points, the breaks at jumps and the drawing are the ones equations use. The
  ranges are fixed, so that nothing moves as waves are added. `FourierView` and
  `FxFourierView` are its screens.
- **The App Deck** is `dvisualiser.json`, with two Cartridges,
  `com.dframework.dvisualiser.equations` and `com.dframework.dvisualiser.fourier`. Other kinds of graph can be more
  Cartridges there.
- **Master Studio** starts it in its own process with `StandaloneDeck`, from the
  jars the build puts in a `dvisualiser` folder, as for DScribbler.

**The web version.** `dframework-dvisualiser-web` (`com.dframework.dvisualiser.web`,
on the class path) is `DVisualiserWeb`, a server on the JDK's `HttpServer`, port
8400, that serves `web/dvisualiser/` from `web/dist` and answers
`/dvisualiser-api/` (`GraphApi`). `web/src/dvisualiser/` is the browser's side.

- **The server keeps nothing.** At each key the browser posts all that's typed to
  `graph`. `GraphApi` builds a `Sheet` from it and answers with the ranges, each
  curve's points, the letters, and what's wrong beside each thing. So the
  equations are only read in one place. An answer to something older is dropped.
- **`waves`** is the same for the Fourier screen, with a `Waves`. Its numbers are cut
  to four decimals, which is finer than the screen, as there can be 52 curves for
  each step of **Play**. The page keeps the time for **Play**.
- **Colours** are the browser's to send back, so that an equation keeps its own
  when another is removed. One without a colour is new and is given one.
- **`drawing.ts`** draws the answer on a canvas, laid out as `Graph.draw` and
  `Ticks` do, so a change to one belongs in the other. The legend is HTML. `press` is the
  same arithmetic as `Bounds.press`, so that quick presses don't wait for answers.
- **Number boxes** say they're empty when they hold something that isn't a
  number, so the page asks `validity.badInput`. Their own arrows send an input
  event with no `inputType`, or `insertReplacementText` in Firefox, which is how
  the page tells a press from typing.
- **Safety.** It listens on the loopback address, answers only requests that
  name `localhost`, and `graph` and `waves` need the header `X-DVisualiser`, which another
  site's page can't send. A request can have 100 equations and 1 MB.
- **`Help`** is the online help, shown by the parts every App Deck shares (see
  [The standard for a new App Deck](#the-standard-for-a-new-app-deck)). `HelpTest` draws every example equation in it, so none can stop working unnoticed.

### 6.48 DPaint (`dframework-dpaint-core`, `dframework-dpaint`, `dframework-dpaint-fx`, `dframework-dpaint-web`)

A paint program, from Quartus's brief, as a standalone App Deck. The core does all
the painting, with `java.awt`'s pictures and shapes but no Swing or JavaFX, so a
stroke comes out the same in all three versions.

- **`Studio`** is the picture and what's done to it. A view tells it `press`, `drag`
  and `release`, with places in the picture's own pixels, and shows again the
  `Area` each one gives back. `cancel` puts back what a stroke not yet finished has
  changed.
- **Strokes** are drawn afresh over what was there, by how much of each pixel they
  cover, so a slow pencil line's edge is as smooth as a fast one's. `Tiles` keeps
  the coverage, and what was there, in squares of 64 pixels, only where the stroke has been.
- **`Picture`** is a size, its `Layer`s from the bottom up, and its frames' times. A layer has one
  picture, or one for each frame, so a layer added to an animation is there in all of them. `Studio`
  draws on one layer's picture and keeps the flattened result, which is what the views show.
- **Frames.** A `Picture` with frames' times is an animation, even with one frame. `Studio` adds, copies,
  moves and removes frames: the layers that already change get a picture for the new frame, and if none
  does, the layer being drawn on starts to. `Timing` is what **Speed…** asks for, with its limits, and
  `Player` says which frame is next and when the repeats are done. The browser's `Frames` follows the same
  rules.
- **Undo** keeps those squares for a stroke, and otherwise the `Picture` as it was. `Picture`s share
  the layers that haven't changed.
- **Selections.** What's marked is a rectangle, and a `Mask` of the pixels in it if it isn't all of them. The
  lasso fills its line to make one, and the wand uses `Filler`, which **Fill** uses too. `Studio.outlines` traces
  the lines round it for the screens, with 5000 corners at most, as a photo can have far more.
- **Brushes.** `Tiles.cover` keeps how much a stroke covers each pixel, so a soft or see-through stroke is even
  where it crosses itself. The spray's dots are spaced by how far the pointer goes, not by how fast.
- **`Gradient`** is two colours, a direction, and what it fills: `Studio.blend`.
- **Moving.** A selected part, or words just written, floats over the layer until something else is
  done, so however often it's dragged it's one step to undo.
- **Pasting** adds a layer with the picture floating over it, so moving it straight away is part of the
  same step. Turning a floating part, or deleting it, is a step of its own: `Floating.step` keeps
  the squares as they were when that step began, while `before` keeps the layer without the part.
- **`Turn`** moves whole pixels, so nothing is blurred and turning back gives the same picture.
- **`Clip`** is the clipboard, which each toolkit does its own way (`SwingClip`, `FxClip`). DPaint's own
  pictures come back exactly. For other programs on Windows, see-through parts are made white, as
  they can come out black there.
- **`Recent`** is the latest files, one path to a line in `~/.dframework/dpaint/recent.txt`. `Document` adds
  to it. A `Document` made without one, as in tests, writes nothing.
- **`Ink`** mixes colours, and recolours by keeping each pixel's lightness. **`Filters`** works out
  every filter from the pixels as they were, so moving a slider back loses nothing. A block of **Pixelate** is
  the average of everything in it, even what a lasso left out, so that a letter picked out by the wand
  doesn't keep its colour.
- **`Shadow`** is drawn from the shape of what's above it, blurred as `Filters` does. On a selected part or
  words, `Studio.shadow` puts it in the floating part, so the two move as one. On a layer, it's tried and
  kept as a filter is. `Studio.tryWords` shows words while they're typed.
- **`Amount`** is something chosen with a slider: each kind of filter, and of shadow.
- **`Filler`** fills outwards a row at a time from the pixel that's clicked. It takes in
  colours a little different, and mixes the new colour into the soft edges of
  lines beside it, so no pale rim is left.
- **`PictureFile`** opens by the file's contents, not its name, and reads the size before
  the picture, so that one that's too large is refused before it takes any memory. It turns a
  phone's photo the right way up, from its EXIF data. It saves to a file beside
  the old one and then swaps them, so a failed save leaves the old one whole.
  `lost` says what a kind of file doesn't keep of a picture.
- **`Gif`** reads every frame as it looks once those before it are drawn, with its time and how often it
  all repeats. It writes them with each frame's own colours if there are 256 or fewer, and otherwise the
  nearest 256. **`OpenRaster`** reads and writes `.ora`, a zip of PNGs and an XML list. It takes no
  outside entities from the XML, and opens groups of layers as single layers.
- **`Tool.glyph()`** is each button's picture, as an SVG path that all three
  versions draw in their own colours.
- **`PaintView`** and **`FxPaintView`** are the screens. Swing draws the `Studio`'s
  own image, and only the part in sight. JavaFX copies the changed pixels into its
  own images, in squares of 1024, as a graphics card can't always hold a large
  picture in one. What they ask goes through `Dialogs`, which tests answer.
- **`Help`** is the online help, the same in all three, shown by the parts every App Deck shares (see
  [The standard for a new App Deck](#the-standard-for-a-new-app-deck)). A tool with no topic fails `HelpTest`.
- **`DPaintInfo.PROGRAM`** describes DPaint to Export App Deck (6.32), for **Export DPaint**. The desktop versions have
  `dframework-dpaint-web` on their run time class path only so that it can go in a zip.
- **Closing.** `DPaintApp` and `DPaintFxApp` find the view in the window and ask it
  `mayLeave()` first.
- **The App Deck** is `dpaint.json`, with one Cartridge, `com.dframework.dpaint.paint`.
  Master Studio starts it with `StandaloneDeck`, as for DVisualiser.

**DPaint's web version.** `dframework-dpaint-web` is `DPaintWeb`, a server on the JDK's
`HttpServer`, port 8500, that serves `web/dpaint/` from `web/dist` and answers
`/dpaint-api/` (`PaintApi`). `web/src/dpaint/` is the browser's side.

- **The server has the picture**: a `Studio` in memory for each page, by a random id.
  An answer is the length of some JSON, the JSON, then the changed area's pixels,
  which the page puts on its canvas. Nothing is painted in the browser. Playing an animation asks for
  each frame in turn, and a filter's slider sends only its newest place.
- **One request at a time.** The page queues them. Where the pointer goes while one is
  away is sent together in the next, so drawing keeps up. Each stroke keeps its own places, so a quick
  second one can't be mixed into the first.
- **Letting go.** The page sends `close` as it closes, and `here` each minute. There can be
  eight pictures. For a ninth, one whose page hasn't been heard from for half an hour is let go.
- **The clipboard** is the browser's: `clipboard.ts`. <kbd>Ctrl</kbd>+<kbd>V</kbd> arrives as a `paste` event with the
  picture in it, which needs no permission. The menu's Paste has to ask for one. `copied` gives the
  page a PNG to put there. `paste` answers 409, with the question to ask, if the picture would have to grow.
- **Files** are the browser's: `files.ts` uses its open and save windows where it has them,
  and a file input and a download where it doesn't. `SizeDialog` has `NewSize`'s
  arithmetic, so a change to one belongs in the other.
- **`export`** says which kinds of zip can be made, and sends the web one. It's put together in a temporary folder,
  one at a time, and deleted once it's sent. No page's picture is in it.
- **Safety.** It listens on the loopback address, answers only requests that name
  `localhost`, and every `POST` needs the header `X-DPaint`, which another site's page
  can't send.

### 6.49 Office (`dframework-office-core`, `dframework-office`, `dframework-office-fx`, `dframework-office-web`)

Office is an App Deck with a Cartridge for each program: **DVerba**, the word processor, and
**DNumeri**, the spreadsheet. In the code they're `verba` and `numeri`. Both are in Swing (`OfficeApp`),
JavaFX (`OfficeFx`) and a browser (`OfficeWeb`). The App Deck meets [the standard](#the-standard-for-a-new-app-deck).

**The document.** A `Doc` is a page size and margins, how each style looks, and a list of `Paragraph`s.

- A `Paragraph` has a `Style` (normal text, or heading 1 to 3), a `ParaFormat` (alignment, line
  spacing, indents, space above and below, its place in a list, whether it starts a page), and
  `Run`s. A `Run` is some text that's all formatted alike, or a picture.
- A `CharFormat` says only how text **differs from its style**; null means as the style has it.
  `Styles.look` puts the two together, which is what a screen or a PDF draws. This is how Word
  documents are made too, for when they come.
- Runs that are formatted alike become one, so two documents that look the same are `equals`.
- **A place is a number**, as in `Doc.text()`: one for each `char`, one for a picture, and one for
  the end of each paragraph but the last.
- It never changes. `replace`, `format`, `setOut`, `styled`, `listed` and `indented` each make
  another, which shares every paragraph that's the same. So undo keeps whole documents, and costs little.

`Draft` is a document that's being written: what's selected, undo and redo, and whether it's saved.
A word that's typed a letter at a time is undone at once. Undo goes back a thousand steps, or as many as fit
in 256 MB, or in an eighth of Java's memory if that's less. When it's full the oldest steps go. The document and
the newest change never do. A screen shows a `Draft`'s document, and
sends it each change. `Finder` looks for words, never a pattern, and `Counts` counts them.

**Rich text** is our own reader and writer. Java's `RTFEditorKit` was tried first: it lost pictures,
lists, links and highlights. `RtfWriter` writes everything that isn't ASCII as Unicode numbers.
Pictures are PNG and JPEG as they were in their own files; a GIF or BMP becomes a PNG.
`RtfReader` reads other programs' files as well as ours: code pages, style sheets, both kinds of list,
fields and Word's doubled pictures. What it can't keep, such as tables, headers or footnotes, is in
`Opened.lost()`, and `Lost.message` says it in words. **Ask before saving over a file that lost something.**

**Plain text.** `TextForm` remembers a file's encoding, its byte order mark and how its lines end, even
if they end differently from one another, and writes it back that way. A file that isn't Unicode doesn't
say what it is, so it's taken to be Windows' Western European. `DocFile.loses` says what a formatted document would lose.

**PDF.** `PdfFile` sets the document out on pages itself and draws them with **Apache PDFBox**, so that
no screen is needed.

- **Fonts** go inside the file, with only the characters that are used. `Typefaces` finds this
  computer's TrueType fonts, and leaves out any whose maker doesn't allow it. For one that isn't here
  it uses another of the same widths, such as Liberation Sans for Arial, so lines end in the same places.
  `Printed.replaced()` says which.
- A character that a font doesn't have comes from another. If none has it there's a question mark, and it's in `Printed.missing()`.
- A paragraph never leaves one line alone on a page, and a heading stays with what's under it.

**The screens.** RichTextFX, which DScribbler uses, has no indents for a first line, no list marks that wrap properly and no pages, and Swing's
text pane has the same gaps, so both screens draw the page themselves. They're thin, as everything they have in common is in the engine:

- `PageLayout` sets a document out once, for the screens, the printer and the PDF, so lines and pages end in the same places in
  all of them. It only sets out the paragraphs that changed. It draws on a `Pen`: `SwingPen`, `CanvasPen`, `PaperPen` or a PDF.
- `Editor` is what a person can do to one document, `Pointer` is the mouse, `PageStack` is the pages one under another, and
  `Desk` is the open documents. `Desk` asks its questions through `Asks`, which the tests answer.
- `Commands` has every button, menu item and key, so both versions have the same ones.
- `Clipped` is what's on the clipboard. `HtmlReader` cleans a web page that's pasted: it keeps the words and the
  formatting DVerba has, and never fetches anything.
- `PictureCache` keeps only the pictures on the pages that show and the one each side, no larger than they're shown. A large one is
  read in the background, one at a time, and never whole if it's shown much smaller.
- A PNG that was cut short is only found out when it's read. `PageLayout` draws a "Damaged picture" box in
  its place, on the screen, on paper and in a PDF. Its bytes are saved as they were.
- JavaFX's own print dialog belongs to `java.awt`, which is headless beside JavaFX, and would print without asking. `FxPrinting` has one of its own.

**Office's web version.** `dframework-office-web` is `OfficeWeb`, a server on the JDK's `HttpServer`, port 8600, that serves `web/office/` from
`web/dist` and answers `/office-api/` (`VerbaApi`). `web/src/office/` is the browser's side.

- **The server has the documents**, each a `Held`: an `Editor`, and what its file was like. It sets out the pages with
  `PageLayout`, so lines and pages end where they do on the desktop. `Drawn` is another `Pen`, which writes down what to draw: words, boxes and
  pictures, in points. The page draws that on a canvas for each page that shows, with the server's own font files.
- **`do`** takes a list of what was done, such as `type` or `click`, and which pages show. It answers with the cursor, what's selected,
  how the text there is, and only those pages that the browser hasn't already drawn.
- **Typing doesn't wait.** The page has one request on its way at a time. Keys typed meanwhile go together in the next.
- **The keys** go to a box that isn't seen, kept at the cursor, so input methods and a phone's keyboard work. It's named *Document* for
  a screen reader, which is told the page and the word count but can't read the text back yet.
- **The clipboard.** What's copied is web formatting and plain text, with an id for DVerba's own copy, which the server keeps so that
  pasting it loses nothing. Pasted web formatting goes through `HtmlReader`, as on the desktop.
- **Files** are the browser's, as DPaint's are. **Print** opens the PDF, as a browser would break the lines its own way.
- **Letting go.** The page sends `close` as it closes, and `here` each minute. Someone can have twelve documents.
- **Safety** is as DPaint's: the loopback address, `localhost` only, and the header `X-Office` on every `POST`. Fonts are
  given only to those who may use the documents.

**Trying it in another program.** [`docs/office/dverba-sample.rtf`](office/dverba-sample.rtf) has everything DVerba can write, and says
what each part should look like. A test checks that it's what DVerba writes now.
LibreOffice 26.8 shows it all as it should. Microsoft Word hasn't been tried.

**Files are untrusted.**

- The most is 256 MB for a file, 10 million characters, 200,000 paragraphs, 25 MB and 50 million pixels
  for a picture, and 2,000 groups inside one another. A picture's size is read before it's drawn.
- A file that starts with `%PDF-` is refused, whatever it's called, so a PDF is never opened as text and saved over.
- A large picture is read once into the memory, and one that's there many times is kept once. If the memory still runs out, the file is refused and the open work goes on.
- An embedded object's data is skipped unread. Only its picture is kept.
- `CharFormat.allowed` is the only way in for a link: `http`, `https` and `mailto`, and nothing else. Nothing is ever fetched.
- **What's saved can be opened.** `DocFile.save` stops as soon as a file would be larger than the most, before the old one is
  replaced. `DocFile.check` does it earlier, when something is pasted or a picture is added. Characters and paragraphs are checked as they're typed, too.
- `DocFile.save` writes a file beside the old one, makes sure it's on the disk, and swaps them.
- **A save that's cancelled or fails changes nothing.** What's known about a file, such as its kind and what's been agreed about it, changes only once a file has been written.
- In Chrome and Edge, choosing a file that's already there empties it at once, before anything is written. So the page asks everything first, and has the
  new contents ready, before the browser's window opens. If that last write fails, a file chosen there stays empty. Only the one being replaced is at risk, and the work is still open.
  DPaint does the same, with the same code, in `web/src/core/saving.ts`.

**How fast it is.** A 100-page document of 66,700 words, on Dale's computer: a typed letter 0.1 ms with its page set out again, finding 6 ms,
opening 46 ms, saving 12 ms, and a PDF 0.2 seconds. Looking for the fonts takes about a second, once, in the background as Office starts.
`ComfortTest` measures it, and prints the numbers.

On the screen, in 102 pages with 23 photos of two million pixels, from a key to its letter being drawn: 3 ms in Swing, and one in twenty takes
more than 6 ms; 3 to 7 ms in JavaFX, and one in twenty takes more than 9 to 19 ms. That was in a real window on a virtual screen, with no graphics card. JavaFX then paints
its canvas on a thread of its own, which with no graphics card takes about 20 ms.

In a browser on the same computer (Brave, no graphics card), in 116 pages with 20 pictures, from a key to the page changing: 20 ms, and one in twenty takes more than
32 ms. With 120 ms added to each answer, as a distant cloud host might, a key shows after 66 ms on average and 133 ms at worst, as some go with an answer that's already
due.

**Recovery copies.** `com.dframework.office.recovery` keeps copies of unsaved work, on the desktop so far. It knows nothing of documents, so another App Deck could use it.

- `Recovery` has a folder for each person, and in it one for each running program, which holds an operating system's lock on `in-use.lock`. The system lets go of the lock however the program ends, so work
  in a folder that isn't locked is work that was left. A folder that can't be locked gets no copies.
- `Desk` and `BookDesk` give it a `Copy` with each change. A `Doc` and a `Book` never change, so that costs only a reference, and the copy is written on a thread of its own. `VerbaCopy` always writes
  rich text and `BookCopy` OpenDocument, whatever the file was, with its path, kind and settings beside them.
- `Timing` says when: 2 seconds after a pause, and every 10 while typing goes on. After a copy it waits ten times as long as that one took, up to 60 seconds. After a failure it tries again with the
  next typing, or in 60 seconds.
- **The file** (`RecoveryFile`) is a line of text, a format number, the details and their SHA-256, the work, and a SHA-256 of everything. A file with another format number is listed and left alone. Change `FORMAT`
  if the layout ever changes. It's written as `.part`, forced to the disk, then swapped in.
- **The list checks only the details.** Reading all of every copy would make a start slow with large ones. So a copy whose work is damaged is listed as a good one until someone presses Open. Then
  its SHA-256 doesn't match, so Office says that it's damaged, opens nothing, and leaves the file where it is.
- **Windows can let go late.** It can take a moment after a program is ended to release its locks and files. So `offer` looks as Office starts, and then once a second for half a minute while
  there's any other program's folder. What turns up is offered then, or added to the list if that's open. A half-written file that can't be deleted yet is left for next time.
- **Opening one moves it** into this program's folder, so two can't open it, and it stays until that work is saved or closed. Don't Save deletes nothing until the tab has really closed.
- **The most** is 2 GB in all. At the most, new work isn't copied, and work that has a copy still is. `unprotected()` says what has none, for the status line.
- Files are untrusted: the details can be 8 MB, the work 600 MB, and each is then read with the same limits as any file.
- `Recovering` is the window's lists, words and questions. `RecoverDialog` and `FxRecoverWindow` only draw it.

Copies take 13 ms for a 116-page document, 0.3 seconds for 100,000 cells with 10,000 formulas, 1.5 for a million cells, and 1.9 for 120 MB of photos, though one of those took 10.
Typing was timed on a hidden screen, from a key to its being drawn, with a copy about every second, many times more often than usual. These are the middle times, with one in twenty over the second figure:

| | Recovery off | Recovery on |
|---|---|---|
| Swing, 116 pages | 3.9 ms, 7.7 | 4.0 ms, 7.9 |
| Swing, 100,000 cells | 26.0 ms, 37.6 | 26.4 ms, 38.2 |
| JavaFX, 116 pages | 2.7 ms, 4.6 | 2.6 ms, 5.0 |
| JavaFX, 100,000 cells | 31.7 ms, 41.8 | 35.7 ms, 47.7 |

[`docs/office/where-we-are.md`](office/where-we-are.md) says what's done, what's next and what was decided, for when Office is picked up again.
[`docs/office/power-cut-test.md`](office/power-cut-test.md) has the steps for trying it with a real loss of power, on a copy of a virtual machine.

**DNumeri's engine** is the package `com.dframework.office.numeri`.

- A `Book` is some `Sheet`s, and neither ever changes, so undo keeps whole workbooks that share what's the same. A `Workbook` is one that's being
  worked on: typing, pasting, filling, inserting, sorting, finding, undo, and what each cell comes to.
- A `Formula` is kept as its pieces, with its references as `Ref`s, so they can be moved without reading it again. A function is one entry in
  `Functions`: its name, how it's written, what it does, and its code. That's all it takes to add one.
- **Working it out.** `Calc` knows what each formula refers to. After a change, it works out only what depends on it, each formula once and after
  what it needs. A formula that needs itself shows `#CIRCLE!`, and those that only need one of those are still worked out, as `IFERROR` may not mind. No step
  calls itself for each link in a chain, and a change that would take more than 1.5 billion looks at cells is given up as `#TOOMUCH!`.
- `SUM` and `COUNT` leave out cells that hold TRUE or FALSE, as Excel does. **LibreOffice counts TRUE as 1**, so the same `.ods` file can give a different total there.
- **Problems** are `#DIV/0!`, `#VALUE!`, `#REF!`, `#NAME?`, `#CIRCLE!`, `#N/A`, `#NUM!` and `#TOOMUCH!`. `Workbook.problem` says what's wrong in plain words, and where it began.

**How numbers are held.** As exact decimals of up to 34 digits (`BigDecimal`), not the binary numbers most spreadsheets use, because 0.1 can't be written exactly in
binary. So 0.1 + 0.2 is 0.3, `=0.1+0.2=0.3` is true, a thousand lots of £0.10 are £100.00, and 2.675 rounds to 2.68. Two numbers are the same if their first 30
digits are, so a third times three is 1. Half is rounded away from nought. A power that isn't a whole number is worked out in binary, to 15 digits. Other
spreadsheets keep about 15 digits, so a longer number loses its last ones if it's opened in one of them.

**How dates are held.** As days since 30 December 1899, with the time as part of a day, to a thousandth of a second. LibreOffice does the same, and Excel does from 1 March 1900. A date is a
number whose format says it's one, for the years 1 to 9999. There are no time zones.

**DNumeri's screens** share everything that isn't drawing, as DVerba's do.

- `BookEditor` is one workbook with what's selected in it. `BookDesk` has the workbooks that are open, and asks what has to be asked. `BookCommands` has every button, menu item and key.
- `Sight` says which cells are in sight, with frozen rows and columns, and what's under the mouse. `Pointing` puts a cell in a formula when it's clicked.
- `GridDraw` draws cells with DVerba's `Pen`, so the screen, the paper and a PDF look the same. `BookPages` cuts the sheets into pages. It's a `Pages`, as `PageLayout` is, so
  both programs print and save PDFs with the same code.
- In Swing they're `NumeriView`, `GridView` and `NumeriAsks`, and in JavaFX `FxNumeriView`, `FxGridView` and `FxNumeriAsks`. Only the cells in sight are drawn, however large the sheet is.
- The cell that's being typed in and the bar above share their text. What's typed is put in its cell before anything else is done, such as saving, printing or closing.
- The File menu acts on whichever program is on the screen.

**Nothing is guessed.** `3/4/2026` and `1,234` can each mean two things. Until someone says which, they stay as text, and `Entry.Typed.ask` says what to ask. Dates such as
2026-04-03 and 3 Apr 2026, and numbers such as 1,250.50, can only be read one way, so nothing is asked. Text that starts with a nought, such as 00123, stays text. In a formula, the decimal mark is always a point.

**OpenDocument files** (`.ods`) are its usual kind, read and written with the JDK's own zip and XML, in `OdsReader` and `OdsWriter`.
What can't be kept (`NotKept`) is said when a file is opened, and so are functions that DNumeri doesn't have, whose formulas are kept.
A file must declare the names `of` and `ooo`, though it uses them only inside values: without the first LibreOffice can't read a formula, and without the second it doesn't freeze rows.

**CSV.** `Csv.guess` suggests the separator and encoding, and `Csv.preview` shows what they'd give. A field becomes a number only if it would be written the same again, so
00123 and a 16-digit card number stay text, and one that starts with `=` is never a formula. `BookFile.losesAsCsv` says what a CSV file can't keep.
Text that starts with `=`, `+`, `-` or `@` could be run by another spreadsheet as a formula: `BookFile.risky` finds it, and `Csv.Guard` saves it as it is, or with a `'` before it.
DNumeri says which cells have some, and saves them unchanged unless someone asks for the `'`. An ordinary negative number such as -5 isn't one of them.

**Its files are untrusted too.** The most is 256 MB, or 1 GB unzipped; 256 sheets; 2 million filled cells; 100,000 characters in a cell; and formulas of 8,192 characters,
64 deep. A file with a document type is refused, so there are no entities. Macros aren't run, and links to other files aren't followed. Excel files, PDFs, files with passwords and files with their end missing are refused.
A save that would pass a limit stops before the old file is replaced.

**How fast DNumeri is.** With 100,000 filled cells and 10,000 formulas, on Dale's computer: typing in a cell that nothing needs 0.08 ms, in one that formulas need 14 ms, and in one that 4,000 need 26 ms.
All of it is worked out in 108 ms. Inserting a row takes 322 ms, sorting 453 ms, saving 387 ms and opening 648 ms. That's the engine alone. `SpeedTest` measures it, and prints the numbers.
On the screen, with a formula that needs the cell and everything drawn again, a value takes 34 ms in Swing and 45 ms in JavaFX with no graphics card. JavaFX clips the cells on whole
pixels: on parts of them, it took 75 ms to draw them and not 8.

**DNumeri in a browser.** `NumeriApi` answers `/office-api/book/`, behind the same login and checks as DVerba. `web/src/office/Numeri.tsx` is the page's side.

- **The server has the workbooks**, each a `HeldBook`: a `BookEditor`, and what its file was like. What's asked is in `Question`, so the browser and the desktop ask the same things in the same words.
- **The page works out where the cells are**, in `sight.ts`, with the sizes that the server sends. So scrolling, selecting and pointing at cells for a formula don't wait for an answer.
  Tests check that it gives the same places as `Sight`.
- **Cells are drawn in parts** of 40 rows and 10 columns, by `GridDraw` with the same `Drawn` pen as DVerba's pages. Each part has a key made from what's in it, and only a part whose key
  has changed is sent.
- **Typing doesn't wait.** What's typed is sent in order, one request at a time. If something can't be put in its cell, it's given back to be corrected, and what was typed after it isn't done.
- No browser has a box as tall as a million rows, so past a certain height the scroll bar stands for the sheet rather than measuring it.
- Someone can have twelve workbooks open, apart from their documents. Saving over a file that another program has changed since it was opened asks first, where the browser can tell.

In Brave, with 100,000 filled cells and 10,000 formulas: opening took 0.86 seconds, an answer to a typed value 47 to 85 ms, and scrolling to new cells 7 to 53 ms.

**Trying it in other programs.** [`docs/office/dnumeri-sample.ods`](office/dnumeri-sample.ods) has a budget, and each function beside its formula. LibreOffice 26.8, made to
work them all out for itself, came to the same answers. A test reads the file that LibreOffice saved from it. Microsoft Excel hasn't been tried.


### 6.50 The Learning System, and Sets and Numbers (`dframework-learning-core`, `dframework-sets-core`, `dframework-sets`, `dframework-sets-fx`)

From Dale's and Quartus's brief: a series of lessons, each its own Cartridge, in an Outlook bar group of their own. Sets and Numbers is the first, in
eight parts.

**What lessons share** is `dframework-learning-core`, a JPMS module (`com.dframework.learning`) that needs only Special Relativity's `Pen`, with only what the next lessons will want:

- `Lesson`: a subject and a place in its series. Its `order()` puts lessons on the Outlook bar by subject, then place. `Lesson.GROUP` is *Learning System*.
- `LessonFile`: a lesson's words and exercises, from one text file of `name: words` lines, which Swing, JavaFX and the web all read. An `exercise:` line starts an
  exercise, and `---` ends it. The lesson opens the file with its own class and passes it on, because a module's files are hidden from other modules. A name given twice, or an exercise with something missing, is an error, so a mistake can't reach the screen.
- `Exercise`, and `Practice`, which picks exercises and answers them: a hint first, then why the answer given is wrong, if the file says, and then the right one and why.
- `Fraction`: an exact number, one `BigInteger` over another in lowest terms. `read` takes whole numbers, fractions and decimals, and decimals that go on for ever, whose
  repeating part must be there twice (`0.1818…`) or in brackets (`0.(18)`), so 0.999… is read as exactly 1.
- `Answer`: judges what was typed, always by comparing `Fraction`s and never rounded decimals. The kinds are any `number`, one written as a `ratio` or a `decimal`, another
  `name` for a fraction, and any number `between` two. Something that can't be read, or isn't written the way that was asked, doesn't count as a try.
- `LessonBoard`: one part of a lesson, and `ViewsBoard`, one with a few views to choose from. `LessonInfo` is everything a screen needs to know about a lesson.
- `Rings`, for two or three rings that cross and where names go in each part, and `Shapes`, for the rest that more than one lesson draws.
- `SharedIdeas`: the list behind *Same idea elsewhere*. See [6.51](#651-adding-to-towers-and-what-lessons-now-share-dframework-learning-dframework-learning-fx-dframework-towers-core-dframework-towers-dframework-towers-fx).
- `NumberLine`: where numbers go across a picture, and the nearest mark to a place on it. It counts marks from the first one on the line, exactly, so it's still right when
  zoomed in further than a `double` could tell two numbers apart.

**A `Board` is a part of the lesson.** `SetBoard`, `VennBoard`, `CountBoard`, `FractionBoard`, `RealBoard`, `EquationBoard`, `PlaneBoard` and `InfinityBoard` hold where the person is, set the picture up for each idea or exercise from its `setup` line, draw it, take
presses, drags and keys, judge answers, and list the part's buttons as `Command`s. The Swing and JavaFX `LessonView`s, which every lesson uses, only lay it out and pass on what's pressed, so they
can't differ. A new part is a new `Board`, and its words.

**Names for colourings.** In `Venn`, a part of the picture is a number whose bits say which rings it's inside, and a colouring is a number with a bit for each part. The
names are found by building every expression from simpler ones, shortest first, and keeping the first that makes each colouring. That gives a shortest name for all 16 with two
rings and all 256 with three, in about 0.15 seconds, once. `terms` finds the fewest plain descriptions, such as "likes tea, but not coffee", that together say the same. Exercises
compare colourings, not names, so any equal answer is right. An exercise keeps the number of rings it starts with: `commands` leaves out **Two rings** and **Three rings** until it's closed.

**Numbers.** `CountBoard` has a walk along a line, and which numbers there are yet: a walk to where there's none has broken hops and no answer. `FractionBoard` has three
views: a fraction as parts and as a point, over the map; two ends with the number halfway between them; and a long division. Finding one between again makes the last one an
end, from one side and then the other, and zooms in; it stops after 40, and says that the numbers don't. `Division` divides a digit at a time until the remainder is 0 or one
comes round again, and gives the ring of remainders that's drawn. `NumberMap` draws the sets inside each other, each with its own kind of line, and puts a number in the
smallest it belongs to. Each part shows the sets it has reached. The irrational numbers have no box: they're the part of ℝ that's outside ℚ.

**Parts 5 to 8** have a few views each, so they share `ViewBoard`, a `ViewsBoard`, which holds the view, its buttons and its keys. If one of the views is the map, a `Sorter` has eight numbers to
put on it. A number only stays in the smallest set it's in, and otherwise the lesson says whether it isn't in that set or is in a smaller one too. The numbers, their homes and the reasons are in `lesson.txt`.

- `RealBoard` swings the diagonal of a unit square down to the line, and hunts for √2: for any bottom up to 5,741 it finds the nearest top, and says by how much the top squared misses
  twice the bottom squared. Everything is in whole numbers, so "it's never 0" is exact.
- `EquationBoard` has `ax² + bx + c = 0`, and `Equation` solves it exactly: it takes squares out of the root, and writes the answer in one simplest form, such as (1 + √5)/2. So two
  solutions are equal when their names are. It works out the left side as a `Fraction` at every tenth. Dragging goes from tenth to tenth, so it never lands on √2; pressing the ring does.
- `PlaneBoard` has complex numbers with whole parts, turned by i and −1, added and multiplied. Lengths are exact roots.
- `InfinityBoard` pairs the counting numbers with the evens and the integers, goes through the grid of fractions by its diagonals, and has one table for both of Cantor's arguments: digits
  that can be changed, with the number that's never on the list, and subsets, with the one that nobody was given. The new number has only 5s and 6s, so it can't be another name for one that's listed.

**In a narrow window**, the parts that aren't open are only their numbers on the buttons, in all three versions, and the desktop leaves out a label beside the answer. If that's not enough, Swing gives the answer box and the buttons less room too, and in a look whose buttons are roomy whatever they're told, such as the Mac's own, a row can wrap. The
room for that second line is then always kept, so the picture never changes size.

**Drawing.** It uses Special Relativity's `Pen`, with nothing added. The stripes are lines clipped exactly: each is cut where it meets a ring or a name, and only the pieces inside
coloured parts are drawn. Names of people are placed by trying places inside the part, with the most room first. The rings stop at the names, so no line runs through one.
`Drawing`, Swing's shared picture, now has an accessible name and description, which it didn't, so a screen reader can read any tutorial's picture that sets them.

**How it works** is `background.txt`, in the same format as the tutorials'.

**DFramework Web** has it as `SetsScreen`, which is `LessonScreen` with this lesson in it, with `web/src/cartridges/learning` and `web/src/cartridges/sets`, ported class for class. Vite builds the lesson's words and background
in from the desktop's files. The port was compared with the desktop once: every idea, every exercise and all 272 colourings, 323 pictures with their words, drew the same lines
in the same places. Parts 3 and 4 were compared the same way: every walk and every fraction, in about 1,500 pictures. With parts 5 to 8, all eight were given the same 7,200 random presses, drags, keys and buttons in both, and every line drawn, word and button was the same. In a browser, the picture takes the pointer, so a finger drags what's in it.

### 6.51 Adding to Towers, and what lessons now share (`dframework-learning`, `dframework-learning-fx`, `dframework-towers-core`, `dframework-towers`, `dframework-towers-fx`)

The second lesson, from Dale's and Quartus's brief, in two pull requests: parts 1 to 3, then powers, tetration and the ladder.

**A second lesson showed what the first should share.** Sets and Numbers had its own screens and its own board. Both now belong to the Learning System: a lesson is a `LessonInfo`, its
boards, its `lesson.txt` and `background.txt`, and a `LessonPlugin` of a few lines for each toolkit. The words that every screen uses, such as *Next* and *Check*, are in
`dframework-learning-core`'s `common.txt`, which `LessonFile.of` reads before the lesson's own. Each lesson still opens its own file, because a module's files are hidden from others.
Before and after the move, Sets and Numbers was given the same random presses, drags, keys and buttons, on the desktop and on the web. All 1.13 million lines recorded, of what was drawn and said, were
the same.

**Six boards.** `TowersBoard` is a `ViewsBoard` that keeps its view during an exercise done in the picture.

- `AddBoard` has people in two rings, walks along a line, and three numbers with brackets. The sum it shows for the rings is |A| + |B| − |A ∩ B|, in plain words. The symbols are only in
  How it works, as Dale and Quartus decided.
- `MultiplyBoard` has up to 7 rows of 7 dots. The first number is always the rows. It can have no rows, or nothing in them. A cut needs a dot on each side, so there are at least two in a row
  while cutting.
- `BeyondBoard` has the rectangle with fractions for sides, −3 to 3 steps of −4 to 4, which turn round if the first number is negative, and the same answers as a list. Everything is an
  exact `Fraction`.
- `PowerBoard` copies dots first across, then down, then across again, so a power is always a shape you can read. How high each number can go is chosen so that any two can be swapped and still
  fit. It never shows 0⁰: most people take it to be 1, but some books don't, so it's only in How it works.
- `TowerBoard` works a tower out from the top, one press at a time, and holds the answer back until then. Values are `BigInteger`s (`BigInt`s on the web). A power bigger than 65,536 isn't
  used: the answer is then too big to write, and the board says so, with the power itself. So the biggest number it makes is five 2s, whose 19,729 digits are worked out, and not kept in a file.
- `LadderBoard` has one rule for every step above adding: write the first number down as many times as the second says, with the step below between, and work from the right. *Unfold* shows that
  rule at work. Of its 60 sums, four are too big to write: 3 ↑↑ 4, 2 ↑↑↑ 4, 3 ↑↑↑ 3 and 3 ↑↑↑ 4.
- `Rows` draws lines one above another with one chosen, for the lists in parts 3, 4 and 6.

**Multiplying by 0 isn't a setup for powers.** 2⁰ is 1, not 0. Part 4 contrasts the two: multiplying by 0 always gives 0, but multiplying by nothing at all leaves 1.

**Same idea elsewhere.** `ideas.txt`, in `dframework-learning-core`, has each idea once, with the parts that share it. `SharedIdeas.from(lesson, there)` keeps the ideas that this lesson shares with
another that's there, so the engine never offers a way to nowhere. The desktop asks `PluginServices.canOpen`, and opens the other with `open(id, Map.of("part", "2"))`, which
`LessonPlugin.onRequest` understands. That already worked between Cartridges, in App Decks and in Master Studio, so nothing in the host changed. On the web, `useLessons` does the same from the bar that's shown,
and keeps each lesson's boards, because a screen there is taken down when another opens. A new lesson adds its lines to `ideas.txt`. A test checks that every part named there exists, with that name.

**The picture never changes size.** Each screen keeps room for the longest words, the longest row of buttons and the longest line of keys. The JavaFX and web screens now do this for the buttons and keys as
well, because part 3 has eight buttons, which wrap in a narrow window. On the web, a picture is never less than 170 pixels tall, so a small window scrolls.

---

## 7. Testing strategy

**2576 tests**, all run by `./gradlew build`, at home and on GitHub.
DFramework Web has 451 more of its own, run by `npm test` in `web/` with
Vitest and jsdom.

### Checks on GitHub

GitHub builds and tests every pull request on Linux, Windows and macOS, and
does it again each time `main` changes. The badge at the top of the README
shows how `main` is doing.

| File | What it does |
|---|---|
| `.github/workflows/build.yml` | Runs `./gradlew build` on all three systems, with Temurin Java 21. The checks are called `build (ubuntu)`, `build (windows)` and `build (macos)`. A failure on one doesn't stop the others. On Linux it then runs `./gradlew run --dry-run`, which checks every program's `run` task without opening a window |
| `.github/scripts/TestSummary.java` | Counts the tests, and lists any that failed or were skipped, on the run's summary page |
| `.github/workflows/web.yml` | Tests and builds DFramework Web (`npm ci`, `npm test`, `npm run build` in `web/`) on Linux, with each Node line `web/package.json` accepts: 22, 24 and 26. It runs only when `web/`, Erin's Spectrum icons, `applets/` or the workflow itself change, so most pull requests don't show it. The checks are called `web (node 22)`, `web (node 24)` and `web (node 26)` |
| `.github/workflows/container.yml` | Builds the App Decks' container on Linux from a fresh copy, and runs `container/check.sh` on it: each of the five starts, refuses what it should, does its main job, and keeps its work when it's replaced. It publishes nothing |
| `.github/workflows/release.yml` | Puts the jars and the Master Studios in a draft release when a version tag is pushed. See [Releases](#releases) below |
| `.github/dependabot.yml` | Each week, looks for newer libraries, actions and DFramework Web's npm packages, and opens a pull request for each. The web's small updates come together in one. It waits until a release is two weeks old, except for security fixes, and stays on JavaFX 21 and AtlantaFX 2 |

**A green tick isn't the whole story.** A test that can't run on a system
skips itself, so look at the counts too. About a dozen are skipped on
Windows and on macOS, mostly App Manager's tests of quitting a real Linux
program. If JavaFX couldn't start, the tick could still be green, with
about a hundred tests skipped.

**The run tasks.** `./gradlew build` never starts a program, so it can't see
a `run` task that Gradle's configuration cache refuses. That happened with
both Master Studios (#99). So on Linux the build also plans every `run` task
and saves its configuration, without starting anything. In a build script,
code inside `doFirst` or `doLast` mustn't use a `val` from the script itself:
copy it to a `val` inside the task's own block first.

**The screen.** Swing and JavaFX tests open real windows. GitHub's Windows
and macOS computers have a screen. Linux ones don't, so the build runs under
`xvfb-run`, which pretends to be one. JavaFX works there as it is, so there
was no need for Monocle.

**Real commands.** `RealOperationsTest` runs every OS Commander operation
that can run on that system. They only look, so it's safe. The summary page
lists how each got on, under *OS Commander's operations, run for real*. On
Windows, App Manager and Port Watch list the real apps, services and
ports too. GitHub's computers have no Arch Linux, so the pacman operations
are still tested from sample output only, and winget's two are left out,
because someone has to agree to its terms first.

**When a run fails:**

1. On the pull request, choose **Details** beside the red check, then
   **Summary**. The failed tests are listed there, each with its reason.
2. For the whole story, scroll down to **Artifacts** and download
   `test-reports-windows` (or `-ubuntu`, `-macos`). Unzip it and open
   `index.html` in a module's `build/reports/tests/test` folder. They're
   kept for 14 days, and only for failed runs. The job's own log has each
   failure in full as well, with what an exported copy said if one was started.
3. If no test failed, the trouble is in the build itself: open the job and
   read the step with the red cross.
4. If a job was cancelled without running any steps, GitHub had no computer
   free for it, which happens with macOS. Nothing is wrong with the code:
   choose **Re-run jobs**, then **Re-run failed jobs**.

**The same checks at home,** before pushing:

```sh
CI=true ./gradlew build --continue           # with the real operations, as GitHub does
java .github/scripts/TestSummary.java        # the same summary
xvfb-run -a ./gradlew build                  # on a Linux computer with no screen
```

For DFramework Web: `cd web`, then `npm ci`, `npm test` and `npm run build`.

In Windows PowerShell, the first is `$env:CI='true'; .\gradlew.bat build --continue`.
Without `CI`, that one test is skipped and the rest run as usual.

The tests run afresh each time (`--no-build-cache`), so a tick never comes
from an earlier run's results. The workflow can only read the repository and
uses no secrets.

### Releases

`.github/workflows/release.yml` makes a **draft** GitHub Release when a tag
beginning with `v` is pushed. It never changes the version or makes a tag:
Dale chooses both. To make a release:

1. Set `version` in `gradle.properties` (say `4.3.0`), through a pull
   request as usual, and merge it.
2. Tag that commit on `main` and push the tag:

   ```sh
   git switch main && git pull
   git tag -a v4.3.0 -m "DFramework 4.3.0"
   git push origin v4.3.0
   ```

3. Under **Actions**, the *release* run builds and tests everything on Linux,
   then makes the draft. It's under **Releases** on the repository's page,
   seen only by people who can change the repository.
4. Read it, edit the notes, then choose **Publish release**, or delete it.

**What's in it:**

| Download | What it is |
|---|---|
| `dframework-4.3.0-jars.zip` | Every module's jar with its `-sources` and `-javadoc` jars, 90 in all, and a `SHA256SUMS.txt` for them |
| `dframework-demo-4.3.0.zip` | Master Studio, for any system |
| `dframework-fx-demo-4.3.0-linux.zip`, `-linux-aarch64`, `-win`, `-mac`, `-mac-aarch64` | Master Studio for JavaFX, one for each system |
| `SHA256SUMS.txt` | Checksums for all the zips |

Each is Gradle's usual distribution: a folder with `bin` (start
scripts for Linux, macOS and Windows) and `lib` (every jar it needs). It
needs Java 21 installed. JavaFX's own jars differ from system to system,
so `dframework-fx/build.gradle.kts` takes `-PjavafxPlatform=win` (or `mac`,
`mac-aarch64`, `linux`, `linux-aarch64`) to build for a system other than
the one it's on. Without it, the build uses this computer's, as before.

The release notes begin with `.github/release-notes.md`, which says what
each download is and how to start it. Edit that file to change them for
every release. The notes start as a list of the pull requests
merged since the last release (the first lists them all).

**It stops, and makes nothing,** if:

- the tag doesn't match the version: `v4.3.0` with `version=4.2.0` would
  give jars called 4.2.0;
- the tag isn't on a commit on `main`;
- a test fails;
- a release for that tag already exists.

To try again, delete the tag (`git push --delete origin v4.3.0`, then
`git tag -d v4.3.0`) and any draft, fix the cause, and tag again.

**Permissions.** This workflow alone can write to the repository, which a
release needs. GitHub gives each run its own key for that and takes it back
when the run ends, so there's no secret to set up or keep.

**A rehearsal.** A pull request that changes `release.yml`, the release notes,
or the two JavaFX build files runs it too, as a check called `release`. It
does everything except make the release, and the notes are on its summary.
It doesn't keep the downloads: at about 340 MB a run, a week's worth used up
the account's Actions storage (GitHub Free has 0.5 GB). To look at them, run
the workflow by hand (*Actions › release › Run workflow*): that rehearsal
keeps them on the run's page for a day, as `release-rehearsal`. Uploads, here
and of the build's test reports, never fail a run: with storage full, the run
still shows the real result.

### Headless first

Lightweight components don't need a display. `JRootPane` can be built
without a window and still gives a full layered pane. The toast, command
palette, table, field, switch, Outlook bar, breadcrumb and busy tests all
run headless.

### Display-dependent tests skip themselves

`DFrameTest` and `WindowMemoryTest` need real (never shown) frames:

```java
@BeforeAll
static void requireDisplay() {
    assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
}
```

### Side effects are cleaned up

- **Preferences:** `WindowMemoryTest` uses a random throwaway node and
  removes it afterwards, *including* any empty parent nodes, so the
  developer's preferences aren't littered.
- **Settings never touch the user's own.** One plugin test first cleaned up
  by deleting the dig plugin's *real* settings node, which would have wiped
  a user's saved options whenever the tests ran. It was caught in review.
  `DPluginHost` now accepts a settings root, and the test passes a
  throwaway node. Likewise, end-to-end runs pass
  `-Ddframework.audit.file=<scratch file>` so they never write to the real
  audit log.
- **Global UI state:** tests that change it (look and feel, `MessageIcons`,
  `DToast` animation, default icons) restore it in `@AfterEach`.

### Seams instead of robots

| Instead of… | We… |
|---|---|
| clicking a real Yes/No dialog | inject a `ConfirmCloser.Prompt` lambda |
| waiting for animations | `DToast.setAnimated(false)`; the switch snaps when not showing |
| waiting for the debounce | `setSearchDelay(0)` |
| typing keys | insert into the `Document` (the same path as typing) |
| reading the palette UI | package-private `search()`, `setQuery()` and `runSelected()` |
| finding plugins | a test `META-INF/services` file registering a working plugin and one that throws on start-up |
| the shared plugin lifecycle | `PluginRuntimeTest` drives `PluginRuntime` with strings for views, no toolkit at all; `FxPluginHostTest` shows real panes in a `StackPane` and switches cards |
| running dig | `echo` and `sleep` in place of dig (`CommandRunnerTest`), and real dig output saved as fixtures (`DigOutputTest`). The JavaFX plugin test runs real dig against 127.0.0.1 with a one-second timeout, so it needs no network |
| exercising git | a real temporary repository built by the test (`GitIntegrationTest`): every preset, the commit-to-tree-to-blob walk, the index-unchanged check, the refused `--output` injection, and a branch-and-merge history parsed for the graph |
| checking the graph layout | `CommitGraphTest` asserts lanes and line segments for small hand-written histories, with no painting |
| presenting the time talk | `LessonsTest` compiles and runs every example and checks each for the text that makes its point; `SnippetRunnerTest` covers compile errors, warnings, exceptions, imports and the time limit |
| JavaFX Time in Java | `TimePluginTest` mounts the plugin in a real `FxPluginHost`, fires Page Down and arrow keys at the view, waits for both examples' audit records after *Run both*, and reads the coloured `Text` pieces of the code reader |
| managing apps | `AppManagerTest` starts a real throwaway app (a shell script that traps `TERM`) from a desktop file in a temporary home, then launches, quits, force-quits, stops and resumes, restarts, resets and restores it, and checks that a reused pid isn't signalled. `AppMatcherTest` and `ParsingTest` use hand-written `ps`, desktop-file and `systemctl` lines |
| App Manager on Windows | `WindowsAppsTest` reads a sample PowerShell listing (with a BOM, CRLFs and quoted command lines) and checks the Store apps, desktop programs, helpers and services it finds, and that no script contains a double quote |
| listing ports | `PortWatchTest` parses real `ss` lines saved from this machine (scoped and IPv6 addresses, a program name with spaces, two owners) and a sample of the Windows script's output, through a `Runner` seam that records the command and environment; one test runs the real `ss` where it's installed |
| inspecting certificates | `TestPki` makes a root, an intermediate and server certificates (good, expired, wrong-name, self-signed) with the JDK's `keytool` in a temporary folder, and serves each over TLS on a local port. `CertInspectorTest` checks every verdict against them, with a trust store holding only the test root, plus a refused port, a server that isn't TLS and an unknown host |
| the Certificate Inspector's views | `CertsPluginTest` (Swing and JavaFX) hands the view canned inspections through `show` and checks the chain rows, details, status line and audit record, then inspects a closed local port in the background and checks the failure and the remembered address |
| checking downloads | `FileHasherTest` checks the published "abc" and empty-file vectors for all eleven algorithms, a file bigger than one chunk, and cancelling. `ExpectedHashTest` and `ChecksumFileTest` cover every pasted shape and both file styles |
| reading gpg | `GpgVerdictTest` and `GpgKeyTest` read status and colon lines saved from real gpg 2.4 runs (good and trusted, not trusted, bad, no key, expired, revoked, not a signature, clearsigned, key listings), so they run with or without gpg |
| running gpg for real | `RealGpgTest` skips itself without gpg, as on GitHub's Windows runner, which has only Git's gpg (GnuPG's and Gpg4win's installers both hung there). Every keyring is a throwaway folder: a publisher key made and used to sign, a "person" keyring, a stranger's key and an empty one. It checks each verdict, both modes, that the temporary keyring is gone, the time limit and Stop (with a stand-in gpg), and that the person's keyring is byte-for-byte unchanged (SHA-256 of every file, before and after). It stops every agent it started |
| Signature Manager's views | `SigPluginTest` (Swing and JavaFX) points `GNUPGHOME` at a throwaway folder, checks hashes (Pass, Mismatch, a loaded checksum file), the MD5 and SHA-1 notes, the audit records, that no keyring gets made, and lists a key pair made for the test, with a key icon for the public key and a padlock for the private one |
| querying databases | `SampleDatabaseTest` makes the SQLite sample in a temporary folder and checks every example's answers, the 500-row limit, Reset, and that SQLite itself refuses a change on a read-only connection, guard or no guard. `StatementGuardTest` covers what reads, what's refused and why, one statement at a time, and words hidden in quotes and comments. `ServerConnectionTest` points PostgreSQL and MySQL at a closed local port: the plain message, in under 7 seconds, from the driver itself (never "No suitable driver"), and never the password; and finds all three drivers. No database server is needed |
| the sample API and REST calls | `SampleApiTest` starts the sample API on a free port and calls every endpoint, a 404 and a 405, the genre query (its headers, capitals, a genre with no books) and the echo (201, a text body, 405 for GET, 413 for too much), a taken port and a closed one, and checks that Under the hood and the audit details hide secret headers and passwords. `DeskAuditTest` searches every audit record for a typed password and a bearer token |
| Connectors Demo's views | `ConnectorsDemoPluginTest` (Swing and JavaFX) mounts the plugin on a temporary sample database: a query and Under the hood, a refused `DELETE`, Allow changes and Reset (and Allow changes off again when it reopens), both servers on a closed port with the password searched for in the audit log and the settings, the sample API started, called, stopped and stopped again by closing, the genre query and the accepted POST picked under Try and sent, and Clear on both tabs: one on the REST tab, beside Send, what it empties and keeps (after a failed request too), before anything has run, off while busy, nothing recorded, and where the focus goes in a real window |
| reading feeds | `FeedAddressTest` (a name, a full address, a feed's and a post's address, capitals and a custom domain all reach one feed; what isn't an address), `FeedParserTest` (a made-up feed's posts from `content:encoded`, as text; a paid post cut short and one with only `...`; a web page, JSON, Atom and a document type refused), `PostTextTest` (paragraphs, lists, entities, dropped scripts and boxes, a lone `<`, *Read more*) and `PublicationsTest` (newest first; the subject as a whole word, part of a word and other capitals, and clearing it; hide, show and remove; refusals; what's remembered; a failed refresh), all on saved sample feeds |
| Substack RSS reader's views | `SubstackReaderPluginTest` (Swing and JavaFX) mounts the plugin on the engine's sample feeds: adding and refusing (with the reason), the subject filter and Clear, hide and show, Remove, opening it again, a post as text with no tags or scripts, a part post's note, comments' note, and Refresh. No internet |
| reading the knowledge base's Markdown | `MarkdownReaderTest`: GitHub's anchors (dashes, punctuation, code, repeats), the title, joined lines and line breaks, bold with italic inside, code, links, stars that aren't italic, HTML kept as text, nested and numbered lists, fenced code, tables with `|` inside code and short rows, dividing lines, Windows line endings; then the Java article itself: its title, contents, 4 tables and 2 diagrams, and that every link in it finds its heading; the same for the security article (6 tables, 9 diagrams, one Java excerpt) and the Control-M article (12 tables, 11 diagrams, 7 JSON blocks, its `<jobId>` placeholders kept in code and tables); and an entry with no article reading empty |
| the Knowledge Base's views | `KnowledgePluginTest` (Swing and JavaFX): the three entries under *Knowledge Base* with their ids and icons, the Java article shown (its code with `<` intact), Go to Contents and Back to Top in the palette (JavaFX), choosing a heading scrolling to it and Back to Top returning, the security and Control-M articles shown with their commands, an entry with no article showing its note with no commands, a Copy button for every code block (JavaFX), and in Swing an article's `<script>`, `<img>` and `<iframe>` kept as text, and an address not made a link. The Swing screen is laid out with no window |
| building Cartridges | `DesignFileTest` (both examples read back as written, only what's set is written, hand-written files with comments, every error in a sentence, saving all at once), `DesignCheckTest` (names, buttons, `{name}`s, quotes, one Under the hood, a key in a header), `TemplateTest` (SQL values bound in order, quoted names found, addresses encoded, `{env:NAME}`), `DesignDraftTest` (adding, moving as a drop does, renaming what uses a name), `CartridgeEngineTest` (Book Finder on a temporary sample, a typed `' OR 1=1 --` finding nothing, SQL only reading, a missing SQLite file not made, REST on the sample API with JSON as rows and the key kept out of the audit log), `DesignStoreTest`, and in Connectors Demo's engine, `DeskAuditTest`'s values sent as values |
| built Cartridges on the bar | `BuiltCartridgesTest`: each design in a temporary store as a plugin with its id, group, icon and file, an unreadable file skipped with its reason, none before there's a folder; a built Cartridge running Book Finder under its own id, then showing a design saved since; one that isn't finished saying what's left and asking the builder to open its file; the builder opening a file it's asked to; and a save in the store asking the host to look again, but not one saved elsewhere. `DPluginHostTest` finds sources' plugins through a class loader of its own, sorted with the rest, with a bad id, a source's skipped line and a failing source each reported, and a plugin asking the host to find new ones; `InstalledPluginsTest` adds only what's new, opens it only if it's on, and shows a plugin's `source()` |
| Cartridge Builder's view | `CartridgeBuilderPluginTest` mounts it on a temporary store and sample: its group and icon, the palette, a widget dropped from the palette and one dragged into order, a dropped piece of text refused, Try it running Book Finder (the table, the status line, the audit record, the switch, Clear), a field's check stopping a run, and Save, and asking before changes are thrown away; and, under FlatLaf, each row on the page as tall as its cell needs from the start |
| Cartridge Builder for JavaFX | `dframework-builder-fx`'s `CartridgeBuilderPluginTest` and `BuiltCartridgesTest`, the Swing ones again in JavaFX windows: the builder's group, palette and example; widgets dropped and moved through `accept`, and anything else refused; the property sheet changing the selected widget; Try it finding Emma, with the switch and Clear; a field's check stopping a run; saving and asking before changes are thrown away; built Cartridges from a store with their groups, icons and files; one running, then showing what was saved since; an unfinished one offering the builder; and a save asking the host to look again. `FxPluginSourceTest`: sources found through `ServiceLoader`, and `findNewPlugins` adding what's new. `DesignCheckTest` covers the three rules both toolkits now share |
| built Cartridges in App Decks | `ExportPartsTest`: a runner reading built Cartridges from the `cartridges` folder beside its App Deck, only if there's one, never over a folder already set, and not for an App Deck that isn't there; the files Cartridges are made from copied once each, beside the App Deck, with a line in the output; a file that has gone, and two of the same name, refused; a web export saying which it can't run. `AppDeckExportTest` (Swing Master Studio) saves Book Finder, exports it with Connectors Demo as a Desktop Zip, finds its design and CONTENTS line, and runs `--check` with only the export's jars in a fresh home: found, and missing once the folder is removed; one whose file has gone is refused with no zip; and the native image of every Cartridge holds Book Finder's design. The JavaFX Master Studio's `AppDeckExportTest` exports it as a JavaFX Desktop Zip, with `dframework-builder-fx` and its design, and its runner, on the module path, finds it |
| Special Relativity's engine | `RelativityTest`: nothing changes at rest; the factor 5/3 at 0.8 and 1.25 at 0.6; accurate within a millionth of the speed of light, and finite at the last double below it; speeds outside 0 up to 1 refused; the curve from rest to the speed of light, closer near the end; fractions, commas and percentages read exactly, and a sentence for each wrong speed; every number named in words. `DrawingsTest` draws every picture with a pen that records what it's given, at five speeds and three sizes, and checks nothing is drawn outside its box; the moving rocket shorter by the factor and no lower; the clocks' names and times; the graphs' words and mark; wrapping |
| Special Relativity's screens | `RelativityPluginTest` (Swing and JavaFX) mounts it at the size it has in a 1000 × 640 window, and the Swing one at six other widths, from 520 to 1100: listed under Tutorials and found by the host; the four pictures each at least 140 high and inside the screen, and no sentence cut short; typing a speed showing its numbers and moving the slider, `99.99%` included; dragging the slider typing the speed; a speed that isn't one saying why, the field marked, and the pictures kept; the clocks running only while it's shown; How it works opening at the speed chosen, following a new speed, closing, opening the same window again, and going with the screen |
| Special Relativity's background | `RelativityBackgroundTest`: the sections in order, ending at the speed chosen; the equations there, and every letter in them said in words; the numbers in the words, such as 1.6667 at 0.8, the engine's own; the equations worked at 0.8, 0, and 0.999999; numbers to 4 figures; the file read line by line |
| Special Relativity on the web | `relativity.test.ts`: the numbers and words as the desktop's, every word checked against `RelativityText.java` and `RelativityBackground.java`, and the background from the desktop's own file; `drawings.test.ts`: every picture inside its box at five speeds and three sizes, the rocket, the clocks and the graphs' words; `RelativityScreen.test.tsx`: the speed and its numbers, plain labels, the slider, a wrong speed's sentence, and How it works opening, following the speed and closing |
| Escape Velocity's engine | `LaunchTest`: each planet's escape velocity, 11.19, 2.38 and 5.03 kilometres a second; below, at and above, within 5 metres a second; the highest point where energy runs out, the same height either side of the top, landing at 0; a slow rocket following h = vt − ½gt²; every path starting at the speed chosen; above escape velocity, rising for ever and keeping √(v² − v_e²); the graph's span; and refusing a missing planet or a speed out of range. `EscapeTextTest`: what's typed, and why not; the sentences and numbers in plain words; the background's sections and the formula worked for the Moon and Earth. `EscapeDrawingsTest`: both pictures inside their boxes for every planet at eight speeds and four sizes, and their words |
| Escape Velocity's screens | `EscapePluginTest` (Swing and JavaFX): under *Tutorials* after Special Relativity, found by the host; at 1000 × 640, and in Swing at six other widths, both pictures tall enough and inside the screen, no sentence cut short and no button off the edge; typing and the slider; the same speed escaping the Moon but not Earth; *Set to escape velocity*; a wrong speed's sentence; and How it works opening, following the planet, closing and going with the screen. `PluginRuntimeTest`: a plugin's order comes before its name. `WebLauncherTest`: a changed `background.txt` needs a new web build |
| Escape Velocity on the web | `escape.test.ts`: the desktop's planets, numbers and words, every word checked against `EscapeText.java` and `EscapeBackground.java`, and the background from the desktop's own file; `drawings.test.ts`: both pictures inside their boxes, as the desktop's test does; `EscapeScreen.test.tsx`: the planet, speed and verdict, plain labels, the slider, *Set to escape velocity*, a wrong speed, and How it works; `DeckApp.test.tsx`: live in a web App Deck |
| Spring and Spring Boot's engine | `SpringTourTest`: the four parts, Spring, Spring Boot, a stream and a task; each covering the brief's words (dependency injection, the application context, beans, configuration, Spring MVC, data access, transactions; starters, auto-configuration, the embedded server, properties, Actuator, one runnable jar; a stream from source through processor to sink; a task that starts and finishes); every box lit in some step; request 42 moving through Spring and back; a bar inside what a move carries; and the line of a mistake named. `SpringPlaceTest`: the first step of Spring, each part keeping its step, both ends and Start again. `SpringTextTest` and `SpringBackgroundTest`: where you are, and How it works covering Spring, Spring Boot and Data Flow. `SpringDrawingsTest`: every step inside its box at four sizes, nothing cut short at the screen's size, the moving dot and its key, a long name broken after its hyphen |
| Spring and Spring Boot's screens | `SpringPluginTest` (Swing and JavaFX): under *Tutorials* after Escape Velocity, found by the host; at 1000 × 640, and in Swing at four widths from 760 to 1100, every step of every part on the screen with the picture at least 230 high and no sentence cut short; with the real font, no word in the picture cut short at any step; Back, Next and Start again; Next and the picture in the same place at every step of every part; each part keeping its step; How it works opening, following the part and closing |
| Spring and Spring Boot on the web | `spring.test.ts`: the tour from the desktop's own file, parsing into the same parts, every word checked against `SpringText.java` and `SpringBackground.java`, the place and where you are; `drawings.test.ts`: inside its box, nothing cut short at the screen's size, the dot, a hyphenated name; `SpringScreen.test.tsx`: the parts and the first step with plain labels, Back, Next and Start again, each part keeping its step, How it works following the part and closing; `DeckApp.test.tsx`: live in a web App Deck |
| Orbits' engine | `OrbitTest`: about 7.8 and 11.0 kilometres a second, and an hour and a half an orbit, 200 kilometres above Earth; escape velocity √2 times the circular orbital speed for every planet and height; each speed's path, with a slow rocket high up missing the ground; a geostationary orbit taking a sidereal day; a circle staying at its height; an ellipse highest half an orbit on and back at the start after one; falling back, landing on the surface further round, and sooner and nearer when slower; falling straight down with no sideways speed; leaving, rising all the time; the escape curve at escape velocity; heights and speeds outside the tutorial's refused. `OrbitTextTest`: both speeds in words, each path's sentence, heights read as typed, and How it works with both formulas worked through. `OrbitDrawingsTest`: both pictures inside their boxes for every planet at five heights from 0 to 100,000 kilometres and ten speeds, at four sizes, and saying what happens |
| Orbits' screens | `OrbitsPluginTest` (Swing and JavaFX): fourth under *Tutorials*, found by the host; at 1000 × 640, and in Swing at six other widths, both pictures tall enough and inside the screen, no sentence cut short and no button off the edge; typing and dragging the height and speed; the two *Set to* buttons giving a circle and a parabola, which typing the speed as shown keeps; a new planet keeping the height and speed; a height or speed that isn't one saying why and keeping the pictures; How it works opening, following the planet, closing and going with the screen |
| Orbits on the web | `orbits.test.ts`: the desktop's numbers and words, every word checked against `OrbitText.java` and `OrbitBackground.java`, heights read as the desktop reads them, and the background from the desktop's own file; `drawings.test.ts`: both pictures inside their boxes at every planet, height, speed and size; `OrbitsScreen.test.tsx`: the planet, height, speed, sliders, both buttons, a wrong height or speed, and How it works; `DeckApp.test.tsx`: Orbits live in a web App Deck |
| General Relativity's engine | `SpacetimeTest`: 1.75 seconds of arc at the Sun's edge and half twice as far; about 45.7 microseconds a day at 20,200 kilometres; 0.70 parts in a billion slow at Earth's surface and 2.1 in a million at the Sun's; the ball's 0.55 seconds; the Sun at 333,000 Earths; each part keeping its place. `GravityTextTest`: the numbers in words exactly, the formulas with every letter in words, the starlight distance read from what's typed, and the background and its worked numbers. `GravityDrawingsTest`: both pictures inside their box for every choice at five sizes, the inside of the lift the same either way, each part's words, the drawn bend falling as the light passes further out at every size, and more mass a deeper dip and a bigger curve |
| General Relativity's screens | `GravityPluginTest` (Swing and JavaFX): fifth under *Tutorials*, found by the host; at 1000 × 640, and in Swing at six other widths, for every part, both pictures tall enough, the same size in every part, and inside the screen, no sentence cut short and no button off the edge; each part keeping its place; the lift switched; typing and dragging; problems said in red; How it works following the part |
| General Relativity on the web | `gravity.test.ts`: every word checked against `GravityText.java` and `GravityBackground.java`, the desktop's numbers in words, the starlight distance read as the desktop reads it, and the background from the desktop's own file; `drawings.test.ts`: both pictures inside their box for every choice and size, and the dip; `GravityScreen.test.tsx`: the parts keeping their place, the choices, the buttons, problems, and How it works; and in `DeckApp.test.tsx`, General Relativity live in a web App Deck |
| How a Processor Works' engine | `ProcessorTest`: the six choices; the program adds and subtracts, stores 10 and 7, and stops with the program counter at 6, leaving the program itself unchanged; every instruction goes fetch, decode, execute, move on; what each stage reads, lights, moves and says; *Add* starts as the program reaches it. `ProcessorPlaceTest`: each choice keeps its step. `ProcessorTextTest`: headings, the screen reader's label, no part named by letters alone, How it works and where you are. `ProcessorDrawingsTest`: every step of every choice at five sizes inside the picture with nothing cut short; the parts at work lit; and no arrow crossing a box |
| How a Processor Works' screens | `ProcessorPluginTest` (Swing and JavaFX): sixth under *Tutorials*, found by the host; at 1000 × 640, and in Swing at four other widths, for every choice, the picture tall enough and inside the screen, no sentence cut short and no button off the edge; every step drawn with the real font with nothing cut short; Back, Next and the picture in the same place at every step; each choice keeping its step; How it works opening, following and closing |
| How a Processor Works on the web | `processor.test.ts`: every word checked against `ProcessorText.java` and `ProcessorBackground.java`, the program, stages and sentences, the place, and the background from the desktop's own file; `drawings.test.ts`: every step at five sizes inside the picture with nothing cut short, the parts lit, and no arrow crossing a box; `ProcessorScreen.test.tsx` and `DeckApp.test.tsx`: the choices, stepping, each choice keeping its step, How it works, and the tutorial live in an App Deck |
| what lessons share | `LearningTest`: lessons in order of subject and place; the file read, and its mistakes refused; a hint and then the reason; numbers compared exactly, however they're written; each kind of answer; marks on a line, zoomed right in too. `sets.test.ts` has the same for the web |
| Sets and Numbers' engine | `VennTest`: the name of each of the 272 colourings means exactly that, worked out again from true and false; the names people know; the rules in the lesson, De Morgan's among them; the words mean what's coloured. `BoardTest`: fruit and people moved by dragging, pressing and keys; what's said of all 64 ways to fill the ring; only what's coloured is striped, for all 272; everyone fits in any part; every exercise can be answered, and each known wrong answer gets its reason; the numbers counted out. `NumbersTest`: where every walk lands, with each set of numbers; every decimal, for bottoms up to 100, is exactly its fraction, stops only when it should, and agrees with `BigDecimal`; every fraction in every view; 41 numbers found between, each new; dragging and keys; the exercises' numbers worked out again. `BeyondTest`: no fraction with a bottom up to 5,741 is √2, and each is the nearest; about 4,700 equations, whose solutions solve them and are rational only when they should be; every number is said to be in the set it's really in, except that π, e and 2π are transcendental, which a program can't check; multiplying adds turns and multiplies lengths, for all 6,561 pairs; every integer and every fraction is listed exactly once; the new number and the left-out set are never on the list, after 600 changes; every idea and exercise fits, at four sizes |
| the lessons' screens | `LessonViewTest` (Swing and JavaFX), with every lesson: for every idea and some exercises, the picture stays the same size and place, no sentence is cut short and no button is off the edge, in Swing at five widths and in JavaFX at three, with every part opened at 29 widths,, and again with wider fonts, because they differ between computers, and in Swing with Nimbus, whose buttons are roomy; dragging, typing an answer and the buttons; *Same idea elsewhere* asks for the right part, marks where you are, and isn't there without another lesson. `SetsPluginTest` and `TowersPluginTest`: each in its place under *Learning System*, found by the host, and opened at a part |
| Adding to Towers' engine | `TowersTest`: every sum in its words, and every sum it shows after 36,000 random presses, drags and keys, worked out again by a little calculator that knows nothing of the lesson, while nothing written overlaps or leaves the picture; all 4,096 ways to put six people in two sets; every rectangle up to 7 by 7, counted dot by dot, and turned; every cut; every pair of fractions it can show; every pair of numbers walked with nothing but adding and turning round; every power, counted dot by dot, and swapped; every pair of powers put together; all 19,729 digits of five 2s, worked out another way and read back from the screen a page at a time; how many digits six 2s have; every step of the ladder worked out by Knuth's own rule, and every line of its unfolding; every exercise's answer, and the reason for each known wrong one |
| Adding to Towers on the web | `towers.test.ts`, `sharedIdeas.test.ts` and `TowersScreen.test.tsx`: the same counting, going to another lesson and back with each keeping its place, and every part in the list of ideas existing. `DeckApp.test.tsx`: an App Deck links only to lessons that are in it. The port was compared with the desktop once: 5,400 random presses, drags, keys and buttons, in all six parts, gave the same 220,528 lines, to a tenth of a pixel |
| Sets and Numbers on the web | `sets.test.ts` and `SetsScreen.test.tsx`: the names, the exercises, dragging, keys, each part keeping its place, and How it works. `DeckApp.test.tsx` shows it live in an App Deck |
| every JavaFX Cartridge, as modules | `AppDeckExportTest` (JavaFX) exports a deck holding every Cartridge, then `OpenEveryCartridge` opens each one's screen from the export's own jars, in a Java of its own with modules on, as Master Studio has them. The other tests run without modules, where a file that's hidden from another module can still be read |
| exporting Connectors Demo | `AppDeckExportTest` (both Master Studios) makes Swing and JavaFX zips and native app images of it and runs `DriverCheck` with only the export's own jars, on the class path and on the module path; the app images' runtimes must hold `java.sql`, `java.net.http` and `jdk.httpserver` |
| Port Watch's views | `PortsPluginTest` (Swing and JavaFX) puts Port Watch on an Outlook bar beside a stand-in App Manager with the same id, which records the requests it hears, and hands the view canned scans through `show` |
| looking at computers we don't have | `TestSystems` describes Zorin, Arch and Windows 11 machines for `FakeComputer`, a `Probe`. `CommanderTest` gives operations sample output and checks the tables; `OperationLibraryTest` checks every bundled file, including that no read-only command contains a word that changes a system |
| OS Commander's views | `OsPluginTest` (Swing and JavaFX) mounts the plugin on a tiny made-up computer and a throwaway folder: runs, greyed operations, typed values, replaying from history, clearing it (the question answered through a hook) and settings |
| the guide's sample operation file | `UserGuideExamplesTest` loads it with the real reader |
| the Plugin Manager | `InstalledPluginsTest` turns plugins on and off with a list for a screen. `DPluginManagerTest` and `FxPluginManagerTest` do it on a real bar, with one plugin that can't start, and change settings through the form |
| applets | `AppletReaderTest` and `ConfiguredPreferencesTest` need no toolkit. `DAppletTest` and `FxAppletTest` build a window from a file with one plugin twice and one missing. `AppletFilesTest` (both Master Studios) checks every file in `applets/`, and the guide's sample, against the real plugins |
| the Meta Creator | `AppletWriterTest` writes Disk Doctor and the guide's sample and reads them back the same, and checks the layout. `AppletCheckTest` finds every kind of problem and warning, each in its place. `AppletDraftTest` builds a bar, and `TestRunTest` checks the command a test run starts. `DMetaCreatorTest` and `FxMetaCreatorTest` open Disk Doctor, change it, check it, save it and read it back, refuse to save one with errors, and build one from scratch with the same plugin twice |
| one plugin opening another | `DPluginHostTest` and `FxPluginHostTest` open a plugin that understands one key, ignores another and throws on a third |
| App Manager's views | `AppsPluginTest` (Swing and JavaFX) mounts the plugin on an engine pointed at a throwaway home, answers its questions through hooks, and starts, quits and resets the test app, checking the command preview, the audit records and the status line |
| calling Claude | a local fake Messages API serving server-sent events (`ClaudeAssistantTest`), and stand-in assistants (`DExplainPaneTest`, `FxExplainPaneTest`, which streams, stops and sends nothing without credentials) |
| calling OpenRouter | a fake OpenRouter on this computer answering the Messages API and the model list (`OpenRouterAssistantTest`), with a made-up key; stand-in assistants with a choice of models drive the Model row (`DExplainPaneTest`, `FxExplainPaneTest`) |
| DVerba's questions | `Answers`, from `dframework-office-core`'s test fixtures, in place of `Desk.Asks`: the files, choices, links and page setup a person would give, and what they were told |
| Office's recovery | `KilledTest` starts another Java program that types in a document and a workbook, ends it with no warning at four different moments, and reads back what it left. `RecoveryTest` and `RecoverWorkTest` use short timings, damaged files, a file in the folder's place, and a second `Recovery` on the same folder |
| DVerba's clipboard | Swing's view takes a `Clipboard` of the test's own. JavaFX's test reads what would be put on it, and leaves the computer's alone |
| JavaFX toasts | `DToast.setAnimated(false)`, then checks where each toast sits on screen (`DToastTest`) |
| JavaFX Git Browser | `GitPluginTest` mounts the plugin in a real `FxPluginHost`, builds a two-commit repository in a temporary folder, and waits until the view is idle (chained commands included) before checking the output, graph, trail and audit records |
| JavaFX commit graph | `DCommitGraphTest` lays the graph out in a scene that is never shown and reads the `Path` and `Circle` shapes each row draws, and the badge labels |
| JavaFX breadcrumbs | `DBreadcrumbBarTest` lays the bar out at its minimum width plus 10 in a scene that is never shown, and finds the "…" menu among the open windows |
| JavaFX Outlook bar | `DOutlookBarTest` fires clicks and key presses at the item nodes, reads the `:selected` pseudo-class, and lays a long group out in a scene that is never shown to check scrolling |
| JavaFX busy overlay | `DBusyPaneTest` runs work through `run` and waits on latches, fires Esc at a button outside the pane, and shows a real window to check that focus can't reach the content while it's blocked |
| JavaFX collapsible sections | `DCollapsiblePaneTest` saves and restores the open state in a throwaway preferences node, finds the tooltip on the skin's title node rather than the content, and lays out a split in a scene that is never shown to check the third |
| JavaFX toggle switch | `DToggleSwitchTest` fires mouse events at scene coordinates (a fired event's local position is worked out again from them) and Space, reads the track's fill under two themes, and shows a real window to watch the knob slide |
| JavaFX command palette | keys fired at the `Stage` (`DCommandPaletteTest`), package-private hooks to set the query and read the results, and an extra trip to the JavaFX thread before checking that a command ran |
| JavaFX tables | `DTableViewTest` lays a table out in a scene without showing a window to check minimum widths, reads the `.d-match` labels to check highlighting, and sets `Duration.ZERO` to take the search box's debounce out |

### Waiting without flaking

Tests that wait for work on another thread (the JavaFX thread, a listing, a
command) wait up to a minute, not ten seconds. A full build runs modules in
parallel, and twice a ten-second wait ran out on a busy machine although
nothing was wrong (DNS Dig's view starting, App Manager listing apps). A
longer limit costs nothing when things work, since the wait ends as soon as
they do.

### Regression tests pin every bug found

- foreign window listeners wiped by `setCloseAction`
- the stripe colour leaking into following rows
- fuzzy ranking of whole words versus scattered word starts
- the matcher's out-of-bounds at *j* = 0
- ASCII-only integers, and the `BigInteger` range message
- malformed email forms
- `MessageFormat` grouping ("1,000")
- the filter surviving model and document replacement
- the decoration swap on theme changes
- a pasted value with a trailing newline rejected whole by the input filter
- the graph's main line drifting right when two lines met (lines now bend
  left)
- tag refs from `for-each-ref` (`refs/tags/…`) not recognised as tags
- empty git output giving no feedback (`GitPreset.note`)
- Stop during an inspection throwing in the Swing view (`GitReport.everyStep`)
- snippet line numbers off by one in compile errors and stack traces
- JavaFX toasts placed by their popup window, which is larger than the toast
  to make room for its shadow (`DToastTest`; toasts are now anchored by their
  own corner)
- the JavaFX search box's minimum width ratcheting up to its current width,
  so it could grow but never shrink (`DTableViewTest`; the test fails
  without the fix)
- JavaFX highlights keeping the old theme's colour after a theme change
- check and radio menu items run from the JavaFX palette without being
  ticked (`DCommandPaletteTest`)
- App Manager's result ("Test App was reset…") wiped by the listing that
  follows every action (`AppsPluginTest`)
- no warning that quitting a terminal would close App Manager when it was
  started further down the tree, from a program the terminal launched
  (`AppMatcherTest`)
- generic display names ("Files") offering other apps' data for Reset, and
  `env -u VAR prog` read as the program `VAR` (`AppDataTest`, `ParsingTest`)
- <kbd>Esc</kbd> not cancelling busy work while focus was outside the
  overlay, on the button that started it (`DBusyPanelTest`, which fails
  without the fix, and `DBusyPaneTest`)
- a module path naming a folder of jars, which the export's jar finder took
  for a folder of classes, so a JavaFX export found no DFramework for JavaFX
  (`ExportPartsTest.takesAFolderOfJarsOnThePathAsItsJars`)
- a tab counted as idle as soon as its `SwingWorker` was done, before the
  result reached the screen, so a test (or a palette command) could read the
  old rows (Connectors Demo's tabs now stay busy until the result is shown)
- a missing JDBC driver would still have started "Couldn't connect to …",
  so the connection tests now also check the driver answered itself, never
  "No suitable driver" (`ServerConnectionTest`,
  `ConnectorsDemoPluginTest`)
- an export with no way to find a driver only named in a service file
  (`ExportPartsTest.bindsTheJdksServicesAsJavaWouldButNotDFrameworksOwn`)
- Signature Manager missing from the Swing Cartridges the JavaFX Master Studio
  carries for exports, so a Swing export of it made there was refused (the
  JavaFX Master Studio's `exportsAnAppDeckHoldingEveryCartridgeAsASwingZipHere`)
- DVerba saving a 72 MB file that it then wouldn't open (`LimitsTest`), and a small PDF that opened as plain text and could have been
  saved over (`PlainTextTest`)
- a file of several very large pictures running out of memory on the Mac (`LimitsTest`), and a JavaFX theme failing on a thread with
  no class loader (`DStageTest`)
- Connectors Demo's empty Swing results table, no width at all with no
  columns, so its "Run a query…" text never showed

### Visual verification

Each feature was also checked in the running Master Studio with a scratch harness.
The harness launches `DemoApp`, drives it through the public API, and
paints the root pane offscreen to PNG files for inspection. This caught
several problems the unit tests couldn't:

- the error outline hidden under Kunststoff's border
- ragged toast widths
- the GIF matte
- Priority sorting alphabetically in the demo data
- "Under the hood" squeezing the Git Browser's output to about 76 pixels
  at an ordinary window size
- faint seams between the graph's rows, from anti-aliasing at cell edges
- the Time in Java examples squeezed to nothing at 1000×640, and presenter
  mode leaving the buttons small
- the same squeeze again in the first JavaFX DNS Dig, which left the Answers
  table one row high at 1000×640, and the history's short columns stretching
  to twice their width. Both were fixed before the first commit
- the Claude assistant failing to load in the JavaFX Master Studio, because nothing
  `requires` the Anthropic SDK's automatic modules
- in the JavaFX Calls screen:
  - dates cut short, because columns were packed in the default font before
    the theme's existed;
  - highlighted cells' text sitting at the top of the row;
  - the pane held wider than the window, cutting off the row count;
  - light-yellow highlights left behind after switching to Dracula.
- DNS Dig's JavaFX form at the user's 914-pixel width in Cupertino: the
  labels and buttons shrank to "Na…" and "St…" while the text fields kept
  their width. Labels, buttons and pickers now keep their preferred width.
- the JavaFX Master Studio's *Classic Outlook Bar* menu item, run from the palette,
  doing nothing: the palette fired the check item without ticking it.
- App Manager at 1000×640:
  - in Swing, the app list's columns crushed to "…" and the action
    buttons cut off (they now wrap into two rows);
  - in JavaFX, "Under the hood" taking almost half the height, and every
    process column squeezed to fit (the table now scrolls sideways).
- Port Watch at 1000×640: "Who can reach it" cut to "This computer…",
  seven-digit PIDs cut short, and the *Under the hood* caption running off
  the edge. The columns were narrowed and the caption shortened.
- the Certificate Inspector at 1000×640: a split pane left the chain one
  row high in Swing, and in JavaFX the plugin's name was cut to
  "Certificate Inspec…" while its description kept its room. The chain now
  has a fixed four rows, and `FxPluginPane` shortens the description
  first, for every plugin.
- every JavaFX tool plugin at 1000×640 with *Under the hood* open: the
  pane's history held it at about 60% of the space, squeezing the results
  (App Manager's apps, Port Watch's ports, the Certificate Inspector's
  chain) into a strip. The history now gives way first (§6.21).
- OS Commander at 1000×640: the long command in History squeezed the times to
  "2026-12-14 00…" (the command now takes only the room left over), and in
  JavaFX the Operations tab never loaded its operations.
- the JavaFX busy overlay on Master Studio's Calls screen: the card said
  "Press Esc to cancel", but Esc did nothing, because focus was still on
  Refresh. The same gap was in Swing.

The same harness also reproduced a user report. Launched the way
`gradlew run` does (from `dframework-demo/`) and at the user's 1000×640
window, it showed the Git Browser not opening the repository by default.
The user's own audit log showed which steps they had taken.

Export App Deck was checked the same way. Both dialogs, Swing's and
JavaFX's, were drawn on a hidden screen. A Condensed Web Zip was opened in a
headless browser, at a server's top and in a folder, and plain `web/dist`
was still the usual page. A Swing desktop zip's `run.sh`, started from a
folder with a space in its name, and Swing and JavaFX app images, each
started from its own files, all showed Disk Doctor's real window.

DPaint's exports are used, not only started, by its tests. Each kind is exported, unzipped in a temporary folder with a
space in its name, and started with its own `run.sh`, `run.bat` or launcher. On the desktop, a probe inside it
(`SwingProbe`, `FxProbe`) opens a picture, changes and saves it, closes the window to see the question, and opens Help,
About and Export. Its preferences are kept in memory, so the person's aren't touched. The probes are left out with no display,
and the native kind without a full JDK.

DVerba was used in both toolkits on a hidden 1000×640 screen: typing, the sample file, find, tabs and paging, and in Swing the
dark and Kunststoff themes. Swing's printing went to a PostScript file. In JavaFX, clipping each page made drawing a letter three times
as slow with no graphics card, so what goes past the paper is wiped instead.

In a browser, DVerba was used at 1000×640 and 400×700: typing, headings, lists, selecting by dragging and two clicks, copying and pasting, resizing a
picture, find and replace, links, page setup, saving as rich text, plain text and PDF, a 116-page document, and a slow connection.

DNumeri's sample was opened in LibreOffice 26.8, with and without the answers saved in it, and in a window on a hidden screen to see its first row and column frozen.
That found two faults that reading our own files back couldn't: no formula could be read, and nothing was frozen.

DNumeri was used in both toolkits on a hidden 1000×640 screen: typing, pointing at cells, selecting, the sample, a CSV file, find, sort, the menus, and a dark theme. That found a question that didn't
need asking, about 1,250.50, and that Enter after Tab should go back to the column where the Tabs began. Printing DNumeri's sheets on a real printer hasn't been tried.

DNumeri's browser version was used in Brave at 1000×640 and 400×700: typing, pointing at cells with the mouse, the date question, a refused formula, the sample, the last cell of a sheet, frozen rows, the clipboard,
sorting, page setup, a PDF, a CSV file in another encoding, and a dark theme. Firefox, Safari and a real touch screen haven't been tried.

Connectors Demo was opened in both Master Studios on a hidden 1000×640 screen. In
JavaFX, the results table and the Run button were squeezed out of sight
until Under the hood's content scrolled and the tabs' parts got minimum
sizes. In the installed JavaFX Master Studio, where MySQL's driver is on the class
path and the others on the module path, a MySQL connection to an empty
port gave the driver's own "Communications link failure", and the audit
log held no password.

Substack RSS reader was opened in both Master Studios on a hidden screen, with
throwaway settings, and given `daleman1.substack.com` and
`www.astralcodexten.com`. A paid post showed only `...`, which is how the
subtitle fallback came about. In JavaFX's smaller window the posts list
showed under two rows and both tables scrolled sideways, until the columns
were fitted to the width, with minimum widths and compact rows, and the
list was given half the height.

The Knowledge Base was opened in both Master Studios at 1000×640, with throwaway
settings, in light and dark themes. The title showed three times (the
host's header, a title line and the article's own heading), so the title
line went. In JavaFX the group's name was cut to *Knowledge …*, so the bar
is now 140 pixels wide with a tooltip on each header; the contents rows
were twice the height they needed, and a code block's Copy button covered
the end of its first line.

Cartridge Builder was tried in the Swing Master Studio at 1000×640, with throwaway
settings: a Table dragged from the palette into the page, Book Finder found
8 books for *the*, and Book API asked the sample API for a book and for all
21. The three property tabs wrapped onto two rows, so they scroll in one
and the sheets start wider; a button was as wide as the page; a wrapped
paragraph on the page was measured before its width was known and cut
short; and opening Under the hood left the table one row tall, so it now
goes below the page in a split, as in every Cartridge. A REST answer came
as one long line of JSON, so an output now shows it indented.

Built Cartridges on the bar were tried the same way: Book Finder saved with
the `search` icon appeared at once in a new *Built* group, found 8 books for
*the* recorded under `com.dframework.built.book-finder`, was there again
after a restart, and the Plugin Manager showed its file. Edit in Cartridge
Builder opened it; with Clear removed and saved, its page showed the change
when opened again. Two things were found and fixed: the Text widget's
paragraph was still cut short on the page when the builder first opened,
since a cell measured before it's inside anything on screen measures its
wrapped text as fewer lines, so new cells are now measured inside the page;
and the Icon list, 93 names, now shows each icon.

Built Cartridges in App Decks were tried the same way: in the Meta Creator,
Book Finder added from the list under the bar and exported as a Condensed
Desktop Zip. Unzipped, it held `applets/cartridges/book-finder.json`, and
CONTENTS.txt said it was made from that file. Its own `run.sh`, with a new
empty home folder, opened Book Finder, and Find with nothing typed showed
all 21 books.

Cartridge Builder for JavaFX was tried in the JavaFX Master Studio at 1000×640, with
throwaway settings, in Primer Light and Primer Dark: an Output dragged from
the palette onto the page, Try it finding 8 books for *the*, Save putting
Book Finder at once in a new *Built* group, where it found all 21 under
`com.dframework.built.book-finder`; Edit in Cartridge Builder opening its
file, Clear removed and saved, and its page showing the change; and *Built*
there again after a restart. Three things were found and fixed: the
table's columns were sized from their headings, so *stock* was cut off, and
now fit what came back; the Title field was drawn on the page with no box;
and after a dark theme and back, the builder kept its dark icons.

Special Relativity was tried in both Master Studios at 1000×640, with throwaway
settings. At 0.8, the moving rocket was 60% of the one at rest, the moving
clock showed 6 seconds for every 10, and both graphs were marked *0.8:
60.0%*; at 0.99, the factor was 7.0888 and the rocket 14.1% long; in
FlatLaf Dark and Dracula it took the theme's colours. Four things were
found and fixed: the opening sentence and the note were cut off at the
right, so they wrap; a second title repeated the pane's own, so it went; the
graphs' mark sat on the curve, so it moved to the clear side; and a wrong
speed's sentence was pushed off its row, so it now takes the speed's place,
on two lines if need be. Also seen, and not new: in a dark theme a
`DTextField`'s pale yellow focus colour makes its light text hard to read,
in every DFramework field.

How it works was tried the same way, in Swing (FlatLaf Light) and JavaFX
(Primer Light): the button sits beside *Restart the clocks* with the screen
still whole, the window opens over it with every section, its last ending
*γ = 1 ÷ 0.6 = 1.6667*, and Escape and *Close* shut it. In Swing it first
opened with no title bar where Master Studio draws its own, so it now takes the
look and feel's, like Master Studio. DFramework Web was tried in a browser at
1000×640, light and dark: the same screen, How it works at 0.99 ending
*γ = 1 ÷ 0.1411 = 7.0888*. Its note was first pushed just below the screen,
because the screen was as tall as the area the breadcrumbs share, so it now
takes what they leave.

Escape Velocity was tried the same way, in the Swing Master Studio (FlatLaf Light)
and the JavaFX Master Studio (Primer Dark) at 1000×640, and in DFramework Web in a
browser at 1000×640, light and dark, with no scrolling. It sat second under
*Tutorials*. From Earth at 8 kilometres a second the path rose 6,670
kilometres and fell back after 72 minutes; at 12 it kept going away at 4.34
far off; at 3, choosing the Moon kept the speed and it escaped, keeping
1.83; *Set to escape velocity* on Mars gave 5.03 with the two graph lines
together; and How it works ended with the Moon's formula worked to 2,375
metres a second. Two things were fixed: at a low speed the rocket beside the
path dipped into the planet, and the graph's top number touched its axis
title.

Spring and Spring Boot was tried the same way, in the Swing Master Studio (FlatLaf
Light) and the JavaFX Master Studio (Primer Dark) at 1000×640, and in DFramework Web
in a browser at 1000×640, light and dark. It sat third under *Tutorials*.
Every step of all four parts was shown: request 42 went from the browser
through the dispatcher to the database and back, the stream's order went
from http through the broker to jdbc, and the task finished with exit code
0; a part left at step 4 was still at step 4 on coming back; and How it
works marked *(you're here)* as the steps changed. In the browser a script
stepped through all 36 steps, light and dark, and checked that nothing
scrolled, no word in the picture was cut short, and Next and the picture
stayed put. Three things were fixed: Back and Next moved from step to step,
because the words under the picture changed height, so they now sit above
it and the room under it fits the longest step; the boxes filled their
cells, so the moving dot was hidden, so they're now a little narrower; and
on the web, at the page's larger line spacing, the boxes held only two
lines, so the picture's labels are now drawn at 0.9 em.

Orbits was tried the same way, in the Swing Master Studio (FlatLaf Light) and the
JavaFX Master Studio (Primer Light) at 1000×640, and in DFramework Web in a browser
at 1000×640, light and dark, with no scrolling. It sat fourth under
*Tutorials*. 400 kilometres above Earth, 7 kilometres a second landed 5,171
kilometres round after 13 minutes; *Set to circular orbital speed* gave 7.67
and a circle of 92 minutes; 9.5 an ellipse out to 15,860 kilometres every 4
hours 50 minutes; *Set to escape velocity* 10.85 and a parabola; 12 a
hyperbola keeping 5.12 far off; and 3,000 kilometres above the Moon at 0.8,
a low ellipse down to 385 kilometres. How it works ended with both formulas
worked for the planet and height. Four things were fixed: the far side's
*Highest:* sat on the ellipse, so a line is now kept free for it; *Leaves,
never comes back* sat on the path, so it's now on the other side; a low
ellipse's *Lowest:* sat on the graph's curve, so there it's only a dot; and
on the web a long speeds line wrapped and squeezed the graph, so it's now at
the page's size. A test had found the graph's axis numbers, such as 0.2,
wider than the top one, so the margin is now as wide as the widest.

General Relativity was tried the same way, in the Swing Master Studio (FlatLaf
Light) and the JavaFX Master Studio (Primer Light) at 1000×640, and in DFramework Web
in a browser at 1000×640, light and dark, with no scrolling. It sat fifth
under *Tutorials*. The lift showed 0.55 seconds either way, the inside the
same in both; the Sun's dip was deeper than Earth's, its path more curved;
starlight bent 1.75 seconds of arc at the Sun's edge, 0.58 at 3 radii and
0.35 at 5; and at 20,200 kilometres the higher clock gained 45.7
microseconds a day, 3.55 at 400. Each part kept its place, *Set Starlight to
the Sun's Edge* worked from the command palette, and How it works ended with
the clocks worked through. Three things were fixed. With the Sun at the
foot of the picture, light at its edge had no room to bend, so the bend
looked smaller close in than further out; the ray now keeps one height and
the Sun moves, and a test checks that the drawn bend falls as the distance
grows, at every size. On the graph, the mark's *1.75* sat on *1.75 at the
Sun's edge*, so that note now shows only further out. And on the web the
pictures shrank in part 4, whose note is longer, so room is now kept for
the longest note.

How a Processor Works was tried the same way, in the Swing Master Studio (FlatLaf
Light) and the JavaFX Master Studio (Primer Light and Primer Dark) at 1000×640, and
in DFramework Web in a browser at 1000×640, light and dark, with no
scrolling. It sat sixth under *Tutorials*, with the `cpu` icon. The whole
program ran from Ready to Stop in 28 steps and left 10 and 7 at addresses 12
and 13; *Add* started with 6 in register A and showed 6 + 4 = 10 in the
arithmetic unit; each choice kept its step; and How it works opened in its
own window and followed the step. In the browser all 52 steps of all six
choices were drawn in the page's own font with nothing cut short. Two things
were fixed. The arrow from the arithmetic unit back into a register turned
too close to it to have room for its head, so it now turns further out. And
in the dark themes a changed value, in the accent's colour on a lit box
tinted with the accent, was hard to read, so it's now bold in the text's
colour.
---

## 8. Legacy to modern mapping

| 2001-2012 | 2026 | Notes |
|---|---|---|
| `DFrame` (9 constructors) | `DFrame.builder()` | public enums; listener-safe |
| `DFrameOrig` (int/String constants) | *(removed)* | kept in git history |
| `CloseBehaviour.QCLOSE` / `DCLOSE` / `CLOSE`… | `CloseAction.CONFIRM_EXIT` / `CONFIRM_DISPOSE` / `EXIT`… | |
| `WindowState` (private) | `WindowState` (public, read live) | |
| `maximise()` (set size to screen) | `maximize()` (extended state, with a fallback) | |
| `QCloser` + `DCloser` | `ConfirmCloser` | pluggable `Prompt` |
| `KnownLookAndFeels` | `DTheme` | dead look and feels dropped; FlatLaf added |
| `DLookAndFeelManager` | `ThemeManager` | global, honest about it |
| `setBUseDefaultCloseIcon` | `ConfirmCloser.setIcon(null)` / `MessageIcons` | |
| `setIcon(String path)`, `setDefaultIconString` | `setIcon(String)`, `DFrame.setDefaultIcon(...)` | classpath or file |
| `./icons/...` paths | `DResources` (classpath) | |
| JUnit 3/4 + `java.awt.Robot` | JUnit 6 + AssertJ, headless | |
| `DFileUtils` (empty) | *(removed)* | |
| *(lost, 2007)* focus-colour field | `DTextField` + `FocusHighlighter` | |
| *(lost, 2007)* Outlook bar | `DOutlookBar` | classic XP style restored |

---

## 9. Known limitations

- **Not on Maven Central.** Use `publishToMavenLocal` or the jar.
- **No JPMS module descriptor.** See [§4](#why-theres-no-module-infojava-yet).
- **DVerba:** neither a screen nor a PDF shapes text that has to be, such as Arabic or Hindi, or sets it from right to left. It can't use
  OpenType fonts of the PostScript kind (many `.otf` files), and it isn't tagged for screen readers. Multi-level numbers such as 1.1.1,
  tab stops of its own, superscript and tables aren't in the document model yet.
- **DNumeri's** page setup is kept only while a workbook is open, and frozen rows aren't repeated on each page that's printed. It can't keep charts, pictures, comments, merged cells, formatting that depends on what's in a cell, names for cells, or array formulas, and says so. Excel files can't be opened yet.
- **Pure Wayland.** Under native Wayland (as opposed to XWayland),
  programs can't position their own windows, so `WindowMemory` restores
  sizes but positions may be ignored. Today's JDKs run Swing under
  XWayland, where it works.
- **Toast hover detection** relies on `MouseInfo`, which can return
  `null` on some platforms. Toasts then simply don't pause.
- **Fuzzy matches can be loose.** The palette ranks the intended command
  first, but lower down it lists scattered matches (for example
  "Go to › Admin › Settings" for `go toast`). Pruning results below a
  fraction of the best score is a possible refinement.
- **The web right-click menu replaces the browser's**, which has spelling
  suggestions, translating, links, images and Inspect. Shift+right-click
  still gives it. Paste needs the browser's leave to read the clipboard,
  which a page that isn't `https` or `localhost` may not get; the menu then
  says to press Ctrl+V. It was tried in jsdom only, not in a real browser
  on this machine, which has none.
- **The JavaFX right-click menu shows no shortcuts** beside its items (see
  [§6.37](#637-the-right-click-menu-dcontextmenu-contextmenutsx)), and Cut
  has no icon yet: Erin's set has none.
- **Table highlighting uses HTML**, which is slower than plain text
  rendering. It's fine for thousands of rows, but very large tables may
  want `setHighlightMatches(false)`.
- **Kunststoff's licence** is believed to be LGPL, which permits
  redistribution, but this hasn't been verified against the original
  distribution.
- **Icon listeners are never removed.** `SwingIcons.onChange` and
  `FxIcons.onChange` keep what they're given for the life of the
  application, so they suit screens that last as long as the app, not
  short-lived dialogs. Turning a plugin off and on leaves the old copy's
  listeners behind too: a little memory each time, until the app closes. A `remove` returning a handle is a possible
  refinement.
- **Applets' files** are read by OS Commander alone so far; the other plugins
  take no settings from them. Copies of OS Commander in one applet share a
  history file.
- **The Meta Creator (V1)** drops comments when it saves, and opens only files
  the reader accepts: a file with a mistake in it has to be fixed by hand
  first. It doesn't build jars or installers, sign files, or open another
  window from the bar.
- **Port Watch shows only your own programs** unless run as an
  administrator, and its Windows listing has run on
  GitHub's Windows computers but not yet on a real desktop.
- **OS Commander's Windows and macOS operations** have run for real only on
  GitHub's computers, which are freshly set up servers rather than anyone's
  desktop. The pacman ones have been tested with sample output only. "Read-only" is
  declared by each operation's author. The bundled ones are checked by a
  test. A user's own are checked against a list of known commands and
  confirmed before their first run, but something like `python3 -c` can
  do anything and only the person reading it would know. Two windows finishing a run at
  the same moment could lose one of them from the history; the audit log
  has both.
- **The Certificate Inspector uses Java's trust store**, not the operating
  system's, so a root the browser trusts may not be one Java trusts, or the
  other way round. It doesn't check revocation (OCSP or CRLs), and it
  can't inspect services that start TLS part-way through (`STARTTLS` on
  mail ports 25 and 587).
- **Signature Manager only checks.** It can't make checksum files, sign,
  or import, export or trust keys; those are for a later version. It
  doesn't update gpg's trust database, so a trusted key can show as not
  trusted until `gpg --check-trustdb` is run. It checks one file at a time.
  The web version checks hashes only. Its GPG checks have run for real on
  Linux (gpg 2.4.4) so far, not yet on a Windows or Mac desktop with
  Gpg4win or GPG Suite.
- **Connectors Demo is a demo.** It has three drivers built in, no others,
  and no saved connections, SSH tunnels or TLS settings; the password is
  typed each time. Its read-only check is a guard against slips, not
  security (§6.34). Results are shown as text, 500 rows at most. The REST
  tab sends one request at a time, follows no redirects and shows the body
  as text. It's on the desktop only. It has been tried against the sample
  database and API, and against PostgreSQL and MySQL ports with no server,
  not yet against a real PostgreSQL or MySQL server.
- **The Knowledge Base's articles are copied in.** An article only changes
  with a new DFramework version. The Markdown reader covers what the Java
  article uses, not all of GitHub's Markdown: no pictures, block quotes,
  HTML, footnotes or task lists, and `_` isn't italic. Mermaid diagrams
  show as their source. Addresses in an article aren't followed. JavaFX
  can't select an article's text (each code block has Copy), and there's
  no search within an article.
- **Cartridge Builder builds one page.** It and built Cartridges are in
  both Master Studios, on the Outlook bar and in App Decks and their exports, but
  not in DFramework Web. An export of a built Cartridge is made from the
  Master Studio of its toolkit: a Swing export made in the JavaFX Master Studio stops. The
  JavaFX builder's hand test was on Linux only. An export holds a copy of each design, and their connectors, but not
  their data: a database file of your own isn't taken along, and the
  sample API needs Connectors Demo in the App Deck to start it. A changed name, group or icon of one on the
  bar shows after a restart, and one whose file is deleted stays on the bar,
  saying so, until then. A page is one column, with no tabs or
  columns. SQL connectors only read, and only SQLite (the sample or a file);
  REST sends what's written, one request at a time. There's no undo.
- **Special Relativity is one tutorial.** It shows length and time at one
  speed in one direction: no mass, energy, Doppler shift or simultaneity
  yet, and the clocks don't keep counting across a change of speed. How it
  works rounds the steps it shows to 4 figures, so 1 ÷ 0.1411 shows the
  factor worked from the speed itself, 7.0888, not 7.0872. Its icon is
  Erin's `time-in-java` clock until it has one of its own.
- **Escape Velocity goes straight up.** No air, spin, other planets'
  pull, or engines that keep running, and only from the surface, of Earth,
  the Moon and Mars. The path picture is in the planet's own radii, so every
  planet is drawn the same size, with the heights in kilometres beside it.
  Its icon is the `upload` arrow until Erin draws a rocket.
- **Spring and Spring Boot shows, it doesn't run.** The pictures and steps
  describe a small orders application; nothing starts Spring, a server or
  Data Flow. *In code* is cut down to the line that matters, not code that
  compiles on its own. At widths under about 760 pixels the part buttons
  no longer fit on one row. Its icon is `services` until Erin draws a leaf.
- **Orbits starts sideways.** The engines stop with the rocket moving
  parallel to the ground, as the brief asks, never at an angle; no air,
  spin, bulge, or other bodies' pull. A long ellipse is cut at five times
  the starting distance, and the path picture shows the whole planet, so in
  a low orbit the gap between the path and the ground is thin. Its icon is
  `refresh` until Erin draws an orbit.
- **General Relativity's pictures are sketches.** The grids are two
  dimensions of four, their dips drawn deeper for more mass by the
  logarithm of the mass, not to scale; the object's path is a step-by-step
  pull, not a geodesic worked out; and the starlight's bend is drawn far
  larger than it is. The numbers are exact: the bend at the Sun only, and
  the clocks Earth's, without its spin or the clocks' speed, which the
  background mentions. Its icon is `download` until Erin draws one.
- **Tracker Three's reports are plain listings.** Tracker Two's Crystal
  Reports layouts couldn't be read from the source, and
  `crpIndividCallOLEDBAccess.Dsr` isn't in it at all, so the reports show
  the right rows and columns without the old look. There's no PDF export:
  the PDF library JasperReports 7 uses isn't on Maven Central. Swing saves
  web pages, Word, OpenDocument, RTF, CSV and Excel files; JavaFX saves web
  pages. SQLite is the only database so far. The import programs, the
  updater, the system tray, mail and the Excel export from My Calls are
  left for later (see the map). Tracker Two's icons aren't redrawn yet.
- **Tracker Three for the web speaks plain HTTP, in one process.** For a
  server, put HTTPS in front of it. It then needs a first password in its settings.
  Its sessions live in memory, so a restart logs everyone out, and one
  server can't share them with another. The Meta Creator is the desktop's
  only. See [docs/tracker-three/WEB.md](tracker-three/WEB.md).
- **DScribbler is young.** Plain text and pictures, on this computer only,
  with no drawings. It reads every page into memory and searches them all at
  each key, which suits notes rather than archives. Only its owner can log in, so it has one person's notes.
- **DVisualiser draws equations and sums of sine waves only.** Its web version doesn't save what's typed. A curve that wiggles faster than its 1601 points, such as
  `sin(1000x)`, is drawn wrongly unless the range of x is narrow.
- **DPaint's limits.** Words are pixels once something else is done, and no file it writes keeps both layers and
  animation. A picture can be 10,000 pixels on a side and 50 million in all, with 150 million
  over all its layers and frames, and undo lets go of its oldest changes when
  they add up to 60 million pixels.
- **An App Deck's login doesn't encrypt anything.** It keeps other people out of the App Deck, not out of its files. The servers speak plain
  HTTP and keep who's logged in in memory, so put HTTPS in front, and a restart logs everyone out. There's no reset by e-mail: the owner sets a
  new password, and a forgotten owner's means deleting `login.json`. The clipboard buttons need HTTPS or `localhost`, as browsers insist.
- **Sets and Numbers keeps to what fits.** Equations go up to x², with numbers up to 30; complex numbers have whole parts up to 4; the grid of fractions shows 8 tops and 6 bottoms. Where someone has got to isn't kept once the lesson closes. Names are worked out for up to three rings: four sets
  would have 65,536 colourings, and can't be drawn with circles. If a lot of people are put in a small part of three rings, their names overlap.
- **Adding to Towers keeps to what fits.** Walks are up to 7 steps each, groups up to 5, rectangles up to 7 by 7, and fractions up to 2 in sixths. Dots go up to 2⁶, 3⁴, 4³, 5² and 6², towers up to 5s, and the ladder up to three arrows, with numbers up to 3 and 4. Nothing bigger than five 2s is written out.
- **How a Processor Works' processor is a sketch.** Two registers, five
  instructions written in words, one program, and no jumps, comparisons,
  bus, caches or clock; the background says what's left out. The program
  can't be changed or typed in.
- **Substack RSS reader reads public feeds only.** No sign-in, so no
  subscriptions, paid posts beyond what their feed gives, or comments.
  A feed holds only a publication's latest posts (20, for Astral Codex Ten),
  so older ones aren't there. Posts are shown as plain text, without pictures or links you
  can click; a post's address is shown to copy. It reads RSS only, not Atom,
  and has been tried against two real feeds (Image 7 Notes and Astral Codex
  Ten) and a publication that doesn't exist.
- **The D Server is plain HTTP.** No TLS, no passwords and no upload. It's
  for this computer and trusted networks, which is why sharing on the
  network is off by default and asked about each time.
- **The icon set is one per application.** `DIcons.setIconSet` is global,
  like the theme; two windows can't use different sets.
- **Plugins are trusted code.** They share the host's class loader and
  permissions, with no sandbox. They also can't be unloaded, and two
  plugins needing different versions of the same library would conflict.
- **The Git Browser reads; it never writes,** so it can't fetch, check
  out or commit. That's deliberate.
- **Time in Java needs a JDK.** On a bare runtime there's no compiler, so
  the lessons show but can't run. A snippet that never ends is abandoned
  after 15 seconds but can't be stopped, so it keeps one core busy until
  the application exits. Snippets run with the application's full
  permissions; they are the presenter's own code.
- **The commit graph draws at most *Limit* commits** (500 by default).
  Older history shows as lines running off the bottom. Lanes in the middle
  aren't compacted, and a very wide history is clipped at 320 pixels.
  Because the order is meaningful, the graph can't be sorted or filtered.
- **Copy and paste in end-to-end tests:** the test session's system
  clipboard isn't usable, so the paste check drives the field's
  `TransferHandler` with a private clipboard. That is the same path Ctrl+V
  takes, but the desktop clipboard itself isn't exercised.
- **DNS Dig depends on dig's text output**, which isn't a formal
  interface. The parser is lenient and tested against dig 9.18; other
  major versions may need new fixtures.
- **AI explanations need an API key, cost money and leave the machine.**
  Each one is a paid API call that sends the command and dig's output to
  Anthropic, so the tab discloses this and the audit records it. The model's
  explanation is not checked against the data; it's an aid, not an
  authority.
- **The audit log never rotates.** It grows until someone archives it.
  Rotation, or handing records to the platform's logging, is a possible
  addition.
- **The JavaFX side is early:** a stage, themes, a text field, toasts, a
  searchable table, a command palette, an Outlook bar, breadcrumbs, a plugin
  host, a commit graph and the tool panes so far. All three plugins have
  JavaFX views. Time in Java's JavaFX code is coloured only while it's
  read: the editor is a plain `TextArea`, since JavaFX 21 has no styled
  text area (see [§6.24](#624-time-in-java-dframework-time-core-dframework-time-dframework-time-fx)). A plugin's commands reach the JavaFX palette only
  once the plugin has started (its screen has been shown), as in Swing.
  JavaFX toasts always appear bottom-right, with no choice of corner as in
  Swing.
  `DTableView` highlights matches only in columns on JavaFX's default
  cells, and searches a value's `toString()`, not what a custom cell
  shows.
  Apps outside this build must pin JavaFX to 21 themselves.
- **The JavaFX Master Studio resolves every module on its module path**
  (`--add-modules=ALL-MODULE-PATH`). Plugins and the AI assistant are found
  through `ServiceLoader`, so service binding brings in their modules. But
  nothing `requires` the Anthropic SDK, whose jars are automatic modules, so
  without the flag the assistant loads and then can't find the SDK's
  classes. An application hosting `dframework-ai` on the module path needs
  the same flag, or `--add-modules` naming the SDK's modules.
- **OpenRouter hasn't been called for real.** Everything was tested against
  a fake on this computer. Dale's key wasn't used, and no credit was spent.
  OpenRouter's own guide says its Anthropic-style endpoint is "only
  guaranteed" with Anthropic's own models. Explanations are plain text, with
  no tools, so other companies' models should work, but they haven't been
  tried.
- **The key and the route are read once,** when the application starts.
  Setting or changing `OPENROUTER_API_KEY` needs a restart. The model list
  is also loaded once per run.
- **The built-in model list is a snapshot** of 24 December 2026. It's only
  for when the full list can't be loaded, and its ids can go out of date.
- **App Manager is tested on GNOME** (Zorin OS 18) and, for Windows, only
  against a sample listing and GitHub's Windows computers so far. On Linux it sees your own processes and
  systemd *user* services, and it can't manage system services, which need
  root. On Windows:
  - desktop programs are listed only while they run, because Start menu
    shortcuts aren't read;
  - there's no *Repair*;
  - Reset is for Store apps only, with no backup;
  - most services need an administrator.

  App matching is heuristic: an app with an unusual launcher may show as
  not running, or a helper may be counted as its app.
- **Validator and input-filter messages** are English only. The bundle
  is ready for translations.
- **DFramework Web looks at the computer only through the local bridge**,
  and only when a Master Studio serves it: Local dig, a server's certificates, and
  the GPG keyring's list. In-browser, certificates are read but not
  verified, and GPG signatures are checked against a chosen key file only,
  and only on a secure page. Disk Doctor shows sample data, read-only.
  Online dig isn't dig: it can't choose
  a server, trace, use TCP or turn off recursion, and its time is the
  browser's. There are no Classic icons, and the plugins'
  names are a copy kept in `web/src/core/plugins.ts`. The Master Studios serve it on
  port 8100, or any free port if that's taken, when the browser's saved
  choices start afresh.
- **Export App Deck makes a native image for this system only**, as
  jpackage does, and doesn't sign it, notarise it or make an installer. A
  JavaFX export of either kind runs only on the system it was made on,
  because JavaFX's jars are made for one system. The Swing Master Studio can't make
  JavaFX exports, as it hasn't got JavaFX's jars. The jar finder can't see a
  class a library loads only by its name as text: Cartridges and the
  assistant are found from their service files for that reason, and any
  other library that does it would need the same.

---

## 10. Roadmap

**Phase 3: JavaFX.** The spike is done (see below). The plan:

0. ~~**Spike:** `dframework-fx` with `DStage`, live themes and `DTextField`,
   and a modular demo.~~ Done, October 2026.
1. ~~**`dframework-core`:** a toolkit-neutral module **with a
   `module-info`**, holding `Validator`, `InputFilter`, `CloseAction`,
   `DFramework`, `FuzzyMatcher`, the `TableFilter` grammar, `AuditLog`,
   `CommandRunner`, `CommandLines`, the `AiAssistant` API and the
   `CommitGraph` layout.~~ Done, October 2026. Swing and JavaFX both depend
   on it, and the JavaFX library no longer touches the Swing jar. Two
   items from the original list wait until JavaFX needs them: the
   preferences logic in `WindowMemory`, still in the Swing library, and the
   plugins' engines (`DigOutput`, `GitLog`/`GitObjects`, `SnippetRunner`),
   which sit in plugin modules that depend on Swing and split out with
   step 4.
2. ~~**Foundations:** `DStage`, the theme manager, `DTextField`, toasts, a
   DFramework `DToggleSwitch` for JavaFX, busy overlays and collapsible
   sections.~~ Done, December 2026. The JavaFX
   `DToggleSwitch` came first, with an accent colour per `FxTheme`, and
   replaced AtlantaFX's switch everywhere. `DBusyPane` and
   `DCollapsiblePane` followed the same month; the four JavaFX plugins and
   the AI pane now use the collapsible sections.
3. ~~**Navigation and tables:** the Outlook bar, breadcrumbs, the command
   palette and `DTableView`.~~ Done, December 2026: `DTableView`, `DTablePane` and
   the JavaFX `DSearchField` are done, December 2026, filtering through
   the same `TableFilter` as Swing. DNS Dig's Answers tab and
Master Studio's new Calls tab use them. The JavaFX `DCommandPalette` is done
   too, ranking with core's `CommandSearch`, shared with Swing, and so is
   the JavaFX `DOutlookBar`, which now lays out the JavaFX Master Studio like
   the Swing one, and the JavaFX `DBreadcrumbBar`, folding by core's
   `BreadcrumbFolding`.
4. **A plugin API shared by both toolkits** and a JavaFX plugin host. Then
   the plugins: DNS Dig first, then Git, then Time in Java. *In progress:*
   the shared API (`com.dframework.core.plugin`) and `FxPluginHost` are
   done, December 2026, and so is DNS Dig, with its engine split out into
   `dframework-dig-core`. It brought `DToast`, `FxCommandPane`,
   `FxExplainPane` and `Splits` into the JavaFX library ahead of step 2.
   The Git Browser followed, the same way: its engine moved to
   `dframework-git-core`, and the JavaFX view brought a JavaFX
   `DCommitGraph`. Time in Java came last, done December 2026: its engine
   moved to `dframework-time-core`, and the JavaFX view brought a coloured
   code reader that swaps to a plain editor. With it, step 4's plugins are
   all ported.
5. **A JavaFX showcase** like the Swing one, and docs.

### The JavaFX spike: findings

Two new modules: `dframework-fx` (`DStage`, `FxTheme`/`FxThemeManager`,
`DTextField`) and `dframework-fx-demo`. Both are real JPMS modules, run
from the module path, JavaFX's supported setup. Run it with
`./gradlew :dframework-fx-demo:run`. The results:

- **Shared logic works across toolkits.** The JavaFX `DTextField` uses the
  very same `Validator` and `InputFilter` classes as the Swing one, and
  `DStage` uses the same `CloseAction`.
  - **How, in the spike:** they came from the Swing library as an
    automatic module. Gradle allowed `requires com.dframework.swing` on a
    project dependency. They now come from `dframework-core`.
  - **Why core needs a `module-info`:** javac then insisted on
    `requires transitive`, because those types appear in the JavaFX API.
    Automatic modules in public APIs draw lint warnings (suppressed for the
    spike, and gone now that core has its `module-info`).
  - **Swing classes stayed unused:** `Validator` reached `DResources`, which
    touches Swing's `ImageIcon`, but it worked on the module path. In core,
    `Validator` reads its messages through `Messages` instead, and core
    doesn't require `java.desktop` at all.
- **JavaFX 21 needed pinning.** AtlantaFX 2.1.0 was built against JavaFX
  23, and Gradle's highest-version-wins rule silently shipped JavaFX 23. The
  first distribution had `javafx-*-23.jar`.
  - **What didn't work:** a `strictly` constraint on the library's API
    makes Gradle fail on the conflict rather than resolve it.
  - **What works:** the convention plugin now forces every `org.openjfx`
    artifact to the catalog's version, in every module.
  - **Outside this build:** apps using the published library will need the
    same pin. A Gradle platform (BOM) module is the likely answer when we
    publish.
- **Version choices.**
  - **AtlantaFX 3.0.0** needs Java 25, so it isn't an option on Java 21.
  - **AtlantaFX 2.1.0** themes and controls work on JavaFX 21.0.12: Primer,
    Nord, Cupertino and Dracula, light and dark.
  - **JavaFX 24 and later need newer JDKs.** JavaFX 21 LTS is the line to
    stay on until DFramework moves past Java 21.
- **AtlantaFX's own controls only draw in AtlantaFX themes.** Its
  `ToggleSwitch` is invisible under Modena; only the label shows. So
  DFramework needs its own JavaFX `DToggleSwitch`, as it has for Swing, to
  work in every theme. (Done since: see [§6.14](#614-dtoggleswitch).)
- **Themes switch live in one call.** `Application.setUserAgentStylesheet`
  restyles every window, with no component tree to walk as in Swing's
  `SwingUtilities.updateComponentTreeUI`.
  - **Colour overrides:** AtlantaFX exposes its colours as CSS variables
    (`-color-bg-default`), so the focus highlight overrides them on the node
    alone. For Modena and Caspian it sets `-fx-control-inner-background`.
  - **The error outline:** AtlantaFX draws the `:danger` state itself.
    DFramework's stylesheet draws it for Modena.
- **JavaFX bindings beat Swing listeners.** `validProperty()` lets an OK
  button be enabled by one binding:
  `ok.disableProperty().bind(a.validProperty().and(b.validProperty()).not())`.
- **`TextFormatter` covers everything the Swing `DocumentFilter` did.** It
  sees typing, pastes and `setText` alike, and the paste tidying slots into
  the same filter.
- **Wayland:** JavaFX runs through XWayland under the GNOME Wayland session,
  as Swing does. `setX`/`setY` were honoured exactly (333, 222), and
  remembered bounds work.
- **Tests:** 8 tests start JavaFX with `Platform.startup` and run work on its
  thread. Without a display they skip themselves, like `DFrameTest`.
  Headless runs in CI would need Monocle (`org.testfx:openjfx-monocle`
  21.0.2), which we haven't adopted yet.
- **Screenshots** come from `Scene.snapshot`, copied to a `BufferedImage`
  pixel by pixel, because `SwingFXUtils` would need the `javafx.swing`
  module. The harness runs from the classpath, which makes JavaFX print its
  "unsupported configuration" warning. The real app, run from the module
  path, prints nothing.

**Plugins:**
- ~~a plugin manager screen listing what's installed, with versions and
  failures~~ Done, December 2026, with switches and settings too
- an optional separate class loader per plugin directory, so plugins can be
  unloaded and their dependencies isolated
- more plugins, written the same way as DNS Dig (ping, traceroute)

**DFramework Web:**
- ~~a small JSON service on the Java side~~ Begun, December 2026: Local dig;
  then Certificate Inspector and Signature Manager's keyring (4.4.0). More
  Cartridges can join it, so the browser can show live data and run App Decks
- checking a GPG signature against the keyring in Local mode, by uploading
  the file to Master Studio
- the plugins' names and settings sent by that service, in place of the copy
  in `src/core/plugins.ts`
- Classic icons, and editing applets as the Meta Creator does

**Other possible additions:**
- a `DToast` history panel
- a column chooser for `DTable`
- a date field
- a dockable panel layout
- an `F1` help overlay

---

## 11. Conventions for contributors

- **Code:** Java 21 idioms (records, pattern matching, switch
  expressions) and 4-space indentation. Javadoc on every public type and
  on non-obvious members. Comments explain *why*, not *what*.
- **Warnings:** the build must stay warning-free (`-Werror`). Fix a
  warning, don't suppress it, except for `this-escape`
  ([§4](#why-the-this-escape-lint-is-disabled)).
- **Tests:** every component gets tests, headless where possible, and
  every bug fixed gets a regression test.
- **Master Studio:** every component appears in Master Studio, used as a real
  application would use it.
- **Docs:** when an API changes, update `docs/USER_GUIDE.md` in the same
  commit (the build compiles its examples), then regenerate the handbook
  with `python3 docs/site/build_handbook.py`.
- **Commits:** one feature per commit, with a message explaining what
  changed and why, including bugs found along the way.
- **Dependencies:** pin exact versions in `libs.versions.toml`, avoid
  releases less than two weeks old, and prefer milestone-free versions.
