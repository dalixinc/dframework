# DFramework: state of play

| | |
|---|---|
| **Date** | 9 December 2026, checked at about 4:59 PM ET |
| **`main`** | [`3b169a7`](https://github.com/dalixinc/dframework/commit/3b169a7), "Merge pull request #1 from dalixinc/fx-dig-port" (9 Dec, 4:31 PM ET) |
| **Newest branch** | [`fx-breadcrumbs`](https://github.com/dalixinc/dframework/tree/fx-breadcrumbs) at [`1f8f6e9`](https://github.com/dalixinc/dframework/commit/1f8f6e9), "Add breadcrumbs for JavaFX" (9 Dec, 4:47 PM ET) |
| **Repository** | https://github.com/dalixinc/dframework (public) |

*A living document. It will be edited as the work moves on. Unless a section says otherwise, it describes the newest branch, `fx-breadcrumbs`, which contains everything on `main` plus the four stacked JavaFX commits.*

*Written by Quartus for Dale, from a read-only look at the repository. Nothing on GitHub was changed. The work described here is by Dale, Claudelet and the Image 7 team.*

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

From the Technical Manual ([docs/TECHNICAL_MANUAL.md](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/docs/TECHNICAL_MANUAL.md), section 1):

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

The commit messages on the JavaFX branches carry a "Co-Authored-By" line for Claude; the work itself is Claudelet's, on Dale's direction.

**Documentation in the repository:**
- [README.md](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/README.md): overview, module table, quick start.
- [docs/USER_GUIDE.md](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/docs/USER_GUIDE.md): how to use every component, with examples.
- [docs/TECHNICAL_MANUAL.md](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/docs/TECHNICAL_MANUAL.md): architecture, design decisions, traps, the JavaFX roadmap.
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
| Other libraries | FlatLaf 3.7.2 (Swing themes); OpenJFX (JavaFX) 21.0.12; AtlantaFX 2.1.0 (JavaFX themes); Anthropic Java software development kit (SDK) 2.65.0, for the Claude helper; Joda-Time 2.14.4 (the Time in Java plugin); Kunststoff (2004), vendored in `libs/kunststoff.jar` |
| Publishing | `maven-publish` to the local Maven repository (`publishToMavenLocal`) for `dframework-core` and `dframework-swing`. Not on Maven Central yet. |
| Speed | Gradle configuration cache, build cache and parallel builds are switched on in `gradle.properties` |

The convention plugin also **pins every JavaFX library to the catalogue version (21.0.12)**, because AtlantaFX was built against JavaFX 23 and Gradle would otherwise quietly pick the higher version (see [section 10](#10-risks-and-gotchas)).

### Commands

Needs JDK 21, with `JAVA_HOME` pointing at it.

```sh
git clone https://github.com/dalixinc/dframework.git
cd dframework

./gradlew build                      # compile, run all tests, build the javadoc
./gradlew :dframework-demo:run       # launch the Swing showcase
./gradlew :dframework-fx-demo:run    # launch the JavaFX showcase
./gradlew test                       # tests only
./gradlew :dframework-fx:test        # tests of one module only

./gradlew :dframework-core:publishToMavenLocal :dframework-swing:publishToMavenLocal   # for use in another project
python3 docs/site/build_handbook.py  # regenerate the handbook web pages
```

To look at a JavaFX branch without disturbing `main`:

```sh
git switch fx-breadcrumbs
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
    demo["dframework-demo<br/>Swing showcase"]
    fxdemo["dframework-fx-demo<br/>JavaFX showcase"]
    digcore["dframework-dig-core<br/>DNS Dig engine, no user interface"]
    dig["dframework-dig<br/>DNS Dig<br/>(Swing plugin)"]
    digfx["dframework-dig-fx<br/>DNS Dig for JavaFX"]
    git["dframework-git<br/>Git Browser (Swing)"]
    time["dframework-time<br/>Time in Java (Swing)"]
    ai["dframework-ai<br/>Claude helper"]

    swing --> core
    fx --> core
    digcore --> core
    ai --> core
    demo --> swing
    fxdemo --> fx
    dig --> swing
    dig --> digcore
    digfx --> fx
    digfx --> digcore
    git --> swing
    time --> swing

    demo -.-> dig
    demo -.-> git
    demo -.-> time
    demo -.-> ai
    fxdemo -.-> digfx
    fxdemo -.-> ai
```

The key design idea: **neither `dframework-core` nor `dframework-fx` depends on the Swing library.** Core doesn't even use `java.desktop`, the Java desktop module that holds Swing. So a validator, a filter or the audit log behaves the same whichever toolkit draws the screen.

### Each module in plain language

| Module | What it is | Key classes |
|---|---|---|
| `dframework-core` | The toolkit-neutral logic both libraries share. A proper Java module (it has a `module-info.java`). | `Validator`, `InputFilter`, `PasteCleaners`, `CloseAction`, `DFramework` (the version), `Messages`, `AuditLog`, `FuzzyMatcher`, `CommandSearch`, `TableFilter`, `BreadcrumbFolding`, `CommandRunner`, `CommandLines`, `CommandHistory`, `CommitGraph`, `GraphCommit`, the `AiAssistant` interface and `ExplainReport`, and the plugin API (`Plugin`, `PluginServices`, `PluginRuntime`, `PluginEnvironment`, `PluginCommand`) |
| `dframework-swing` | The Swing library. Depends on core and on FlatLaf. Not a Java module itself (it declares an automatic module name), because Kunststoff is a classpath-only jar. | See the [catalogue in section 6](#6-the-swing-librarys-component-catalogue) |
| `dframework-fx` | DFramework for JavaFX (early). A Java module. Built on core, OpenJFX 21 and AtlantaFX. | `DStage`, `FxTheme`/`FxThemeManager`, `DTextField`, `DSearchField`, `DTableView`, `DTablePane`, `DCommandPalette`, `Command`, `DOutlookBar`, `DBreadcrumbBar`, `DToast`, `Splits`, `FxPlugin`, `FxPluginHost`, `FxPluginPane`, `FxPluginContext`, `FxCommandPane`, `FxExplainPane` |
| `dframework-demo` | The Swing showcase, also used as the integration test bed. | `DemoApp`, `FieldsScreen`, `CallsScreen`, `ToastsScreen`, `ShowcaseScreens`, `CallLog` |
| `dframework-fx-demo` | The JavaFX showcase, a modular app run from the module path. | `FxDemoApp`, `CallsPage` |
| `dframework-dig-core` | DNS Dig's engine, with no user interface: the command line, input rules, the output parser and what it reports. | `DigCommand`, `DigInput`, `DigOptions`, `DigOutput`, `DigReport`, `DigInfo`, `DigExplainPrompt` |
| `dframework-dig` | DNS Dig as a Swing plugin. | `DigPlugin`, `DigView` (package `com.dframework.dig.swing`) |
| `dframework-dig-fx` | DNS Dig as a JavaFX plugin, sharing the engine, settings and audit history with the Swing one. | `DigPlugin`, `DigView` (package `com.dframework.dig.fx`) |
| `dframework-git` | Git Browser, a Swing plugin: explore a repository read-only, with a drawn commit graph and git's raw objects, and see exactly what runs. | `GitPlugin`, `GitView`, `GitCommands`, `GitLog`, `GitObjects`, `GitPreset`, `GitInput`, `ObjectChoice`, `GitExplainPrompt` |
| `dframework-time` | Time in Java, a Swing plugin for talks: Java's date and time APIs from 1996 to today, then leap seconds, GPS and relativity, every example compiled and run live. | `TimePlugin`, `TimeView`, `Lessons`, `Lesson`, `SnippetRunner`, `SnippetPanel`, `CodeArea`, `EraTimeline`, `JavaSyntax` |
| `dframework-ai` | A Claude-backed `AiAssistant`, optional, found at run time by Swing and JavaFX apps alike. Needs `ANTHROPIC_API_KEY`. | `ClaudeAssistant` |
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

The Swing showcase does the same, with a few extras ([dframework-demo/src/main/java/com/dframework/demo/DemoApp.java](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/dframework-demo/src/main/java/com/dframework/demo/DemoApp.java)):

```java
DFrame frame = DFrame.builder()
        .title("DFramework Demo")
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

A JavaFX app extends `javafx.application.Application`. JavaFX calls its `start(Stage)` method on the JavaFX Application Thread. The JavaFX showcase ([dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java)):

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
            .title("DFramework for JavaFX")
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

The layout deliberately mirrors the Swing showcase: an Outlook bar on the left, a "DFramework › group › screen" trail above the screens, and the screens stacked in a `StackPane` (JavaFX's equivalent of Swing's `CardLayout`). On the newest branch, double-clicking a call in the Calls screen opens its details with a crumb of its own.

### Using it from another project

DFramework isn't on Maven Central. You publish `dframework-core` and `dframework-swing` to your local Maven repository (command in [section 2](#2-how-its-built)) and depend on `com.dframework:dframework-swing` from `mavenLocal()`. The User Guide's "Use it in your own project" shows the Gradle and Maven snippets. The JavaFX library has no publishing set up yet: only the core and Swing modules apply `maven-publish`.

---

## 5. The plugin system

A plugin is a self-contained mini-application that a host finds and displays, "in the spirit of an ActiveX control" (the manual's words).

**How plugins are found: `ServiceLoader`.** This is the JDK's standard plugin mechanism.
- On the **classpath** (Swing), a plugin jar lists its class in a file under `META-INF/services/`. In this repository:
  - `dframework-dig/src/main/resources/META-INF/services/com.dframework.swing.plugin.DPlugin`
  - `dframework-git/src/main/resources/META-INF/services/com.dframework.swing.plugin.DPlugin`
  - `dframework-time/src/main/resources/META-INF/services/com.dframework.swing.plugin.DPlugin`
- On the **module path** (JavaFX), the plugin's `module-info.java` declares it with `provides`. For example, [dframework-dig-fx/src/main/java/module-info.java](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/dframework-dig-fx/src/main/java/module-info.java):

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
- `Plugin`: identity (`id`, `name`, `description`, `category`, `iconUrl`) and lifecycle (`onShow`, `onHide`, `dispose`).
- Swing's `DPlugin` and JavaFX's `FxPlugin` each extend `Plugin` and add only `createView` for their toolkit (`JComponent` in Swing, `Node` in JavaFX).
- `PluginRuntime` runs the lifecycle for both toolkits: the view is created only when the plugin is first shown, a plugin that fails is contained in its own pane, and disposal happens once.
- `PluginServices` is what the host gives a plugin: audit log, settings, the AI assistant, and `addCommand` for the palette.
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
| **DNS Dig** | `dframework-dig` | `dframework-dig-fx` | Runs `dig` lookups and shows exactly what runs ("Under the hood"), with history and optional "Explain with AI". Engine shared in `dframework-dig-core`. |
| **Git Browser** | `dframework-git` | none yet | Read-only by design: a fixed menu of commands, a commit graph, an object inspector. |
| **Time in Java** | `dframework-time` | none yet | A talk in a plugin; 17 lessons, examples compiled and run live. |

The Claude helper (`dframework-ai`) is also found through `ServiceLoader`, using `META-INF/services/com.dframework.core.ai.AiAssistant`.

---

## 6. The Swing library's component catalogue

All paths are under `dframework-swing/src/main/java/com/dframework/swing/`.

| Component | File | What it does |
|---|---|---|
| `DFrame` | `DFrame.java` | A `JFrame` with better defaults: fluent builder, application icon, configurable close action (optionally confirmed), window-state control, centring, remembered position, themed title bars (`lafDecorated`). |
| `WindowMemory`, `WindowState` | `WindowMemory.java`, `WindowState.java` | Remembers a window's position, size and maximised state between runs (Java `Preferences`); the window states a `DFrame` can take. |
| `DTheme`, `ThemeManager` | `theme/` | Installs FlatLaf themes, the JDK look and feels and Kunststoff, and keeps every open window in step. |
| `ConfirmCloser` | `close/ConfirmCloser.java` | Asks "are you sure?" before closing, for both the close button and a menu item. |
| `MessageIcons` | `dialog/MessageIcons.java` | Puts DFramework's classic spinning road-sign icons on every `JOptionPane`. |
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

In core (shared): `AuditLog` keeps an append-only record, one JSON object (a common text format for data) per line, in `~/.dframework/audit.log`.

---

## 7. The JavaFX port

### The roadmap (Technical Manual, section 10, as on `fx-breadcrumbs`)

| Step | Plan | State |
|---|---|---|
| 0 | **Spike:** `dframework-fx` with `DStage`, live themes and `DTextField`, and a modular demo | Done, October 2026 |
| 1 | **`dframework-core`:** toolkit-neutral module with a `module-info` | Done, October 2026. Two items wait: the preferences logic in `WindowMemory` (still in Swing), and the Git and Time engines (they split out with step 4). |
| 2 | **Foundations:** `DStage`, theme manager, `DTextField`, toasts, a DFramework `DToggleSwitch` for JavaFX, busy overlays, collapsible sections | Partly done: stage, themes, text field, toasts, the toggle switch and the busy overlay (`DBusyPane`) exist. Collapsible sections are missing (only `Splits.detailsBelow`, a partial twin of `DCollapsiblePane.splitBelow`). |
| 3 | **Navigation and tables:** Outlook bar, breadcrumbs, command palette, `DTableView` | **Done, December 2026**, on the stacked branches (PRs #2 to #5). Not yet on `main`. |
| 4 | **Shared plugin API and JavaFX plugin host; then the plugins:** DNS Dig, Git, Time in Java | In progress: shared API, `FxPluginHost` and DNS Dig done (on `main`). Git and Time in Java next. |
| 5 | **A JavaFX showcase** like the Swing one, and docs | The JavaFX showcase exists and now uses the Outlook bar, breadcrumbs and palette; docs are updated with each branch. |

### Swing-to-JavaFX table

| Swing | JavaFX | Where the JavaFX version is | State |
|---|---|---|---|
| `DFrame` (`JFrame`) | `DStage` (`Stage`) | `dframework-fx/.../DStage.java` | Done (on `main`) |
| `WindowMemory` | Remembered bounds built into `DStage` | `DStage.rememberBounds` | Done; the shared preferences logic isn't in core yet |
| `DTheme` / `ThemeManager` (FlatLaf) | `FxTheme` / `FxThemeManager` (AtlantaFX, Modena, Caspian) | `dframework-fx/.../theme/` | Done |
| `DTextField` | `DTextField` (JavaFX `TextFormatter`) | `dframework-fx/.../field/` | Done |
| `FocusHighlighter` | No separate helper; the JavaFX `DTextField` has its own focus highlight | `DTextField.focusBackgroundProperty` | Missing as a general helper |
| `DToast` | `DToast` | `dframework-fx/.../notify/` | Done, but always bottom-right |
| `DTable` / `DTablePanel` / `DSearchField` | `DTableView` / `DTablePane` / `DSearchField` | `dframework-fx/.../table/`, `.../field/` | Done (PR #2) |
| `DCommandPalette`, `Command` | `DCommandPalette`, `Command` | `dframework-fx/.../command/` | Done (PR #3) |
| `DOutlookBar` | `DOutlookBar` | `dframework-fx/.../nav/` | Done (PR #4) |
| `DBreadcrumbBar` | `DBreadcrumbBar` | `dframework-fx/.../nav/` | Done (PR #5) |
| `DPlugin` / `DPluginHost` / `DPluginPane` / `PluginContext` | `FxPlugin` / `FxPluginHost` / `FxPluginPane` / `FxPluginContext` | `dframework-fx/.../plugin/` | Done |
| `DCommandPane` / `DExplainPane` | `FxCommandPane` / `FxExplainPane` | `dframework-fx/.../exec/`, `.../ai/` | Done |
| `DCollapsiblePane.splitBelow` | `Splits.detailsBelow` | `dframework-fx/.../layout/Splits.java` | Partial |
| `DToggleSwitch` | none (DNS Dig for JavaFX borrows AtlantaFX's `ToggleSwitch`) | | Missing |
| `DBusyPanel` | none | | Missing |
| `DCollapsiblePane` (the pane itself) | none | | Missing |
| `DCommitGraph` | none | | Missing |
| `MessageIcons` | none | | Missing |
| `ConfirmCloser` (standalone) | `DStage` has its own confirm dialog (`Alert`) | | Built into `DStage` |
| Git Browser plugin | none | | Missing |
| Time in Java plugin | none | | Missing |

### Shared logic moved into core

As each JavaFX component was written, Claudelet moved the part that doesn't draw anything into core, so Swing and JavaFX use one copy of the logic:

| Core class | Shared by | Moved in |
|---|---|---|
| `Validator`, `InputFilter`, `PasteCleaners`, `CloseAction`, `FuzzyMatcher`, `TableFilter`, `AuditLog`, `CommandRunner`, `CommandLines`, `AiAssistant` API, `CommitGraph` | Swing and JavaFX | October 2026 (step 1) |
| `Plugin`, `PluginServices`, `PluginRuntime`, `PluginEnvironment` | Swing and JavaFX plugin hosts | 7 Dec |
| `TableFilter.highlights` (where to highlight matches) | Swing `DTable`, JavaFX `DTableView` | PR #2 (`fx-table-view`) |
| `CommandSearch` (palette ranking and recent commands) | Swing and JavaFX `DCommandPalette` | PR #3 (`fx-command-palette`) |
| `BreadcrumbFolding` (which crumbs fold into "…") | Swing and JavaFX `DBreadcrumbBar` | PR #5 (`fx-breadcrumbs`) |

These moves touch Swing files. Between `main` and `fx-breadcrumbs` three Swing sources change: `dframework-swing/.../command/DCommandPalette.java`, `.../table/DTable.java` and `.../nav/DBreadcrumbBar.java`. The Swing tests (152) pass unchanged on the newest branch, so the Swing behaviour is still covered.

---

## 8. Tests

- **Framework:** JUnit 6.1.3 (Jupiter) with AssertJ 3.27.7, run by Gradle (`useJUnitPlatform`).
- **No TestFX.** JavaFX tests start JavaFX themselves with `Platform.startup` and run their checks on the JavaFX thread, through the helper [`dframework-fx/src/test/java/com/dframework/fx/FxToolkit.java`](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/dframework-fx/src/test/java/com/dframework/fx/FxToolkit.java). Without a display they skip themselves.
- **Headless first:** most component tests need no display.
- **Seams instead of robots:** tests inject stand-ins (a `ConfirmCloser.Prompt` instead of a real dialog, `echo` and `sleep` instead of dig, a local fake server instead of Claude, a temporary git repository built by the test).

### Results (run on Quartus's computer, 9 Dec, under a virtual display)

| Module | `main` (`3b169a7`) | `fx-outlook-bar` (`5b818b6`) | `fx-breadcrumbs` (`1f8f6e9`) |
|---|---|---|---|
| `dframework-swing` | 152 | 152 | 152 |
| `dframework-core` | 63 | 67 | 70 |
| `dframework-fx` | 20 | 46 | 53 |
| `dframework-time` | 44 | 44 | 44 |
| `dframework-dig-core` | 27 | 27 | 27 |
| `dframework-git` | 26 | 26 | 26 |
| `dframework-ai` | 8 | 8 | 8 |
| `dframework-dig-fx` | 4 (1 skipped) | 4 (1 skipped) | 4 (1 skipped) |
| `dframework-dig` | 2 | 2 | 2 |
| `dframework-demo` | 1 | 1 | 1 |
| **Total** | **347** | **377** | **387** |
| Failures | 0 | 0 | 0 |

The one skip is `DigPluginTest.aLookupIsRunAndAudited()` in `dframework-dig-fx`, because the `dig` program isn't installed on my computer. The Technical Manual on `fx-breadcrumbs` also states "387 tests".

### How to run them

```sh
./gradlew build                 # everything: compile, tests, javadoc
./gradlew test                  # tests only
./gradlew :dframework-fx:test   # one module
```

Results are written as XML under each module's `build/test-results/test/`. For the display-dependent tests on a machine with no screen, run under a virtual display: `xvfb-run -a ./gradlew build`.

---

## 9. Branches and pull requests

### The branches (as of about 4:59 PM ET, 9 Dec)

| Branch | Tip | Last commit (ET) | Ahead / behind `main` | Can fast-forward onto `main`? |
|---|---|---|---|---|
| [`main`](https://github.com/dalixinc/dframework/tree/main) | `3b169a7` | 9 Dec, 4:31 PM | – | – |
| [`fx-dig-port`](https://github.com/dalixinc/dframework/tree/fx-dig-port) | `f01b08d` | 9 Dec, 1:44 PM | 0 ahead / 1 behind | No, but it's already merged; its files are identical to `main` |
| [`fx-table-view`](https://github.com/dalixinc/dframework/tree/fx-table-view) | `feb98db` | 9 Dec, 3:51 PM | 1 / 1 | **No** |
| [`fx-command-palette`](https://github.com/dalixinc/dframework/tree/fx-command-palette) | `e1496e3` | 9 Dec, 4:32 PM | 2 / 1 | **No** |
| [`fx-outlook-bar`](https://github.com/dalixinc/dframework/tree/fx-outlook-bar) | `5b818b6` | 9 Dec, 4:41 PM | 3 / 1 | **No** |
| [`fx-breadcrumbs`](https://github.com/dalixinc/dframework/tree/fx-breadcrumbs) | `1f8f6e9` | 9 Dec, 4:47 PM | 4 / 1 | **No** |

### The pull requests

| Pull request | From → into | State |
|---|---|---|
| [#1 Port DNS Dig to JavaFX on a shared core](https://github.com/dalixinc/dframework/pull/1) | `fx-dig-port` → `main` | Merged, 9 Dec 4:31 PM ET |
| [#2 Add DTableView, DTablePane and DSearchField for JavaFX](https://github.com/dalixinc/dframework/pull/2) | `fx-table-view` → `fx-dig-port` | Open, clean |
| [#3 Add the command palette for JavaFX](https://github.com/dalixinc/dframework/pull/3) | `fx-command-palette` → `fx-table-view` | Open, clean |
| [#4 Add the Outlook bar for JavaFX](https://github.com/dalixinc/dframework/pull/4) | `fx-outlook-bar` → `fx-command-palette` | Open, clean |
| [#5 Add breadcrumbs for JavaFX](https://github.com/dalixinc/dframework/pull/5) | `fx-breadcrumbs` → `fx-outlook-bar` | Open, clean (opened 9 Dec, 4:51 PM ET) |

### The stack, drawn

The newest commit is at the top. This is git's own picture of the history (from git log --graph):

```
* 1f8f6e9  Add breadcrumbs for JavaFX                          <- fx-breadcrumbs     (PR #5)
* 5b818b6  Add the Outlook bar for JavaFX                      <- fx-outlook-bar     (PR #4)
* e1496e3  Add the command palette for JavaFX                  <- fx-command-palette (PR #3)
* feb98db  Add DTableView, DTablePane, DSearchField for JavaFX  <- fx-table-view     (PR #2)
| *   3b169a7  Merge pull request #1                           <- main
| |\
| |/
|/|
* | f01b08d  Finish DNS Dig in JavaFX                          <- fx-dig-port
* | 42566de  Add DNS Dig for JavaFX
* | aa7aef7  Split DNS Dig into a shared core and a Swing plugin
* | dbc9298  Share the plugin API between Swing and JavaFX
|/
* 1da49e6  JavaFX spike (October)
```

In words: the four open branches are one straight line of commits, each sitting on the one before, starting from `f01b08d` on `fx-dig-port`. `main` reached the same files by a different route: a merge commit, `3b169a7`, which has two parents (`1da49e6` and `f01b08d`).

### Why they won't fast-forward onto main, in plain words

- **A branch** is just a movable label on a commit.
- **A fast-forward** is the simplest kind of merge: if the branch you're merging into is an earlier point on the same line as the branch you're bringing in, git just slides the label forward. No new commit is made, and the history stays a straight line. That is the kind of merge Dale means by "fast-forward merges along the way", which keeps the straight line of checkpoints he wants.
- **A merge commit** is what git makes when the two branches have each moved on separately. It has two parents and joins the two lines.

Here, `main` has a commit the stacked branches don't have: the merge commit `3b169a7`. The stacked branches grew from `f01b08d`, one step *before* that merge. So `main` isn't an earlier point on their line, and git can't just slide `main` forward. Merging any of them into `main` as things stand would make another merge commit.

The good news: **the files are identical.** `main` and `fx-dig-port` have exactly the same content, and a trial merge of `fx-breadcrumbs` into `main` has no conflicts. It's only the shape of the history that stops a fast-forward.

Within the stack itself, each branch **does** fast-forward onto the one below it: `fx-table-view` onto `fx-dig-port`, `fx-command-palette` onto `fx-table-view`, `fx-outlook-bar` onto `fx-command-palette`, and `fx-breadcrumbs` onto `fx-outlook-bar`.

### The PR #2 retargeting catch

PR #2 points at `fx-dig-port`, not `main`. Its description says: *"When #1 is merged and its branch deleted, GitHub retargets this PR to `main`."* PR #1 is merged, but **the `fx-dig-port` branch still exists**, so #2 still points at it. If #2 to #5 were merged as they are now, the work would land on `fx-dig-port`, and `main` wouldn't move.

### Options

1. **Rebase the stack onto `main` (recommended).**
   - *What a rebase does, in plain words:* it takes the four new commits (`feb98db`, `e1496e3`, `5b818b6`, `1f8f6e9`) and replays them, one by one, on top of `main`. The replayed commits are new copies with new hashes, but the same changes.
   - Because `main` and `f01b08d` have identical files, the replay should be clean (a trial merge shows no conflicts).
   - Afterwards the stack sits directly on `main`, so each pull request can fast-forward in turn, and the history stays a straight line.
   - Then **point PR #2 at `main`** (change its base branch on GitHub).
   - The catch: a rebase rewrites the branch history, so it has to be pushed with a force push, and anyone with a local copy of those branches must re-sync. Claudelet is the one working on these branches, so it's best if he does it, or agrees first.
2. **Merge the stack into `fx-dig-port`, then bring `fx-dig-port` into `main` with GitHub's "Rebase and merge".** The stack fast-forwards onto `fx-dig-port`; rebase-and-merge then replays those commits onto `main`. Same end result as option 1, reached through the pull request buttons.
3. **Merge into `main` with a merge commit.** Simplest, nothing rewritten, but the history gains more merge commits and Dale doesn't get the straight-line checkpoints he prefers.

Nothing has been done. This is Dale's call.

---

## 10. Risks and gotchas

| Area | What to watch |
|---|---|
| **JavaFX 21 pin** | AtlantaFX 2.1.0 was built against JavaFX 23, and Gradle's "highest version wins" rule quietly shipped JavaFX 23 in the first distribution. The convention plugin now forces every `org.openjfx` library to 21.0.12. **Apps outside this build must pin JavaFX 21 themselves.** A Gradle platform (bill of materials) module is the likely answer when publishing. AtlantaFX 3 needs Java 25, so it isn't an option on Java 21. |
| **Module path** | JavaFX only officially supports the module path. Core and the JavaFX modules are proper Java modules; the Swing library isn't. The JavaFX demo runs with `--add-modules=ALL-MODULE-PATH`, because nothing `requires` the Anthropic SDK's automatic modules, and without the flag the Claude helper loads and then can't find the SDK's classes. |
| **Threading** | Swing's `ThemeManager.apply` moves itself onto the Swing event thread. JavaFX's `FxThemeManager.apply` **throws an error** if it isn't called on the JavaFX Application Thread ([`FxThemeManager.java`, line 28](https://github.com/dalixinc/dframework/blob/fx-breadcrumbs/dframework-fx/src/main/java/com/dframework/fx/theme/FxThemeManager.java)). Elsewhere the JavaFX code uses `Platform.runLater` (toasts, palette, `Splits`) and `javafx.concurrent.Task` for slow work (the explanation pane, DNS Dig for JavaFX), where Swing uses `SwingWorker`. This is the biggest change for a Swing programmer. |
| **`Platform.exit`** | `DStage`'s `EXIT` and `CONFIRM_EXIT` call `Platform.exit()`, which ends the whole JavaFX application. In JavaFX, closing a stage only hides it, so `DISPOSE` and `HIDE` behave alike (the window can be shown again). |
| **Wayland** | Under native Wayland, programs can't position their own windows, so remembered positions may be ignored. The manual says JavaFX runs through XWayland under the GNOME Wayland session, as Swing does, and that remembered bounds worked there. |
| **AtlantaFX controls** | AtlantaFX's own `ToggleSwitch` only draws in AtlantaFX themes; under Modena it's invisible. DNS Dig for JavaFX uses it until DFramework has its own JavaFX `DToggleSwitch`. |
| **No tags** | There are **no git tags and no releases**. The "checkpoints" are branch tips and commits only. |
| **No automatic test runs** | There's no `.github` folder, so nothing runs the tests automatically when a pull request is opened. Tests have to be run by hand. |
| **Stacked pull requests** | See [section 9](#9-branches-and-pull-requests): merging the stack as it stands lands it on `fx-dig-port`, not `main`. |
| **Swing files touched by JavaFX branches** | Three Swing sources change on the stack (palette, table, breadcrumbs) as logic moves into core. The Swing module's 152 tests pass unchanged on the newest branch, but it's worth a glance when reviewing. |
| **Smaller JavaFX limits** (manual, section 9) | JavaFX toasts are always bottom-right. `DTableView` highlights matches only in columns using JavaFX's default cells, and searches a value's `toString()`. A plugin's commands reach the palette only once the plugin has started. |
| **Plugins are trusted code** | No sandbox; plugins share the host's class loader and permissions. |

---

## 11. Planned but not started

Two later DFramework projects appear in our notes but **not in the repository**:

- **The app restarter:** a Windows 11-style user interface for restarting apps, using `/proc` and `kill` on Linux.
- **The "D server":** a small HTTP server based on a `Serve.java` static server.

I searched every branch of `dalixinc/dframework` for "restarter", "Serve.java" and "http server" and found nothing of the kind. The only mention I found is in the Claudelet release-operations briefing in `plus-pack/briefs`, which lists "Later: the D Framework, including the restarter UI and a D server based on `Serve.java`." So they are plans, not started work.

---

## 12. Suggested next steps

1. **Sort out the stack before merging anything.** Ask Claudelet to rebase the four stacked branches onto `main` and point PR #2 at `main` (option 1 in [section 9](#9-branches-and-pull-requests)). Then review and fast-forward #2, #3, #4 and #5 in order.
2. **Mark checkpoints with tags.** With no tags yet, a lightweight tag at each landed step (for example after the stack lands) would give named fallback points.
3. **Consider automatic test runs.** A small GitHub Actions workflow running `./gradlew build` (with a virtual display for the display-dependent tests) would check each pull request without anyone remembering to.
4. **Finish roadmap step 2 foundations:** a DFramework `DToggleSwitch` for JavaFX, a busy overlay and a collapsible pane.
5. **Step 4, the remaining plugins:** Git Browser for JavaFX, then Time in Java for JavaFX. The roadmap says both needed step 3's navigation and palette, which are now done on the stack.
6. **Publishing:** decide how outside apps get the JavaFX 21 pin (the manual suggests a Gradle platform module) before publishing `dframework-fx`.
7. **The JavaFX training course for Dale:** planned separately, built around the Swing and JavaFX twins in this repository, with threading as a key lesson.
8. **Later:** the app restarter and the D server ([section 11](#11-planned-but-not-started)).
