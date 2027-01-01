# DFramework: state of play

| | |
|---|---|
| **Date** | 29 December 2026 |
| **`main`** | [`2f453c8`](https://github.com/dalixinc/dframework/commit/2f453c8), the merge of #140, `office-marker` (30 Dec) |
| **Version** | 4.4.60 with this page brought up to date (#130), 4.4.61 with DNumeri's engine (#131), 4.4.62 with DNumeri in Swing and JavaFX (#132), 4.4.63 with fixes for two tests that sometimes failed (#133), 4.4.64 with two fixes to DVerba's browser version (#134), 4.4.65 with DNumeri in a browser (#135), 4.4.66 with fixes for two tests (#136), 4.4.67 with a fix to saving in Office (#137), 4.4.68 with the same care in DPaint's browser version (#138), 4.4.69 with recovery copies in Office on the desktop (#139), and 4.4.70 with a page that says where Office is (4.4.69, 4.4.68, 4.4.67, 4.4.66, 4.4.65, 4.4.64, 4.4.63, 4.4.62, 4.4.61, 4.4.60, 4.4.59, 4.4.58, 4.4.57, 4.4.56, 4.4.55, 4.4.54, 4.4.53, 4.4.52, 4.4.51, 4.4.50, 4.4.49, 4.4.48, 4.4.47, 4.4.46, 4.4.45, 4.4.44, 4.4.43, 4.4.42, 4.4.41, 4.4.40, 4.4.39, 4.4.38, 4.4.37, 4.4.36, 4.4.35, 4.4.34, 4.4.33, 4.4.32, 4.4.31, 4.4.30, 4.4.29, 4.4.28, 4.4.27, 4.4.26, 4.4.25, 4.4.24, 4.4.23, 4.4.22, 4.4.21, 4.4.20, 4.4.19, 4.4.18, 4.4.17, 4.4.16, 4.4.15, 4.4.14, 4.4.13, 4.4.12, 4.4.11, 4.4.10, 4.4.9, 4.4.8, 4.4.7, 4.4.6, 4.4.5, 4.4.4, 4.4.3, 4.4.2, 4.4.1, 4.4.0, 4.3.0, 4.2.0, 4.1.2, 4.1.1 and 4.1.0 before that, 4.0.0 at the revival), shown at the right of both Master Studios' status bars, in *Help › About DFramework*, and in DFramework Web's status bar |
| **Open work** | **DPaint's enhancements** are done, all four stages: stage 1 is merged (#104), with copy, cut and paste, rotate and flip, a colour picker, drag and drop, and recent files. Stage 2, making animated GIFs, is merged too (#105). Stage 3, better drawing, is merged as well (#110). So is stage 4, hiding a part and more effects (#112). **DPaint's online help** is merged (#114). **DPaint's Admin group and export** are merged (#116). **Export… for every App Deck, from Master Studio**, and the standard for new App Decks, are merged (#118). **Online help in Tracker Three, DScribbler and DVisualiser** is merged (#119). **Export inside those three**, in their Admin groups as in DPaint, is merged (#120). A fix to a test that failed on Windows is merged as 4.4.51 (#121), and the Windows check passes. **An optional login for every App Deck** is merged, as 4.4.52 (#122): off until someone turns it on in DScribbler, DVisualiser and DPaint, and always on when other computers can connect. **Hosted mode**, so that any of the four can run on a cloud host, is merged, as 4.4.53 (#123), with one container for all four and a [guide](HOSTING.md) to Railway and AWS. **Neither host has been tried until Dale deploys to them.** **Office**, a small office suite, is started: DVerba's engine is merged, as 4.4.54 (#124), and so is Office with DVerba in Swing and JavaFX, as 4.4.56 (#126). Its Mac check failed, on memory for large pictures and on a JavaFX theme: both are fixed in #127, as 4.4.57, and passed on a real Mac. **Office in a browser**, with its help, login, hosted mode, exports and places in both Master Studios, is merged, as 4.4.59 (#129), so Office meets the App Deck standard. **DNumeri**, its spreadsheet, comes before Word documents, as Dale decided. Its engine is merged, as 4.4.61 (#131). Its Swing and JavaFX screens are merged, as 4.4.62 (#132). **Its browser version** is merged too, as 4.4.65 (#135), which finishes DNumeri's brief. **A fault that could damage a file** is fixed in 4.4.67: after a cancelled or failed Save As, the next Save could write the wrong kind of file, or leave out what the file can't keep without asking. In Chrome and Edge, choosing a file to replace empties it at once, so Office, and DPaint from 4.4.68, now have everything ready before that. **Recovery copies**, so that a crash or a loss of power doesn't lose unsaved work in Office, are merged for Swing and JavaFX, as 4.4.69 (#139). **Office then pauses**, while the Image 7 Learning System starts: a series of courses, with mathematics first. [Where we are](office/where-we-are.md) says what comes next for Office: recovery in the browser, then Word documents. Two fixes to DVerba's are merged, as 4.4.64 (#134). Tracker Three's slow first start on Windows, which failed the build on `main` after #122 and #123, is fixed, as 4.4.55 (#125). The Substack Viewer with sign-in is **parked**: Substack has no supported way for a desktop app to read a reader's subscriptions. Dale's tests of OS Commander on Windows and Arch, of Export App Deck on Windows, of Signature Manager with Gpg4win, and of Explain with AI with a real Anthropic key, are still to come. |
| **Repository** | https://github.com/dalixinc/dframework (public) |

*A living document. It will be edited as the work moves on. It describes `main` after #143, with all six parts of Adding to Towers, as version 4.4.74.*

*First written by Quartus for Dale on 9 December, from a read-only look at the repository. Brought up to date by Claudelet on 12 December, after PRs #6 to #18 landed, again after #19 (the D Server) and #20, on 13 December with Port Watch and then the Certificate Inspector, on 14 December with OS Commander, on 19 December with the Plugin Manager and releases, on 21 December with Signature Manager, and on 22 December with Connectors Demo. The work described here is by Dale, Claudelet and the Image 7 team, with icons by Erin.*

---

## Contents

1. [What it is and its history](#1-what-it-is-and-its-history)
2. [How it's built](#2-how-its-built)
3. [Architecture](#3-architecture)
4. [How an app is built on it](#4-how-an-app-is-built-on-it)
5. [The plugin system](#5-the-plugin-system)
6. [The Swing library's component catalogue](#6-the-swing-librarys-component-catalogue)
7. [The JavaFX port](#7-the-javafx-port)
8. [Tests](#8-tests)
9. [Branches and pull requests](#9-branches-and-pull-requests)
10. [Risks and gotchas](#10-risks-and-gotchas)
11. [Planned but not started](#11-planned-but-not-started)
12. [Suggested next steps](#12-suggested-next-steps)

---

## 1. What it is and its history

DFramework is a **Swing metaframework**: a library that extends the standard Swing components to give better defaults and a better experience out of the box. Since October 2026 it has also been growing a **JavaFX** version alongside the Swing one, sharing as much logic as possible between the two.

From the Technical Manual ([docs/TECHNICAL_MANUAL.md](https://github.com/dalixinc/dframework/blob/main/docs/TECHNICAL_MANUAL.md), section 1):

| Year | Milestone |
|---|---|
| 2001 | `DFrame` and the window closers, written for JDK 1.3 (the Java Development Kit) |
| 2005 | *Tracker 2*, a VB6 call-logging application, used an Outlook-style navigation bar |
| 2007 | The Outlook bar and a focus-highlighting text field are reproduced in Swing (that code was later lost) |
| 2012 | `DFrame` 3.0: Java 5 enums, `KnownLookAndFeels`, JUnit 3/4 Robot tests, an Eclipse/Java 6 project |
| 2026 | The revival: Java 21, Gradle, FlatLaf, a full rebuild and new components, and the start of JavaFX |

The original sources survive in `dframework.zip` at the root of the repository and in the commit *"Import original 2012 DFramework sources"* (`28cbea7`). The manual says everything later is "a redesign, not a port", and that breaking the 2012 API was acceptable.

**The 2026 revival in the git history** (times in ET):

| When (ET) | Commit | What happened |
|---|---|---|
| Sat 10 Oct, 12:22 PM | `f2a6338` | Initial commit |
| Sat 10 Oct, 12:57 PM | `28cbea7` | Import original 2012 DFramework sources |
| Sat 10 Oct, 1:06 PM | `3c02bc6` | Modernise DFramework: Gradle multi-module build on Java 21 with FlatLaf |
| Sat 10 Oct, afternoon | many | New components: icons and animated dialog icons, `DTextField`, `DOutlookBar`, `DToast`, `DToggleSwitch`, `DCommandPalette`, `DTable`, `DBusyPanel`, `DBreadcrumbBar`; User Guide and Technical Manual; plugins, audit log, DNS Dig, Git Browser, Time in Java |
| Sun 11 Oct, 9:12 AM | `1da49e6` | JavaFX spike: `DStage`, live AtlantaFX themes and `DTextField` |
| Sun 11 Oct, 10:36 AM | `4521220` | Extract `dframework-core`, the logic Swing and JavaFX share |
| Mon 7 Dec, 2:11 PM | `dbc9298` | Share the plugin API between Swing and JavaFX |
| Mon 7 Dec, 3:27 PM | `aa7aef7` | Split DNS Dig into a shared core and a Swing plugin |
| Wed 9 Dec, 1:35 PM | `42566de` | Add DNS Dig for JavaFX |
| Wed 9 Dec, 1:44 PM | `f01b08d` | Finish DNS Dig in JavaFX: Claude, toasts and docs |
| Wed 9 Dec, 3:51 PM | `feb98db` | Add `DTableView`, `DTablePane` and `DSearchField` for JavaFX |
| Wed 9 Dec, 4:31 PM | `3b169a7` | Merge pull request #1 (`fx-dig-port`) into `main` |
| Wed 9 Dec, 4:32 PM | `e1496e3` | Add the command palette for JavaFX |
| Wed 9 Dec, 4:41 PM | `5b818b6` | Add the Outlook bar for JavaFX |
| Wed 9 Dec, 4:47 PM | `1f8f6e9` | Add breadcrumbs for JavaFX |
| Wed 9 Dec, 4:54 PM | `ea835f2`, `ccc7c45` | Split the Git Browser's engine into `dframework-git-core`; add the Git Browser for JavaFX |
| Wed 9 Dec, 5:20 PM | `cdd9cf1`, `fcda01e` | Split Time in Java's engine into `dframework-time-core`; add Time in Java for JavaFX |
| Wed 9 Dec, 5:56 PM | `e6b030d` | Add `DToggleSwitch` for JavaFX |
| Thu 10 Dec, 1:42 PM | `90035cf` … `ff1ebec` | **App Manager** (the "app restarter"): engine, Swing, JavaFX, then Windows support |
| Thu 10 Dec, 4:06 PM | `dc241b2`, `e92f5b8` | PRs #6 and #7: the JavaFX stack and the docs reach `main` |
| Thu 10 Dec, 6:53 PM | `94011fc` | PR #15: PRs #8 to #14 (Git, Time, toggle switch, App Manager) reach `main` |
| Thu 10 Dec, 7:26 PM | `31a879f`, `0a5b5a1` | `DBusyPane` and `DCollapsiblePane` for JavaFX (PRs #16 and #17) |
| Thu 10 Dec, 8:16 PM | `01c0e36`, `9084d96` | Erin's Spectrum icon packs in both toolkits, and a JavaFX layout fix (PR #18, merged 12 Dec) |

The commit messages on the JavaFX branches carry a "Co-Authored-By" line for Claude; the work itself is Claudelet's, on Dale's direction.

**Documentation in the repository:**
- [README.md](https://github.com/dalixinc/dframework/blob/main/README.md): overview, module table, quick start.
- [docs/USER_GUIDE.md](https://github.com/dalixinc/dframework/blob/main/docs/USER_GUIDE.md): how to use every component, with examples.
- [docs/TECHNICAL_MANUAL.md](https://github.com/dalixinc/dframework/blob/main/docs/TECHNICAL_MANUAL.md): architecture, design decisions, traps, the JavaFX roadmap.
- `docs/site/build_handbook.py` turns the two documents into the two-page *DFramework Handbook* web pages.

---

## 2. How it's built

| Decision | Choice |
|---|---|
| Build tool | **Gradle 9.7.1**, Kotlin DSL, with the wrapper (`gradlew`, `gradlew.bat`) committed, so no separate Gradle install is needed |
| Java | **Java 21** toolchain, compiled with `--release 21` |
| Shared build settings | A **convention plugin** in `buildSrc` (`buildSrc/src/main/kotlin/dframework.java-conventions.gradle.kts`), applied by every module |
| Versions | A **version catalogue**, `gradle/libs.versions.toml` |
| Compiler strictness | `-Xlint:all,-this-escape -Werror`: every warning fails the build, except the `this-escape` lint, which is noise in Swing constructors |
| Tests | **JUnit 6.1.3** (Jupiter) and **AssertJ 3.27.7** |
| Other libraries | FlatLaf 3.8 (Swing themes); OpenJFX (JavaFX) 21.0.12; AtlantaFX 2.1.0 (JavaFX themes); RichTextFX 0.11.8 (DScribbler's page in JavaFX); Anthropic Java software development kit (SDK) 3.18.0, for the Claude helper; Joda-Time 2.15.1 (the Time in Java plugin); Apache PDFBox 3.0.8 (DVerba's PDFs); Kunststoff (2004), vendored in `libs/kunststoff.jar` |
| Publishing | `maven-publish` to the local Maven repository (`publishToMavenLocal`) for `dframework-core` and `dframework-swing`. Not on Maven Central yet. |
| Speed | Gradle configuration cache, build cache and parallel builds are switched on in `gradle.properties` |

The convention plugin also **pins every JavaFX library to the catalogue version (21.0.12)**, because AtlantaFX was built against JavaFX 23 and Gradle would otherwise quietly pick the higher version (see [section 10](#10-risks-and-gotchas)).

### Commands

Needs JDK 21, with `JAVA_HOME` pointing at it.

```sh
git clone https://github.com/dalixinc/dframework.git
cd dframework

./gradlew build                      # compile, run all tests, build the javadoc
./gradlew :dframework-demo:run       # launch Master Studio
./gradlew :dframework-fx-demo:run    # launch Master Studio for JavaFX
./gradlew test                       # tests only
./gradlew :dframework-fx:test        # tests of one module only

./gradlew :dframework-core:publishToMavenLocal :dframework-swing:publishToMavenLocal   # for use in another project
python3 docs/site/build_handbook.py  # regenerate the handbook web pages
```

The guide's Java examples are compiled by the build (`UserGuideExamplesTest` in `dframework-demo`), so the documentation can't drift from the code.

---

## 3. Architecture

### Modules and how they depend on each other

Solid arrows mean "depends on at build time". Dotted arrows mean "found at run time" through `ServiceLoader` (the plugin mechanism, [section 5](#5-the-plugin-system)).

```mermaid
graph TD
    core["dframework-core<br/>logic shared by both toolkits"]
    swing["dframework-swing<br/>Swing library"]
    fx["dframework-fx<br/>JavaFX library"]
    demo["dframework-demo<br/>Master Studio"]
    fxdemo["dframework-fx-demo<br/>Master Studio for JavaFX"]
    ai["dframework-ai<br/>Claude and OpenRouter"]
    pcore["eleven plugin engines<br/>dig-core, git-core, time-core,<br/>apps-core, serve-core, ports-core, certs-core,<br/>os-core, sig-core, connectors-core, substack-core"]
    pswing["eleven Swing plugins<br/>dig, git, time, apps, serve, ports, certs, os, sig, connectors, substack"]
    pfx["eleven JavaFX plugins<br/>dig-fx, git-fx, time-fx,<br/>apps-fx, serve-fx, ports-fx, certs-fx, os-fx, sig-fx, connectors-fx, substack-fx"]

    swing --> core
    fx --> core
    ai --> core
    pcore --> core
    pswing --> swing
    pswing --> pcore
    pfx --> fx
    pfx --> pcore
    demo --> swing
    fxdemo --> fx

    demo -.-> pswing
    demo -.-> ai
    fxdemo -.-> pfx
    fxdemo -.-> ai
```

Each plugin comes as three modules: an engine with no user interface, and a Swing and a JavaFX view on top of it. For DNS Dig that's `dframework-dig-core`, `dframework-dig` and `dframework-dig-fx`; the others follow the same naming.

The key design idea: **neither `dframework-core` nor `dframework-fx` depends on the Swing library.** Core doesn't even use `java.desktop`, the Java desktop module that holds Swing. So a validator, a filter or the audit log behaves the same whichever toolkit draws the screen.

### Each module in plain language

| Module | What it is | Key classes |
|---|---|---|
| `dframework-core` | The toolkit-neutral logic both libraries share. A proper Java module (it has a `module-info.java`). | `Validator`, `InputFilter`, `PasteCleaners`, `CloseAction`, `DFramework` (the version), `Messages`, `AuditLog`, `FuzzyMatcher`, `CommandSearch`, `TableFilter`, `BreadcrumbFolding`, `CommandRunner`, `CommandLines`, `CommandHistory`, `CommitGraph`, `GraphCommit`, the `AiAssistant` interface and `ExplainReport`, the plugin API (`Plugin`, `PluginServices`, `PluginRuntime`, `PluginEnvironment`, `PluginCommand`), and the icons (`DIcons`, `IconSet`, `IconColour`, `IconCatalogue`, and Erin's two packs as resources) |
| `dframework-swing` | The Swing library. Depends on core and on FlatLaf. Not a Java module itself (it declares an automatic module name), because Kunststoff is a classpath-only jar. | See the [catalogue in section 6](#6-the-swing-librarys-component-catalogue) |
| `dframework-fx` | DFramework for JavaFX. A Java module. Built on core, OpenJFX 21 and AtlantaFX. | `DStage`, `FxTheme`/`FxThemeManager`, `DTextField`, `DSearchField`, `DTableView`, `DTablePane`, `DCommandPalette`, `Command`, `DOutlookBar`, `DBreadcrumbBar`, `DToast`, `DToggleSwitch`, `DBusyPane`, `DCollapsiblePane`, `DCommitGraph`, `Splits`, `FxIcons`, `FxPlugin`, `FxPluginHost`, `FxPluginPane`, `FxPluginContext`, `FxCommandPane`, `FxExplainPane` |
| `dframework-demo` | Master Studio, the workshop Dale and Image 7 use, in Swing. Also used as the integration test bed. | `DemoApp`, `FieldsScreen`, `CallsScreen`, `ToastsScreen`, `IconsScreen`, `ShowcaseScreens`, `CallLog` |
| `dframework-fx-demo` | Master Studio for JavaFX, a modular app run from the module path. | `FxDemoApp`, `CallsPage`, `IconsPage` |
| `dframework-dig-core` | DNS Dig's engine, with no user interface: the command line, input rules, the output parser and what it reports. | `DigCommand`, `DigInput`, `DigOptions`, `DigOutput`, `DigReport`, `DigInfo`, `DigExplainPrompt` |
| `dframework-dig` | DNS Dig as a Swing plugin. | `DigPlugin`, `DigView` (package `com.dframework.dig.swing`) |
| `dframework-dig-fx` | DNS Dig as a JavaFX plugin, sharing the engine, settings and audit history with the Swing one. | `DigPlugin`, `DigView` (package `com.dframework.dig.fx`) |
| `dframework-git-core` | The Git Browser's engine: its read-only commands, input rules, parsers and what it reports. | `GitCommands`, `GitLog`, `GitObjects`, `GitPreset`, `GitInput`, `ObjectChoice`, `GitReport`, `GitInfo`, `GitExplainPrompt` |
| `dframework-git`, `dframework-git-fx` | The Git Browser for Swing and for JavaFX: explore a repository read-only, with a drawn commit graph and git's raw objects, and see exactly what runs. | `GitPlugin`, `GitView` |
| `dframework-time-core` | Time in Java's engine: the 17 lessons, the snippet runner (`javax.tools`, in memory) and Java syntax colouring. | `Lessons`, `Lesson`, `SnippetRunner`, `JavaSyntax`, `TimeReport`, `TimeInfo`, `TimeExplainPrompt` |
| `dframework-time`, `dframework-time-fx` | Time in Java for Swing and for JavaFX, a plugin for talks: Java's date and time APIs from 1996 to today, then leap seconds, GPS and relativity, every example compiled and run live. | `TimePlugin`, `TimeView`, `EraTimeline`; Swing's `SnippetPanel`, `CodeArea`; JavaFX's `SnippetPane`, `CodeView`, `LessonList` |
| `dframework-apps-core` | App Manager's engine (Linux and Windows): which apps and services you're running, and the commands that quit, restart, reset or restore them. | `AppManager`, `App`, `AppCommands`, `Proc`, `DesktopEntries`, `FlatpakInstances`, `WindowsApps`, `Service`, `ResetBackup`, `AppsReport`, `AppsInfo` |
| `dframework-apps`, `dframework-apps-fx` | App Manager for Swing and for JavaFX, like Windows 11's *Settings › Apps*. | `AppsPlugin`, `AppsView` |
| `dframework-serve-core` | The D Server's engine: serves a folder with the JDK's own file server (the one behind `jwebserver`) and reports each request. | `DServer`, `ServeOptions`, `ServeRequest`, `ServeCommand`, `ServeInput`, `ServeReport`, `ServeInfo`, `ServeExplainPrompt`, `Browser` |
| `dframework-serve`, `dframework-serve-fx` | The D Server for Swing and for JavaFX: serve a folder over HTTP and watch the requests arrive. | `ServePlugin`, `ServeView` |
| `dframework-ports-core` | Port Watch's engine (Linux and Windows): every TCP and UDP socket and the program that owns it, from `ss` or PowerShell. | `PortWatch`, `PortSocket`, `SocketParsers`, `PortsReport`, `PortsInfo`, `PortsExplainPrompt` |
| `dframework-ports`, `dframework-ports-fx` | Port Watch for Swing and for JavaFX: who is listening on which port and who they're talking to, one click from the owning app in App Manager. | `PortsPlugin`, `PortsView` |
| `dframework-certs-core` | The Certificate Inspector's engine: a server's TLS chain fetched with Java's own TLS, Java's verdict on it, and the trusted root it leads to. | `CertInspector`, `CertTarget`, `CertInfo`, `CertsReport`, `CertsInfo`, `CertsExplainPrompt` |
| `dframework-certs`, `dframework-certs-fx` | The Certificate Inspector for Swing and for JavaFX: who each certificate is for, who signed it and when it expires, with any problem in words. | `CertsPlugin`, `CertsView` |
| `dframework-os-core` | OS Commander's engine: what's in the computer, 89 read-only operations in JSON files, the checks before each runs, safety levels, the run history and settings. | `SystemInfo`, `Operation`, `OperationLibrary`, `Commander`, `Safety`, `InputRule`, `ResultTable`, `RunHistory`, `OsSettings`, `Probe`, `OsExplainPrompt` |
| `dframework-os`, `dframework-os-fx` | OS Commander for Swing and for JavaFX: what's in this computer, what it's doing and what's gone wrong. | `OsPlugin`, `OsView`, `OperationsPane`, `HistoryPane`, `SettingsPane` |
| `dframework-sig-core` | Signature Manager's engine: a download's hash worked out a megabyte at a time and compared, pasted hashes and checksum files read, and its GPG signature checked with the gpg on the computer, against the keyring or a temporary one. | `FileHasher`, `HashAlgorithm`, `HashCheck`, `ExpectedHash`, `ChecksumFile`, `Gpg`, `GpgCommands`, `GpgRunner`, `SignatureCheck`, `GpgVerdict`, `GpgKeyring`, `GpgKey`, `HashReport`, `GpgReport`, `SigInfo` |
| `dframework-sig`, `dframework-sig-fx` | Signature Manager for Swing and for JavaFX: check a download's hash or GPG signature, and see the keyring's keys. | `SigPlugin`, `SigView`, `HashTab`, `GpgTab`, `KeysTab`, `KeyWindow` |
| `dframework-connectors-core` | Connectors Demo's engine: SQL through JDBC (SQLite, PostgreSQL and MySQL drivers), read-only unless asked, the sample bookshop database and API, and the REST client. | `SqlSession`, `SqlDesk`, `StatementGuard`, `DbTarget`, `SampleDatabase`, `SampleApi`, `RestCall`, `ApiDesk`, `DriverCheck` |
| `dframework-connectors`, `dframework-connectors-fx` | Connectors Demo for Swing and for JavaFX: a SQL tab and a REST API tab, with the password never kept. | `ConnectorsDemoPlugin`, `ConnectorsDemoView`, `SqlTab`, `RestTab` |
| `dframework-substack-core` | Substack RSS reader's engine: a publication's address to its public feed, RSS read safely, post HTML to plain text, and the list with hidden publications and the subject filter. | `FeedAddress`, `HttpFeedSource`, `FeedParser`, `PostText`, `Publications`, `SubstackReaderInfo` |
| `dframework-substack`, `dframework-substack-fx` | Substack RSS reader for Swing and for JavaFX: add publications, show or hide them, filter posts by subject, read a post as text. No sign-in. | `SubstackReaderPlugin`, `SubstackReaderView` |
| `dframework-kb-core` | Knowledge Base's engine: the articles copied from the Image 7 knowledge base, and a reader for their Markdown, with GitHub's heading anchors. | `KnowledgeArticle`, `MarkdownReader`, `Article`, `Block`, `Inline`, `KnowledgeBaseInfo` |
| `dframework-kb`, `dframework-kb-fx` | Knowledge Base for Swing and for JavaFX: Control-M Knowledge, Java Knowledge and Security Knowledge under their own Outlook bar group, each an article with its contents. | `ControlMKnowledgePlugin`, `JavaKnowledgePlugin`, `SecurityKnowledgePlugin`, `KnowledgeView` |
| `dframework-relativity-core` | Special Relativity's engine: the Lorentz factor, length and time at a speed, the speed read from what's typed, and the pictures and graphs drawn with a `Pen`, once for both toolkits. | `Relativity`, `SpeedInput`, `RelativityText`, `RelativityBackground`, `Drawings`, `Pen` |
| `dframework-relativity`, `dframework-relativity-fx` | Special Relativity for Swing and for JavaFX, under its own Outlook bar group, *Tutorials*: the speed typed or dragged, the rocket and clocks at rest and moving, the Lorentz factor and two graphs, on one screen, and How it works. | `RelativityView`, `BackgroundWindow`, `SwingPen`, `FxPen` |
| `dframework-escape-core` | Escape Velocity's engine: the planets, escape velocity, the rocket's path after its engines stop worked out exactly, the speed read from what's typed, and the picture and graph drawn with Special Relativity's `Pen`. | `Planet`, `Launch`, `EscapeSpeedInput`, `EscapeText`, `EscapeBackground`, `EscapeDrawings`, `EscapeInfo` |
| `dframework-escape`, `dframework-escape-fx` | Escape Velocity for Swing and for JavaFX, under *Tutorials* after Special Relativity: the planet and speed, the verdict, the path and the height graph, on one screen, and How it works, with Special Relativity's drawing panel and window. | `EscapeView`, `EscapePlugin` |
| `dframework-spring-core` | Spring and Spring Boot's engine: the tour's four parts read from one text file, the place in each part, the background with where you are, and the picture drawn with Special Relativity's `Pen`. | `SpringTour`, `SpringPlace`, `SpringText`, `SpringBackground`, `SpringDrawings`, `SpringInfo` |
| `dframework-spring`, `dframework-spring-fx` | Spring and Spring Boot for Swing and for JavaFX, under *Tutorials* after Escape Velocity: the four parts, the step with Back and Next, the picture and the step's words and code, on one screen, and How it works, with Special Relativity's drawing panel and window. | `SpringView`, `SpringPlugin` |
| `dframework-orbits-core` | Orbits' engine, on Escape Velocity's: the rocket's path after its engines stop sideways above a planet, worked out exactly as a fall back, a circle, an ellipse, a parabola or a hyperbola; circular orbital speed and escape velocity at that height; the height read from what's typed; the background; and the two pictures drawn with Special Relativity's pen |
| `dframework-orbits`, `dframework-orbits-fx` | Orbits for Swing and for JavaFX, under *Tutorials* after Spring and Spring Boot: the planet, height and sideways speed, typed or dragged, both speeds, the path round the planet and the height graph, and How it works |
| `dframework-gravity-core` | General Relativity's engine, on Orbits': the four parts and the place in each; the clock rates, the bend of starlight and the ball in the lift; the starlight distance read from what's typed; the words and background; and the pictures drawn with Special Relativity's pen |
| `dframework-gravity`, `dframework-gravity-fx` | General Relativity for Swing and for JavaFX, under *Tutorials* after Orbits: four parts that keep their place, the lift, the mass, the starlight and the clocks, two pictures each, and How it works |
| `dframework-processor-core` | How a Processor Works' engine: the processor, its program and every stage of it worked out once; the place in each choice; the words and background; and the picture drawn with Special Relativity's pen |
| `dframework-processor`, `dframework-processor-fx` | How a Processor Works for Swing and for JavaFX, under *Tutorials* after General Relativity: the whole program or one instruction, stepped through stage by stage, and How it works |
| `dframework-learning-core` | What the Learning System's lessons share: a lesson's subject and place, the file its words and exercises are in, the parts it's made of and the shapes they draw, exact fractions, the number line, practising, and the ideas that lessons share |
| `dframework-learning`, `dframework-learning-fx` | The one screen that every lesson uses, for Swing and for JavaFX, and the Cartridge that each lesson extends |
| `dframework-sets-core` | Sets and Numbers' engine: its parts, the names of every colouring of a Venn diagram, walks and fractions on a number line, long division, equations and their exact solutions, complex numbers, Cantor's diagonal, the map of the number sets, the words, exercises and background, and the pictures drawn with Special Relativity's pen |
| `dframework-sets`, `dframework-sets-fx` | Sets and Numbers for Swing and for JavaFX, the first lesson in its own Outlook bar group, *Learning System* |
| `dframework-towers-core` | Adding to Towers' engine: adding, multiplying, fractions and negative numbers, powers, tetration and the ladder, with the words, exercises, background and pictures |
| `dframework-towers`, `dframework-towers-fx` | Adding to Towers for Swing and for JavaFX, the second lesson |
| `dframework-tracker-core` | Tracker Three's engine: Tracker Two's 19 screens as pages that Swing and JavaFX both draw, its access flags and templates, the database behind one connector (SQLite so far), made-up sample data, password hashes, settings in Java Preferences, its App Deck file, and seven JasperReports reports |
| `dframework-tracker`, `dframework-tracker-fx` | Tracker Three for Swing and for JavaFX, each its own application (not in the Master Studios): a splash, a login, then the App Deck with one Cartridge per screen |
| `dframework-tracker-web` | Tracker Three for the web: a server on the JDK's own HTTP server that keeps each browser's screens (the same pages) and serves the browser version in `web/tracker/`; its own download, `tracker-three-web-VERSION.zip`, to put on a server |
| `dframework-dscribbler-core` | DScribbler's engine: notebooks, sections and pages as plain text files, search, and the desk both screens draw. | `Notes`, `NotesDesk`, `DScribblerInfo` |
| `dframework-dscribbler`, `dframework-dscribbler-fx` | DScribbler for Swing and for JavaFX, each its own application, on the same notes. | `NotesView`, `FxNotesView`, `DScribblerApp`, `DScribblerFx` |
| `dframework-dscribbler-web` | DScribbler for the web: a server for this computer only, on the same notes, that serves the browser version in `web/dscribbler/`. | `DScribblerWeb`, `NotesApi` |
| `dframework-dvisualiser-core` | DVisualiser's engine: reads equations, works out their values and the points to plot, chooses the ranges, and draws the graph with each toolkit's pen. No Swing or JavaFX, so that the web version uses it too. | `Equation`, `Graph`, `Sheet`, `Waves`, `DVisualiserInfo` |
| `dframework-dvisualiser`, `dframework-dvisualiser-fx` | DVisualiser for Swing and for JavaFX, each its own application, with the same graphs. | `EquationsView`, `FourierView`, `FxEquationsView`, `FxFourierView`, `DVisualiserApp`, `DVisualiserFx` |
| `dframework-dvisualiser-web` | DVisualiser for the web: a server for this computer only, on the same engine, that serves the browser version in `web/dvisualiser/`. | `DVisualiserWeb`, `GraphApi` |
| `dframework-dpaint-core` | DPaint's engine: opens and saves pictures, layers and animations, draws, writes, fills, recolours, filters, turns, copies, pastes, crops, scales and undoes. No Swing or JavaFX, so that the web version uses it too. | `Studio`, `Picture`, `PictureFile`, `Gif`, `OpenRaster`, `Document`, `Clip`, `Recent`, `Turn`, `Tool`, `Help`, `DPaintInfo` |
| `dframework-dpaint`, `dframework-dpaint-fx` | DPaint for Swing and for JavaFX, each its own application, painting with the same engine. | `PaintView`, `FxPaintView`, `DPaintApp`, `DPaintFx` |
| `dframework-dpaint-web` | DPaint for the web: a server for this computer only, on the same engine, that serves the browser version in `web/dpaint/`. | `DPaintWeb`, `PaintApi` |
| `dframework-office-core` | Office's engine. DVerba's part: a document, undo, find and replace, plain and rich text files, and PDF. DNumeri's part: sheets, formulas, undo, and OpenDocument and CSV files. No Swing, JavaFX or browser code. | `Doc`, `Editor`, `Desk`, `PageLayout`, `DocFile`, `PdfFile`; `Book`, `Workbook`, `Formula`, `Functions`, `BookFile` |
| `dframework-office`, `dframework-office-fx` | Office for Swing and for JavaFX, each its own application, with DVerba, the word processor, and DNumeri, the spreadsheet. | `VerbaView`, `FxVerbaView`, `NumeriView`, `FxNumeriView`, `OfficeApp`, `OfficeFx` |
| `dframework-office-web` | Office for a browser: a server that keeps the documents and workbooks, works them out with the same engine, and says what to draw. | `OfficeWeb`, `VerbaApi`, `NumeriApi`, `Drawn` |
| `dframework-builder-core` | Cartridge Builder's engine: a built Cartridge's design (widgets, connectors, buttons' actions), its JSON file, the checks on it, `{name}`s filled in safely, and its connectors run through Connectors Demo's engine. | `CartridgeDesign`, `WidgetKind`, `ConnectorKind`, `DesignFile`, `DesignCheck`, `DesignDraft`, `DesignStore`, `Template`, `CartridgeEngine`, `Examples` |
| `dframework-builder` | Cartridge Builder for Swing: the palette, the page with drag and drop, the property sheets, and Try it; and the Cartridges saved in it, on the Outlook bar. | `CartridgeBuilderPlugin`, `BuilderView`, `CartridgeView`, `PageTransfer`, `BuiltCartridges`, `BuiltCartridgePlugin` |
| `dframework-builder-fx` | Cartridge Builder for JavaFX: the same screens, engine and files, and the Cartridges saved in either builder on the JavaFX Outlook bar, through an `FxPluginSource`. | `CartridgeBuilderPlugin`, `BuilderView`, `CartridgeView`, `PropertySheet`, `BuiltCartridges`, `BuiltCartridgePlugin` |
| `dframework-ai` | The `AiAssistant` behind Explain with AI, optional, found at run time by Swing and JavaFX apps alike: through OpenRouter when `OPENROUTER_API_KEY` is set, otherwise Claude with `ANTHROPIC_API_KEY`, each with a Model dropdown. | `AutoAssistant`, `OpenRouterAssistant`, `ClaudeAssistant` |
| `buildSrc` | The shared build logic (the convention plugin). | `dframework.java-conventions.gradle.kts` |

---

## 4. How an app is built on it

### A Swing app

From the README's quick start:

```java
ThemeManager.apply(DTheme.FLAT_LIGHT);

SwingUtilities.invokeLater(() -> DFrame.builder()
        .title("My App")
        .closeAction(CloseAction.CONFIRM_EXIT)   // asks "Are you sure?" first
        .content(new MyPanel())
        .size(800, 600)                          // omit to pack; centred either way
        .show());
```

The Swing Master Studio does the same, with a few extras ([dframework-demo/src/main/java/com/dframework/demo/DemoApp.java](https://github.com/dalixinc/dframework/blob/main/dframework-demo/src/main/java/com/dframework/demo/DemoApp.java)):

```java
DFrame frame = DFrame.builder()
        .title("Master Studio")
        .icon(ICONS + "alien10.gif")
        .closeAction(CloseAction.CONFIRM_EXIT)
        .lafDecorated(true)
        .content(root)
        .size(1000, 640)
        .rememberBounds("dframework.demo.main")
        .build();
DCommandPalette palette = DCommandPalette.install(frame).addOutlookBar(nav);
```

The layout is an Outlook bar on the left, a breadcrumb trail above the screens, and the screens in a `CardLayout`.

### A JavaFX app

A JavaFX app extends `javafx.application.Application`. JavaFX calls its `start(Stage)` method on the JavaFX Application Thread. The JavaFX Master Studio ([dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java](https://github.com/dalixinc/dframework/blob/main/dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java)):

```java
@Override
public void start(Stage ignored) {
    FxThemeManager.apply(theme);          // must be on the JavaFX thread

    BorderPane root = new BorderPane();
    StackPane screens = new StackPane();
    DBreadcrumbBar crumbs = new DBreadcrumbBar();
    DOutlookBar nav = navigation(screens, crumbs);
    root.setTop(menus(nav));
    root.setLeft(nav);
    root.setCenter(new BorderPane(screens, crumbs, null, null, null));
    root.setBottom(statusBar());

    DStage stage = DStage.builder()
            .title("Master Studio for JavaFX")
            .icon(DFramework.appIcon())   // shared with the Swing library
            .content(root)
            .size(820, 560)
            .closeAction(CloseAction.CONFIRM_EXIT)
            .rememberBounds("fxdemo.main")
            .show();

    DCommandPalette.install(stage)
            .addOutlookBar(nav)
            .addPluginHost(host);
}
```

The layout deliberately mirrors the Swing Master Studio: an Outlook bar on the left, a "DFramework › group › screen" trail above the screens, and the screens stacked in a `StackPane` (JavaFX's equivalent of Swing's `CardLayout`). Double-clicking a call in the Calls screen opens its details with a crumb of its own.

### Using it from another project

DFramework isn't on Maven Central. You publish `dframework-core` and `dframework-swing` to your local Maven repository (command in [section 2](#2-how-its-built)) and depend on `com.dframework:dframework-swing` from `mavenLocal()`. The User Guide's "Use it in your own project" shows the Gradle and Maven snippets. The JavaFX library has no publishing set up yet: only the core and Swing modules apply `maven-publish`.

---

## 5. The plugin system

A plugin is a self-contained mini-application that a host finds and displays, "in the spirit of an ActiveX control" (the manual's words).

**How plugins are found: `ServiceLoader`.** This is the JDK's standard plugin mechanism.
- On the **classpath** (Swing), a plugin jar lists its class in a file under `META-INF/services/`. In this repository:
  - `dframework-dig/src/main/resources/META-INF/services/com.dframework.swing.plugin.DPlugin`
  - and the same file in `dframework-git`, `dframework-time`, `dframework-apps`, `dframework-serve`, `dframework-ports`, `dframework-certs`, `dframework-os` and `dframework-sig`
- On the **module path** (JavaFX), the plugin's `module-info.java` declares it with `provides`. For example, [dframework-dig-fx/src/main/java/module-info.java](https://github.com/dalixinc/dframework/blob/main/dframework-dig-fx/src/main/java/module-info.java):

```java
module com.dframework.dig.fx {
    requires com.dframework.fx;
    requires com.dframework.dig;
    requires atlantafx.base;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.dig.fx.DigPlugin;
}
```

The host declares `uses com.dframework.fx.plugin.FxPlugin;` in its own `module-info.java`. Under the Java module system only a module that declares `uses` may load a service, which is why core's `PluginEnvironment` takes the `ServiceLoader` from the caller.

**One plugin API, two toolkits.** Everything about a plugin except its view lives in core, in `com.dframework.core.plugin`:
- `Plugin`: identity (`id`, `name`, `description`, `category`, `iconUrl`, and `iconId`, which names one of Erin's icons) and lifecycle (`onShow`, `onHide`, `dispose`).
- Swing's `DPlugin` and JavaFX's `FxPlugin` each extend `Plugin` and add only `createView` for their toolkit (`JComponent` in Swing, `Node` in JavaFX).
- `PluginRuntime` runs the lifecycle for both toolkits: the view is created only when the plugin is first shown, a plugin that fails is contained in its own pane, and disposal happens once.
- `PluginServices` is what the host gives a plugin: audit log, settings, the AI assistant, `addCommand` for the palette, and `canOpen`/`open` to bring another plugin forward with a request (a map of strings it answers in `onRequest`). Port Watch uses it to show a process's app in App Manager, without depending on App Manager's code.
- A plugin offered in both toolkits uses **the same id** in its Swing and JavaFX classes, so the two share saved settings and audit records. DNS Dig does this with the id `com.dframework.dig`.

A JavaFX plugin, from the User Guide:

```java
public final class HelloFxPlugin implements FxPlugin {
    public String id()   { return "com.example.hello"; }   // the Swing version's id: shared settings and audit
    public String name() { return "Hello"; }

    public Node createView(FxPluginContext context) {
        Button wave = new Button("Wave");
        wave.setOnAction(e -> context.audit("wave", Map.of("times", 1)));
        context.addCommand("Hello", "Wave", wave::fire);
        return wave;
    }
}
```

### The plugins that exist

| Plugin | Swing | JavaFX | Notes |
|---|---|---|---|
| **DNS Dig** | `dframework-dig` | `dframework-dig-fx` | Runs `dig` lookups and shows exactly what runs ("Under the hood"), with history and optional "Explain with AI". |
| **Git Browser** | `dframework-git` | `dframework-git-fx` | Read-only by design: a fixed menu of commands, a commit graph, an object inspector. |
| **Time in Java** | `dframework-time` | `dframework-time-fx` | A talk in a plugin; 17 lessons, examples compiled and run live. |
| **App Manager** | `dframework-apps` | `dframework-apps-fx` | Quit, force quit, restart, reset or restore a misbehaving app, and restart the services behind sound and the clipboard. Linux and Windows. |
| **D Server** | `dframework-serve` | `dframework-serve-fx` | Serves a folder over HTTP and lists each request live, with the equivalent `jwebserver` command. Local only unless shared on the network; hidden files stay private. |
| **Port Watch** | `dframework-ports` | `dframework-ports-fx` | Every port a program is listening on, who can reach it, and the connections it has, from `ss` (Linux) or PowerShell (Windows). **Show in App Manager** selects the app that owns it. Read-only. |
| **Certificate Inspector** | `dframework-certs` | `dframework-certs-fx` | A server's whole TLS chain: who each certificate is for, who signed it, when it expires, and the trusted root it leads to. Checks it as an HTTPS client would, says what's wrong in words, and shows the `openssl s_client` command for the same chain. DFramework Web has it too: certificates pasted or chosen, read in the browser, and a server's chain in Local mode. |
| **OS Commander** | `dframework-os` | `dframework-os-fx` | What's in this computer, and 89 read-only operations (48 Linux, 31 Windows, 10 macOS) in plain words, with the command behind each. History with replay, settings, safety levels, and operations of your own, confirmed before their first run. All but the Arch and winget ones have run for real on GitHub's computers; still to be tried on a real Windows desktop and on Arch. |

| **Signature Manager** | `dframework-sig` | `dframework-sig-fx` | Checks a download's hash (SHA-256 and ten others, MD5 marked weak and deprecated), pasted or from a checksum file, or its GPG signature with the gpg on the computer: against the keyring, or the publisher's key file in a temporary keyring that's deleted afterwards. Lists the keyring's keys, a key for public and a padlock for private. Never changes the keyring. DFramework Web has it too: hash and GPG signature checks in the browser, and the keyring's list in Local mode. |
| **Connectors Demo** | `dframework-connectors` | `dframework-connectors-fx` | Two connectors to try: SQL on a sample bookshop in SQLite (or a MySQL or PostgreSQL server), read-only unless Allow changes is on, and REST on a sample API that runs on 127.0.0.1 only. The password is never saved, shown or recorded. |
| **Substack RSS reader** | `dframework-substack` | `dframework-substack-fx` | The public RSS feeds of the Substack publications the reader adds by address, with no sign-in: show or hide each, filter the posts by a word or part of one, and read a post as plain text, with notes for a paid post cut short and for comments, which aren't in the feed. The Substack Viewer with sign-in is parked. |

| **Control-M Knowledge**, **Java Knowledge**, **Security Knowledge** | `dframework-kb` | `dframework-kb-fx` | The Knowledge Base, its own group on the Outlook bar: Una's Control-M, Java history and security history articles from `dalixinc/image7-knowledge-base`, copied in, each with a contents list. |
| **Special Relativity** | `dframework-relativity` | `dframework-relativity-fx` | The first of the Tutorials, its own group on the Outlook bar: type a speed below the speed of light, and see a moving rocket shorten and a moving clock slow down, with the Lorentz factor and graphs of each against speed, and How it works: the background and its equations. Live in DFramework Web too |
| **Escape Velocity** | `dframework-escape` | `dframework-escape-fx` | The second of the Tutorials: choose Earth, the Moon or Mars and the speed a rocket has when its engines stop, and see its escape velocity, whether the rocket falls back or keeps going away, its path and a graph of its height against time; How it works explains why, and works the formula for the planet chosen. In DFramework Web too |
| **Spring and Spring Boot** | `dframework-spring` | `dframework-spring-fx` | The third of the Tutorials: step through four pictures, a web request moving through Spring and back, what Spring Boot adds, and Spring Cloud Data Flow's streams and tasks, with the parts at work lit up and the code that does it; each part keeps its place, and How it works explains Spring, Spring Boot and Data Flow and marks where you are. In DFramework Web too |
| **Orbits** | `dframework-orbits` | `dframework-orbits-fx` | The fourth of the Tutorials: choose Earth, the Moon or Mars, a height and the sideways speed when the engines stop, and see the path: falling back, a circle, an ellipse, a parabola or a hyperbola, with circular orbital speed and escape velocity at that height, a graph of height against time, and How it works |
| **General Relativity** | `dframework-gravity` | `dframework-gravity-fx` | The fifth of the Tutorials: gravity as curved spacetime, in four parts that keep their place: a ball dropped in a lift on Earth or sped up by a rocket; a grid dipped by the Moon, Earth, Jupiter or the Sun; starlight bent past the Sun, 1.75 seconds of arc at its edge; and a clock higher up running faster, 45.7 microseconds a day at satellite navigation's height; and How it works |
| **How a Processor Works** | `dframework-processor` | `dframework-processor-fx` | The sixth of the Tutorials: a small processor carrying out a short program, which works out 6 + 4 and 9 − 2, one instruction at a time through fetch, decode and execute, then the program counter moving on; the whole program or one instruction, each keeping its step, with the parts at work lit and arrows for what moves; and How it works |
| **Sets and Numbers** | `dframework-sets` | `dframework-sets-fx` | The first lesson of the Learning System, mathematics from the start: what a set is, with fruit to drag in and out, and Venn diagrams, with a name for any way to colour two rings or three; counting numbers, zero and negatives as walks on a line; fractions, with another always between any two, and decimals that stop or repeat; the hunt for √2; equations, and the numbers that never solve one; complex numbers that turn when they're multiplied; and which endless sets can be listed; a map of the number sets, to put numbers on; ideas to go through in order; and exercises at three levels, with a hint and then the reason. |
| **Adding to Towers** | `dframework-towers` | `dframework-towers-fx` | The second lesson of the Learning System. Six parts: adding, as sets put together, steps along a line and groups with brackets; multiplying, as rows of dots that can be turned round and cut; multiplying fractions, as part of a part, and negative numbers, as turning round; powers, as dots copied again and again; tetration, as towers worked out from the top, with every digit of five 2s; and the ladder of all of them, in Knuth's arrows. *Same idea elsewhere* goes to the same ideas in Sets and Numbers and back. |
| **Tracker Three** | `dframework-tracker` | `dframework-tracker-fx` | Nineteen Cartridges, one per screen of Tracker Two's call tracker, in their own App Deck and their own application: Log Call, Open Call, My Calls, Time Sheet, seven reports, and the Admin screens. Each user sees what their access level allows. `dframework-tracker-web` shows the same screens in a browser |
| **DScribbler** | `dframework-dscribbler` | `dframework-dscribbler-fx` | A note program in its own App Deck and its own application: notebooks, sections and pages of plain text and pasted pictures on one screen, saved as you type, with search. In a browser too, on the same notes |
| **DVisualiser** | `dframework-dvisualiser` | `dframework-dvisualiser-fx` | Graphs in its own App Deck and its own application. Fourier: sine waves added together into a square, sawtooth or triangle wave. Equations: several equations on one graph, each in its own colour, with a box for each letter's value and the ranges of x and y typed or chosen. In a browser too |
| **DPaint** | `dframework-dpaint` | `dframework-dpaint-fx` | A paint program in its own App Deck and its own application: open a PNG, JPEG, GIF or ORA or start a blank picture, draw with a pencil, eraser, lines, rectangles and ellipses, write, work in layers, select and move, fill, recolour, filter, copy and paste, rotate and flip, pick a colour, crop, scale, zoom, undo and redo. It can export itself as one zip. Drop a file on it to open it. Animated GIFs play, and stay animated. In a browser too |
| **Office** | `dframework-office` | `dframework-office-fx` | A small office suite in its own App Deck and its own application. For now it has **DVerba**, a word processor: headings, fonts, colours, lists, links, pictures and page setup, several documents in tabs, find and replace, printing, plain and rich text files, and PDFs; and **DNumeri**, a spreadsheet: formulas, several sheets, formats, sorting, and OpenDocument, CSV and PDF files. It can export itself as one zip. In a browser too |
| **Cartridge Builder** | `dframework-builder` | `dframework-builder-fx` | Its own group, *Build*, on the Outlook bar: drag DFramework's widgets onto a page, wire buttons to SQL and REST connectors, try it, and save it as a JSON file in `~/.dframework/cartridges`, which puts it on the bar in its own group, with its own icon. Two examples, Book Finder and Book API. |

All of them share their engine (a `*-core` module), settings and audit history between the two toolkits. All but Substack RSS reader and the Knowledge Base have "Under the hood", and all but Signature Manager, Connectors Demo, Substack RSS reader and the Knowledge Base have "Explain with AI", which their briefs left out.

The AI assistant (`dframework-ai`) is also found through `ServiceLoader`, using `META-INF/services/com.dframework.core.ai.AiAssistant`, which names `AutoAssistant`. It chooses OpenRouter or Claude when the application starts.

---

## 6. The Swing library's component catalogue

All paths are under `dframework-swing/src/main/java/com/dframework/swing/`.

| Component | File | What it does |
|---|---|---|
| `DFrame` | `DFrame.java` | A `JFrame` with better defaults: fluent builder, application icon, configurable close action (optionally confirmed), window-state control, centring, remembered position, themed title bars (`lafDecorated`). |
| `WindowMemory`, `WindowState` | `WindowMemory.java`, `WindowState.java` | Remembers a window's position, size and maximised state between runs (Java `Preferences`); the window states a `DFrame` can take. |
| `DTheme`, `ThemeManager` | `theme/` | Installs FlatLaf themes, the JDK look and feels and Kunststoff, and keeps every open window in step. |
| `ConfirmCloser` | `close/ConfirmCloser.java` | Asks "are you sure?" before closing, for both the close button and a menu item. |
| `MessageIcons` | `dialog/MessageIcons.java` | Puts DFramework's classic spinning road-sign icons, or Erin's flat Spectrum icons, on every `JOptionPane`. |
| `DTextField` | `field/DTextField.java` | A text field with input filtering, live validation, paste tidying and a focus highlight. |
| `FocusHighlighter` | `field/FocusHighlighter.java` | Brings the focus highlight to any component. |
| `DSearchField` | `field/DSearchField.java` | A search box with magnifier, clear button, Esc to clear, and debounced callbacks. |
| `DTable`, `DTablePanel` | `table/` | A ready-to-use `JTable`: sorting, striped rows, empty message, live filter with highlighted matches; the panel adds a search box and row count. |
| `DOutlookBar` | `nav/DOutlookBar.java` | Outlook-style navigation bar (rebuilt from the 2007 design, after Tracker 2). |
| `DBreadcrumbBar` | `nav/DBreadcrumbBar.java` | A breadcrumb trail such as Home › Reports › Customers, folding middle crumbs into "…" when narrow. |
| `DCommandPalette` | `command/DCommandPalette.java` | Ctrl+Shift+P or F1 opens a searchable list of everything the app can do, with fuzzy matching. |
| `DToast` | `notify/DToast.java` | Non-blocking notifications that slide into a corner and fade. |
| `DToggleSwitch` | `button/DToggleSwitch.java` | An animated on/off switch (a `JToggleButton`). |
| `DBusyPanel` | `busy/DBusyPanel.java` | A busy overlay (dimmed, spinner or progress ring) over one component while work runs in the background. |
| `DCollapsiblePane` | `panel/DCollapsiblePane.java` | A titled section that folds away and remembers whether it was open; `splitBelow` puts it under content in a draggable split. |
| `DCommitGraph` | `graph/DCommitGraph.java` | A commit history drawn as a graph with coloured lanes and badges. |
| `DPlugin`, `DPluginHost`, `DPluginPane`, `PluginContext` | `plugin/` | The Swing side of the plugin system. |
| `DCommandPane` | `exec/DCommandPane.java` | The "Under the hood" view: the exact command, a Copy button, and this session's history from the audit log. |
| `DExplainPane` | `ai/DExplainPane.java` | An assistant's explanation of a result, streamed in, with exactly what was sent shown beneath. |
| `DResources` | `util/DResources.java` | Classpath loading of icons and localised messages. |
| `SwingIcons` | `util/SwingIcons.java` | Erin's Spectrum Jewels and flat Spectrum Collection by id, light or dark to suit the theme, sharp on HiDPI screens; follows the application's icon set (Jewels, Spectrum or Classic). |

In core (shared): `AuditLog` keeps an append-only record, one JSON object (a common text format for data) per line, in `~/.dframework/audit.log`.

---

## 7. The JavaFX port

### The roadmap (Technical Manual, section 10)

| Step | Plan | State |
|---|---|---|
| 0 | **Spike:** `dframework-fx` with `DStage`, live themes and `DTextField`, and a modular demo | Done, October 2026 |
| 1 | **`dframework-core`:** toolkit-neutral module with a `module-info` | Done, October 2026. One item waits: the preferences logic in `WindowMemory` is still in Swing. |
| 2 | **Foundations:** `DStage`, theme manager, `DTextField`, toasts, a DFramework `DToggleSwitch` for JavaFX, busy overlays, collapsible sections | **Done, 10 December** (toggle switch PR #10, `DBusyPane` PR #16, `DCollapsiblePane` PR #17) |
| 3 | **Navigation and tables:** Outlook bar, breadcrumbs, command palette, `DTableView` | **Done, 9 December** (PRs #2 to #6) |
| 4 | **Shared plugin API and JavaFX plugin host; then the plugins** | **Done, 10 December.** All four plugins run in both toolkits: DNS Dig (PR #1), Git Browser (#8), Time in Java (#9) and App Manager (#11 to #14). |
| 5 | **A JavaFX showcase** like the Swing one, and docs | Mostly done. The JavaFX Master Studio has the Outlook bar, breadcrumbs, palette, icon sets and every plugin, but only two screens of its own (Fields and Calls). The Swing Master Studio has five, plus its Tracker 2 and Admin groups. |

### Swing-to-JavaFX table

| Swing | JavaFX | State |
|---|---|---|
| `DFrame` (`JFrame`) | `DStage` (`Stage`) | Done |
| `WindowMemory` | Remembered bounds built into `DStage` | Done; the shared preferences logic isn't in core yet |
| `DTheme` / `ThemeManager` (FlatLaf) | `FxTheme` / `FxThemeManager` (AtlantaFX, Modena, Caspian) | Done |
| `DTextField` | `DTextField` (JavaFX `TextFormatter`) | Done |
| `FocusHighlighter` | No separate helper; the JavaFX `DTextField` has its own focus highlight | Missing as a general helper |
| `DToast` | `DToast` | Done, but always bottom-right |
| `DTable` / `DTablePanel` / `DSearchField` | `DTableView` / `DTablePane` / `DSearchField` | Done |
| `DCommandPalette`, `Command` | `DCommandPalette`, `Command` | Done |
| `DOutlookBar` | `DOutlookBar` | Done |
| `DBreadcrumbBar` | `DBreadcrumbBar` | Done |
| `DToggleSwitch` | `DToggleSwitch` | Done; replaced AtlantaFX's switch everywhere |
| `DBusyPanel` | `DBusyPane` | Done |
| `DCollapsiblePane` | `DCollapsiblePane` (a `TitledPane`), with `Splits.detailsBelow` | Done |
| `DCommitGraph` | `DCommitGraph` | Done |
| `SwingIcons` | `FxIcons` | Done |
| `DPlugin` / `DPluginHost` / `DPluginPane` / `PluginContext` | `FxPlugin` / `FxPluginHost` / `FxPluginPane` / `FxPluginContext` | Done |
| `DCommandPane` / `DExplainPane` | `FxCommandPane` / `FxExplainPane` | Done |
| `MessageIcons` | none (JavaFX dialogs are `Alert`s) | Missing |
| `ConfirmCloser` (standalone) | `DStage` has its own confirm dialog (`Alert`) | Built into `DStage` |

### Shared logic moved into core

As each JavaFX component was written, Claudelet moved the part that doesn't draw anything into core, so Swing and JavaFX use one copy of the logic:

| Core class | Shared by | Moved in |
|---|---|---|
| `Validator`, `InputFilter`, `PasteCleaners`, `CloseAction`, `FuzzyMatcher`, `TableFilter`, `AuditLog`, `CommandRunner`, `CommandLines`, `AiAssistant` API, `CommitGraph` | Swing and JavaFX | October 2026 (step 1) |
| `Plugin`, `PluginServices`, `PluginRuntime`, `PluginEnvironment` | Swing and JavaFX plugin hosts | 7 Dec |
| `TableFilter.highlights`, `CommandSearch`, `BreadcrumbFolding` | Swing and JavaFX tables, palettes and breadcrumbs | PRs #2, #3 and #5 |
| The four plugin engines (`*-core` modules) | Each plugin's Swing and JavaFX views | 9 and 10 Dec |
| `DIcons`, `IconSet` and the icon packs | `SwingIcons` and `FxIcons` | PR #18 |

---

## 8. Tests

- **Framework:** JUnit 6.1.3 (Jupiter) with AssertJ 3.27.7, run by Gradle (`useJUnitPlatform`).
- **No TestFX.** JavaFX tests start JavaFX themselves with `Platform.startup` and run their checks on the JavaFX thread, through the helper [`dframework-fx/src/test/java/com/dframework/fx/FxToolkit.java`](https://github.com/dalixinc/dframework/blob/main/dframework-fx/src/test/java/com/dframework/fx/FxToolkit.java). Without a display they skip themselves.
- **Headless first:** most component tests need no display.
- **Seams instead of robots:** tests inject stand-ins (a `ConfirmCloser.Prompt` instead of a real dialog, `echo` and `sleep` instead of dig, a local fake server instead of Claude, a temporary git repository built by the test).

### Results (1 Jan 2027, `main` after #143, with parts 4 to 6 of Adding to Towers)

**2576 tests, no failures, two skipped** (2568 before parts 4 to 6 of Adding to Towers, 2537 before Adding to Towers, 2521 before parts 5 to 8 of Sets and Numbers, 2472 before Sets and Numbers, 2438 before recovery copies in Office, 2432 before the fix to saving in Office, 2411 before DNumeri's web version, 2410 before the margins were fixed, 2347 before DNumeri's screens, 2111 before DNumeri's engine, 2085 before Office's web version, 2083 before the Mac fixes, 2026 before Office's screens, 2024 before Tracker Three's faster first start, 1976 before DVerba's engine, 1943 before hosted mode, 1912 before the optional login, 1906 before export inside the other three App Decks, 1882 before help in every App Deck, 1859 before Master Studio's Export buttons, 1842 before DPaint's export, 1836 before DPaint's help, 1818 before DPaint's effects, 1800 before DPaint's better drawing, 1785 before DPaint's own animations, 1758 before DPaint's copying, turning and the rest of stage 1, 1748 before the other File menus, 1744 before DPaint's File menu, 1711 before DPaint's layers, 1656 before DPaint, 1645 before DVisualiser's Fourier screen, 1632 before DVisualiser's web version, 1546 before DVisualiser, 1544 before Kunststoff in the App Decks, 1536 before DScribbler's web version, 1520 before pictures in DScribbler, 1499 before DScribbler, 1496 with the choice of Claude model, 1489 with Time Sheet lines that open their call, 1487 with Tracker Three's web version, 1470 with Tracker Three for the desktop, 1423 before it; Quartus counted 387 on 9 Dec; 598 on 13 Dec, before the icon gallery and OS Commander; 872 on 20 Dec, then 893 with Export App Deck, 956 with Signature Manager, 969 with DFramework Web's Local mode, and 1009 with Connectors Demo, 1020 on 22 Dec, then 1070 with the sample API's new requests and Substack RSS reader, then 1097 with OpenRouter, 1103 with the REST API tab's Clear request and Clear all, 1123 with the right-click menu, 1148 with the Knowledge Base, 1152 with Security Knowledge's article, 1156 with Control-M Knowledge, 1193 with Cartridge Builder, 1207 with built Cartridges on the Outlook bar, 1213 with built Cartridges in App Decks, 1246 with Special Relativity and its How it works, 1247 with the stale-build warning watching its background, 1266 with Cartridge Builder for JavaFX, 1297 with Escape Velocity, 1329 with Spring and Spring Boot, 1362 with Orbits, 1389 with General Relativity, and 1423 with How a Processor Works). Two skip themselves off Windows and off a full Linux desktop's operations. A third is skipped when port 8100 is busy, as when a Master Studio is serving DFramework Web; here it was free, so that one ran. Signature Manager's real-gpg tests skip themselves where gpg isn't installed; here none did. Connectors Demo's tests need no database server and no internet, Substack RSS reader's read saved, made-up sample feeds instead of the web, and the Knowledge Base's read the article copied into DFramework. DFramework Web has 451 more, run by `npm test` in `web/`.

| Module | Tests |
|---|---|
| `dframework-swing` | 197 |
| `dframework-core` | 213 |
| `dframework-fx` | 125 |
| `dframework-os-core` | 114 |
| `dframework-dvisualiser-core` | 90 |
| `dframework-time-core` | 50 |
| `dframework-sig-core` | 48 |
| `dframework-builder-core` | 35 |
| `dframework-apps-core` | 34 |
| `dframework-tracker-core` | 37 |
| `dframework-git-core` | 33 |
| `dframework-fx-demo` | 35 |
| `dframework-connectors-core` | 28 |
| `dframework-dig-core` | 27 |
| `dframework-demo` | 51 |
| `dframework-serve-core` | 25 |
| `dframework-ai` | 30 |
| `dframework-processor-core` | 22 |
| `dframework-dscribbler-core` | 22 |
| `dframework-substack-core` | 21 |
| `dframework-kb-core` | 21 |
| `dframework-orbits-core`, `dframework-relativity-core`, `dframework-spring-core` | 19 each |
| `dframework-sets-core` | 48 |
| `dframework-towers-core` | 25 |
| `dframework-certs-core` | 18 |
| `dframework-connectors-fx`, `dframework-escape-core` | 17 each |
| `dframework-connectors`, `dframework-gravity-core`, `dframework-os`, `dframework-os-fx` | 16 each |
| `dframework-ports-core` | 14 |
| `dframework-dpaint`, `dframework-dpaint-fx` | 28 each |
| `dframework-tracker-web` | 24 |
| `dframework-builder-fx`, `dframework-web-api` | 13 each |
| `dframework-builder` | 12 |
| `dframework-dscribbler`, `dframework-dvisualiser`, `dframework-dvisualiser-fx` | 12 each |
| `dframework-substack-fx` | 11 |
| `dframework-tracker` | 12 |
| `dframework-substack` | 10 |
| `dframework-dpaint-web` | 28 |
| `dframework-dpaint-core` | 105 |
| `dframework-office-core` | 404 |
| `dframework-office-web` | 32 |
| `dframework-office`, `dframework-office-fx` | 26 each |
| `dframework-orbits` | 9 |
| `dframework-dscribbler-fx` | 9 |
| `dframework-dscribbler-web` | 19 |
| `dframework-escape`, `dframework-kb`, `dframework-ports`, `dframework-ports-fx`, `dframework-sig`, `dframework-learning` | 8 each |
| `dframework-dvisualiser-web` | 17 |
| `dframework-tracker-fx` | 9 |
| `dframework-gravity`, `dframework-kb-fx`, `dframework-learning-core`, `dframework-learning-fx`, `dframework-processor`, `dframework-relativity`, `dframework-relativity-fx`, `dframework-sig-fx`, `dframework-spring` | 7 each |
| `dframework-certs`, `dframework-git-fx`, `dframework-time-fx` | 6 each |
| `dframework-certs-fx`, `dframework-escape-fx`, `dframework-orbits-fx`, `dframework-processor-fx`, `dframework-serve`, `dframework-spring-fx` | 5 each |
| `dframework-dig-fx`, `dframework-gravity-fx`, `dframework-serve-fx` | 4 each |
| `dframework-apps`, `dframework-apps-fx`, `dframework-dig`, `dframework-host`, `dframework-sets`, `dframework-sets-fx`, `dframework-towers`, `dframework-towers-fx` | 2 each |

`dframework-demo`'s include compiling every Java example in the User Guide and loading its sample operation file. Its and `dframework-fx-demo`'s `AppDeckExportTest`s make real exports of every kind and start them. Their `DeckExportTest`s do the same for every App Deck that runs on its own, and `DeckStandardTest` checks each against the standard.

The plugins' tests now live mostly with their engines, in the `*-core` modules. The Swing views of the Git Browser and Time in Java have none of their own.

### How to run them

```sh
./gradlew build                 # everything: compile, tests, javadoc
./gradlew test                  # tests only
./gradlew :dframework-fx:test   # one module
```

Results are written as XML under each module's `build/test-results/test/`. For the display-dependent tests on a machine with no screen, run under a virtual display: `xvfb-run -a ./gradlew build`.

---

## 9. Branches and pull requests

**The work up to #136 is merged:** OS Commander (#27), the checks on GitHub (#28), OS Commander's safety levels (#33), applets (#35), the Plugin Manager (#36), icon colours for applets (#37), the release workflow (#38), Master Studio downloads for releases (#39), the Meta Creator (#40) DFramework Web, the React starter in `web/` (#41), the Master Studios' Web group to open it (#42), its check on GitHub (#43), its docs (#44) and DNS Dig in DFramework Web, with Online and Local dig (#45), version 4.3.0 (#46), the stale-build warning and Node versions (#47), Export App Deck (#48), the flaky App Manager test (#49), DFramework Web on Node 22, 24 and 26 with Dependabot watching `web/` (#50), Signature Manager (#51), two more flaky tests (#52), and Signature Manager and Certificate Inspector live in DFramework Web, with Local and In-browser, as 4.4.0 (#54), Connectors Demo as 4.4.1 (#55), its Clear buttons with the Signature Manager export fix as 4.4.2 (#56), FlatLaf 3.8 and Anthropic Java SDK 3.18.0 as 4.4.3 (#57), Connectors Demo's REST API Clear beside Send as 4.4.4 (#58), the sample API's genre query and accepted POST as 4.4.5 (#59), Substack RSS reader as 4.4.6 (#60), Explain with AI through OpenRouter as 4.4.7 (#61), Connectors Demo's Clear request and Clear all as 4.4.8 (#62), the right-click menu as 4.4.9 (#63), the training deck as 4.4.10 (#64), and the Knowledge Base as 4.4.11 (#65), Security Knowledge's article as 4.4.12 (#66), and Control-M Knowledge as 4.4.13 (#67), this page brought up to date as 4.4.14 (#68), Cartridge Builder as 4.4.15 (#69), built Cartridges on the Outlook bar as 4.4.16 (#70), built Cartridges in App Decks as 4.4.17 (#71), Special Relativity as 4.4.18 (#72), Cartridge Builder for JavaFX as 4.4.19 (#73), Escape Velocity as 4.4.20 (#74) and Spring and Spring Boot as 4.4.21 (#75), Orbits as 4.4.22 (#76), General Relativity as 4.4.23 (#77), How a Processor Works as 4.4.24 (#78), Tracker Three as 4.4.25 (#79), Time Sheet lines that open their call and a login that shows on Windows as 4.4.26 (#80), a choice of Claude model for Explain with AI and a JavaFX Master Studio that starts again as 4.4.27 (#81), a menu of things to ask the AI in Certificate Inspector as 4.4.28 (#82), this page brought up to date as 4.4.29 (#83), the two demos renamed Master Studio as 4.4.30 (#84), DScribbler as 4.4.31 (#85, with the version set in #86), pictures in DScribbler as 4.4.32 (#87), DScribbler for the web as 4.4.33 (#88, with the version set in #89), Kunststoff in every Swing App Deck with the **Dark** switch in the web ones as 4.4.34 (#90), DVisualiser as 4.4.35 (#91), its web version with the range of y as 4.4.36 (#92), and its Fourier screen as 4.4.37 (#94; #93 was the same work, merged into the wrong branch; the version was set in #95), DPaint as 4.4.38 (#96), and its layers, text, moving, filters, recolouring and animated GIFs as 4.4.39 (#97, with the version set in #98), and Master Studio's `run` task working with Gradle's configuration cache as 4.4.40 (#99, with the version and a check on GitHub for it in #100), New, Open, Save and Save As on DPaint's File menu as 4.4.41 (#101, with the version set in #102), File menus for DScribbler and DVisualiser as 4.4.42 (#103), stage 1 of DPaint's enhancements as 4.4.43 (#104, which sets both versions), stage 2 as 4.4.44 (#105, with the version set in #106), stage 3 as 4.4.45 (#110, with the version set in #111), stage 4 as 4.4.46 (#112, with the version set in #113), DPaint's online help as 4.4.47 (#114, with the version set in #115), its Admin group and export as 4.4.48 (#116, with the version set in #117), Export… for every App Deck with the standard (#118), online help in Tracker Three, DScribbler and DVisualiser as 4.4.49 (#119), the export inside them as 4.4.50 (#120), a fix to a Windows test as 4.4.51 (#121), the optional login as 4.4.52 (#122), hosted mode as 4.4.53 (#123), DVerba's engine as 4.4.54 (#124), Tracker Three's faster first start as 4.4.55 (#125), Office and DVerba in Swing and JavaFX as 4.4.56 (#126), two fixes for the Mac as 4.4.57 (#127), Office in the manuals' overviews as 4.4.58 (#128), Office in a browser as 4.4.59 (#129), this page brought up to date as 4.4.60 (#130), DNumeri's engine as 4.4.61 (#131), DNumeri in Swing and JavaFX as 4.4.62 (#132), fixes for two tests that sometimes failed as 4.4.63 (#133), two fixes to DVerba's browser version as 4.4.64 (#134), DNumeri in a browser as 4.4.65 (#135), and fixes for two tests as 4.4.66 (#136), came after the table below. Dependabot also opens pull requests of its own, to update libraries. On 25 December every merged branch was deleted, on GitHub and on Dale's computer, along with Dependabot's closed one for the Anthropic Java SDK (#53, replaced by #57), so only `main` was left; a merged pull request still shows its commits, and its branch can be restored from it.

| Pull requests | What | How they reached `main` |
|---|---|---|
| #1 | DNS Dig for JavaFX, the shared plugin API | Directly |
| #2 to #5 | JavaFX table, palette, Outlook bar, breadcrumbs | Stacked; brought in by **#6** |
| #7 | This document, the JavaFX course plan and lesson 1 | Directly |
| #8 to #14 | Git Browser and Time in Java for JavaFX, the JavaFX toggle switch, App Manager (engine, Swing, JavaFX, Windows) | Stacked; brought in by **#15** |
| #16, #17, #18 | `DBusyPane`, `DCollapsiblePane`, Erin's icon packs | Each directly, one at a time |
| #19, #20, #21 | The D Server; this document's two 12 December updates | Each directly |
| #22 | Port Watch, and plugins opening one another (`open`/`onRequest`) | Directly |
| #23 | The Certificate Inspector, and version 4.1.0 | Directly |
| #24, #25, #26 | The "Under the hood" clean-up; Erin's Spectrum v2 icons; the icon gallery | Each directly |

**The stacked-PR lesson.** The 9 December edition of this document explained why the stacked branches wouldn't fast-forward onto `main`. It happened again with #8 to #14: merged bottom-up, each one landed on the branch below it, not on `main`, until #15 carried them all in. Since #16, each piece of work has been its own branch from `main` and its own pull request into `main`, merged before the next one starts. That's how the work will go from now on.

### The standing rule for App Decks

**Every App Deck that runs on its own can be exported in all three ways from its first version**: Condensed Web Zip, Self-Contained Native Zip and Condensed Desktop Zip, from Master Studio and from inside the App Deck itself. Dale's rule, 29 December. It also has Swing, JavaFX and browser versions, its own port, Help and About, a how-to in each zip, and nobody's own data, settings or keys in an export. The checklist is in the Technical Manual, [The standard for a new App Deck](TECHNICAL_MANUAL.md#the-standard-for-a-new-app-deck), and tests check every App Deck in the list. All five App Decks, Tracker Three, DScribbler, DVisualiser, DPaint and Office, meet it, Help included. **Each can ask for a login** (Dale's rule, 29 December): off at first when it runs locally, unless its own brief says it needs one, and always on when other computers can connect. Tracker Three always asks. An export carries the choice, and never any users or passwords. **Each has a hosted mode** (Dale's rule, 29 December), so that it can run on a cloud host from its first version: settings from the environment only, always a login, lasting storage for what it keeps, limits that say when they're reached, a health check, and a place in the container.

---

## 10. Risks and gotchas

| Area | What to watch |
|---|---|
| **JavaFX 21 pin** | AtlantaFX 2.1.0 was built against JavaFX 23, and Gradle's "highest version wins" rule quietly shipped JavaFX 23 in the first distribution. The convention plugin now forces every `org.openjfx` library to 21.0.12. **Apps outside this build must pin JavaFX 21 themselves.** A Gradle platform (bill of materials) module is the likely answer when publishing. AtlantaFX 3 needs Java 25, so it isn't an option on Java 21. |
| **Module path** | JavaFX only officially supports the module path. Core and the JavaFX modules are proper Java modules; the Swing library isn't. The JavaFX Master Studio runs with `--add-modules=ALL-MODULE-PATH`, because nothing `requires` the Anthropic SDK's automatic modules, and without the flag the Claude helper loads and then can't find the SDK's classes. |
| **Threading** | Swing's `ThemeManager.apply` moves itself onto the Swing event thread. JavaFX's `FxThemeManager.apply` **throws an error** if it isn't called on the JavaFX Application Thread ([`FxThemeManager.java`, line 28](https://github.com/dalixinc/dframework/blob/main/dframework-fx/src/main/java/com/dframework/fx/theme/FxThemeManager.java)). Elsewhere the JavaFX code uses `Platform.runLater` (toasts, palette, `Splits`) and `javafx.concurrent.Task` for slow work (the explanation pane, DNS Dig for JavaFX), where Swing uses `SwingWorker`. This is the biggest change for a Swing programmer. |
| **`Platform.exit`** | `DStage`'s `EXIT` and `CONFIRM_EXIT` call `Platform.exit()`, which ends the whole JavaFX application. In JavaFX, closing a stage only hides it, so `DISPOSE` and `HIDE` behave alike (the window can be shown again). |
| **Wayland** | Under native Wayland, programs can't position their own windows, so remembered positions may be ignored. The manual says JavaFX runs through XWayland under the GNOME Wayland session, as Swing does, and that remembered bounds worked there. |
| **AtlantaFX controls** | AtlantaFX's own `ToggleSwitch` only draws in AtlantaFX themes; under Modena it's invisible. Solved: DFramework's JavaFX `DToggleSwitch` replaced it everywhere. Worth remembering for any other AtlantaFX control. |
| **No tags yet** | There are **no git tags and no releases** so far. Pushing a tag such as `v4.2.0` now makes a draft release with the jars and Master Studios ([manual, section 7](TECHNICAL_MANUAL.md#releases)). |
| **Skipped tests** | GitHub builds and tests every pull request on Linux, Windows and macOS. Tests that can't run on a system skip themselves, so look at the counts on the run's summary page, not just the tick. |
| **Stacked pull requests** | Merged bottom-up, a stack never reaches `main` (see [section 9](#9-branches-and-pull-requests)). Work now goes in one branch and pull request at a time. |
| **Global icon set** | The icon set (Jewels, Spectrum, Classic) is one setting for the whole application, like the theme, and the icon listeners are never removed, so short-lived dialogs shouldn't register them. |
| **Smaller JavaFX limits** (manual, section 9) | JavaFX toasts are always bottom-right. `DTableView` highlights matches only in columns using JavaFX's default cells, and searches a value's `toString()`. A plugin's commands reach the palette only once the plugin has started. |
| **The D Server is plain HTTP** | No TLS, passwords or uploads. It's for this computer and trusted networks, so sharing on the network is off by default and asked about each time. |
| **Plugins are trusted code** | No sandbox; plugins share the host's class loader and permissions, and can't be unloaded. App Manager can quit and reset real apps, so it asks first and audits every command. |

---

## 11. Planned but not started

The 9 December edition listed two projects from our notes that weren't in the repository yet:

- **The app restarter:** **done**, as App Manager (10 December), for Linux and Windows, in both toolkits.
- **The "D server":** a small HTTP server based on a `Serve.java` static server. **Done**, as the D Server (#19, 12 December), the fifth plugin, in both toolkits. No `Serve.java` turned up, so it's built on the JDK's own file server instead.

Also bundled but not yet used: five business jewels Erin drew (Stock Control, Point of Sale, Cash Book, Creditors and Debtors). They suggest business plugins, but there's no brief for them yet.

---

## 12. Suggested next steps

Dale's order, agreed on 12 December: one at a time, each on its own branch and pull request.

1. ~~**The D server plugin**~~: **done** (#19). It now has its own jewel from Erin (Spectrum v2).
2. **Business plugins** for Erin's five business jewels: on the back burner while Quartus reviews the brief ("Business plugins: a brief for Quartus", a Docs artifact). In the meantime, Dale chose two ideas from the Image 7 brochure's "what we could build next" list:
   - **Port Watch**: who is listening on which port and who they're talking to, one click from the owning app in App Manager. **Done** (#22), with `open`/`onRequest` for one plugin to open another. It now has its own jewel.
   - **Certificate Inspector**: a host's whole TLS chain as `openssl s_client` shows it, who signed what, and when each expires. **Done** (#23), with the version raised to 4.1.0. It uses Java's own TLS rather than running `openssl`. It now has its own jewel.
   - The brochure's other ideas, for later: Log Lens, Startup Manager, Disk Map, Package Desk, JVM Inspector.
   - **Signature Manager**, Dale's own idea: check a download's hash or GPG signature, and see the keyring's keys. **Done** (#51), and live in DFramework Web (#54). Making checksum files and managing keys are for a later version.
   - **Connectors Demo**, from Quartus's brief: a SQL connector and a REST API connector to try, each with a sample on this computer. **Done** (#55), with its Clear buttons (#56, #58) and more sample API requests (#59). The REST API tab's **Clear request** and **Clear all**, beside **Clear response**, are **Done** too (#62), as 4.4.8. Real connectors, saved connections and a web version are for later.
   - **Substack RSS reader**, from Quartus's brief: the public feeds of the Substack publications the reader adds, with no sign-in. **Done** (#60). The **Substack Viewer**, which would have signed in to read the reader's subscriptions, is **parked**: Substack's Developer API covers public creator profiles only, and the unofficial ways need a copied session cookie, which the brief ruled out.
   - **Explain with AI through OpenRouter**, from Quartus's brief: OpenRouter's models for every Cartridge's Explain with AI, chosen from a Model dropdown, when `OPENROUTER_API_KEY` is set. **Done** (#61), as 4.4.7. Not yet tried with a real key: Dale's first explanation through OpenRouter is the live test.
   - **A right-click menu**, from Quartus's brief: Copy, Cut, Paste, Command palette and About, wherever you right-click, in both Master Studios, every App Deck and DFramework Web, built so Cartridges can add items for the place under the pointer later. **Done** (#63), as 4.4.9. Not yet tried in a real browser: this machine has none.
   - **The Knowledge Base**, from Dale's brief: a *Knowledge Base* group on the Outlook bar with *Java Knowledge* and *Security Knowledge*, each opening an article from `dalixinc/image7-knowledge-base`, written by Una. **Done** (#65), as 4.4.11, with the Java article copied in. The security article, copied in from commit `1944318`, is **Done** too (#66), as 4.4.12. **Control-M Knowledge**, a third entry with Una's Control-M article (Version 2, commit `28cf966`), is **Done** too (#67), as 4.4.13.
   - **Cartridge Builder**, Dale's idea: a builder for Cartridges, with DFramework's widgets dragged onto a page and wired to connectors, no code. Built Cartridges are JSON files that DFramework runs. **Done** (#69), as 4.4.15, in Swing: screens from widgets, SQL and REST connectors, button actions, Try it, and Save. Built Cartridges on the Outlook bar are **done** (#70), as 4.4.16, with a `DPluginSource` for plugins made from files. Built Cartridges in App Decks are **done** (#71), as 4.4.17: an export takes each design along, beside the App Deck. The builder in JavaFX is **Done** (#73), as 4.4.19, with built Cartridges on the JavaFX bar (an `FxPluginSource`) and in JavaFX exports.
   - **Tutorials**, from Dale's brief: a *Tutorials* group on the Outlook bar, in both Master Studios. Its first entry, **Special Relativity**, is **Done** (#72), as 4.4.18: a speed typed or dragged, from 0 up to but not including 1; the rocket at rest beside the same rocket moving, shorter; the clock at rest beside the moving clock, slower; the Lorentz factor; and graphs of length and time against speed, marking the speed chosen, all on one screen. **How it works** opens a short background: special relativity's two ideas, the Lorentz factor and its equations in words, and the equations at the speed chosen. It's a working tutorial in DFramework Web too, under its own *Tutorials* group. The second, **Escape Velocity**, from Quartus's brief, is **Done** (#74), as 4.4.20: choose Earth, the Moon or Mars and the speed when the engines stop; the escape velocity, and whether the speed is below, at or above it; the rocket's path rising and falling back or going away; and a graph of height against time with escape velocity marked, all on one screen. **How it works** explains why speed, not engines, decides it, and works the formula for the planet chosen. It's in DFramework Web too. The third, **Spring and Spring Boot**, from Quartus's brief, is **Done** (#75), as 4.4.21: four parts to step through, Spring (a web request from the browser through Spring MVC, the service, a transaction and the repository to the database and back, and how the application context made and wired the beans), Spring Boot (starters, properties, auto-configuration, the embedded server, Actuator and one runnable jar), and Spring Cloud Data Flow's stream (source, processor and sink, through a message broker) and task (a short job that starts, works and finishes). Each part keeps its step; **How it works** explains Spring, Spring Boot and Data Flow and marks where you are. It's in DFramework Web too. The fourth, **Orbits**, from Quartus's brief, is **Done** (#76), as 4.4.22: choose Earth, the Moon or Mars, a height and the sideways speed when the engines stop; the circular orbital speed and escape velocity at that height; and the path the speed gives, drawn round the planet to scale, falling back, a circle, an ellipse, a parabola or a hyperbola, with a graph of height against time marking both speeds. A rocket a little too slow but high up misses the ground on a smaller ellipse, and the screen says so. **How it works** explains that an orbit is falling, the ellipse, and why escape velocity is √2 times circular orbital speed, and works both formulas through. It's in DFramework Web too. The fifth, **General Relativity**, from Quartus's brief, is **Done** (#77), as 4.4.23: four parts, each keeping its place. In a closed lift, a ball let go falls to the floor in 0.55 seconds whether the lift stands on Earth or a rocket speeds it up far from any planet. A grid dips around the Moon, Earth, Jupiter or the Sun, and an object's straight path curves round it, more for more mass. Starlight passing the Sun bends, 1.75 seconds of arc at its edge, as measured in the eclipse of 1919, and less further out. And a clock higher up runs faster: 45.7 microseconds a day at satellite navigation's 20,200 kilometres, which satellite navigation has to allow for. **How it works** explains what general relativity adds, each part, and works the numbers for the part shown. It's in DFramework Web too. The sixth, **How a Processor Works**, from Quartus's brief, is **Done** (#78), as 4.4.24: a small processor, with memory, the program counter, the instruction register, the control unit, two registers and the arithmetic unit, carries out a seven-instruction program one stage at a time, fetch, decode, execute and move on, with the parts at work lit, arrows for what moves and a sentence saying what happened. Step through the whole program, or one load, add, subtract, store or stop. **How it works** explains the cycle, the program counter and registers, and that a real processor repeats it millions or billions of times a second. It's in DFramework Web too.
   - **Tracker Three**, from Quartus's brief: Tracker Two, the Visual Basic 6 call tracker, rebuilt in Java as a standalone App Deck, in Swing and JavaFX, named Tracker Three by Dale, with the Image 7 Synthetics logo in place of Independent Systems'. **Built and merged** (#79), as 4.4.25, with a web version from a second brief: the same screens, bar and database in a browser, from both Master Studios or deployed on its own (`docs/tracker-three/WEB.md`). Double-clicking a Time Sheet line opens its call, and the Swing login no longer hides behind other windows on Windows, which Dale confirmed there (#80), as 4.4.26. Still to come: Erin's icons for its screens, PDF export (JasperReports 7's PDF library isn't on Maven Central), another database such as SQL Server, and what the map leaves for later: the import programs, the updater, the system tray, mail and the Excel export from My Calls.
   - **Pictures in DScribbler**, from Quartus's brief: **Done** (#87), as 4.4.32. A screenshot, or a PNG, GIF or JPEG file, can be pasted among the text of a page, in Swing and JavaFX; an animated GIF plays in both. JavaFX's page now uses RichTextFX. Still to come: drawings, search inside pictures, and resizing or moving a picture with the mouse.
   - **DScribbler for the web**, Dale's request: **Done** (#88), as 4.4.33. The same screen in a browser, on the same notes, with pictures, from both Master Studios' **Open in browser**. For this computer only: a version on a server would need a login and each person's own notes.
   - **DVisualiser**, from Quartus's brief: graphs, as a standalone App Deck in Swing and JavaFX. The first version is **Done** (#91): several equations for y on one graph, each in its own colour with a legend, a box for each letter's value, and a range of x that's typed or chosen. The **web version** and a **range of y** are **Done** (#92): the same screen in a browser, worked out by the same engine, from both Master Studios' **Open in browser**; and in all three versions the ranges of x and y can be typed, moved with arrows or left to be chosen. The **Fourier** screen, Dale's request, is **Done** (#94): a second Cartridge, in all three versions, that adds up to 50 sine waves together into a square, sawtooth or triangle wave, and can play them one at a time. Later: histograms, bar charts and pie charts; and saving and opening a set of equations.
   - **DPaint**, from Quartus's brief: a paint program, as a standalone App Deck. The first version is **Done** (#96), in Swing, JavaFX and a browser together: open, draw, fill, crop, scale, zoom, undo, and save as PNG or JPEG. Its second set of features is **Done** too (#97): layers; text on the picture; selecting an area and moving it; filters, such as brightness, contrast and blur; recolouring part of a picture; and keeping an animated GIF animated. **Four stages of enhancements** come next, each its own pull request. Stage 1 is **Done** (#104): copy, cut and paste; rotate and flip; a colour picker; drag and drop; and the latest files. Stage 2 is **Done** too (#105): making animations, by adding, copying, moving and deleting frames, and setting their speed and repeats. Stage 3 is **Done** as well (#110): arrows, rounded rectangles, a soft brush, a spray can, gradients, a magic wand and a lasso. Stage 4, the last, is **Done** (#112): pixelate, to hide a part as blur can; sepia; drop shadows; outlined words; and words shown on the picture as they're typed. Its online help, with <kbd>F1</kbd>, is **Done** (#114). An **Admin group** on its Outlook bar, and **Export DPaint**, which makes it into one zip for the web or the desktop, are **Done** (#116). DScribbler, DVisualiser and Tracker Three can use the same export later.
   - **Office**, a small office suite, as one standalone App Deck with a Cartridge for each program. What it has should work well; it won't have everything Microsoft Office or LibreOffice has. Each of its five stages has a brief of its own:
     1. Office, with **DVerba**, the word processor: plain text, rich text and pictures, and saving as PDF. **Done**, in three parts: the document and its files (#124), Swing and JavaFX (#126), and the browser version, with everything the standard for App Decks asks for (#129).
     2. **DNumeri**, a spreadsheet, as Office's second Cartridge. Dale put it before Word documents on 30 December. In three parts: the engine and its files (#131), Swing and JavaFX (#132), and the browser version (#135), are **Done**. Excel files come later.
     3. DVerba opens and saves Word documents (.docx).
     4. DVerba reads PDFs.
     5. Find out how far editing a PDF can sensibly go.
     **Office is paused** while the Learning System starts: see [where we are](office/where-we-are.md).
   - **The Image 7 Learning System**, from Dale's and Quartus's brief: a series of lessons, mathematics first, then physics and computer science, each its own Cartridge in a new Outlook bar group. The first is **Sets and Numbers**, in eight parts and two pull requests. Parts 1 to 4, what a set is, Venn diagrams, counting to integers and rational numbers, are **Done** (#141), as 4.4.71. Parts 5 to 8, irrational and real numbers, algebraic and transcendental, complex numbers, and the sizes of infinity, are **Done** (#142), as 4.4.72. The second lesson is **Adding to Towers**, in six parts and two pull requests. Parts 1 to 3, adding, multiplying, and fractions and negative numbers, are **Done** (#143), as 4.4.73, with *Same idea elsewhere*. Parts 4 to 6, powers, tetration and the ladder, are **built**, as 4.4.74, for Dale to try. All undoing, such as subtracting, dividing, roots and logarithms, waits for lesson 3.
   - **Better AI help**, Dale's request, starting from Certificate Inspector: a **Model** dropdown for Claude models in every Cartridge's Explain with AI is **Done** (#81), as 4.4.27, and Certificate Inspector's menu of six things to ask (explain, explain simply, full technical detail, what's wrong and how to fix it, how to renew it, and a security check) is **Done** (#82), as 4.4.28. Neither has been tried with a real key yet: Dale's first try on Windows is the live test.
   - **DScribbler**, from Quartus's brief: a note program inspired by Microsoft OneNote, as a standalone App Deck in Swing and JavaFX. The first version is **Done** (#85), as 4.4.31: notebooks, sections and pages of plain text, saved as you type, with search, kept as files on this computer. Pictures and a web version have followed, above. Still to come: drawings on a page, search inside pictures, mail, a calendar link, and notes kept anywhere else.
3. **OS Commander**: **built**, as 4.2.0, and waiting for Dale's tests. Several 4.2.x releases are expected. The [design note](design/os-commander-and-configuration.md) proposes what comes after: configuration files, applets and a Hacking tab. Its safety levels are **built**, with a check on home-made operations, and so is the configuration file: an application described by one file, with Disk Doctor (`applets/disk-doctor.json`) as the example.
4. **Plugin infrastructure**: a Plugin Manager (turn plugins on and off, see versions and where each came from, change settings) is **built**, and so is the first part of the **Meta Creator**: building, checking and saving applet files on screen, in both Master Studios. Still to come: a starter template for new plugins, and tidy-ups (icon listeners that can't be removed, plugins that can't be unloaded).
5. **Finish roadmap step 5:** bring the JavaFX Master Studio's own screens up to the Swing one's.

Still worth doing, from the 9 December list:

- **Mark checkpoints with tags.** There are still no tags. Pushing one now makes a draft release. A tag on `main` now, at the end of the JavaFX port, would be a good first one.
- ~~**Automatic test runs**~~: **done**, on Linux, Windows and macOS. Still to do on GitHub's website: protect `main` so the three checks must pass, and turn on CodeQL.
- **Publishing:** decide how outside apps get the JavaFX 21 pin before publishing `dframework-fx`.
- **The JavaFX training course for Dale:** the plan and lesson 1 are in `docs/javafx-course/`.
- **The training deck:** 23 slides with speaker notes, introducing DFramework to a group, in `docs/training/` as PowerPoint and PDF. Its screenshots were taken from both Master Studios at 1000×640, and it describes 4.4.10.
