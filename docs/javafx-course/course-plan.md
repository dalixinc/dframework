# JavaFX Training Course: Plan and Outline

*For Dale (Dalix), Game Director. Written by Quartus, Project Director.*

*Prepared Wednesday 9 December 2026, about 5 PM ET. This is the plan only, not the lessons themselves.*

*Code this plan is based on: dframework branch `fx-breadcrumbs`, commit `1f8f6e9` ("Add breadcrumbs for JavaFX"). `main` is at `3b169a7`. Every file named below was checked to exist at `1f8f6e9`.*

---

## Contents

1. The course goal and how it is organised
2. Swing-to-JavaFX mapping table (the course's reference)
3. The lessons (13 in all)
4. Appendix: the debugging toolkit
5. Capstone ideas
6. Setup on the Zorin VM and on Behemoth
7. Tying each lesson to a git commit

---

## 1. The course goal and how it is organised

### The goal

Dale is a strong, experienced Swing programmer who knows very little JavaFX. Claudelet is porting DFramework from Swing to JavaFX 21, using AtlantaFX themes. The goal of this course is **not** to make Dale a JavaFX application builder from scratch. It is to make him a **confident reader, debugger and committer** of the JavaFX code in dframework, so he can:

- read a JavaFX pull request from Claudelet and understand what it does and why;
- spot the JavaFX-specific traps (the wrong thread, a binding that stops updating, a style that doesn't apply, a layout that squeezes, a module-path error, a JavaFX version slip);
- run the JavaFX showcase and the JavaFX tests himself, and change things safely on a scratch branch;
- eventually port a small Swing component to JavaFX himself, for Claudelet to review.

Every lesson is grounded in the project's own code. For almost everything there is a Swing class and its JavaFX twin, so each lesson starts from what Dale already knows and shows how the JavaFX version does the same job.

### How the course is organised

The course has **13 lessons**, grouped into four modules:

| Module | Lessons | Theme |
|---|---|---|
| A. Foundations | 1 to 4 | The shape of the project, the build and module path, windows, layout |
| B. Threads, input and style | 5 to 8 | The JavaFX thread and background work, text fields, themes and CSS |
| C. Components | 9 to 12 | Tables, timers and popups, navigation components, plugins and modules |
| D. Debugging and review | 13 | The debugging toolkit as a lesson, leading into the capstone |

Each lesson has three parts, in this order:

1. **A training document.** A plain markdown file with a simple diagram (plain text or a simple drawn picture, no icons) and a nuts-and-bolts explanation of the JavaFX idea, always compared with the Swing idea it replaces. It names the exact commit it describes.
2. **A file-by-file walkthrough in chat.** Quartus walks Dale through the real repo files listed for the lesson, one file at a time, Swing twin first and JavaFX twin second, answering questions as they come.
3. **A hands-on exercise.** Dale runs, breaks or fixes something himself. Every exercise happens on a **local scratch branch** (for example `scratch/lesson-05`), never pushed to GitHub. Throwing the branch away afterwards undoes everything.

Suggested pace: one lesson at a sitting, or two if they are short. Lesson 13 and the debugging toolkit appendix can be read early, as soon as Dale wants to start poking at the code; the appendix repeats it so it is easy to find.

### House rules for the exercises

- Work in a separate local clone or worktree, so Claudelet's branches are untouched.
- Make a scratch branch before changing anything: `git switch -c scratch/lesson-05 1f8f6e9`.
- Never commit to `main` or to Claudelet's branches, and never push. Dale decides what goes to GitHub.
- If an exercise goes wrong, `git status` shows what changed and `git restore .` puts every tracked file back as it was at the last commit. (Section 7 explains these.)

---

## 2. Swing-to-JavaFX mapping table

This table is the course's reference. Keep it to hand while reading pull requests.

| Swing (what Dale knows) | JavaFX (what it becomes) | Where to see it in dframework | Lesson |
|---|---|---|---|
| `JFrame`, `DFrame` | `Stage` (the window) holding a `Scene` (which holds the content); `DStage` | `dframework-fx/.../DStage.java`, `dframework-swing/.../DFrame.java` | 3 |
| `main` calling `SwingUtilities.invokeLater` to show the window | A class extending `Application`, started with `launch`; JavaFX calls its `start(Stage)` | `dframework-fx-demo/.../FxDemoApp.java`, `dframework-demo/.../DemoApp.java` | 3 |
| `JPanel` | `Pane` and its subclasses | Throughout `dframework-fx` | 4 |
| Layout managers (`BorderLayout`, `GridBagLayout`, `BoxLayout`, `CardLayout`) | Layout panes: `BorderPane`, `GridPane`, `VBox` and `HBox`, `StackPane` | `FxDemoApp.java` (uses all of these) | 4 |
| `JSplitPane`; `DCollapsiblePane.splitBelow` | `SplitPane`; `Splits.detailsBelow` | `dframework-fx/.../layout/Splits.java` | 4 |
| `DocumentFilter` | `TextFormatter` | JavaFX `DTextField.java` | 7 |
| `PropertyChangeListener` (for example `INPUT_VALID_PROPERTY`) | Properties and bindings (`validProperty()`) | JavaFX `DTextField.java`, `DTextFieldTest.validityIsAPropertyAButtonCanBeBoundTo` | 6 |
| Swing event thread (the Event Dispatch Thread) and `SwingUtilities.invokeLater` | JavaFX Application Thread and `Platform.runLater` | `FxThemeManager.java` (throws an error when called off the thread), `DToast.java` (switches to the thread itself) | 5 |
| `SwingWorker` | `javafx.concurrent.Task` | `FxExplainPane.java`, `dframework-dig-fx/.../DigView.java` | 5 |
| `UIManager` and FlatLaf look and feels | Style sheets (CSS), pseudo-classes and AtlantaFX themes; `Application.setUserAgentStylesheet` | `FxTheme.java`, `FxThemeManager.java`, `dframework-fx.css` | 8 |
| `TableModel` and `RowSorter` | `ObservableList`, wrapped in a `FilteredList` and then a `SortedList` | `DTableView.java` | 9 |
| `javax.swing.Timer` | `PauseTransition` (wait, then do something once) and `Timeline` (repeat) | `DSearchField.java` (debounce), `DToast.java` (auto-close and fade) | 10 |
| `JOptionPane` | `Alert` | `DStage.java` (the "are you sure?" on close) | 3 and 10 |
| `ServiceLoader` with a `META-INF/services` file | `ServiceLoader`, declared in `module-info.java` with `uses` and `provides` | `FxPlugin.java`, `FxPluginHost.java`, `dframework-dig-fx/src/main/java/module-info.java` | 12 |
| Classpath | Module path, with `--add-modules=ALL-MODULE-PATH` for the JavaFX demo | `dframework-fx-demo/build.gradle.kts` | 2 and 12 |
| Swing tests that skip without a display | JavaFX tests through `FxToolkit` (`Platform.startup` and `onFx`) | `dframework-fx/src/test/java/com/dframework/fx/FxToolkit.java` | 13 |
| Painting a component offscreen to an image | `Scene.snapshot` | Mentioned in `docs/TECHNICAL_MANUAL.md` (the JavaFX spike findings); the scratch harness itself is not in the repo | 13 |

Smaller differences worth knowing:

- Swing's `setEnabled(false)` becomes JavaFX's `setDisable(true)`, and the property is `disableProperty()`.
- A Swing component's `doLayout` becomes a JavaFX `Region` with its own `layoutChildren` (the JavaFX `DBreadcrumbBar`).
- Swing's `scrollRectToVisible` has no JavaFX equivalent; the JavaFX `DOutlookBar` works out the scroll position itself.

---

## 3. The lessons

Each lesson lists: what Dale will be able to do afterwards, the key ideas, the Swing concepts it builds on, the exact files to walk through, a hands-on exercise, and the debugging focus.

### Module A. Foundations

#### Lesson 1. The shape of DFramework today

**Afterwards, Dale will be able to:** name every module in the build, say which ones are Swing, which are JavaFX and which are shared, and explain why the shared logic lives in `dframework-core`.

**Key ideas:**
- One Gradle build, many modules. Core uses neither toolkit, so a validator, an input filter or the audit log behaves the same in both.
- The pattern of "a Swing twin and a JavaFX twin": for example `dframework-dig` (Swing) and `dframework-dig-fx` (JavaFX) share `dframework-dig-core`.
- How far the JavaFX port has got, and what is still missing (a JavaFX `DToggleSwitch`, a busy overlay, a collapsible pane, a commit graph, and JavaFX versions of the Git Browser and Time in Java).

**Swing concepts it builds on:** the Swing library Dale already knows, as the yardstick for the port.

**Files to walk through:**
- `README.md` (the module table)
- `settings.gradle.kts` (the list of modules)
- `docs/TECHNICAL_MANUAL.md`, section 3 (Architecture) and section 10 (Roadmap, Phase 3: JavaFX)

**Diagram for the document:** the module map: core in the middle, Swing modules on the left, JavaFX modules on the right, shared engines (`dframework-dig-core`, `dframework-ai`) underneath.

**Hands-on exercise:** on a scratch branch, build everything and run both showcases side by side:
1. `./gradlew build`
2. `./gradlew :dframework-demo:run` (Swing)
3. `./gradlew :dframework-fx-demo:run` (JavaFX)

Then list which screens and plugins appear in each, and note the gaps. No code changes.

**Debugging focus:** telling a build failure (a compile error or a failed test) from a run-time failure (the app starts, then throws). Where Gradle puts the test reports: `<module>/build/reports/tests/test/index.html`.

#### Lesson 2. The build, the module path and the JavaFX version pin

**Afterwards, Dale will be able to:** explain what `module-info.java` does, why the JavaFX demo adds `--add-modules=ALL-MODULE-PATH`, and why the build forces JavaFX to version 21.

**Key ideas:**
- Java's module system: each module declares what it `requires` and what it `exports`. `requires transitive` passes a dependency on to whoever uses the module.
- The classpath (Swing) against the module path (JavaFX). JavaFX supports running from the module path.
- Automatic modules: jars without a `module-info.java`, such as AtlantaFX and the Anthropic Java SDK. If nothing `requires` them, they are left out unless `--add-modules=ALL-MODULE-PATH` is given. This is why the Claude assistant once failed to load in the JavaFX demo.
- The JavaFX version pin: AtlantaFX 2.1.0 was built against JavaFX 23, and Gradle picks the highest version it sees, so the first distribution quietly shipped JavaFX 23. The convention plugin now holds every JavaFX jar at the version in the version catalogue.

**Swing concepts it builds on:** the classpath, and jar dependencies in general.

**Files to walk through:**
- `gradle/libs.versions.toml` (the versions: JavaFX 21, AtlantaFX 2.1.0)
- `buildSrc/src/main/kotlin/dframework.java-conventions.gradle.kts` (the pin, with its comment)
- `dframework-fx/build.gradle.kts` (picks the JavaFX jars for this operating system)
- `dframework-fx-demo/build.gradle.kts` (the `--add-modules=ALL-MODULE-PATH` line)
- `dframework-core/src/main/java/module-info.java`, `dframework-fx/src/main/java/module-info.java`, `dframework-fx-demo/src/main/java/module-info.java`, `dframework-dig-fx/src/main/java/module-info.java`
- `docs/TECHNICAL_MANUAL.md`, "The JavaFX spike: findings" and "Known limitations"

**Diagram:** classpath against module path, and how a plugin module and an automatic module get pulled in.

**Hands-on exercise (scratch branch only):**
1. Run `./gradlew :dframework-fx-demo:dependencies --configuration runtimeClasspath` and find the `org.openjfx` lines; check they all say 21.
2. Comment out the pin in the convention plugin, run the same command again, and see whether a newer JavaFX appears. Then undo with `git restore .`.
3. Remove `--add-modules=ALL-MODULE-PATH` from `dframework-fx-demo/build.gradle.kts`, run the JavaFX demo, open DNS Dig and try "Explain with AI". Read the error. Undo.

**Debugging focus:**
- "module not found" and "package ... is not visible" errors at start-up.
- A class that loads and then fails with `NoClassDefFoundError` for a class in an automatic module.
- Checking which JavaFX version is really in use: the JavaFX demo's status bar shows "JavaFX" and its version.

#### Lesson 3. Windows: from JFrame and DFrame to Stage, Scene and DStage

**Afterwards, Dale will be able to:** read the start-up of a JavaFX app, explain the Stage and Scene split, and follow `DStage`'s builder, close actions and remembered window position.

**Key ideas:**
- Swing: one `JFrame` is the window and holds the content. JavaFX: a `Stage` is the window, and it holds one `Scene`, which holds the root of the content.
- A JavaFX app extends `Application`. JavaFX starts the thread and calls `start(Stage)`; `stop()` runs on exit (the demo uses it to shut down its plugins).
- `DStage` extends `Stage` and copies `DFrame`'s fluent builder, icons, `CloseAction` and `rememberBounds`. The builder creates the `Scene` from the content.
- The close button: JavaFX sends a `WINDOW_CLOSE_REQUEST` event, and `event.consume()` cancels it.
- The confirmation question uses JavaFX's `Alert` in place of `JOptionPane`.

**Swing concepts it builds on:** `DFrame`, `CloseAction`, `WindowMemory`, window listeners.

**Files to walk through:**
- Swing: `dframework-swing/src/main/java/com/dframework/swing/DFrame.java`, `dframework-demo/src/main/java/com/dframework/demo/DemoApp.java`
- JavaFX: `dframework-fx/src/main/java/com/dframework/fx/DStage.java`, `dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java`
- Shared: `dframework-core/src/main/java/com/dframework/core/CloseAction.java`
- Tests: `dframework-fx/src/test/java/com/dframework/fx/DStageTest.java`

**Diagram:** Swing `JFrame` with its content pane, beside JavaFX `Stage`, then `Scene`, then root node.

**Hands-on exercise (scratch branch):** in `FxDemoApp.java`, change the close action to `CloseAction.CONFIRM_DISPOSE` and change the size; run the demo, close it, reopen it and see whether the remembered position wins over the size. Then give the builder no size and see what happens. Undo.

**Debugging focus:**
- A window that doesn't appear because `show()` was never called.
- Code that touches the scene before it exists (a node's `getScene()` is empty until it is in a scene).
- Remembered bounds opening on a screen that is no longer connected (the code checks for this and centres instead).

#### Lesson 4. Layout: from layout managers to layout panes

**Afterwards, Dale will be able to:** look at a JavaFX screen and name the panes that lay it out, predict which parts grow and shrink, and diagnose a squeezed layout.

**Key ideas:**
- Swing separates the container from its layout manager. JavaFX builds the layout into the pane: `BorderPane` (top, bottom, left, right, centre), `GridPane` (rows and columns), `VBox` and `HBox` (a column or a row), `StackPane` (layers, used like `CardLayout`).
- Every JavaFX node has a minimum, preferred and maximum size. Layouts shrink children towards their minimum, and a label that may shrink shows "..." (this is how "Na..." and "St..." appeared in DNS Dig).
- Growing: `GridPane.setHgrow`, `HBox.setHgrow` and `Priority.ALWAYS`. Refusing to shrink: `setMinWidth(Region.USE_PREF_SIZE)`.
- Splits: `SplitPane`, and `Splits.detailsBelow`, which keeps a details pane (such as "Under the hood") to at most a share of the height.
- Custom layout: the JavaFX `DBreadcrumbBar` is a `Region` with its own `layoutChildren`.

**Swing concepts it builds on:** `BorderLayout`, `GridBagLayout`, `BoxLayout`, `CardLayout`, `JSplitPane`, minimum and preferred sizes.

**Files to walk through:**
- `dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java` (the root `BorderPane`, the `StackPane` of screens, the Fields form's `GridPane`)
- `dframework-fx-demo/src/main/java/com/dframework/fxdemo/CallsPage.java`
- `dframework-dig-fx/src/main/java/com/dframework/dig/fx/DigView.java` (the fixed-width labels and buttons, and `Splits.detailsBelow`)
- `dframework-fx/src/main/java/com/dframework/fx/layout/Splits.java`
- Swing: `dframework-swing/src/main/java/com/dframework/swing/panel/DCollapsiblePane.java`
- `docs/TECHNICAL_MANUAL.md`, "Visual verification" (the list of squeezes found)

**Diagram:** a window divided by a `BorderPane`, with arrows showing which region takes spare space; a second picture of a label shrinking to "...".

**Hands-on exercise (scratch branch):**
1. In `DigView.java`, remove the `setMinWidth(Region.USE_PREF_SIZE)` lines that keep labels and buttons at their preferred width.
2. Run the JavaFX demo, open DNS Dig and make the window narrow. Watch the labels shrink.
3. Put the lines back (`git restore .`) and compare.

**Debugging focus:**
- Layouts squeezing: look for a missing grow setting, or a minimum width that is zero or that ratchets up (the search box bug in `DTableViewTest.paneCanShrinkAfterBeingLaidOutWide`).
- Sizes read before layout has happened (a node's width is 0 until it has been laid out). `Splits.fit` guards against this.
- Laying out in a scene that is never shown, as the tests do, to check sizes without a window.

### Module B. Threads, input and style

#### Lesson 5. Threads: the JavaFX Application Thread, and background work with Task

**Afterwards, Dale will be able to:** say which thread any piece of JavaFX code runs on, recognise a wrong-thread error in a stack trace, and read a `Task` that does work in the background and reports back on the JavaFX thread.

**Key ideas:**
- JavaFX, like Swing, has one thread that may touch the screen: the **JavaFX Application Thread**. `Platform.runLater` is the JavaFX `SwingUtilities.invokeLater`.
- Swing often copes quietly with the wrong thread; JavaFX is stricter. `FxThemeManager.apply` checks with `Platform.isFxApplicationThread()` and throws `IllegalStateException: Apply themes on the JavaFX application thread`. Swing's `ThemeManager.apply` switches to the right thread itself.
- `DToast` shows both styles: it is safe from any thread because it calls `Platform.runLater` when needed.
- Background work: JavaFX's `Task` replaces `SwingWorker`. Its `call()` runs on a background thread; `setOnSucceeded`, `setOnFailed` and `setOnCancelled` run on the JavaFX thread. Streamed output comes back through `Platform.runLater`.

**Swing concepts it builds on:** the Swing event thread, `invokeLater`, `SwingWorker`, `DBusyPanel`.

**Files to walk through:**
- `dframework-fx/src/main/java/com/dframework/fx/theme/FxThemeManager.java`
- `dframework-fx/src/main/java/com/dframework/fx/notify/DToast.java` (the `show()` method of its builder)
- `dframework-fx/src/main/java/com/dframework/fx/ai/FxExplainPane.java` (the `Task`)
- `dframework-dig-fx/src/main/java/com/dframework/dig/fx/DigView.java` (running `dig` in a `Task`)
- `dframework-fx/src/main/java/com/dframework/fx/command/DCommandPalette.java` (running a command after the palette has closed)
- Swing: `dframework-swing/src/main/java/com/dframework/swing/ai/DExplainPane.java`, `dframework-swing/src/main/java/com/dframework/swing/theme/ThemeManager.java`
- `docs/TECHNICAL_MANUAL.md`, section 5.1 (Threading)

**Diagram:** two threads side by side, the JavaFX thread and a worker thread, with arrows for `Platform.runLater` carrying results back.

**Hands-on exercise (scratch branch):**
1. In `FxDemoApp.start`, wrap the first `FxThemeManager.apply(theme)` in `new Thread(() -> ...).start()`. Run the demo and read the error and its stack trace. Note the thread name at the top of the trace.
2. Undo, then do the same in the Swing demo with `ThemeManager.apply`, and see that Swing copes.
3. In a test, add a temporary test that calls a JavaFX method from the test thread, and see how the failure reads.

**Debugging focus:**
- Wrong-thread errors: `IllegalStateException: Not on FX application thread` from JavaFX itself, or DFramework's own message.
- A screen that doesn't update until something else happens, because an update was made on a worker thread.
- A `Task` that never starts because nothing starts its thread.

#### Lesson 6. Properties and bindings, instead of listeners

**Afterwards, Dale will be able to:** read a binding, tell a one-way binding from a two-way one, and work out why a binding has stopped updating.

**Key ideas:**
- A JavaFX **property** is a value that can be watched and bound. Most JavaFX controls expose them (`textProperty()`, `disableProperty()`).
- A **binding** ties one property to an expression built from others, and keeps it up to date automatically.
- Example from the demo: the Submit button is disabled by `submit.disableProperty().bind(allValid.not())`, where `allValid` combines the three fields' `validProperty()`. In Swing this needed a `PropertyChangeListener` per field.
- Listeners still exist (`addListener`) for when something must *happen*, not just change value.
- Custom properties: `DTextField` makes its own `validProperty()` with a `ReadOnlyBooleanWrapper`.

**Swing concepts it builds on:** `PropertyChangeListener`, `firePropertyChange`, `INPUT_VALID_PROPERTY`, `Observable` and observers.

**Files to walk through:**
- Swing: `dframework-swing/src/main/java/com/dframework/swing/field/DTextField.java`
- JavaFX: `dframework-fx/src/main/java/com/dframework/fx/field/DTextField.java`
- `dframework-fx-demo/src/main/java/com/dframework/fxdemo/FxDemoApp.java` (the `allValid` binding)
- `dframework-fx/src/main/java/com/dframework/fx/table/DTableView.java` (bindings for the row counts and the placeholder text)
- Tests: `dframework-fx/src/test/java/com/dframework/fx/DTextFieldTest.java` (`validityIsAPropertyAButtonCanBeBoundTo`)
- `docs/TECHNICAL_MANUAL.md`, "JavaFX bindings beat Swing listeners"

**Diagram:** three fields' valid properties feeding an "and" binding, feeding the button's disabled property.

**Hands-on exercise (scratch branch):**
1. Run `./gradlew :dframework-fx:test --tests com.dframework.fx.DTextFieldTest`.
2. In `FxDemoApp.form`, replace the binding with a plain `submit.setDisable(...)` call made once at start-up. Run the demo and see the button never change.
3. Then try setting a value directly on a bound property (for example calling `setDisable` while it is bound) and read the error about a bound value.
4. Undo.

**Debugging focus:**
- A binding that won't update: the binding was replaced by a direct `set`, the source property was swapped for another object, or a listener was added to the wrong property.
- "A bound value cannot be set" when code tries to set a property that is bound.

#### Lesson 7. Text fields: TextFormatter instead of DocumentFilter

**Afterwards, Dale will be able to:** follow how the JavaFX `DTextField` filters typing and pastes, validates, and shows errors only after the user has left the field.

**Key ideas:**
- `TextFormatter` is JavaFX's hook for vetoing edits. It sees typing, pastes and `setText` alike, as the Swing `DocumentFilter` did.
- Returning `null` from the filter vetoes the change.
- Paste tidying (dropping a trailing newline) happens in the same filter, before the input filter sees the text.
- The rules themselves, `Validator`, `InputFilter` and `PasteCleaners`, are in core and shared with Swing.
- The error state is a CSS **pseudo-class** (`:danger`), turned on with `pseudoClassStateChanged`.

**Swing concepts it builds on:** `DocumentFilter`, `Document`, input verification.

**Files to walk through:**
- Swing: `dframework-swing/src/main/java/com/dframework/swing/field/DTextField.java`
- JavaFX: `dframework-fx/src/main/java/com/dframework/fx/field/DTextField.java`
- Core: `dframework-core/src/main/java/com/dframework/core/field/InputFilter.java`, `Validator.java`, `PasteCleaners.java`
- Tests: `dframework-fx/src/test/java/com/dframework/fx/DTextFieldTest.java`, Swing `dframework-swing/src/test/java/com/dframework/swing/field/DTextFieldPasteTest.java`

**Diagram:** a keystroke or paste passing through the paste cleaner, then the input filter, then into the text, then validation.

**Hands-on exercise (scratch branch):**
1. In the JavaFX `DTextField.filter`, change `return null;` to `return change;`.
2. Run `./gradlew :dframework-fx:test --tests com.dframework.fx.DTextFieldTest` and see which tests fail and why.
3. Run the demo and type letters into the Age field.
4. Undo.

**Debugging focus:**
- A filter that lets bad input through (returns the change instead of `null`).
- A paste rejected whole because the tidying step was skipped.
- Errors showing before the user has visited the field (the `touched` flag).

#### Lesson 8. Style: CSS, pseudo-classes and AtlantaFX themes

**Afterwards, Dale will be able to:** read `dframework-fx.css`, explain how a theme is switched live, and work out why a style doesn't apply.

**Key ideas:**
- JavaFX styles controls with **CSS** (Cascading Style Sheets), the same kind of style language web pages use. AtlantaFX is a set of themes written in it, the JavaFX counterpart of FlatLaf.
- A **style class** (such as `.d-outlook-item`) marks what a rule applies to. A **pseudo-class** (such as `:hover`, `:selected`, `:danger`) marks a state.
- Switching theme: `Application.setUserAgentStylesheet` restyles every open window in one call. Swing needed `SwingUtilities.updateComponentTreeUI` to walk the component tree.
- Inline styles (`setStyle`) beat style sheets. The focus highlight uses this, setting AtlantaFX's colour variables (`-color-bg-default`) and Modena's (`-fx-control-inner-background`).
- Looked-up colours (such as `-d-highlight`) let one rule change colour per theme or per item.
- AtlantaFX's own controls only draw properly in AtlantaFX themes: its `ToggleSwitch` is invisible under Modena. That is why DFramework needs its own JavaFX `DToggleSwitch`.

**Swing concepts it builds on:** `UIManager`, look and feels, FlatLaf, client properties.

**Files to walk through:**
- `dframework-fx/src/main/java/com/dframework/fx/theme/FxTheme.java`, `FxThemeManager.java`
- `dframework-fx/src/main/resources/com/dframework/fx/dframework-fx.css`
- `dframework-fx/src/main/java/com/dframework/fx/field/DTextField.java` (the `DANGER` pseudo-class and the focus style)
- `dframework-fx/src/main/java/com/dframework/fx/nav/DOutlookBar.java` (its `SELECTED` pseudo-class and custom colours)
- Swing: `dframework-swing/src/main/java/com/dframework/swing/theme/ThemeManager.java`, `DTheme.java`
- `docs/TECHNICAL_MANUAL.md`, section 6.10 (`DOutlookBar`, the JavaFX twin) and the spike findings

**Diagram:** the order of precedence: user-agent theme at the bottom, the component's own style sheet, then inline style on top; and a node with a style class and a pseudo-class marked.

**Hands-on exercise (scratch branch):**
1. In `dframework-fx.css`, misspell `.d-text-field:danger` (for example `.d-textfield:danger`).
2. Run the JavaFX demo, choose Theme, then Modena, type nothing in Name, press Submit or leave the field, and see the error outline missing. Switch to Primer Light and see AtlantaFX draw it anyway.
3. Undo.

**Debugging focus:**
- CSS that doesn't apply: a misspelt style class, a style sheet not added to the node or scene (`getStylesheets().add(...)`), a more specific rule or an inline style winning, or a theme that styles the same thing differently.
- Colours left over from the old theme after a theme change (a recorded bug: highlights keeping the old theme's colour).
- Style class names starting with `-fx-` are properties; names starting with a single dash are looked-up colours.

### Module C. Components

#### Lesson 9. Tables: ObservableList, FilteredList and SortedList

**Afterwards, Dale will be able to:** trace how rows get from the source list to the screen through the filter and the sort, and read `DTableView` against the Swing `DTable`.

**Key ideas:**
- Swing: a `TableModel` holds the data and a `RowSorter` sorts and filters the view. JavaFX: the data is an `ObservableList`; a `FilteredList` wraps it, and a `SortedList` wraps that. The sorted list's comparator is bound to the table's, which is what header sorting expects.
- Changes to the source list show up automatically, because the list is observable.
- The filter syntax (words, phrases, exclusions, `status:open`) is core's `TableFilter`, shared by both toolkits.
- Columns are built with `DTableView.column(title, value)`, using a function that picks the value from each row.
- `DTablePane` adds the search box and the "12 of 300 rows" count.
- The search box, `DSearchField`, has its own **skin** (the part that draws a control) to add the magnifier and clear button.

**Swing concepts it builds on:** `TableModel`, `RowSorter`, `TableRowSorter`, cell renderers.

**Files to walk through:**
- Swing: `dframework-swing/src/main/java/com/dframework/swing/table/DTable.java`, `DTablePanel.java`
- JavaFX: `dframework-fx/src/main/java/com/dframework/fx/table/DTableView.java`, `DTablePane.java`, `dframework-fx/src/main/java/com/dframework/fx/field/DSearchField.java`
- Core: `dframework-core/src/main/java/com/dframework/core/table/TableFilter.java`
- Demo: `dframework-fx-demo/src/main/java/com/dframework/fxdemo/CallsPage.java`
- Tests: `dframework-fx/src/test/java/com/dframework/fx/table/DTableViewTest.java`
- `docs/TECHNICAL_MANUAL.md`, section 6.8 (`DTable`, the JavaFX twin)

**Diagram:** source `ObservableList`, then `FilteredList`, then `SortedList`, then `TableView`.

**Hands-on exercise (scratch branch):**
1. In `DTableView.setSourceItems`, comment out `sorted.comparatorProperty().bind(comparatorProperty());`.
2. Run `./gradlew :dframework-fx:test --tests com.dframework.fx.table.DTableViewTest` and see whether `sortsByHeaderAndKeepsFilteringRowsAddedLater` fails.
3. Run the demo, open Calls and click a column header.
4. Undo.

**Debugging focus:**
- Rows that don't update: the code changed a plain `ArrayList` rather than the observable list, or replaced the source without calling `setSourceItems`.
- Sorting that stops working because the comparator binding was lost when the source changed.
- Columns sized in the default font before the theme's font exists (a recorded bug in the Calls screen).

#### Lesson 10. Timers, popups and dialogs: PauseTransition, toasts and Alert

**Afterwards, Dale will be able to:** read the timing in the search box and the toasts, and understand how JavaFX popups float above a window.

**Key ideas:**
- `javax.swing.Timer` becomes JavaFX animation classes: `PauseTransition` waits and then runs something once; `Timeline` can repeat; `FadeTransition` fades.
- Debounce: the search box waits for a pause in typing before it searches, so a large table isn't re-filtered on every key.
- Toasts are `Popup` windows owned by the main window, so they float above the scene without wrapping the app's root. A popup is larger than the toast (room for its shadow), so toasts are anchored by their own corner.
- `Alert` replaces `JOptionPane`; `showAndWait` waits for the answer.

**Swing concepts it builds on:** `javax.swing.Timer`, `JWindow` and layered panes for toasts, `JOptionPane`.

**Files to walk through:**
- JavaFX: `dframework-fx/src/main/java/com/dframework/fx/field/DSearchField.java`, `dframework-fx/src/main/java/com/dframework/fx/notify/DToast.java`, `dframework-fx/src/main/java/com/dframework/fx/DStage.java` (the `Alert`)
- Swing: `dframework-swing/src/main/java/com/dframework/swing/notify/DToast.java`, `dframework-swing/src/main/java/com/dframework/swing/field/DSearchField.java`
- Tests: `dframework-fx/src/test/java/com/dframework/fx/notify/DToastTest.java`

**Diagram:** a timeline of typing, the pause, then the search firing; and a window with a toast popup floating over its bottom-right corner.

**Hands-on exercise (scratch branch):**
1. In the JavaFX `DSearchField`, make the debounce delay zero, and in the demo's Calls screen type quickly to feel the difference. Undo.
2. In `DToast`, look at how the toast is anchored; read `DToastTest.stacksUpwardsFromTheCornerAndClosesWhenDismissed` to see how the position is checked.

**Debugging focus:**
- A timer that fires too often (no debounce) or never (never started, or restarted on every key).
- Popups in the wrong place, or left behind when the window closes.
- An `Alert` without an owner appearing behind the main window.

#### Lesson 11. Navigation: the Outlook bar, breadcrumbs and the command palette

**Afterwards, Dale will be able to:** review the three newest JavaFX navigation components, each against its Swing twin, and understand the keyboard and popup tricks they use.

**Key ideas:**
- **Outlook bar:** a `BorderPane` with group headers above and below, and each group's `ScrollPane` in one `StackPane`. Items are focusable `VBox`es, not buttons, with a `:selected` pseudo-class.
- **Breadcrumbs:** a custom `Region`; the folding rule is core's `BreadcrumbFolding`, shared with Swing. The path is a property holding a new list on every change.
- **Command palette:** opened with Ctrl+Shift+P or F1 through an event filter on the window; shown in a `Popup`. Ranking is core's `CommandSearch`. A recorded bug: running a check menu item from the palette didn't tick it, because in JavaFX the menu's skin does the ticking.
- These are the newest pieces, so this lesson is the most likely to move. Tie it to its commit (section 7).

**Swing concepts it builds on:** `DOutlookBar`, `DBreadcrumbBar`, `DCommandPalette`, key bindings (`InputMap` and `ActionMap`).

**Files to walk through:**
- JavaFX: `dframework-fx/src/main/java/com/dframework/fx/nav/DOutlookBar.java`, `dframework-fx/src/main/java/com/dframework/fx/nav/DBreadcrumbBar.java`, `dframework-fx/src/main/java/com/dframework/fx/command/DCommandPalette.java`, `Command.java`
- Swing: `dframework-swing/src/main/java/com/dframework/swing/nav/DOutlookBar.java`, `dframework-swing/src/main/java/com/dframework/swing/nav/DBreadcrumbBar.java`, `dframework-swing/src/main/java/com/dframework/swing/command/DCommandPalette.java`
- Core: `dframework-core/src/main/java/com/dframework/core/nav/BreadcrumbFolding.java`, `dframework-core/src/main/java/com/dframework/core/command/CommandSearch.java`, `FuzzyMatcher.java`
- Tests: `DOutlookBarTest.java`, `DBreadcrumbBarTest.java`, `DCommandPaletteTest.java` (all under `dframework-fx/src/test/java/com/dframework/fx/`)

**Diagram:** the demo window with the Outlook bar on the left, breadcrumbs above the centre, and the command palette floating over the top.

**Hands-on exercise (scratch branch):**
1. Run `./gradlew :dframework-fx:test --tests 'com.dframework.fx.command.*' --tests 'com.dframework.fx.nav.*'`.
2. Read `DCommandPaletteTest.runningACheckOrRadioItemTicksItAsAClickWould`, then find the code that ticks the item. Comment it out, rerun the test, and in the demo run "Classic Outlook Bar" from the palette. Undo.

**Debugging focus:**
- Keys that don't reach a control because something else handles them first (event filters against handlers, window against scene).
- Popups that lose focus or don't follow the window.
- Folding that happens too early or too late in a narrow bar.

#### Lesson 12. Plugins and modules: ServiceLoader, FxPlugin and the module path

**Afterwards, Dale will be able to:** explain how the JavaFX showcase finds DNS Dig without naming it, and diagnose a plugin that isn't found.

**Key ideas:**
- `ServiceLoader` finds implementations of an interface at run time. On the classpath it reads a `META-INF/services` file; on the module path it reads `provides ... with ...` in the plugin's `module-info.java`, and the host declares `uses`.
- The plugin interface is split: identity and lifecycle in core's `Plugin`; `FxPlugin` adds a JavaFX view.
- A plugin starts the first time it is shown. A plugin that fails shows its error in its own pane.
- The same plugin id in Swing and JavaFX means shared settings and audit records.
- The Claude assistant is found the same way, and needs `--add-modules=ALL-MODULE-PATH` (lesson 2).

**Swing concepts it builds on:** `DPlugin`, `DPluginHost`, `ServiceLoader`.

**Files to walk through:**
- Core: `dframework-core/src/main/java/com/dframework/core/plugin/Plugin.java`, `PluginEnvironment.java`, `PluginRuntime.java`
- JavaFX: `dframework-fx/src/main/java/com/dframework/fx/plugin/FxPlugin.java`, `FxPluginHost.java`, `FxPluginPane.java`, `FxPluginContext.java`
- Plugin: `dframework-dig-fx/src/main/java/com/dframework/dig/fx/DigPlugin.java`, `DigView.java`, `dframework-dig-fx/src/main/java/module-info.java`, `dframework-dig-fx/src/main/resources/META-INF/services/com.dframework.fx.plugin.FxPlugin`
- Swing: `dframework-swing/src/main/java/com/dframework/swing/plugin/DPlugin.java`, `DPluginHost.java`
- Tests: `dframework-fx/src/test/java/com/dframework/fx/plugin/FxPluginHostTest.java`, `dframework-dig-fx/src/test/java/com/dframework/dig/fx/DigPluginTest.java`

**Diagram:** the showcase asking `ServiceLoader`, which reads the plugin module's `provides` line and returns DNS Dig.

**Hands-on exercise (scratch branch):**
1. In `dframework-dig-fx/src/main/java/module-info.java`, comment out the `provides` line. Run the JavaFX demo and see DNS Dig missing from the Outlook bar. Undo.
2. Look at `FxPluginHostTest.aFailingPluginShowsItsErrorAndDisposeIsOnce` to see how a failing plugin is contained.

**Debugging focus:**
- A plugin not found: a missing `provides`, a missing services file, no public no-argument constructor, or the plugin module not on the module path (`runtimeOnly` in the demo's build file).
- Module-path errors at start-up (lesson 2).
- Logged messages: plugin loading failures are logged with `System.Logger` in `PluginEnvironment`.

### Module D. Debugging and review

#### Lesson 13. The debugging toolkit, and the capstone

**Afterwards, Dale will be able to:** run one test at a time, read a JavaFX stack trace, attach a debugger, inspect the scene, and carry out a capstone (section 5).

This lesson is the appendix in section 4, taught as a lesson: a document, then a walkthrough of `FxToolkit` and a couple of tests, then an exercise where Dale deliberately breaks something and finds it with each tool in turn.

**Files to walk through:**
- `dframework-fx/src/test/java/com/dframework/fx/FxToolkit.java`
- `dframework-fx/src/test/java/com/dframework/fx/DTextFieldTest.java`
- `dframework-fx/src/test/java/com/dframework/fx/nav/DBreadcrumbBarTest.java`

---

## 4. Appendix: the debugging toolkit

### 4.1 Running a single test with Gradle

From the repo root (on Windows, use `gradlew.bat` in place of `./gradlew`):

| What | Command |
|---|---|
| All tests | `./gradlew test` |
| All tests in one module | `./gradlew :dframework-fx:test` |
| One test class | `./gradlew :dframework-fx:test --tests com.dframework.fx.DTextFieldTest` |
| One test method | `./gradlew :dframework-fx:test --tests com.dframework.fx.DTextFieldTest.validityIsAPropertyAButtonCanBeBoundTo` |
| Several, by pattern | `./gradlew :dframework-fx:test --tests 'com.dframework.fx.nav.*'` |
| Force a rerun even if nothing changed | add `--rerun-tasks` |

The report is at `dframework-fx/build/reports/tests/test/index.html`. Open it in a browser; it shows each failure with its stack trace.

At `1f8f6e9`, the build ran 387 tests with no failures and one skip (a DNS Dig test that needs the `dig` program). 57 of those are JavaFX tests in `dframework-fx` and `dframework-dig-fx`.

**How the JavaFX tests work.** `FxToolkit.start()` starts JavaFX once with `Platform.startup`, and `FxToolkit.onFx(...)` runs the test's code on the JavaFX thread and waits for it (up to 10 seconds). Without a display the tests skip themselves. Many lay out a scene that is never shown, to check sizes without opening a window.

### 4.2 Reading stack traces from the JavaFX thread

- The JavaFX thread is named **JavaFX Application Thread** in stack traces and in a debugger's thread list. The Swing event thread is named "AWT-EventQueue-0". If a trace starts on a thread with another name (for example `dframework-dig` or `dframework-explain`), the code was running in the background.
- `java.lang.IllegalStateException: Not on FX application thread` is JavaFX's own wrong-thread error.
- `java.lang.IllegalStateException: Apply themes on the JavaFX application thread` is DFramework's own check in `FxThemeManager.apply`.
- Exceptions thrown inside event handlers or `Platform.runLater` are printed to the console by JavaFX, and the app usually keeps running. So a bug can be "silent" in the window but visible in the terminal that launched the demo. Always keep that terminal in view.
- `java.lang.module.FindException` or `java.lang.NoClassDefFoundError` at start-up points to the module path (lessons 2 and 12).
- Tests run code on the JavaFX thread through a `FutureTask`, so a test failure can show `java.util.concurrent.ExecutionException` wrapped around the real cause. Look for "Caused by".

### 4.3 Scenic View

Scenic View is a scene inspector: it shows the tree of nodes in a running JavaFX window, and lets you look at and change their properties and styles live.

Honest assessment:
- There is a Scenic View release built for Java 21 and JavaFX 21 (from the JonathanGiles/scenic-view project, master branch). So it suits JavaFX 21 in principle.
- Its stand-alone mode detects running JavaFX apps by attaching to them. There are open reports of it failing to detect JavaFX 21 apps, and of errors with modular apps. The dframework JavaFX demo is a modular app run from the module path, so detection may fail.
- The reliable route is to add `scenicview.jar` to the app and call `ScenicView.show(scene)`. That means a change to the build, so it should only be tried on a local scratch branch and never committed.

Recommendation: treat Scenic View as optional. Try it once on a scratch branch; if attaching fails, use the IDE debugger and logging instead. We haven't tried it with dframework yet.

### 4.4 Attaching an IDE debugger

IntelliJ IDEA (Community Edition is free) is the natural fit, because it imports a Gradle project directly and understands Java modules.

1. Open the repo folder in IntelliJ and let it import the Gradle build. Set the project SDK to JDK 21.
2. **Debugging the demo:** in the Gradle tool window, find `dframework-fx-demo`, then Tasks, then application, then `run`, and choose Debug. This uses the same module-path settings as `./gradlew :dframework-fx-demo:run`.
3. **Debugging from the command line:** run `./gradlew :dframework-fx-demo:run --debug-jvm`. The app waits, and IntelliJ attaches with a "Remote JVM Debug" configuration on port 5005.
4. **Debugging a test:** right-click the test class or method in IntelliJ and choose Debug.

Useful breakpoints for JavaFX:
- A **method breakpoint** or line breakpoint in `Platform.runLater` callers, to see who schedules work.
- A breakpoint in `FxThemeManager.apply`, to see which thread calls it (the debugger shows the thread name).
- **Conditional breakpoints**, for example on one row of a table.

### 4.5 Logging

- DFramework uses the JDK's own `System.Logger` (in core, for example `PluginEnvironment` and `AuditLog`). The JavaFX modules don't add logging of their own.
- The simplest debugging tool is still `System.out.println` on a scratch branch, printing `Thread.currentThread().getName()` to see which thread the code is on.
- To watch a property change, add a temporary listener: `field.validProperty().addListener((o, was, now) -> System.out.println("valid: " + now));`.
- To see which style classes and pseudo-classes a node has: `node.getStyleClass()` and `node.getPseudoClassStates()`. The tests use these.
- The audit log (`~/.dframework/audit.log`) records what plugins did, such as each `dig` command.
- **Screenshots:** the Technical Manual says the team's scratch harness takes screenshots with `Scene.snapshot`, copied pixel by pixel into a `BufferedImage`. That harness isn't in the repo. Running from the classpath makes JavaFX print an "unsupported configuration" warning, which is harmless.

---

## 5. Capstone ideas

Pick one, or do both in order.

### Capstone A: review a real pull request

Review Claudelet's Outlook bar pull request (PR #4), which is the branch `fx-outlook-bar` (`5b818b6`), against the command palette branch it sits on (`fx-command-palette`, `e1496e3`, PR #3).

Local steps, on Dale's machine:
1. `git fetch origin`
2. `git diff --stat origin/fx-command-palette origin/fx-outlook-bar` lists the files the Outlook bar commit changed.
3. `git diff origin/fx-command-palette origin/fx-outlook-bar -- dframework-fx` shows the JavaFX code changes.
4. `git switch -c scratch/review-outlook origin/fx-outlook-bar` gives a local branch to run and poke at.

Review checklist, using the course:
- Threading: is anything touching the screen off the JavaFX thread?
- Bindings and listeners: are listeners removed when no longer needed?
- CSS: does it look right in AtlantaFX themes and in Modena and Caspian?
- Layout: does it survive a narrow window?
- Modules: was `module-info.java` updated for any new package?
- Tests: do the new tests check behaviour, not just that nothing crashes?

A newer alternative: the breadcrumbs branch `fx-breadcrumbs` (`1f8f6e9`) sits on top of `fx-outlook-bar` and could be reviewed the same way.

### Capstone B: port a small missing piece

Dale ports one small Swing component to JavaFX himself, on a local scratch branch, for Claudelet to review.

Candidates, smallest first:
1. **`DToggleSwitch`** (Swing: `dframework-swing/src/main/java/com/dframework/swing/button/DToggleSwitch.java`, tests in `DToggleSwitchTest.java`). The roadmap says DFramework needs its own JavaFX one, because AtlantaFX's `ToggleSwitch` is invisible under Modena. It brings in custom drawing, animation (`Timeline`), a selected property and CSS.
2. **`DBusyPanel`** (Swing: `dframework-swing/src/main/java/com/dframework/swing/busy/DBusyPanel.java`, tests in `DBusyPanelTest.java`). It brings in a `StackPane` overlay, `Task` in place of `SwingWorker`, and a delay before the overlay appears (`PauseTransition`).

Suggested shape: write the JavaFX twin beside the existing ones in `dframework-fx`, add it to the showcase, write tests using `FxToolkit`, and compare behaviour with the Swing twin. Nothing is pushed; Dale decides whether it becomes a pull request.

---

## 6. Setup on the Zorin VM and on Behemoth

### What is needed

| Item | Detail |
|---|---|
| Java Development Kit 21 | The build asks for Java 21 (`options.release = 21` and a Java 21 toolchain). The box has Temurin 21.0.13. |
| Git | To clone, fetch and make scratch branches. |
| Gradle | Nothing to install: the repo's **Gradle wrapper** (`gradlew` on Linux, `gradlew.bat` on Windows) downloads Gradle 9.7.1 itself on first use. |
| Internet on first build | To download Gradle and the libraries (JavaFX, AtlantaFX, JUnit). |
| A display | The JavaFX tests and demos need a screen; without one, display tests skip. |

### Zorin VM (Linux)

1. Check Java: `java -version`. It should say 21. If not, install it: `sudo apt install openjdk-21-jdk`, and set `JAVA_HOME` to it (the README says `JAVA_HOME` must point at JDK 21).
2. Get the code: `git clone https://github.com/dalixinc/dframework.git`, then `cd dframework`.
3. Pick the branch to study: `git fetch origin`, then `git switch -c study origin/fx-breadcrumbs` (or whichever branch the lesson names).
4. Build: `./gradlew build`
5. Run the JavaFX showcase: `./gradlew :dframework-fx-demo:run`
6. Run the Swing showcase, for comparison: `./gradlew :dframework-demo:run`

If `./gradlew` says "Permission denied", run `chmod +x gradlew` once.

### Behemoth (Windows host)

1. Install a JDK 21 (for example Eclipse Temurin 21) and set `JAVA_HOME` to its folder.
2. Install Git for Windows, which includes Git Bash. The commands below work in Git Bash or in PowerShell; in PowerShell use `.gradlew.bat`.
3. Clone and pick a branch as on Zorin.
4. Build: `gradlew.bat build`
5. Run the JavaFX showcase: `gradlew.bat :dframework-fx-demo:run`

The build picks the JavaFX jars for the operating system itself (Windows, Linux or Mac), so nothing else changes between the two machines.

### Making a scratch branch for an exercise

1. `git switch -c scratch/lesson-05 1f8f6e9` creates a new local branch starting at that commit.
2. Make the change and run the demo or tests.
3. `git status` shows what changed; `git diff` shows the changes line by line.
4. `git restore .` throws away uncommitted changes to tracked files.
5. To leave the scratch branch: `git switch main`. To delete it later: `git branch -D scratch/lesson-05`.

None of this touches GitHub unless something is pushed.

---

## 7. Tying each lesson to a git commit

The JavaFX code is a moving target: Claudelet added the table, the command palette, the Outlook bar and breadcrumbs in one afternoon on 9 December 2026. So:

- **There are no git tags in dframework yet.** Until there are, each lesson should name the **commit** it was written against, by its short hash and subject, for example `1f8f6e9` "Add breadcrumbs for JavaFX".
- When Dale wants checkpoints he can fall back to, the team could add local or shared tags at agreed points, such as after each merged pull request. Naming them is Dale's choice. Creating a tag is harmless locally; pushing a tag to GitHub should be Dale's decision.
- Each lesson document should start with a line: "Based on branch X, commit Y, date."
- Before writing or revising a lesson, check whether the files it cites have changed: `git log --oneline Y..origin/fx-breadcrumbs -- <file>` lists commits that touched a file since Y.
- The lesson's walkthrough should use a local checkout of that commit, so what Dale reads matches the document.

### Branch and commit map at the time of writing

| Branch | Commit | What it adds |
|---|---|---|
| `main` | `3b169a7` | Merge of pull request #1 (DNS Dig for JavaFX) |
| `fx-dig-port` | `f01b08d` | DNS Dig for JavaFX finished |
| `fx-table-view` | `feb98db` | `DTableView`, `DTablePane`, `DSearchField` for JavaFX |
| `fx-command-palette` | `e1496e3` | Command palette for JavaFX |
| `fx-outlook-bar` | `5b818b6` | Outlook bar for JavaFX |
| `fx-breadcrumbs` | `1f8f6e9` | Breadcrumbs for JavaFX (newest) |

The JavaFX branches form a stack: each is built on the one before. Note that `main` (`3b169a7`) is a merge commit, and the stack is built on `fx-dig-port` (`f01b08d`), the branch before that merge. So the stack's files can match `main` without the stack being a straight fast-forward of it.
