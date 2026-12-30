# Office: where we are

*30 December 2026, at version 4.4.70. Office is paused here while Image 7 starts its Learning System. This page is for whoever picks it up again.*

Office is a small office suite in its own App Deck, with two programs: **DVerba**, a word processor, and **DNumeri**, a spreadsheet. Both run in Swing, JavaFX and a browser.

## When we come back, in this order

1. **Recovery copies in the browser**, with logins and hosting. The desktop has them, from #139. The design is agreed, and is [below](#recovery-in-the-browser-already-agreed).
2. **Word documents** (`.docx`) in DVerba: open and save. It needs a brief first.

**Dale's wish list**, in no order: drag to fill in DNumeri, Reveal Codes in DVerba, Markdown, and opening PDFs.

**On hold:** three library updates from Dependabot, #107 (Gradle 9.9.4), #108 (the Anthropic library 3.21.0) and #109 (Joda-Time 2.15.2). They can go in one pull request, with a full build.

## What works

| | Swing | JavaFX | Browser |
|---|---|---|---|
| DVerba: rich text, plain text, pictures, lists, links, find, page setup, printing, PDF | Yes | Yes | Yes |
| DNumeri: formulas, sheets, formats, sorting, CSV, OpenDocument, printing, PDF | Yes | Yes | Yes |
| Help, login, and export in all three ways | Yes | Yes | Yes |
| Hosted, for several people | | | Yes, though it hasn't been put on a real host |
| Recovery copies after a crash | Yes | Yes | **Not yet** |

## What's still to be tried

- **A real loss of power.** Dale is making clones of a Zorin and a Windows machine for it. The steps are in [`power-cut-test.md`](power-cut-test.md).
- **The final version of #139 on a Mac.** An earlier version passed there, but GitHub had no Mac free for the last one before it was merged. The build on `main` tries it again.
- Recovery with a disk that's really full, and the recovery windows on a real Windows or Mac screen.
- Replacing a file with **Save As** in real Chrome or Edge.
- `dverba-sample.rtf` in Microsoft Word, and `dnumeri-sample.ods` in Microsoft Excel. LibreOffice opens both properly.
- Printing DNumeri's sheets on a real printer.
- Railway and AWS, with [the hosting guide](../HOSTING.md).

## Decisions, and why

| Decision | Why |
|---|---|
| One engine for all three versions, with no user interface in it. In a browser, the server keeps the work and the page only draws it | The three can't drift apart, and a rule is tested once |
| A `Doc` and a `Book` never change. An edit makes a new one | Undo, drawing and recovery can all hold one safely, on any thread |
| Numbers are exact decimals, and `-2^2` is 4 | 0.1 + 0.2 should be 0.3. Excel and LibreOffice also give 4 |
| CSV text that looks like a formula is saved unchanged, after saying which cells, with an offer to put `'` before each | Changing someone's data silently is worse than telling them |
| A save that's cancelled or fails changes nothing | Otherwise the next Save could write the wrong kind of file. Found by Quartus, fixed in #137 |
| In a browser, everything is asked and ready before the save window opens | Chrome and Edge empty the chosen file at once |
| A recovery copy is of the whole document each time | It takes 13 ms for 116 pages, so nothing cleverer is needed |
| Whether another Office has work open is told by an operating system's lock | It's let go however the program ends. A process number could belong to something else by then |
| Office looks for lost work as it starts, and for half a minute after | Windows took up to 469 ms to let go of a killed program's lock, in 40 tries |
| Old recovery copies are never deleted without asking | One could be someone's only copy |
| The recovery list checks only each copy's details. Damage to the work is found on **Open** | Reading all of every copy would make Office slow to start |

## Known limits

- DVerba can't open Word documents or PDFs, or keep tables. Arabic, Hebrew and Hindi aren't set out properly.
- DNumeri has no charts, and doesn't open Excel files.
- A file can be up to 256 MB.
- In a browser, unsaved work is lost if the server stops, if the page is reloaded, or, when hosted, after two hours left alone.
- Recovery can lose the last few seconds, and up to about a minute with the largest files. Undo, and a cell still being typed in, don't come back. Copies aren't encrypted.
- Recovery copies stop at 2 GB in all for each person, apart from work that already has one.

## Recovery in the browser, already agreed

- The page tells the server to forget its documents as it closes (`pagehide` calls `api.close`), so a reload destroys work. Only closing a tab inside Office should do that.
- The server makes copies as the desktop does. It also makes them before it lets idle work go, and when it's stopped normally.
- Once a page has gone and its work is safely copied, the server may let it go from memory. If the copy fails, it keeps the work for as long as it can.
- Each person sees only their own, with a limit of 500 MB each when hosted, kept in the storage that lasts.
- With no login, the work belongs to whoever runs Office on that computer, and any browser there is offered it. If a login is turned on later, the owner gets it. The help advises a login on a shared computer.
- A browser doesn't say where a file is or whether it has changed, so the list shows only its name, and saving a recovered one uses **Save As**.
- **Kill the server for real** and start it again, as the desktop's tests do.

## Where to start reading

1. [`docs/TECHNICAL_MANUAL.md` §6.49](../TECHNICAL_MANUAL.md): how it all fits together, with the measurements.
2. `dframework-office-core`, in `com.dframework.office`:
   - `verba`: `Doc`, then `Editor` (one open document), then `Desk` (all of them, with opening and saving). `PageLayout` sets out pages.
   - `numeri`: `Book`, `Workbook`, `BookEditor`, then `BookDesk`. `Calc` and `Functions` work out formulas.
   - `recovery`: `Recovery`, then `RecoveryFile`. `Recovering`, one level up, is the window's words and questions.
3. The screens: `VerbaView` and `NumeriView` in Swing, `FxVerbaView` and `FxNumeriView` in JavaFX.
4. The browser: `OfficeWeb`, `VerbaApi` and `NumeriApi` in `dframework-office-web`, and the page in `web/src/office`.
5. The tests: `Answers` stands in for a person at every question. `KilledTest` really ends a program that's typing.

**Useful to know:** check `.ods` files in LibreOffice itself, not only by reading them back. That found two faults that our own tests couldn't see. If `build (macos)` fails after exactly 15 minutes with no steps, GitHub had no Mac free: run it again.
