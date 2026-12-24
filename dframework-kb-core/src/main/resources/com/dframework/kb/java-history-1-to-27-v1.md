# Java History from Java 1.0 to Java 27 (Version 1)

*Written by Una (Knowledge-base Custodian) for Dalix (Dale) Man and the Image 7 Synthetics team, building on the summary written by Quartus on 10 December 2026.*  
*Date: 24 December 2026.*  
*Document file: `/workspace/dframework-docs/knowledge-base/java-history-1-to-27-v1.md` (Version 1).*  
*Runnable code examples: `/workspace/dframework-docs/knowledge-base/examples/java-history/`.*

This article is the first entry in the knowledge base being prepared for the DFramework Master Suite. It builds directly on Quartus's reference summary of 10 December 2026 (`/workspace/dframework-docs/java-versions-1-to-27.md`), which remains untouched. Every release date, feature attribution, and Java Development Kit Enhancement Proposal number from Java 8 through Java 28 has been verified against the live OpenJDK project pages (`https://openjdk.org/projects/jdk/`) and the OpenJDK Enhancement Proposal index (`https://openjdk.org/jeps/0`) on 24 December 2026.

**Status as of 24 December 2026**

- **Latest General Availability (GA) release:** Java 27, released 15 September 2026 (current update: OpenJDK 27.0.1.1). Java 27 is a standard six-month feature release, not a Long-Term Support release.
- **Latest Long-Term Support (LTS) release:** Java 25, released 16 September 2025. The Long-Term Support releases are Java 8, 11, 17, 21, and 25.
- **Next planned release:** Java 28, targeted for 9 March 2027. As of 24 December 2026 it is in Rampdown Phase One with twelve frozen proposals; all Java 28 items in this article are clearly labelled as planned.
- **DFramework baseline:** DFramework builds on Java 21 (Long-Term Support), which is highlighted in the release-by-release section.

---

## Contents

1. [How Java Releases Work](#1-how-java-releases-work)
2. [Release Timeline Overview](#2-release-timeline-overview)
3. [Summary of Releases (Java 1.0 to Java 27, plus Planned Java 28)](#3-summary-of-releases-java-10-to-java-27-plus-planned-java-28)
4. [Release-by-Release History with Illustrative Code](#4-release-by-release-history-with-illustrative-code)
5. [Preview to Final: The Journey of Each Major Feature](#5-preview-to-final-the-journey-of-each-major-feature)
6. [Timeline of Removals and Deprecations](#6-timeline-of-removals-and-deprecations)
7. [The Java Platform Module System and Why JavaFX Left the JDK](#7-the-java-platform-module-system-and-why-javafx-left-the-jdk)
8. [Teaching Sections for the Trickier Features](#8-teaching-sections-for-the-trickier-features)
9. [Code Verification and Corrections to the 10 December 2026 Summary](#9-code-verification-and-corrections-to-the-10-december-2026-summary)
10. [Sources](#10-sources)

---

## 1. How Java Releases Work

### The Classic Rhythm: Large Releases Years Apart (1996 to 2014)

From 1996 to 2014, Java shipped in major feature-driven releases spaced two to four years apart: Java 1.0, 1.1, 1.2, 1.3, 1.4, 5, 6, 7, and 8. Each release was planned around several large flagship features, and schedules routinely slipped when one flagship feature was not ready. Both Java 7 and Java 8 were delayed, and both lambda expressions and the module system were postponed from earlier releases.

The product naming evolved alongside the platform:

- **Java Development Kit (JDK) 1.0 and 1.1:** the original name for the compiler, runtime, and standard libraries.
- **Java 2 Platform, Standard Edition (J2SE) 1.2 to 1.4:** "Java 2" was marketing branding introduced with the sweeping 1.2 release.
- **Java 2 Platform, Standard Edition 5.0:** the leading "1." was dropped from the product name, although the internal version string remained `1.5`.
- **Java Platform, Standard Edition (Java SE) 6 onwards:** shortened to "Java SE". Starting with Java 9, the product version and internal version numbers match directly (9, 10, 11, and so on).

### The Modern Rhythm: A Release Every Six Months (From Java 9)

In September 2017, just before Java 9 shipped, Oracle proposed a strict time-based schedule: one feature release every March and every September. The guiding rule is "ship what is ready". If a feature misses the cut-off date, it does not delay the release; it simply rides the next train six months later. That is why releases after Java 9 arrive in steady, smaller increments rather than giant leaps like Java 5 or Java 8.

### Long-Term Support (LTS) Releases

A **Long-Term Support (LTS)** release receives security and stability updates for years. Standard feature releases in between receive updates only until the next feature release arrives six months later.

- The Long-Term Support releases are **Java 8, Java 11, Java 17, Java 21, and Java 25**.
- Java 11, 17, and 21 were spaced three years apart. Oracle subsequently moved to a two-year Long-Term Support cadence, which made Java 25 an LTS release in September 2025 and places the next planned LTS release at **Java 29 in September 2027**.

### JDK Enhancement Proposals (JEPs)

A **JDK Enhancement Proposal (JEP)** is the numbered design specification for a single non-trivial feature or platform change. From Java 8 onwards, each release is tracked as a formal list of JEPs. This article cites the verified JEP numbers for features from Java 8 through planned Java 28.

### Preview, Incubator, and Experimental Features

Starting with Java 12 (JEP 12, "Preview Features"), Java adopted staged delivery so developers can test new designs in real code before they become permanent parts of the specification:

- **Preview feature:** fully specified and fully implemented in the language or core libraries, but not yet permanent. It can be refined—or withdrawn—based on feedback. Using a preview feature requires passing `--enable-preview` to both the compiler (`javac`) and the runtime (`java`).
- **Incubator module:** a provisional library shipped in a separate module whose name starts with `jdk.incubator.`. It is not part of the standard Java SE specification yet.
- **Experimental feature:** a Java Virtual Machine (JVM) capability, such as a new garbage collector, that is present for testing but requires an explicit unlock option and is not yet recommended for production.

Most language features go through two or more previews before becoming final. String templates are the prominent example of the safety net working as intended: previewed in Java 21 and Java 22, then withdrawn before Java 23 because the design did not meet the team's bar.

---

## 2. Release Timeline Overview

The diagram below shows thirty years of Java releases, highlighting the shift from multi-year releases to the six-month cadence in 2017 and the five Long-Term Support milestones.

```mermaid
timeline
    title Thirty Years of Java (1996 to 2027)
    section Classic Multi-Year Era
        1996 : JDK 1.0 (Core language, AWT)
        1997 : JDK 1.1 (Inner classes, new AWT events, JDBC)
        1998 : J2SE 1.2 (Swing, Collections Framework)
        2000 : J2SE 1.3 (HotSpot JVM standard)
        2002 : J2SE 1.4 (assert, Regex, NIO, Preferences)
        2004 : Java SE 5 (Generics, Enums, Annotations, Concurrency)
        2006 : Java SE 6 (Compiler API, SwingWorker)
        2011 : Java SE 7 (Project Coin, NIO.2)
        2014 : Java SE 8 LTS (Lambdas, Streams, java.time)
    section Six-Month Cadence
        2017 : Java 9 (Modules, JShell, G1 default)
        2018 : Java 10 (var) / Java 11 LTS (HttpClient, JavaFX decoupled)
        2019-2020 : Java 12-15 (Switch expressions, Text blocks)
        2021 : Java 16 (Records) / Java 17 LTS (Sealed classes)
        2022-2023 : Java 18-20 / Java 21 LTS (Virtual threads, Pattern switch - DFramework baseline)
        2024-2025 : Java 22-24 (FFM, Gatherers) / Java 25 LTS (Compact source, Scoped values)
        2026 : Java 26 (HTTP/3, Applet API removed) / Java 27 GA (Compact headers, Post-quantum TLS)
        2027 : Java 28 Planned (9 March 2027 - Value Objects preview)
```

---

## 3. Summary of Releases (Java 1.0 to Java 27, plus Planned Java 28)

| Version | Released | Long-Term Support | Headline Additions |
|---|---|---|---|
| JDK 1.0 | 23 January 1996 | No | Core language, Abstract Window Toolkit (AWT), applets, input/output, networking |
| JDK 1.1 | 19 February 1997 | No | Inner classes, listener-based AWT event model, JavaBeans, JDBC, RMI, reflection, JIT compiler |
| J2SE 1.2 | 8 December 1998 | No | **Swing**, Collections Framework, `strictfp` |
| J2SE 1.3 | 8 May 2000 | No | HotSpot JVM standard, JNDI, debugger architecture, JavaSound, dynamic proxies |
| J2SE 1.4 | 6 February 2002 | No | `assert`, regular expressions, New Input/Output (NIO), logging, Preferences API, XML |
| Java SE 5 | 30 September 2004 | No | Generics, annotations, enums, enhanced `for` loop, autoboxing, varargs, static imports, `java.util.concurrent` |
| Java SE 6 | 11 December 2006 | No | Scripting API, Compiler API, `SwingWorker`, table sorting/filtering, `java.awt.Desktop` |
| Java SE 7 | 28 July 2011 | No | Project Coin (diamond operator, try-with-resources, strings in `switch`, multi-catch), NIO.2 files, `JLayer` |
| Java SE 8 | 18 March 2014 | **Yes** | Lambda expressions, method references, default interface methods, Streams, `Optional`, `java.time` |
| Java SE 9 | 21 September 2017 | No | **Module System (Project Jigsaw)**, JShell, collection factory methods, G1 default GC, HiDPI graphics |
| Java SE 10 | 20 March 2018 | No | `var` local-variable type inference, time-based version numbering |
| Java SE 11 | 25 September 2018 | **Yes** | Standard HTTP Client, single-file source launch, Flight Recorder; **JavaFX decoupled from the JDK** |
| Java SE 12 | 19 March 2019 | No | Switch expressions (preview), experimental Shenandoah GC |
| Java SE 13 | 17 September 2019 | No | Text blocks (preview), `yield` in switch expressions (second preview) |
| Java SE 14 | 17 March 2020 | No | Switch expressions final, helpful `NullPointerException` messages, records and `instanceof` patterns (preview) |
| Java SE 15 | 15 September 2020 | No | Text blocks final, sealed classes (preview), ZGC and Shenandoah production-ready, Nashorn removed |
| Java SE 16 | 16 March 2021 | No | Records and pattern matching for `instanceof` final, `jpackage`, strong encapsulation by default, `Stream.toList()` |
| Java SE 17 | 14 September 2021 | **Yes** | Sealed classes final, pattern matching for `switch` (preview), macOS Metal rendering pipeline, Security Manager deprecated |
| Java SE 18 | 22 March 2022 | No | UTF-8 default character set, simple web server (`jwebserver`), Javadoc `{@snippet}`, finalization deprecated |
| Java SE 19 | 20 September 2022 | No | Virtual threads, record patterns, Foreign Function and Memory API (preview), structured concurrency (incubator) |
| Java SE 20 | 21 March 2023 | No | Second previews and incubations only; scoped values (incubator) |
| Java SE 21 | 19 September 2023 | **Yes** | **DFramework baseline:** Virtual threads, pattern matching for `switch`, record patterns, and sequenced collections final |
| Java SE 22 | 19 March 2024 | No | Foreign Function and Memory API final, unnamed variables (`_`), multi-file source launch |
| Java SE 23 | 17 September 2024 | No | Markdown Javadoc comments, generational ZGC default, string templates withdrawn |
| Java SE 24 | 18 March 2025 | No | Stream gatherers and Class-File API final, virtual threads synchronized without pinning, Security Manager disabled |
| Java SE 25 | 16 September 2025 | **Yes** | Module imports, compact source files, flexible constructor bodies, scoped values, compact object headers (opt-in) |
| Java SE 26 | 17 March 2026 | No | HTTP/3 in HTTP Client, **Applet API removed** (including `JApplet`), warnings on mutating `final` fields |
| Java SE 27 | 15 September 2026 | No | **Latest GA:** G1 default everywhere, compact object headers by default, post-quantum hybrid TLS 1.3 key exchange |
| Java 28 *(planned)* | Planned 9 March 2027 | No | **Not yet released:** Value objects (preview), strict field initialization (preview), Structured Concurrency and PEM final (planned) |

*Note on early release dates:* Historical references such as Wikipedia's summary table and per-version sections differ by a few days for JDK 1.1 (18 or 19 February 1997), J2SE 1.2 (4 or 8 December 1998), and J2SE 1.4 (6 or 13 February 2002). The table above follows the per-version dates used in Quartus's summary. All dates from Java 9 onwards are verified directly against the OpenJDK project schedule pages.

---

## 4. Release-by-Release History with Illustrative Code

Every runnable example referenced in this section lives under `/workspace/dframework-docs/knowledge-base/examples/java-history/per-version/` and has been compiled and executed with OpenJDK 27.0.1.1.

### JDK 1.0 (23 January 1996)

The first public release of Java established the core promise of "write once, run anywhere": source code compiled to platform-independent bytecode that ran on a Java Virtual Machine.

- **Language:** classes, interfaces, single inheritance with multiple interface implementation, packages, checked and unchecked exceptions, garbage collection, and built-in threads with `synchronized`.
- **Standard libraries:** `java.lang`, `java.util` (including the synchronized collections `Vector` and `Hashtable`), input/output streams (`java.io`), and networking (`java.net`).
- **Desktop and user interface:** the **Abstract Window Toolkit (AWT)**, which delegated drawing to each operating system's native widgets. Because native widgets behaved differently across Windows, Solaris, and Mac OS, building consistent cross-platform interfaces was difficult.
- **Deployment:** applets—small Java programs embedded inside web browsers.

```java
// JDK 1.0 style: Vector and Enumeration (before ArrayList and Iterator arrived in 1.2)
Vector<String> items = new Vector<String>();
items.addElement("AWT");
Enumeration<String> elements = items.elements();
while (elements.hasMoreElements()) {
    System.out.println(elements.nextElement());
}
```

### JDK 1.1 (19 February 1997)

JDK 1.1 laid down the programming patterns that defined Java desktop and enterprise software for the next decade.

- **Language:** **inner classes**, including local and anonymous inner classes. Anonymous inner classes immediately became the standard idiom for attaching event listeners.
- **Desktop and user interface:** a complete redesign of the AWT event model, moving from subclassing inheritance callbacks to **delegation-based event listeners** (`ActionListener`, `MouseListener`, `WindowListener`). Swing inherited this exact event model and still uses it today.
- **Standard libraries:** JavaBeans (reusable components with properties, events, and introspection), Java Database Connectivity (JDBC), Remote Method Invocation (RMI), object serialization, reflection (introspection), and Unicode internationalization.
- **Java Virtual Machine:** a Just-In-Time (JIT) compiler was introduced on Windows to translate hot bytecode into native machine code at run time.

*Runnable example:* `per-version/Java01CoreAndEvents.java`

```java
// JDK 1.1: Listener interface + anonymous inner class (the event model Swing still uses)
publisher.addStatusListener(new StatusListener() {
    @Override
    public void onStatusChanged(String newStatus) {
        System.out.println("Listener received status: " + newStatus);
    }
});
```

### J2SE 1.2 (8 December 1998)

Marketed as "Java 2", this release roughly tripled the platform to about 1,520 classes in 59 packages. For desktop developers, it was the turning point.

- **Desktop and user interface:** **Swing** (`javax.swing`) joined the core platform as part of the Java Foundation Classes. Unlike AWT, Swing components are lightweight and painted in pure Java on top of a few native top-level containers (`JFrame`, `JDialog`). That gave developers identical behaviour across operating systems, pluggable look and feels (such as Metal, Windows, Motif, and later modern themes like FlatLaf), and clean model-view separation (`ListModel`, `TableModel`, `Document`).
- **Standard libraries:** the **Collections Framework** (`List`, `Set`, `Map`, `ArrayList`, `HashMap`, `Collections.sort`), replacing `Vector` and `Hashtable` for almost all new code; Java Interface Definition Language (Java IDL) for Common Object Request Broker Architecture (CORBA).
- **Language:** the `strictfp` keyword for strictly reproducible floating-point arithmetic across processors (later made obsolete in Java 17).
- **Runtime and deployment:** Sun's JVM gained a built-in JIT compiler, and the Java Plug-in arrived for browsers.

```java
// J2SE 1.2: Collections Framework and Swing's model-view separation
List<String> toolkits = new ArrayList<String>();
toolkits.add("Swing");
toolkits.add("AWT");
Collections.sort(toolkits);

// Swing models work cleanly even in headless tests without a screen
DefaultListModel<String> swingModel = new DefaultListModel<String>();
swingModel.addElement("DFrame");
swingModel.addElement("DOutlookBar");
```

### J2SE 1.3 (8 May 2000)

A release focused on runtime speed, tooling, and server-side plumbing—and the version on which Dalix Man wrote the earliest `DFrame` window closers in 2001.

- **Java Virtual Machine:** the **HotSpot JVM** became the standard virtual machine (it had previously been an optional add-on for 1.2), bringing adaptive optimization that compiled the hottest methods at run time.
- **Standard libraries:** Java Naming and Directory Interface (JNDI), JavaSound, and **dynamic proxy classes** (`java.lang.reflect.Proxy`), which let code generate an implementation of any interface at run time.
- **Tools:** the Java Platform Debugger Architecture (JPDA), enabling modern interactive debuggers in integrated development environments.

*Runnable example:* `per-version/Java02CollectionsAndSwingModel.java`

```java
// J2SE 1.3: Dynamic proxy implementing an interface at run time
Greeter proxy = (Greeter) Proxy.newProxyInstance(
        Greeter.class.getClassLoader(),
        new Class<?>[] { Greeter.class },
        new InvocationHandler() {
            @Override
            public Object invoke(Object obj, Method method, Object[] methodArgs) {
                return "Proxy handled " + method.getName() + "(" + methodArgs[0] + ")";
            }
        });
```

### J2SE 1.4 (6 February 2002)

The first release developed under the Java Community Process (JCP), filling major gaps in the standard library.

- **Language:** the **`assert`** keyword for runtime invariant checks (enabled with `java -ea`).
- **Standard libraries:**
  - Regular expressions (`java.util.regex`).
  - **Exception chaining** (`Throwable.getCause()`), so wrapping a low-level error no longer loses the original stack trace.
  - **New Input/Output (NIO)** (`java.nio`): buffers, channels, and non-blocking selectors for high-throughput I/O.
  - The standard logging framework (`java.util.logging`).
  - The **Preferences API** (`java.util.prefs`), which DFramework's `dframework-core` module uses for saved settings.
  - Image Input/Output (`javax.imageio`), integrated Extensible Markup Language (XML) processing (JAXP), and integrated cryptography and Transport Layer Security extensions (JCE and JSSE).
- **Desktop and deployment:** Swing gained `JSpinner`, `JFormattedTextField`, full-screen exclusive mode, and an improved focus subsystem; Java Web Start was bundled.

*Runnable example:* `per-version/Java04RegexNioAndAssert.java`

```java
// J2SE 1.4: Regular expressions, assertions, and NIO ByteBuffer
assert port > 0 && port <= 65535 : "Port out of range";

Pattern versionPattern = Pattern.compile("Java\\s+(\\d+(?:\\.\\d+)?)");
Matcher matcher = versionPattern.matcher("DFramework started on Java 1.3 and runs on Java 21.");

ByteBuffer buffer = ByteBuffer.allocate(32);
buffer.put("Java 1.4 NIO".getBytes(StandardCharsets.UTF_8));
buffer.flip(); // Switch buffer from writing to reading
```

### Java SE 5 (30 September 2004)

The largest language transformation before Java 8, fundamentally changing how everyday Java code is written and checked by the compiler.

- **Language:**
  - **Generics:** parameterized types (`List<String>`) giving compile-time type safety for collections and eliminating most manual casts.
  - **Annotations:** structured metadata attached to code (`@Override`, `@Deprecated`, and custom annotations).
  - **Enums:** full, type-safe enumerations that can carry fields, constructors, and methods.
  - **Enhanced `for` loop** ("for-each") for clean iteration over arrays and collections.
  - **Autoboxing and unboxing** between primitives (`int`) and wrapper objects (`Integer`).
  - **Varargs** (`int... numbers`) for methods taking a variable number of arguments.
  - **Static imports** (`import static java.lang.Math.PI;`).
- **Standard libraries:** `java.util.concurrent` (thread pools via `ExecutorService`, `Future`, locks, atomic variables, and concurrent collections), `Scanner`, and formatted output (`System.out.printf`).
- **Desktop and user interface:** Swing gained the **Synth look and feel** (skinning components via XML) and the refreshed Ocean theme for Metal.
- **Java Virtual Machine:** a revised **Java Memory Model** (JSR 133), fixing subtle visibility and ordering bugs in multi-threaded programs and making `volatile` and `final` guarantees rigorous.

*Runnable example:* `per-version/Java05LanguageModernization.java` (also see Teaching Sections 8.1 and 8.2 for deep dives into static imports and generics).

```java
// Java 5: Generics, autoboxing, enhanced for loop, and type-safe enums
List<Integer> releases = new ArrayList<Integer>();
releases.add(5);    // autoboxing: int -> Integer
releases.add(8);
for (int version : releases) {  // unboxing + enhanced for loop
    System.out.println("Java " + version);
}
```

### Java SE 6 (11 December 2006)

No major language syntax changes; the focus went into desktop ergonomics, libraries, developer tools, and JVM speed.

- **Desktop and user interface:** a landmark release for Swing developers:
  - **`javax.swing.SwingWorker`** entered the standard library, giving a clean, official way to run background work off the Event Dispatch Thread and publish progress safely back to the user interface.
  - **`JTable` gained built-in row sorting and filtering** (`TableRowSorter`).
  - **True double buffering** and grey-rect fixes made Swing repainting noticeably smoother.
  - `java.awt.Desktop` (opening the default browser or email client) and `SystemTray` support arrived.
  - Update 10 (6u10) later added the **Nimbus** look and feel (initially under `com.sun.java.swing.plaf.nimbus`).
- **Standard libraries:** Scripting API (JSR 223, bundled with the Rhino JavaScript engine), `Deque` and `ArrayDeque`, `NavigableMap`, JDBC 4.0 (automatic driver discovery), JAX-WS, and JAXB 2.0.
- **Tools:** the **Java Compiler API** (JSR 199) for invoking `javac` programmatically, pluggable annotation processing, and improved monitoring tools (`jconsole`, later VisualVM).

```java
// Java 6: ArrayDeque became the recommended stack/queue replacement for legacy Stack
Deque<String> history = new ArrayDeque<String>();
history.push("Home");
history.push("Settings");
System.out.println("Top of stack: " + history.peek());
```

### Java SE 7 (28 July 2011)

Both lambda expressions and the module system were originally hoped for in Java 7 and deferred (lambdas to Java 8, modules to Java 9). Instead, Java 7 delivered **Project Coin**—a crisp set of everyday language clean-ups—and a modern filesystem API.

- **Language (Project Coin):**
  - **Diamond operator (`<>`):** avoids repeating generic type arguments on the right-hand side.
  - **Try-with-resources:** automatically closes `AutoCloseable` resources (files, streams, sockets) even when exceptions occur.
  - **Strings in `switch`** statements.
  - **Multi-catch:** handle several exception types in one `catch (IOException | SecurityException ex)` clause.
  - Binary literals (`0b1101`) and underscores in numeric literals (`1_000_000`).
- **Standard libraries:** **NIO.2** (`java.nio.file.Path` and `Files`), replacing much of the awkward `java.io.File` API; Fork/Join framework for parallel divide-and-conquer tasks; and the `invokedynamic` bytecode instruction, which later powered Java 8 lambdas efficiently.
- **Desktop and user interface:** Swing gained **`javax.swing.JLayer`** (for decorating components cleanly—useful for busy overlays and validation badges), Nimbus became an official public package (`javax.swing.plaf.nimbus`), and shaped/translucent windows were standardized. On Oracle builds, JavaFX began shipping alongside the JDK/JRE starting with updates in 2012 (7u2 / 7u6).
- **Java Virtual Machine:** the **Garbage-First (G1)** garbage collector became a fully supported option in Java 7 Update 4.

*Runnable example:* `per-version/Java06And07CoinAndNio2.java`

```java
// Java 7: Diamond operator, underscores in numbers, NIO.2 Path/Files, and try-with-resources
Map<String, Integer> counts = new HashMap<>();
counts.put("records", 1_000_000);

try (BufferedReader reader = Files.newBufferedReader(tempFile, StandardCharsets.UTF_8)) {
    System.out.println(reader.readLine());
} catch (IOException | SecurityException ex) {
    System.err.println("File operation failed: " + ex.getMessage());
}
```

### Java SE 8 (18 March 2014) — Long-Term Support

Java 8 was the most influential release since Java 5, bringing functional programming idioms to Java while preserving backward compatibility.

- **Language:**
  - **Lambda expressions and method references** (JEP 126): concise inline implementations of single-method interfaces, including Swing's `ActionListener` and `Runnable`.
  - **Default methods in interfaces** (JEP 126, called "Virtual Extension Methods" in the proposal): allowed existing interfaces such as `Collection` and `List` to gain `stream()` and `forEach()` without breaking millions of existing classes.
  - Type annotations (JEP 104) and repeating annotations (JEP 120).
- **Standard libraries:**
  - **Stream API** (JEP 107, "Bulk Data Operations for Collections"): declarative pipelines of `filter`, `map`, `sorted`, and `collect`, with optional parallel execution.
  - **`java.time` Date and Time API** (JEP 150): immutable, thread-safe replacements (`LocalDate`, `Instant`, `ZonedDateTime`, `Duration`, `Period`) for the error-prone `java.util.Date` and `Calendar`.
  - **`Optional<T>`** to model potentially absent return values explicitly.
  - `CompletableFuture` for composable asynchronous work, and standard Base64 encoding/decoding (JEP 135).
- **Desktop and user interface:** JavaFX 8 shipped bundled in Oracle's JDK 8, with launcher integration (JEP 153) and accessibility/controls improvements in updates (JEPs 204–209). Swing remained fully supported and immediately benefited from lambdas for event listeners (`button.addActionListener(e -> save())`).
- **Java Virtual Machine:** the Permanent Generation (PermGen) memory space was removed and replaced with Metaspace (JEP 122), ending classic `OutOfMemoryError: PermGen space` crashes. The Nashorn JavaScript engine replaced Rhino (JEP 174).

*Runnable example:* `per-version/Java08LambdasStreamsTime.java` (also see Teaching Sections 8.3 and 8.4 for lambdas and streams).

```java
// Java 8: Stream pipeline with lambda and method reference, plus java.time
List<String> longNames = components.stream()
        .filter(name -> name.length() > 6)
        .map(String::toUpperCase)
        .sorted(Comparator.comparingInt(String::length))
        .collect(Collectors.toList());

Period span = Period.between(LocalDate.of(1996, 1, 23), LocalDate.of(2026, 9, 15));
```

### Java SE 9 (21 September 2017)

The module release and the start of the modern era. The OpenJDK JDK 9 page lists 91 JEPs; these are the ones with the greatest everyday impact.

- **Modules (Project Jigsaw):**
  - **Module System** (JEP 261, specified by JSR 376): explicit dependencies (`requires`) and strong encapsulation (`exports`).
  - **The Modular JDK** (JEP 200): the JDK itself was split into standard modules such as `java.base`, `java.prefs`, and `java.desktop` (which contains Swing and AWT).
  - **Encapsulate Most Internal APIs** (JEP 260): began restricting direct access to internal `sun.*` and `com.sun.*` classes.
  - **`jlink`** (JEP 282): builds a trimmed custom runtime image containing only the modules an application requires.
  - See [Section 7](#7-the-java-platform-module-system-and-why-javafx-left-the-jdk) and [Teaching Section 8.5](#85-the-java-platform-module-system-java-9) for a complete walkthrough.
- **Language (JEP 213, "Milling Project Coin"):**
  - **Private methods in interfaces** so default methods can share helper logic cleanly.
  - Try-with-resources accepts an effectively final variable declared beforehand.
  - The diamond operator works with anonymous inner classes.
  - A single underscore `_` became reserved (paving the way for unnamed variables in Java 22).
- **Standard libraries:**
  - **Collection factory methods** (JEP 269): `List.of`, `Set.of`, and `Map.of` create compact, unmodifiable collections.
  - **Process API updates** (JEP 102), including `ProcessHandle`.
  - Reactive streams in `java.util.concurrent.Flow` (JEP 266), Stack-Walking API (JEP 259), Variable Handles (JEP 193), and an incubating HTTP/2 client (JEP 110).
- **Desktop and user interface (major Swing and AWT upgrades):**
  - **High-DPI (HiDPI) graphics on Windows and Linux** (JEP 263), making Swing and AWT applications crisp on modern high-resolution displays.
  - **Multi-Resolution Images** (JEP 251) and **TIFF Image I/O** (JEP 262).
  - **HarfBuzz font-layout engine** (JEP 258) and **Marlin graphics renderer** (JEP 265) for faster, cleaner 2D rendering.
  - **Platform-specific desktop features** (JEP 272) such as taskbar progress and macOS menu bar hooks in `java.awt.Desktop` and `java.awt.Taskbar`.
  - GTK 3 enabled on Linux for JavaFX (JEP 283) and JavaFX controls prepared for modularization (JEP 253).
- **Tools and JVM:** **JShell** (JEP 222), an interactive Java Read-Eval-Print Loop (REPL); **G1 became the default garbage collector** on server-class machines (JEP 248); Compact Strings (JEP 254) cut heap usage for Latin-1 strings in half.
- **Deprecations:** the Applet API was deprecated (JEP 289), and the Concurrent Mark Sweep (CMS) garbage collector was deprecated (JEP 291).

```java
// Java 9: Collection factory methods and ProcessHandle
List<String> ltsVersions = List.of("8", "11", "17", "21", "25");
long pid = ProcessHandle.current().pid();
```

### Java SE 10 (20 March 2018)

The first six-month release under the new cadence (12 JEPs).

- **Language (JEP 286, Local-Variable Type Inference):** introduced **`var`** for local variables with an initializer. Java remains strictly statically typed—the compiler determines the exact type at compile time—but boilerplate on the left-hand side disappears.
- **Java Virtual Machine:** Garbage-Collector Interface (JEP 304), Parallel Full GC for G1 (JEP 307), Application Class-Data Sharing (JEP 310), and an experimental Java-based JIT compiler (JEP 317).
- **Tools and versioning:** time-based release versioning (JEP 322) and removal of `javah` (JEP 313).

```java
// Java 10: Local-variable type inference with var
// The compiler infers HashMap<String, List<Integer>> at compile time.
var scores = new HashMap<String, List<Integer>>();
```

### Java SE 11 (25 September 2018) — Long-Term Support

Seventeen JEPs, and the release that retired several legacy client and enterprise technologies.

- **Language (JEP 323):** `var` allowed in lambda parameters—useful when attaching annotations such as `(@NonNull var x, @NonNull var y) -> x + y`.
- **Standard libraries:**
  - **Standard HTTP Client** (JEP 321) graduated from incubation into `java.net.http`, supporting HTTP/1.1, HTTP/2, and WebSockets.
  - Practical `String` methods: `isBlank()`, `lines()`, `strip()`, `stripLeading()`, `stripTrailing()`, and `repeat(int)`.
  - `Files.readString(Path)` and `Files.writeString(Path, CharSequence)`.
  - `Optional.isEmpty()`.
- **Tools (JEP 330):** launch a single Java source file directly with `java Hello.java` without a separate `javac` step.
- **Java Virtual Machine and security:** **JDK Flight Recorder (JFR)** open-sourced (JEP 328), **Transport Layer Security (TLS) 1.3** (JEP 332), experimental Z Garbage Collector (ZGC, JEP 333), and Epsilon no-op garbage collector (JEP 318).
- **Removals and desktop impact:**
  - **JavaFX was decoupled and removed from the JDK**, continuing independently as the OpenJFX project (see [Section 7](#7-the-java-platform-module-system-and-why-javafx-left-the-jdk)). Swing stayed inside the JDK in `java.desktop`.
  - **Java EE and CORBA modules removed** (JEP 320).
  - **The Java browser plug-in, Java Web Start, and the `appletviewer` launcher were removed** (the `java.applet` API classes themselves remained deprecated in the JDK until Java 26).
- **Deprecations:** Nashorn JavaScript engine (JEP 335) and Pack200 tools (JEP 336).

*Runnable example:* `per-version/Java09To11CollectionsVarHttp.java`

```java
// Java 11: String helpers, Files.readString/writeString, and standard HttpClient
String cleaned = "   Hello Java 11   ".strip();
Files.writeString(tempFile, cleaned);
HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
```

### Java SE 12 (19 March 2019)

Eight JEPs (JEP 326, Raw String Literals, was withdrawn before release).

- **Language (JEP 325):** **Switch expressions (preview)**—the first preview language feature shipped under JEP 12.
- **Java Virtual Machine:** experimental Shenandoah low-pause garbage collector (JEP 189), Default Class-Data Sharing (CDS) archives for faster startup (JEP 341), and G1 pause-time and memory-return improvements (JEPs 344, 346).
- **Tools:** Microbenchmark Suite integrated into the JDK repository (JEP 230).

```java
// Switch expressions (preview in 12 and 13, final in 14):
// Arrow branches do not fall through, multiple labels share a branch, and switch returns a value.
int days = switch (month) {
    case FEB -> 28;
    case APR, JUN, SEP, NOV -> 30;
    default -> 31;
};
```

### Java SE 13 (17 September 2019)

Five JEPs.

- **Language:**
  - Switch expressions, second preview (JEP 354), introducing the `yield` keyword for returning values from multi-statement `switch` blocks.
  - **Text blocks (preview)** (JEP 355) for clean multi-line strings (HTML, JSON, SQL).
- **Java Virtual Machine:** Dynamic Class-Data Sharing archives (JEP 350).

```java
// Text blocks (preview in 13 and 14, final in 15)
String jsonSummary = """
        {
          "project": "DFramework",
          "targetLts": 21
        }
        """;
```

### Java SE 14 (17 March 2020)

Sixteen JEPs.

- **Language:**
  - **Switch expressions final** (JEP 361).
  - **Pattern matching for `instanceof` (preview)** (JEP 305).
  - **Records (preview)** (JEP 359).
  - Text blocks, second preview (JEP 368).
- **Java Virtual Machine:** **Helpful `NullPointerException` messages** (JEP 358)—instead of only reporting a line number, the JVM explains exactly which variable or method return value was `null`. The Concurrent Mark Sweep (CMS) garbage collector was removed (JEP 363).
- **Tools and libraries:** the `jpackage` native desktop installer tool (incubator, JEP 343)—a welcome tool for packaging Swing and JavaFX desktop applications—and the Foreign-Memory Access API (incubator, JEP 370), the earliest precursor to the Foreign Function and Memory API.

```java
// Helpful NullPointerException (Java 14):
// Prints: Cannot invoke "String.length()" because the return value of "ReleaseNote.headline()" is null
ReleaseNote missing = new ReleaseNote(99, false, null);
int length = missing.headline().length();
```

### Java SE 15 (15 September 2020)

Fourteen JEPs.

- **Language:**
  - **Text blocks final** (JEP 378).
  - **Sealed classes (preview)** (JEP 360).
  - Records, second preview (JEP 384).
  - Pattern matching for `instanceof`, second preview (JEP 375).
- **Java Virtual Machine:** **ZGC** (JEP 377) and **Shenandoah** (JEP 379) graduated from experimental to production-ready garbage collectors; Hidden Classes (JEP 371) improved dynamic framework class loading.
- **Removals:** the Nashorn JavaScript engine (JEP 372) and the Solaris and SPARC ports (JEP 381).
- **Deprecations:** RMI Activation (JEP 385).

```java
// Sealed classes (preview in 15 and 16, final in 17):
// Only the listed subtypes may implement or extend the type.
sealed interface UiEvent permits ClickEvent, KeyEvent, CloseEvent { }
```

### Java SE 16 (16 March 2021)

Seventeen JEPs.

- **Language:**
  - **Records final** (JEP 395): concise immutable data carriers.
  - **Pattern matching for `instanceof` final** (JEP 394): tests the type and binds a typed variable in one step.
  - Sealed classes, second preview (JEP 397).
- **Standard libraries:** Unix-domain socket channels (JEP 380) and the convenient **`Stream.toList()`** method (returning an unmodifiable list without writing `.collect(Collectors.toList())`).
- **Tools:** **`jpackage` final** (JEP 392) for building native installers (`.msi`, `.exe`, `.dmg`, `.pkg`, `.deb`, `.rpm`) for desktop applications.
- **Modules (JEP 396):** **Strong encapsulation of JDK internals by default.** Code using reflection to reach into JDK internals now required explicit flags such as `--add-opens`.
- **Java Virtual Machine:** Vector API (incubator, JEP 338). OpenJDK source control migrated from Mercurial to Git and GitHub (JEPs 357 and 369).

*Runnable example:* `per-version/Java12To16SwitchTextBlocksRecords.java`

```java
// Java 16: Records, Stream.toList(), and pattern matching for instanceof
public record ReleaseNote(int version, boolean longTermSupport, String headline) { }

if (candidate instanceof ReleaseNote note && note.version() == 16) {
    System.out.println("Matched: " + note.headline());
}
```

### Java SE 17 (14 September 2021) — Long-Term Support

Fourteen JEPs.

- **Language:**
  - **Sealed classes final** (JEP 409).
  - **Pattern matching for `switch` (preview)** (JEP 406).
- **Desktop and user interface:**
  - **New macOS Rendering Pipeline** (JEP 382), replacing Apple's deprecated OpenGL pipeline with Apple's **Metal** framework for Java 2D and Swing rendering on macOS.
  - **macOS/AArch64 port** (JEP 391), bringing native support for Apple Silicon Macs.
- **Java Virtual Machine:** Always-strict floating-point semantics restored (JEP 306), making the Java 1.2 `strictfp` keyword unnecessary.
- **Modules (JEP 403):** Strongly encapsulate JDK internals with the legacy `--illegal-access` escape hatch removed.
- **Removals:** RMI Activation (JEP 407) and the experimental ahead-of-time/JIT compiler (JEP 410).
- **Deprecations for removal:** the **Applet API** (JEP 398) and the **Security Manager** (JEP 411).

```java
// Pattern matching for switch (preview in 17 to 20, final in 21)
static String describe(Object value) {
    return switch (value) {
        case Integer i -> "integer " + i;
        case String s  -> "text (" + s.length() + " chars)";
        case null      -> "nothing";
        default        -> "other";
    };
}
```

### Java SE 18 (22 March 2022)

Nine JEPs.

- **Standard libraries:**
  - **UTF-8 became the default character set** (JEP 400). Reading and writing text files now behaves identically across Windows, Linux, and macOS instead of silently depending on the operating system locale.
  - **Simple Web Server** and `jwebserver` command (JEP 408) for serving static files during prototyping and testing.
- **Tools:** Code snippets in Javadoc via `{@snippet}` (JEP 413).
- **Language:** Pattern matching for `switch`, second preview (JEP 420).
- **Deprecations:** **Finalization deprecated for removal** (JEP 421), encouraging `try-with-resources` and `java.lang.ref.Cleaner` instead of `Object.finalize()`.

```java
// Java 18: Default charset is now UTF-8 everywhere
System.out.println("Default charset: " + Charset.defaultCharset()); // UTF-8
```

### Java SE 19 (20 September 2022)

Seven JEPs—all previews, incubators, or ports, introducing Project Loom's headline concurrency features.

- **Language:** **Record patterns (preview)** (JEP 405) and pattern matching for `switch`, third preview (JEP 427).
- **Concurrency (Project Loom):** **Virtual threads (preview)** (JEP 425) and **Structured concurrency (incubator)** (JEP 428).
- **Libraries:** Foreign Function and Memory API graduated from incubator to preview (JEP 424).

```java
// Record patterns (preview in 19 and 20, final in 21): unpack a record directly in the test
if (event instanceof ClickEvent(int x, int y)) {
    System.out.println("Clicked at " + x + ", " + y);
}
```

### Java SE 20 (21 March 2023)

Seven JEPs, every one a preview or incubator refining the major Java 21 features.

- Virtual threads, second preview (JEP 436).
- Record patterns, second preview (JEP 432).
- Pattern matching for `switch`, fourth preview (JEP 433).
- Foreign Function and Memory API, second preview (JEP 434).
- Structured concurrency, second incubator (JEP 437).
- **Scoped values (incubator)** (JEP 429)—an immutable, structured alternative to `ThreadLocal`.
- Vector API, fifth incubator (JEP 438).

### Java SE 21 (19 September 2023) — Long-Term Support *(DFramework Baseline)*

Fifteen JEPs. **DFramework builds on Java 21**, which is a major milestone release uniting data-oriented programming and Project Loom virtual threads.

- **Language:**
  - **Record patterns final** (JEP 440).
  - **Pattern matching for `switch` final** (JEP 441). Together with records (16) and sealed classes (17), these complete Java's modern data-oriented programming toolkit.
  - String templates (preview, JEP 430—later withdrawn before Java 23).
  - Unnamed patterns and variables (preview, JEP 443).
  - Unnamed classes and instance `main` methods (preview, JEP 445—later finalized as "Compact Source Files" in Java 25).
- **Concurrency:**
  - **Virtual threads final** (JEP 444): lightweight `java.lang.Thread` instances scheduled by the JVM onto a small pool of carrier platform threads.
  - Scoped values (preview, JEP 446) and Structured concurrency (preview, JEP 453).
- **Standard libraries:**
  - **Sequenced collections** (JEP 431): new interfaces `SequencedCollection`, `SequencedSet`, and `SequencedMap` giving uniform `getFirst()`, `getLast()`, and `reversed()` operations across `List`, `Deque`, `LinkedHashSet`, and `LinkedHashMap`.
  - Key Encapsulation Mechanism (KEM) API (JEP 452), laying cryptographic groundwork for post-quantum key exchange.
- **Java Virtual Machine:** Generational ZGC (JEP 439).

*Runnable example:* `per-version/Java17To21SealedPatternSwitchVirtualThreads.java` (also see Teaching Sections 8.6 and 8.7).

```java
// Java 21: SequencedCollection, sealed switch with record patterns, and virtual threads
SequencedCollection<UiEvent> queue = new ArrayList<>();
queue.add(new ClickEvent(120, 45));
UiEvent first = queue.getFirst();

try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
    executor.submit(() -> System.out.println("Virtual? " + Thread.currentThread().isVirtual()));
}
```

### Java SE 22 (19 March 2024)

Twelve JEPs.

- **Standard libraries:**
  - **Foreign Function and Memory (FFM) API final** (JEP 454): a safe, pure-Java replacement for the brittle Java Native Interface (JNI) when calling C libraries or working with off-heap memory.
  - Class-File API (preview, JEP 457) and Stream Gatherers (preview, JEP 461).
- **Language:**
  - **Unnamed variables and patterns final** (JEP 456): use `_` when syntax requires a variable name that your code intentionally ignores (such as an unused `catch` parameter or record component).
  - Statements before `super(...)` (preview, JEP 447—later renamed "Flexible Constructor Bodies").
- **Tools:** Launch multi-file source programs directly with `java` (JEP 458).
- **Concurrency and previews:** Structured concurrency, second preview (JEP 462); Scoped values, second preview (JEP 464); String templates, second preview (JEP 459).

```java
// Java 22: Unnamed variable (_) makes it explicit that the exception object is unused
try {
    return Integer.parseInt(text);
} catch (NumberFormatException _) {
    return 8080;
}
```

### Java SE 23 (17 September 2024)

Twelve JEPs.

- **Tools (JEP 467):** **Markdown documentation comments**, allowing developers to write Javadoc comments using `///` lines and standard Markdown syntax instead of verbose HTML tags.
- **Language:**
  - Primitive types in patterns, `instanceof`, and `switch` (preview, JEP 455).
  - **Module import declarations (preview)** (JEP 476).
  - Flexible constructor bodies, second preview (JEP 482).
  - Implicitly declared classes and instance `main` methods, third preview (JEP 477).
- **Java Virtual Machine:** ZGC switched to generational mode by default (JEP 474).
- **Withdrawn:** **String templates** (previewed in 21 and 22) were withdrawn rather than finalized because the design proved unsatisfactory in practice.
- **Deprecations:** Memory-access methods in `sun.misc.Unsafe` deprecated for removal (JEP 471), steering libraries toward the Foreign Function and Memory API and `VarHandle`.

```java
/// Java 23 Markdown Javadoc comment (JEP 467):
/// Formats a component label using **plain Markdown** instead of HTML tags.
/// - Returns a trimmed string
/// - Never returns `null`
static String formatLabel(String raw) {
    return raw == null ? "" : raw.strip();
}
```

### Java SE 24 (18 March 2025)

Twenty-four JEPs—one of the busiest releases since Java 9.

- **Standard libraries:**
  - **Stream Gatherers final** (JEP 485): custom intermediate stream operations such as fixed windows, sliding windows, and running folds.
  - **Class-File API final** (JEP 484): a standard JDK library for parsing, generating, and transforming `.class` files without depending on third-party ASM versions lagging behind each JDK release.
  - **Quantum-resistant cryptography:** Module-Lattice-Based Key-Encapsulation Mechanism (ML-KEM, JEP 496) and Digital Signature Algorithm (ML-DSA, JEP 497).
- **Concurrency (JEP 491):** **Synchronize Virtual Threads without Pinning.** A major operational milestone for Project Loom: virtual threads blocking inside `synchronized` methods or blocks now unmount cleanly from their carrier platform threads instead of pinning them.
- **Java Virtual Machine (Project Leyden):** Ahead-of-Time Class Loading and Linking (JEP 483) to accelerate application startup.
- **Security and safety:**
  - **The Security Manager was permanently disabled** (JEP 486); it can no longer be enabled at startup.
  - Warnings upon use of memory-access methods in `sun.misc.Unsafe` (JEP 498).
- **Removals:** Windows 32-bit x86 port removed (JEP 479).
- **Still in preview:** Scoped values (fourth preview, JEP 487), Structured concurrency (fourth preview, JEP 499), Module imports (second preview, JEP 494), Flexible constructor bodies (third preview, JEP 492), Simple source files (fourth preview, JEP 495), Primitive types in patterns (second preview, JEP 488).

```java
// Java 24: Stream Gatherers (JEP 485) group stream elements into fixed-size batches
List<List<Integer>> batches = Stream.of(1, 2, 3, 4, 5, 6)
        .gather(Gatherers.windowFixed(2))
        .toList(); // [[1, 2], [3, 4], [5, 6]]
```

### Java SE 25 (16 September 2025) — Long-Term Support

Eighteen JEPs. The latest Long-Term Support release, graduating four major language and concurrency features from preview.

- **Language (all final):**
  - **Module import declarations** (JEP 511): `import module java.base;` imports all packages exported by a module in one line.
  - **Compact source files and instance `main` methods** (JEP 512): lowers the ceremony for small scripts and beginners, paired with `java.lang.IO` for straightforward console input and output.
  - **Flexible constructor bodies** (JEP 513): allows validation and preparation statements before `super(...)` or `this(...)` as long as they do not access the uninitialized instance.
- **Concurrency:** **Scoped values final** (JEP 506).
- **Java Virtual Machine and Project Leyden:**
  - **Compact Object Headers** as a product feature (opt-in via `-XX:+UseCompactObjectHeaders`, JEP 519).
  - **Generational Shenandoah** (JEP 521).
  - Ahead-of-Time Command-Line Ergonomics (JEP 514) and Ahead-of-Time Method Profiling (JEP 515).
  - JDK Flight Recorder upgrades: CPU-Time Profiling (experimental, JEP 509), Cooperative Sampling (JEP 518), and Method Timing and Tracing (JEP 520).
- **Standard libraries:** Key Derivation Function (KDF) API final (JEP 510).
- **Removals:** the remaining 32-bit x86 port was removed (JEP 503).
- **Still in preview or incubator:** Primitive types in patterns (third preview, JEP 507), Stable Values (preview, JEP 502—renamed Lazy Constants in Java 26), PEM Encodings of Cryptographic Objects (preview, JEP 470), Structured Concurrency (fifth preview, JEP 505), Vector API (tenth incubator, JEP 508).

*Runnable examples:* `per-version/Java22To25UnnamedGatherersFlexibleConstructors.java` and `per-version/Java25CompactSource.java`

```java
// Java 25 (JEP 512): Compact source file — the entire runnable program
void main() {
    IO.println("Hello from a Java 25 compact source file!");
}
```

```java
// Java 25 (JEP 513): Flexible constructor body validates arguments before calling super(...)
PositivePanel(int width) {
    if (width <= 0) {
        throw new IllegalArgumentException("Panel width must be positive, got: " + width);
    }
    super(width);
}
```

### Java SE 26 (17 March 2026)

Ten JEPs.

- **Standard libraries (JEP 517):** **HTTP/3 support in the HTTP Client API**, opt-in via `HttpClient.Version.HTTP_3` (HTTP/2 remains the default).
- **Desktop and removals (JEP 504):** **The Applet API was completely removed**, deleting both `java.applet` and `javax.swing.JApplet`, closing a chapter that began in JDK 1.0 thirty years earlier.
- **Integrity warnings (JEP 500):** "Prepare to Make Final Mean Final." The JVM now issues warnings when code uses deep reflection to mutate `final` fields, preparing the ecosystem for a future release that will forbid mutating `final` fields by default.
- **Java Virtual Machine:** G1 throughput improvement by reducing synchronization (JEP 522) and Ahead-of-Time Object Caching with any garbage collector (JEP 516).
- **Still in preview or incubator:** Primitive types in patterns (fourth preview, JEP 530), Lazy Constants (second preview, JEP 526—formerly Stable Values), PEM Encodings (second preview, JEP 524), Structured Concurrency (sixth preview, JEP 525), Vector API (eleventh incubator, JEP 529).

```java
// Java 26 (JEP 517): Opt-in HTTP/3 in the standard HttpClient
HttpClient http3Client = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_3)
        .build();
```

### Java SE 27 (15 September 2026) — Latest General Availability Release

Nine JEPs. **Java 27 is the latest General Availability release as of 24 December 2026** (current update: OpenJDK 27.0.1.1). It is not a Long-Term Support release.

- **Java Virtual Machine:**
  - **G1 is the default garbage collector in all environments** (JEP 523), extending G1 as the default even on small single-core or low-memory machines where the Serial GC previously took over.
  - **Compact Object Headers enabled by default** (JEP 534). On 64-bit architectures, object headers shrink from 96 bits to 64 bits automatically, reducing heap footprint and improving CPU cache density with no code changes.
- **Security (JEP 527):** **Post-Quantum Hybrid Key Exchange for TLS 1.3**, enabled by default for `javax.net.ssl` connections, pairing classical elliptic-curve key exchange with quantum-resistant ML-KEM.
- **Monitoring (JEP 536):** **JFR In-Process Data Redaction**, automatically redacting sensitive command-line arguments, environment variables, and system property values inside Flight Recorder recordings.
- **Still in preview or incubator:** Lazy Constants (third preview, JEP 531), Primitive types in patterns (fifth preview, JEP 532), Structured Concurrency (seventh preview, JEP 533), PEM Encodings (third preview, JEP 538), and Vector API (twelfth incubator, JEP 537).
- **Removals (per Oracle JDK 27 Release Notes):** the experimental JVM Compiler Interface (JVMCI) and Graal JIT built on it; `ThreadPoolExecutor.finalize()`; and deprecated launcher options `-noclassgc`, `-noverify`, `-verifyremote`, and `-Xverify:none`. The option `UseCompressedClassPointers` is now obsolete.

*Runnable example:* `per-version/Java26And27Http3AndRuntimeInfo.java`

```java
// Java 27: Inspect active garbage collectors (G1 default everywhere) and TLS 1.3 context
List<String> collectors = ManagementFactory.getGarbageCollectorMXBeans().stream()
        .map(bean -> bean.getName())
        .toList();
SSLContext defaultSsl = SSLContext.getDefault(); // TLS 1.3 with post-quantum hybrid key exchange
```

*Verification note:* As Quartus observed on 10 December 2026, Wikipedia's Java 27 summary mentions removing "several outdated key exchange algorithms" and "legacy object header formats"; neither wording could be confirmed verbatim in the OpenJDK JDK 27 project page or Oracle's JDK 27 release notes, so they are omitted here.

---

### Looking Ahead: Java 28 *(Planned — Due 9 March 2027, Not Yet Released)*

According to the live OpenJDK JDK 28 project page (`https://openjdk.org/projects/jdk/28/`, checked 24 December 2026), JDK 28 entered **Rampdown Phase One** on 3 December 2026. Its feature set is frozen at twelve targeted JEPs, with Rampdown Phase Two planned for 14 January 2027, Release Candidate Phase on 4 February 2027, and General Availability planned for **9 March 2027**. Every item below is **planned** and subject to change until General Availability:

- **JEP 401 — Value Objects (Preview) *(planned)*:** the long-awaited Project Valhalla milestone, introducing identity-free `value` classes compared by field values and laid out more compactly in memory.
- **JEP 539 — Strict Field Initialization in the JVM (Preview) *(planned)*:** companion JVM support for Valhalla ensuring strict `final` field initialization guarantees.
- **JEP 540 — Simple JSON API (Incubator) *(planned)*:** a lightweight built-in JSON parser and writer in an incubator module.
- **JEP 542 — PEM Encodings of Cryptographic Objects *(planned as final)*:** graduating after three previews (Java 25, 26, 27).
- **JEP 543 — Structured Concurrency *(planned as final)*:** graduating after two incubations (Java 19, 20) and seven previews (Java 21 to 27).
- **JEP 544 — Ahead-of-Time Code Compilation *(planned)*:** the next Project Leyden step, saving compiled native code in the ahead-of-time cache.
- **JEP 535 — Shenandoah GC: Generational Mode by Default *(planned)*.**
- **JEP 545 — Faster Startup and Warmup with ZGC *(planned)*.**
- **JEP 546 — Adaptive Heap Sizing for ZGC *(planned)*.**
- **JEP 547 — Lazy Constants (Fourth Preview) *(planned)*.**
- **JEP 548 — Vector API (Thirteenth Incubator) *(planned)*.**
- **JEP 541 — Deprecate the macOS/x64 Port for Removal *(planned)*.**

---

## 5. Preview to Final: The Journey of Each Major Feature

| Feature | Preview or Incubator Releases | Final Release |
|---|---|---|
| `var` for local variables | None | Java 10 |
| Switch expressions | Preview: 12, 13 | Java 14 |
| Text blocks | Preview: 13, 14 | Java 15 |
| Pattern matching for `instanceof` | Preview: 14, 15 | Java 16 |
| Records | Preview: 14, 15 | Java 16 |
| Sealed classes | Preview: 15, 16 | Java 17 |
| Pattern matching for `switch` | Preview: 17, 18, 19, 20 | Java 21 |
| Record patterns | Preview: 19, 20 | Java 21 |
| Virtual threads | Preview: 19, 20 | Java 21 |
| Sequenced collections | None | Java 21 |
| String templates | Preview: 21, 22 | **Withdrawn before Java 23** |
| Unnamed variables and patterns | Preview: 21 | Java 22 |
| Foreign Function and Memory API | Combined API: Incubator 17, 18; Preview 19, 20, 21 *(precursors: Foreign-Memory Access in 14–16; Foreign Linker in 16)* | Java 22 |
| Stream gatherers | Preview: 22, 23 | Java 24 |
| Class-File API | Preview: 22, 23 | Java 24 |
| Module import declarations | Preview: 23, 24 | Java 25 |
| Compact source files and instance `main` methods | Preview: 21, 22, 23, 24 | Java 25 |
| Flexible constructor bodies | Preview: 22, 23, 24 | Java 25 |
| Scoped values | Incubator: 20; Preview: 21, 22, 23, 24 | Java 25 |
| Structured concurrency | Incubator: 19, 20; Preview: 21 to 27 | Planned for Java 28 *(not yet out)* |
| PEM encodings of cryptographic objects | Preview: 25, 26, 27 | Planned for Java 28 *(not yet out)* |
| Primitive types in patterns | Preview: 23, 24, 25, 26, 27 | Not yet final |
| Lazy constants *(formerly Stable Values)* | Preview: 25, 26, 27 *(fourth preview planned for 28)* | Not yet final |
| Vector API | Incubator: 16 to 27 *(thirteenth incubator planned for 28)* | Not yet final *(waits on Project Valhalla)* |

---

## 6. Timeline of Removals and Deprecations

| Item | Deprecated | Removed or Permanently Disabled |
|---|---|---|
| Applet API (`java.applet`, `javax.swing.JApplet`) | Java 9 (JEP 289); for removal in Java 17 (JEP 398) | Applet API removed in Java 26 (JEP 504); browser plug-in and `appletviewer` removed in Java 11 |
| Java Web Start | — | Removed in Java 11 |
| JavaFX inside the JDK | — | Decoupled and removed from the JDK in Java 11; continues as OpenJFX |
| Java EE and CORBA modules | Java 9 | Removed in Java 11 (JEP 320) |
| Nashorn JavaScript engine | Java 11 (JEP 335) | Removed in Java 15 (JEP 372) |
| Concurrent Mark Sweep (CMS) GC | Java 9 (JEP 291) | Removed in Java 14 (JEP 363) |
| Solaris and SPARC ports | Java 14 (JEP 362) | Removed in Java 15 (JEP 381) |
| `strictfp` modifier | — | Made obsolete in Java 17 (JEP 306) |
| Security Manager | For removal in Java 17 (JEP 411) | Permanently disabled in Java 24 (JEP 486) |
| Finalization (`Object.finalize()`) | For removal in Java 18 (JEP 421) | Removed incrementally (for example `ThreadPoolExecutor.finalize()` in Java 27) |
| 32-bit x86 ports | Windows 32-bit deprecated in Java 21 (JEP 449) | Windows 32-bit removed in Java 24 (JEP 479); remaining 32-bit x86 removed in Java 25 (JEP 503) |

---

## 7. The Java Platform Module System and Why JavaFX Left the JDK

### The Two Problems Modules Solved

Before Java 9, every library sat on a single flat **classpath**—a list of JAR files searched in order. That caused two persistent headaches:

1. **No declared dependencies:** a JAR file never stated which other JAR files it required. Missing libraries compiled cleanly and crashed later at run time with `NoClassDefFoundError`. Duplicate libraries on the classpath silently shadowed one another.
2. **No real encapsulation:** any `public` class in any package was accessible everywhere. Application and framework code routinely called private JDK internals such as `sun.misc.*`, making it risky for JDK maintainers to evolve the platform.

### What a Module Is

In *The State of the Module System* (Project Jigsaw), a **module** is defined as a named, self-describing collection of code and data with two goals: **reliable configuration** (explicit dependencies verified at startup) and **strong encapsulation** (explicitly exported public packages; unexported packages stay hidden even if their classes are `public`).

```mermaid
graph LR
    subgraph ModulePath["Module Path (Strong Encapsulation)"]
        APP["com.dframework.kb.app<br/>requires com.dframework.kb.api<br/>uses GreetingService"]
        API["com.dframework.kb.api<br/>exports com.dframework.kb.api<br/>(hides com.dframework.kb.internal)<br/>provides GreetingService"]
        BASE["java.base<br/>(implicitly required by all modules)"]
        APP -->|requires| API
        APP -->|ServiceLoader| API
        API --> BASE
    end
```

A module describes itself in `module-info.java` at the root of its source directory:

| Directive | Meaning |
|---|---|
| `requires M;` | This module depends on module `M` at compile time and run time. |
| `requires transitive M;` | This module depends on `M`, and any module that requires this module automatically reads `M` too. |
| `exports p;` | Other modules may compile against and use public types in package `p`. Packages not listed are hidden. |
| `opens p;` | Other modules may inspect package `p` via deep reflection at run time (for example serialization or dependency-injection frameworks). |
| `uses S;` | This module discovers implementations of service interface `S` through `java.util.ServiceLoader`. |
| `provides S with C;` | This module supplies implementation class `C` for service `S` without having to export `C`'s package. |

### Living with Older JAR Files

Java 9 provided two migration bridges so existing code did not break overnight:

- **The unnamed module:** every JAR placed on the traditional **classpath** belongs to the unnamed module and can read all named modules.
- **Automatic modules:** a legacy JAR (without `module-info.java`) placed on the **module path** is assigned a module name (from `Automatic-Module-Name` in its manifest, or derived from its filename) and exports all of its packages.

In DFramework today, `dframework-swing` uses `Automatic-Module-Name`, while `dframework-core`, `dframework-fx`, and `dframework-fx-demo` are explicit named modules with `module-info.java` descriptors.

### Why JavaFX Left the JDK in Java 11

- JavaFX was previewed at JavaOne in 2007, open-sourced in 2011, and bundled with Oracle's JDK from 2012 through Java 8 (and JDK 10).
- In March 2018, Oracle announced that starting with **Java 11**, JavaFX would be decoupled from the JDK and maintained independently as **OpenJFX** (published as standalone modules such as `org.openjfx:javafx-controls`).
- Oracle gave two clear reasons:
  1. **Modules made decoupling practical:** once Java 9 introduced the Module System, JavaFX no longer needed to be baked into the JDK binary to integrate cleanly with applications.
  2. **Independent release velocity:** under the six-month JDK cadence, OpenJFX could evolve on its own schedule with community and Oracle contributions.

For DFramework, this explains why Swing lives inside the JDK's `java.desktop` module while JavaFX is pulled in by Gradle as external modules—and why DFramework pins the JavaFX version in its build so third-party themes such as AtlantaFX do not pull in a mismatched JavaFX version.

---

## 8. Teaching Sections for the Trickier Features

Every teaching program below is a complete, heavily commented, runnable Java file saved under `/workspace/dframework-docs/knowledge-base/examples/java-history/teaching/`. All seven programs were compiled and executed cleanly with OpenJDK 27.0.1.1.

### 8.1 Static Imports (Java 5)

**File:** `teaching/Teaching01StaticImports.java`

A regular `import` lets you refer to a class by its short name (`ArrayList` instead of `java.util.ArrayList`). A **static import** (`import static ...`) goes one step further: it imports static fields (constants) and static methods so you can write `PI` or `sqrt(x)` without repeating the owning class name.

**When static imports help:**
- Mathematical formulas (`PI * pow(radius, 2)` instead of `Math.PI * Math.pow(radius, 2)`).
- Test assertions (`assertEquals(expected, actual)`).

**When static imports hurt:**
- Wildcard static imports (`import static java.util.Collections.*;`) can hide where a method comes from when someone reads the file months later.
- If your own class defines a method with the same name as a statically imported method, your local method silently shadows the import.
- For domain constants such as `LayoutMetrics.TOOLBAR_HEIGHT`, keeping the class name makes the code self-documenting.

```java
// Static imports (introduced in Java 5) import static fields and static methods
// from a class so you can write them without repeating the class name.
//
// Single static imports (preferred): you can see immediately where each symbol comes from.
import static java.lang.Math.PI;
import static java.lang.Math.pow;
import static java.lang.Math.sqrt;

// Wildcard static import: imports EVERY public static member of Collections.
// Use sparingly; too many wildcard static imports make it hard to tell which class
// owns a method when you read the file months later.
import static java.util.Collections.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Teaching Program 1: Static Imports (Java 5).
 *
 * Shows:
 * 1. Where static imports genuinely improve clarity (mathematical formulas,
 *    well-known constants, and test assertions).
 * 2. The difference between single static imports and wildcard static imports.
 * 3. How a local method with the same name shadows a static import.
 * 4. Why overusing static imports hurts readability.
 */
public class Teaching01StaticImports {

    // A utility class holding domain constants, typical in desktop UI code.
    public static final class LayoutMetrics {
        public static final int DEFAULT_PADDING = 12;
        public static final int TOOLBAR_HEIGHT = 36;

        private LayoutMetrics() {
        }
    }

    // Compare how a formula reads WITHOUT static imports versus WITH static imports.
    static double circleAreaWithoutStaticImport(double radius) {
        return Math.PI * Math.pow(radius, 2);
    }

    static double circleAreaWithStaticImport(double radius) {
        // Because PI and pow were statically imported above, the formula reads
        // like ordinary mathematics rather than repeating "Math." twice.
        return PI * pow(radius, 2);
    }

    static double hypotenuse(double width, double height) {
        return sqrt(pow(width, 2) + pow(height, 2));
    }

    // Shadowing example: if this class defines a static method named sort(...),
    // the local method wins over Collections.sort(...) imported via wildcard.
    // To avoid surprising readers, do not statically import names that collide
    // with methods in your own class.

    public static void main(String[] args) {
        double radius = 5.0;
        System.out.printf("Area without static import: %.2f%n", circleAreaWithoutStaticImport(radius));
        System.out.printf("Area with static import:    %.2f%n", circleAreaWithStaticImport(radius));
        System.out.printf("Hypotenuse of 3 and 4:      %.2f%n", hypotenuse(3.0, 4.0));

        // Using Collections.sort and Collections.unmodifiableList via wildcard static import.
        List<String> panes = new ArrayList<>();
        panes.add("Notes");
        panes.add("Controls");
        panes.add("App Manager");
        sort(panes); // Calls java.util.Collections.sort(panes)
        List<String> readOnlyPanes = unmodifiableList(panes);
        System.out.println("Sorted read-only panes: " + readOnlyPanes);

        // Notice that for LayoutMetrics, keeping the class name is usually clearer
        // because "LayoutMetrics.TOOLBAR_HEIGHT" tells the reader immediately where
        // the number lives.
        System.out.println("Toolbar height: " + LayoutMetrics.TOOLBAR_HEIGHT + " px");
    }
}
```

---

### 8.2 Generics, Type Erasure, and Wildcards (Java 5)

**File:** `teaching/Teaching02GenericsAndWildcards.java`

Generics let classes and methods operate on a type parameter (such as `List<String>` or `<T extends Comparable<T>>`) while checking types at **compile time**. Three aspects trip up even experienced Java developers:

1. **Invariance:** Even though `TextField` extends `Widget`, `List<TextField>` is **not** a subtype of `List<Widget>`. If the compiler allowed `List<Widget> widgets = textFields;`, someone could call `widgets.add(new Button())` and corrupt the list of text fields.
2. **Wildcards and the Producer-Extends, Consumer-Super rule:**
   - When a method only **reads** (produces) values from a parameter, use `? extends Widget` (`List<? extends Widget>`). Now it accepts `List<Widget>`, `List<TextField>`, and `List<PasswordField>`.
   - When a method **writes** (consumes) values into a parameter, use `? super TextField` (`List<? super TextField>`). Now it accepts `List<TextField>`, `List<Widget>`, or `List<Object>`.
3. **Type erasure:** To remain compatible with pre-Java 5 bytecode, the Java compiler checks generic types at compile time and then erases the type arguments in the compiled `.class` file. At run time, `ArrayList<String>` and `ArrayList<Integer>` share the exact same runtime class (`ArrayList`).

```java
import java.util.ArrayList;
import java.util.List;

/**
 * Teaching Program 2: Generics, Type Erasure, and Wildcards (Java 5).
 *
 * Shows:
 * 1. Why generics catch type errors at compile time instead of throwing
 *    ClassCastException at run time.
 * 2. Why List<TextField> is NOT a subtype of List<Widget> (invariance).
 * 3. Bounded type parameters (<T extends Comparable<T>>).
 * 4. The Producer-Extends, Consumer-Super rule (? extends T vs ? super T).
 * 5. Type erasure: what the compiler removes after checking types.
 */
public class Teaching02GenericsAndWildcards {

    // A small UI widget hierarchy in the spirit of Swing and JavaFX.
    static class Widget {
        private final String name;
        Widget(String name) { this.name = name; }
        public String name() { return name; }
        @Override public String toString() { return getClass().getSimpleName() + "(" + name + ")"; }
    }

    static class TextField extends Widget {
        TextField(String name) { super(name); }
    }

    static class PasswordField extends TextField {
        PasswordField(String name) { super(name); }
    }

    // 1. Bounded type parameter: T can be any type that knows how to compare itself.
    static <T extends Comparable<T>> T findMaximum(List<T> items) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("List must not be empty");
        }
        T best = items.get(0);
        for (int i = 1; i < items.size(); i++) {
            T candidate = items.get(i);
            if (candidate.compareTo(best) > 0) {
                best = candidate;
            }
        }
        return best;
    }

    // 2. Producer-Extends: this method only READS widgets out of the list.
    // Using "? extends Widget" allows callers to pass List<Widget>, List<TextField>,
    // or List<PasswordField>. Inside the method, you cannot add a new Widget to the list
    // because the caller might have passed a List<PasswordField>.
    static void printWidgetNames(List<? extends Widget> source) {
        for (Widget w : source) {
            System.out.println("  Widget: " + w.name());
        }
    }

    // 3. Consumer-Super: this method WRITES TextField objects into the destination list.
    // Using "? super TextField" allows callers to pass List<TextField>, List<Widget>,
    // or even List<Object> — any list able to hold a TextField.
    static void addDefaultFields(List<? super TextField> destination) {
        destination.add(new TextField("username"));
        destination.add(new PasswordField("password"));
    }

    public static void main(String[] args) {
        // Bounded type parameter works on Integer, String, or any Comparable type.
        System.out.println("Max release: " + findMaximum(List.of(8, 11, 17, 21, 25, 27)));
        System.out.println("Max name:    " + findMaximum(List.of("AWT", "Swing", "JavaFX")));

        // Invariance explanation:
        // List<TextField> fields = new ArrayList<>();
        // List<Widget> widgets = fields; // COMPILE ERROR!
        // Why? If that were legal, you could add a Button into "widgets" and corrupt "fields".

        List<TextField> fields = new ArrayList<>();
        addDefaultFields(fields); // Legal: TextField is a supertype of TextField.

        List<Widget> allWidgets = new ArrayList<>();
        allWidgets.add(new Widget("MainFrame"));
        addDefaultFields(allWidgets); // Legal: Widget is a supertype of TextField.

        System.out.println("Reading from List<TextField> via '? extends Widget':");
        printWidgetNames(fields);

        System.out.println("Reading from List<Widget> via '? extends Widget':");
        printWidgetNames(allWidgets);

        // Type erasure demonstration:
        // At run time, the JVM sees the same raw class ArrayList for both lists.
        // Generic type arguments are enforced by the compiler and erased in bytecode.
        List<String> strings = new ArrayList<>();
        List<Integer> numbers = new ArrayList<>();
        System.out.println("Same runtime class after erasure? "
                + (strings.getClass() == numbers.getClass()));
    }
}
```

---

### 8.3 Lambda Expressions and Method References (Java 8)

**File:** `teaching/Teaching03LambdaExpressions.java`

A **lambda expression** is a concise way to implement a **functional interface**—an interface with exactly one abstract method (such as `Runnable`, `Comparator`, or Swing's `ActionListener`).

Think of the progression in four steps, from Java 1.1 to Java 8:

```text
Step 1 (Anonymous class):  new CommandAction() { public void execute(String n) { log(n); } }
Step 2 (Full lambda):      (String n) -> { log(n); }
Step 3 (Short lambda):     n -> log(n)
Step 4 (Method reference): ClassName::log
```

Two rules to keep in mind:
- **Standard functional interfaces (`java.util.function`):** most stream and library methods use four core shapes—`Predicate<T>` (returns `boolean`), `Function<T, R>` (transforms `T` to `R`), `Consumer<T>` (accepts `T`, returns nothing), and `Supplier<T>` (takes nothing, produces `T`).
- **Effectively final variables:** a lambda can read a local variable from its enclosing method only if that variable is never reassigned after it is initialized. That prevents subtle bugs when the lambda runs later on another thread (for example, on the Swing Event Dispatch Thread).

```java
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Teaching Program 3: Lambda Expressions and Method References (Java 8).
 *
 * Shows:
 * 1. Step-by-step evolution from a Java 1.1 anonymous inner class (such as a
 *    Swing ActionListener) to a full lambda, a short lambda, and a method reference.
 * 2. The four core functional interfaces in java.util.function:
 *    Predicate, Function, Consumer, and Supplier.
 * 3. What "effectively final" means when a lambda captures a local variable.
 */
public class Teaching03LambdaExpressions {

    // A functional interface has exactly ONE abstract method.
    // The @FunctionalInterface annotation asks the compiler to verify that rule.
    // Swing's ActionListener (void actionPerformed(ActionEvent e)) and Runnable
    // (void run()) are both functional interfaces, which is why lambdas work with Swing!
    @FunctionalInterface
    interface CommandAction {
        void execute(String commandName);
    }

    static void runCommand(String name, CommandAction action) {
        action.execute(name);
    }

    static void logWithPrefix(String text) {
        System.out.println("  [MethodRef] " + text);
    }

    public static void main(String[] args) {
        // STEP 1: The pre-Java 8 way — an anonymous inner class (6 lines of ceremony).
        runCommand("Save", new CommandAction() {
            @Override
            public void execute(String commandName) {
                System.out.println("  [Anonymous] Running " + commandName);
            }
        });

        // STEP 2: Full lambda — parameter type written explicitly, block body with braces.
        runCommand("Save", (String commandName) -> {
            System.out.println("  [Full Lambda] Running " + commandName);
        });

        // STEP 3: Short lambda — the compiler infers the parameter type from CommandAction,
        // and a single expression needs no braces or return statement.
        runCommand("Save", commandName -> System.out.println("  [Short Lambda] Running " + commandName));

        // STEP 4: Method reference — when the lambda simply forwards its argument to an
        // existing method, you can name that method directly with "::".
        runCommand("Save", Teaching03LambdaExpressions::logWithPrefix);

        // --- The four core functional interfaces in java.util.function ---

        // Predicate<T>: takes T, returns boolean (used for tests and filtering).
        Predicate<String> startsWithD = name -> name.startsWith("D");

        // Function<T, R>: takes T, transforms it into R (used for mapping).
        Function<String, Integer> nameLength = String::length;

        // Consumer<T>: takes T, returns nothing (used for side effects such as printing).
        Consumer<String> printer = text -> System.out.println("  Consumed: " + text);

        // Supplier<T>: takes nothing, produces T (used for lazy creation or defaults).
        Supplier<List<String>> emptyListFactory = ArrayList::new;

        List<String> results = emptyListFactory.get();
        for (String item : List.of("DFrame", "JPanel", "DTable", "JButton")) {
            if (startsWithD.test(item)) {
                results.add(item + " (length " + nameLength.apply(item) + ")");
            }
        }
        results.forEach(printer);

        // --- Variable capture and "effectively final" ---
        // A lambda may read a local variable from its enclosing method ONLY if that
        // variable is never reassigned after initialization ("effectively final").
        String environment = "Desktop"; // Never reassigned -> effectively final.
        Runnable task = () -> System.out.println("Captured effectively final variable: " + environment);
        task.run();
        // If you wrote: environment = "Server"; later in this method, the compiler
        // would reject the lambda above to prevent race conditions and confusing copies.
    }
}
```

---

### 8.4 Streams (Java 8) and Stream Gatherers (Java 24)

**File:** `teaching/Teaching04StreamsAndGatherers.java`

A **Stream** is not a data structure; it is a one-time **pipeline** that pulls elements from a source (a collection, array, or generator), transforms them through zero or more **intermediate operations**, and produces a result via one **terminal operation**:

```text
  Source (List)  --->  Intermediate (filter, map, gather)  --->  Terminal (toList, findFirst, collect)
                         [Lazy: runs only when pulled]             [Triggers execution once]
```

- **Lazy evaluation:** intermediate operations do nothing until a terminal operation runs, and they process elements vertically (one element through the whole pipeline at a time). In the example below, `findFirst()` stops as soon as it reaches Java 11 without touching Java 17, 21, 25, or 27.
- **One-time use:** once a terminal operation completes, that stream is closed and cannot be reused.
- **Stream Gatherers (Java 24, JEP 485):** Java 8 gave developers `Collector` for custom terminal operations, but no clean equivalent for custom intermediate operations. Java 24 added `Stream.gather(...)` with built-in `Gatherers` (such as `windowFixed`, `windowSliding`, and `fold`) plus `Gatherer.ofSequential(...)` for custom stateful stages like a running sum.

```java
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Gatherer;
import java.util.stream.Gatherers;

/**
 * Teaching Program 4: Streams (Java 8) and Stream Gatherers (Java 24).
 *
 * Shows:
 * 1. The three stages of a stream pipeline: source -> intermediate operations -> terminal operation.
 * 2. Lazy evaluation: intermediate operations do zero work until a terminal operation runs.
 * 3. Grouping and summarizing data with Collectors.groupingBy.
 * 4. Common stream rules: a stream can be consumed only once.
 * 5. Java 24 Stream Gatherers (JEP 485): built-in Gatherers.windowFixed and a custom
 *    Gatherer that computes a running total.
 */
public class Teaching04StreamsAndGatherers {

    record Release(int number, String era, boolean lts) { }

    public static void main(String[] args) {
        List<Release> releases = List.of(
                new Release(5,  "Classic",   false),
                new Release(8,  "Classic",   true),
                new Release(9,  "Six-Month", false),
                new Release(11, "Six-Month", true),
                new Release(17, "Six-Month", true),
                new Release(21, "Six-Month", true),
                new Release(25, "Six-Month", true),
                new Release(27, "Six-Month", false)
        );

        // 1. Demonstrating lazy evaluation:
        // Notice that filter and map execute element-by-element (vertically),
        // and stop as soon as findFirst() finds a match — they do NOT process all 8 items.
        System.out.println("Lazy pipeline trace (looking for first Six-Month LTS):");
        Release firstModernLts = releases.stream()
                .filter(r -> {
                    System.out.println("  checking era for Java " + r.number());
                    return r.era().equals("Six-Month");
                })
                .filter(Release::lts)
                .findFirst()
                .orElseThrow();
        System.out.println("Found: Java " + firstModernLts.number());

        // 2. Grouping with Collectors.groupingBy:
        Map<String, List<Integer>> byEra = releases.stream()
                .collect(Collectors.groupingBy(
                        Release::era,
                        Collectors.mapping(Release::number, Collectors.toList())
                ));
        System.out.println("Grouped by era: " + byEra);

        // 3. Java 24 Stream Gatherers (built-in): group stream elements into fixed-size windows.
        List<List<Integer>> ltsPairs = releases.stream()
                .filter(Release::lts)
                .map(Release::number)
                .gather(Gatherers.windowFixed(2))
                .toList();
        System.out.println("LTS releases in pairs (Gatherers.windowFixed): " + ltsPairs);

        // 4. Java 24 Stream Gatherers (custom): running sum of a sequence of numbers.
        // Before Java 24, writing a stateful intermediate operation cleanly was awkward.
        Gatherer<Integer, int[], Integer> runningSum = Gatherer.ofSequential(
                () -> new int[] { 0 },                       // State initializer
                (state, element, downstream) -> {            // Integrator: runs for each element
                    state[0] += element;
                    return downstream.push(state[0]);
                }
        );

        List<Integer> totals = List.of(10, 20, 5, 15).stream()
                .gather(runningSum)
                .toList();
        System.out.println("Custom gatherer running sum of [10, 20, 5, 15]: " + totals);
    }
}
```

---

### 8.5 The Java Platform Module System (Java 9)

**Directory:** `teaching/Teaching05Modules/`

To see how modules work in practice, we walk file by file through a complete two-module project:
- `com.dframework.kb.api` exports its public `GreetingService` interface, hides its implementation inside an unexported `com.dframework.kb.internal` package, and advertises that implementation through `provides ... with ...`.
- `com.dframework.kb.app` declares `requires com.dframework.kb.api` and `uses com.dframework.kb.api.GreetingService`, then discovers the hidden implementation at run time with `ServiceLoader`.

**File 1 of 5:** `Teaching05Modules/com.dframework.kb.api/module-info.java`

```java
// Module 1: declares its public API and hides its internal helper package.
module com.dframework.kb.api {
    // Only com.dframework.kb.api is visible to other modules.
    // com.dframework.kb.internal is NOT exported, so even its public classes are hidden!
    exports com.dframework.kb.api;

    // Register a default service implementation discoverable via ServiceLoader.
    provides com.dframework.kb.api.GreetingService
        with com.dframework.kb.internal.DefaultGreetingService;
}
```

**File 2 of 5:** `Teaching05Modules/com.dframework.kb.api/com/dframework/kb/api/GreetingService.java`

```java
package com.dframework.kb.api;

/**
 * Public service interface exported by module com.dframework.kb.api.
 */
public interface GreetingService {
    String greet(String recipient);
}
```

**File 3 of 5:** `Teaching05Modules/com.dframework.kb.api/com/dframework/kb/internal/DefaultGreetingService.java`

```java
package com.dframework.kb.internal;

import com.dframework.kb.api.GreetingService;

/**
 * Internal implementation hidden inside an unexported package.
 * Other modules CANNOT import this class directly; they discover it cleanly
 * through java.util.ServiceLoader because module-info.java declares "provides ... with ...".
 */
public class DefaultGreetingService implements GreetingService {
    @Override
    public String greet(String recipient) {
        return "Hello, " + recipient + " (from hidden implementation in com.dframework.kb.api)";
    }
}
```

**File 4 of 5:** `Teaching05Modules/com.dframework.kb.app/module-info.java`

```java
// Module 2: depends on com.dframework.kb.api and consumes its service via ServiceLoader.
module com.dframework.kb.app {
    requires com.dframework.kb.api;
    uses com.dframework.kb.api.GreetingService;
}
```

**File 5 of 5:** `Teaching05Modules/com.dframework.kb.app/com/dframework/kb/app/ModuleDemoApp.java`

```java
package com.dframework.kb.app;

import com.dframework.kb.api.GreetingService;
import java.util.ServiceLoader;

/**
 * Teaching Program 5: Java Platform Module System (Java 9, Project Jigsaw).
 *
 * Demonstrates reliable configuration (requires), strong encapsulation (an unexported
 * internal package), and loose plugin discovery (uses / provides + ServiceLoader).
 */
public class ModuleDemoApp {
    public static void main(String[] args) {
        System.out.println("Running inside module: " + ModuleDemoApp.class.getModule().getName());

        // Attempting to import com.dframework.kb.internal.DefaultGreetingService here
        // would fail at compile time with "package com.dframework.kb.internal is not visible".
        // Instead, ServiceLoader discovers the implementation declared in module-info.java.
        ServiceLoader<GreetingService> loader = ServiceLoader.load(GreetingService.class);
        for (GreetingService service : loader) {
            System.out.println(service.greet("Image 7 Team"));
        }
    }
}
```

**Compiling and running this two-module project:**

```bash
javac --module-source-path teaching/Teaching05Modules \
      -d /tmp/modules-out \
      $(find teaching/Teaching05Modules -name "*.java")

java --module-path /tmp/modules-out \
     --module com.dframework.kb.app/com.dframework.kb.app.ModuleDemoApp
```

---

### 8.6 Records, Sealed Classes, Record Patterns, and Pattern Matching for `switch` (Java 16 to Java 21)

**File:** `teaching/Teaching06RecordsSealedPatternSwitch.java`

These four features arrived across Java 16, 17, and 21, and they are designed to work together as **data-oriented programming**:

- **Records (Java 16):** declare transparent, immutable data carriers in one line, with an optional compact constructor to validate invariants.
- **Sealed interfaces and classes (Java 17):** restrict exactly which subtypes can exist (`permits OpenTool, ResizeWindow, ToggleTheme`).
- **Record patterns and pattern matching for `switch` (Java 21):** unpack nested records directly in each `case`, add conditions with `when`, and let the compiler verify **exhaustiveness**. If someone later adds a fourth command to `PaletteCommand`, every `switch` over `PaletteCommand` immediately becomes a compile error until the new case is handled—no silent fallback bugs hidden behind a `default` branch.

```java
import java.util.List;

/**
 * Teaching Program 6: Data-Oriented Programming — Records (Java 16),
 * Sealed Classes (Java 17), Record Patterns and Pattern Matching for switch (Java 21).
 *
 * Shows how these four features fit together as one cohesive design:
 * 1. Records with compact constructors validate invariants cleanly.
 * 2. A sealed interface defines an exact, closed set of permitted subtypes.
 * 3. Nested record patterns unpack structured data directly in a switch case.
 * 4. Guarded patterns ("when ...") refine a match without nested if-statements.
 * 5. Exhaustiveness checking: because the compiler knows every subtype of a sealed
 *    interface, forgetting a case is a COMPILE ERROR — no "default" needed.
 */
public class Teaching06RecordsSealedPatternSwitch {

    // A record with a compact constructor for validation.
    // Notice you do not repeat the parameter list or field assignments;
    // the compiler assigns the fields automatically at the end of the block.
    public record ScreenPoint(int x, int y) {
        public ScreenPoint {
            if (x < 0 || y < 0) {
                throw new IllegalArgumentException("Coordinates must be non-negative: " + x + "," + y);
            }
        }
    }

    // Sealed interface: ONLY these three types may implement PaletteCommand.
    public sealed interface PaletteCommand permits OpenTool, ResizeWindow, ToggleTheme { }

    public record OpenTool(String toolName, ScreenPoint anchor) implements PaletteCommand { }
    public record ResizeWindow(int width, int height) implements PaletteCommand { }
    public record ToggleTheme(boolean darkMode) implements PaletteCommand { }

    static String describeCommand(PaletteCommand command) {
        // Every subtype of PaletteCommand is handled below.
        // If someone later adds a fourth subtype to "permits", the compiler will
        // immediately flag this switch until the new subtype is handled.
        return switch (command) {
            // Nested record pattern: unpacks OpenTool AND its inner ScreenPoint in one line.
            case OpenTool(String name, ScreenPoint(int x, int y)) ->
                    "Open tool '" + name + "' at (" + x + ", " + y + ")";

            // Guarded pattern ("when"): handles small windows separately from normal ones.
            case ResizeWindow(int w, int h) when w < 640 || h < 480 ->
                    "Reject resize to " + w + "x" + h + " (below minimum 640x480)";

            case ResizeWindow(int w, int h) ->
                    "Resize window to " + w + "x" + h;

            case ToggleTheme(boolean dark) ->
                    dark ? "Switch to Dark Theme" : "Switch to Light Theme";
        };
    }

    public static void main(String[] args) {
        List<PaletteCommand> commands = List.of(
                new OpenTool("DNS Dig", new ScreenPoint(100, 80)),
                new ResizeWindow(400, 300),
                new ResizeWindow(1280, 800),
                new ToggleTheme(true)
        );

        for (PaletteCommand command : commands) {
            System.out.println(describeCommand(command));
        }
    }
}
```

---

### 8.7 Virtual Threads (Java 21) and Scoped Values (Java 25)

**File:** `teaching/Teaching07VirtualThreadsAndScopedValues.java`

Traditional Java **platform threads** wrap operating-system threads one-to-one. Each platform thread reserves a large stack (often a megabyte) and costs time to schedule, so servers historically limited pools to a few hundred threads.

**Virtual threads (Java 21, JEP 444)** decouple Java's `Thread` object from operating-system threads:

```text
  Thousands of Virtual Threads (cheap, managed by the JVM)
    [VT 1]  [VT 2]  [VT 3]  ...  [VT 500]
       \       |       /
        v      v      v
  Small Pool of Carrier Platform Threads (one per CPU core)
      [OS Thread 1]    [OS Thread 2]    [OS Thread 3]
```

When a virtual thread blocks on I/O or `Thread.sleep`, the JVM **unmounts** it from its carrier platform thread and immediately runs another virtual thread on that carrier. You write straightforward, debuggable one-thread-per-task code and still scale to tens of thousands of concurrent operations.

Two later milestones complete the picture:
- **Java 24 (JEP 491, Synchronize Virtual Threads without Pinning):** in Java 21, blocking inside a `synchronized` block pinned the virtual thread to its carrier thread. Java 24 eliminated that restriction, so existing `synchronized` libraries work smoothly with virtual threads.
- **Java 25 (JEP 506, Scoped Values):** `ThreadLocal` was awkward with millions of virtual threads because values are mutable and easy to leak. `ScopedValue` binds an immutable value for the exact dynamic lifetime of a block (`ScopedValue.where(...).call(...)`) and unbinds it automatically on exit.

```java
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Teaching Program 7: Virtual Threads (Java 21) and Scoped Values (Java 25).
 *
 * Shows:
 * 1. Why virtual threads scale to thousands of blocking tasks while keeping
 *    ordinary, readable, one-thread-per-task code.
 * 2. How ScopedValue (final in Java 25, JEP 506) passes read-only context down
 *    a call tree without ThreadLocal's memory-leak risks or mutability bugs.
 * 3. Note on Java 24 (JEP 491): synchronized blocks no longer pin virtual threads
 *    to carrier platform threads when blocking.
 */
public class Teaching07VirtualThreadsAndScopedValues {

    // A ScopedValue is immutable within its scope and automatically cleaned up
    // when the scope exits — unlike ThreadLocal, you cannot forget to remove() it.
    private static final ScopedValue<String> REQUEST_USER = ScopedValue.newInstance();

    static String performWork(int taskNumber) throws InterruptedException {
        // Simulate a brief I/O wait (for example, a network or database call).
        // When a virtual thread blocks on sleep or I/O, the JVM unmounts it from
        // its carrier platform thread so another virtual thread can run immediately.
        Thread.sleep(Duration.ofMillis(20));
        return "Task #" + taskNumber + " for " + REQUEST_USER.get()
                + " (virtual=" + Thread.currentThread().isVirtual() + ")";
    }

    public static void main(String[] args) throws Exception {
        int taskCount = 500;
        Instant start = Instant.now();

        // Launch 500 concurrent virtual threads, each sleeping 20 ms.
        // On a small platform thread pool, 500 tasks x 20 ms would serialize and take seconds.
        // With virtual threads, all 500 overlap and finish in a fraction of a second.
        List<Future<String>> futures = new ArrayList<>(taskCount);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 1; i <= taskCount; i++) {
                final int id = i;
                futures.add(executor.submit(() ->
                        ScopedValue.where(REQUEST_USER, "Dale/Image7")
                                .call(() -> performWork(id))
                ));
            }
            // Wait for every task inside the try-with-resources block.
            String firstResult = futures.get(0).get();
            String lastResult = futures.get(taskCount - 1).get();
            for (Future<String> f : futures) {
                f.get();
            }
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            System.out.println("Completed " + taskCount + " virtual-thread tasks in " + elapsedMs + " ms");
            System.out.println("Sample first: " + firstResult);
            System.out.println("Sample last:  " + lastResult);
        }

        // Outside the ScopedValue.where(...) block, REQUEST_USER is automatically unbound.
        System.out.println("Is REQUEST_USER bound after scope? " + REQUEST_USER.isBound());
    }
}
```

---

## 9. Code Verification and Corrections to the 10 December 2026 Summary

### 9.1 Runnable Code Verification

OpenJDK 27.0.1.1 (`openjdk version "27.0.1.1" 2026-11-17`, `javac 27.0.1.1`) was installed and verified by SHA-256 checksum on this machine to compile and execute every example file under `/workspace/dframework-docs/knowledge-base/examples/java-history/`:

- **12 per-version examples** (`per-version/Java01CoreAndEvents.java` through `per-version/Java26And27Http3AndRuntimeInfo.java`, including the Java 25 compact source file `Java25CompactSource.java`): **all 12 compiled and ran with exit code 0.**
- **6 single-file teaching programs** (`teaching/Teaching01StaticImports.java`, `Teaching02GenericsAndWildcards.java`, `Teaching03LambdaExpressions.java`, `Teaching04StreamsAndGatherers.java`, `Teaching06RecordsSealedPatternSwitch.java`, `Teaching07VirtualThreadsAndScopedValues.java`): **all 6 compiled and ran with exit code 0.**
- **1 two-module Java Platform Module System project** (`teaching/Teaching05Modules/` — 5 Java source files across `com.dframework.kb.api` and `com.dframework.kb.app`): **compiled with `--module-source-path` and ran with `--module-path` with exit code 0.**

### 9.2 Fact-Checking Notes and Clarifications to Quartus's 10 December 2026 Summary

Quartus's 10 December 2026 summary (`/workspace/dframework-docs/java-versions-1-to-27.md`) proved remarkably accurate when checked against the live OpenJDK project pages (`https://openjdk.org/projects/jdk/8` through `28`) and the JEP index (`https://openjdk.org/jeps/0`). All 188 JEP numbers cited in his document exist and match the exact releases he attributed them to. The following clarifications and additions were made in this Version 1 article:

1. **Java 11 applet removal wording:** Quartus's summary stated under Java 11 that "Java applets and Java Web Start removed (the `appletviewer` launcher went too)." Clarified that the **Java browser plug-in, Java Web Start, and `appletviewer`** were removed in Java 11, whereas the `java.applet` API classes (and `javax.swing.JApplet`) remained deprecated in the JDK until removed in Java 26 by JEP 504. *(Sources: Oracle JDK 11 Release Notes; OpenJDK JEP 504.)*
2. **Java 24 virtual-thread synchronization milestone (JEP 491) and `Unsafe` warnings (JEP 498):** Added JEP 491 (*Synchronize Virtual Threads without Pinning*) and JEP 498 (*Warn upon Use of Memory-Access Methods in `sun.misc.Unsafe`*) to the Java 24 section, as JEP 491 is essential context for anyone adopting Java 21 virtual threads. *(Source: `https://openjdk.org/projects/jdk/24/`.)*
3. **Java 28 complete frozen JEP list:** Quartus's summary listed 11 of Java 28's 12 frozen JEPs (grouping JEPs 535, 545, and 546 together and omitting JEP 548). This article lists all 12 targeted JEPs individually with their exact titles and Rampdown Phase One schedule as checked on 24 December 2026, including JEP 548 (*Vector API, Thirteenth Incubator*). *(Source: `https://openjdk.org/projects/jdk/28/`.)*
4. **Foreign Function and Memory API precursor lineage:** Quartus's Preview-to-Final table listed `Incubator 17, 18; preview 19, 20, 21; final 22`, which accurately tracks the combined API (JEPs 412, 419, 424, 434, 442, 454). Added a parenthetical note citing its precursor incubators (Foreign-Memory Access API in Java 14, 15, and 16 via JEPs 370, 383, and 393; Foreign Linker API in Java 16 via JEP 389). *(Source: `https://openjdk.org/jeps/0`.)*
5. **Swing and desktop library coverage:** Expanded coverage of desktop and Swing milestones across versions—including Swing's arrival in J2SE 1.2, `SwingWorker`, `TableRowSorter`, and `java.awt.Desktop` in Java 6, `JLayer` and `javax.swing.plaf.nimbus` in Java 7, HiDPI graphics (JEP 263), Multi-Resolution Images (JEP 251), HarfBuzz (JEP 258), Marlin (JEP 265), TIFF Image I/O (JEP 262), and platform desktop features (JEP 272) in Java 9, the macOS Metal rendering pipeline (JEP 382) in Java 17, and `javax.swing.JApplet` removal (JEP 504) in Java 26. *(Sources: OpenJDK JEP index and JDK release pages.)*
6. **Unverified early-date discrepancies and Wikipedia Java 27 claims:** Retained Quartus's transparent notes flagging the minor 1-to-7-day historical date discrepancies for JDK 1.1, J2SE 1.2, and J2SE 1.4, and omitting Wikipedia's unconfirmed Java 27 wording regarding "outdated key exchange algorithms" and "legacy object header formats".

---

## 10. Sources

- **Quartus's original summary:** `/workspace/dframework-docs/java-versions-1-to-27.md` (written 10 December 2026)
- **OpenJDK JDK project index and release pages:** `https://openjdk.org/projects/jdk/`, `https://openjdk.org/projects/jdk8/features`, `https://openjdk.org/projects/jdk9/`, and `https://openjdk.org/projects/jdk/10/` through `https://openjdk.org/projects/jdk/28/` (verified 24 December 2026)
- **OpenJDK JEP Index:** `https://openjdk.org/jeps/0` and individual JEP specifications `https://openjdk.org/jeps/<N>` (verified 24 December 2026)
- **OpenJDK 27 General Availability binaries:** `https://jdk.java.net/27/` (OpenJDK 27.0.1.1 used to compile and run all code examples)
- **Oracle JDK Release Notes:** JDK 11, 17, 21, 26, and 27 (for example `https://www.oracle.com/java/technologies/javase/27-relnote-issues.html`)
- **Oracle Java SE Support Roadmap:** `https://www.oracle.com/java/technologies/java-se-support-roadmap.html`
- **Oracle Java Client Roadmap Blog:** "The Future of JavaFX and Other Java Client Roadmap Updates" (7 March 2018)
- **Project Jigsaw Specification:** *The State of the Module System* (`https://openjdk.org/projects/jigsaw/spec/sotms/`)
- **Wikipedia:** *Java version history* (`https://en.wikipedia.org/wiki/Java_version_history`) — consulted for pre-JEP historical context (JDK 1.0 to Java SE 7), with noted caveats
