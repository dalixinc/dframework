# Lesson 1. The shape of DFramework today

*JavaFX Training Course, lesson 1 of 13. Written by Quartus, Project Director, for Dale.*

*Based on branch `fx-breadcrumbs`, commit `1f8f6e9` ("Add breadcrumbs for JavaFX", 9 December 2026, 4:47 PM ET). If Claudelet has pushed newer work since, this lesson still describes that commit.*

## What you will be able to do after this lesson

- Name every module in the dframework build, and say whether it is Swing, JavaFX or shared.
- Explain why the shared logic lives in `dframework-core`, and what "a Swing twin and a JavaFX twin" means.
- Say how far the JavaFX port has got, and what is still missing.
- Describe, side by side, how the Swing showcase and the JavaFX showcase start up.
- Read the top of a JavaFX screen as a tree: a `Stage` holds a `Scene`, which holds a tree of `Node`s.
- Build the project, run both showcases and run the tests from a terminal.

You already know the Swing side well, so this lesson uses it as the yardstick. Almost every new JavaFX idea here is set beside the Swing idea it replaces.

## 1. One build, many modules

DFramework is **one Gradle build made of eleven modules**. Gradle is the build tool; a module is a folder with its own source and its own `build.gradle.kts`. The list of modules is in `settings.gradle.kts` at the top of the repo:

```kotlin
include("dframework-core")
include("dframework-swing")
include("dframework-dig-core")
include("dframework-dig")
include("dframework-git")
include("dframework-time")
include("dframework-fx")
include("dframework-dig-fx")
include("dframework-fx-demo")
include("dframework-ai")
include("dframework-demo")
```

Here is what each one is:

| Module | Side | What it is |
|---|---|---|
| `dframework-core` | Shared | The logic both toolkits use: validators, input filters, the audit log, command running, plugin life cycle, the AI assistant interface. It uses neither Swing nor JavaFX. |
| `dframework-swing` | Swing | The Swing library you know: `DFrame`, `DTextField`, `DTable`, `DOutlookBar` and the rest. |
| `dframework-demo` | Swing | The Swing showcase app. |
| `dframework-fx` | JavaFX | DFramework for JavaFX: `DStage`, themes, `DTextField`, toasts, the table, the command palette, the Outlook bar, breadcrumbs, the plugin host and the tool panes. |
| `dframework-fx-demo` | JavaFX | The JavaFX showcase app. |
| `dframework-dig-core` | Shared | DNS Dig's engine, with no screen: the command line, input rules, the output parser. |
| `dframework-dig` | Swing | The DNS Dig plugin for Swing. |
| `dframework-dig-fx` | JavaFX | The DNS Dig plugin for JavaFX. Same engine, same settings, same audit history. |
| `dframework-git` | Swing | The Git Browser plugin (Swing only so far). |
| `dframework-time` | Swing | The Time in Java plugin (Swing only so far). |
| `dframework-ai` | Shared | The Claude-backed assistant behind "Explain with AI", used by both toolkits. |

### Why there is a core

Before the JavaFX work, the shared logic lived inside the Swing library. When Claudelet started the JavaFX port, that would have meant the JavaFX library depending on the Swing jar. So the shared logic was moved into `dframework-core`, which depends on neither toolkit. Its `module-info.java` only requires `java.prefs` (for saved settings); it does not even require `java.desktop`, the part of Java that holds Swing and AWT.

The benefit for you as a reviewer: if a rule lives in core (for example, what counts as a valid email address), it behaves the same in Swing and JavaFX. If the two versions differ, the difference is in how they *draw*, not in what they *decide*.

### Twins

The JavaFX port works by making a **twin** of each Swing class. The twins share their logic through core, and each draws in its own toolkit:

| Swing | JavaFX | Shared logic |
|---|---|---|
| `DFrame` | `DStage` | `CloseAction` |
| `DTextField` | `DTextField` (same name) | `Validator`, `InputFilter`, `PasteCleaners` |
| `DTable`, `DTablePanel` | `DTableView`, `DTablePane` | `TableFilter` |
| `DCommandPalette` | `DCommandPalette` | `CommandSearch`, `FuzzyMatcher` |
| `DOutlookBar` | `DOutlookBar` | none yet |
| `DBreadcrumbBar` | `DBreadcrumbBar` | `BreadcrumbFolding` |
| `DToast` | `DToast` | none yet |
| `DPluginHost` | `FxPluginHost` | `PluginEnvironment`, `PluginRuntime` |
| DNS Dig plugin (`dframework-dig`) | DNS Dig plugin (`dframework-dig-fx`) | `dframework-dig-core` |

## 2. The module map

Solid arrows mean "depends on". Dotted arrows mean "found at run time": the demo doesn't name the plugin in its code; it finds it through Java's `ServiceLoader` (lesson 12).

```mermaid
graph LR
    subgraph Swing
        demo["dframework-demo<br/>Swing showcase"]
        swing["dframework-swing<br/>Swing library"]
        dig["dframework-dig<br/>DNS Dig, Swing"]
        git["dframework-git<br/>Git Browser"]
        time["dframework-time<br/>Time in Java"]
    end

    core["dframework-core<br/>shared logic"]

    subgraph JavaFX
        fxdemo["dframework-fx-demo<br/>JavaFX showcase"]
        fx["dframework-fx<br/>JavaFX library"]
        digfx["dframework-dig-fx<br/>DNS Dig, JavaFX"]
    end

    digcore["dframework-dig-core<br/>DNS Dig engine"]
    ai["dframework-ai<br/>Claude assistant"]

    demo --> swing --> core
    dig --> swing
    dig --> digcore --> core
    git --> swing
    time --> swing
    demo -.-> dig
    demo -.-> git
    demo -.-> time
    demo -.-> ai

    fxdemo --> fx --> core
    digfx --> fx
    digfx --> digcore
    fxdemo -.-> digfx
    fxdemo -.-> ai
    ai --> core
```

Read it as a mirror. Core sits in the middle. The Swing side is on the left, the JavaFX side on the right. The two shared engines, DNS Dig's and the Claude assistant, sit below and serve both sides.

## 3. How far the JavaFX port has got

At `1f8f6e9`, JavaFX has:

- `DStage`, live AtlantaFX themes and `DTextField` (the first "spike", October 2026).
- `DToast`, the tool panes `FxCommandPane` and `FxExplainPane`, and `Splits`.
- The searchable table (`DTableView`, `DTablePane`, `DSearchField`).
- The command palette, the Outlook bar and breadcrumbs.
- A JavaFX plugin host, and DNS Dig ported to JavaFX.

Still to come, going by the roadmap in `docs/TECHNICAL_MANUAL.md` (section 10):

- A JavaFX `DToggleSwitch`. The demo currently uses AtlantaFX's own toggle switch, which doesn't draw properly in every theme.
- A busy overlay (Swing's `DBusyPanel`).
- A collapsible pane (Swing's `DCollapsiblePane`).
- A commit graph (Swing's `DCommitGraph`).
- JavaFX versions of the Git Browser and Time in Java plugins.

These gaps are useful: one of them could become your capstone later in the course.

## 4. How each showcase starts up

This is the first real difference between the two toolkits.

```text
SWING (dframework-demo)                    JAVAFX (dframework-fx-demo)
-----------------------                    --------------------------
main(args)                                 main(args)
  |                                          |
  | ThemeManager.applyOrFallback(...)        | launch(args)
  |                                          |   JavaFX starts its own thread,
  | SwingUtilities.invokeLater(...)          |   the JavaFX Application Thread,
  |   (hands the next step to the            |   and calls:
  |    Swing event thread)                   v
  v                                        start(Stage ignored)
createAndShow()                              | FxThemeManager.apply(theme)
  | build nested JPanels                     | build a tree of layout panes
  | DFrame.builder()                         | DStage.builder()
  |     .title(...) .content(root)           |     .title(...) .content(root)
  |     .size(...) ...                       |     .size(...) ...
  |     .build();                            |     .show();
  | frame.setVisible(true);                  |   (the builder's show() builds
  v                                          |    the stage and shows it)
window appears                               v
                                           window appears
```

Three things to notice:

1. **Who starts the screen thread.** In Swing, your `main` asks for the Swing event thread with `SwingUtilities.invokeLater`. In JavaFX, `Application.launch` starts the JavaFX Application Thread for you and calls your `start` method on it. You never call `start` yourself.
2. **The spare `Stage`.** JavaFX hands `start` a ready-made `Stage`. The demo names it `ignored` and builds its own `DStage` instead, because `DStage` adds the builder, close actions and remembered position.
3. **Showing.** The Swing demo calls `.build()` and then `setVisible(true)`. The JavaFX demo calls the builder's `.show()`, which builds the stage and shows it in one go. (`DStage.builder()` also has a `build()` if you want the stage without showing it.)

## 5. A first look at the JavaFX object tree

Keep this light; lesson 3 goes into windows properly.

In Swing, a `JFrame` is the window, and it has a **content pane**, which holds your panels, which hold more panels and components.

In JavaFX, the window is a `Stage`. The stage does not hold components directly. It holds one `Scene`, and the scene holds one **root node**. From that root, everything else is a tree of `Node`s: layout panes (`BorderPane`, `VBox`, `GridPane` and so on) and controls (`Label`, `Button`, `DTextField`).

```text
SWING                                     JAVAFX
-----                                     ------
JFrame (DFrame)                           Stage (DStage)
  |                                         |
  +-- content pane                          +-- Scene
        |                                         |
        +-- JPanel root (BorderLayout)            +-- BorderPane root
              |-- WEST:   DOutlookBar                   |-- top:    MenuBar
              |-- CENTER: JPanel main                   |-- left:   DOutlookBar
              |             |-- NORTH:  breadcrumbs     |-- center: BorderPane
              |             +-- CENTER: screens         |             |-- top:    breadcrumbs
              +-- SOUTH:  status bar                    |             +-- center: StackPane screens
                                                        +-- bottom: status bar
```

The two pictures are close on purpose: the JavaFX showcase is laid out like the Swing one. The new piece is the `Scene` in between the window and the content. In dframework you rarely touch it, because the `DStage` builder creates it for you from the content you give it.

## 6. A guided tour of the folders and key files

Top level of the repo at `1f8f6e9`:

```text
dframework/
  README.md                 the front page, with the module table
  settings.gradle.kts       the list of modules in the build
  build.gradle.kts          the root build file (shared settings live in buildSrc)
  buildSrc/                 one shared build recipe for every module, including the JavaFX version pin
  gradle/libs.versions.toml the version numbers of outside libraries (JavaFX 21.0.12, AtlantaFX 2.1.0)
  gradlew, gradlew.bat      the Gradle wrapper: Linux and Windows
  docs/                     USER_GUIDE.md and TECHNICAL_MANUAL.md
  libs/                     Kunststoff, the old look and feel, kept as a jar
  dframework-core/          shared logic
  dframework-swing/         the Swing library
  dframework-demo/          the Swing showcase
  dframework-fx/            the JavaFX library
  dframework-fx-demo/       the JavaFX showcase
  dframework-dig-core/      DNS Dig's engine
  dframework-dig/           DNS Dig for Swing
  dframework-dig-fx/        DNS Dig for JavaFX
  dframework-git/           Git Browser (Swing)
  dframework-time/          Time in Java (Swing)
  dframework-ai/            the Claude assistant
```

Key files you will meet in this course:

| File | Why it matters |
|---|---|
| `README.md` | The module table and the quick-start commands. |
| `settings.gradle.kts` | Which modules are in the build. |
| `buildSrc/src/main/kotlin/dframework.java-conventions.gradle.kts` | Shared build rules, including holding JavaFX at version 21 (lesson 2). |
| `dframework-core/src/main/java/module-info.java` | Shows core depends on neither toolkit. |
| `dframework-swing/src/main/java/com/dframework/swing/DFrame.java` | The Swing window, the twin of `DStage`. |
| `dframework-demo/src/main/java/com/dframework/demo/DemoApp.java` | How the Swing showcase starts. |
| `dframework-fx/src/main/java/com/dframework/fx/DStage.java` | The JavaFX window. |
| `dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java` | How the JavaFX showcase starts. |
| `dframework-fx-demo/build.gradle.kts` | Runs the JavaFX demo from the module path, with the `--add-modules=ALL-MODULE-PATH` flag. |
| `docs/TECHNICAL_MANUAL.md` | Section 3 (Architecture) and section 10 (Roadmap). |

Inside `dframework-fx/src/main/java/com/dframework/fx/`, the packages are `theme`, `field`, `table`, `nav` (Outlook bar and breadcrumbs), `command` (command palette), `notify` (toasts), `plugin`, `exec` and `ai` (tool panes) and `layout` (`Splits`). They mirror the Swing library's packages.

## 7. Code excerpts

### 7.1 The Swing showcase starts

From `dframework-demo/src/main/java/com/dframework/demo/DemoApp.java`:

```java
public static void main(String[] args) {
    ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.SYSTEM);  // pick the look and feel first
    // ... switches on the animated dialog icons ...
    SwingUtilities.invokeLater(DemoApp::createAndShow);               // then build the window on the Swing event thread
}

private static void createAndShow() {
    // ... builds the Outlook bar, breadcrumbs, screens and status bar as nested JPanels ...

    DFrame frame = DFrame.builder()
            .title("DFramework Demo")                 // the title bar text
            .icon(ICONS + "alien10.gif")
            .closeAction(CloseAction.CONFIRM_EXIT)    // ask "Are you sure?" before closing
            .lafDecorated(true)                       // let the look and feel draw the title bar
            .content(root)                            // the JPanel holding everything
            .size(1000, 640)
            .rememberBounds("dframework.demo.main")   // reopen where the user left it
            .build();                                 // make the frame, but don't show it yet
    // ... command palette, plugins and menu bar ...
    frame.setVisible(true);                           // now show it
}
```

### 7.2 The JavaFX showcase starts

From `dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java`:

```java
public final class FxDemoApp extends Application {     // a JavaFX app is a subclass of Application

    public static void main(String[] args) {
        launch(args);                                 // JavaFX starts its thread and calls start() below
    }

    @Override
    public void start(Stage ignored) {                // runs on the JavaFX Application Thread
        FxTheme theme = FxTheme.PRIMER_LIGHT;         // the default theme
        // ... reads the theme saved last time, if any ...
        FxThemeManager.apply(theme);                  // one call restyles every window

        BorderPane root = new BorderPane();           // a layout pane: top, bottom, left, right, centre
        StackPane screens = new StackPane();          // screens stacked; only one visible at a time
        DBreadcrumbBar crumbs = new DBreadcrumbBar();
        DOutlookBar nav = navigation(screens, crumbs);
        linkBreadcrumbs(nav, crumbs);
        root.setTop(menus(nav));
        root.setLeft(nav);
        root.setCenter(new BorderPane(screens, crumbs, null, null, null));
        root.setBottom(statusBar());

        DStage stage = DStage.builder()
                .title("DFramework for JavaFX")
                .icon(DFramework.appIcon())           // shared with the Swing library
                .content(root)                        // the builder puts this root into a new Scene
                .size(820, 560)
                .closeAction(CloseAction.CONFIRM_EXIT)
                .rememberBounds("fxdemo.main")
                .show();                              // builds the DStage and shows it

        // Ctrl+Shift+P or F1: the menus, every plugin's commands, and "Go to" every screen.
        DCommandPalette.install(stage)
                .addOutlookBar(nav)
                .addPluginHost(host);
    }
```

The two builders read almost the same. That is deliberate: Claudelet kept the JavaFX API close to the Swing one, so your Swing knowledge carries over.

### 7.3 What the DStage builder does with the content

From `dframework-fx/src/main/java/com/dframework/fx/DStage.java`, inside `DStage.Builder`:

```java
public DStage build() {
    DStage stage = new DStage();                      // the window
    stage.setTitle(title);
    // ... close action, confirmation message, icon ...
    Scene scene = width > 0 ? new Scene(content, width, height) : new Scene(content);
                                                      // the Scene sits between the window and the content
    scene.getStylesheets().addAll(stylesheets);
    stage.setScene(scene);                            // put the Scene in the Stage
    if (rememberKey != null) {
        stage.rememberBounds(rememberKey);
    }
    return stage;
}

public DStage show() {
    DStage stage = build();
    stage.show();                                     // JavaFX's own show() for a Stage
    return stage;
}
```

So when the demo writes `.content(root)`, the builder makes a `Scene` around `root` and puts that scene in the stage. That is the Stage, Scene, Node chain from section 5, in code.

## 8. Building and running

All commands run **in a Terminator terminal on your Zorin VM**, from the top folder of your dframework clone (the folder that holds `gradlew`). **On Behemoth (Windows)**, use `gradlew.bat` in place of `./gradlew`, in PowerShell or Git Bash.

| What | Zorin VM (Terminator) | Behemoth (Windows) |
|---|---|---|
| Build everything, including tests and javadoc | `./gradlew build` | `gradlew.bat build` |
| Run the Swing showcase | `./gradlew :dframework-demo:run` | `gradlew.bat :dframework-demo:run` |
| Run the JavaFX showcase | `./gradlew :dframework-fx-demo:run` | `gradlew.bat :dframework-fx-demo:run` |
| Run all tests | `./gradlew test` | `gradlew.bat test` |
| Run only the JavaFX library's tests | `./gradlew :dframework-fx:test` | `gradlew.bat :dframework-fx:test` |

The colon in `:dframework-fx-demo:run` means "the `run` task of the module `dframework-fx-demo`".

The first build downloads Gradle 9.7.1 and the libraries, so it needs the internet and takes a minute or two. Later builds are quicker.

To stop a running showcase, close its window (it will ask "Are you sure?") or press Ctrl+C in the terminal that started it.

**Where the test reports are:** each module writes an HTML report to `<module>/build/reports/tests/test/index.html`, for example `dframework-fx/build/reports/tests/test/index.html`. Open it in a browser.

At `1f8f6e9`, the build ran 387 tests with no failures and one skip (a DNS Dig test that needs the `dig` program, which isn't installed on every machine).

## 9. Hands-on exercise (local scratch branch only)

You will run both showcases side by side, compare them, change the JavaFX window, see the change, and then put it back. Nothing is pushed to GitHub.

### Part A. Make a scratch branch

In a Terminator terminal on the Zorin VM, in your dframework clone:

1. `git fetch origin` brings down Claudelet's latest branches without changing your files.
2. `git status` checks you have no unsaved changes of your own. If it lists changed files, stop and tell me before going on.
3. `git switch -c scratch/lesson-01 1f8f6e9` makes a new local branch called `scratch/lesson-01`, starting at the pinned commit, and moves you onto it.
4. `git branch --show-current` should print `scratch/lesson-01`.

### Part B. Build and run both showcases

5. `./gradlew build` builds everything and runs the tests. Look for `BUILD SUCCESSFUL` at the end.
6. `./gradlew :dframework-demo:run` opens the Swing showcase.
7. Open a **second** Terminator tab or window, go to the same folder, and run `./gradlew :dframework-fx-demo:run` to open the JavaFX showcase.
8. Put the two windows side by side and write down:
   - which screens are in each Outlook bar (the Swing one has more Showcase screens, plus Tracker 2 and Admin groups);
   - which plugins appear in each (Swing has DNS Dig, the Git Browser and Time in Java; JavaFX has DNS Dig);
   - what the status bar at the bottom says. The JavaFX one also shows the JavaFX version, which is handy for lesson 2.

### Part C. Change the JavaFX window

9. Open `dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java` in your editor.
10. Find the `DStage.builder()` call in `start`. Change `.title("DFramework for JavaFX")` to `.title("Dale's JavaFX lesson 1")`, and change `.size(820, 560)` to `.size(1000, 700)`.
11. Close the JavaFX showcase if it is still open, then run `./gradlew :dframework-fx-demo:run` again. Gradle rebuilds only what changed.
12. Look at the title bar.

   **One catch:** the builder also calls `.rememberBounds("fxdemo.main")`, which reopens the window at the size and position it had last time. If you have run the demo before, the size may not change. Move or resize the window, close it, and run it again to see remembering at work. A fresh machine, or cleared saved settings, will show the new size straight away.

### Part D. Put it back and discard the scratch branch

13. `git status` shows `FxDemoApp.java` as modified.
14. `git diff` shows your change line by line.
15. `git restore dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java` puts the file back as it was at `1f8f6e9`.
16. `git switch main` (or whichever branch you were on before) leaves the scratch branch.
17. `git branch -D scratch/lesson-01` deletes the scratch branch. It only existed on your machine, so nothing on GitHub changes.

If you would rather keep the scratch branch for the chat walkthrough, skip steps 16 and 17.

## 10. What can go wrong in this lesson

**The JDK is not 21.**
The build needs Java 21. Check with `java -version` and `echo $JAVA_HOME` in Terminator (on Windows: `echo %JAVA_HOME%`). A build error mentioning a toolchain, or "invalid source release", usually means the wrong Java. Point `JAVA_HOME` at a JDK 21.

**There is no display.**
The showcases need a screen. The JavaFX tests start JavaFX and skip themselves if they can't (the same way `DFrameTest` does in Swing). If you see many *skipped* JavaFX tests, check you are running on the VM's desktop, not over a session without a screen.

**The module-path flag.**
The JavaFX demo runs from Java's module path, not the classpath. Its build file adds `--add-modules=ALL-MODULE-PATH` so that plugins and the Claude assistant are loaded, including outside libraries that nothing names directly. Without it, the demo starts, but "Explain with AI" in DNS Dig fails when it looks for the assistant's library. We cover this properly in lesson 2. If you see it, don't fix it here; just note it.

**Build failure or run-time failure?**
- A **build failure** stops before anything runs. Gradle prints `BUILD FAILED` and names the task, for example `:dframework-fx:compileJava` (a compile error) or `:dframework-fx:test` (a failed test).
- A **run-time failure** happens after `BUILD SUCCESSFUL`, once the app is running. Look in the terminal that started the app for a stack trace.

## 11. Files for our chat walkthrough

After you have read this, we will go through these in chat, in this order:

1. `README.md` (the module table).
2. `settings.gradle.kts` (the list of modules).
3. `dframework-core/src/main/java/module-info.java` (core depends on neither toolkit).
4. `dframework-demo/src/main/java/com/dframework/demo/DemoApp.java` (the Swing start-up).
5. `dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java` (the JavaFX start-up).
6. `dframework-fx/src/main/java/com/dframework/fx/DStage.java` (the builder, the Scene and showing).
7. `docs/TECHNICAL_MANUAL.md`, section 3 (Architecture) and section 10 (Roadmap, Phase 3: JavaFX).

Bring your notes from Part B of the exercise, and anything that surprised you.
