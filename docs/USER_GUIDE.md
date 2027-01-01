# The DFramework User Guide

> **Swing, with a better experience out of the box.**
> First written in 2001, rebuilt in 2026 for Java 21.

DFramework is a set of ready-made extensions to Java Swing. Standard Swing
gives you powerful building blocks with dated defaults. DFramework gives you
the same building blocks with sensible ones: modern themes, confirmation on
close, windows that remember where you left them, text fields that validate
and filter as you type, searchable tables, notifications, and more. Each
component is a normal Swing component, so it fits into existing code.

```java
ThemeManager.apply(DTheme.FLAT_LIGHT);

SwingUtilities.invokeLater(() -> DFrame.builder()
        .title("Tracker 2")
        .closeAction(CloseAction.CONFIRM_EXIT)
        .rememberBounds("tracker2.main")
        .content(new DTablePanel(new DTable(callModel)))
        .show());
```

That's a themed, confirm-before-exit window that reopens where you left it,
containing a sortable, searchable table with a live row count.

---

## Contents

1. [Getting started](#1-getting-started)
2. [Master Studio](#2-master-studio)
3. [Windows: `DFrame`](#3-windows-dframe)
4. [Themes: `DTheme` and `ThemeManager`](#4-themes-dtheme-and-thememanager)
5. [Closing safely: `ConfirmCloser`](#5-closing-safely-confirmcloser)
6. [Dialog icons: `MessageIcons`](#6-dialog-icons-messageicons)
7. [Text input: `DTextField`, `Validator`, `InputFilter`](#7-text-input-dtextfield-validator-inputfilter)
8. [Focus highlighting: `FocusHighlighter`](#8-focus-highlighting-focushighlighter)
9. [Tables: `DTable`, `DTablePanel`, `DSearchField`](#9-tables-dtable-dtablepanel-dsearchfield) (and `DTableView` for JavaFX)
10. [Navigation: `DOutlookBar`](#10-navigation-doutlookbar)
11. [Navigation: `DBreadcrumbBar`](#11-navigation-dbreadcrumbbar)
12. [The command palette: `DCommandPalette`](#12-the-command-palette-dcommandpalette) (Swing and JavaFX)
13. [Notifications: `DToast`](#13-notifications-dtoast)
14. [Switches: `DToggleSwitch`](#14-switches-dtoggleswitch)
15. [Background work: `DBusyPanel`](#15-background-work-dbusypanel)
16. [Collapsible sections: `DCollapsiblePane`](#16-collapsible-sections-dcollapsiblepane)
17. [The audit log: `AuditLog`](#17-the-audit-log-auditlog)
18. [Plugins: `DPlugin` and `DPluginHost`](#18-plugins-dplugin-and-dpluginhost)
19. [The DNS Dig plugin](#19-the-dns-dig-plugin)
20. [The Git Browser plugin](#20-the-git-browser-plugin)
21. [The Time in Java plugin](#21-the-time-in-java-plugin)
22. [The App Manager plugin](#22-the-app-manager-plugin)
23. [The D Server plugin](#23-the-d-server-plugin)
24. [The Port Watch plugin](#24-the-port-watch-plugin)
25. [The Certificate Inspector plugin](#25-the-certificate-inspector-plugin)
26. [The OS Commander plugin](#26-the-os-commander-plugin)
27. [The Signature Manager plugin](#27-the-signature-manager-plugin)
28. [The Connectors Demo plugin](#28-the-connectors-demo-plugin)
29. [The Substack RSS reader plugin](#29-the-substack-rss-reader-plugin)
30. [The Knowledge Base](#30-the-knowledge-base)
31. [Cartridge Builder](#31-cartridge-builder)
32. [Special Relativity](#32-special-relativity)
33. [Escape Velocity](#33-escape-velocity)
34. [Spring and Spring Boot](#34-spring-and-spring-boot)
35. [Orbits](#35-orbits)
36. [General Relativity](#36-general-relativity)
37. [How a Processor Works](#37-how-a-processor-works)
38. [Tracker Three](#38-tracker-three)
39. [Building tool plugins: `CommandRunner`, `DCommandPane`, `DExplainPane`](#39-building-tool-plugins-commandrunner-dcommandpane-dexplainpane)
40. [Resources: `DResources`](#40-resources-dresources)
41. [DFramework Web: the dframework look in a browser](#41-dframework-web-the-dframework-look-in-a-browser)
42. [Putting it together](#42-putting-it-together)
43. [Tips, rules and FAQ](#43-tips-rules-and-faq)
44. [DScribbler](#44-dscribbler)
45. [DVisualiser](#45-dvisualiser)
46. [DPaint](#46-dpaint)
47. [Office](#47-office)
48. [The Learning System: Sets and Numbers](#48-the-learning-system-sets-and-numbers)
49. [The Learning System: Adding to Towers](#49-the-learning-system-adding-to-towers)

---

## 1. Getting started

### Requirements

- **Java 21** or later
- **Gradle** is optional: the project includes the Gradle wrapper (`./gradlew`)

### Build it

```sh
git clone https://github.com/dalixinc/dframework.git
cd dframework
export JAVA_HOME=/path/to/jdk-21
./gradlew build                   # compile, run the tests, build the javadoc
./gradlew :dframework-demo:run    # launch Master Studio
./gradlew :dframework-fx-demo:run # launch Master Studio for JavaFX
```

### Use it in your own project

DFramework isn't on Maven Central yet. Publish it to your local Maven
repository:

```sh
./gradlew :dframework-core:publishToMavenLocal :dframework-swing:publishToMavenLocal
```

Publish both: the Swing library depends on `dframework-core`, which holds
the logic shared with the JavaFX library (`Validator`, `InputFilter`,
`CloseAction`, `AuditLog` and others, in `com.dframework.core`).

Then depend on it:

**Gradle (Kotlin DSL)**
```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}
dependencies {
    implementation("com.dframework:dframework-swing:4.4.25")
}
```

**Maven**
```xml
<dependency>
    <groupId>com.dframework</groupId>
    <artifactId>dframework-swing</artifactId>
    <version>4.4.25</version>
</dependency>
```

Besides `dframework-core`, DFramework's only dependency is
[FlatLaf](https://www.formdev.com/flatlaf/). Both come along automatically.

### Your first window

```java
import com.dframework.core.CloseAction;
import com.dframework.swing.DFrame;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;

public class Hello {
    public static void main(String[] args) {
        ThemeManager.apply(DTheme.FLAT_LIGHT);
        SwingUtilities.invokeLater(() -> DFrame.builder()
                .title("Hello, DFramework")
                .closeAction(CloseAction.CONFIRM_EXIT)
                .content(new JLabel("Welcome back!", JLabel.CENTER))
                .size(400, 200)
                .show());
    }
}
```

Run it and try closing the window. You'll be asked first.

---

## 2. Master Studio

**Master Studio** is the workshop that Dale and Image 7 use: every part of
DFramework to see and try, and the tools for making things with it. Other
people get App Decks, which run on their own. There are two Master Studios,
one in Swing and one in JavaFX. The Swing one's window says **Master
Studio** and the other's **Master Studio for JavaFX**. Their folders and
commands keep their first names, `dframework-demo` and `dframework-fx-demo`.

`./gradlew :dframework-demo:run` opens a tour of the whole framework. The
**Outlook bar** on the left switches between screens, each with one of Erin's
Spectrum Jewels ([§35](#icons-dicons-swingicons-fxicons)):

| Group | Screen | Shows |
|---|---|---|
| **Showcase** | Controls | Standard Swing components under the current theme, plus a row of `DToggleSwitch`es, including a working **Dark mode** switch |
| | Fields | `DTextField` validation, input filtering and focus colours. Submit shows a busy overlay, then a toast |
| | Toasts | Every `DToast` type, position and option |
| | Table | A 300-call log in a `DTablePanel`. Try `printer -closed pri:high`. **Refresh** shows a cancellable progress ring; double-click a call to drill in |
| | Notes | A plain text area |
| | Icons | All 127 of Erin's icons, to search and to see in any colour, size and theme. Click one to copy its id |
| **Admin** | Users, Settings, Backup, About | Placeholders, and an About box with the DFramework version, the Java version and the theme (also under *Help › About DFramework*) |
| | Plugin Manager | Every installed plugin: turn one off or on while Master Studio runs, see its version and where it came from, and change its settings |
| | Meta Creator | Build an applet like Disk Doctor without writing its file by hand: choose the plugins, set them up, check, save and run it. **Export App Deck…** makes it into a zip that runs on its own, built Cartridges included |
| **Build** | Cartridge Builder | Build a Cartridge from DFramework's widgets with no code: drag them onto a page, wire them to a SQL query or a REST request, try it, and save it, which puts it on the Outlook bar |
| **Built** | What you've built | Each Cartridge saved in Cartridge Builder, in the group it names, *Built* unless it says otherwise. Not there until one is saved |
| **Knowledge Base** | Java Knowledge | Una's article on Java's history from Java 1.0 to Java 27, release by release, with a contents list to go to any heading |
| | Security Knowledge | Una's article on computer security's history, from SSL to post-quantum TLS, with worked examples |
| | Control-M Knowledge | Una's deep dive into BMC's Control-M workload orchestration: its parts, scheduling, dependencies, monitoring, jobs as code, reading results and logs, and SFTP file transfer |
| **Plugins** | DNS Dig | A plugin found at runtime: run `dig` lookups, see the parsed answers, and see exactly which command runs |
| | Git Browser | Explore a git repository read-only: common commands from a dropdown, a drawn commit graph, and git's raw objects (commits, trees, blobs) |
| | Time in Java | A talk in a plugin: Java's date and time APIs from 1996 to today, then GPS and Einstein, every example compiled and run live |
| | App Manager | The apps you're running, with Quit, Force quit, Restart and Reset, and the background services behind sound and the clipboard (Linux and Windows) |
| | D Server | Serve a folder over HTTP and watch each request arrive, with the `jwebserver` command that does the same |
| | Port Watch | Which programs are listening on which ports and who they're talking to, with one click to the owning app in App Manager |
| | Certificate Inspector | A server's whole TLS certificate chain: who each certificate is for, who signed it, and when it expires, with any problem in words |
| | OS Commander | What's in this computer, what it's doing and what's gone wrong: 89 read-only operations in plain words, with the command behind each |
| | Signature Manager | Check a download's hash, or its GPG signature with the gpg on this computer, and see the keys on your GPG keyring |
| | Connectors Demo | Try a SQL connector on a sample bookshop database (or a MySQL or PostgreSQL server), read-only unless you allow changes, and a REST API connector on a sample API |
| | Substack RSS reader | Read the public feeds of the Substack publications you add, with no sign-in: hide and show publications, filter the posts by a subject, and read a post as plain text |
| **Tutorials** | Special Relativity | A visual tutorial of Einstein's special relativity: type a speed, as a fraction of the speed of light, and see a moving rocket shorten and a moving clock slow down, with the Lorentz factor and graphs against speed (both Master Studios) |
| | Escape Velocity | A visual tutorial of escape velocity: choose Earth, the Moon or Mars and the speed a rocket has when its engines stop, and see whether it falls back or keeps going away, with its path and a graph of its height against time (both Master Studios) |
| | Spring and Spring Boot | A visual tutorial of Spring, Spring Boot and Spring Cloud Data Flow: step through a web request, what Spring Boot adds, a stream and a task, with the parts at work lit up and the code that does it (both Master Studios) |
| | Orbits | A visual tutorial of orbits: choose Earth, the Moon or Mars, a height and the sideways speed a rocket has when its engines stop, and see it fall back, go round in a circle or an ellipse, or leave on a parabola or a hyperbola, with both speeds marked |
| | General Relativity | A visual tutorial of general relativity, in four parts that each keep their place: a ball dropped in a closed lift, on Earth or sped up by a rocket; a grid dipped by the Moon, Earth, Jupiter or the Sun; starlight bent past the Sun; and clocks running faster higher up |
| | How a Processor Works | A visual tutorial of how a processor carries out a program: step through fetch, decode and execute for the whole program or one instruction, with the parts at work lit, arrows for what moves, a line saying what just happened, and How it works |
| **Learning System** | Sets and Numbers | Mathematics, lesson 1, for someone starting from nothing: what a set is, by dragging fruit in and out of a ring, Venn diagrams, by colouring any part and seeing its name, whole numbers as walks on a line, fractions, the hunt for √2, equations, complex numbers as turns, and how big infinity is, with ideas to go through in order and exercises at three levels (both Master Studios) |
| | Adding to Towers | Mathematics, lesson 2: adding, as sets put together, steps along a line and groups with brackets; multiplying, as rows of dots to drag, turn round and cut; fractions and negative numbers; powers; towers of powers; and the ladder they all make. It goes to the same ideas in Sets and Numbers and back (both Master Studios) |
| **Web** | DFramework Web | The browser version, in the repository's `web/` folder: served on this computer and opened in your browser (both Master Studios) |

Tracker Three, the call tracker rebuilt from Tracker Two, runs on its own,
not as a screen in Master Studio: **App Decks › Tracker Three** starts it in its
own window (**Open Tracker Three**) or in your browser (**Open in browser**)
([§38](#38-tracker-three)).

DScribbler, the note program, runs on its own too: **App Decks › DScribbler ›
Open DScribbler** ([§44](#44-dscribbler)). So does DVisualiser, for graphs of
equations: **App Decks › DVisualiser › Open DVisualiser**, or **Open in
browser** ([§45](#45-dvisualiser)). And so does DPaint, for pictures: **App Decks ›
DPaint › Open DPaint**, or **Open in browser** ([§46](#46-dpaint)).

Office, a small office suite, is the newest. It has DVerba, a word processor, and DNumeri, a spreadsheet: **App Decks › Office › Open Office**, or
**Open in browser** ([§47](#47-office)).

### Exporting an App Deck

Tracker Three, DScribbler, DVisualiser, DPaint and Office each have a third button on their screens in Master Studio, **Export…**. It makes the App Deck into one
zip that someone else can run, without Master Studio, Gradle or this repository. You don't have to open the App Deck first.
The window, and the three kinds of zip, are the ones [DPaint's own Export](#exporting-dpaint) has. Each App Deck has the same thing
inside it, in the Outlook bar's **Admin** group and on the desktop's **File** menu.

- **Master Studio exports the Swing version, and Master Studio for JavaFX the JavaFX one.** The web zip is the same from both.
- **Nothing of yours goes in**: no calls, users, passwords, notes, equations, pictures, documents, recent files, settings or keys. Tracker
  Three's copy starts with its made-up sample calls, and DScribbler's with one blank page.
- **`README.txt`** says how to start it, how to log in to Tracker Three the first time, and where the data is kept on that computer.
- **Each web copy has its own port:** Tracker Three 8200, DScribbler 8300, DVisualiser 8400, DPaint 8500 and Office 8600. All five, Tracker
  Three's too, answer only the computer they're on. `run.sh --network` opens one to the network, and it then always asks for a login. To
  give people a link instead, put it on [a cloud host](HOSTING.md): that isn't done from an export.
- **A copy uses what's already there.** On a computer where Tracker Three or DScribbler has been used before, the copy
  opens the same calls or notes. Close one DScribbler before you open another.
- **A kind that can't be made is turned off**, and says why. The web kind needs the browser version to be built (`npm run
  build` in `web/`), which a Master Studio download already has if it was made with one.

Things to try:

- **Right-click** anywhere, in either Master Studio: Copy, Cut and Paste for the place
  clicked, then Command palette and About. In DNS Dig, select the name,
  right-click, **Cut**, then right-click **Server** and **Paste**.
- **Theme menu**: switch between 13 themes, live. Tick *Classic Outlook Bar*
  for the Windows XP look of Tracker 2.
- **Theme › Icon Set**: *Spectrum Jewels* (the default), Erin's flat
  *Spectrum Collection*, or *Classic*, the original GIFs. The bar, the
  palette, the menus, toasts, dialogs and App Manager's buttons all change,
  and the choice is remembered. Switch to a dark theme and the flat icons
  turn light.
- **Showcase › Icons** (in both Master Studios): choose *Flat icons*, then *Ruby*, then
  *On: Dark*. Search for `security` or `call`, and click an icon to copy its
  id into your code.
- **Dialogs menu**: Spectrum icons, the classic animated road signs, or the
  theme's own, on real `JOptionPane`s. Choosing *Classic* as the icon set
  brings back the road signs.
- **Window Icon menu**: aliens, skulls, a burger, a flying saucer…
- **Admin › Meta Creator**: open `applets/disk-doctor.json`, press
  **Export App Deck…**, and make a Condensed Desktop Zip. Unzip it anywhere
  and start `run.sh` or `run.bat`: Disk Doctor, with no need for Master Studio or Gradle.
- **Explain with AI through OpenRouter**: set `OPENROUTER_API_KEY` (see
  [Through OpenRouter](#through-openrouter)) and start a Master Studio. In
  **Plugins › DNS Dig › AI explanation**, type `gemini` beside **Model**
  and pick one, then dig a name and press **Explain with AI**.
- **Ctrl+Shift+P** or **F1**: the command palette. Type `fdark`,
  `go toast` or `forget`.
- **The breadcrumb** above the screens: drill into a call, then click your
  way back.
- **Move and resize the window, then quit and relaunch**: it comes back
  where you left it.
- **The status bar** shows the theme on the left and the DFramework version
  on the right. Hover over the version to see the Java version.
- **Plugins › Git Browser › Graph**: the history as a graph. Double-click a
  commit to open it in Objects.
- **Plugins › Time in Java**: press **Run both** on lesson 5 and watch a
  shared `SimpleDateFormat` fall apart, then Page Down through to Einstein.
- **Plugins › App Manager**: choose an app and watch *Under the hood*
  change to the command Quit would run. Turn off *Running only*, choose an
  app that isn't running, and press **Reset…** to see what it keeps; then
  Cancel.
- **Plugins › D Server**: choose a folder with a web page in it, press
  **Start**, then **Open in browser**. Ask for a file that isn't there, and
  filter the requests with `status:404`.
- **Plugins › Port Watch**: filter for `code` or `java`, choose a row and
  press **Show in App Manager**: App Manager comes forward with that app
  selected. Turn on **Keep watching**, start the D Server, and watch Port
  Watch point out the new port.
- **Plugins › Certificate Inspector**: inspect `github.com`, then
  `expired.badssl.com` and `wrong.host.badssl.com`. Choose a certificate to
  see its details, and look at *Under the hood* for the `openssl` command
  that shows the same chain.
- **Plugins › OS Commander**: on **Operations**, run *Logs › Errors since the
  computer started* (Linux) or *Logs › Recent errors* (Windows), flip a
  switch and watch *Under the hood* change. Then repeat it from **History**.
- **Plugins › Signature Manager**: choose a download that has a
  `SHA256SUMS` beside it, press **Load it**, then **Check**. Choose MD5 to see
  its warning. On **Keys**, double-click a key: a public key opens as text, a
  private key (with the padlock) only shows its details.
- **Plugins › Connectors Demo**: on **SQL**, pick *Books per author* and
  press **Run**. Type `DELETE FROM books` and press **Run**: it's refused,
  as read-only. On **REST API**, press **Start sample API**, pick *One book*
  under **Try**, then **Send**. *Under the hood* shows how each connects,
  with the password hidden. Pick *A POST it accepts*, **Send** it, then
  press **Clear request**: the body goes, and the answer stays.
- **Plugins › Substack RSS reader**: type `daleman1.substack.com` and press
  **Add**, then `www.astralcodexten.com`. Type `money` under **Subject**, then
  **Clear** it; untick **Show** beside one publication. Choose a post marked
  *(part)*: the line under it says the rest isn't in the public feed.
- **Knowledge Base › Java Knowledge**: choose *3. Summary of Releases* in
  **Contents**, then *Java SE 21* further down. Choose the link *Section 7*
  in the Java 9 part to go there. In JavaFX, **Copy** beside a code block
  copies it.
- **Knowledge Base › Security Knowledge**: choose *6.1 Diffie-Hellman Key
  Exchange* in **Contents** and follow the worked example with small
  numbers, then *8. Cipher Suites* to read
  `TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384` piece by piece.
- **Knowledge Base › Control-M Knowledge**: choose *11.3 A Worked Failure*
  in **Contents** to read a failed job's log and output side by side.
- **Build › Cartridge Builder**: drag a **Choice** from the
  palette to just under *Title*, and set its **Options** to
  `Romance, Mystery, Classic`. On the **Connectors** tab, add
  `AND b.genre = {choice1}` to the query's `WHERE`. Then **Try it**, pick
  *Mystery* and press **Find**.
- **Build › Cartridge Builder**: under **Cartridge**, set
  **Group** to `Bookshop` and pick the `search` **Icon**, then **Save**. A
  *Bookshop* group appears on the Outlook bar with *Book Finder* in it,
  working like any other Cartridge.
- **Admin › Meta Creator**, after saving Book Finder: pick **Book Finder**
  under the bar, **Add**, and **Export App Deck…** as a Condensed Desktop
  Zip. Unzip it and start `run.sh`: Book Finder, with its design in
  `applets/cartridges`, and no Cartridge Builder needed.
- **Tutorials › Special Relativity**: drag the slider slowly from 0 to the
  right. Little changes until about 0.5; past 0.9 the moving rocket shrinks
  fast. Then type `0.9999`, and watch the moving clock barely move. Open
  **How it works**, scroll to the end, and change the speed: the equations
  follow.
- **Tutorials › Escape Velocity**: with Earth at 8 kilometres a second the
  rocket falls back. Choose **The Moon** and it escapes, at the same speed.
  Back on Earth, drag the slider up past 11.19 and watch the path stop
  coming back, then press **Set to escape velocity**: the solid line on the
  graph lies on the dashed one.
- **Tutorials › Spring and Spring Boot**: press **Next** to follow request
  42 from the browser to the database and back. Halfway, switch to **3. Data
  Flow: stream** and step it, then back to **1. Spring**: it's where you
  left it. Open **How it works** and keep stepping: *Where you are* follows.
- **Tutorials › Orbits**: at 400 kilometres above Earth and 7 kilometres a
  second the rocket falls back. Drag the speed slider slowly to the right:
  it lands further and further round, until **7.67** makes a circle. Keep
  going and the circle stretches into an ellipse, then breaks open past
  10.85. Press **Set to circular orbital speed**, then drag the height up:
  higher orbits are slower, and take longer.
- **Tutorials › General Relativity**: switch the lift between **Standing on
  Earth** and **In a rocket, far from any planet**: outside, everything
  changes; inside, nothing does. In **2. Curved spacetime**, choose **The
  Sun** and watch the dip deepen. In **3. Light bending**, drag the light
  out from the Sun's edge: twice as far, half the bend. Then go back to
  **1.**: the rocket is still there.
- **Tutorials › How a Processor Works**: press **Next** and watch the
  instruction move from address 0 into the instruction register, then the
  stages light up one by one. Choose **Add** and step to **Execute**: 4 from
  memory and the 6 in register A go through the arithmetic unit, and 10
  comes back. Choose **Whole program** again: it's where you left it.
- **Learning System › Sets and Numbers**: drag the second apple into the
  ring, and see that the set hasn't changed. In **2. Venn diagrams**, press
  any parts of the picture, and read the name of what you've coloured. In
  **4. Rational numbers**, press **Between**, then **Find one between** as
  often as you like.
- **Learning System › Adding to Towers**: in **1. Adding**, press **Next** and
  drag Cleo out of both rings, and watch what's taken away. In
  **2. Multiplying**, drag the corner of the rectangle, then press **Turn it
  round**. In **5. Tetration**, press the top two blocks of the tower until
  it's worked out, then go to the fourth idea for all 19,729 digits of five
  2s. Then press **Same idea elsewhere** and go to the Venn diagrams in
  Sets and Numbers.
- **Web › DFramework Web**, then **Cartridges › Certificate Inspector**: with
  **Local**, inspect `github.com` as the desktop does. Switch to
  **In-browser** and paste a certificate instead. On **Signature Manager**'s
  **Keys** tab, Local lists your GPG keyring.
- **Admin › Plugin Manager** (both Master Studios): turn **D Server** off and watch it
  leave the bar, then turn it on again. Choose **OS Commander** to change its
  settings from there.
- **Admin › Meta Creator** (both Master Studios): **Open…** `applets/disk-doctor.json`,
  choose *Disks*, change its time limit, and look at the **File** tab. Save it
  under a new name, then **Test run** it.
- **Disk Doctor**: another application altogether, made of the same plugins
  and described by [one file](#an-application-from-a-file-applets). Start it
  with `./gradlew :dframework-demo:run --args="--applet disk-doctor"`, or the
  same with `:dframework-fx-demo:run` for JavaFX.
- **Web › DFramework Web** (both Master Studios): once it's built (`cd web`, `npm ci`,
  `npm run build`), **Open DFramework Web** serves it on this computer and
  opens it in your browser. Closing Master Studio stops it. Opened this way, its
  Cartridges can choose **Local**, which does the work on this computer
  through Master Studio. See
  [chapter 40](#41-dframework-web-the-dframework-look-in-a-browser).
- **Help › About DFramework**: the library's version, also at the right of
  the status bar.

**Master Studio for JavaFX.** `./gradlew :dframework-fx-demo:run` opens the JavaFX
side, laid out like the Swing Master Studio with an **Outlook bar** on the left.
*Showcase* holds **Fields** (live themes, validated fields) and **Calls**
(the same 300 calls in a searchable `DTableView`; try
`printer -acme status:open`; double-click a call to open it, and the
breadcrumb trail above follows; **Refresh** shows the busy overlay with a
progress ring, and Esc cancels it). *Plugins* holds every JavaFX plugin it finds:
DNS Dig, the Git Browser, Time in Java, App Manager, the D Server, Port Watch,
the Certificate Inspector, OS Commander, Signature Manager, Connectors Demo and Substack RSS reader.
*Knowledge Base* holds **Control-M Knowledge**, **Java Knowledge** and **Security Knowledge**. *Admin* has the
**Plugin Manager**
and the **Meta Creator**.
*Help › About DFramework* shows the version.
<kbd>Ctrl+Shift+P</kbd> or <kbd>F1</kbd> opens the command palette: try
`go dig`, then `dracula`. *Theme › Classic Outlook Bar* gives the bar its
Tracker 2 look, as in Swing, and *Theme › Icon Set* switches between the
jewels, the flat icons and the classic GIFs. Each plugin is the same tool as in the Swing
Master Studio, and the two share its settings and history: a lookup run in one shows
up in the other's "Run this session" list.

---

## 3. Windows: `DFrame`

`DFrame` is a `JFrame` with better defaults:

- the DFramework icon
- it exits the application when closed
- it's centred on screen
- maximise, minimise and restore are one call each

### The builder

```java
DFrame frame = DFrame.builder()
        .title("Tracker 2")
        .icon("com/myapp/icons/logo.png")      // classpath resource or file path
        .closeAction(CloseAction.CONFIRM_EXIT)
        .windowState(WindowState.MAXIMIZED)
        .size(1000, 700)                        // or .bounds(rect); omit both to pack
        .menuBar(menuBar)
        .content(mainPanel)
        .lafDecorated(true)                     // themed title bar (see below)
        .rememberBounds("tracker2.main")        // reopen where the user left it
        .build();                               // or .show() to build and display
```

Every option is optional. Without `size` or `bounds`, the frame is packed
to fit its content. Unless you give exact `bounds`, it's centred on screen.

### Close actions

| `CloseAction` | When the user clicks ✕ |
|---|---|
| `EXIT` *(default)* | The application exits |
| `CONFIRM_EXIT` | "Are you sure you want to shut down?", then exit |
| `DISPOSE` | The window closes; the application carries on |
| `CONFIRM_DISPOSE` | "Are you sure you want to close this window?", then close |
| `HIDE` | The window hides, ready to show again |
| `NOTHING` | Nothing; your code decides |

Change it at any time with `frame.setCloseAction(...)`. Your own window
listeners are never disturbed.

For the confirming actions, `frame.getCloser()` returns the
[`ConfirmCloser`](#5-closing-safely-confirmcloser). Attach it to your
*File → Exit* item so both ways of quitting ask the same question:

```java
frame.getCloser().ifPresent(exitMenuItem::addActionListener);
```

### Window state

```java
frame.maximize();
frame.minimize();
frame.restore();
frame.setWindowState(WindowState.MAXIMIZED_VERTICAL);
WindowState now = frame.getWindowState();   // read live from the window
```

If the platform can't maximise, `MAXIMIZED` falls back to filling the
usable screen area.

### Window icons

```java
DFrame.setDefaultIcon("com/myapp/logo.png");   // every new DFrame, application-wide
frame.setIcon("./icons/alien10.gif");           // this frame: resource or file path
frame.setIcon(someSwingIcon);                   // any Icon
frame.useDefaultIcon();                         // back to the application default
```

A missing image throws `IllegalArgumentException` naming the path, so typos
don't fail silently.

### Remembering position and size

```java
frame.rememberBounds("tracker2.main");    // returns true if saved bounds were restored
```

The window's position, size and maximised state are saved as the user moves
it, and again on close, and restored next time. A few safeguards:

- **Unplugged monitors:** if the saved position is on a monitor that's no
  longer connected, the window opens at its default position instead.
- **Minimised:** a window never reopens minimised.
- **Maximised:** while maximised, the *normal* size is what's remembered,
  so un-maximising next time goes back to the right size.

`frame.getWindowMemory().ifPresent(WindowMemory::forget)` clears what was
saved. For dialogs and other windows, use `WindowMemory` directly:

```java
WindowMemory.install(myDialog, "tracker2.callDialog").restore();
```

> Use ids unique to your application, such as `"tracker2.main"`. Values are
> stored with Java Preferences under `com/dframework/windows/<id>`.

### Themed title bars

`lafDecorated(true)` lets the theme draw the window's title bar instead of
the operating system. With FlatLaf you get a title bar that matches the
theme and shows your icon. That matters on desktops like GNOME, which don't
show window icons at all.

If the user switches to a theme that can't draw title bars (GTK+, Nimbus,
Motif), the frame switches back to the system title bar, and returns to the
themed one when a capable theme comes back.

---

## 4. Themes: `DTheme` and `ThemeManager`

```java
ThemeManager.apply(DTheme.FLAT_DARK);
```

A Swing look and feel applies to the whole application, so themes are
managed in one place. Switching at runtime restyles **every open window**
immediately.

| Family | Themes |
|---|---|
| FlatLaf (bundled) | `FLAT_LIGHT`, `FLAT_DARK`, `FLAT_INTELLIJ`, `FLAT_DARCULA`, `FLAT_MAC_LIGHT`, `FLAT_MAC_DARK` |
| Built into the JDK | `SYSTEM`, `METAL`, `OCEAN`, `NIMBUS`, `MOTIF`, `GTK` (Linux), `WINDOWS` (Windows), `AQUA` (macOS) |
| Third party | `KUNSTSTOFF`, when `kunststoff.jar` is on the classpath |

```java
DTheme.available();                                     // what works on this machine
ThemeManager.applyOrFallback(DTheme.KUNSTSTOFF, DTheme.FLAT_LIGHT);
ThemeManager.current();                                 // Optional<DTheme>
ThemeManager.addThemeListener(theme -> status.setText(theme.displayName()));
theme.isDark();                                         // e.g. to pick matching icons
```

`apply` works from any thread, because it does the work on the Swing event
thread itself. If a theme isn't available it throws `ThemeException`
rather than failing silently.

### A theme menu in five lines

```java
for (DTheme theme : DTheme.available()) {
    JRadioButtonMenuItem item = new JRadioButtonMenuItem(theme.displayName());
    item.addActionListener(e -> ThemeManager.apply(theme));
    group.add(item);
    themeMenu.add(item);
}
```

### Kunststoff

Kunststoff (2004) isn't on Maven Central. A copy is in the repository's
`libs/` folder. Put it on your runtime classpath and `DTheme.KUNSTSTOFF`
becomes available. Master Studio, Tracker Three and DScribbler for Swing all
have it on their **Theme** menu, and so does any Swing App Deck exported from
Master Studio.

---

## 5. Closing safely: `ConfirmCloser`

`ConfirmCloser` asks "are you sure?" before closing. It works both as a
window listener (the ✕ button) and as an action listener (menu items,
buttons):

```java
ConfirmCloser closer = ConfirmCloser.exitApplication(frame);   // or disposeWindow(window)
frame.addWindowListener(closer);
exitMenuItem.addActionListener(closer);
```

Customise it:

```java
closer.setTitle("Leaving so soon?");
closer.setMessage("Unsaved calls will be lost. Quit anyway?");
closer.setIcon(DResources.icon("question.gif").orElseThrow());   // classic icon; null = theme's
closer.requestClose();                                             // ask now, from code
```

Pass a `Runnable` to the constructor to do anything you like once the
user confirms:

```java
new ConfirmCloser(frame, "Log out", "Log out of Tracker 2?", session::logout);
```

> `DFrame` sets this up for you with `CloseAction.CONFIRM_EXIT` or
> `CONFIRM_DISPOSE`.

---

## 6. Dialog icons: `MessageIcons`

DFramework's classic **animated road-sign icons**, back from 2001:

| Message type | Icon |
|---|---|
| Question | a spinning "?" yield sign |
| Information | a spinning "INFO" sign |
| Warning | a spinning "!" stop sign |
| Error | a spinning skull-and-crossbones "DANGER" sign |

One line switches every `JOptionPane` in the application over to them,
including ones you already have:

```java
MessageIcons.use(MessageIcons.Style.ANIMATED);       // wow
MessageIcons.use(MessageIcons.Style.SPECTRUM);       // Erin's flat icons, light or dark
MessageIcons.use(MessageIcons.Style.LOOK_AND_FEEL);  // back to the theme's icons
```

They stay in place when the theme changes, and the Spectrum ones swap
between their light and dark versions to suit it. They're a bit much for
everyday use, but they make an impression in a demo.

```java
MessageIcons.set(MessageType.INFORMATION, myLogo);   // replace just one type
MessageIcons.animated(MessageType.ERROR);            // one icon, for a single dialog
```

---

## 7. Text input: `DTextField`, `Validator`, `InputFilter`

`DTextField` is a `JTextField` with three extras: **input filtering**,
**validation** and a **focus highlight**.

```java
DTextField age = new DTextField(6);
age.setInputFilter(InputFilter.digits().and(InputFilter.maxLength(3)));   // what can be typed
age.setValidator(Validator.integer(0, 130));                              // what is acceptable
```

### Filters keep bad input out

An `InputFilter` blocks any keystroke, paste or drop that would break it,
with a beep. A paste containing any bad character is rejected entirely.

Before the filter sees it, a paste is tidied:
- **Lines:** text with line breaks is cut to its first non-blank line.
  Copying from a terminal often adds a trailing newline.
- **Table rows:** text with tabs is cut to its first non-blank cell. A
  copied table row is tab-separated.
- **Ends:** what's left is trimmed.

Text without line breaks or tabs is left alone. To change this, use
`setPasteCleaner(...)`; `null` turns it off.

```java
DTextField id = new DTextField(20);
id.setPasteCleaner(text -> DTextField.firstValue(text).toLowerCase());   // tidy, then lower-case
```

| Filter | Allows |
|---|---|
| `InputFilter.digits()` | 0-9 only |
| `InputFilter.integer()` | digits with an optional leading minus |
| `InputFilter.maxLength(n)` | up to *n* characters |
| `InputFilter.chars("ABC…")` | only the listed characters |
| `InputFilter.regex("[A-Za-z0-9 ]*")` | text matching the pattern |

Combine with `.and(...)`, or write your own: `text -> text.length() < 10`.

> **Regex filters see partly-typed text.** Write `"[A-Z]{0,3}"`, not
> `"[A-Z]{3}"`, or the first letter will be rejected.

### Validators judge the result

A `Validator` decides whether the text is *acceptable*. You need both,
because a filter can't reject "200" for an age: "2" and "20" are valid
steps on the way to typing it.

| Validator | Accepts |
|---|---|
| `Validator.required()` | anything but blank |
| `Validator.email()` | `name@example.com`-style addresses |
| `Validator.integer()` | whole numbers, ASCII digits only |
| `Validator.integer(min, max)` | whole numbers in range |
| `Validator.maxLength(n)` | up to *n* characters |
| `Validator.matches(regex, message)` | text matching the pattern |
| `Validator.of(predicate, message)` | anything you can test |

Chain them with `.and(...)`. The first failure's message wins:

```java
email.setValidator(Validator.required().and(Validator.email()));
```

Every built-in except `required()` accepts **empty** text, so optional
fields are only checked once the user types something.

### How errors appear

Errors don't show the moment a form opens. They appear once the user has
visited a field and left it, as a **red outline** with the message in a
**tooltip**. After that, they update live as the user types.

```java
field.isInputValid();             // the current verdict
field.getValidationMessage();     // Optional<String>
field.validateInput();            // check now and show errors, e.g. when OK is pressed
field.resetValidation();          // hide errors again, e.g. after clearing a form
```

### Enabling an OK button

```java
Runnable update = () -> ok.setEnabled(fields.stream().allMatch(DTextField::isInputValid));
fields.forEach(f -> f.addPropertyChangeListener(DTextField.INPUT_VALID_PROPERTY, e -> update.run()));
update.run();

ok.addActionListener(e -> {
    if (fields.stream().allMatch(DTextField::validateInput)) {
        save();
    }
});
```

### Focus highlight

Every `DTextField` turns **pale yellow** while it has focus, so it's always
clear where typing will go.

```java
field.setFocusBackground(new Color(0xC8F7DC));            // mint, for this field
field.setFocusBackground(null);                           // off
FocusHighlighter.setDefaultColor(new Color(0xCFE8FF));    // default for new fields
```

On dark themes the text switches to black automatically if it would be hard
to read on the highlight.

---

## 8. Focus highlighting: `FocusHighlighter`

The highlight is also available on its own, for any component:

```java
FocusHighlighter.install(myCombo, Color.YELLOW);
```

Or turn it on for **every text field in the application**, including plain
`JTextField`s in code you haven't touched:

```java
FocusHighlighter.enableGlobally(FocusHighlighter.getDefaultColor());
FocusHighlighter.disableGlobally();
```

To exclude a particular field from the global highlight:

```java
field.putClientProperty(FocusHighlighter.GLOBAL_OPT_OUT, false);
```

Read-only and disabled fields are never highlighted.

---

## 9. Tables: `DTable`, `DTablePanel`, `DSearchField`

### `DTable`

A `JTable` that's ready to use:

```java
DTable table = new DTable(callModel);   // any TableModel, or new DTable(rows, columnNames)
table.packColumns(320);                  // fit columns to their content, at most 320 px
```

- **Sorting:** click a header. Numbers, dates and enums sort by value, if
  your model's `getColumnClass` says what they are.
- **Striped rows**, adjusted for light and dark themes (`setStriped(false)`
  to turn off).
- **"No rows"** and **"No matching rows"** messages when there's nothing to
  show (`setEmptyText`, `setNoMatchesText`).

### Filtering

```java
table.setFilterText("acme printer -closed status:open");
```

| You type | Shows rows… |
|---|---|
| `acme printer` | containing *both* words, in any columns |
| `"printer fault"` | containing the phrase |
| `-closed` | **not** containing the word |
| `status:open` | with the word in the *Status* column |
| `pri:high` | column names can be shortened to any unique start |

Matching ignores case. Matches are highlighted in the cells. If a word
before a colon isn't a column name, the whole thing is searched as text,
so `10:30` and web addresses work.

```java
table.getMatchingRowCount();   // rows passing the filter
table.getTotalRowCount();      // all rows
table.addPropertyChangeListener(DTable.FILTER_TEXT_PROPERTY, e -> updateCount());
```

### `DTablePanel`

A table with a search box and row count above it, ready to drop in:

```java
DTablePanel calls = new DTablePanel(new DTable(callModel));
frame.add(calls);
```

- The search box filters as you type. <kbd>Ctrl+F</kbd> jumps to it and
  <kbd>Esc</kbd> clears it.
- The count reads "300 rows", or "12 of 300 rows" when filtered, and stays
  correct as the data changes.
- Setting the filter from code (`table.setFilterText(...)`) updates the
  search box too.

### `DSearchField`

The search box on its own, for use anywhere. It has a magnifier icon,
placeholder text and a clear button. It waits until the user pauses typing
before searching, so big lists aren't re-filtered on every keystroke:

```java
DSearchField search = new DSearchField("Search customers");
search.onSearch(query -> customerList.filter(query));
search.setSearchDelay(250);   // milliseconds; 0 = every keystroke
```

Enter searches straight away. <kbd>Esc</kbd> clears the box, or passes
through to the dialog when the box is already empty.

### In JavaFX: `DTableView`, `DTablePane`, `DSearchField`

The JavaFX library (`com.dframework.fx.table`) has twins of all three. They
filter with the same syntax, through the same `TableFilter` class, so a
query that works in one toolkit works in the other.

```java
DTableView<Call> table = new DTableView<>(callList);   // an ObservableList; later changes show up
table.getColumns().add(DTableView.column("Call", Call::number));
table.getColumns().add(DTableView.column("Customer", Call::customer));
table.getColumns().add(DTableView.column("Status", Call::status));
table.packColumns(320);

DTablePane<Call> calls = new DTablePane<>(table);   // search box, row count, Ctrl+F
table.setFilterText("acme -closed");                 // the search box follows
```

- **Rows go in `getSourceItems()`**, not `setItems`. The table shows them
  through a filtered, sorted view of its own, so header sorting and
  filtering work together, and rows added later are filtered too.
- **A cell is searched by its value's `toString()`.** `DTableView.column`
  builds a column from a record accessor, or any function of the row.
- **Matches are highlighted** in columns using JavaFX's default cells. A
  column you give your own cell factory draws itself, unhighlighted.
- **Counts and messages are properties:** `matchingRowCountProperty()`,
  `totalRowCountProperty()`, `filterTextProperty()`, `setEmptyText`,
  `setNoMatchesText`. Striping is on by default (`setStriped(false)`).
- **`packColumns` before the window is showing** waits for the first
  layout, when the theme's font is known.

The JavaFX `DSearchField` waits for a pause in typing, like the Swing one:

```java
DSearchField search = new DSearchField("Search customers");
search.onSearch(query -> System.out.println("Filter by " + query));
search.setSearchDelay(javafx.util.Duration.millis(250));   // Duration.ZERO = every keystroke
```

The JavaFX Master Studio's **Calls** screen shows the same 300 calls as the Swing
one, and DNS Dig's Answers tab uses a `DTablePane` in both toolkits.

### `DCommitGraph`: history as a graph

A `DTable` that draws a commit history the way `git log --graph` does. It
shows coloured lanes, lines that split at branches and join at merges, and
badges for branches, tags and HEAD. Each row also shows the commit's
description, author, date and short id. It knows nothing about git: give it
`GraphCommit` records (id, parent ids, refs, subject, author, time), with
children before parents.

```java
GraphCommit first = new GraphCommit("a1", List.of(), List.of(new GraphCommit.Ref("v1.0", GraphCommit.Kind.TAG)),
        "First commit", "Dale", Instant.parse("2026-01-01T10:00:00Z"));
GraphCommit next = new GraphCommit("b2", List.of("a1"), List.of(new GraphCommit.Ref("main", GraphCommit.Kind.HEAD)),
        "Second commit", "Dale", Instant.parse("2026-01-02T10:00:00Z"));

DCommitGraph graph = new DCommitGraph();
graph.setCommits(List.of(next, first));                          // children first
graph.addOpenListener(commit -> System.out.println(commit.id())); // double-click or Enter
JScrollPane scroller = new JScrollPane(graph);
```

- **Fixed order:** the rows keep the order you give, so clicking a header
  doesn't sort.
- **Badge colours:** HEAD (the checked-out branch, in bold) is dark green,
  local branches green, remote branches purple, tags amber, and anything
  else grey.
- **Tooltips:** hovering over a row shows the full id, author, date and
  refs.
- **Copying:** <kbd>Ctrl</kbd>+<kbd>C</kbd> copies the selected commit's
  full id, rather than the tab-separated row an ordinary table copies.
- **Missing parents:** a parent that isn't in the list, because the history
  was cut off, gets a line running off the bottom.
- **Lane colours:** `setLaneColours` changes the colours the lanes cycle
  through.

### In JavaFX

`com.dframework.fx.graph.DCommitGraph` is the JavaFX twin, a `TableView`
of `GraphCommit`s laid out by the same code (core's `CommitGraph`). It has
the same `setCommits`, `getCommits`, `getSelectedCommit`, open listeners
and lane colours, which are JavaFX `Color`s. Double-click or
<kbd>Enter</kbd> opens a commit, and <kbd>Ctrl</kbd>+<kbd>C</kbd> copies
its id.

```java
// JavaFX: com.dframework.fx.graph.DCommitGraph
DCommitGraph graph = new DCommitGraph();
graph.setCommits(List.of(next, first));   // children first
graph.addOpenListener(commit -> System.out.println(commit.id()));
```

The columns can't be sorted, as in Swing. The description column takes
whatever width the others leave, and badges keep their colours in every
theme.

---

## 10. Navigation: `DOutlookBar`

An Outlook-style navigation bar, rebuilt from DFramework's 2007 Swing
version of the bar in the VB6 app *Tracker 2* (2005).

```java
DOutlookBar bar = new DOutlookBar();

DOutlookBar.Group logging = bar.addGroup("Logging");
logging.addItem("Log Call", logIcon, e -> show("log"));
logging.addItem("Time\nSheet", sheetIcon, e -> show("timesheet"));   // \n splits a caption

bar.addGroup("Reports").addItem(customersAction);   // or a Swing Action
bar.addGroup("Admin");

frame.add(bar, BorderLayout.WEST);
```

- Group headers stack. Clicking one opens it, and the headers after it drop
  to the bottom of the bar.
- Items show as large icons with captions underneath. They highlight on
  hover, and the selected one stays highlighted.
- When a group has more items than fit, it scrolls, with up and down arrows
  on the scroll bar. The bar reserves room for the scroll bar, so items
  aren't squeezed, and tabbing to an item scrolls it into view.

```java
bar.setSelectedItem(item);     // as if clicked: opens its group and runs its action
bar.getSelectedItem();         // Optional<Item>
bar.addPropertyChangeListener(DOutlookBar.SELECTED_ITEM_PROPERTY, e -> updateTitle());
item.setIcon(someSwingIcon);   // change an item's picture, e.g. when the icon set changes
item.setPaletteIcon(SwingIcons.small("table", 16).orElse(null));   // a 16-pixel one for the command palette
```

The command palette shows each item's palette icon. Without one, it shrinks
the bar's.

### Classic style

By default the colours follow the theme. For the full 2005 Windows XP look,
with white captions on khaki and beige headers (colours sampled from
Tracker 2 screenshots):

```java
bar.applyClassicStyle();
bar.applyThemeStyle();     // back to the theme
bar.setContentBackground(color);
bar.setItemForeground(color);
bar.setHeaderBackground(color);
```

### In JavaFX

`com.dframework.fx.nav.DOutlookBar` is the JavaFX twin, with the same
groups, items, headers that move and classic style. Items take a JavaFX
`Image` and a `Runnable`:

```java
// JavaFX: com.dframework.fx.nav.DOutlookBar
DOutlookBar bar = new DOutlookBar();
DOutlookBar.Group showcase = bar.addGroup("Showcase");
showcase.addItem("Time\nSheet", null, () -> System.out.println("Time sheet"));   // or an Image
bar.selectedItemProperty().addListener((o, was, now) -> System.out.println("Now on " + now));
bar.applyClassicStyle();
bar.setIconSize(48);   // item icons are drawn at this size, 32 unless set; jewels look best at 48
```

Items have `setIcon` and `setPaletteIcon` here too.

- Selection is a pair of read-only properties, `selectedGroupProperty()` and
  `selectedItemProperty()`, rather than property-change events.
- Colours are JavaFX `Color`s (`setContentBackground`, `setItemForeground`,
  `setHeaderBackground`); `null` follows the theme.
- Items take focus: <kbd>Tab</kbd> to one, then <kbd>Enter</kbd> or
  <kbd>Space</kbd> selects it.

---

## 11. Navigation: `DBreadcrumbBar`

A breadcrumb trail: `DFramework › Tracker 2 › My Calls › Call #1283`.
Each earlier crumb is a link back to its level.

```java
DBreadcrumbBar crumbs = new DBreadcrumbBar();
crumbs.setPath(Crumb.of("Home", homeScreen), Crumb.of("Reports", reportsScreen));
crumbs.push(Crumb.of("Customers", customersScreen));

crumbs.addCrumbListener(crumb -> show(crumb.value()));   // value: anything you like
```

- Clicking a crumb trims the trail back to it, then notifies your listeners
  (`setTruncateOnClick(false)` to manage the trail yourself).
- `pop()` goes up one level, which is handy for a *Back* button.
- `Crumb` takes an optional icon: `new Crumb("Home", homeIcon, homeScreen)`.
- When space runs out, the middle crumbs fold into a **"…"** menu, keeping
  the first and last visible.
- `setSeparator("/")` changes the `›`.

**Drill-down pattern:** push a crumb when opening a detail view, and return
to the list when it leaves the trail:

```java
Crumb crumb = Crumb.of("Call #" + call.number());
crumbs.push(crumb);
showDetail(call);

crumbs.addPropertyChangeListener(DBreadcrumbBar.PATH_PROPERTY, e -> {
    if (!crumbs.getPath().contains(crumb)) {
        showList();
    }
});
```

### In JavaFX

`com.dframework.fx.nav.DBreadcrumbBar` is the JavaFX twin. It has the same
`push`, `pop`, `setPath`, `truncate`, `select` and crumb listeners, and folds
long paths the same way, by the same rule (core's `BreadcrumbFolding`). A
crumb's icon is a JavaFX `Image`, and the path is a read-only property
holding an unmodifiable list:

```java
// JavaFX: com.dframework.fx.nav.DBreadcrumbBar
DBreadcrumbBar crumbs = new DBreadcrumbBar();
DBreadcrumbBar.Crumb call = DBreadcrumbBar.Crumb.of("Call #1298");
crumbs.push(call);
crumbs.pathProperty().addListener((o, was, now) -> {
    if (!now.contains(call)) {
        System.out.println("Back to the list");
    }
});
```

Earlier crumbs are `Hyperlink`s in the theme's link colour, and the current
level is bold. In the JavaFX Master Studio the trail sits above the screens.
Double-click a call in **Calls** to add its crumb.

---

## 12. The command palette: `DCommandPalette`

Press <kbd>Ctrl+Shift+P</kbd> or <kbd>F1</kbd>, type a few letters, press
<kbd>Enter</kbd>, just like in modern code editors.

```java
DCommandPalette.install(frame);
```

That one line includes **every item in the window's menu bar**, with its
menu path, keyboard shortcut and tick state. It reads the menus each time
it opens, so it's never out of date.

### Add more

```java
DCommandPalette palette = DCommandPalette.install(frame)
        .addOutlookBar(navBar)                                       // "Go to" every screen
        .addCommand(Command.of("Data", "Refresh Calls", this::refresh))
        .addCommand(Command.of("Edit", undoAction))                  // a Swing Action
        .addSource(() -> openDocumentCommands());                    // recomputed on each open
```

### Searching

Matching is **fuzzy**: the letters you type must appear in order, and
matches at the start of words and runs of letters count most.

| You type | Finds |
|---|---|
| `fdark` | Theme › **F**latLaf **Dark** |
| `go toast` | **Go** to › Showcase › **Toast**s |
| `kun` | Theme › **Kun**ststoff |

Matched letters are shown in bold. With an empty query, the last five
commands you used come first.

### Keys

| Key | Does |
|---|---|
| <kbd>Ctrl+Shift+P</kbd> or <kbd>F1</kbd> | open / close |
| <kbd>↑</kbd> <kbd>↓</kbd> <kbd>PgUp</kbd> <kbd>PgDn</kbd> | move |
| <kbd>Enter</kbd> or click | run |
| <kbd>Esc</kbd> or click outside | close |

```java
palette.setKeyStrokes(KeyStroke.getKeyStroke("ctrl K"));   // different shortcuts (one or more)
palette.setIncludeMenuBar(false);                          // only your own commands
palette.open();                                            // e.g. from a menu item
```

The palette never takes a key away from your menus. If an enabled menu item
already uses one of its shortcuts (F1 for *Help*, say), that shortcut is left
to the menu item. Once the palette is open, any of its shortcuts closes it.

> **Ctrl+Shift+P not working?** The window you launched the app from may
> still have the keyboard focus. On GNOME, windows started from a terminal
> often don't take it, and in VS Code's terminal, Ctrl+Shift+P opens VS Code's
> own palette. Click inside the application first, or use F1.

### In JavaFX

`com.dframework.fx.command.DCommandPalette` works the same way, on a
`Stage`. It ranks with the same code as the Swing palette (core's
`CommandSearch`), so the same query finds the same command first.

```java
// stage is a javafx.stage.Stage, host an FxPluginHost, nav a DOutlookBar
DCommandPalette.install(stage)                 // the menu bar's items, read each time it opens
        .addPluginHost(host)                   // every plugin's commands, as plugins start
        .addOutlookBar(nav)                    // "Go to" every screen (or addTabPane(tabs) for tabs)
        .addCommand(Command.of("Data", "Refresh", () -> System.out.println("Refreshing")));
```

- The keys are <kbd>Shortcut+Shift+P</kbd> (<kbd>Ctrl</kbd>, or
  <kbd>Cmd</kbd> on a Mac) and <kbd>F1</kbd>. `install(stage, List.of(...))`
  takes your own `KeyCombination`s. As in Swing, a shortcut steps aside
  when a menu item already uses it.
- `Command` is a record like Swing's, with an `Image` icon and a
  `KeyCombination` shortcut. `Command.of(pluginCommand)` turns a command a
  plugin offered into one.
- A plugin's commands appear once the plugin has started, which is the
  first time its screen is shown. Its "Go to" command is there from the start.
- Running a check or radio menu item from the palette ticks it, as clicking
  it in the menu would.

### The right-click menu: `DContextMenu`

Right-click anywhere in either Master Studio, in an App Deck, or in DFramework Web,
and a menu opens for the place under the pointer:

| Item | What it does | When it's off |
|---|---|---|
| **Copy** | copies the selected text, as <kbd>Ctrl</kbd>+<kbd>C</kbd> does | nothing is selected there, or it's a password box |
| **Cut** | copies the selected text and takes it out | the text can't be edited, or nothing is selected |
| **Paste** | puts in what's on the clipboard | the text can't be edited |
| **Select all** | selects all the text in the box | it's not a text box, or the box is empty |
| **Command palette** | opens the same palette as <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>P</kbd> or <kbd>F1</kbd> | the window has none |
| **About DFramework** | opens the same About box as *Help › About DFramework* | the app has none |

Items that can't be used are shown greyed out, never left out, so the menu
always looks the same. The right-click also moves the keyboard focus to
where you clicked, and in a text box the caret too, unless you clicked in
the selection, so Copy, Cut and Paste act on the place you mean.
<kbd>Shift</kbd>+<kbd>F10</kbd> or the keyboard's menu key opens it for the
focused box.

- **Swing:** in a table, list or tree, Copy copies the selected rows, as
  <kbd>Ctrl</kbd>+<kbd>C</kbd> does there.
- **JavaFX:** text boxes have JavaFX's own right-click menu. This menu takes
  its place, so there's one, and keeps all its editing items: **Delete**
  after Paste, then **Undo** and **Redo**.
- **A box with a menu of its own** (one the app gave it) keeps that menu,
  with Command palette and About added to its end. There's never a second
  menu.
- **An App Deck's** About item is named for it, such as *About Disk Doctor*,
  and opens its own About box.
- **DFramework Web:** see [Using it](#using-it) in chapter 40.

Install it once, on the window. A screen can then add its own items for the
place under the pointer. They go above Command palette and About; an inner
component's come before an outer one's, each group between separators.

In Swing (`com.dframework.swing.menu`), a contributor gets the component
under the pointer and the point in it:

```java
DContextMenu.install(frame, () -> showAbout(frame));

DContextMenu.addItems(table, (target, point) -> {
    JMenuItem open = new JMenuItem("Open this row");
    open.addActionListener(e -> openRow(table.rowAtPoint(point)));
    return List.of(open);
});
```

In JavaFX (`com.dframework.fx.menu`), it gets the node:

```java
DContextMenu.install(stage, this::showAbout);   // com.dframework.fx.menu.DContextMenu
DContextMenu.addItems(table, target -> List.of(new MenuItem("Open this row")));
```

Return an empty list to add nothing there. `removeItems` takes them back.

---

## 13. Notifications: `DToast`

Short messages that slide into a corner of the window and fade away by
themselves, without interrupting the user.

```java
DToast.success(frame, "Saved");
DToast.info(frame, "3 new calls");
DToast.warning(frame, "Disk nearly full");
DToast.error(frame, "Couldn't connect to tracker2sqlb");
```

With more options:

```java
DToast.builder(frame)
        .type(DToast.Type.WARNING)
        .title("Deleted 3 calls")
        .message("They are in the bin for 30 days.")
        .action("Undo", this::undoDelete)          // a button; closes the toast when clicked
        .position(DToast.Position.TOP_CENTER)
        .duration(Duration.ofSeconds(8))           // or .sticky() to keep it until closed
        .show();
```

- Each type has its own colour and Spectrum icon (info, success, warning,
  error), light or dark to suit the theme. Under the Classic icon set, Swing
  draws its own simple icons and JavaFX shows just the colour.
- Several toasts stack neatly, sharing a width.
- Hovering pauses the countdown; clicking closes the toast.
- They're drawn inside the window, so they move with it.
- They can be shown from any thread.

```java
DToast.setDefaultPosition(DToast.Position.BOTTOM_CENTER);
DToast.setDefaultDuration(Duration.ofSeconds(5));
DToast.setAnimated(false);                 // for users who prefer reduced motion
```

**In JavaFX**, `com.dframework.fx.notify.DToast` works the same way, given any
node in a showing window: `DToast.error(node, "dig failed")`, or
`DToast.builder(node)` with a title, an action, a duration or `sticky()`.
JavaFX toasts always appear in the bottom-right corner, and follow the window
when it moves.

---

## 14. Switches: `DToggleSwitch`

An on/off switch with a sliding knob:

```java
DToggleSwitch wifi = new DToggleSwitch("Wi-Fi", true);
wifi.addItemListener(e -> network.setEnabled(wifi.isSelected()));
```

It's a `JToggleButton` underneath, so `isSelected()`, item and action
listeners, Swing `Action`s, <kbd>Space</kbd> and accessibility all work as
usual. It uses the theme's accent colour:

```java
wifi.setOnColor(new Color(0x27AE60));   // a colour of your own
wifi.setAnimated(false);                 // no slide
```

> **Tip:** use an `ActionListener` when the switch drives something global,
> like dark mode. Action listeners only fire on real clicks, not when your
> own code calls `setSelected`, which avoids feedback loops.

### In JavaFX

`com.dframework.fx.button.DToggleSwitch` is the JavaFX twin. It's a
`ToggleButton`, so `selectedProperty()`, `setOnAction`, toggle groups,
<kbd>Space</kbd> and accessibility work as usual:

```java
// JavaFX: com.dframework.fx.button.DToggleSwitch
DToggleSwitch wifi = new DToggleSwitch("Wi-Fi", true);
wifi.selectedProperty().addListener((o, was, on) -> network.setDisable(!on));
wifi.setOnColor(Color.web("#27AE60"));   // a javafx.scene.paint.Color of your own
wifi.setAnimated(false);                 // no slide
```

The track takes the theme's accent colour (`FxTheme.accent()`), and the
switch draws itself, so it looks the same in AtlantaFX's themes and in
JavaFX's own Modena and Caspian. The same tip applies: `setOnAction` runs
only for a click or <kbd>Space</kbd>, not for `setSelected`.

---

## 15. Background work: `DBusyPanel`

Wrap a component so long-running work can cover it with a **busy overlay**.
While the overlay is up, the component is dimmed and shows a spinner (or a
progress ring) with a message. Mouse and keyboard input to it is blocked,
while the rest of the window stays usable.

```java
DBusyPanel busy = new DBusyPanel(callsScreen);
frame.add(busy);                                  // add busy where callsScreen would go

busy.run("Loading calls…",
        progress -> repository.loadCalls(),      // runs on a background thread
        calls -> table.setModel(calls));          // back on the Swing thread
```

### Progress, cancelling and errors

```java
busy.run("Importing…", true,                      // true = Esc cancels
        progress -> {
            for (int i = 0; i < rows.size(); i++) {
                if (progress.isCancelled()) {
                    return null;
                }
                importRow(rows.get(i));
                progress.setProgress(100 * i / rows.size());   // shows a ring with a percentage
                progress.setMessage("Importing row " + i);
            }
            return rows.size();
        },
        count -> DToast.success(frame, "Imported " + count + " rows"),
        error -> DToast.error(frame, "Import failed: " + error.getMessage()));
```

- **Cancelled:** a cancelled task calls neither handler.
- **No error handler:** if you pass `null`, errors are logged.

### Driving it by hand

```java
busy.start("Connecting…");
// ... later, on the Swing thread
busy.stop();
```

Starts can overlap. The overlay stays until every `start` has had its
`stop`. It also waits a moment (`setShowDelay`, default 200 ms) before
appearing, so quick jobs don't flash it.

Esc cancels from anywhere in the window, not only from inside the panel.
That matters because focus is usually on the button that started the work.

### In JavaFX: `DBusyPane`

JavaFX has the same overlay, `com.dframework.fx.busy.DBusyPane`, with the
same methods. The work type is called `Work` rather than `Task`, so it
doesn't clash with JavaFX's own `javafx.concurrent.Task`, which `run`
returns:

```java
DBusyPane busy = new DBusyPane(tablePane);       // put busy where tablePane would go

busy.run("Loading calls…", true,                  // true = Esc cancels
        progress -> {
            progress.setProgress(50);              // a ring with a percentage
            return repository.loadCalls();         // background thread
        },
        calls -> table.getItems().setAll(calls),   // back on the JavaFX thread
        error -> DToast.error(table, error.getMessage()));
```

Every method can be called from any thread. The overlay dims towards the
theme's background, light or dark, and while it shows, clicks, scrolling,
keys and focus can't reach the content. Tab from outside skips over it.
Try it with **Refresh** on the JavaFX Master Studio's **Calls** screen.

---

## 16. Collapsible sections: `DCollapsiblePane`

A titled section whose content folds away when the header is clicked, for
detail that some users want and others don't:

```java
DCollapsiblePane details = new DCollapsiblePane("Under the hood", commandPanel);
details.rememberState(Preferences.userRoot().node("myapp"), "underTheHood");   // reopen as left
details.setExpanded(false);
details.addPropertyChangeListener(DCollapsiblePane.EXPANDED_PROPERTY, e -> updateTitle());
```

The header shows ▾ when open and ▸ when closed. It works from the keyboard
(<kbd>Space</kbd>) and tells screen readers whether the section is open.

To put a collapsible section under the main content, use `splitBelow`. It
puts the two in a split whose divider the user can drag:

```java
JTextArea results = new JTextArea();
DCollapsiblePane underTheHood = new DCollapsiblePane("Under the hood", new JLabel("git status"));
JSplitPane layout = DCollapsiblePane.splitBelow(new JScrollPane(results), underTheHood);
```

The section gets the height it asks for, up to a third of the split.
Collapsing it gives its room back to the main content, so the details never
squeeze the results they describe. Resizing the window places the divider
again. DNS Dig and the Git Browser are laid out this way.

### In JavaFX

JavaFX's `com.dframework.fx.layout.DCollapsiblePane` is a `TitledPane`, so
it looks right in every theme and has `expandedProperty()`. It adds the same
`rememberState` and `splitBelow` as Swing, and a header tooltip that says
what a click will do ("Hide under the hood"):

```java
DCollapsiblePane underTheHood = new DCollapsiblePane("Under the hood", commandPane);
underTheHood.rememberState(Preferences.userRoot().node("myapp"), "underTheHood");
underTheHood.expandedProperty().addListener((o, was, open) -> updateTitle());
SplitPane layout = DCollapsiblePane.splitBelow(results, underTheHood);
```

`splitBelow` gives the section all the height it would like if that leaves
the main content at least half, and otherwise up to a third, as in Swing.
For another share, use `Splits.detailsBelow(main, details, 0.4)`. All four
JavaFX plugins use it for "Under the hood", and the JavaFX Master Studio's
**Your details** section remembers whether you left it open.

---

## 17. The audit log: `AuditLog`

An append-only record of what an application did: one JSON line per
action, with time, user, source and details.

```java
AuditLog.getDefault().record("tracker2", "export",
        Map.of("file", "calls.csv", "rows", 300));
```

```json
{"time":"2026-10-10T19:04:12+01:00","user":"dale","source":"tracker2","action":"export","file":"calls.csv","rows":"300"}
```

- The default file is `~/.dframework/audit.log`. Move it with
  `-Ddframework.audit.file=/path/to/audit.log` or `AuditLog.setDefault(...)`.
- New log files are readable by their owner only, because commands can
  contain sensitive details.
- If the file can't be written, entries are kept in memory and a warning is
  logged. Auditing never stops the application.
- `recent()` and `recent(source)` return this session's entries.
  `addListener(...)` is called for each new one, which is how DNS Dig's
  history table stays current.
- `AuditLog.inMemory()` gives a log with no file, useful in tests.

---

## 18. Plugins: `DPlugin` and `DPluginHost`

A plugin is a self-contained application that a DFramework program can
display, much as ActiveX controls once let applications embed each other.
The host knows only the `DPlugin` interface; the plugin brings its own
screen and behaviour.

### Writing a plugin

```java
public final class HelloPlugin implements DPlugin {

    @Override
    public String id() {
        return "com.example.hello";          // stable: names its settings and audit records
    }

    @Override
    public String name() {
        return "Hello";
    }

    @Override
    public String description() {
        return "A minimal plugin.";
    }

    @Override
    public JComponent createView(PluginContext context) {
        JButton wave = new JButton("Wave");
        wave.addActionListener(e -> {
            context.audit("wave", Map.of("times", 1));      // recorded with this plugin as the source
            DToast.success(context.component(), "Hello!");
        });
        context.addCommand(Command.of("Hello", "Wave", wave::doClick));   // into the command palette
        return wave;
    }
}
```

Then register it, so hosts can find it, in a file in the plugin's jar:

```
META-INF/services/com.dframework.swing.plugin.DPlugin
```

containing the class name, `com.example.hello.HelloPlugin`.

Optional extras: `iconId()`, the id of one of DFramework's own icons
([§35](#icons-dicons-swingicons-fxicons)), such as `"dns-dig"`, so the
plugin shows that jewel or flat icon to suit the application's icon set;
`iconUrl()`, an image ideally 32×32, such as
`getClass().getResource("hello.png")` (or override `icon()` to draw one in
code), used under the Classic icon set or when there's no `iconId`;
`category()`, the navigation group (default "Plugins"); and
`onShow()`, `onHide()` and `dispose()` for the plugin's lifecycle.

Everything except `createView` and `icon()` comes from
`com.dframework.core.plugin.Plugin`, which the JavaFX plugin interface
shares (see [Plugins in JavaFX](#plugins-in-javafx-fxplugin-and-fxpluginhost)).

**Plugins that aren't classes.** A plugin can also be made from a file, as
the Cartridges built in Cartridge Builder are ([chapter 31](#31-cartridge-builder)).
A `DPluginSource` gives the host those plugins, each time it looks:

```java
public final class NoteSource implements DPluginSource {
    @Override
    public List<DPlugin> plugins(Consumer<String> skipped) {
        return List.of(new HelloPlugin());   // one for each file, made afresh each time
    }
}
```

Register it the same way, in
`META-INF/services/com.dframework.swing.plugin.DPluginSource`.
`DPluginHost.discover()` and `addInstalled` ask every source. A plugin can
ask the host to look again while the application runs, with
`context.findNewPlugins()`, and a plugin made from a file says which, with
`source()`, so the Plugin Manager shows it.

JavaFX has the same: an `FxPluginSource` returns `FxPlugin`s, registered in
`META-INF/services/com.dframework.fx.plugin.FxPluginSource` and, in a
module, with `provides com.dframework.fx.plugin.FxPluginSource with …`.
`FxPluginHost.discover()` and `addInstalled` ask every source.


### What a plugin gets: `PluginContext`

| Method | Gives |
|---|---|
| `component()` | the hosting pane, as the owner for dialogs and toasts |
| `audit(action, details)` | an audit entry with the plugin's id as the source |
| `preferences()` | the plugin's own saved settings, kept between runs |
| `addCommand(command)` | a command in the window's palette |
| `addCommand(category, name, action)` | the same, in the form both toolkits accept |
| `ai()` | the host's AI assistant, if one is installed (see below) |
| `canOpen(pluginId)` | whether the host has that plugin and can bring it forward |
| `open(pluginId, request)` | brings another plugin forward and asks it to show something (below) |

Everything but `component()` and `addCommand(command)` is in
`PluginServices`, the toolkit-neutral part of the context. A plugin's
non-UI code, such as its model or its command runner, can take a
`PluginServices` and so serve both its Swing and JavaFX versions.

### One plugin opening another: `open` and `onRequest`

A plugin can hand over to another without depending on it. Port Watch's
**Show in App Manager** is two lines:

```java
if (context.canOpen("com.dframework.apps")) {                 // hide the button otherwise
    context.open("com.dframework.apps", Map.of("pid", "1234", "program", "python3"));
}
```

The host selects the other plugin's Outlook bar item, starts it if it
hasn't started, and passes the request to its `onRequest`:

```java
public final class ProcessViewerPlugin implements DPlugin {

    private final JLabel shown = new JLabel();

    public String id() { return "com.example.processes"; }
    public String name() { return "Processes"; }
    public JComponent createView(PluginContext context) { return shown; }

    @Override
    public boolean onRequest(Map<String, String> request) {   // documented keys: "pid"
        String pid = request.get("pid");
        if (pid == null) {
            return false;                                       // not a request it understands
        }
        shown.setText("Process " + pid);
        return true;
    }
}
```

A request is a map of strings, so neither plugin needs the other's classes.
The keys a plugin understands are part of its public interface: document
them, as App Manager does for `pid` and `program` (`AppsInfo.PID_REQUEST`).
`onRequest` runs on the toolkit's UI thread and returns whether it
understood; the default understands nothing. A plugin that throws is logged
and counts as not understanding. `open` works for plugins the host put on an
Outlook bar (`addToOutlookBar`), in both toolkits.

### Hosting plugins

```java
DPluginHost host = new DPluginHost();
List<DPluginPane> panes = host.addToOutlookBar(nav, DPluginHost.discover(),
        pane -> cards.show(screens, pane.getPlugin().id()));
panes.forEach(pane -> screens.add(pane, pane.getPlugin().id()));
Runtime.getRuntime().addShutdownHook(new Thread(host::disposeAll));
```

- `DPluginHost.discover()` finds every plugin on the classpath. Adding a
  plugin jar is all it takes; the host's code never names it.
- `addToOutlookBar` puts each plugin in the bar group named by its category.
  Or call `host.mount(plugin)` yourself, which returns a `DPluginPane`.
- **Plugins start only when first opened**, so unused ones cost nothing.
- **A plugin that crashes on start-up shows its error** in its own pane. The
  rest of the application carries on, and a jar that can't be loaded at all
  is skipped and logged.
- `disposeAll()` shuts plugins down on exit, so they can stop background
  work such as a running process.

> Plugins run with the same permissions as the host application, as ActiveX
> controls did. Only install plugins you trust.

### Plugins in JavaFX: `FxPlugin` and `FxPluginHost`

A JavaFX plugin implements `FxPlugin`, which has the same `id`, `name`,
`iconUrl`, `category` and lifecycle as `DPlugin`, but whose `createView`
returns a JavaFX `Node`:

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

Register it with `provides com.dframework.fx.plugin.FxPlugin with ...` in
its `module-info`, or in `META-INF/services/com.dframework.fx.plugin.FxPlugin`
on the class path. Then host it:

```java
FxPluginHost host = new FxPluginHost();
for (FxPlugin plugin : FxPluginHost.discover()) {
    FxPluginPane pane = host.mount(plugin);
    pane.setVisible(false);
    cards.getChildren().add(pane);       // a StackPane: show one card at a time
}
stage.setOnHidden(e -> host.disposeAll());
```

Or let it fill a JavaFX `DOutlookBar`, as the Swing host does, with each
plugin in the group named by its `category()`:

```java
List<FxPluginPane> panes = host.addToOutlookBar(nav, FxPluginHost.discover(), pane -> show(pane));
```

It behaves like the Swing host: a plugin starts the first time its pane is
on screen (visible, in a showing window), a plugin that fails shows its
error in its own pane, and settings live in the same place, so a plugin's
Swing and JavaFX versions share them. Commands that plugins offer collect
in `host.getCommands()`, which the JavaFX command palette reads
(`addPluginHost`).

### The Plugin Manager: `DPluginManager`

The **Plugin Manager** lists every installed plugin, with its version, the jar
it came from, and how it's getting on:

| Now | Means |
|---|---|
| Ready | It's on, but nobody has opened it yet, so it hasn't started |
| Running | It has been opened |
| Couldn't start | Something went wrong. The details say what. Turn it off and on to try again |
| Off | It isn't on the bar, and nothing of it is running |

Turning a plugin off takes effect at once: it stops whatever it was doing and
leaves the bar and the command palette. It stays off next time, and its
settings are kept. The Swing and JavaFX Master Studios share their plugins' settings, so
off in one is off in the other, the next time it starts.

A plugin that says what settings it has can be set up here too, whether it's on
or off. So far that's OS Commander. Anything that couldn't be loaded at all is
named at the top.

To have one in your own application, let the host add the plugins with
`addInstalled`, then give the host to a `DPluginManager`:

```java
DPluginHost host = new DPluginHost();
host.addInstalled(nav, pane -> {
    String card = "plugin:" + System.identityHashCode(pane);
    if (pane.getParent() == null) {
        screens.add(pane, card);   // the first time, or a new copy after being turned off and on
    }
    cards.show(screens, card);
});
DPluginManager manager = new DPluginManager(host);
screens.add(manager, "plugins");
nav.addGroup("Admin").addItem("Plugins", null, e -> cards.show(screens, "plugins"));
```

JavaFX has the same, as `FxPluginHost.addInstalled` and `FxPluginManager`.
`host.getInstalled()` does all of it without a screen: `list()`, `setOn` and
`change`.

**Describing your plugin's settings.** Return them from `settings()`. They're
saved under their own names in `context.preferences()`, so you read them as you
would any others:

```java
public final class Ticker implements DPlugin {
    private JLabel label;
    private PluginContext context;

    public String id()   { return "com.example.ticker"; }
    public String name() { return "Ticker"; }

    public List<PluginSetting> settings() {
        return List.of(
                PluginSetting.whole("every", "Update every", "Seconds between updates.", 60, 5, 3600),
                PluginSetting.choice("size", "Size", "How big the words are.", "small", Map.of("small", "Small", "big", "Big")));
    }

    public JComponent createView(PluginContext context) {
        this.context = context;
        label = new JLabel();
        onSettingsChanged();
        return label;
    }

    /** Called when one is changed in the Plugin Manager while this is running. */
    public void onSettingsChanged() {
        label.setText("Every " + context.preferences().get("every", "60") + " seconds");
    }
}
```

The same list is what an [applet's file](#an-application-from-a-file-applets) is
checked against, so there's nothing more to write for that.

### An application from a file: applets

An **applet** is a whole application described by one file: its name, its
theme, the plugins on its Outlook bar, and how each is set up. Here's a small
one:

```json
{
  "format": 1,
  "name": "Log Reader",                    // the title bar and the About box
  "global": {"theme": {"swing": "FlatLaf Dark", "javafx": "Nord Dark"}, "iconSet": "jewels"},
  "bar": [                                 // the Outlook bar: groups, in order
    {"group": "Look", "items": [
      {"plugin": "com.dframework.os", "as": "Logs", "colour": "emerald", "with": "logs"},
      {"plugin": "com.dframework.os", "as": "Disks", "colour": "amber", "with": "disks"},
      {"plugin": "com.dframework.ports"}
    ]}
  ],
  "plugins": {                             // settings: by plugin, then by the name after "with"
    "com.dframework.os": {
      "logs": {"allow": ["Logs"], "limit.lines": 5000, "safety.level": "look", "fixed": ["safety.level"]},
      "disks": {"allow": ["Disks"]}
    }
  }
}
```

Either Master Studio runs it, given the file's full path:

```sh
./gradlew :dframework-demo:run --args="--applet /home/me/log-reader.json"
```

or your own program can, with the plugins' jars beside it:

```java
DApplet applet = DApplet.create(AppletReader.read(Path.of("log-reader.json")));
applet.frame().setVisible(true);
```

In JavaFX it's `FxApplet`, and `applet.stage().show()`. The file is the same.

| Field | What it says |
|---|---|
| `name` | What the application is called. Required, with `format` and `bar` |
| `id` | What its saved settings go under. Made from the name if you leave it out, so give one if you might rename it |
| `global` | `theme` (one name, or one for each toolkit), `breadcrumbs` (true or false) and `iconSet` (`jewels`, `spectrum` or `classic`). All optional |
| `bar` | The groups, each with its `items`. `plugin` is a plugin's id, `as` is what to call it here, `colour` is its icon's colour (`cyan`, `amber`, `emerald` or `ruby`), and `with` names its settings. All but `plugin` are optional |
| `plugins` | The settings, by plugin id and then by name |

- **The file says where things start.** What people choose for themselves wins,
  and is saved for that applet only: other applets, and the Master Studios, aren't
  affected.
- **`fixed`** lists the settings people can't change. Those come from the file
  every time, whatever was saved, and the plugin shows them greyed.
- **The same plugin can be there twice**, as above, each with its own settings.
  Give each a `colour` to tell them apart. It works for the jewels and the flat
  icons. The *Classic* pictures come in one colour only, so there they look alike.
- **A mistake stops it, with the reason**: a misspelt setting, an unknown
  theme, settings nothing uses. A plugin that isn't installed doesn't stop it:
  its place on the bar says it's missing.
- Comments (`//`) are fine, and so is a comma after the last item.

So far only OS Commander takes settings from the file
([which ones](#settings)). Any plugin can be on the bar.

> `allow` and `fixed` keep an application simple. They aren't a lock: anyone
> who can edit the file can change them. Never put a password or a key in it.

**Taking settings in your own plugin.** Read them from
`context.preferences()` as usual: the file's values are already in front of
what's saved. List them in `settings()`, so that a mistake is caught, or a
setting meant for something else:

```java
public final class Swatch implements DPlugin {
    public String id()   { return "com.example.swatch"; }
    public String name() { return "Swatch"; }

    public List<PluginSetting> settings() {
        return List.of(PluginSetting.choice("colour", "Colour", "What colour it is.", "teal", Map.of("teal", "Teal", "red", "Red")));
    }

    public JComponent createView(PluginContext context) {
        JTextField colour = new JTextField(context.preferences().get("colour", "teal"));
        // Grey it if the application keeps it as it is.
        colour.setEnabled(context.configured("colour").map(value -> !value.fixed()).orElse(true));
        return colour;
    }
}
```

### The Meta Creator: building an applet on screen

The **Meta Creator** writes applet files for you. It's in the *Admin* group of
both Master Studios, beside the Plugin Manager.

- **Start** with **New**, which gives an applet called *My applet* with one
  group, or **Open…** an applet file, such as `applets/disk-doctor.json`.
- **The bar** is on the left: groups in bold, with their plugins underneath.
  Choose a plugin in the list below it and press **Add** to put it in the
  chosen group. **Add group**, **Up**, **Down** and **Remove** do what they say.
- **Choose a group or a plugin** to change it on the **Details** tab. The
  applet's own settings come first: its name, id, themes, breadcrumbs and
  icons. A plugin has the name it has on the bar, its icon colour, the name
  its settings are kept under, and which group it's in.
- **Its settings** are below, as the plugin describes them. Leave a setting
  empty for the plugin's own default. Tick **Fixed** to stop people using the
  applet from changing it. A plugin that describes no settings says so.
- **The same plugin twice**: choose it and press **Add again**. The copy gets
  its own settings, starting as a copy of the first one's. Rename it, and the
  name its settings are kept under follows, unless you've chosen one yourself.
- **Check** lists every problem on the **Problems** tab, each saying which
  group or plugin it's about. Double-click one to go there. Errors stop the
  file being saved. Warnings don't: a plugin that isn't installed here, or a
  colour the *Classic* icons can't show.
- **The File tab** shows exactly what will be saved.
- **Save** and **Save as…** check first, and ask before saving over a file.
- **Run it** shows the two commands that run the saved file, one for each
  Master Studio, with **Copy**. **Test run** starts it in a window of its own; closing
  that window leaves the Meta Creator open.

The JavaFX theme is a list in the JavaFX Master Studio and typed in the Swing one, and
the other way round for the Swing theme. The other Master Studio checks a typed name
when it runs the file.

Plugins that are off in the Plugin Manager are still offered, marked *(off
here)*: an applet starts its own copies, whatever Master Studio has turned off.

> **Saving drops comments.** A file saved by the Meta Creator has no `//`
> comments, because they're lost when the file is read. When you open a file
> that has some, it says so. Saving over it offers to save a copy beside it
> instead, such as `disk-doctor-copy.json`.

### Export App Deck: handing an App Deck to someone else

An App Deck (an applet file, such as `applets/disk-doctor.json`) normally
needs Master Studio and Gradle to run. **Export App Deck…**, beside **Check**
in both Master Studios' Meta Creators, makes it into a zip that runs on its own.
There are three kinds:

| Kind | What's in it | The other computer needs |
|---|---|---|
| **Condensed Desktop Zip** | The App Deck, a small runner, and only the jars its Cartridges use, with `run.sh` and `run.bat` | Java 21 or newer |
| **Self-Contained Native Zip** | The same, made into an app with its own trimmed Java, by jlink and jpackage | Nothing. It's for the system it was made on only |
| **Condensed Web Zip** | DFramework Web as built, opening straight into the App Deck | A web server, any kind |

1. **Choose the kind.** The native kind needs a full JDK 21, with jlink and
   jpackage. Running on anything less, it's turned off and says why.
2. **Choose the toolkit**, for the desktop kinds: **Swing**, the usual
   choice, or **JavaFX**. A JavaFX export only runs on the kind of computer
   it was made on (Windows, Linux or macOS), because JavaFX's own jars are
   made for one system. The Swing Master Studio hasn't got JavaFX's jars, so make
   JavaFX exports from the JavaFX Master Studio. Both Master Studios can make Swing ones.
3. **Include the assistant behind Explain** is off. Turned on, it adds
   `dframework-ai` and the Anthropic SDK, so Explain works on the other
   computer when `ANTHROPIC_API_KEY` or `OPENROUTER_API_KEY` is set there. It makes the export about
   38 MB bigger: Disk Doctor's Swing zip is about 15 MB without it.
4. **The web Admin group**, for the web kind: Settings, About DFramework and
   the Plugin Manager are always there. Untick **Backups** to leave it out.
5. **Export…** checks the App Deck, as Save does. Errors stop it and show the
   Problems tab. So does a Cartridge that isn't installed here, which Save
   only warns of, because the export couldn't include it. Changes that
   aren't saved are exported as they are on screen, and the dialog says so.
6. **Choose where to save it.** The name it suggests comes from the App
   Deck's id, such as `disk-doctor-swing.zip`, `disk-doctor-swing-linux-x64.zip`
   or `disk-doctor-web.zip`. It asks before replacing a file.
7. **The output** shows each step as it happens, including everything jlink
   and jpackage print. Then it shows what went in, and **Open folder**
   shows the zip.

The work is done in a temporary folder, deleted afterwards. Only a finished
zip is put where you chose.

**Running an export**
- **Condensed Desktop Zip:** unzip it, then double-click `run.bat` on
  Windows, or run `./run.sh` on Linux and macOS (`sh run.sh` if it won't
  start). Either one checks there's a Java 21 or newer, from `JAVA_HOME`
  or the `PATH`, and says plainly if there isn't, waiting until you've read it. `run.sh --check` says
  whether every Cartridge it needs is there, without opening a window.
- **Self-Contained Native Zip:** unzip it, then start `Disk Doctor.exe`
  (Windows), `Disk Doctor.app` (macOS) or `Disk Doctor/bin/Disk Doctor`
  (Linux). It isn't signed, so Windows SmartScreen and macOS Gatekeeper may
  warn the first time. Its `README.txt` says how to get past them.
- **Condensed Web Zip:** copy what's in it onto any web server, at the top
  or in a folder: Nginx, Apache, GitHub Pages, the D Server, or
  `python3 -m http.server` to try it. It opens straight into the App Deck.
  Its bar has the App Deck's own groups, then Admin, and none of DFramework
  Web's own screens. DNS Dig, Signature Manager and Certificate Inspector
  work live there, in the browser, on any server. The other Cartridges show
  their settings and sample data, labelled as a preview.

Each zip has a `README.txt` saying how to start it and a `CONTENTS.txt`
listing its Cartridges and every jar.

DPaint exports itself, from its own window: [Exporting DPaint](#exporting-dpaint).

A Cartridge built in Cartridge Builder goes in with the file it was made
from, beside the App Deck's own (chapter 31, *In App Decks*).

Every Cartridge can be exported, in every kind, from both Master Studios. That
includes Time in Java, whose Joda-Time library has no module description of
its own: the export finds it by the name Java gives it, as Java does when
the App Deck runs.

### AI assistance: `AiAssistant`

A host can offer plugins an AI model through `PluginContext.ai()`. The
library defines only a small `AiAssistant` interface. The `dframework-ai`
module provides one backed by Claude, and like plugins it's found
automatically when it's on the classpath.

```java
Optional<AiAssistant> ai = context.ai();
if (ai.isPresent() && ai.get().setupHint().isEmpty()) {
    AiAnswer answer = ai.get().ask(
            new AiPrompt("You explain ping results in plain English.", "Explain this:\n" + output),
            text -> System.out.print(text));    // called as the answer is written
    context.audit("explain", Map.of("model", answer.model(), "outputTokens", answer.outputTokens()));
}
```

- `ask` blocks until the answer is complete, so call it off the Swing
  thread (a `SwingWorker` or `DBusyPanel.run`). Interrupting the thread
  stops the request.
- `setupHint()` says what the user must do first, such as set an API key,
  so you can show it instead of failing.
- Failures arrive as `AiException`, with a message written for the user
  and a `kind()`: not set up, rejected key, rate limited, network, refused
  or cancelled.

`dframework-ai` sends the prompt one of two ways, chosen when the
application starts:
- **Through OpenRouter**, when the `OPENROUTER_API_KEY` environment
  variable is set. The user chooses the model.
- **To Anthropic**, otherwise. The user chooses among the Claude models the
  key can use.

An assistant that goes through a service such as OpenRouter says so with
`gateway()`, and one that offers a choice of models has a `modelChoice()`.
The explain panes use both, so a plugin needs no code of its own for them.

```java
Optional<AiModelChoice> choice = context.ai().flatMap(AiAssistant::modelChoice);
if (choice.isPresent()) {
    AiModelList list = choice.get().load();         // slow the first time: call it off the event thread
    List<AiModel> geminis = AiModel.narrow(list.models(), "gemini", choice.get().chosen());
    choice.get().choose("google/gemini-4-neon");    // remembered for next time
}
```

---

## 19. The DNS Dig plugin

DNS Dig is both a real tool and a worked example of a plugin. It runs the
standard `dig` command and explains what it's doing. It comes in two
toolkits, which share their settings and audit history:
- **Swing:** the `dframework-dig` module, in the Swing Master Studio's Plugins group;
- **JavaFX:** the `dframework-dig-fx` module, under *Plugins* in the JavaFX Master Studio.

Both are drawn on top of `dframework-dig-core`, which holds everything that
isn't the user interface.

**The form**
- **Name**, **Type** (A, AAAA, MX, NS, TXT, CNAME, SOA, CAA, SRV, PTR, DS,
  DNSKEY, ANY) and **Server**, which is blank for your system's resolver.
  The ▾ button offers Cloudflare, Google, Quad9 and OpenDNS.
- **Switches:** Short (`+short`), Trace (`+trace`), DNSSEC (`+dnssec`),
  TCP (`+tcp`), Answer only (`+noall +answer`), No recursion (`+norecurse`)
  and Reverse (`-x`, which takes an IP address).
- **Timeout** in seconds (`+time=`).
- <kbd>Enter</kbd> or **Dig** runs the lookup, and **Stop** cancels it.

**The results**
- **Status line:** for example
  `NOERROR · 5 answers · 6 ms · asked 1.1.1.1 over UDP · 161 bytes`. Green
  means NOERROR, amber NXDOMAIN, and red a failure.
- **Answers:** a searchable table of the records returned. With Trace on,
  records are grouped by the server that returned them
  (`Hop 2 · a.root-servers.net (20 ms)`).
- **Raw output:** dig's own text, shown as it arrives.

**Explain with AI**

After a lookup, **Explain with AI** asks the model you chose, from
Anthropic or through OpenRouter, to explain the result in plain English: what was asked,
what the records mean, anything worth checking, and sometimes a follow-up
command to try.
- **Streaming:** the explanation appears in the **AI explanation** tab as
  it's written. **Stop** cancels it.
- **Footer:** shows the model that answered, the tokens used and the time
  taken.
- **What was sent to Claude** (collapsible) shows the exact instructions
  and data sent.
- **Disclosure:** the tab says plainly where explaining sends the command and
  dig's output: to Anthropic, or to OpenRouter and on to the company that
  makes the model you chose.
- **Audit:** every explanation is recorded in the audit log with the model,
  tokens and outcome.

To set it up, give the application an Anthropic API key (from the Claude
Console at [platform.claude.com](https://platform.claude.com)) and restart:

```sh
export ANTHROPIC_API_KEY=sk-ant-...
./gradlew :dframework-demo:run
```

Until then, the button explains what to do instead, and nothing is sent.
Explanations use Claude Opus 5.5 at medium effort until you choose another
model. A typical explanation is around a thousand tokens in and a few hundred
out, a cent or two with Opus 5.5.

**Choosing a Claude model.** The **AI explanation** tab has a **Model** row
at the top:
- **The dropdown** lists the Claude models your key can use, from
  Anthropic. Hover over one to see its full name. The box beside it narrows
  the list as you type.
- **Picking a model** chooses it in every Cartridge, and the application
  remembers it for next time. Models differ in price, so check
  Anthropic's prices before settling on one.
- **If the list can't be loaded,** the tab says so, and the dropdown offers
  a short built-in list instead.
- **To start with another model,** start the application with
  `-Ddframework.ai.model=<model id>`. It's used until you pick one in the
  dropdown.

#### Through OpenRouter

[OpenRouter](https://openrouter.ai) passes a request on to models from many
companies, such as Anthropic, OpenAI, Google, xAI, Meta, Mistral and
DeepSeek, with one key and one account's credit. To use it for **Explain
with AI**, put your OpenRouter key in the `OPENROUTER_API_KEY` environment
variable and restart the application.

On Linux or macOS, for this terminal:

```sh
export OPENROUTER_API_KEY=your-openrouter-key
./gradlew :dframework-demo:run
```

To keep it, add the `export` line to `~/.bashrc` or `~/.zshrc`.

On Windows, for this Command Prompt only:

```bat
set OPENROUTER_API_KEY=your-openrouter-key
gradlew.bat :dframework-demo:run
```

To keep it, run `setx OPENROUTER_API_KEY your-openrouter-key` once, or add
it under *Settings › System › About › Advanced system settings ›
Environment Variables*. Then open a new Command Prompt, because `setx`
changes only windows opened after it. In PowerShell, for this window only:
`$env:OPENROUTER_API_KEY = "your-openrouter-key"`.

The application only reads the key. It doesn't store it, and it never
shows it or writes it to the audit log, settings or messages. It sends the
key only to OpenRouter.

While `OPENROUTER_API_KEY` is set, Explain goes through OpenRouter even if
`ANTHROPIC_API_KEY` is set too. Without it, Explain goes to Anthropic as
before. With neither, the tab says how to set up either one, and nothing is
sent.

**The Model dropdown.** Through OpenRouter, the **Model** row offers models
from many companies:
- **The dropdown** lists OpenRouter's models by their ids, such as
  `anthropic/claude-opus-5.5`. Each company's models are together. Hover
  over one to see its full name.
- **The box beside it narrows the list as you type.** It keeps the models
  whose id or name has every word typed: `opus` leaves the Claude Opus
  models, and `gemini 4` leaves Gemini 4's. The model you're using always
  stays first, so narrowing never changes it. <kbd>Enter</kbd> or
  <kbd>↓</kbd> opens the narrowed list.
- **Picking a model** in the list chooses it. The application remembers the
  choice, so it's used again next time, in every Cartridge.
- **The first choice** is `anthropic/claude-opus-5.5`.
- **The list** comes from OpenRouter's public list of models, which needs
  no key. It is loaded once each time the application starts. The `:batch`
  entries are left out, because they are for a different kind of request.
  If the list can't be loaded, the tab says so, and the dropdown offers a
  short built-in list instead.

**Where the prompt goes.** Explaining sends the command and its output to
OpenRouter, which passes them to the company that makes the model you
chose. The tab says so before you press the button. The footer names the
model that answered, for example "Answered by anthropic/claude-opus-5.5
through OpenRouter". The audit entry records the model and
`"gateway": "OpenRouter"`. OpenRouter charges the explanation to your
OpenRouter credit, at the price of the model you chose.

If something goes wrong, the tab says what in plain words:
- the key was rejected;
- the account has no credit left;
- OpenRouter doesn't know the model;
- OpenRouter can't be reached.

**Under the hood** (collapsible, and it stays closed if you close it)
- **The exact command** that runs when you press Dig. It updates as you
  change the form, and **Copy** puts it on the clipboard to paste into a
  terminal.
- **Every command run this session**, with time, result and duration.
- **Where the audit log is.** Every lookup is recorded there, with the
  command, the server, the result and how long it took.

**Safety**
- dig runs **without a shell**, so nothing typed into the form can run a
  different command.
- A name or server can't start with `-`, `+` or `@`, which dig would read
  as its own options. For example, `-f /etc/passwd` would make dig read a
  local file. That text is blocked as you type.

If `dig` isn't installed, the plugin says how to install it
(`sudo apt install bind9-dnsutils` on Debian or Ubuntu) and still shows the
commands it would run.

To use DNS Dig in your own application, put `dframework-dig` on the runtime
classpath and host plugins as shown in [chapter 18](#18-plugins-dplugin-and-dpluginhost).
For JavaFX, put `dframework-dig-fx` on the module path and use
`FxPluginHost` (see [Plugins in JavaFX](#plugins-in-javafx-fxplugin-and-fxpluginhost)).
To offer **Explain with AI** there too, add `dframework-ai` and start the
application with `--add-modules=ALL-MODULE-PATH`: nothing `requires` the
Anthropic SDK's modules, so Java won't load them otherwise.

---

## 20. The Git Browser plugin

The Git Browser explores a git repository **read-only** and shows every
git command it runs. It comes for Swing (`dframework-git`) and JavaFX
(`dframework-git-fx`), sharing one engine (`dframework-git-core`), so both
look and behave alike, and share remembered settings and audit history. It follows the same rules
as DNS Dig: no shell, validated input, an "Under the hood" pane, an audit
record for every command, and an optional AI explanation.

**Opening a repository.** Type or **Browse…** to any folder inside a
repository and press **Open**. The browser finds the repository's top folder
and shows the current branch. It remembers the last repository. The first
time, it opens the repository containing the folder the application was
started from. That works from any folder inside the repository, so starting
Master Studio with `gradlew run` (which runs in `dframework-demo`) opens
DFramework itself. If that folder isn't in a repository, the box is left
empty for you to choose one.

**Commands tab.** Choose from a dropdown of common read-only commands. Each
has a one-line description:

| Command | Runs |
|---|---|
| Status | `git status --short --branch` |
| Recent commits / All branches | `git log --oneline --graph --decorate [--all] -n <limit>` |
| Show a commit | `git show --stat --format=fuller <revision>` (default HEAD) |
| Unstaged / Staged changes | `git diff --stat`, `git diff --cached --stat` |
| Branches, Tags, Remotes | `git branch --all -vv`, `git tag --list -n1`, `git remote -v` |
| Contributors | `git shortlog -sne HEAD` |
| Reflog, Stashes | `git reflog -n <limit>`, `git stash list` |
| Tracked files | `git ls-files` |
| History of a file, Blame a file | `git log --follow -- <path>`, `git blame -- <path>` |
| Describe, Object counts | `git describe --tags --always --dirty`, `git count-objects -v -H` |
| Repository settings | `git config --local --list` |

Where a command needs one, a **Revision** (such as `HEAD~3`, `main` or
`v1.0`) or **Path** box is enabled, and **Limit** sets how many entries
commands like `log` show. Output appears as it arrives. Very large output
stops at 20,000 lines, and the status line says so. When a command prints
nothing, the output says what that means. For example, "Nothing is staged."
or "No stashes.", and a status with no changes says "Nothing to commit: the
working tree is clean."

**Objects tab: git's own storage.** Git stores everything as objects:
*commits* point to a *tree* (a folder listing) and to their *parents*;
trees list *blobs* (file contents) and other trees. The Objects tab lets you
walk them:

- Type or paste an object and press **Inspect** or Enter: `HEAD`, `HEAD~3`,
  `main^{tree}`, `HEAD:README.md` (a file as of a commit) or an object id.
- **The dropdown** lists, in this order:
  - objects you inspected recently;
  - `HEAD`, `HEAD^{tree}` and `HEAD~1`;
  - every branch, remote branch and tag, newest first;
  - the commits in the graph, each with its description.

  Arrow keys move through the list. Enter or a click inspects the chosen
  entry. In JavaFX the list is a menu button beside the box rather than a
  dropdown inside it, so the box keeps its own filtering and checks.
- You see its type, full id and size, then its content:
  - **Commits** and **tags** show their text, with buttons to follow their
    **tree** and **parent** (or tagged **object**) links.
  - **Trees** show a table of entries. Double-click one to go inside.
  - **Blobs** show the file's text. Binary files, and files over about
    2 MB, are summarised rather than shown.
- A breadcrumb trail (`HEAD › tree 569ee81 › README.md`) lets you step back.

**Graph tab: the commit graph.** The tab draws the history as a graph, with
branches splitting off and merging back, and badges for branches, tags,
remote branches and HEAD. It's drawn the first time you open the tab, and
again for each repository you open.
- **All branches:** on by default. Turn it off to see only the current
  branch's history.
- **Limit:** how many commits to draw, newest first. The default is 500.
  The status line says when the limit was reached.
- **Refresh:** runs the command again.
- **Opening a commit:** double-click a commit, or select it and press Enter,
  to open it in the Objects tab.
- **Copying an id:** <kbd>Ctrl</kbd>+<kbd>C</kbd> copies the selected
  commit's full id.

It runs one command, shown under the hood and audited as *graph*:
`git log --all --topo-order --decorate=full -n 500 --format=…`.
`--topo-order` puts every commit after all its children, which the drawing
needs.

Each inspection runs four commands, all shown and audited:
`rev-parse --verify` (the full id), `cat-file -t` (type), `cat-file -s`
(size) and `cat-file -p` (content).

**Read-only, deliberately.** The browser can't change a repository:
- **Fixed menu:** there's only a menu of read-only commands, with no way to
  type an arbitrary one.
- **No hidden writes:** git runs with `GIT_OPTIONAL_LOCKS=0`, so even
  `git status` doesn't quietly rewrite the index, and with
  `GIT_TERMINAL_PROMPT=0`, so it never stops to ask for a password.
- **No option injection:** a revision or path can't start with `-`, so it
  can't be read as an option (`--output=<file>` would make some commands
  write a file). Revisions also go after `--end-of-options` and paths after
  `--`, so git rejects such text even if it got through.

**Under the hood** shows the next command exactly as it runs, environment
variables included, ready to **Copy** into a terminal. It also lists every
command run this session, marked *open*, *run*, *graph* or *inspect*; hover over one
to see it in full.

**Explain with AI** (when an AI assistant is installed) explains the last
output: a log, a status, a blame, the graph, a commit or a tree. As with DNS Dig, the
tab says what is sent, shows the exact prompt, and audits the request.
Commit messages and file contents are passed to the model as data, never as
instructions.

---

## 21. The Time in Java plugin

**Time in Java** is a plugin for giving a talk. It comes for Swing
(`dframework-time`) and JavaFX (`dframework-time-fx`), sharing one engine
(`dframework-time-core`), so both teach the same lessons and remember the
same place. It shows how hard time is to handle, by walking through Java's own
attempts: `java.util.Date` (1996), `Calendar` (1997), Joda-Time (2005) and
`java.time` (2014). Then it goes beyond the calendar, to leap seconds, GPS
time and Einstein's correction for GPS clocks.

**Every example runs live.** When you press **Run**, the code on screen is
compiled by the JDK's own compiler and run, and what it prints appears
underneath. Nothing is canned:
- **Live editing:** you can change the code in front of an audience and run
  it again. **Reset** puts the original back.
- **The whole file:** **Whole file…** shows the complete source that's
  compiled, imports included.

### A lesson

Each lesson has:
- a title and a short story setting the scene;
- **two examples:** on the left, in red, the pitfall, usually the old API;
  on the right, in green, the fix, usually `java.time`;
- a **takeaway**: one line to remember.

The two examples sit side by side on a wide screen, and one above the other
on a narrow one. In a small window the lesson scrolls, rather than
squeezing the code.

The output shows what the code printed. It also shows:
- the compiler's warnings, in amber, such as "`Date(int,int,int)` has been
  deprecated";
- any exception, in red, with the line that threw it. In some lessons, the
  exception *is* the fix: `LocalDate.of(2026, 2, 30)` refuses to make a
  30 February;
- how long compiling and running took.

### The lessons

| Era | Lessons |
|---|---|
| 1996 `java.util.Date` | 1. Year 3926, month 11 · 2. A Date isn't a date · 3. The date that changed itself |
| 1997 `Calendar` | 4. February 30th is March 2nd · 5. SimpleDateFormat and threads · 6. YYYY isn't yyyy · 7. Same date, ten days apart |
| 2005 Joda-Time | 8. Joda-Time: the fix that came first · 9. The hour that doesn't exist |
| 2014 `java.time` | 10. A day isn't 24 hours · 11. 31 January plus a month · 12. How old are you? · 13. Nine o'clock where? · 14. Testing tomorrow, today |
| GPS and Einstein | 15. 23:59:60 · 16. GPS time: 18 seconds ahead · 17. Einstein's correction |

A few highlights:
- **Lesson 5** shares one `SimpleDateFormat` between eight threads.
  Hundreds of the 4,000 parses come back as wrong dates or exceptions, and
  the numbers change on every run. The `java.time` version gets none.
- **Lesson 7:** Shakespeare and Cervantes both died on 23 April 1616, ten
  days apart, because England and Spain used different calendars.
- **Lesson 17** works out the special and general relativity effects on a
  GPS satellite's clock (−7.2 and +45.7 µs a day). That's about 12 km a
  day of error if uncorrected. It then shows the fix: the satellite clocks
  are set to 10.22999999543 MHz before launch.

### Presenting

- **Moving between lessons:** Page Down and Page Up (what presentation
  clickers send), the arrow keys, or **Previous** and **Next**. The
  **timeline** at the top shows where you are; click an era to jump there.
- **Running:** **Run both** runs the old way, then the new way, as does
  <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>Enter</kbd>.
  <kbd>Ctrl</kbd>+<kbd>Enter</kbd> runs the example you're editing.
- **Presenter mode** enlarges all the text and buttons and hides the
  lesson list, for a projector.
- **Remembered:** the lesson you were on and presenter mode, so you can set
  up before the talk.
- **The command palette** has *Next Lesson*, *Previous Lesson*, *Run Both
  Examples*, *Presenter Mode On or Off* and *Show or Hide Under the Hood*.

**In JavaFX** the code is coloured while you read it, and turns plain while
you edit it: click where you want the caret, type, and the colours come back
when you click away. JavaFX 21 has no built-in text area that colours text,
so the view swaps a coloured reader for a plain editor. The keys are the
same, Page Up and Page Down included while editing.

**Explain with AI** (when an AI assistant is installed) explains the last
example run: the code, its output, and the lesson it illustrates.

**Under the hood** starts collapsed here, because in a talk the examples
come first. It shows the equivalent `javac` command and lists every
example run this session; each run is recorded in the audit log as *run*,
noting whether the code had been edited.

**Requirements.** The examples need a JDK, not just a Java runtime, because
they're compiled as you watch. Without a compiler, the lessons still show,
but **Run** is disabled. The Joda-Time lessons use the Joda-Time library,
which the module brings with it.

**They can't break before the talk.** A test runs every example and checks
that it still prints what its lesson says it does. If a JDK or Joda-Time
update ever changes a result, the build fails rather than your demo.

---

## 22. The App Manager plugin

**App Manager** is for when an app misbehaves: it stops responding, a
shortcut stops working, or the clipboard goes strange. It's modelled on
Windows 11's *Settings › Apps*, and it works on Linux and Windows. It lists
the apps you're running and offers the fixes that usually work: quit, force
quit, restart and reset, plus restarting the background services behind
sound, the clipboard and screenshots.

It isn't a task manager. It thinks in apps, not processes, so Firefox with
its twenty processes is one row. And like DNS Dig and the Git Browser, it
shows exactly which command each action runs.

It comes for Swing (`dframework-apps`) and JavaFX (`dframework-apps-fx`).
Both share one engine (`dframework-apps-core`) and one plugin id, so they
share settings and audit history. In either Master Studio, it's under
**Plugins › App Manager**.

### The apps

- **Refresh** lists everything again. App Manager also lists again after
  every action.
- **Running only** is on at first. Turn it off to see every installed app,
  so you can **Start** one.
- **Show helpers** (Linux) adds the entries hidden from menus: portals, URL
  handlers and the like.

The table shows each app's **Name**, **State**, **Memory** and number of
**Processes**. The filter box takes the usual table syntax: try
`state:stopped` or `memory:GB`.

Choose an app to see its details:
- how it was installed (a Flatpak, a Snap, a Microsoft Store app…);
- how long it's been running, and with how much memory;
- what it says about itself;
- a warning if quitting it would close other programs, or App Manager
  itself;
- its processes: PID, state, memory, CPU, how long each has run, and the
  command line. CPU is an average over each process's lifetime, as `ps`
  reports it.

**How it finds an app's processes:**
- **On Linux**, it reads the desktop entries, the files that put apps in
  your menu, and matches your processes (from `ps`) to them:
  - a Flatpak by its sandbox (`flatpak ps`);
  - a Snap by its `/snap/<name>/` folder;
  - anything else by its program's path or name. A script counts by its
    own name, so `python3 /usr/bin/terminator` is Terminator.

  A program an app started that belongs to no app of its own, such as a
  terminal's shells, is listed as *started by it*.
- **On Windows**, a Store app owns every process running from its package's
  folder, as *Settings › Apps* sees it. Any other program with a window is a
  *desktop program*, along with every process running the same `.exe`.

### The actions

| Action | On Linux | On Windows |
|---|---|---|
| **Quit** | `kill -TERM` to its main processes | `taskkill /PID`, which asks its windows to close |
| **Force quit** | `kill -KILL` to every process (`flatpak kill` for a Flatpak) | `taskkill /F /T`: the same as *Settings*' **Terminate** |
| **Restart** | Quit (forcing it if it won't go), then Start | the same |
| **Resume** | `kill -CONT`, for an app that's *Stopped* (by Ctrl+Z in a terminal, or a debugger) | not needed |
| **Start** | `gio launch` the desktop file (or `gtk-launch`, or its command) | `Start-Process`, with `shell:AppsFolder\…` for a Store app |
| **Reset…** | moves its settings, data and cache into a backup | `Reset-AppxPackage`, Store apps only. There's no backup |
| **Restore…** | puts a backup back | not available |

**Quit** waits five seconds for the app to close. It may ask you to save
something; if it's still there after that, App Manager says so, and
**Force quit** ends it at once. Force quit asks first, because unsaved work
is lost.

**What App Manager won't do:**
- **Quit the desktop itself.** GNOME Shell, Plasma, KWin and Xorg are
  refused, because ending them could end your session.
- **Signal a process that's no longer the same one.** Before each signal
  it lists processes again and only acts on those with the same command
  line, running at least as long as before. A process id reused in the
  meantime is left alone.
- **Reset or restore a running app.** It would write its settings straight
  back.

It also warns when quitting an app would close App Manager itself. That
happens if you started Master Studio from a terminal and then quit the terminal,
and it works however far down the tree App Manager is.

### Reset and Restore (Linux)

**Reset** gathers what the app keeps, shows every item with its size, and
moves the ones you leave ticked into a backup:
- its folders under `~/.config`, `~/.local/share`, `~/.local/state` and
  `~/.cache`;
- `~/.var/app/<id>` for a Flatpak, and `~/snap/<name>` for a Snap;
- `<name>rc` and `<name>.conf` files;
- its dconf settings, such as `/org/gnome/nautilus/`.

App Manager matches these by the app's id, program and window class,
**never its display name**: "Files" or "Calendar" could be anything's. It
never offers folders that every app shares, such as `gtk-3.0`, `autostart`
or `keyrings`.

The backup goes in
`~/.local/share/dframework/app-manager/backups/<app>/<date and time>/`,
with a `backup.properties` file saying what came from where:
- folders and files are moved there with `mv -n -T`, which never
  overwrites anything;
- dconf settings are saved with `dconf dump`, then cleared with
  `dconf reset -f`.

**Restore** offers the app's backups, newest first:
- **It's undoable.** What the app has made since the reset is moved into a
  new backup first, so a restore can be undone too.
- **A used backup isn't offered again.** Once restored, its manifest is
  renamed `backup.restored.properties`.

On Windows, **Reset** is Windows' own: it clears a Store app's data, exactly
as *Settings › Apps › Advanced options › Reset* does. The dialog says
plainly that there's no backup. Windows can't reset a desktop program, so
App Manager says that, and suggests looking in the program's own options.

### Services

The **Services** tab lists what runs in the background, with **Restart**,
**Stop** and **Start**. Try `state:failed` in its filter.

- **On Linux**, these are your systemd user services
  (`systemctl --user`): PipeWire for sound, the desktop portals behind
  screenshots and file pickers, the keyring, and so on. App Manager won't
  stop the ones your session depends on (D-Bus, GNOME Shell, Plasma), and
  it warns before restarting them. On KDE the clipboard (Klipper) lives
  inside Plasma's shell, so restarting `plasma-plasmashell.service` should
  fix it.
- **On Windows**, the shell's own helpers come first. Restarting one is the
  usual fix, and it needs no administrator:

  | Helper | What it does |
  |---|---|
  | `explorer.exe` | the taskbar, desktop and file windows |
  | `TextInputHost.exe` | the clipboard history, emoji and touch keyboard panels (Win+V, Win+.) |
  | `ScreenClippingHost.exe` | the screen snipping overlay (Win+Shift+S) |
  | `StartMenuExperienceHost.exe` | the Start menu |
  | `SearchHost.exe` | Windows Search |
  | `ShellExperienceHost.exe` | notifications, quick settings and the calendar |
  | `ctfmon.exe` | keyboard layouts and input methods |

  **Restart** ends the helper (`taskkill /F /IM`), and Windows starts it
  again. Explorer and `ctfmon` are the exceptions: if Windows hasn't
  brought them back within four seconds, App Manager starts them itself.
  The other helpers come back when they're next needed. The helpers can be
  restarted but never just stopped.

  Below the helpers are the Windows services (`Restart-Service` and
  friends). Changing most of them needs an administrator. When Windows
  refuses, App Manager says so and suggests running it as administrator,
  or the Services app (`services.msc`).

### Fixes worth knowing

| Problem | Try |
|---|---|
| An app is frozen, or *Not responding* | **Quit**, then **Force quit** if it won't go |
| An app is *Stopped* | **Resume** |
| An app misbehaves every time it starts | **Reset** (on Linux, **Restore** undoes it) |
| Snipping Tool ignores Win+Shift+S | **Force quit** Snipping Tool, or restart `ScreenClippingHost.exe` |
| Win+V's clipboard history won't open or is stuck | restart `TextInputHost.exe` |
| The taskbar or Start button stops responding | restart `explorer.exe` |
| No sound (Linux) | restart `pipewire.service`, `pipewire-pulse.service` and `wireplumber.service` |
| Screenshots or file pickers fail in a Flatpak app (Linux) | restart `xdg-desktop-portal.service` |

### Asked by another plugin

Other plugins can ask App Manager to show the app a process belongs to:
`context.open("com.dframework.apps", Map.of("pid", "1234"))`, with an
optional `"program"` name for the message if no app owns it (the keys are
`AppsInfo.PID_REQUEST` and `PROGRAM_REQUEST`). App Manager lists its apps
again, so a process that has just started is found, turns on *Show helpers*
if the owner is a helper, and selects it. Port Watch's **Show in App
Manager** uses this.

### Under the hood, and AI

**Under the hood** shows the command the main action would run for what
you've chosen: `kill -TERM 4572` for a running app, `gio launch …` for one
that isn't, `systemctl --user restart …` for a service. **Copy** puts it on
the clipboard. *Run this session* lists every action's commands, with their
results and times.

Everything is recorded in the audit log:
- **each command** as a record of its own: the command line, what it was
  for, its outcome, exit code and duration;
- **each action's result** as one more record (`quit.result`,
  `reset.result`, …), with its summary.

Listings are audited too, but kept out of *Run this session*, because they
happen after every action.

With an assistant set up (see [chapter 18](#ai-assistance-aiassistant)),
**Explain with AI** describes the chosen app or service. It sends:
- an app's processes (up to 40, with command lines cut to 300 characters);
- or a service's state and, on Linux, its last 60 log lines.

The answer says what it is, whether it looks normal, and what to try,
gentlest first.

The command palette has **Refresh Apps**, **Quit Selected App**, **Restart
Selected App**, **Show Services**, **Show or Hide Under the Hood** and, with
an assistant, **Explain Selected App with AI**.

---

## 23. The D Server plugin

**The D Server** serves a folder over HTTP, so you can look at a web page
you're making in a real browser, or hand files to a phone or another
computer on your network. Press **Start** and each request appears in a
table as it arrives: who asked, for what, and what they got.

It uses the JDK's own file server, the one behind `jwebserver` (JDK 18 and
later), so *Under the hood* shows a `jwebserver` command that does exactly
the same, not an approximation. Copy it to serve the folder without the D
Server.

It comes for Swing (`dframework-serve`) and JavaFX (`dframework-serve-fx`).
Both share one engine (`dframework-serve-core`) and one plugin id, so they
share settings and audit history. In either Master Studio, it's under
**Plugins › D Server**.

### Serving a folder

- **Folder**: type it, or press **Browse…**. `~` means your home folder.
- **Port**: 8000 at first. If it's taken, the D Server says so; try 8080
  or any other number above 1023 (lower ones need administrator rights).
- **Share on my network** is off at first: only this computer can see the
  folder, at `http://127.0.0.1:8000/`. Turn it on to serve every device on
  your network; the D Server asks first, and shows the address to use from
  the others.
- **Start** and **Stop**. While it's serving, **Open in browser** opens the
  address and **Copy address** copies it.

The **Requests** table shows each request's **Time**, **From**, **Method**,
**Path**, **Status** and **Size**. Filter it with the usual table syntax:
try `status:404` to see what's missing.

### What it won't serve

The file server is careful, and the D Server keeps it that way:

- it only reads, answering `GET` and `HEAD` and nothing that changes files;
- hidden files and folders (`.env`, `.git`, `.ssh`) get *404 Not Found*. On
  Windows their names can still appear in a folder's list, and the
  `jwebserver` command would serve them;
- so do symbolic links, and paths that try to climb out with `..`;
- it asks before serving your whole home folder or the whole disk, and
  before sharing anything on your network.

It's plain HTTP, with no passwords and no encryption. It's for your own
computer and a network you trust, not for the internet.

### Under the hood, and AI

*Under the hood* shows the equivalent command, such as
`jwebserver -b 127.0.0.1 -p 8000 -d /home/you/site`, and this session's
starts and stops. Both go in the audit log, with how long it served and
how many requests it answered; the requests themselves don't, so a busy
page doesn't flood it.

With an AI assistant set up, **Explain with AI** explains the requests so
far: why a page got a 404, which device asked for what, and anything that
looks like probing for admin pages or secrets.

```java
// The engine, without a user interface:
try (DServer server = DServer.start(new ServeOptions("~/site", 8000, false), request ->
        System.out.println(request.method() + " " + request.path() + " -> " + request.statusText()))) {
    System.out.println("Serving at " + server.url());
    Thread.sleep(60_000);
}
```

---

## 24. The Port Watch plugin

**Port Watch** answers "what's using that port?" and "what is this program
talking to?". It lists every TCP and UDP socket on the computer: the ports
programs are listening on, who can reach them, and the connections they
have open. Choose one and **Show in App Manager** brings App Manager
forward with the app it belongs to selected.

It comes for Swing (`dframework-ports`) and JavaFX (`dframework-ports-fx`).
Both share one engine (`dframework-ports-core`) and one plugin id, so they
share settings and audit history. In either Master Studio, it's under
**Plugins › Port Watch**.

### The ports

Port Watch looks when you first open it, and again when you press
**Refresh**. Each row is one socket:

| Column | Shows |
|---|---|
| **Proto** | `tcp` or `udp` |
| **Address**, **Port** | where it is on this computer. `0.0.0.0`, `::` and `*` mean every address |
| **Usual use** | what normally uses the port, such as *SSH* for 22 or *HTTPS (web)* for a connection to 443 |
| **Who can reach it** | *This computer only* (a loopback address), *Your network* (every address, firewall allowing), or *Via* one address |
| **State** | *Listening*, *Connected*, *Closing*… in words |
| **Remote** | the other end of a connection |
| **Program**, **PID** | the program that owns it, and its process id |

- **Listening only** is on at first. Turn it off to see connections too,
  after the listening ports. Port Watch remembers the choice.
- **Keep watching** looks again every 5 seconds while Port Watch is in
  view, and points out ports that start listening, such as *New: python3
  on 8000 (tcp).* It stops when you switch away, and its looks aren't
  audited, so it doesn't flood the log.
- Filter with the usual table syntax: `program:java`, `8000` or
  `state:listening`.

Without administrator rights the system names only your own programs, so
other users' and the system's sockets show *(not shown)*. Port Watch says
how many. `sudo ss -tunapH` in a terminal shows them all.

### Show in App Manager

Choose a row and press **Show in App Manager**, or double-click it. App
Manager comes forward, lists its apps again, and selects the one that owns
the process, whether the process is the app itself, one it started, or one
further down its tree. Its status line says which, such as *Process 2376905
(code) belongs to Visual Studio Code.*, or that no app it lists owns it (a
system service, or another user's).

The button appears only when App Manager is installed. Port Watch doesn't
depend on it: it asks the host with `canOpen` and `open`
([§18](#one-plugin-opening-another-open-and-onrequest)).

### Under the hood, and AI

On Linux, Port Watch runs `ss -tunapH`: `-t` TCP, `-u` UDP, `-n` numbers
not names, `-a` listening sockets too, `-p` the programs, `-H` no header.
On Windows it asks PowerShell's `Get-NetTCPConnection` and
`Get-NetUDPEndpoint`, and `Get-Process` for the names. It only reads:
nothing it runs changes the system. *Under the hood* shows the command and
this session's looks, which go in the audit log.

With an AI assistant set up, **Explain with AI** explains the ports in
view, starting with the selected one: what each program is, whether it
should be reachable from the network, and anything that looks out of place.

```java
// The engine, without a user interface:
PortWatch.Scan scan = new PortWatch().scan();
for (PortSocket s : PortsReport.shown(scan.sockets(), true)) {
    System.out.println(s.local() + "  " + PortsReport.reach(s) + "  " + PortsReport.program(s));
}
```

---

## 25. The Certificate Inspector plugin

**The Certificate Inspector** answers "is this server's certificate all
right, and when does it run out?". Type a server and it shows the whole
chain of certificates the server sends: who each is for, who signed it, and
when it expires, plus the trusted root the chain leads to. If anything is
wrong, it says what in plain words.

It comes for Swing (`dframework-certs`) and JavaFX (`dframework-certs-fx`).
Both share one engine (`dframework-certs-core`) and one plugin id, so they
share settings and audit history. In either Master Studio, it's under
**Plugins › Certificate Inspector**.

### Inspecting a server

Type a server into **Server** and press **Inspect** (or Enter). It takes
`example.com`, `example.com:8443`, `[::1]:8443` or a pasted URL such as
`https://example.com/login`; the port is 443 unless you give one (80 for an
`http:` URL). It remembers the last server. **Stop** gives up on a slow
one.

The status line gives the verdict:

- *github.com:443 is trusted. Its certificate expires in 45 days (27 Jan
  2027).* in green, amber when the first certificate to expire has 30 days
  or fewer left. If that's not the server's own certificate, it says which.
- *isn't trusted:* in red, with the reason: a certificate has expired or
  isn't valid yet, the certificate isn't for this name (and which names it
  is for), it's self-signed, it leads to a root Java doesn't trust, or the
  server didn't send an intermediate certificate.
- Or why it couldn't look: no such server, nothing listening on the port,
  not TLS there, or no answer in 10 seconds.

### The chain

| Column | Shows |
|---|---|
| **Role** | *Server*, *Intermediate* or *Root*. *Root (trusted, not sent)* is the root from Java's trust store that the chain leads to; servers usually leave it out |
| **Issued to**, **Issued by** | the certificate's subject and issuer, by their short names |
| **Expires** | days left; amber at 30 or fewer, red once expired |
| **Key** | the key's type and size, such as *EC 256* or *RSA 2048* |

Choose a certificate to see all its details below: the full names, the
dates it's valid from and to, the names it covers, its key and signature,
whether it can sign other certificates, its serial number and its SHA-256
fingerprint. **Copy certificate** copies it in PEM form, ready for
`openssl x509 -text`. The line beside it gives the TLS version and cipher
that were agreed.

An untrusted chain is still shown: the inspector checks the certificates
exactly as an HTTPS client would, but records the verdict instead of
hanging up, so an expired or self-signed certificate can still be read.

### Under the hood, and AI

The inspector connects with Java's own TLS (no `openssl` needed), checks
the chain against Java's trust store and checks the name as a browser
would. Java's trust store isn't the operating system's, so now and then a
root that your browser trusts isn't one Java trusts, or the other way
round. *Under the hood* shows the `openssl s_client` command that shows the
same chain:

```
openssl s_client -connect github.com:443 -servername github.com -showcerts < /dev/null
```

`-servername` sends the name (SNI), so a server hosting many sites picks
the right certificate; it's left out for an IP address. Each inspection is
in the audit log, with whether it was trusted and the days left.

With an AI assistant set up, **Explain with AI** opens a menu of things to
ask about the chain shown:

| Ask | The answer |
|---|---|
| **Explain the chain** | what each certificate is for, who vouches for whom, and what to do about any problem |
| **Explain simply** | the same in everyday words, for someone new to certificates |
| **Full technical detail** | every certificate, key, signature and date, for an expert |
| **What's wrong and how to fix it** | each problem, its likely cause, the steps to fix it and how to check; or that nothing is wrong |
| **How to renew it** | when to renew, with whom, and the steps |
| **Security check** | how strong the keys, signatures and connection are, and what this check can't tell |

The answer comes in the **AI explanation** tab. Its **Model** row chooses which model
answers, and **What was sent** shows the exact request. The command palette (<kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>P</kbd>) has
each ask too. The AI sees only what the inspector found: it can't tell
which server software you run, or whether a certificate has been revoked.

### In DFramework Web

DFramework Web has Certificate Inspector too, under **Cartridges ›
Certificate Inspector**, with the same table and details. It has two modes:
- **In-browser:** paste certificates, or choose `.pem`, `.crt`, `.cer` or
  `.der` files (a chain or a bundle is fine). The browser reads them itself
  and uploads nothing. It reads them only: whether they're trusted isn't
  checked, and the page says so.
- **Local:** when a Master Studio opened the page (**Web › DFramework Web**), type a
  server and press **Inspect**. Master Studio connects and checks the chain
  exactly as this chapter describes, and records it in the audit log.

A web page can't open a connection to a server and read its certificates,
which is why inspecting a server needs Local. See
[chapter 40](#local-and-in-browser).

```java
// The engine, without a user interface:
CertInspector.Inspection inspection = new CertInspector().inspect(CertTarget.parse("github.com").orElseThrow());
System.out.println(CertsReport.status(inspection, ZoneId.systemDefault()).text());
for (CertInfo cert : inspection.path()) {
    System.out.println(CertsReport.role(inspection, cert) + ": " + cert.subjectName()
            + ", " + CertsReport.expiry(cert, Instant.now()));
}
```

---

## 26. The OS Commander plugin

**OS Commander** answers "what's in this computer, what is it doing, and
what's gone wrong?". It runs the commands an expert would, explains them in
plain words, and shows each one so you can learn it. **It only looks, unless
you tell it otherwise** in [Settings](#os-commander-safety), and it never asks
for administrator rights.

It comes for Swing (`dframework-os`) and JavaFX (`dframework-os-fx`). Both
share one engine (`dframework-os-core`) and one plugin id, so they share
settings, history and the audit log. In either Master Studio, it's under
**Plugins › OS Commander**. It has 48 operations for Linux, 31 for Windows
and 10 for macOS. The macOS ones have
only been tried on GitHub's computers.

### This computer

The system's name and version, processor, memory, graphics, disks, desktop,
Java and more. Choose a row to see under the hood where it came from.
Anything that couldn't be found says why. **Copy all** copies everything as
text, which is handy when asking someone for help.

### Operations

Choose a category, then an operation. A line below says what it tells you.
Then:

- flip its **switches**, such as *Everyone's programs*, and type any values
  it needs. Under the hood shows the command changing as you do;
- press **Run**. **Stop** ends it early and keeps what it had printed;
- sort the table or filter it, with the same syntax as any
  [`DTable`](#filtering). **As text** shows exactly what the command printed;
- **Copy result** copies the table or the text, whichever you're looking at;
- **Open App Manager** or **Open Port Watch** appears where that plugin can
  show more. App Manager opens at the selected process.

Grey operations can't run here. Choose one to see why: it's for another
system, or a program is missing (with the command to install it), or it
needs administrator rights, in which case you can copy the command and run
it yourself. It may also be one your settings don't allow.

When a Windows drive is struggling, these are the ones to try: *Using the
disk right now* and *Running VirtualBox machines* (Processes), *Which disk
is a drive on?* and *Space and health of each drive* (Disks), and *Damaged
files on a drive* (Logs).

### History

Every run, in this session and earlier ones: when, what, how it went, how
long it took, on which system, and the exact command under the hood.
Double-click a run, or press **Run again**, to repeat it with the same
choices; **Open in Operations** lets you change them first. Runs from another
system are grey and can't be repeated. Repeating one that changes the system
asks again first, every time.

What the commands printed isn't kept. The choices are, so a name you typed is
in the file, which only you can read on Linux and macOS.
**Clear history…** asks first, and leaves the audit log alone.

### Settings

| Setting | Starts at | |
|---|---|---|
| **Time limit** | 180 seconds | When an operation is stopped |
| **Most lines** | 20,000 | When an operation has printed enough |
| **Runs to remember** | 200 | 0 keeps no history |
| **Safety** | Only look | What operations may do: see below |
| **Never run** | empty | Categories, or operations by their id, with commas between |

A change is saved as you type it, once it's allowed. **Back to defaults** also
goes back to only looking, and asks again about your own operations, but
leaves **Never run** alone.

<a id="os-commander-safety"></a>**Safety** has two levels:

- **Only look** runs nothing that changes the system.
- **Ask before each change** allows it, but shows the exact command and asks
  every time. **Cancel** is the default.

Every operation that comes with OS Commander only looks, so this matters only
for ones you add. Those that need administrator rights are never run at
either level. A name on **Never run** that isn't a category or an operation
on this computer is pointed out, since a misspelt one would stop nothing.

All but `allow` are also in the
[Plugin Manager](#the-plugin-manager-dpluginmanager). **In an
[applet](#an-application-from-a-file-applets)**, the file can give
these a starting value, or fix them:

| Setting | Value |
|---|---|
| `limit.seconds`, `limit.lines`, `history.size` | A whole number, within the same limits as the tab |
| `safety.level` | `"look"` or `"ask"` |
| `safety.never` | A list of categories or operation ids |
| `allow` | A list of categories or operation ids to offer. The rest aren't loaded at all, your own included, so nothing can run them. Only the file can set it |

Each copy of OS Commander in an applet has its own settings. They share one
run history file. **Back to defaults** goes back to what the file says.

### Adding your own operations

Put a file ending in `.json` in `~/.dframework/os-commander/operations` and
press the reload button beside **Stop**. Comments and a comma after the last
item are fine:

```json
{
  "format": 1,
  "category": "Mine",
  "os": ["linux"],
  "operations": [
    {
      "id": "mine.big-files",
      "title": "Big files in a folder",
      "plain": "Files over a size you choose. It looks in folders inside it too.",
      // One item per word. There's no shell, so no pipes, * or ~.
      "command": ["find", "{{folder}}", "-type", "f", "-size", "+{{size}}M", "{{hidden}}", "-printf", "%s\\t%p\\n"],
      "inputs": [
        {"id": "folder", "label": "Folder", "plain": "Where to look.", "kind": "folder", "default": "/var/log"},
        {"id": "size", "label": "Over (MB)", "plain": "The smallest to list.", "kind": "number", "min": 1, "max": 100000, "default": 10}
      ],
      "options": [
        {"id": "hidden", "label": "Hidden files", "plain": "Off leaves out names that start with a dot.",
         "default": true, "on": [], "off": ["-not", "-name", ".*"]}
      ],
      "risk": "read-only",
      "table": {"split": "tabs", "columns": [{"title": "Size", "kind": "bytes"}, "File"], "sort": "-Size"}
    }
  ]
}
```

- `id`, `title`, `plain`, `risk` and either `command` or `powershell` are
  needed. Without a `table`, the result is shown as text.
- `risk` is `read-only`, `changes-system` or `needs-elevation`. The
  [safety level](#os-commander-safety) decides what happens to each.
- **Before the first run**, OS Commander shows you the command and which file
  it's from, and asks. It remembers a yes for that exact operation, so it
  asks again if the operation changes.
- **A `read-only` operation that uses a command known to delete or change
  things is refused**, such as `rm`, `find -delete` or `Remove-Item`. If it's
  meant to, say `changes-system`. No list can know every such command, so
  read what you're asked about, and only add files you trust. If the command
  runs a script, OS Commander doesn't notice when the script itself changes.
- An input's `kind` is `number`, `name`, `drive`, `folder` or `choice`. Each
  has rules about what can be typed, so a value can't become an option.
- Commands can't go through a shell, `sudo` or the like.
- Give yours the same `id` as a bundled operation and it takes its place.
- Mistakes are listed in the Operations tab, with the file and the line or
  operation. The rest still load. The files that come with OS Commander
  (`dframework-os-core/src/main/resources`) show everything else that's
  possible.

### Under the hood, and AI

Every command OS Commander runs is in the audit log. With an AI assistant set
up, **Explain with AI** explains a result: what it says, whether anything
looks wrong, and gentle things to try. It sends the operation, the command
and up to 120 lines of the result to Anthropic. That can include program
names, file names and log messages, so look before you press.

```java
// The engine, without a user interface:
Commander commander = new Commander();
OperationLibrary library = OperationLibrary.load(OsInfo.operationsFolder(OsInfo.folder()));
for (Operation operation : library.operations()) {
    System.out.println(operation.title() + ": " + commander.readiness(operation).reason());
}
Operation memory = library.find("linux.processes.memory").orElseThrow();
if (commander.readiness(memory).ready()) {
    Commander.Result result = commander.run(memory, Choices.DEFAULTS, new Probe.Limits(1000, 30));
    System.out.println(result.prepared().exactly() + "\n" + result.text());
}
```

Operations by Claudelet, from a brief by Quartus and the rest of the Image 7
team, with Dale's Q: drive to thank for the disk ones. Icons by Erin.

---

## 27. The Signature Manager plugin

**Signature Manager** answers "is this download the file the publisher
made?". When a publisher gives a hash (a checksum) or a GPG signature beside
a download, it checks the download against it, without a terminal. It also
lists the keys on this computer's GPG keyring.

It comes for Swing (`dframework-sig`) and JavaFX (`dframework-sig-fx`). Both
share one engine (`dframework-sig-core`) and one plugin id, so they share
settings and audit history. In either Master Studio, it's under
**Plugins › Signature Manager**. Its icon, for now, is Erin's `shield`.

It only checks. It never changes the files it reads, and it never changes
your GPG keyring: it doesn't import, export, sign or trust keys there.

### The file to check

Type the download's path into **File to check**, press **Browse…**, or drag
the file onto Signature Manager. It remembers the last folder. When you
choose a file, it looks beside it for a signature (`.asc`, `.sig` or
`.gpg`) and a checksum file (`file.iso.sha256`, `SHA256SUMS`,
`SHASUMS256.txt`, Fedora's `-CHECKSUM` and the like), and offers them.

### Hash check

1. Choose the **Algorithm**: SHA-256 (the usual one, and the default),
   SHA-512, SHA-384, SHA-224, SHA-1, SHA-512/256, SHA3-256, SHA3-512,
   SHA3-384, SHA3-224 or MD5. It remembers your choice.
2. Paste the publisher's hash into **Expected hash**, or press **Load
   checksum file…** (or **Load it**, for the one found beside the file).
   Leave it empty to just work the hash out.
3. Press **Check**. A progress bar shows how much has been read; **Stop**
   gives up.

The expected hash can be pasted as it comes: the hash alone, in upper or
lower case; split into groups by spaces or colons; a line from a checksum
file (`<hash>  file.iso` or `<hash> *file.iso`); or the BSD style,
`SHA256 (file.iso) = <hash>`. A BSD line chooses its algorithm for you.
While you type, it says what's wrong, plainly: *That hash has 32 hex digits,
but a SHA-256 hash has 64. It looks like MD5.*

A checksum file can be in either style, and may be clearsigned with GPG.
Signature Manager lists its lines, picks the one for your file by name,
and chooses the algorithm its name suggests (`SHA512SUMS`, `.sha256`). If
none is for your file, it says which files it does cover.

The result is one of:

| Result | Means |
|---|---|
| **Pass** (green) | The hash matches: the download is the file the publisher hashed |
| **Mismatch** (red) | It doesn't. The download may be damaged or changed, or the hash is for another file. Don't use it until you know why |
| **Computed** | There was nothing to compare with, so here's the hash |
| **Cancelled** | Stopped. A part of a file has a different hash, so there's none |
| **Couldn't read** | The file isn't there, is a folder, or can't be read, and why |

**Copy** copies the computed hash.

**MD5 and SHA-1.** Choosing or running MD5 shows a warning, in red and as a
toast: *MD5 is a weak, deprecated hash. Use it only for an older download
that publishes nothing stronger, and never to prove who made a file.*
SHA-1 gets a quieter note: it shows a download wasn't damaged, not who made
it. Both can be fooled on purpose; the SHA-2 and SHA-3 hashes can't.

### GPG signature

This needs **gpg**, from GnuPG. Signature Manager looks for it on the
`PATH`, and on Windows also where Gpg4win and GnuPG install it. *Under the
hood* says which it found and its version. If there's none, the tab shows
how to install it (`sudo apt install gnupg`, `sudo dnf install gnupg2`,
`brew install gnupg`, or Gpg4win from gnupg.org); hash checks still work.

1. Choose the file, then the **Signature file**. One found beside the file
   is filled in for you.
2. Optionally, choose the publisher's **Public key file** (`.asc` or `.gpg`).
3. Press **Verify**.

**With no key file**, gpg checks the signature against the keys already on
your keyring. If you've never used gpg and have no keyring, Signature
Manager says so instead of letting gpg make one.

**With a key file**, Signature Manager makes a temporary keyring in a new
folder, imports the key there, checks the signature against it, and deletes
the folder afterwards, even if the check fails, takes too long or is
stopped. Your own keyring isn't touched. The screen says so while a key
file is chosen.

The result is one of:

| Result | Means |
|---|---|
| **Good signature, trusted key** | The signature matches, from a key your keyring trusts |
| **Good signature from the chosen key** | It matches the key file, checked in a temporary keyring. Check the key's fingerprint with the publisher, by another route such as their website |
| **Good signature, key not trusted** | It matches a key on your keyring that isn't marked as trusted. Check the fingerprint with the publisher. If you do trust the key, gpg may only need `gpg --check-trustdb` in a terminal, which Signature Manager leaves to you |
| **Bad signature** | The signature doesn't match this file: it may be damaged or changed |
| **Signing key not found** | Your keyring hasn't the key that made it. Choose the publisher's key file here, or check its fingerprint by another route and import it yourself with `gpg --import` |
| **Expired or revoked** | The signature matches, but the key or the signature has expired or been revoked |
| **Couldn't check** | gpg couldn't check it, such as when the file isn't a signature. gpg's own words are shown |
| **Stopped**, **Took too long** | **Stop** was pressed, or a minute went by |

Under the result, **What gpg found** gives the signer, the key's
fingerprint (with **Copy fingerprint**), the date it was signed, the trust
and the keyring used. **gpg's own output** beside it shows exactly what gpg
said. A signature inside the file itself (a clearsigned file) needs no
separate signature file, and Signature Manager says so.

### Keys

The **Keys** tab lists every key on your GPG keyring, from `gpg
--list-keys` and `gpg --list-secret-keys`. A **key** icon marks a public key,
which anyone may have, and a **padlock** marks a private key, which never
leaves your keyring. Each row gives the owner, the key id, the algorithm
and whether it's valid, expired or revoked. **Refresh** lists them again.

Double-click a key (or press Enter, or **Open key**) to see its details:
fingerprint, what it can do, and when it was made and expires. A public
key's window also shows the key itself as text, ready to give to someone
with **Copy key**. A private key's window shows its details only: a private
key is never shown or written out.

### Under the hood

*Under the hood* follows the tab you're on. For a hash check it shows the
terminal command that works out the same hash on this computer:

```
sha256sum '/home/dale/Downloads/my disk.iso'       # Linux
shasum -a 256 '/Users/dale/Downloads/my disk.iso'  # macOS
certutil -hashfile 'C:\Users\dale\Downloads\my disk.iso' SHA256   # Windows, in PowerShell
```

(and `openssl dgst` for the hashes those don't have). Signature Manager
works the hash out itself, in Java, reading the file a megabyte at a time.

For GPG it shows the exact gpg command, which runs without a shell:

```
gpg --batch --no-tty --no-auto-check-trustdb --no-auto-key-retrieve --status-fd 1 --verify file.iso.asc file.iso
```

Below, **Run this session** lists every command run, including each gpg
command of a temporary-keyring check and the tidying up after it. Every
check is in the audit log too, with the file's name, the algorithm or
result, and whether a temporary keyring was used, never what's in a file.

### In DFramework Web

DFramework Web has Signature Manager too, under **Cartridges › Signature
Manager**:
- **Hash check:** the browser reads the chosen or dropped file itself, a
  megabyte at a time, so nothing is uploaded.
- **GPG signature:** choose the file, its signature file and the
  publisher's public key file, then press **Verify**. The browser checks
  the signature itself, against that key file only, so your keyring isn't
  used or changed. The results and their words are this chapter's: a good
  signature reminds you to check the key's fingerprint with the publisher.
  Browsers only allow this on secure pages: from this computer (as **Web ›
  DFramework Web** serves it) or over https. On plain http from another
  computer, the tab says so, and the hash check still works.
- **Keys:** with **Local** chosen, when a Master Studio opened the page, Master Studio
  lists your keyring as this chapter's Keys tab does, with a key for each
  public key and a padlock for each private key. Double-click a public key
  to see it as text. Private keys are never shown. **In-browser**, the tab
  says a browser can't read your keyring.

```java
// The engine, without a user interface:
HashCheck.Result r = HashCheck.run(new FileHasher(), Path.of("my disk.iso"), HashAlgorithm.SHA_256,
        Optional.of("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"), (read, size) -> { });
System.out.println(HashReport.status(r).headline());   // Pass or Mismatch
```

---

## 28. The Connectors Demo plugin

**Connectors Demo** shows what a connector does, with two you can try
straight away: a **SQL** connector that queries a database, and a **REST
API** connector that calls a web API. Both come with something to talk to on
this computer: a small sample bookshop database, and a sample API serving the
same bookshop. It's a demo of connectors, not a way to plug real ones into
DFramework: that comes later.

It comes for Swing (`dframework-connectors`) and JavaFX
(`dframework-connectors-fx`). Both share one engine
(`dframework-connectors-core`) and one plugin id, so they share settings and
audit history. In either Master Studio, it's under **Plugins › Connectors Demo**. Its
icon, for now, is Erin's flat `database`. It works only on the desktop: in an
App Deck on the web, it shows as a preview.

### The SQL tab

Choose the **Database**:

| Choice | What it is |
|---|---|
| **SQLite (sample database)** | The usual choice. A small bookshop in one file, `~/.dframework/connectors-demo/sample.db`, made the first time it's needed: 10 authors, 21 books and a few months of sales, in the tables `authors`, `books` and `sales`. **Reset sample database** makes it again, as it was at first, after asking. |
| **PostgreSQL** | A PostgreSQL server: its **Host**, **Port** (5432 is filled in), **Database**, **User** and **Password**. |
| **MySQL** | A MySQL server, the same way (port 3306). |

Pick an **Example** to fill in the query: *List all books*, *Books per
author*, *Best sellers*, *Out of stock*, *Sales by month* (a `WITH` query) or
*The tables (SQLite)*. Or type your own. Press **Run** (or Ctrl+Enter). The
rows appear below, with how many and how long it took, such as *21 rows, in 2
ms.* At most 500 rows are shown; a query with more says so, and suggests a
`WHERE` or a `LIMIT`. **Stop** asks the database to stop a long query.
**Copy rows** copies what's shown, as tab-separated text, ready for a
spreadsheet. **Clear**, beside it, empties the rows, the line above them and
the message under the query, a refusal or an error included, ready for the
next try. It keeps what you typed: the SQL text, the database and its
details, the connection and **Allow changes** stay as they are, and nothing
is recorded.

The first **Run** connects; later runs use the same connection while the
details stay the same. The line beside **Example** says what it's connected
to, such as *Connected to the SQLite sample database, read-only.*
**Disconnect** closes it.

A server gets 5 seconds to answer. When nothing answers, it says so, and
what the driver said, such as:

> Couldn't connect to PostgreSQL at localhost:5432. Is the server running,
> and are the host, port, database, user and password right?
> PostgreSQL said: Connection to localhost:5432 refused. Check that the
> hostname and port are correct and that the postmaster is accepting TCP/IP
> connections.

No server is needed to try Connectors Demo: the sample database is SQLite,
which is a file.

### Read-only, unless you say so

Connectors Demo only reads, unless you turn on **Allow changes**. Read-only
works two ways at once:

- **The connection is read-only.** SQLite opens the file read-only; for
  PostgreSQL and MySQL, the connection is set read-only, so the database
  itself refuses changes.
- **Each statement is checked before it runs.** These run:

| Runs while read-only | Refused while read-only |
|---|---|
| `SELECT`, `WITH … SELECT`, `EXPLAIN`, `VALUES`, MySQL's `SHOW` and `DESCRIBE`, and pragmas that only read, such as `PRAGMA table_info(books)` | `INSERT`, `UPDATE`, `DELETE`, `REPLACE`, `MERGE`, `TRUNCATE`, `CREATE`, `DROP`, `ALTER`, `ATTACH`, `GRANT`, `VACUUM`, `SELECT … INTO`, pragmas that change a setting, and the like |

A refused statement isn't sent. The message says why, such as *Read-only:
DELETE changes data, so it isn't run.* Only one statement runs at a time,
with changes allowed or not: `SELECT 1; DROP TABLE books` is refused with
*One statement at a time*. Words inside quotes and comments don't count, so
`SELECT 'DROP' AS word` runs.

**Allow changes** runs statements as typed, for this session only. It's off
every time Connectors Demo opens, and it's never saved as on. With it on, try
`DELETE FROM books WHERE stock = 0`, then **Reset sample database**.

The check is a guard for a demo, so that a slip doesn't change anything. It
isn't security: for a real database, give the user only the rights it needs.

### The password

The password is typed each time. It's held only while connected, and
forgotten when the connection closes. It's given to the driver on its own,
never in the connection's address (its JDBC URL). It's never saved, never
shown (Under the hood shows `••••••`), never recorded in the audit log, and
hidden in any message that repeats it. Connectors Demo remembers the database
kind, host, port, database and user, and the REST tab's last address.

### The REST API tab

**Start sample API** runs the sample bookshop API on this computer, at
`http://127.0.0.1:8765/api/`. It answers only this computer, never the
network, and it keeps nothing: it never writes to disk. Change the **Port** first if 8765 is taken; if it
is, it says so. **Stop sample API** stops it, and it stops by itself when
Connectors Demo closes.

| Address | Answer |
|---|---|
| `/api/health` | `{"status":"ok"}` |
| `/api/books` | Every book, as JSON |
| `/api/books/1` | One book; a book that isn't there answers 404 with a short JSON error |
| `/api/books?genre=Mystery` | Only the books in that genre (capitals don't matter), with an `X-Total-Count` header saying how many, and `X-Filtered-By` saying the filter; a genre with no books answers `[]` |
| `/api/authors`, `/api/authors/1` | The authors, with how many books each |
| POST to `/api/echo` | 201 Created, and JSON that repeats the body you sent and its `Content-Type`, with `"stored":false`: nothing is kept. Another method answers 405; a body over 64 KB answers 413 |
| Anything else | 404 with a short JSON error; a method other than GET answers 405 |

The **Try** list has a request for each: all books, one book, a book that
isn't there (404), all authors, the health check, a POST it refuses (405),
books in one genre (a query in the address), and a POST it accepts (201, the
body comes back), which also fills the **Body** box with a small JSON book.

Pick a request under **Try**, or choose the **method** (GET, POST, PUT or
DELETE) and type an **address**. The **Headers** box takes one header a
line, such as `Accept: application/json`; the **Body** box is sent with POST,
PUT and DELETE, as JSON unless a `Content-Type` header says otherwise. Press
**Send**. It shows the status and time, such as *200 OK, in 12 ms*, the
body, and the headers. It waits 5 seconds at most; when nothing answers, it
says so:

> Nothing answered at http://127.0.0.1:8765. Is the sample API running?

Three **Clear** buttons sit together at the right of the **Try** row, just
above **Send**. Each says which side it clears:

| Button | Empties | Keeps |
|---|---|---|
| **Clear request** | the request's **Headers** and **Body** boxes | the method and the address, so the next request goes to the same place, and the whole response |
| **Clear response** | the response: the status, the body, the headers, and any message above the request, such as the one above | the request as you typed it: method, address, headers and body |
| **Clear all** | both: what Clear request and Clear response empty | the method and the address |

All three keep the example chosen under **Try**, and a sample API that's
running keeps running. They're off while a request is on its way. Afterwards
the keyboard focus is back in the address, ready for the next one. Clearing
is never recorded in the audit log.

You can also call any other API you can reach. The values of secret headers
(`Authorization`, cookies, sessions, API keys such as `X-Api-Key`, and names
with *token*, *secret* or *password* in them) are hidden in Under the hood and in the response's
headers, and never recorded.

#### Free APIs on the internet to try

These need no key, and answered on 23 December 2026. They're other people's
services, so they can be slow, change, or be gone; the sample API on this
computer doesn't need any of them, and nor do DFramework's tests. Paste the
address, and choose the method if it isn't GET.

| Address | What comes back |
|---|---|
| `https://jsonplaceholder.typicode.com/posts/1` | One small JSON post |
| `https://jsonplaceholder.typicode.com/posts` | A long JSON list of posts |
| `https://jsonplaceholder.typicode.com/posts`, method POST, body `{"title":"Emma","body":"test","userId":1}` | 201, and JSON that includes the new id 101. It doesn't keep the post. |
| `https://httpbin.org/get` | JSON showing the request that arrived, including its headers |
| `https://httpbin.org/post`, method POST, with a JSON body | JSON showing the body and headers that were sent |
| `https://httpbin.org/status/418` | Status 418, and a plain text body, not JSON |
| `https://dummyjson.com/products/1` | One JSON product, with more fields than the sample bookshop |
| `https://postman-echo.com/get?hello=world` | JSON showing the query `hello=world` |
| `https://api.github.com/repos/dalixinc/dframework` | A large JSON description of this repository |
| `https://catfact.ninja/fact` | A small JSON fact |
| `https://api.open-meteo.com/v1/forecast?latitude=40.71&longitude=-74.01&current_weather=true` | JSON weather for a latitude and longitude |

The sample API also runs on its own, from a terminal, until Ctrl+C:

```sh
./gradlew :dframework-connectors-core:runSampleApi
curl http://127.0.0.1:8765/api/books/1
```

### Under the hood

**Under the hood** shows how it connects. On the SQL tab: the driver, the
JDBC URL, each setting given to the driver (the password as `••••••`), and
how it's kept read-only. On the REST tab: the request just as it will be sent,
secret headers hidden. Below that is the statement or request line, with
**Copy**, and **Run this session**, which lists each connection, query and
request.

The audit log records each connection attempt (the kind of database, host,
port, database, user and outcome), each query (its SQL, whether read-only,
the rows, the outcome, and whether it was refused), each request (method,
address and status), and starting and stopping the sample API. It never
records a password, headers or bodies.

### Exporting it

**Export App Deck** takes Connectors Demo's three JDBC drivers along, and
what they need: `sqlite-jdbc`, `postgresql` (with `checker-qual`) and
`mysql-connector-j` (with `protobuf-java`), about 17 MB in all. To see that an
export's drivers are there, run this in its folder:

```sh
java -cp "lib/*" com.dframework.connectors.DriverCheck
```

```java
// The engine, without a user interface: the sample database, read-only.
try (SqlSession s = SqlSession.open(DbTarget.sqlite(SampleDatabase.defaultFile()), new char[0], false)) {
    QueryResult r = s.run("SELECT title, year FROM books ORDER BY year");
    System.out.println(r.summary());   // 21 rows, in 3 ms.
}
```

---

## 29. The Substack RSS reader plugin

**Substack RSS reader** reads the public RSS feeds of the Substack
publications you add, newest post first. There's no sign-in: it never asks
for a Substack password, and it never uses cookies or a browser's saved
session. It only reads each publication's public feed, the same one any feed
reader uses, so it can't see your subscriptions, and it never posts,
comments, subscribes or changes anything on Substack.

It comes for Swing (`dframework-substack`) and JavaFX
(`dframework-substack-fx`). Both share one engine
(`dframework-substack-core`) and one plugin id, so they share settings and
audit history. In either Master Studio, it's under **Plugins › Substack RSS reader**.
Its icon, for now, is Erin's `notes`. It works only on the desktop: in an App
Deck on the web, it shows as a preview.

### Adding a publication

Type a publication's address beside **Publication** and press **Add** (or
Enter). Any of these work, and all reach the same feed:

| You type | It reads |
|---|---|
| `daleman1.substack.com` | `https://daleman1.substack.com/feed` |
| `https://daleman1.substack.com` | the same |
| `https://daleman1.substack.com/feed` | the same |
| `https://daleman1.substack.com/p/schrodingers-money` (a post) | the same: a publication's feed is at the top of its site |
| `www.astralcodexten.com` (its own domain) | `https://www.astralcodexten.com/feed` |

If the address doesn't answer with a feed, it isn't added, and the line
under the address says why: nothing published there (404), a web page
rather than a feed, or no answer. A publication that's already in the list
isn't added twice. The name in the list comes from the feed.

### Publications, and which to show

The **Publications** list has each one you've added, with how many posts its
feed gave. Untick **Show** to hide a publication's posts, and tick it to
bring them back; that's a filter here only, and changes nothing on Substack.
**Remove** takes the chosen publication, and its posts, out of the list. The
list, and which are hidden, are remembered for next time.

**Refresh** reads every feed again, and opening Substack RSS reader does the
same. A feed that can't be read this time keeps the posts it gave before,
and its name says *(couldn't be read)*.

### Posts, and the subject filter

The posts of the publications that are shown are listed newest first, with
their date and publication. Type in **Subject** to keep only the posts with
that word, or part of a word, in their title or their text: `garden` finds
*Gardening* and *GARDEN*, since capitals don't matter. **Clear** empties the
subject, and every post is listed again.

Choose a post to read it below the list: its title, who wrote it, its
publication, its date and its address, then its text, with its paragraphs
and list items, as plain text. Nothing in a feed runs: scripts, styles,
forms and embedded frames are dropped, and a picture shows as its
description, if it has one.

**Paid posts.** A feed gives only what's public. For a paid post, that's
usually its opening, or only its subtitle. The post is marked *(part)* in the
list, and a line under it says the rest isn't in the public feed, with its
address.

**Comments** aren't in the public feed at all, so they aren't shown; the
line under every post says so. They're on the post's page.

### What it records

The audit log records each publication added (its feed and name), each one
removed, and each refresh (how many feeds, and how many answered). Nothing
it records needs a sign-in, because there isn't one.

```java
// The engine, without a user interface: read a publication's public feed.
Publications list = new Publications();
java.net.URI feed = list.toAdd("daleman1.substack.com");   // https://daleman1.substack.com/feed
list.add(new HttpFeedSource().read(feed));
list.setSubject("money");
list.posts().forEach(p -> System.out.println(p.title() + (p.partial() ? " (part)" : "")));
```

---

## 30. The Knowledge Base

The **Knowledge Base** is its own group on the Outlook bar, under its own
heading in both Master Studios. Each entry in it opens an article from the Image 7
knowledge base, which Una, the knowledge-base custodian, writes and keeps in
the repository `dalixinc/image7-knowledge-base`. It has three, listed by name:

| Entry | Opens |
|---|---|
| **Control-M Knowledge** | *Control-M: BMC's Workload Orchestration System (Version 2)*: what Control-M is and its history, its parts (Enterprise Manager, Server, Agents and Remote Hosts), jobs, folders, scheduling and calendars, events and resources, monitoring, jobs as code in JSON and Python, triggering work and reading back whether it succeeded, the job log and output when it didn't, Managed File Transfer over SFTP, where it's used, and self-hosted Control-M beside Control-M SaaS |
| **Java Knowledge** | *Java History from Java 1.0 to Java 27 (Version 1)*: how Java releases work, every release from JDK 1.0 to Java 27 with example code, the features that went from preview to final, what was removed, the module system and why JavaFX left the JDK, and teaching sections on the trickier features |
| **Security Knowledge** | *A History of Computer Security: From SSL to Post-Quantum TLS (Version 1)*: what security tries to achieve, public-key cryptography's beginnings, SSL and TLS from 1994 to TLS 1.3, stream and block ciphers, DES to AES and ChaCha20-Poly1305, Diffie-Hellman and RSA worked through with small numbers, hashes and HMAC, how to read a cipher suite's name, and where security is heading: post-quantum cryptography and passkeys |

It comes for Swing (`dframework-kb`) and JavaFX (`dframework-kb-fx`). Both
share one engine (`dframework-kb-core`), and each entry is its own plugin,
so the Plugin Manager can turn each of Control-M Knowledge, Java Knowledge and Security Knowledge off and
on separately. Their icon, for now, is Erin's `notes`. They work only on the
desktop: in an App Deck on the web, they show as a preview.

### Reading an article

The line at the top says who wrote the article, and where and when it was
copied from. **Contents**, on the left, lists the article's chapters and,
indented under them, their sections. Choosing one scrolls the article so that
heading is at the top. A link in the article to one of its own headings,
such as *Section 7*, goes there too. The palette has **Go to Contents** and
**Back to Top** for each entry.

The article shows as it's written: headings, paragraphs, bulleted and
numbered lists, tables, and code in a fixed-width font on a tinted
background, in the theme's colours, light or dark. A diagram written in
Mermaid shows as its text, with a line saying GitHub draws it on the
article's page. In Swing you can select text, code included, and copy it
with <kbd>Ctrl+C</kbd>; in JavaFX each code block has a **Copy** button.

### Where the articles come from

The articles are copied into DFramework, not fetched: an article opens with
no internet, and it reads the same as on the day its version of DFramework
was released. When Una updates an article, or writes a new one, it's copied
in again, and the next version of DFramework has it. An address in an
article is shown, not followed. Nothing in an article is read as HTML or
runs. The articles' runnable examples are in the knowledge-base repository,
under `java-history/examples`, `security-history/examples` and
`control-m/examples`, not in DFramework.

Reading an article changes nothing, so nothing is written to the audit log.

```java
// The engine, without a user interface: an article's title and contents.
Article java = KnowledgeArticle.JAVA.read().orElseThrow();
System.out.println(java.title());
java.contents().forEach(h -> System.out.println("  ".repeat(h.level() - 2) + h.plainText()));
```

---

## 31. Cartridge Builder

**Cartridge Builder** builds a Cartridge from DFramework's own widgets, with
no code: drag widgets onto a page, wire them to a SQL query or a REST
request, and try it straight away. Save it, and it's on the Outlook bar
beside the others. It's in its own group, **Build**, on the Outlook bar of
both Master Studios. It comes for Swing (`dframework-builder`) and JavaFX
(`dframework-builder-fx`) on an engine with no user interface
(`dframework-builder-core`), which runs the connectors through Connectors
Demo's own ([chapter 28](#28-the-connectors-demo-plugin)). The two builders
read and write the same files, so a Cartridge built in one opens, and runs,
in the other.

It opens on **Book Finder**, an example that's ready to try. **Examples**
has two, both built on Connectors Demo's samples:

| Example | What it does |
|---|---|
| **Book Finder** | Finds books in the sample bookshop by part of the title, with a switch for only those in stock. A SQL query fills a table |
| **Book API** | Asks the sample API for a book by its number, or for every book. Start the sample API first, in Connectors Demo's REST API tab |

### The Design tab

On the left, the **palette** of widgets; in the middle, the **page**; on the
right, what can be set on the selected widget, on the **Connectors**, and on
the **Cartridge** itself.

- **Drag** a widget from the palette onto the page, between the widgets
  where it should go; a line shows where it will land. Double-click one, or
  press <kbd>Enter</kbd>, to put it below the selected widget.
- **Drag** a widget on the page to move it. **Up** and **Down**
  (<kbd>Alt+Up</kbd>, <kbd>Alt+Down</kbd>) move it too, and **Remove**
  (<kbd>Delete</kbd>) takes it off.
- The page shows each widget as it will look, with its kind and name above it.
- Under the page, a box says what's left to finish, in sentences, such as
  *The button find doesn't say where to show what comes back*. When nothing
  is left, it says *Ready*.

| Widget | What it is |
|---|---|
| **Heading**, **Text** | A title, and a paragraph of words |
| **Field** | A `DTextField` to type into, with a hint and a check: anything, something, a number, or an email address |
| **Choice** | A drop-down list to pick from, its options written with commas between |
| **Switch** | A `DToggleSwitch`, on or off |
| **Button** | Runs a connector, shows a message, clears the page, or opens another Cartridge: a built one by its own id, such as `book-api`, or any other by its plugin id, such as `com.dframework.dig` |
| **Table** | A `DTablePanel` that a connector fills, with its search box |
| **Output** | Text that a connector fills, such as a REST answer, indented when it's JSON |
| **Under the hood** | What the buttons ran, as every Cartridge shows it: the exact statement or request, with **Copy**, and this session's history. It always sits below the page, in a split that can be dragged |

Each widget has a **name**, such as `title`. Renaming one, with
<kbd>Enter</kbd>, renames what uses it: the buttons that show in it and the
connectors that use its value.

### Connectors

On the **Connectors** tab, **Add SQL** or **Add REST**. A connector uses
what's in a field, choice or switch by its name in braces: `{title}`.

- **SQL** runs on the sample bookshop (Database: `sample`) or a SQLite file
  by its path. A value is sent to the database as a value, never written
  into the statement, so nothing typed into a field can change what it does.
  That's why a name can't go inside quotes; write `'%' || {title} || '%'`
  for "contains". A built Cartridge only reads: nothing it runs can change
  the database, and a file that isn't there isn't made.
- **REST** sends a GET, POST, PUT or DELETE to an address, with headers and a
  body. A value in the address is made safe for an address. An answer that's
  a list of JSON objects, or one, fills a table, a column for each name in
  them.
- **Keys** don't go in the file. For a header such as `Authorization`,
  write `Bearer {env:SHOP_TOKEN}`, and set the environment variable
  `SHOP_TOKEN` before DFramework starts. A key written into a secret
  header is one of the things left to finish.

A button with **When pressed** set to `run` names the connector to run and
the table or output to **Show in**. A field's check is applied first: if
what's typed doesn't pass, nothing runs.

### Try it, and save

**Try it** shows the Cartridge working, as it is now, from the same widgets.
If something's left to finish, a line says so, and what's done works. The
line under the page says how the last run went, such as *8 rows, in 2 ms*.
Every run is recorded in the audit log, as Connectors Demo's are, with keys
and passwords hidden.

**Save** writes the Cartridge to `~/.dframework/cartridges`, named by its
id, such as `book-finder.json`, all at once so a file is never left half
written, and puts it on the Outlook bar (below). **Open** lists what's saved
there, and opens another file too; a file opened from somewhere else is
saved back there, and isn't put on the bar.
**New** starts an empty page. Either asks first if there are changes that
aren't saved. A Cartridge can be saved before it's finished.

The file is JSON, like an App Deck's, so it can be read and changed by hand.
Only what's been set is written:

```json
{
  "format": 1,
  "cartridge": "book-finder",
  "name": "Book Finder",
  "group": "Built",
  "icon": "search",
  "widgets": [
    {"id":"title","kind":"field","label":"Title"},
    {"id":"find","kind":"button","label":"Find","connector":"books","show":"results"},
    {"id":"results","kind":"table"}
  ],
  "connectors": [
    {"id":"books","kind":"sql","sql":"SELECT title, year FROM books WHERE title LIKE '%' || {title} || '%'"}
  ]
}
```

```java
// The engine, without a user interface: read a saved Cartridge and say what's left to finish.
CartridgeDesign finder = DesignFile.read(Path.of("book-finder.json"));
DesignCheck.problems(finder).forEach(System.out::println);
```

### On the Outlook bar

Every Cartridge saved in `~/.dframework/cartridges` is on the Outlook bar,
as soon as it's saved and each time DFramework starts. Under **Cartridge**,
**Group** says which group it's in (*Built* unless you say otherwise, and a
new group appears if there isn't one by that name), and **Icon** picks one
of DFramework's icons for it (`controls` unless you pick another).

- **It works as any Cartridge does.** It starts when it's first opened, its
  runs are recorded in the audit log under its own id, such as
  `com.dframework.built.book-finder`, and the **Plugin Manager** lists it,
  shows the file it was made from, and can turn it off.
- **Change it in the builder.** From a built Cartridge, **Edit in Cartridge
  Builder**, in the command palette, opens its file in the builder. After
  **Save**, its page on the bar shows the change the next time it's opened.
  A new name, group or icon shows on the bar when DFramework next starts.
- **One that isn't finished** says what's left, with **Edit in Cartridge
  Builder**, instead of running. A file there that isn't a Cartridge file is
  left off the bar, and the Plugin Manager says why.
- **To take one off the bar**, turn it off in the Plugin Manager, or move its
  file out of the folder and start again.

### In App Decks

A built Cartridge goes into an App Deck as any Cartridge does: in the Meta
Creator, pick it from the list under the bar, such as **Book Finder**, and
**Add**. **Run it** opens it there, as on the bar.

**Export App Deck…** takes its file along. A Condensed Desktop Zip has it
in `applets/cartridges`, beside the App Deck's file, and a Self-Contained
Native Zip in the app's own folder. The export's runner reads built
Cartridges from there, and not from `~/.dframework/cartridges` on the other
computer, so the App Deck runs as it was exported. `CONTENTS.txt` says which
file each one was made from, and `run.sh --check` finds it.

- **Change it, then export again.** The export has a copy, made when it was
  exported.
- **Its connectors go with it, but not its data.** Book Finder works on the
  other computer because Connectors Demo's sample bookshop is made the first
  time it's needed. A Cartridge reading a database file of your own needs
  that file there, at the same place. One calling the sample API needs
  Connectors Demo in the App Deck too, to start it.
- **Export from the Master Studio of the toolkit you want.** The Swing Master Studio makes
  Swing exports of built Cartridges and the JavaFX Master Studio JavaFX ones. A
  Swing export made in the JavaFX Master Studio stops and says the Cartridge has no
  Swing version there. A Condensed Web Zip goes ahead, and the Cartridge's
  place on the bar says the page doesn't know it.

Built Cartridges are in both Master Studios. DFramework Web doesn't run them yet.

---

## 32. Special Relativity

**Tutorials** is its own group on the Outlook bar, in both Master Studios. Its first
entry, **Special Relativity**, is a visual tutorial of Einstein's special
relativity: choose a speed, and see what it does to length and to time.

**The speed.** Type it beside **Speed, as a fraction of the speed of
light**: a fraction such as `0.8` (or `.8`, or `0,8`), or a percentage such
as `80%`. It can be anything from 0 up to, but not including, 1: nothing
with mass reaches the speed of light. Or drag the slider, which goes from 0
to 0.999 in thousandths; typing goes closer, such as `0.9999`. Anything
else says why in red, in place of the speed's line, such as *Nothing with
mass reaches the speed of light, so the speed must be less than 1, or
100%*, and the pictures keep the last speed until it's put right.

Under it, in words and numbers:
- **Lorentz factor**, 1 ÷ √(1 − speed²): 1.6667 at 0.8, 7.0888 at 0.99.
- **The speed in metres a second**: *0.8 of the speed of light:
  239,833,966 metres a second*.

**The pictures**, all on one screen with no scrolling at 1000×640:

| Picture | Shows |
|---|---|
| **Length** | A 10-metre rocket at rest, and the same rocket moving, shorter along its direction of motion but no lower, with guides from the ends of the one at rest. Under it: *Moving, it measures 6.00 metres: 60.0% of its length at rest.* |
| **Time** | The clock at rest beside the moving clock, both started together, with what each has counted under it. The moving clock runs slower: at 0.8, it shows 6 seconds for every 10 at rest. **Restart the clocks** starts them both again from 0, and so does a new speed. They run only while the screen is shown |
| **Length compared with the length at rest** | A graph of length against speed, from 100% at rest towards 0 at the speed of light, with the chosen speed marked, such as *0.8: 60.0%* |
| **Moving clock's time compared with the time at rest** | The same for the moving clock's time |

The two graphs are the same curve, as the note under them says: each is 1
divided by the Lorentz factor. They fall slowly at first and steeply near
the speed of light, so 0.5 changes little (86.6%) and 0.99 a lot (14.1%).

**How it works**, beside **Restart the clocks**, opens a short background
in a window of its own, and **Close** or Escape closes it again. It covers:
- **what special relativity says:** its two ideas, from 1905;
- **why a moving clock runs slow:** a clock made of light, seen from rest;
- **the Lorentz factor:** γ = 1 ÷ √(1 − v² ÷ c²), with every letter in it
  said in words, and its value at a few speeds;
- **time and length:** time on the moving clock = time at rest ÷ γ, and
  length moving = length at rest ÷ γ;
- **why it works both ways**, and where it's **seen in real life**:
  satellite navigation's clocks, and muons from cosmic rays;
- **at the speed you chose:** the equations worked through at the speed on
  the screen, such as 1 − 0.8² = 0.36, √0.36 = 0.6, γ = 1 ÷ 0.6 = 1.6667.

The window doesn't block the screen behind it, so you can change the speed
while it's open, and its last section follows. It's also in the command
palette, as **How Special Relativity Works**.

It comes for Swing (`dframework-relativity`) and JavaFX
(`dframework-relativity-fx`), which share one engine
(`dframework-relativity-core`). The engine draws the pictures and graphs
too, so both toolkits show the same thing, in the theme's colours, light or
dark. Its icon, for now, is Erin's `time-in-java` clock.

It works in **DFramework Web** too, under the web's own *Tutorials* group,
and live in a web App Deck: the same speed, numbers, pictures, graphs and
How it works, in the browser, with nothing sent anywhere. The background is
read from the desktop's own file, so all three say the same. Nothing it does
is written to the audit log, because it changes nothing.

```java
// The engine, without a user interface.
Relativity at = new Relativity(0.8);
System.out.println(at.lorentzFactor());    // 1.6666…
System.out.println(at.lengthRatio());      // 0.6, the same as at.timeRatio()
SpeedInput.read("80%").relativity();       // the same speed, from what's typed
```

---

## 33. Escape Velocity

**Escape Velocity** is the second entry under **Tutorials**, after Special
Relativity, in both Master Studios and in DFramework Web. It shows that leaving a
planet is about the speed a rocket reaches, not about keeping its engines
running. Once the engines stop, only gravity acts on the rocket. If it has
reached escape velocity, it keeps going away and never falls back; if it's
slower, gravity brings it back.

**The choices.** Pick **Earth**, **The Moon** or **Mars** under **Planet**.
Type the speed beside **Speed when the engines stop, in kilometres a
second**: `8`, `11.2`, `11,2`, `8 km/s` or `8 kilometres a second`, from 0
to 100. Or drag the slider, which goes from 0 to twice the planet's escape
velocity in steps of 10 metres a second. A new planet keeps the speed, so
you can try the same speed against each. **Set to escape velocity** makes
the speed exactly the planet's escape velocity. Anything that isn't a speed
says why in red, such as *"fast" isn't a speed. Type a number of kilometres
a second, such as 8 or 11.2.*, and the pictures keep the last speed.

Under them, in words:
- **The planet's escape velocity**: *Escape velocity from Earth: 11.19
  kilometres a second*. From the Moon it's 2.38, and from Mars 5.03.
- **Whether the speed is below, at or above it**, and what that means: *8.00
  kilometres a second is below escape velocity, so gravity brings the rocket
  back.* Within 5 metres a second of escape velocity counts as at it, so
  typing the escape velocity as shown says *is escape velocity*.

**The pictures**, side by side, on one screen with no scrolling at
1000×640:

| Picture | Shows |
|---|---|
| **The rocket's path after its engines stop** | The top of the planet, with heights above it marked in kilometres at one, two and three times its radius. Below escape velocity the path rises, turns at its highest point, marked *Highest: 6,670 kilometres*, and comes back down; higher than the picture, it says *Goes higher, then back*. At or above escape velocity it goes straight up off the picture: *Keeps going away*. Under it: how high it rises and when it lands, such as *landing 72 minutes after its engines stopped*, or the speed it still has far away |
| **Height against time, after the engines stop** | The rocket's height above the surface against time, for the speed chosen, as a solid line, and the height at exactly escape velocity as a dashed line, both named in a key. Below escape velocity the solid line rises and falls back to 0 under the dashed one, with its highest point marked; above it, it stays above the dashed one. The time is in seconds, minutes or hours, whichever suits |

Under the pictures, the formula, with every letter said in words:
*Escape velocity = √(2 × G × M ÷ r), where G is the gravitational constant,
M is the planet's mass, and r is the distance from the planet's centre:
from the surface, its radius. This ignores air resistance.*

**How it works**, beside **Set to escape velocity**, opens a short
background in a window of its own, and **Close** or Escape closes it again.
It covers:
- **speed, not engines:** once the engines stop, only the speed reached and
  the height matter;
- **what escape velocity is:** the speed whose energy of motion just matches
  what gravity takes on the whole way out, with the formula and every letter
  in it said in words, and about 11.2 kilometres a second from Earth;
- **why a slower rocket falls back:** gravity turns its speed into height
  until the speed runs out;
- **why it's lower from the Moon:** about one eightieth of Earth's mass, and
  a quarter of its radius;
- **what the tutorial leaves out:** air, the planet's spin, and engines that
  stop high above the ground;
- **for the planet and speed you chose:** the formula with the planet's own
  mass and radius in it, worked through, such as √(2 × 6.674 × 10⁻¹¹ ×
  7.342 × 10²² ÷ 1,737,400) = 2,375 metres a second for the Moon.

The window doesn't block the screen behind it, so you can change the planet
or the speed while it's open, and its last section follows. It's also in the
command palette, as **How Escape Velocity Works**, beside **Set to Escape
Velocity**.

It comes for Swing (`dframework-escape`) and JavaFX (`dframework-escape-fx`),
which share one engine (`dframework-escape-core`). It draws with Special
Relativity's pen and uses its drawing panel and How it works window, so the
two tutorials look alike, in the theme's colours, light or dark. Its icon,
for now, is the `upload` arrow, until Erin draws a rocket.

It works in **DFramework Web** too, under *Tutorials*, and live in a web App
Deck. Its background is read from the desktop's own file, so all three say
the same. Nothing it does is written to the audit log, because it changes
nothing.

```java
// The engine, without a user interface.
Launch launch = new Launch(Planet.EARTH, 8_000);   // 8 kilometres a second
System.out.println(Planet.EARTH.escapeVelocity()); // 11,186 metres a second
System.out.println(launch.verdict());              // BELOW
System.out.println(launch.highestPoint());         // about 6,670,000 metres
System.out.println(launch.heightAt(600));          // its height 10 minutes on
EscapeSpeedInput.read("11.2 km/s").launch(Planet.MOON);   // from what's typed
```

---

## 34. Spring and Spring Boot

**Spring and Spring Boot** is the third entry under **Tutorials**, after
Escape Velocity, in both Master Studios and in DFramework Web. It's a picture you
step through, of what Spring, Spring Boot and Spring Cloud Data Flow do and
how a request or a piece of data moves through their parts.

**The four parts.** The buttons beside **Part** choose one, and each part
keeps its own step, so you can look at another part and come back to where
you were:

| Part | Steps | What moves through it |
|---|---|---|
| **1. Spring** | 10 | The application context starts from your configuration, makes the beans and gives each the others it needs (dependency injection). Then a web request, `GET /orders/42`, goes from the browser through Spring MVC's dispatcher to the controller, the service, a transaction, the repository and the database, and the answer goes back as JSON. A test hands the service stand-ins |
| **2. Spring Boot** | 8 | Starters bring the libraries; one main method starts Spring; application properties and auto-configuration make the beans you'd otherwise write by hand; your beans join them; the embedded server takes requests; Actuator reports health and metrics; and the whole application is one runnable jar |
| **3. Data Flow: stream** | 10 | Spring Cloud Data Flow, or SCDF, which some companies call *task and stream*. A stream is data flowing for ever: register the apps, define `orders = http \| transform \| jdbc`, deploy it, then follow an order from the http source through a message broker to the transform processor and into the jdbc sink. It never stops |
| **4. Data Flow: task** | 8 | A task is a short job that starts, does its work and finishes: register it, define when it runs, launch it, and follow it recording its start, writing its report and finishing with an exit code |

**The picture.** Each part is a picture of boxes joined by links. Boxes with
a dashed edge are outside the application, such as the browser and the
database, and a dashed frame groups the parts that belong together, such as
the application context or the one runnable jar. At each step the parts at
work are lit up, and when something moves, a dot on the link shows where it
goes, named under the picture: *Moving now: GET /orders/42*.

**The step.** Above the picture: the step's name, such as *Step 4 of 10: A
request arrives*, with **Back**, **Next** and **Start again**, which stay in
the same place whatever the step. Under it, what happens, in words, and *In
code*: the line of Java, configuration or shell that does it. The code is
cut down to the line that matters, not a whole program.

All of it fits on one screen with no scrolling at 1000×640.

**How it works**, at the end of the parts row, opens a short background in a
window of its own, and **Close** or Escape closes it again. It covers:
- **what Spring is:** the application context, beans and dependency
  injection, then configuration, Spring MVC, data access and transactions;
- **what Spring Boot adds:** starters, auto-configuration, the embedded
  server, application properties, Actuator, and one runnable jar;
- **what Spring Cloud Data Flow adds:** streams and tasks, each made of
  ordinary Spring Boot applications, which Data Flow registers, joins and
  deploys or launches;
- **streams** and **tasks**, each in turn;
- **what the tutorial leaves out**;
- **where you are:** the part's steps, numbered, with *(you're here)* on the
  current one. It follows as you step or change part while the window is
  open.

It's also in the command palette, as **Next Step in the Spring Tutorial**
and **How Spring and Spring Boot Work**.

It comes for Swing (`dframework-spring`) and JavaFX (`dframework-spring-fx`),
which share one engine (`dframework-spring-core`). Its four parts are one
text file, `tour.txt`, in the engine, so a new step or a better note is a
change to that file, and the tests check that every part covers what it
should and that every box lights up somewhere. It draws with Special
Relativity's pen and uses its How it works window, so the three tutorials
look alike, in the theme's colours, light or dark. Its icon, for now, is
`services`, until Erin draws a leaf.

It works in **DFramework Web** too, under *Tutorials*, and live in a web App
Deck. The web version reads the desktop's own `tour.txt` and background, so
all three say the same. Nothing it does is written to the audit log,
because it changes nothing.

```java
// The engine, without a user interface.
SpringPlace place = new SpringPlace();               // the four parts, each at its first step
System.out.println(place.part().title());             // Spring
place.next();
place.next();
place.next();
System.out.println(place.step().title());             // A request arrives
System.out.println(place.step().move().orElseThrow().what());   // GET /orders/42
place.choose(2);                                      // Data Flow: stream, at its own first step
System.out.println(SpringTour.part("task").steps().size());     // 8
```

---

## 35. Orbits

**Orbits** is the fourth entry under **Tutorials**, after Spring and Spring
Boot, in both Master Studios and in DFramework Web. It follows Escape Velocity, which
showed the speed needed to leave a planet, and shows that an orbit is
falling around a planet. Once the engines stop, the rocket is always falling
towards the planet, but it's also moving sideways fast enough that the
planet curves away beneath it, so it keeps missing the ground.

**The choices.** Pick **Earth**, **The Moon** or **Mars** under **Planet**.
Type the height beside **Height above the surface, in kilometres**: `400`,
`35,786` or `35 786`, `400 km` or `400 kilometres`, from 0 to 100,000. A
comma followed by three digits marks thousands; otherwise it's the decimal
mark, as in `0,5`. Type the speed beside **Sideways speed when the engines
stop, in kilometres a second**, the same way as in Escape Velocity: `7`,
`7.7`, `7,7`, `7 km/s`, from 0 to 100. The engines stop while the rocket is
moving sideways, parallel to the ground. Each has a slider too: the height's
goes from 0 to twice the planet's radius in steps of 10 kilometres, and the
speed's from 0 to 1.6 times escape velocity at that height, in steps of 10
metres a second. A new planet keeps the height and speed. **Set to circular
orbital speed** and **Set to escape velocity** make the speed exactly one or
the other at that height. Anything that isn't a height or a speed says why
in red, such as *"high" isn't a height. Type a number of kilometres, such as
400 or 35,786.*, and the pictures keep the last ones.

Under them, in words:
- **Both speeds at that height**: *400 kilometres above Earth: circular
  orbital speed 7.67, escape velocity 10.85 kilometres a second*.
- **The path the speed gives**, and what that means:

| The speed is | The path | What happens |
|---|---|---|
| Below the circular orbital speed | Curves down and meets the planet | The rocket falls back: *It lands 5,171 kilometres round the planet, 13 minutes after its engines stopped* (7 kilometres a second, 400 kilometres above Earth) |
| Below it, but high up | A smaller ellipse, lowest on the far side | High enough above the planet, a little too slow still misses the ground, and comes back round. 3,000 kilometres above the Moon at 0.8 kilometres a second, its lowest point is 385 kilometres up |
| At the circular orbital speed | A circle | It stays at the same height all the way round: 92 minutes an orbit at 400 kilometres above Earth |
| Between the circular orbital speed and escape velocity | An ellipse, highest on the far side | It goes round and comes back to where its engines stopped: at 9.5 kilometres a second, it swings out to 15,860 kilometres, every 4 hours 50 minutes |
| At escape velocity | A parabola | It leaves, slower and slower, and never comes back |
| Above escape velocity | A hyperbola | It leaves faster, and keeps some speed far away: 5.12 kilometres a second, from 12 |

Within 5 metres a second of either speed counts as at it, so typing it as
shown, or pressing its button, gives the circle or the parabola.

**The pictures**, side by side, on one screen with no scrolling at
1000×640:

| Picture | Shows |
|---|---|
| **The rocket's path after its engines stop** | The planet, to scale, and a dashed circle at the height the engines stop. The rocket is at the top, *Engines stop here*, pointing right, and its path goes on from there: down to a cross marked *Lands*, round the planet once, with its far side marked *Highest:* or *Lowest:*, or away with an arrow, *Leaves, never comes back*. A long ellipse is cut at five times the starting distance. Under it, what happens, in a sentence |
| **Height against time, after the engines stop** | The rocket's height above the surface against time, for the speed chosen, as a solid line; a dashed line at the starting height, which is what the circular orbital speed gives; and a dashed curve for escape velocity from that height, all three named in a key. Falling back, the graph runs until it lands; going round, for one orbit, with the far side marked; leaving, for one circular orbit's time |

Under the pictures, the formulas, with every letter said in words:
*Circular orbital speed = √(G × M ÷ r), and escape velocity = √(2 × G × M ÷
r), √2, about 1.414, times as fast. G is the gravitational constant, M is the
planet's mass, and r is the distance from the planet's centre: its radius
plus the height. This ignores air resistance.*

**How it works**, beside the two buttons, opens a short background in a
window of its own, and **Close** or Escape closes it again. It covers:
- **an orbit is falling:** the rocket is always falling, and its sideways
  speed makes it miss, with Newton's cannon on a mountain;
- **what circular orbital speed is,** with the formula and every letter in
  it said in words, and about 7.8 kilometres a second and an hour and a half
  an orbit from low Earth orbit;
- **why a slower rocket falls back,** and why one high up can miss;
- **why a faster rocket's path is an ellipse:** it climbs, slows down, and
  falls back in to where it started;
- **why escape velocity is about 1.414 times circular orbital speed:**
  leaving takes twice the energy of motion a circular orbit has, and twice
  the energy needs √2 times the speed. From low Earth orbit it's about 11.0
  kilometres a second; the 11.2 often quoted is from Earth's surface;
- **what the tutorial leaves out:** air, the planet's spin and shape, and
  engines that stop at an angle;
- **for the planet, height and speed you chose:** both formulas worked
  through, such as √(6.674 × 10⁻¹¹ × 5.972 × 10²⁴ ÷ 6,771,000) = 7,673
  metres a second, and √2 × 7,673 = 10,851, at 400 kilometres above Earth.

The window doesn't block the screen behind it, so you can change the planet,
the height or the speed while it's open, and its last section follows. It's
also in the command palette, as **Set to Circular Orbital Speed**, **Set to
Escape Velocity** and **How Orbits Work**.

It comes for Swing (`dframework-orbits`) and JavaFX (`dframework-orbits-fx`),
which share one engine (`dframework-orbits-core`). Its planets and the speed
read from what's typed are Escape Velocity's, and it draws with Special
Relativity's pen and uses its drawing panel and How it works window, so the
tutorials look alike, in the theme's colours, light or dark. Its icon, for
now, is the `refresh` arrows going round, until Erin draws an orbit.

It works in **DFramework Web** too, under *Tutorials*, and live in a web App
Deck. Its background is read from the desktop's own file, so all three say
the same. Nothing it does is written to the audit log, because it changes
nothing.

```java
// The engine, without a user interface.
Orbit orbit = new Orbit(Planet.EARTH, 400_000, 7_000);   // 400 kilometres up, 7 kilometres a second
System.out.println(orbit.circularSpeed());     // about 7,673 metres a second
System.out.println(orbit.escapeVelocity());    // √2 times that: about 10,851
System.out.println(orbit.kind());              // FALLS_BACK
System.out.println(orbit.timeToLand());        // about 13 minutes, in seconds
Orbit ellipse = orbit.withSpeed(9_500);
System.out.println(ellipse.kind());            // ELLIPSE
System.out.println(ellipse.highestPoint());    // about 15,860,000 metres, on the far side
OrbitHeightInput.read("35,786 km").metres();   // a height, from what's typed
```

---

## 36. General Relativity

**General Relativity** is the fifth entry under **Tutorials**, after Orbits,
in both Master Studios and in DFramework Web. It follows Special Relativity, which
left gravity out, and Orbits, which showed an orbit as falling around a
planet. Its point is that gravity is the curving of space and time by mass
and energy, and that anything falling freely, a dropped ball or a planet in
orbit, follows the straightest path it can through that curved spacetime.

**The parts.** Four buttons along the top: **1. Equivalence principle**,
**2. Curved spacetime**, **3. Light bending** and **4. Time dilation**. Each
part keeps what you chose in it, as Spring and Spring Boot's parts keep
their step, so you can look at another and come back. **How it works** is at
the right of the same row. Under the buttons is the part's own choice; then,
in bold, its numbers, and what they mean; then two pictures side by side;
and under them a note. Room is kept for the longest words and note any part
has, so the pictures keep their size from part to part, on one screen with
no scrolling at 1000×640.

| Part | Choose | The numbers | The pictures |
|---|---|---|---|
| **1. The equivalence principle** | **The lift is**: **Standing on Earth** or **In a rocket, far from any planet** | *Let go 1.5 metres above the floor, the ball reaches it after 0.55 seconds, in both.* | Outside the lift: on Earth's curved ground, with *Gravity pulls down*; or among the stars on a rocket's engine and flame, with *The rocket speeds it up*. Inside the lift: a person who has let go of a ball, drawn every tenth of a second as it falls to the floor, the same in both |
| **2. Curved spacetime** | **Mass**: The Moon, Earth, Jupiter or The Sun | *The Sun: 1.988 × 10³⁰ kilograms, 333,000 times Earth's mass. At its surface, clocks run slow by 2.1 parts in a million.* | A flat grid, *No mass: flat spacetime*, where an object goes in a straight line; and the same grid dipped around the mass, where the same start curves round it. More mass, a deeper dip and a bigger curve |
| **3. Light bending** | **Closest distance from the Sun's centre, in Sun radii**, typed or dragged, from 1 at the Sun's edge to 10; **Set to the Sun's edge** | *Passing 1 Sun radius from its centre, at the Sun's edge, starlight bends by 1.75 seconds of arc.* | Starlight from a distant star bending past the Sun to Earth, with *Where the star really is* and, along the dashed line it arrives on, *Where it appears*; and a graph of the bend against the closest distance, with your distance marked, and *1.75 at the Sun's edge* noted when you're further out |
| **4. Gravitational time dilation** | **Height of the higher clock, in kilometres**, typed or dragged; **Set to satellite navigation's height**, 20,200 kilometres | *At 20,200 kilometres up, a clock runs faster than one at Earth's surface by 0.53 parts in a billion: 45.7 microseconds a day.* | Two clocks, one at the surface, *slower*, and one at your height, *faster*; and a graph of the time the higher clock gains in a day against height, with *Satellite navigation* marked |

The distance is typed as `1`, `2.5`, `2,5` or `2.5 Sun radii`, and the
height as Orbits reads it: `400`, `20,200`, `20 200` or `400 km`, from 0 to
100,000 kilometres. The distance's slider moves in hundredths of a Sun
radius, and the height's in steps of 100 kilometres up to 40,000; higher can
be typed. Anything that isn't a distance or a height says why in red, such
as *Closer than 1 Sun radius, the light would hit the Sun. Type a number
from 1 to 10.*, and the pictures keep the last good one. The problem stays
with its own part.

The notes under the pictures say the formulas, with every letter in words.
For part 3: *Bend = 4 × G × M ÷ (c × c × b), where G is the gravitational
constant, M is the Sun's mass, c is the speed of light, and b is how close
the light passes to the Sun's centre. It was first measured during the total
eclipse of the Sun on 29 May 1919.* For part 4: *Rate = √(1 − 2 × G × M ÷ (r
× c × c)), where the rate is how fast a clock runs compared with a clock far
away, G is the gravitational constant, M is Earth's mass, r is the distance
from Earth's centre, its radius plus the height, and c is the speed of
light.* Part 4 also says that satellite navigation has to allow for this,
because the clocks on its satellites run faster than clocks on the ground.

The pictures are sketches. Real spacetime has four dimensions and its dips
are far too small to draw, so a larger mass is drawn deeper, not in
proportion, and the starlight's bend is drawn far larger than it is, though
still in proportion: twice as far out, half the bend. The light keeps its
height and the Sun is drawn further below it. The numbers are worked
exactly.

**How it works** opens a short background in a window of its own, and
**Close** or Escape closes it again. It covers:
- **what general relativity adds to special relativity:** gravity, as the
  shape of space and time rather than a force across space;
- **the equivalence principle:** the lift, and why nobody inside can tell;
- **why gravity is curved spacetime:** straight lines on a curved surface,
  and how mass tells spacetime how to curve;
- **why light bends,** with the formula, the eclipse of 1919, and why it's
  twice what Newton's gravity gives;
- **why a clock lower down runs slower,** with the formula, and satellite
  navigation: 45 microseconds a day faster from height, 7 slower from speed,
  38 in all, kilometres out within a day if left alone;
- **what the tutorial leaves out;**
- **where you are:** the numbers for the part shown, worked through, such
  as *bend = 4 × 6.674 × 10⁻¹¹ × 1.988 × 10³⁰ ÷ (299,792,458 × 299,792,458 ×
  695,700,000) = 8.490 × 10⁻⁶ radians = 1.75 seconds of arc*.

The window doesn't block the screen behind it, so you can change part or
choice while it's open, and its last section follows. It's also in the
command palette, as **Next Part of General Relativity**, **Set Starlight to
the Sun's Edge**, **Set Clock to Satellite Navigation's Height** and **How
General Relativity Works**.

It comes for Swing (`dframework-gravity`) and JavaFX (`dframework-gravity-fx`),
which share one engine (`dframework-gravity-core`). Earth and the Moon are
Escape Velocity's, and the height is read as Orbits reads it; it draws with
Special Relativity's pen and uses its drawing panel and How it works window,
so the tutorials look alike, in the theme's colours, light or dark. Its
icon, for now, is the `download` arrow, falling, until Erin draws one.

It works in **DFramework Web** too, under *Tutorials*, and live in a web App
Deck. Its background is read from the desktop's own file, so all three say
the same. Nothing it does is written to the audit log, because it changes
nothing.

```java
// The engine, without a user interface.
System.out.println(Spacetime.sunBendArcseconds(1));        // about 1.75, at the Sun's edge
System.out.println(Spacetime.microsecondsADay(20_200_000)); // about 45.7, at satellite navigation's height
System.out.println(Spacetime.slowAtSurface(Body.SUN));      // about 2.1 × 10⁻⁶
System.out.println(Spacetime.dropTime());                   // about 0.55 seconds, in the lift
GravityPlace place = new GravityPlace();                    // where the screen is, part by part
place.choose(GravityPlace.Part.LIGHT_BENDING);
place.closest(2.5);
System.out.println(GravityText.numbers(place));             // "Passing 2.50 Sun radii from its centre, ..."
GravityRayInput.read("2,5 Sun radii").sunRadii();           // a distance, from what's typed
```

---

## 37. How a Processor Works

**How a Processor Works** is the sixth entry under **Tutorials**, after
General Relativity, in both Master Studios and in DFramework Web. Its point is that a
processor carries out a program one instruction at a time, and that every
instruction goes through the same cycle: fetch, decode, execute. Then the
program counter moves on to the next instruction, unless the instruction was
stop.

**The picture.** Along the top are the stages, **Fetch → Decode → Execute →
Move on → then again**, with the one shown lit. Under them:
- on the left, **memory, 0 to 7**: the program, one instruction to an
  address, in plain words;
- in the middle, the **processor**: the **instruction register**, which holds
  the instruction just fetched; the **control unit**, which decodes it and
  says what it's doing; the **program counter**, which holds the address of
  the next instruction; **register A** and **register B**, which hold the
  numbers the processor is working on; and between them the **arithmetic
  unit**, which adds and subtracts;
- on the right, **memory, 8 to 15**: the numbers.

The parts at work are lit, and an arrow shows what moves: from memory into
the instruction register on a fetch, from the instruction register into the
control unit on a decode, and between memory, the arithmetic unit and a
register on an execute. A value the stage changed is in bold. The line under
the picture says what moved, and the sentence under that says what just
happened, in words.

**The program** is seven instructions. With 6, 4, 9 and 2 at addresses 8 to
11, it works out 6 + 4 in register A and 9 − 2 in register B, and stores the
answers, 10 and 7, at addresses 12 and 13:

| Address | Instruction |
|---|---|
| 0 | Load address 8 into register A |
| 1 | Add address 9 to register A |
| 2 | Store register A in address 12 |
| 3 | Load address 10 into register B |
| 4 | Subtract address 11 from register B |
| 5 | Store register B in address 13 |
| 6 | Stop |

**Step through** has six choices. **Whole program** goes from **Ready**
through every stage of all seven instructions: 28 steps. **Load**, **Add**,
**Subtract**, **Store** and **Stop** each step through one instruction of
that kind, the first in the program, starting as the program leaves the
processor just before it: **Add** starts with 6 in register A and 1 in the
program counter. That's five steps, or four for **Stop**, which doesn't move
on. Each choice keeps its step, as Spring and Spring Boot's parts do, so you
can look at another and come back. **Back**, **Next** and **Start again**
are above the picture, beside the step's heading, such as *Step 4 of 5:
Execute, the instruction at address 1*, so they stay put from step to step.
Room is kept under the picture for the longest step's words, so the picture
keeps its size, on one screen with no scrolling at 1000×640.

At each stage it says, for example:
- **Fetch:** *the program counter holds 1, so the processor reads the
  instruction at address 1 from memory into the instruction register: "Add
  address 9 to register A".*
- **Decode:** *the control unit works out what the instruction asks it to
  do. It means: add the number at address 9 to the number in register A,
  using the arithmetic unit.*
- **Execute:** *the arithmetic unit adds 4, from address 9, to the 6 in
  register A, and puts the answer, 10, back in register A.*
- **Move on:** *the program counter goes up by one, from 1 to 2, the address
  of the next instruction. Next comes another fetch.*

**How it works** opens a short background in a window of its own, and
**Close** or Escape closes it again. It covers:
- **fetch, decode, execute:** the cycle, and the program counter moving on;
- **the program counter:** how it keeps the processor's place, and the jumps
  real processors have;
- **registers:** tiny, very fast stores inside the processor, and why a
  program keeps its numbers in them;
- **memory:** one row of addresses holding both the program and its
  numbers, and how a real one stores each instruction as a number;
- **very fast, over and over:** a real processor repeats the cycle millions
  or billions of times a second, overlapping the stages, on several cores;
- **what the tutorial leaves out;**
- **where you are:** the choice and step, what just happened, and what the
  program counter, the instruction register and the registers hold.

The window doesn't block the screen behind it, so you can step or change
choice while it's open, and its last section follows. It's also in the
command palette, as **Next Stage of the Processor** and **Background on How
a Processor Works**.

It comes for Swing (`dframework-processor`) and JavaFX
(`dframework-processor-fx`), which share one engine
(`dframework-processor-core`). It draws with Special Relativity's pen and
uses its drawing panel and How it works window, so the tutorials look alike,
in the theme's colours, light or dark. Its icon is the processor, `cpu`.

It works in **DFramework Web** too, under *Tutorials*, and live in a web App
Deck. Its background is read from the desktop's own file, so all three say
the same. Nothing it does is written to the audit log, because it changes
nothing.

```java
// The engine, without a user interface.
List<Processor.Choice> choices = Processor.choices();     // Whole program, Load, Add, Subtract, Store, Stop
Processor.Step last = choices.get(0).step(27);           // the whole program's last step: Stop, executed
System.out.println(last.memory().get(12).number());      // 10, which is 6 + 4
System.out.println(last.registerB());                     // 7, which is 9 − 2
ProcessorPlace place = new ProcessorPlace();               // where the screen is, choice by choice
place.choose(2);                                           // Add
place.next();
System.out.println(ProcessorText.stepHeading(place));     // "Step 2 of 5: Fetch, the instruction at address 1"
System.out.println(place.step().says());                  // "Fetch: the program counter holds 1, ..."
```

---

## 38. Tracker Three

**Tracker Three** is a call tracker for a support desk, rebuilt in Java from
**Tracker Two**, a Visual Basic 6 program. It's an App Deck that runs as its
own application, in Swing or JavaFX, not a screen in Master Studio:

```bash
./gradlew :dframework-tracker:run      # Swing
./gradlew :dframework-tracker-fx:run   # JavaFX
```

Both Master Studios can start it too: **App Decks › Tracker Three › Open Tracker
Three** runs it in its own window and its own process, so closing it never
closes Master Studio, and its screens stay off Master Studio's bar. **Open in browser**,
beside it, starts the web version (below), and **Export…** [makes a copy for someone else](#exporting-an-app-deck).

### Logging in to Tracker Three

It opens with a splash showing the Image 7 Synthetics logo while it opens its
database, then asks you to log in. The first time, the sample database has
five users and none has a password yet:

| User name | Name | Access level |
|---|---|---|
| `alex` | Alex Morgan | Super User: everything |
| `jordan` | Jordan Lee | Administrator |
| `priya` | Priya Naidoo | Team Leader |
| `tom` | Tom Botha | Worker |
| `casey` | Casey Smith | Peon: can't log in |

Type a user name and press **Enter**: Tracker Three asks you to choose a
password, at least 8 characters, typed twice. It keeps only a hash of it. To
change it later, type the old one and the new one twice.

Tracker Three always asks for a login, as what each person may do depends on it. A login doesn't encrypt the files on
the computer: someone who can read the database's file can read what's in it. A first password can be chosen only on the computer that runs
Tracker Three. If [other computers can connect](#tracker-three-in-a-browser), an administrator gives each person theirs.

The window's title says who's logged in and which database it's on. The
Outlook bar has Tracker Two's three groups, **Logging**, **Reports** and **Admin**,
with only what your access level allows, and a **Help** group for everyone.

### Help in Tracker Three

Press <kbd>F1</kbd> or **Help**, choose **Tracker Three Help** in the Outlook bar's **Help** group,
or choose **Help › Tracker Three Help** in Swing and JavaFX. It works on the login too, before you've
logged in. It says in a few lines what each screen is for and how to use it. **More in the User Guide**, under each
topic, goes to the same subject in this chapter, which comes with Tracker Three. It all works without the internet, and
what you've typed stays as it is. <kbd>Esc</kbd> closes it.

### Logging and finding calls

These are in the **Logging** group:

| Screen | What it's for |
|---|---|
| **Log Call** | Who called, about what, who owns it, its priority, category and due date |
| **Open Call** | Find a call by its number or its customer, step through calls, change it, and add comments and time on its tabs |
| **My Calls** | The calls you own or logged, coloured by priority, bold if changed since their owner last opened them. Double-click one to open it |
| **Time Sheet** | Your lines for a week or any dates, with their total. Double-click a line with a call, or choose it and press **Open call**, to open the call |

### Reports in Tracker Three

The **Reports** group has Customers, Customer Groups, Call Summary, Calls by Cust, Individual Call, Call Analysis and Time
Sheet. Choose what to include, then **Show report**. Each report opens in its own window, to print or save as a web page
(Swing saves other formats too).

### Admin in Tracker Three

| Screen | What it's for |
|---|---|
| **Add User**, **User List** | The people who use Tracker Three, their logins and their access levels |
| **Add Cust**, **Customer List** | The customers |
| **Add Contact**, **Contact List** | The people at each customer |
| **Edit** | The lists the other screens choose from, such as categories and areas |
| **Edit Registry** | Settings: where the database is, the priority colours, and what everyone may do |

### Exporting Tracker Three

**Export Tracker Three**, in the Outlook bar's **Admin** group, makes a copy for someone else: one zip that runs
without Master Studio, Gradle or this repository. In Swing and JavaFX it's **File › Export Tracker Three…** too.
It has the same window, and the same three kinds of zip, as [DPaint's](#exporting-dpaint): a web zip, a
desktop zip with Java included, and a smaller desktop zip that needs Java 21.

- **None of your data goes in**: no calls, customers, users, passwords or settings. The copy starts with the made-up sample calls.
- **You need the Admin group**, so a Worker or higher has it. In a browser the server checks that too.
- **The copy is the whole of Tracker Three**, not only the screens your access level shows, with any Cartridges you've added.
- **In a browser** it downloads the web zip. The desktop kinds are made by the desktop versions.

### Access levels in Tracker Three

| | Peon | Worker | Team Leader | Administrator | Super User |
|---|---|---|---|---|---|
| Log in, log calls, open them, add comments and time | No | Yes | Yes | Yes | Yes |
| Change calls that aren't yours, and see everyone's in **My Calls** | No | No | Yes | Yes | Yes |
| See customers and contacts | No | Yes | Yes | Yes | Yes |
| Change customers and contacts | No | No | Yes | Yes | Yes |
| See users | No | No | Yes | Yes | Yes |
| Change users, and the **Calls by Cust** report | No | No | No | Yes | Yes |
| **Edit Registry** and **Tools › Meta Creator** | No | No | No | No | Yes |

**Help › About Tracker Three** says it's built by Image 7 Synthetics, with
the logo.

### Where Tracker Three keeps its data

The data is in one SQLite file, `~/.dframework/tracker-three/tracker-three.db`.
Its settings are Java Preferences, under `com/dframework/trackerthree`:
on Windows the registry, as Tracker Two's were. To start again with the
sample data, close Tracker Three and delete the file.

A user who may set system parameters (Alex) gets **Tools › Meta Creator**, to
add other Cartridges to Tracker Three's App Deck and test run it. Anyone
can see what's added; Tracker Three's own screens still follow the access
levels.

### Tracker Three in a browser

The web version has the same screens, the same Outlook bar and the same
behaviour, on the same database: its server, `dframework-tracker-web`, keeps
each browser's screens as the desktop keeps them, and the browser draws them.
It has the splash with the Image 7 Synthetics logo, the login, and **About
Tracker Three**, which says it's built by Image 7 Synthetics. A report opens
over the screen, with **Print** and **Save as web page**. On the web, the
header has **Log out** and a **Dark** switch in place of the desktop's
menus. The switch is on the login too, and the browser remembers it.

To try it on this computer:

1. Build the browser version once: in `web`, run `npm ci`, then
   `npm run build` (see `web/README.md`).
2. In either Master Studio, **App Decks › Tracker Three › Open in browser**. Or, from
   the top folder: `./gradlew :dframework-tracker-web:run --args="--open"`.

Your browser opens at <http://localhost:8200/>. Log in as on the desktop: the
users and their passwords are the same, as the data is. Only this computer
can connect, unless it's started with `--network`.

To put it on a server, use its own download, `tracker-three-web-VERSION.zip`:
unzip it and run `bin/tracker-three-web --network`. If nobody who can add users has a password yet, it needs one in
`DFRAMEWORK_OWNER_PASSWORD` first, and won't start without it. Read
[docs/tracker-three/WEB.md](tracker-three/WEB.md) first: it says how, and
what to do before anyone else can reach it.

**On a cloud host**, people open a link and log in, with nothing to install. [docs/HOSTING.md](HOSTING.md) says how, with
Railway and AWS step by step. The database is kept in the host's storage, so back it up. Export isn't offered there.

The map of the old program, its screens, tables and reports, and what's left
for later, is in [docs/tracker-three/MAP.md](tracker-three/MAP.md).

For code, the engine is in `dframework-tracker-core`:

```java
var tracker = com.dframework.tracker.Tracker.get();     // opens, or makes, the SQLite database
char[] password = System.console().readPassword("Password: ");
LoginResult result = tracker.store().login("alex", password);
if (result instanceof LoginResult.In in) {
    tracker.logIn(in.session());
    Page page = Pages.create(Screen.MY_CALLS, tracker, in.session());   // what Swing and JavaFX draw
}
```

---

## 39. Building tool plugins: `CommandRunner`, `DCommandPane`, `DExplainPane`

DNS Dig and the Git Browser are built from three library components, ready
for your own command-line tools.

```java
List<String> command = List.of("ping", "-c", "3", "example.com");
Map<String, String> environment = Map.of("LC_ALL", "C");

// Under the hood: the exact command, Copy, this session's history, the audit log location.
DCommandPane commands = new DCommandPane(context.auditLog(), context.plugin().id(), "run");
commands.setCommand(CommandLines.display(environment, command));

// Run it without a shell, streaming lines; cancel with runner.cancel().
CommandRunner runner = new CommandRunner();
CommandRunner.Outcome outcome = runner.run(command, environment, line -> System.out.println(line));
context.audit("run", Map.of("command", CommandLines.display(environment, command),
        "outcome", outcome.exitCode() == 0 ? "ok" : "failed",
        "exitCode", outcome.exitCode(), "durationMs", outcome.durationMs()));
```

- **`CommandRunner`** runs a program **without a shell**, so `;`, `$(...)`
  and `*` in arguments are passed on literally. It merges standard error
  into the output, can be cancelled, and stops a program after 20,000 lines
  by default (`outcome.truncated()` reports it). `CommandRunner.locate("git")`
  checks the program is installed.
- **`CommandLines.display`** writes a command out as you'd type it, quoting
  what a shell would interpret, so it can be pasted and run.
- **`DCommandPane`** is the "Under the hood" content. Put it in a
  `DCollapsiblePane`, and place that below your results with
  `DCollapsiblePane.splitBelow`. Its history lists the audit entries for your plugin
  and the actions you name.
- **`DExplainPane`** is the AI explanation panel: `new DExplainPane(ai,
  auditLog, source, preferences)`, then `explain(command, prompt)`. It
  shows the setup hint when there are no credentials, says where the data
  goes, shows exactly what was sent, and audits the request.

> Programs can still treat an argument starting with `-` as an option.
> Validate what users type, and use the program's end-of-options marker
> (often `--`) where it has one.

**In JavaFX** the same parts are `FxCommandPane`, `FxExplainPane` and
`Splits.detailsBelow`. They show the same text and write the same audit
records as the Swing ones. When a small window leaves "Under the hood" short
of room, `FxCommandPane` keeps the command and the audit note and leaves the
history out until there's room for it again, so the results above aren't
squeezed:

```java
FxCommandPane commands = new FxCommandPane(context.auditLog(), context.plugin().id(), "run");
commands.setCommand(CommandLines.display(Map.of(), List.of("ping", "-c", "3", "example.com")));
SplitPane body = Splits.detailsBelow(results, new TitledPane("Under the hood", commands), 0.4);

context.ai().ifPresent(ai -> results.getTabs().add(new Tab("AI explanation",
        new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))));
```

Run the command in a `javafx.concurrent.Task`, as you would any slow work, and
report failures with `DToast.error(body, ...)`.

---

## 40. Resources: `DResources`

Icons and text load from the **classpath**, so they work the same from an
IDE, a jar or an installer:

```java
DResources.load("com/myapp/icons/logo.png");   // classpath or file path → Optional<ImageIcon>
DResources.icon(MyClass.class, "icons/x.gif");  // relative to a class
DResources.appIcon();                            // the DFramework icon
```

DFramework's own text, such as dialog titles and validation messages, is in
`com/dframework/swing/messages.properties`. To translate it, add a
`messages_fr.properties` (or any language) with the same keys.

### The version: `DFramework.version()`

```java
String v = DFramework.version();               // "4.4.25"
JLabel about = new JLabel(DFramework.nameAndVersion());   // "DFramework 4.4.25"
```

The build stamps the version from `gradle.properties` into the jar, so it
always matches the library in use. It's also in the jar manifest as
`Implementation-Version`. Both Master Studios show it at the right of their status bars
and in **Help › About DFramework** (the Swing Master Studio also in **Admin › About
DFramework**). When running from sources that haven't
been through the build, it reads `development`.

### Icons: `DIcons`, `SwingIcons`, `FxIcons`

DFramework comes with two icon packs by Erin, Image 7 Synthetics:

- **Spectrum Jewels**: 34 glossy icons for Outlook bars and other large
  places, at 48, 64, 96 and 128 pixels;
- **Spectrum Collection**: 93 flat icons for menus, buttons, toasts and
  dialogs, at 16, 24, 32, 48 and 64 pixels, each in a light and a dark
  version.

Ask for an icon by its id, such as `save`, `dns-dig` or `warning`. You get
the right picture for the current theme, sharp on HiDPI screens:

```java
saveButton.setIcon(SwingIcons.small("save", 16).orElse(null));
Optional<Icon> jewel = SwingIcons.jewel("dns-dig", 48);   // a jewel, whatever the set
```

```java
// JavaFX
saveButton.setGraphic(FxIcons.view(FxIcons.small("save", 16), 16));
```

Every icon also comes in cyan, amber, emerald and ruby. Add an `IconColour`
to any of these calls to choose one; leave it out and you get the icon's own
home colour:

```java
Optional<Icon> red = SwingIcons.jewel("dns-dig", 48, IconColour.RUBY);
saveButton.setIcon(SwingIcons.small("save", 16, IconColour.EMERALD).orElse(null));
```

Colour and theme are separate, so a ruby icon still changes between its light
and dark versions. If an icon has no version in the colour you ask for, you
get its home colour. Leave the status icons (`success`, `warning`, `error`,
`info`) in their home colours, because people read those colours as meaning
something.

The application chooses an **icon set**: `IconSet.JEWELS` (the default),
`SPECTRUM` or `CLASSIC`. `large` gives the set's picture for big places
(a jewel, or the flat icon if it has no jewel; a flat icon; or nothing under
Classic), and `small` gives a flat
icon (or nothing under Classic), so your own icons stay in charge:

```java
DIcons.setIconSet(IconSet.SPECTRUM);   // everything that listens changes
item.setIcon(SwingIcons.large("table", DIcons.barIconSize(DIcons.iconSet())).orElse(myOldIcon));
SwingIcons.onChange(() -> saveButton.setIcon(SwingIcons.small("save", 16).orElse(null)));
```

`onChange` runs again when the icon set or the theme changes, on the
toolkit's own thread. The plugin hosts, the command palette, toasts,
`MessageIcons.Style.SPECTRUM` and App Manager already use it.

To find an icon, open **Showcase › Icons** in either Master Studio and search. Click the
one you want to copy its id. The same list is there for your code:

```java
List<IconCatalogue.Entry> found = IconCatalogue.JEWELS.search("server");   // id, name and group
Optional<Icon> dark = SwingIcons.spectrum("save", 32, true, IconColour.RUBY);   // dark, whatever the theme
```

`DIcons` (in `dframework-core`) has the lists of ids (`jewelIds()`,
`spectrumIds()`) and gives `URL`s, for any toolkit. Each pack's
`manifest.json`, beside its PNGs under `com/dframework/core/icons/`, lists
what each icon is for.

---

## 41. DFramework Web: the dframework look in a browser

DFramework Web is a sibling of the two Master Studios that runs in a web browser. It's
in the repository's `web/` folder, built with React and TypeScript, using
Vite. It has the same Outlook bar, breadcrumbs, command palette, light and
dark themes and toasts, with Erin's Spectrum icons.

Its working Cartridges (plugins) are DNS Dig, Signature Manager and
Certificate Inspector, and the two tutorials, Special Relativity and Escape
Velocity, work in full. Each works in the browser on any web server, and
some can do more on this computer when a Master Studio serves the page: see
[Local and In-browser](#local-and-in-browser).

| On the bar | Screen | What it shows |
|---|---|---|
| Showcase | Welcome | What DFramework Web is, and things to try |
| | Toasts | The four kinds of toast, where they appear, and the theme and breadcrumbs switches |
| | Icons | Every icon in Erin's two packs, in any colour and size, on a light or dark backdrop, with a search |
| Cartridges | DNS Dig | Live DNS lookups, with the desktop's form and results: Online dig or Local dig |
| | Signature Manager | Hash checks and GPG signature checks in the browser, nothing uploaded; with Local, your GPG keyring's keys |
| | Certificate Inspector | Certificates you paste or choose, read in the browser; with Local, a server's chain, checked as the desktop does |
| Tutorials | Special Relativity | The desktop's tutorial: the speed, the Lorentz factor, the rocket and clocks, the two graphs and How it works |
| | Escape Velocity | The desktop's tutorial: the planet, the speed when the engines stop, the path, the height graph and How it works |
| | Spring and Spring Boot | The desktop's tutorial: the four parts, the picture to step through, and How it works |
| | Orbits | The desktop's tutorial: the planet, the height and sideways speed, both speeds, the path round the planet, the height graph and How it works |
| | General Relativity | The desktop's tutorial: the four parts, each keeping its place, the lift, the mass, the starlight and the clocks, both pictures for each, and How it works |
| | How a Processor Works | The desktop's tutorial: the whole program or one instruction, the picture to step through stage by stage, and How it works |
| Learning System | Sets and Numbers | The desktop's lesson: all eight parts, the ideas in order, things to drag, pictures to colour, the exercises and How it works |
| | Adding to Towers | The desktop's lesson, in all six parts, and **Same idea elsewhere**, which goes to Sets and Numbers and back |
| App Decks | Disk Doctor | `applets/disk-doctor.json`, the same file the Master Studios run, read-only, with sample data |

### Build it

You'll need [Node.js](https://nodejs.org/) 24 or 26, the long-term-support
versions, which come with npm. Node 22.22 works too, but not 25: the test
libraries don't support odd-numbered versions, and `npm ci` warns. Then, from the top folder of the repository:

```sh
cd web
npm ci            # once, and again when package-lock.json changes
npm run build     # makes web/dist
```

`npm ci` must run inside `web/`, where `package-lock.json` is. Run anywhere
else, it says it can't find a lock file.

### Open it

- **From a Master Studio:** choose **Web › DFramework Web**, then **Open DFramework
  Web**. Master Studio serves `web/dist` at `http://127.0.0.1:8100/`, for this
  computer only, and opens your browser. **Copy address** and **Stop** work
  while it's served, and closing Master Studio stops it. If the screen says the
  app isn't built yet, run the two commands above and press **Look again**.
  If it was built before the latest changes, after a `git pull` say, the
  screen says so: the page would be the old version. That includes a change
  to Special Relativity's, Escape Velocity's, Orbits', General Relativity's
  or How a Processor Works' background, to a lesson's words, or to Spring and Spring Boot's tour
  or background, which the build reads from the desktop's engines. Run `npm run build` again. The version on the page's status bar, such as **DFramework Web
  4.4.25**, shows which build you have.
- **While changing it:** `npm run dev` in `web/`, then open the address Vite
  prints, usually `http://localhost:5173/`. Changes show at once.
- **Anywhere else:** `web/dist` is plain files, so any static web server
  can serve it, at the top of a site or in a folder under it.

### Using it

- **The command palette** opens with <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>P</kbd>
  or <kbd>F1</kbd>, as in the Master Studios, or <kbd>Ctrl</kbd>+<kbd>K</kbd>
  (<kbd>Cmd</kbd>+<kbd>K</kbd> on a Mac). It ranks commands the same way.
- **The theme** starts as your browser's light or dark setting. The theme,
  the icon set and the breadcrumbs switch are remembered by the browser,
  separately for each address, which is why the Master Studios always use port 8100.
- **Each screen has an address** after the `#`, such as `#/icons`, so a
  reload or a bookmark comes back to it.
- **The right-click menu** has the same items as in the Master Studios: Copy, Cut,
  Paste, Select all, Command palette and About DFramework, which goes to
  the Welcome screen, with the version. In an exported App Deck, About is
  the Admin group's *About DFramework*, and greyed out if the export left
  it out.
  - It takes the place of the browser's own menu, which has more in it:
    spelling suggestions, translating, links, images, and the developer
    tools' *Inspect*. <kbd>Shift</kbd>+right-click still opens the
    browser's menu, and the menu's last line says so.
  - <kbd>Ctrl</kbd>+<kbd>C</kbd>, <kbd>Ctrl</kbd>+<kbd>X</kbd> and
    <kbd>Ctrl</kbd>+<kbd>V</kbd> don't go through the menu, so they work as
    they always do.
  - **Paste** asks the browser to read the clipboard. Some browsers ask you
    first. A page that isn't on `https` or `localhost` may not be allowed
    at all: then a message says to press <kbd>Ctrl</kbd>+<kbd>V</kbd>
    instead.
  - A screen adds its own items with `addContextItems(element, target =>
    [...])` or the `useContextItems(ref, ...)` hook, in
    `web/src/shell/ContextMenu.tsx`.

### Local and In-browser

Each working Cartridge has a choice above its form:

| Cartridge | In-browser (any server) | Local (opened from a Master Studio) |
|---|---|---|
| DNS Dig | **Online dig**: asks Cloudflare or Google over HTTPS | **Local dig**: runs this computer's `dig` |
| Signature Manager | Hash and GPG checks, done by the browser | The same checks, and the Keys tab lists your GPG keyring |
| Certificate Inspector | Reads certificates you paste or choose | Inspects a server's chain, checked against Java's trusted roots |

**Local** is there when a Master Studio serves the page (**Web › DFramework Web**).
Anywhere else, such as the D Server plugin, Nginx or GitHub Pages, it's
turned off, with the reason beside it. It's the choice a Cartridge starts
with when it's there, and each Cartridge remembers the one you make.

**Why a web page can't simply look at your computer.** A web page can't
run programs, read your files or your GPG keyring, or open its own network
connections to a server, and it must not be able to: if it could, so could
any website you visit. So DFramework Web never tries. It asks one fixed
address on the server that gave it the page, `dframework-api/status`, once,
and that answer says what Local can do. On a plain web server nothing
answers there, and that's all.

**Why Local is safe.** The Master Studios answer that address with a small service
of their own, beside the page:
- it answers only this computer, and only DFramework Web itself, so other
  websites can't use it;
- each address does one fixed job with the desktop Cartridge's own engine,
  checks what it's given with that Cartridge's own rules, and never runs a
  shell or a command it's sent;
- it only looks: it lists keys, looks names up and reads certificates, and
  changes nothing;
- each lookup, inspection and gpg command goes in the audit log, as the
  desktop records it, marked "via DFramework Web".

More is in `web/README.md`.

### An exported App Deck

A **Condensed Web Zip**, made by the Meta Creator's **Export App Deck…**, is
a copy of `web/dist` with the App Deck beside `index.html`, as
`app-deck.json`. When the page finds that file, it opens straight into the
App Deck instead: its name on the tab and at the top, its own Outlook bar,
then an **Admin** group:
- **Settings:** the theme, the icons and the breadcrumbs, which the usual
  page has at the top;
- **Backups:** saves this browser's settings for the App Deck to a file, and
  puts them back from one;
- **About DFramework:** the App Deck, and the DFramework it was exported from;
- **Plugin Manager:** turns the App Deck's Cartridges off and on, in this
  browser. One always stays on.

Its settings are kept apart from the usual page's, under the App Deck's id.
If `app-deck.json` is there but can't be read, the page says what's wrong
with it. Without it, the page is the usual DFramework Web.

DNS Dig, Signature Manager and Certificate Inspector work live in an
exported App Deck, In-browser on any server. Served by a Master Studio, they offer
Local as well.

### Tests

`npm test` in `web/` runs its 311 tests. GitHub runs `npm ci`, `npm test` and
`npm run build` too, as the **web** check, when a pull request changes `web/`,
Erin's icons or `applets/`.

More, including how it's put together, is in `web/README.md`.

## 42. Putting it together

A small but complete application using most of the framework:

```java
public final class Tracker {

    public static void main(String[] args) {
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.SYSTEM);
        SwingUtilities.invokeLater(Tracker::start);
    }

    private static void start() {
        DTable table = new DTable(new CallModel());
        table.packColumns(300);
        DTablePanel calls = new DTablePanel(table);
        DBusyPanel busy = new DBusyPanel(calls);

        CardLayout cards = new CardLayout();
        JPanel screens = new JPanel(cards);
        screens.add(busy, "calls");
        screens.add(new SettingsScreen(), "settings");

        DOutlookBar nav = new DOutlookBar();
        DOutlookBar.Group work = nav.addGroup("Work");
        work.addItem("Calls", DResources.load("icons/calls.png").orElse(null), e -> cards.show(screens, "calls"));
        work.addItem("Settings", DResources.load("icons/settings.png").orElse(null), e -> cards.show(screens, "settings"));

        JPanel root = new JPanel(new BorderLayout());
        root.add(nav, BorderLayout.WEST);
        root.add(screens, BorderLayout.CENTER);

        DFrame frame = DFrame.builder()
                .title("Tracker")
                .closeAction(CloseAction.CONFIRM_EXIT)
                .rememberBounds("tracker.main")
                .lafDecorated(true)
                .content(root)
                .size(1000, 650)
                .build();

        DCommandPalette.install(frame)
                .addOutlookBar(nav)
                .addCommand(Command.of("Data", "Refresh", () -> refresh(busy, table, frame)));

        frame.setVisible(true);
        refresh(busy, table, frame);
    }

    private static void refresh(DBusyPanel busy, DTable table, DFrame frame) {
        busy.run("Loading calls…", progress -> CallModel.load(), model -> {
            table.setModel(model);
            DToast.success(frame, model.getRowCount() + " calls loaded");
        });
    }
}
```

---

## 43. Tips, rules and FAQ

**Do I have to use the Swing event thread?**
Yes, as with all Swing: create and change components on the event dispatch
thread (`SwingUtilities.invokeLater`). The exceptions, which are safe from
any thread, are `ThemeManager.apply`, `DToast` and `DBusyPanel`'s
`run`/`start`/`stop`/`setProgress`/`setMessage`.

**Can I mix DFramework with plain Swing?**
Yes. Every DFramework component *is* a Swing component (`DFrame` is a
`JFrame`, `DTable` a `JTable`, `DToggleSwitch` a `JToggleButton`…), and
some features, such as `MessageIcons`, `FocusHighlighter.enableGlobally`
and the command palette's menu harvesting, improve plain Swing code you
haven't changed.

**Why does my number column sort as text?**
Your `TableModel` needs to report the column's type from `getColumnClass`
(`Integer.class`, `LocalDate.class` and so on). `new DTable(rows, names)`
works this out from the data for you.

**Why did my enum column sort alphabetically?**
It sorts by `toString()` if the column class is `Object`. Return the enum's
class from `getColumnClass` and it sorts in declaration order (for
example High, Medium, Low).

**The command palette shortcut does nothing.**
Click inside your application first: on GNOME, a window started from a
terminal often doesn't get the keyboard focus. If Ctrl+Shift+P still doesn't
reach the application, press F1 instead, or choose your own keys with
`palette.setKeyStrokes(...)`.

**The window icon doesn't change on my Linux desktop.**
GNOME doesn't show window icons in its title bars. Use
`lafDecorated(true)` with a FlatLaf theme to get a themed title bar that
does.

**Where is the audit log?**
`~/.dframework/audit.log` unless you move it (see [chapter 17](#17-the-audit-log-auditlog)).
Each line is one JSON record, so it reads easily with `jq`, for example
`jq 'select(.source == "com.dframework.dig")' ~/.dframework/audit.log`.

**The "Explain with AI" button says it isn't set up.**
Set `OPENROUTER_API_KEY` to an OpenRouter key (see
[Through OpenRouter](#through-openrouter)), or `ANTHROPIC_API_KEY` to an
Anthropic key (or run `ant auth login`), and restart the application.
Without credentials, nothing is ever sent.

**How do I translate DFramework's messages?**
Add `com/dframework/swing/messages_<lang>.properties` to your classpath
with the same keys as `messages.properties`.

**Is it accessible?**
Components keep Swing's accessibility support. Toasts, the palette search
and the breadcrumb have accessible names, and every component works from
the keyboard. Animations can be turned off for reduced motion
(`DToast.setAnimated(false)`, `toggle.setAnimated(false)`).

**Where's the original 2001-2012 code?**
In the repository's history (commit *"Import original 2012 DFramework
sources"*) and in `dframework.zip`.

---

## 44. DScribbler

**DScribbler** is a place to put down whatever you hear, read or think. It's
inspired by Microsoft OneNote, which began under the name Scribbler. It runs
as its own application, in Swing or JavaFX:

```sh
./gradlew :dframework-dscribbler:run      # Swing
./gradlew :dframework-dscribbler-fx:run   # JavaFX
```

Or, from Master Studio: **App Decks › DScribbler › Open DScribbler**. It opens
in its own window, and stays open if Master Studio closes. **Open in browser**,
beside it, opens the [web version](#in-a-browser) on the same notes, and **Export…**
[makes a copy for someone else](#exporting-an-app-deck), without your notes.

### Help in DScribbler

Press <kbd>F1</kbd> or **Help**, choose **DScribbler Help** in the Outlook bar's **Admin** group, or choose
**Help › DScribbler Help** in Swing and JavaFX. It says in a few lines how to do each thing. **More in the User Guide**,
under each topic, goes to the same subject in this chapter, which comes with DScribbler. It all works without the
internet, and you can go on writing while it's open. <kbd>Esc</kbd> closes it.

### Taking notes

A **notebook** holds **sections**, and a section holds **pages**. They're all
on one screen: notebooks and sections on the left, the chosen section's pages
beside them, then the page. The first time, there's one notebook with one
section and one blank page, and you can start typing at once.

A page has a title and plain text, with [pictures](#pictures) if you like. **It's saved as you type**, half a second
after you stop, and again when you go to another page or close DScribbler. The
line under the page says *Saving…*, then *Saved*. If a page can't be saved, it
says why in red, and DScribbler stays on that page so that nothing is lost.
Next time, it opens at the page you left.

| To | Do this |
|---|---|
| Add a notebook, section or page | The green **+** beside its heading. A new notebook or section comes with a blank page |
| Rename one | The pencil beside the heading, or <kbd>F2</kbd> in the list. For a page, change its title |
| Delete one | The bin beside the heading, or <kbd>Delete</kbd> in the list. DScribbler asks first, and says how many pages go with it. It can't be undone |
| Undo typing, or a picture added or removed | <kbd>Ctrl</kbd>+<kbd>Z</kbd> on the page |
| Do any of these by name | The command palette: **New Page**, **New Section**, **New Notebook**, **Search Notes** |

In Swing and JavaFX, the **File** menu adds them too: **New Page** (<kbd>Ctrl</kbd>+<kbd>N</kbd>),
**New Section** (<kbd>Ctrl</kbd>+<kbd>T</kbd>) and **New Notebook**
(<kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>N</kbd>), with <kbd>Cmd</kbd> on a Mac. There's no Save,
because a page is saved as you type.

### Pictures

Copy a picture, then press <kbd>Ctrl</kbd>+<kbd>V</kbd> on the page
(<kbd>Cmd</kbd>+<kbd>V</kbd> on a Mac), or right-click the page and choose
**Paste**. It goes where the cursor is, among the text. You can paste:

- a **screenshot**, or a picture copied from another program. It's kept as a PNG;
- **PNG, GIF and JPEG files** copied in the file manager, several at once if you
  like. Each is kept exactly as it is. An animated GIF plays, and a photo your
  phone stored sideways is shown the right way up.

A picture wider than the page is shown smaller, to fit. Its file isn't changed.

To take a picture off the page, right-click it and choose **Remove picture…**,
or delete it as you would a letter. DScribbler asks first, whichever way you do
it. <kbd>Ctrl</kbd>+<kbd>Z</kbd> puts it back. Click a picture to select it, to
cut or copy it: it can be pasted on another page, or in another program.

When the clipboard has both text and a picture, as it does after copying cells
from a spreadsheet, the text is pasted.

### Searching

Type in **Search**: the pages found take the place of the section's pages, each
with its notebook, its section and the words around the match. A page is found
when its title and text between them have every word you typed, in any order
and in capitals or not. Choose one to open it. Clear the search, or press
<kbd>Esc</kbd> in it, to see the section's pages again.

### Where the notes are

They're text files on this computer, in `.dframework/dscribbler/notebooks/` in
your home folder: a folder for each notebook, a folder in it for each section,
and a file for each page, with the title on the first line. Any text editor can
read them, and copying the folder is a backup. A picture is a file of its own
beside its page's, such as `20261227-101500-002-picture-1.png`, and the page's
text has `[picture: 20261227-101500-002-picture-1.png]` where it goes. A
picture you remove keeps its file until DScribbler closes. Deleting a page
deletes its pictures too. Close DScribbler before you
change them with something else.

The Swing, JavaFX and web versions share the same notes, so only one DScribbler
can be open at a time. A second says so, and closes.

### In a browser

**App Decks › DScribbler › Open in browser**, in either Master Studio, opens
DScribbler in your browser: the same screen, with the same notes. To run it from
the repository:

1. Build the browser version once: `npm ci`, then `npm run build`, in `web/`.
2. In the top folder: `./gradlew :dframework-dscribbler-web:run --args="--open"`.

It works as the desktop does, pictures included, with these differences:

- **Light or dark** is the **Dark** switch at the top, which the browser
  remembers, in place of the desktop's **Theme** menu.
- **Close one before you open the other.** While DScribbler is open on the
  desktop, the browser says so and has a **Try again** button. The browser lets
  go of the notes when you close its last DScribbler tab, or up to three minutes
  later if the browser crashed.
- **Two tabs are fine.** If a page was changed in one, the other won't save over
  it: it says so, and keeps what you typed on the screen for you to copy.
- **To remove a picture,** click it and choose **Remove picture…**, or delete it
  as you would a letter. The right-click menu is the browser's own; its
  **Paste** puts in a picture too.
- **Browsers hand over a copied picture in their own way.** Copying a picture
  from a web page usually gives a still PNG, even of an animated GIF. Copy the
  GIF's file in the file manager to keep it moving.

**It's for this computer only**, unless you start its server for other computers. Then there's always
[a login](#a-login-for-dscribbler).

**On a cloud host**, you open a link and log in, with nothing to install. [docs/HOSTING.md](HOSTING.md) says how, with
Railway and AWS step by step. Your notes are then kept on the server, not on your computer, so back them up there. Only
the owner can log in, and Export isn't offered.

**Help › About DScribbler** says it's built by Image 7 Synthetics, with their
logo.

### A login for DScribbler

DScribbler opens without a login. If you share a computer, you can have it ask for one: choose **Login** in the
Outlook bar's **Admin** group, or **File › Login…** in Swing and JavaFX. Type a user name and a password, at least
8 characters, twice, and press **Turn on**. That makes you **the owner**.

- **Swing, JavaFX and the browser all follow it**, with the same user names and passwords.
- **Nothing is lost** when it's turned on or off. Your notes stay where they are.
- **Only the owner can turn it off**, with **Turn off** in the same window.
- **To log out or change your password**, choose **Login** again.
- **After five wrong passwords it makes you wait**, for longer each time.
- **Only the owner can log in**, as the notes belong to one person.
- **If you've forgotten the owner's password**, close DScribbler and delete `.dframework/dscribbler/login.json` in your
  home folder. It opens without a login again, and what you've made stays.

**A login doesn't encrypt the files on this computer.** It stops someone opening DScribbler as you. Someone who can
read your files can still read them without DScribbler. Passwords are kept only as hashes.

**When other computers can connect, there's always a login**, whatever you chose above, and it can't be turned off.
The browser version answers only this computer unless its server is started with `--network`. The first time, give
it the owner's password in the settings, as nobody can choose one from another computer: it won't start without one.

```bash
export DFRAMEWORK_OWNER_NAME=dana
read -rs DFRAMEWORK_OWNER_PASSWORD && export DFRAMEWORK_OWNER_PASSWORD   # type it, then press Enter
./run.sh --network      # in an exported web zip
```

`DFRAMEWORK_OWNER_PASSWORD_FILE` names a file with the password in it, instead. What's typed crosses the network as it
is, so put a web server that does HTTPS in front, on the same computer, and start DScribbler with `--proxy` in place of
`--network`: then only that web server can reach it.

### Exporting DScribbler

**Export DScribbler**, in the Outlook bar's **Admin** group, makes a copy for someone else: one zip that runs without
Master Studio, Gradle or this repository. In Swing and JavaFX it's **File › Export DScribbler…** too.
It has the same window, and the same three kinds of zip, as [DPaint's](#exporting-dpaint): a web zip, a
desktop zip with Java included, and a smaller desktop zip that needs Java 21.

None of your notes or pictures go in, nor your login: the copy starts with one blank page. In a browser it downloads the web zip, and
the desktop kinds are made by the desktop versions.

### What it doesn't do yet

It has no drawings, no mail or calendar link, and keeps notes
on this computer only. Search doesn't look inside pictures, and a picture can't
be resized or dragged with the mouse. DScribbler is an
App Deck, so more Cartridges can join it: `--args="--applet my-deck.json"`
starts it with an App Deck file of your own.

---

## 45. DVisualiser

**DVisualiser** draws graphs. On its **Equations** screen, type several equations,
one under another, and they're all drawn on one graph, each in its own colour. On
its [**Fourier** screen](#sine-waves-added-together-fourier), add sine waves together
and see them make other shapes. It's a standalone App
Deck, in Swing, in JavaFX and [in a browser](#dvisualiser-in-a-browser), with the same
screens and the same graphs:

```bash
./gradlew :dframework-dvisualiser:run       # Swing
./gradlew :dframework-dvisualiser-fx:run    # JavaFX
```

Or, from Master Studio: **App Decks › DVisualiser › Open DVisualiser**. It opens
in its own window, and stays open if Master Studio closes.

### Help in DVisualiser

Press <kbd>F1</kbd> or **Help**, choose **DVisualiser Help** in the Outlook bar's **Admin** group, or choose
**Help › DVisualiser Help** in Swing and JavaFX. It says in a few lines how to do each thing, with equations to try.
**More in the User Guide**, under each topic, goes to the same subject in this chapter, which comes with DVisualiser. It
all works without the internet, and your equations stay as they are. <kbd>Esc</kbd> closes it.

### Equations

It starts with `y = x^2`. The graph is drawn again as you type.

| To | Do this |
|---|---|
| Add an equation | The **+** beside *Equations*, or <kbd>Enter</kbd> in an equation |
| Change one | Type in its box |
| Hide one, or show it again | The tick beside it |
| Remove one | The bin beside it |

Each equation is given a colour of its own, shown beside its box. The legend above the graph has each equation beside its colour. If an equation
can't be read, the reason is under it in red, and the others are still drawn.

Each equation is y in terms of x. Write it the way you usually would:

| Write | For |
|---|---|
| `x^2` or `x²` | A power |
| `2x`, `ax`, `2(x + 1)` | A missing multiply sign: `2*x`, `a*x`, `2*(x + 1)` |
| `+ - * /` and brackets | The usual sums. Brackets can be `( )`, `[ ]` or `{ }` |
| `sin(x)`, `cos(x)`, `tan(x)` | In radians, so `sin(x)` repeats every 2π. `sin 2x` is `sin(2x)`, and `sin^2 x` is `sin(x)` squared |
| `sqrt(x)` or `√x` | A square root |
| `abs(x)` | The value without its minus sign |
| `pi` or `π` | 3.14159… |

The `y =` can be left out, and capital letters are the same as small ones. A
missing multiply sign counts as a written one, from left to right, so `1/2x` is
half of x. Write `1/(2x)` for one over 2x.

### Letters

Any other letter, such as the a, b and c in `y = a*x^2 + b*x + c`, gets a box
under *Values*. It starts at 1. Type another number, or something that comes to
one, such as `-1/2` or `pi/4`, and the graph is drawn again. A letter has the
same value in every equation that uses it.

`e` is a letter like any other: for 2.718…, type that in its box.

### The ranges of x and y

Leave **From** and **to** empty for a range that shows the curves: where they
cross the x axis, turn, start and stop. The range of y is chosen to fit them.
Where a curve shoots off, as `1/x` does by zero, the graph stops short of its
highest values, so that the rest isn't squashed flat.

Or type both ends, such as `-2pi` and `2pi`. If only one is typed, or the first
isn't less than the second, DVisualiser says so and goes on choosing.

The arrows beside each box, or <kbd>↑</kbd> and <kbd>↓</kbd> in it, move that end
to the next round number, and the graph is drawn again. In an empty box they
start from what's on the graph. To have the range chosen again, empty both.

Set y when a curve grows fast. With x from -100 to 100, `y = x^3` reaches a
million, and any other curve looks flat beside it. Set y from -50 to 50 and only that
part is drawn: a curve that goes above or below is cut off at the edge.

### Saving your equations

In Swing and JavaFX, the **File** menu keeps a set of equations in a file:

| To | Do this |
|---|---|
| Start again with an empty one | **New**, or <kbd>Ctrl</kbd>+<kbd>N</kbd> |
| Open a set you saved | **Open**, or <kbd>Ctrl</kbd>+<kbd>O</kbd> |
| Save it | **Save**, or <kbd>Ctrl</kbd>+<kbd>S</kbd>. The first time, it asks where |
| Save it under another name | **Save As**, or <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>S</kbd> |

On a Mac, use <kbd>Cmd</kbd> for <kbd>Ctrl</kbd>.

The file's name ends in `.dvis`. It keeps the equations, their colours, which
are hidden, the values of their letters, and the ranges as you typed them. Swing
and JavaFX open each other's files.

The top of the window has the file's name, and says when it's not saved. If you
close DVisualiser, or choose New or Open, with changes that aren't saved, it asks
first. The **Fourier** screen isn't part of the file.

### Sine waves added together: Fourier

Joseph Fourier's idea was that any wave that repeats, even one with corners, is
made of plain sine waves added together. Choose **Fourier** on the bar at the left to watch
it happen.

| To | Do this |
|---|---|
| Choose what to make | **Shape**: a square wave, a sawtooth wave or a triangle wave |
| Choose how many sine waves to add, from 1 to 50 | The slider, or the number beside it |
| Watch them added one at a time | **Play**, then **Stop**. After the 50th, **Play** starts again from the first |
| See the sum on its own | Untick **Show each sine wave** and **Show the shape they're making** |

The thick curve is the sum. The thin ones are the sine waves in it, and the
legend names the first six. **The sum** writes it out, such as
`y = 4/π (sin x + sin 3x / 3 + sin 5x / 5)`, and **What to notice** says what's
special about that shape. For a square wave, it's the spike beside each jump: more
waves make it thinner, but never shorter.

### DVisualiser in a browser

**App Decks › DVisualiser › Open in browser**, in either Master Studio, opens
DVisualiser in your browser: the same screens and the same graphs. To run it from
the repository instead, build the page first:

```bash
(cd web && npm ci && npm run build)
./gradlew :dframework-dvisualiser-web:run --args="--open"
```

- **This computer only.** Its small server, at <http://localhost:8400/>, works
  the graphs out, and answers nobody else unless you [start it for them](#a-login-for-dvisualiser). If the page says it isn't answering,
  open it from Master Studio again.
- **The range boxes take plain numbers**, such as `-6.28`. Words such as `2pi`
  are for the desktop versions, and for the *Values* boxes in all three.
- **Dark** is the switch at the top. The browser remembers it.
- **It can go on a cloud host**, where people open a link and log in. [docs/HOSTING.md](HOSTING.md) says how, with
  Railway and AWS step by step. The server keeps nothing but the users: equations and graphs are in the page, and in the
  files you save to your own computer. Export isn't offered there.

**Help › About DVisualiser**, or **About DVisualiser** in a browser, says it's built by Image 7 Synthetics, with their
logo.

### A login for DVisualiser

DVisualiser opens without a login. If you share a computer, you can have it ask for one: choose **Login** in the
Outlook bar's **Admin** group, or **File › Login…** in Swing and JavaFX. Type a user name and a password, at least
8 characters, twice, and press **Turn on**. That makes you **the owner**.

- **Swing, JavaFX and the browser all follow it**, with the same user names and passwords.
- **Nothing is lost** when it's turned on or off. Your equations stay as they are.
- **Only the owner can turn it off**, with **Turn off** in the same window.
- **To log out or change your password**, choose **Login** again.
- **After five wrong passwords it makes you wait**, for longer each time.
- **The owner can add people**, turn them off and give them a new password. Someone who's turned off is out at once, and
  what they made is kept.
- **If you've forgotten the owner's password**, close DVisualiser and delete `.dframework/dvisualiser/login.json` in your
  home folder. It opens without a login again, and what you've made stays. Add the other people again.

**A login doesn't encrypt the files on this computer.** It stops someone opening DVisualiser as you. Someone who can
read your files can still read them without DVisualiser. Passwords are kept only as hashes.

**When other computers can connect, there's always a login**, whatever you chose above, and it can't be turned off.
The browser version answers only this computer unless its server is started with `--network`. The first time, give
it the owner's password in the settings, as nobody can choose one from another computer: it won't start without one.

```bash
export DFRAMEWORK_OWNER_NAME=dana
read -rs DFRAMEWORK_OWNER_PASSWORD && export DFRAMEWORK_OWNER_PASSWORD   # type it, then press Enter
./run.sh --network      # in an exported web zip
```

`DFRAMEWORK_OWNER_PASSWORD_FILE` names a file with the password in it, instead. What's typed crosses the network as it
is, so put a web server that does HTTPS in front, on the same computer, and start DVisualiser with `--proxy` in place of
`--network`: then only that web server can reach it.

### Exporting DVisualiser

**Export DVisualiser**, in the Outlook bar's **Admin** group, makes a copy for someone else: one zip that runs without
Master Studio, Gradle or this repository. In Swing and JavaFX it's **File › Export DVisualiser…** too.
It has the same window, and the same three kinds of zip, as [DPaint's](#exporting-dpaint): a web zip, a
desktop zip with Java included, and a smaller desktop zip that needs Java 21.

None of your equations go in, nor who can log in. In a browser it downloads the web zip, and the desktop kinds are made by the desktop versions.

### What it doesn't do yet

In a browser it doesn't save your equations: reloading the page clears them.
Histograms, bar charts and pie charts come later. DVisualiser is
an App Deck, so they can join it as more Cartridges:
`--args="--applet my-deck.json"` starts it with an App Deck file of your own.

---

## 46. DPaint

**DPaint** is a paint program. Open a picture or start a blank one, draw and write
on it, in layers if you like, change its colours, crop it, scale it and save it. An
animated GIF stays animated. It's a standalone App Deck, in Swing, in JavaFX
and [in a browser](#dpaint-in-a-browser), and all three paint in the same way:

```bash
./gradlew :dframework-dpaint:run       # Swing
./gradlew :dframework-dpaint-fx:run    # JavaFX
```

Or, from Master Studio: **App Decks › DPaint › Open DPaint**. It opens in its own
window, and stays open if Master Studio closes.

It starts with a blank picture, 800 pixels wide and 600 high. The line at the
bottom has the picture's name, whether it's saved, and its size.

### Help in DPaint

Press <kbd>F1</kbd> or **Help**, choose **DPaint Help** in the Outlook bar's **Admin** group, or choose
**Help › DPaint Help** in Swing and JavaFX. It says in a few lines what
each tool does and how to use it, and the rest of DPaint too. **More in the User Guide**, under each topic, goes to the
same subject in this chapter, which comes with DPaint. It all works without the internet, and you can go on painting
while it's open. <kbd>Esc</kbd> closes it.

### Opening and saving pictures

These are on the toolbar, and in Swing and JavaFX on the **File** menu too. There, **New**, **Open**,
**Save**, **Undo** and **Redo** are pictures without words: point at one to see its name.

| To | Do this |
|---|---|
| Start a blank picture | **New**, or <kbd>Ctrl</kbd>+<kbd>N</kbd>. Type its width and height. Tick **An animation, with frames** to [make an animation](#animated-gifs) |
| Open a PNG, JPEG, GIF or ORA | **Open**, or <kbd>Ctrl</kbd>+<kbd>O</kbd>. Or drop the file on the window |
| Open one of the latest files | **File › Open Recent**, in Swing and JavaFX |
| Save it | **Save**, or <kbd>Ctrl</kbd>+<kbd>S</kbd>. The first time, it asks where |
| Save it under another name, or as another kind | **Save as**, or <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>S</kbd>. Choose PNG, JPEG, GIF or ORA |

On a Mac, use <kbd>Cmd</kbd> for <kbd>Ctrl</kbd>.

| Kind | Best for | What it doesn't keep |
|---|---|---|
| **PNG** | Drawings and screenshots. It keeps every pixel as it is | Layers: they're saved as one. Animation: only the frame you see is saved |
| **JPEG** | Photos, as the file is smaller | The same, and a little detail each time it's saved. See-through parts are saved as white |
| **GIF** | [Animations](#animated-gifs) | Layers, and more than 256 colours in a frame |
| **ORA** (OpenRaster) | A picture with [layers](#layers) that you'll come back to. GIMP and Krita open it too | Animation |

- **When a file can't keep all of your picture**, DPaint saves what it can and says
  what was left out. The whole picture is still open, so you can save it as another kind.
- **If a file can't be opened**, DPaint says why, and the picture you had stays.
- **If the picture isn't saved**, DPaint asks before you open another, start a new
  one or close the window.
- **Open Recent** has the last ten files you opened or saved, the newest first. Swing and JavaFX
  share the list, and **Clear the List** empties it. Your files stay where they are.
- **If you drop several files at once**, only the first is opened.
- **The largest picture** is 10,000 pixels on a side and 50 million pixels in all.

### Drawing

Choose what to draw with on the left, then press and drag on the picture:

| Choose | To |
|---|---|
| **Pencil** | Draw freehand |
| **Soft brush** | Draw freehand, with [edges that fade](#soft-brush-and-spray) |
| **Spray** | Scatter dots of paint |
| **Eraser** | Rub out: back to white on the background, and to see-through on a layer you added |
| **Line** | Draw a straight line |
| **Arrow** | Draw an arrow, from its tail to its point |
| **Rectangle**, **Rounded**, **Ellipse** | Draw its outline, or tick **Filled in** for a solid one |
| **Fill** | Click an area of one colour to fill it with the chosen colour |
| **Picker** | Click the picture to [draw with a colour](#picking-a-colour) that's already there |
| **Text** | Click where the [words](#text) go |
| **Recolour** | Paint a [new colour](#recolouring) over an old one, keeping its light and shade |
| **Select** | Mark a rectangle, to [move or delete](#moving-a-part) it |
| **Lasso** | [Draw round something](#lasso-and-wand) to select it |
| **Wand** | Click a colour to [select the area of it](#lasso-and-wand) |
| **Crop** | Mark the part to keep |
| **Gradient** | Fill with a [blend of two colours](#gradient) |

**Rounded** is a rectangle with rounded corners. An arrow's head grows with its thickness.

**Thickness** is for everything you draw with, from 1 to 100 pixels.
The chosen colour is shown under **Colour**. Click one of the 24 below it, or choose
any other: **Other…** in Swing, or the colour itself in JavaFX and the browser.

<kbd>Esc</kbd> stops a line or shape while you're still drawing it.

### Soft brush and spray

The **Soft brush** is solid in the middle and fades to nothing at its edges, so make it thicker than you
would a pencil. The **Spray** scatters dots about four times as wide as its thickness. Go over a place again
for more of them.

Both have a **Strength**. 100% is solid paint, and less is more see-through, down to a faint 5%.
One stroke is even, however often it crosses itself, and another stroke adds to it.

### Gradient

Press **Gradient** for a blend of two colours. It starts from the chosen colour, and you can change both.
It goes **Across**, from left to right, or **Down**, from top to bottom. It fills one of these:

- **The whole picture**: a new layer on top of the others, so what's below is still there. Move it down,
  or make it fainter, in the [list of layers](#layers).
- **This layer**: the layer you're on, from edge to edge.
- **The selected part**: what you've marked with **Select**, **Lasso** or **Wand**.

### Picking a colour

Choose **Picker** and click a colour in the picture. It becomes the chosen colour: it's shown under
**Colour**, and the line at the bottom has its number, such as `#C62828`. Drag, and it follows the
pointer. It takes the colour you see, whichever layer that's on.

### Text

Choose **Text** and click the picture where the words should go. Type them, on as many
lines as you like, and choose their font, their size in pixels, **Bold** and **Italic**. **Outline** draws
a line round each letter, as thick as you say and in its own colour. 0 is no outline. They're
written in the chosen colour, and the picture shows them as you type. Until you do something else you can drag them into place, or press
<kbd>Delete</kbd> to take them away. After that they're part of the picture, and can't be
typed over. To keep them separate, [add a layer](#layers) for them first.

### Moving a part

Choose **Select** and drag a rectangle round the part. Then drag inside it to move it, as often as
you like, or press <kbd>Delete</kbd> to clear it. White is left behind on the background,
and nothing on a layer you added. Click outside it, or press <kbd>Esc</kbd>, when you're done.
**Crop to it** works on a selected part too.

### Lasso and wand

**Lasso** and **Wand** select a part that isn't a rectangle. You can do the same with it: move, delete,
copy, cut, rotate, flip, filter or fill it. Only what's inside the dashed line changes.

- **Lasso**: press, and draw round it. Let go, and the line joins up with its start.
- **Wand**: click a colour, and the area of that colour is selected, as far as it goes without a break.
  **Tolerance** is how different a colour can be and still count, from 0% for exactly that colour to 100%
  for all of them. To try another tolerance, change it and click again. It looks only at the layer you're on.
- **Crop to it** keeps the rectangle that just holds the part, as every picture is a rectangle.

### Copy, cut and paste

| To | Do this |
|---|---|
| Copy the selected part | **Edit › Copy**, or <kbd>Ctrl</kbd>+<kbd>C</kbd> |
| Copy it and take it away | **Edit › Cut**, or <kbd>Ctrl</kbd>+<kbd>X</kbd> |
| Paste a screenshot or a picture | **Edit › Paste**, or <kbd>Ctrl</kbd>+<kbd>V</kbd> |

- **If nothing is selected**, Copy and Cut take the whole of the layer you're on. Cut empties the layer,
  and leaves it in the list.
- **What you paste is a new layer**, in the middle of what you see. Drag it into place straight away.
- **It can come from another program**, or be a picture file you copied in the file manager. What you
  copy in DPaint can be pasted into other programs too.
- **If it's larger than your picture**, DPaint asks: **Make It Larger** gives the picture more room, and
  **Keep Its Size** doesn't. Then drag what you pasted to choose which part of it shows.
- **An animated GIF** is pasted as its first frame. Open it instead to keep them all.

In Swing and JavaFX, these are on the picture's right-click menu too.

### Rotate and flip

**Turn** has **Rotate Left**, **Rotate Right**, **Turn by 180°**, **Flip Left to Right** and
**Flip Top to Bottom**. Each is there for:

- **The Whole Picture**: every layer and every frame.
- **This Layer**: only the layer you're on, turned about the middle of what's on it. If it's then too
  wide or too high for the picture, what goes past the edge is cut off.
- **The Selected Part**: what you've marked with **Select**, **Lasso** or **Wand**. You can still drag it afterwards.

### Recolouring

**Recolour** changes a colour but keeps its light and shade, so a red car can be a blue one. Choose
the new colour, then paint over the old. With **Similar colours only** ticked, it changes only
what's like the colour where you started, so you needn't be careful at the edges. Black stays
black and white stays white, as they have no colour to change. For those, use **Fill**.

### Filters

**Effects › Filters, Blur and Pixelate…** has a slider for each filter. The picture shows how it looks as you
move them. **OK** keeps it, and **Cancel** puts it back. They change the layer you're on, or only the part
you've selected, with **Select**, **Lasso** or **Wand**.

| Filter | What it does |
|---|---|
| **Brightness**, **Contrast** | Make it lighter or darker, and the difference stronger or weaker |
| **Colour** | From black and white, all the way down, to vivid |
| **Blur**, **Sharpen** | Soften it, or make its edges crisper |
| **Pixelate** | Turns it into blocks of one colour each, as many pixels wide as the number |
| **Sepia** | Brown, like an old photo |

### Hiding a name or a face

1. Select it, a little past its edges.
2. Choose **Effects › Filters, Blur and Pixelate…**
3. Move **Pixelate** or **Blur** until you can't make it out, and press **OK**.

- **For a password or an account number**, cover it with a filled rectangle instead. Letters that are only blurred
  or pixelated can sometimes be worked out.
- **It changes only the layer you're on.** If the name is on another layer, do it there. In an animation, keep
  **Every frame** ticked, and check that what you're hiding doesn't move out of the part you selected.
- **Share a PNG, a JPEG or a GIF.** An ORA file keeps every layer, even hidden ones.

### Drop shadow

**Effects › Drop Shadow…** puts a shadow below something, as if it stood a little above the picture. The
picture shows it as you choose how far **Across** and **Down** it falls, its **Softness**, its **Strength** and its
colour. Less than 0 is to the left, or up.

- **Words**: use it straight after writing them, while they still have the dashed line round them.
- **A part**: select it first. Its shadow is the shape of the part, so a lasso or the wand can follow an edge.
- **A layer**: with nothing selected, everything on the layer you're on has a shadow. The layer needs
  see-through parts for it to show, so it isn't for the background.

A selected part and its shadow move as one until you do something else.

### Layers

Layers are like clear sheets, one on top of another. Draw on one, and the others stay as they are.
They're listed on the right, the top one first. The **Layers** button hides the list and shows it again.

| To | Do this |
|---|---|
| Draw on a layer | Click its name |
| Hide it, or show it | Untick it, or tick it. A hidden layer can't be drawn on |
| Rename it | Double-click its name |
| Make it fainter | Move **Opacity** |
| Add an empty one, or a copy of this one | **Add**, or **Copy** |
| Change which is on top | **Up**, or **Down** |
| Make it one with the layer below | **Merge** |
| Take it away | **Delete** |

A picture can have up to 50 layers, or fewer if it's very large. To keep them for another
day, save it as an **ORA** file.

### Animated GIFs

Open an animated GIF, or make your own: press **New** and tick **An animation, with frames**, or press
**Frames** and add a frame to the picture you have. The frames' bar is below the picture, and the
**Frames** button hides it and shows it again.

| To | Do this |
|---|---|
| Play it, or stop it | **Play**, or **Stop** |
| Go from frame to frame | **◀**, **▶** or the slider |
| Add an empty frame after this one | **Add** |
| Add a copy of this frame after it, to change a little | **Copy** |
| Change this frame's place in the order | **Earlier**, or **Later** |
| Take this frame away | **Delete**. The only frame can't be deleted, and DPaint says so |
| Set the speed, and how often it repeats | **Speed…** |

**Speed…** has how long this frame is shown, in seconds. Tick **Show every frame for this long** to give
them all the same time. The speed of the whole animation is a percentage of what it is now: 200
is twice as fast, and 50 is half as fast. It repeats for ever, or as many times as you say after the
first. With 0, it plays once. **Play** repeats it that often too, then stops.

- **Drawing** changes only the frame you see.
- **To put something on every frame**, such as a title, **Add** a layer and draw on that. It's
  there in all of them, and in the frames you add later.
- **When you add the first frame to a still picture**, the layer you're on starts to change from frame to
  frame. The other layers stay in every frame.
- **Filters**, and a layer's shadow, ask whether you mean every frame or only this one. **Crop** and **Scale** always
  change them all.
- **Save it as a GIF** and it keeps its speed and how often it repeats. The layers are saved as one.
  No kind of file keeps both layers and animation, so do the layers last.
- **An animation with only one frame** opens again as a still picture, as a GIF can't tell them apart.

### Undo and redo

**Undo** (<kbd>Ctrl</kbd>+<kbd>Z</kbd>) takes back the last change, and the one before
that, including a crop or a change of size. **Redo** (<kbd>Ctrl</kbd>+<kbd>Y</kbd>)
makes it again. A very long history lets go of its oldest changes, to save memory.
Opening or starting another picture clears it.

### Cropping

Choose **Crop** and drag a rectangle over the part to keep. The rest goes darker,
and the line at the bottom has the marked part's size. Then press **Crop to it**, or
<kbd>Enter</kbd>. Drag again to mark another part, or press <kbd>Esc</kbd> to unmark it.

### Scaling

**Scale** changes the picture's width and height. Type them as **Pixels** or as a
**Percentage** of what they are now. With **Keep the proportions** ticked, changing one
changes the other to match. Untick it to stretch or squash the picture.

### Zooming

**−**, **+** and **Fit**, at the bottom right, change how large the picture is
shown, from 5% to 3200%. The picture itself doesn't change. The number between them
goes back to 100%. <kbd>Ctrl</kbd> and the mouse wheel zoom towards the pointer. In
Swing and JavaFX so do <kbd>Ctrl</kbd>+<kbd>+</kbd>, <kbd>Ctrl</kbd>+<kbd>−</kbd> and
<kbd>Ctrl</kbd>+<kbd>0</kbd>, from the middle.

### DPaint in a browser

**App Decks › DPaint › Open in browser**, in either Master Studio, opens DPaint in
your browser. To run it from the repository instead, build the page first:

```bash
(cd web && npm ci && npm run build)
./gradlew :dframework-dpaint-web:run --args="--open"
```

- **Your picture stays on this computer.** Its small server, at
  <http://localhost:8500/>, runs on this computer, answers nobody else unless you [start it for them](#a-login-for-dpaint), and
  keeps the picture in memory while the page is open. Nothing is sent anywhere else.
- **Open and Save use the browser's own file windows.** Chrome and Edge can
  save back to the file you opened, and ask you first. **Save as** asks for a name and a kind there before you choose where. Brave, Firefox and Safari save to
  your downloads folder.
- **Reloading or closing the page loses what isn't saved.** The browser asks first.
- **Each page has a picture of its own**, up to eight at once.
- **There's no <kbd>Ctrl</kbd>+<kbd>N</kbd>**, as browsers keep it for a new window. Press **New**.
- **<kbd>Ctrl</kbd>+<kbd>V</kbd> always pastes.** **Edit › Paste** has to ask the browser, which may ask
  you. If the browser refuses, DPaint says so: open the picture as a file, or drop it on the page.
- **There's no Open Recent.** A web page isn't told where your files are, so it can't open one again
  by itself.
- **Dark** is the switch at the top. The browser remembers it.
- **It can go on a cloud host**, where people open a link and log in. [docs/HOSTING.md](HOSTING.md) says how, with
  Railway and AWS step by step. Your picture is then sent to that server, which has it only in memory. **A restart, an
  update or a long time away loses what isn't saved**, so save often: Save puts it on your own computer. Export isn't
  offered there.

**Help › About DPaint**, or **About DPaint** in a browser or in the Outlook bar's **Admin** group, says it's built by Image 7
Synthetics, with their logo.

### A login for DPaint

DPaint opens without a login. If you share a computer, you can have it ask for one: choose **Login** in the
Outlook bar's **Admin** group, or **File › Login…** in Swing and JavaFX. Type a user name and a password, at least
8 characters, twice, and press **Turn on**. That makes you **the owner**.

- **Swing, JavaFX and the browser all follow it**, with the same user names and passwords.
- **Nothing is lost** when it's turned on or off. Your pictures and **Open Recent** stay as they are.
- **Only the owner can turn it off**, with **Turn off** in the same window.
- **To log out or change your password**, choose **Login** again.
- **After five wrong passwords it makes you wait**, for longer each time.
- **The owner can add people**, turn them off and give them a new password. Someone who's turned off is out at once, and
  what they made is kept.
- **Each person has their own pictures.** In a browser, nobody can reach a picture someone else has open. On the desktop, each
  has their own **Open Recent** and, for everyone but the owner, a folder of their own in `.dframework/dpaint/people/`. DPaint
  won't open or save in anyone else's.
- **If you've forgotten the owner's password**, close DPaint and delete `.dframework/dpaint/login.json` in your
  home folder. It opens without a login again, and what you've made stays. Add the other people again: their
  pictures are still in `.dframework/dpaint/people/`.

**A login doesn't encrypt the files on this computer.** It stops someone opening DPaint as you. Someone who can
read your files can still read them without DPaint. Passwords are kept only as hashes.

**When other computers can connect, there's always a login**, whatever you chose above, and it can't be turned off.
The browser version answers only this computer unless its server is started with `--network`. The first time, give
it the owner's password in the settings, as nobody can choose one from another computer: it won't start without one.

```bash
export DFRAMEWORK_OWNER_NAME=dana
read -rs DFRAMEWORK_OWNER_PASSWORD && export DFRAMEWORK_OWNER_PASSWORD   # type it, then press Enter
./run.sh --network      # in an exported web zip
```

`DFRAMEWORK_OWNER_PASSWORD_FILE` names a file with the password in it, instead. What's typed crosses the network as it
is, so put a web server that does HTTPS in front, on the same computer, and start DPaint with `--proxy` in place of
`--network`: then only that web server can reach it.

### Exporting DPaint

DPaint can make a copy of itself for someone else: one zip that runs without Master
Studio, Gradle or this repository. Choose **File › Export DPaint…**, or **Export DPaint** in the
Outlook bar's **Admin** group.

| Kind | What it is | The other computer needs |
|---|---|---|
| **Condensed Web Zip** | DPaint in the browser, with its small server | Java 21 or newer |
| **Self-Contained Native Zip** | DPaint on the desktop, with Java 21 included | Nothing. It's for the kind of system it was made on only |
| **Condensed Desktop Zip** | DPaint on the desktop | Java 21 or newer |

1. **Choose the kind.** One that can't be made here is turned off, and says why. The native kind needs a
   full JDK 21, and the web kind needs the browser version to be built.
2. **Choose where to save it.** Type it, or press **Browse…**.
3. **Press Export.** It shows each step, asks before it replaces a file, and offers **Open folder** at the end.

- **DPaint for Swing exports the Swing version, and DPaint for JavaFX the JavaFX one.** Either JavaFX desktop zip
  runs only on the kind of system it was made on. The Swing Condensed Desktop Zip runs on Windows, Linux and macOS.
- **In a browser**, Export DPaint downloads the web zip. The desktop kinds are made by the desktop versions.
- **None of your pictures, recent files, settings, keys, users or passwords go in a zip.** The copy opens without a login.
- **Master Studio can export DPaint too**, with **Export…** on DPaint's screen in the App Decks group.
- **`README.txt`, in each zip, is a short how-to** in numbered steps, for someone who has never used Java: how to
  get it, what to run on their system, how to stop it, and what to do if it doesn't start. `CONTENTS.txt` lists what went in.
- **`run.sh` and `run.bat`** say plainly if Java is missing or too old, and wait so that it can be read.
- **The web copy uses port 8500.** If DPaint is already running there, it opens that one. If another program has the
  port, it uses a free one and says which. `run.sh --port 8700` chooses one.
- **They aren't signed**, so Windows and macOS may warn the first time someone starts the native kind. Its
  `README.txt` says what to do.

### What DPaint doesn't do yet

A part can be
turned only by quarter turns, and words can't be typed over once they're part of the picture. DPaint is an App Deck, so more Cartridges can join it:
`--args="--applet my-deck.json"` starts it with an App Deck file of your own.

---

## 47. Office

**Office** is a small office suite, as a standalone App Deck. It's being built in stages. For now it has two
programs: **DVerba**, a word processor, and **DNumeri**, a spreadsheet. Both run in Swing, in JavaFX and in a browser, and work the same in all three.
The File menu, and in a browser the buttons at the top, are for whichever one is on the screen.

Open it from Master Studio: **App Decks › Office › Open Office**, or **Open in browser**. Or start it by itself:

```bash
# Linux and macOS
./gradlew :dframework-office:run       # Swing
./gradlew :dframework-office-fx:run    # JavaFX
./gradlew :dframework-office-web:run --args="--open"   # in your browser

# Windows
gradlew.bat :dframework-office:run
gradlew.bat :dframework-office-fx:run
gradlew.bat :dframework-office-web:run --args="--open"
```

The browser version needs its page built once, in the `web` folder: `npm ci`, then `npm run build`. It's at
http://localhost:8600, for this computer only. <kbd>F1</kbd> opens the help in all three.

### DVerba

Click on the page and type. The page looks as it will print, and it stays white in a dark theme.

#### Files

- **New**, **Open**, **Save**, **Save As** and **Print** are along the top, and in the File menu on the desktop, which has **Open Recent** too.
  Drop a file on the window to open it. Each document has a tab, and a dot before its name means it isn't saved. DVerba asks before it closes one.
- **Two kinds of file.** Rich text (`.rtf`) keeps everything here, and other word processors open it. Plain text
  (`.txt`) keeps only the words, so DVerba says what would be lost and asks first.
- **In a browser**, a document goes only to the server on this computer. **Save** writes over the file you opened if your browser
  can, and downloads it if not. The server has your documents in its memory only, so save before you stop it.

#### PDF, printing and the page

- **Save as PDF** puts the fonts inside, so it looks the same everywhere. In a browser, **Print** opens that PDF to print.
- **Page Setup…** has the paper and the margins.

#### Formatting

The second row has the style (normal text and headings 1 to 3), font, size, bold, italic, underline, strikethrough,
colours, alignment, line spacing, lists and indents. A size can be typed, such as 10.5.

#### Pictures, links and pasting

- **Pictures.** Insert one, paste it, or drop it on the page. Click it and drag a corner to resize it. It keeps its shape.
- **Links** go to a web page or an email address, and nowhere else.
- **Pasting** keeps the formatting that DVerba has. <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>V</kbd> pastes only the words.

#### Keys

| Keys (<kbd>Cmd</kbd> on a Mac) | What they do |
|---|---|
| <kbd>Ctrl</kbd>+<kbd>B</kbd>, <kbd>I</kbd>, <kbd>U</kbd> | Bold, italic, underline |
| <kbd>Ctrl</kbd>+<kbd>L</kbd>, <kbd>E</kbd>, <kbd>R</kbd>, <kbd>J</kbd> | Left, centre, right, justified |
| <kbd>Ctrl</kbd>+<kbd>Alt</kbd>+<kbd>0</kbd> to <kbd>3</kbd> | Normal text, and headings 1 to 3 |
| <kbd>Ctrl</kbd>+<kbd>K</kbd> | A link |
| <kbd>Ctrl</kbd>+<kbd>F</kbd>, <kbd>F3</kbd> | Find and replace, find the next one |
| <kbd>Ctrl</kbd>+<kbd>=</kbd>, <kbd>-</kbd>, <kbd>0</kbd> | Larger, smaller, as large as fits |
| <kbd>Ctrl</kbd>+<kbd>Tab</kbd> | The next document |
| <kbd>Shift</kbd>+<kbd>Enter</kbd> | A new line in the same paragraph |

A browser keeps a few keys for itself, such as <kbd>Ctrl</kbd>+<kbd>N</kbd> and <kbd>Ctrl</kbd>+<kbd>Tab</kbd>. Use the buttons and the tabs for those.

#### If something isn't as you expect

- **"There isn't room for that."** A file can be up to 256 MB, and pictures take twice their size in rich
  text: about 30 photos from a phone. Make some smaller, or take some out.
- **"Damaged picture"** is in the place of a picture whose file was cut short. The rest of the document isn't affected.
- **A file had something DVerba can't keep**, such as a table. It says so when it opens, and asks before it saves over that file.
- Arabic, Hebrew and Hindi aren't set out properly yet, and it can't open Word documents (`.docx`) yet.

### DNumeri

Click a cell and type. <kbd>Enter</kbd> goes down, and <kbd>Tab</kbd> goes across. To change part of what's in a cell, double-click it, press <kbd>F2</kbd>, or use
the bar above the cells. <kbd>Esc</kbd> leaves it as it was. The box beside that bar says which cell it is: type another, such as `B7` or `B7:C9`, to go there.

#### Formulas

- A formula starts with `=`, such as `=B2*C2` or `=SUM(B2:B9)`. While you type one, click or drag over cells to put them in it. A cell on another sheet is `Budget!B2`.
- It has `+ - * / ^`, `&` to join text, `= <> < > <= >=` to compare, and brackets.
- `$` keeps a row or a column still when the formula is copied: `$B$2` always means B2.
- **Functions:** SUM, AVERAGE, MIN, MAX, COUNT, COUNTA, ROUND, ABS, IF, AND, OR, NOT, IFERROR, SUMIF, COUNTIF, VLOOKUP, CONCAT, LEFT, RIGHT, MID, LEN, UPPER, LOWER,
  TRIM, TODAY, NOW, DATE, YEAR, MONTH and DAY. Put a comma between what goes in them, and use a point in a decimal.
- **If a cell shows something like `#DIV/0!`**, select it. The bottom of the window says what's wrong, and where it began.
- `-2^2` is 4, as in Excel and LibreOffice.

#### Numbers and dates

- **You're asked, once, if something can be read in two ways:** whether 3/4/2026 is in April or March, or what the comma means in 1,234. DNumeri remembers the answer until it closes.
- 00123 stays as you typed it. To keep any other number as text, type `'` first, or choose **Text** in the box of formats.
- That box also has money, percents, dates and times. The two buttons beside it show fewer or more decimal places. The number itself doesn't change.
- `###` means the column is too narrow for a number. Double-click the line on the right of its letter to make it fit.
- With several cells selected, the bottom of the window has their sum, average and count.

#### Rows, columns and sheets

- Drag the line beside a column's letter, or below a row's number, to change its size.
- **Rows and Columns** inserts, deletes and fits them, and fills a formula down or right. Formulas are corrected for you.
- **Sort** puts rows in order, by up to three columns.
- **Freeze** keeps the rows above the cell, and the columns to its left, in sight. Press it again to let them go.
- **Sheets** are along the bottom. **+** adds one, a double click renames it, and a right click moves or deletes it.
- **Pasting** moves a formula's cells along with it. <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>V</kbd> pastes only the values. Cells can be pasted to and from other programs.

#### Workbooks and CSV files

- **OpenDocument** (`.ods`) keeps everything: every sheet, formula and format. LibreOffice opens these files. Excel should too, but that hasn't been tried yet.
- **CSV** (`.csv`) keeps one sheet's values. DNumeri says what would be lost, and asks first. When you open one, choose what's between the values and how to read
  them. The first rows show what you'd get.
- **Text in a CSV file that looks like a formula.** Another spreadsheet could run text that starts with `=`, `+`, `-` or `@`. DNumeri shows you which cells have some, and
  saves them as they are unless you ask for a `'` before each.
- **Save as PDF**, **Print** and **Page Setup…** are in the File menu. Page Setup can make every column fit on a page, and print the lines. It's kept until you close the
  workbook, not in the file. Frozen rows are printed once, not on every page.
- DNumeri can't open Excel files (`.xlsx`) yet. If a file has something it can't keep, such as a chart, it says so when it opens, and asks before it saves over that file.

**The same file can have a different total in LibreOffice.** `SUM` and `COUNT` leave out cells that are TRUE or FALSE here, as in Excel. LibreOffice counts TRUE as 1.

#### DNumeri's keys

| Keys (<kbd>Cmd</kbd> on a Mac) | What they do |
|---|---|
| <kbd>Ctrl</kbd> and an arrow | To the edge of what's filled in |
| <kbd>Shift</kbd> and any key that moves | Select |
| <kbd>Ctrl</kbd>+<kbd>Home</kbd>, <kbd>End</kbd> | The first cell, the last one that's filled in |
| <kbd>Ctrl</kbd>+<kbd>D</kbd>, <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>D</kbd> | Fill down, fill right |
| <kbd>Ctrl</kbd>+<kbd>Page Up</kbd>, <kbd>Page Down</kbd> | The sheet before, the one after |
| <kbd>Shift</kbd>+<kbd>F11</kbd> | A new sheet |
| <kbd>Ctrl</kbd>+<kbd>F</kbd>, <kbd>F3</kbd> | Find and replace, find the next one |
| <kbd>Ctrl</kbd>+<kbd>=</kbd>, <kbd>-</kbd>, <kbd>0</kbd> | Larger, smaller, as it was |

#### DNumeri in a browser

- **Opening and saving** use your own computer's files, even when Office runs on another one. In Chrome and Edge, **Save** saves over the file you opened, and **Save As** asks for a name and a kind before you choose where. Brave, Firefox and Safari
  download a copy each time.
- **Print** opens a PDF of the pages. Print it from there.
- **On a touch screen**, drag to scroll and tap to select a cell.
- **A workbook that isn't saved is lost if Office's server stops.** [Recovery copies](#if-office-stops-before-you-save) are only on the desktop so far. Closing the page asks first. Save often if Office is on a cloud host.
- The browser keeps <kbd>Ctrl</kbd>+<kbd>Page Up</kbd> and <kbd>Page Down</kbd> for its own tabs. Click the sheet's name.

### If Office stops before you save

If Office crashes, or the power goes, you get back what you had, less the last few seconds. This is for Office on the desktop, in Swing and JavaFX. **In a browser there are no
recovery copies yet**, so save often there.

While something isn't saved, Office keeps a **recovery copy** of it: two seconds after you stop typing, and at least every ten seconds while you go on. It never
writes to your own file. Documents and workbooks that you've never saved are covered too.

When Office next starts, it lists what it found, with when each copy was made and where the original is:

- **Open** shows it in a tab marked **(recovered)**. Your original stays as it was until you save. If the original has changed since, or has gone, Office says so, and suggests **Save As**.
- **Decide Later** leaves the copies where they are. **File › Recover Documents…** lists them again whenever you like.
- **Delete…** deletes one, and **Delete All…** all of them, after asking.

A copy goes once you save that work, or close it with **Don't Save**. Until then it stays, even after you've opened it, so a second crash loses nothing.
Work that's open in another running Office isn't listed, and can't be deleted from here.

**What doesn't come back:**

- The last few seconds. **Very large files can lose more**, because copying them takes longer: a workbook of a million cells is copied about every 15 seconds, and the largest files
  about once a minute.
- What you're still typing in a cell, until you press <kbd>Enter</kbd>.
- Undo. You can't undo what was done before the crash.

**Where the copies are.** In the folder `.dframework/office/recovery` in your home folder, or, if you log in to Office and aren't its owner, in a folder of your own beside it. On Linux and macOS, only your
own account on the computer can read them. **They aren't encrypted.** They never go in an export.

**Turning it off.** Take the tick from **Keep recovery copies of work that isn't saved**, in **File › Recover Documents…**. Office asks whether to delete the copies there are.

**If you see "Not protected"** at the bottom of the window, that work has no up-to-date copy. Rest the pointer on it to see why. Save your work, and then:

- **The disk is full, or Office can't write in the folder.** Office keeps trying, and the words go once it can.
- **The copies have reached their limit of 2 GB.** Work that already has a copy goes on being copied, but nothing new is. Office never deletes old copies by itself, so delete the ones you don't want.

A copy that's **damaged**, or is **from another version of Office**, is left as it is until you delete it. The list says which they are, though Office sometimes finds
damage only when you press **Open**. If you start Office again very quickly after a crash, a copy can take a few seconds to be listed.

### A login for Office

Office opens without a login. To have it ask for one, choose **Login** in the Outlook bar's **Admin** group, choose a user name and a
password, and press **Turn on**. Then each person has their own open documents and latest files. A login doesn't encrypt the files on the computer. When
other computers can connect, there's always a login: see [Using it from other computers](HOSTING.md).

### Exporting Office

**Export Office…**, in the File menu and the **Admin** group, makes Office into one zip that someone else can run. It has the same window
and the same three kinds as [DPaint's](#exporting-dpaint). None of your documents, latest files, settings or passwords go in it.

---

## 48. The Learning System: Sets and Numbers

The **Image 7 Learning System** is a series of lessons for someone starting from nothing: mathematics first, then physics and computer science. It has its own
group on the Outlook bar, **Learning System**. Each lesson is its own Cartridge, so you can mix them in an App Deck and export it. Each one says its subject and its
place, such as *Mathematics, lesson 1*, and lessons are listed in that order.

**Sets and Numbers** is the first. It has eight parts:

1. **What is a set?** Put fruit in a ring and take it out. It shows what a member is, that repeats and order don't matter, the empty set, and subsets.
2. **Venn diagrams.** Two rings, then three, with people who like tea, coffee and cake. It shows "both", "or", "but not" and "not", and what they're called.
3. **Counting to integers.** A walk along a line of numbers. 3 − 5 walks off the end, until there are zero and the negative numbers. It says that some books count zero as
   a natural number and some don't. Here they start at 1.
4. **Rational numbers.** Fractions as parts of a whole and as points on the line; the many names one point has; how there's always another number between any two; and why
   a fraction's decimal always stops or repeats. It shows why 0.999… is 1.
5. **Irrational and real.** The diagonal of a square swings down to the line and lands on √2. Then you hunt for a fraction that's exactly that, and the lesson shows why
   there isn't one. The rational and irrational numbers together are the real numbers.
6. **Algebraic numbers.** You build equations such as x² − x − 1 = 0, and see what solves them. Some numbers, such as π and e, never do: they're transcendental.
7. **Complex numbers.** A number i, with i × i = −1, turns the line into a plane. Multiplying by i is a quarter turn.
8. **How big is infinity?** There are as many even numbers as counting numbers, and as many fractions. But no list has every real number, and there's no largest infinity.

### Going through a part

- **Back** and **Next** go through the part's ideas in order. Each one sets up the picture it talks about, and then you can change it.
- **The picture** is for playing with. In part 1, drag a fruit in or out of the ring, or press it. In part 2, drag people to where they belong, and press any part of the
  picture to colour it. Press again to clear it. In part 3, drag either end of the walk, and choose which numbers there are with the buttons. In part 4, drag the point,
  change the top and the bottom with the buttons, or choose another view: **Map**, **Between** or **Decimal**. Parts 5 to 8 have views to choose from too.
- **Find one between**, in part 4, finds the number halfway between the two rings. Press it again and the line zooms in and finds another. The lesson stops after 40, but the
  numbers don't. **Start again** goes back to 1/3 and 1/2.
- **Hunt**, in part 5, shows the two fractions over the same bottom that are nearest to √2, one on each side, and by how much the best one misses. **Closer** goes to the next
  one that misses by only 1.
- **Equation**, in part 6, has buttons for the number in front of x², in front of x, and on its own. Drag the point to see what the left side comes to. Press a ring to put it exactly
  on a solution.
- **Point**, **Add** and **Multiply**, in part 7, are for dragging one complex number or two. **× i** and **× (−1)** turn the point.
- **Pairs**, **Fractions**, **Diagonal** and **Subsets**, in part 8, are for pressing: a pair, a fraction to see its place in the list, a digit to change it, or a place to put a
  member in a subset. **Another list** starts again with a different one.
- **The map**, from part 3 on, shows the sets of numbers, each inside the next: ℕ, the natural numbers, ℤ, the integers, and ℚ, the rational numbers. The number you've
  landed on is shown in the smallest set it belongs to. Press a set to read what's in it. In parts 5 to 7
  there are eight numbers to put on it: drag one to the smallest set it belongs to, or press the set and then **Put it there**. If it's wrong, the lesson says why. In part 8, press a set to
  see whether it can be listed.
- **Beside the picture**, the lesson says what you've made. In part 2, whatever you colour has a name: there are 16 ways to colour two rings, and 256 to colour three.
  It gives the simplest name, and there are often others that are just as right. **Two rings** and **Three rings** aren't shown during an exercise, which keeps the rings it
  starts with.
- **Reset** puts the part back to how it started.
- Each part **keeps its place** while the lesson is open. Nothing is kept once it's closed.
- **Same idea elsewhere** lists the ideas this lesson shares with others, and goes to any of them. See [chapter 49](#same-idea-elsewhere).

**With the keyboard**, press Tab until you reach the picture. In part 1, ← and → choose a fruit, and Space moves it in or out. In part 2, ← and → choose a person, ↑ and
↓ choose a part of the picture, Space moves the person there, and Enter colours it. In part 3, ← and → move where the walk lands, ↑ and ↓ move its start,
Space changes which numbers there are, and Enter goes round the map. In part 4, ← and → change the top, ↑ and ↓ the bottom, Space goes to the next view, and Enter goes
round the map. In **Between**, ← and → move a ring, ↑ and ↓ choose the other, and Enter finds one between.

In parts 5 to 8, Space always goes to the next view, and the line under the picture says what the other keys do. On the map in parts 5 to 7, ← and → choose a number, ↑ and ↓ a set, and Enter puts it there.

### Exercises

Each part has **Start**, **Stretch** and **Challenge**, with three exercises in each. Press the same button again for the next one. Do what it asks, in the picture or by
typing a number, and press **Check**. If it isn't right, the first time you get a hint, and the next time the answer and why, with what was wrong with yours if the
lesson knows. Nothing is locked, and nothing is scored. **Back** or **Next** goes back to the ideas.

Any right answer is accepted. If you colour the right parts, it doesn't matter what you'd have called them.

Type a number as `3`, `-3`, `3/4` or `0.75`. For a decimal that goes on for ever, type the part that repeats at least twice, such as `0.1818…`, or once in brackets, such as
`0.(18)`. Three full stops do for the `…`. Numbers are compared exactly, so 2/4 is as good as 1/2, and 0.999… is 1, but 0.33 isn't 1/3.

### Presenting it

The words and pictures are bigger than in the rest of DFramework, with thick lines, so they can be read in a recording. Everything is on one screen, and the picture
never moves or changes size. The rings have different kinds of line, and what's coloured is striped, so nothing depends on colour. **Reset** gets a part ready again. In a narrow window, the parts that
aren't open show only their numbers.

The command palette has **Next Part of Sets and Numbers**, **Next Idea in Sets and Numbers**, **Reset This Part of Sets and Numbers** and **How Sets and Numbers Work**.

It comes for Swing (`dframework-sets`), JavaFX (`dframework-sets-fx`) and **DFramework Web**, and works live in a web App Deck. All three read the same words and
exercises. Its icon is `packages`, until it has a jewel of its own.

```java
// The engine, without a user interface.
int coloured = Venn.read("A′ ∩ B′", 2);                  // what an expression colours, with two rings
System.out.println(Venn.name(coloured, 2).text());         // "(A ∪ B)′", the simplest name for the same thing
LessonBoard board = Board.all().get(1);                    // part 2
board.next();                                              // its second idea
System.out.println(board.words().title());                 // "In both"
System.out.println(board.describe());                      // "A ∩ B Everyone who likes tea and coffee. ..."
boolean same = Fraction.read("0.999…").equals(Fraction.read("1"));   // true, exactly
```

---

## 49. The Learning System: Adding to Towers

**Adding to Towers** is *Mathematics, lesson 2*. Its one big idea is that each operation is the one before it, done again and again: adding is counting on, and multiplying
is adding the same number again and again. It has six parts.

1. **Adding.** Put two sets of people together and count them. Anyone in both sets is counted twice, so the lesson says who, and takes them away once. Then adding as steps
   along a line: the order doesn't matter, and adding 0 takes no steps. Then three numbers with brackets: the grouping doesn't matter either.
2. **Multiplying.** 3 × 4 is 3 rows of 4 dots. Turn the rectangle round and it's 4 rows of 3, with the same dots. Multiplying by 1 changes nothing, and multiplying by 0 always
   gives 0. Cut the rectangle in two and nothing is lost, so 3 × (4 + 2) = 3 × 4 + 3 × 2, which makes hard ones easy.
3. **Beyond counting.** You can't add something half a time, but the rectangle still works: 1/2 × 1/3 is part of a part. Then negative numbers: multiplying by −1 turns
   you round on the line, so turning round twice brings you back, and a negative times a negative is positive. A list of answers shows the same pattern.
4. **Powers.** Multiply by 2 again and again, and the dots double each time: 2³ is 8. Now the order matters, since 3² is 9. Put 2³ and 2² together and you have five 2s, so
   2³ × 2² = 2⁵. A list leads down to 2⁰ = 1. That isn't multiplying by 0, which always gives 0: it's not multiplying at all, so the 1 you start with is still there.
5. **Tetration.** Take powers again and again, and you have a tower. It's worked out from the top down. Three 3s make 7,625,597,484,987. Five 2s make a number with 19,729 digits,
   and the lesson shows every one. Six 2s are too many for anybody to write, but it's still an ordinary counting number.
6. **The ladder.** Adding, multiplying, powers and towers are steps of one ladder, where each step does the one below again and again. Donald Knuth's arrows name them all: 2 ↑ 3
   is 2³, 2 ↑↑ 3 is a tower, and there's always room for one more arrow.

It works like Sets and Numbers in [chapter 48](#48-the-learning-system-sets-and-numbers): **Back** and **Next** go through the ideas, each part has nine exercises at three
levels, each part keeps its place, **Reset** starts a part again, and everything works from the keyboard too. The line under the picture says what the keys do.

### The pictures

- **Sets**, in part 1: drag people into either ring, both or neither. **Next person** and **Move them** do the same without dragging.
- **Steps**: drag the end of either walk. **Both orders** shows the same two walks the other way round underneath.
- **Groups**: press a number to choose it, and **+ One** or **− One** to change it. **Move brackets** adds the other two first. The dots never move.
- **Rectangle**, in part 2: drag the corner. The total is shown building up, row by row. There's room for 7 rows of 7.
- **Cut it**: drag the cut along, or press **Move the cut**.
- **Part of a part**, in part 3: the thick outline is one whole. Drag the corner, or press any of the four numbers and change it. Each fraction can go up to 2, in up to 6 pieces.
- **Turning round**: drag the first step, and change how many there are with the buttons. The broken steps are before turning round.
- **Pattern**: one number multiplied by 3, 2, 1, 0, −1, −2 and −3. Press a line to choose it.
- **Dots**, in part 4: press or drag along the line of numbers under the dots. **Swap** changes the two numbers over. There's room for 2⁶, 3⁴, 4³, 5² and 6².
- **Put together**: drag along either power. The first one's numbers are round and the second one's are square, so you can see where each went. **Next number** uses another number for both.
- **List**: the powers of a number from 5 down to 0. Press a line to choose it.
- **Tower**, in part 5: press the two blocks at the top, or **Work out the top**, and they become one. At the end, press again to put the tower back. Nothing is worked out until you ask, so
  you can talk about it first.
- **Every digit**: drag the bar, or use **Back a page** and **On a page**.
- **Ladder**, in part 6: press a step. The buttons change the two numbers, which every step shares.
- **Unfold**: press **One more line** to see a step written with the one below, and worked out from the right.

### Same idea elsewhere

The same idea often turns up in more than one lesson. **Same idea elsewhere**, at the top of a lesson, lists the ideas it shares, each with every part that has it. Choose
one to go there. The lesson you leave keeps its place. So far:

| Idea | Where |
|---|---|
| Counting what two sets share | Sets and Numbers part 2, Adding to Towers part 1 |
| Turning round on the number line | Sets and Numbers part 3, Adding to Towers part 3 |
| Numbers between the whole ones | Sets and Numbers part 4, Adding to Towers part 3 |
| A number multiplied by itself | Sets and Numbers part 6, Adding to Towers part 4 |
| Going on for ever | Sets and Numbers part 8, Adding to Towers part 6 |

It only offers lessons that are there. In an App Deck with only one of them, or when the other is turned off in Plugin Manager, the button isn't shown. In a narrow window it says
**Elsewhere**.

The command palette has **Next Part of Adding to Towers**, **Next Idea in Adding to Towers**, **Reset This Part of Adding to Towers** and **How Adding, Multiplying and Powers Work**.

It comes for Swing (`dframework-towers`), JavaFX (`dframework-towers-fx`) and **DFramework Web**, and works live in a web App Deck. Its icon is `packages`, until it has a jewel of
its own.

```java
// The engine, without a user interface.
LessonBoard adding = TowersInfo.LESSON.boards().get().get(0);     // part 1
adding.show(2);                                                   // its second idea, where Cleo is in both sets
System.out.println(adding.describe());                            // "3 + 3 − 1 = 5 3 + 3 is 6, but that counts Cleo twice. ..."
// The ideas it shares with other lessons, if they're all there.
SharedIdeas.all().from(TowersInfo.ID, lesson -> true).forEach(idea -> System.out.println(idea.name()));
```

---

*DFramework: Java Swing, as it should have been out of the box. Since 2001.*
