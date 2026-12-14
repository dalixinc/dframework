# Design note: OS Commander and DFramework's configuration

*By Claudelet, December 2026, for Dale and Quartus. It answers section 11.4 of
Quartus's brief. Nothing here is built yet except the operation files
(point 3); it's a proposal to agree or change.*

## 1. A configuration file

**Since built**, for Swing and JavaFX: see
[the guide](../USER_GUIDE.md#an-application-from-a-file-applets) and §6.18 of
the Technical Manual, with `applets/disk-doctor.json` as the example. Three
differences from what follows: a theme can be named for each toolkit, since
they have different ones; safety is two plain settings, `safety.level` and
`safety.never`; and `window` items aren't possible yet. Points 1 and 2 of
section 5 are done, and most of 5. Signing and encryption (section 4) aren't
started.

One file describes one application, or *applet*:

```
{
  "format": 1,
  "name": "Disk Doctor",                  // the title bar and About box
  "global": {"theme": "Primer Light", "breadcrumbs": true, "iconSet": "jewels"},
  "bar": [                                 // the Outlook bar: groups, in order
    {"group": "Look", "items": [
      {"plugin": "com.dframework.os", "as": "Disks and logs", "with": "disks-only"},
      {"plugin": "com.dframework.apps"}
    ]},
    {"group": "More", "items": [
      {"window": "network.json", "title": "Network tools"}   // opens another DFramework window
    ]}
  ],
  "plugins": {                             // settings, by plugin id, under a name
    "com.dframework.os": {"disks-only": {"allow": ["Disks", "Logs"], "limit.seconds": 60}}
  }
}
```

Today each plugin's settings are Java `Preferences` under
`<root>/<plugin id>`. The file wouldn't replace them. It would give the
starting values, and can mark some as fixed (`"fixed": ["allow"]`), which the
Settings tab then shows but won't change. What a person chooses stays in
`Preferences`, under a root of the applet's own, so two applets don't share
settings unless they're meant to.

## 2. Where OS Commander fits

| Setting | Today | In a configuration file |
|---|---|---|
| Time limit, most lines, runs to remember | Settings tab | `limit.seconds`, `limit.lines`, `history.size`: the same names |
| What's offered | Everything for this system | `allow`: categories or operation ids. Anything not listed isn't loaded, so it can't be reached from the menus, the palette or the history |
| Safety level | Settings tab: only look, or ask before each change, and a Never run list | `safety`, below |

**Since built.** The levels below are now in OS Commander's Settings tab, and
so is a check on home-made operations: see §6.30 of the Technical Manual. An
applet's file can set them too. What follows is the original note.

**There's no safety setting in 4.2.0.** The brief asked for one that starts at
read-only. Since nothing else is built, it would have been a switch with one
position. The levels are in the code, though: every operation states its
`risk`, and `Commander.readiness` is the one place that decides, on every
run and every replay. Adding levels means changing that method, not the
operations:

| Level | Allows |
|---|---|
| `look` (the default, and all of 4.2.0) | `read-only` |
| `ask` | also `changes-system`, each confirmed with the exact command shown, never replayed from history without asking again |
| `never` for an operation or category | nothing, whatever the level |

`needs-elevation` would stay "copy it and run it yourself" at every level.

**A Hacking tab** would be a category with a floor of its own: hidden until
an applet's `allow` names it, each target typed in and confirmed as one you
have permission to test, no replaying against a different target, and
everything in the audit log. It needs one new field in the operation files
(`"group": "hacking"`) and that rule in `readiness`.

## 3. JSON or YAML?

| | JSON, with `//` comments | YAML |
|---|---|---|
| Parser | Under 300 lines of our own, in core | A library (SnakeYAML), which must be kept patched |
| Comments | Yes, with our reader. Strict JSON tools will object to them | Yes |
| Reading and typing | More punctuation, but mistakes are found at once, by line | Cleaner, but a wrong indent can quietly mean something else |
| Surprises | Backslashes are doubled | `no` can become *false*, `1.10` becomes 1.1 |
| Risk | Only text, numbers, lists and maps | Richer: loaders have to be told not to build arbitrary objects |

**Recommendation: JSON with comments, for the configuration too.** The
operation files already use it. They hold commands, where a value quietly
changing type or meaning is the worst kind of mistake, and the reader says
which line is wrong. The history file uses the same reader.

It isn't a one-way door. Plain JSON is, near enough, valid YAML, so a YAML
reader added later could read today's files. Dale hasn't decided this, and
choosing JSON for the operations doesn't settle it.

## 4. What a hash and encryption can do

- **A plain hash beside the file** catches accidents: a half-copied file, a
  stray edit. It doesn't stop a person, who can change the file and
  work out the new hash.
- **A signature** (a private key we keep, a public key in the program) does
  stop that: a changed file no longer matches. This is what "can't be altered
  unnoticed" really needs, rather than a hash.
- **Encryption** hides the contents from someone who has the file but not
  the key.
- **Neither holds against the owner of the computer.** If the program can
  check or decrypt the file by itself, then the check or the key is in the
  program, and someone determined can take it out. A key that isn't in the
  program (a passphrase typed at the start, or the system's own key store)
  protects against other people, not against the person who knows it.

So: use a signature to notice changes, use encryption with a passphrase if
there's something private in the file, and never put passwords or API keys
in it. An applet's `allow` list keeps things simple for people. It isn't a
security boundary.

## 5. What the plugin API would need

Today `PluginServices.open(id, request)` brings a plugin forward with a map
of text, and answers true or false. OS Commander uses it to open App Manager
at a process. For applets and chains:

1. **The same plugin more than once,** with different settings. Settings,
   history and `open` are keyed by plugin id today, so they need an instance
   name (`com.dframework.os#disks-only`).
2. **Configured values:** a `PluginServices.configured(name)` that gives the
   file's value and whether it's fixed, in front of `Preferences`.
3. **Saying what it understands:** plugins would list the requests they
   accept, so an applet can be checked when it's loaded, not when a button
   does nothing.
4. **Answers:** `open` is one-way. A real chain ("take the selected process,
   pass it on") needs a result, which should arrive later rather than
   make the window wait.
5. **The host:** build the bar from the file, take its name from it, and open
   another window from another file. A plugin that isn't installed
   should be shown as missing, not left out quietly.

Points 1 and 2 come first. The rest can follow one at a time.
