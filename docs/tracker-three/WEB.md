# Tracker Three for the web

Tracker Three's web version: the same screens, Outlook bar and behaviour as the Swing and JavaFX versions, in a
browser. It has two parts:

- **The server**, `dframework-tracker-web`: a Java program on the JDK's own HTTP server. It opens the database
  through the same connector (SQLite, with the sample data the first time), and keeps each browser's screens as the
  desktop keeps them: the same page classes, from `dframework-tracker-core`, so every rule (what's needed, what's
  locked, what a button does) is the desktop's, not a copy. It answers the browser at `/tracker-api/`, and serves
  the browser version's files.
- **The browser version**, `web/tracker/index.html` and `web/src/tracker/`: React and TypeScript, built by Vite with
  DFramework Web, whose Outlook bar, toasts, icons and look it shares. It draws each page the server describes, as
  the Swing `PageView` does, and sends what's typed and pressed.

## Run it on this computer

1. Build the browser version, once and after it changes. In a terminal, in `web`: `npm ci`, then `npm run build`.
   That writes `web/dist`, with `web/dist/tracker/index.html`.
2. Start it, in either of these ways:
   - in a demo, **App Decks › Tracker Three › Open in browser**;
   - from the top folder: `./gradlew :dframework-tracker-web:run --args="--open"`.

It opens <http://localhost:8200/> in the browser. Only this computer can connect. The database is the desktop's,
`~/.dframework/tracker-three/tracker-three.db` (or the one **Edit Registry** names), so the desktop and the web show
the same calls, and the same users with the same passwords. If it's running already, starting it again just opens
the browser.

For changing the browser version: start the server as above, then `npm run dev` in `web`, and open
<http://localhost:5173/tracker/>. Vite sends `/tracker-api/` on to the server, and shows changes at once.

## Put it on a server

For a cloud host, such as Railway or AWS, use the container instead: [docs/HOSTING.md](../HOSTING.md). It's the same server with
its hosted mode on, which has its own settings and limits. What follows is for a server of your own, and works as before.

Its download, `tracker-three-web-VERSION.zip`, is everything a server needs besides **Java 21**: `bin/` (start
scripts for Linux, macOS and Windows), `lib/` (the jars) and `site/` (the browser version, built). Make it with
`npm run build` in `web`, then `./gradlew :dframework-tracker-web:distZip`; it's in
`dframework-tracker-web/build/distributions/`. A release has it ready made.

```sh
unzip tracker-three-web-VERSION.zip
cd tracker-three-web-VERSION
read -rs DFRAMEWORK_OWNER_PASSWORD && export DFRAMEWORK_OWNER_PASSWORD   # type it, then press Enter
bin/tracker-three-web --network --port 8200
```

The password is for the first user who can add others, `alex` in the sample, and it's needed only until one of them has a
password. After that it's ignored, and it never changes one that's there.

| Option | What it does |
|---|---|
| `--port N` | The port. 8200 if not given; then, if 8200 is taken, any free one, which it prints |
| `--network` | Listen on every network interface. Without it, only this computer can connect |
| `--proxy` | A web server on this computer passes on requests from others. Only this computer can connect, but the rules are those for other computers |
| `--database file` | The SQLite file. Without it, the one Tracker Three's settings name, as on the desktop. A new file gets the sample data |
| `--site folder` | The built browser version. Without it, `site` beside `lib`, or `web/dist` above where it started |
| `--applet file` | Another App Deck file for the bar, as the Meta Creator's test run gives the desktop |
| `DFRAMEWORK_OWNER_PASSWORD` | A setting, not an option, so that no list of running programs shows it: the first password, at least 8 characters |
| `DFRAMEWORK_OWNER_PASSWORD_FILE` | A file with that password in it, instead |
| `DFRAMEWORK_OWNER_NAME` | The user name it's for, if not the first who can add users |
| `--open` | Open it in this computer's browser once it's ready |

The settings (the database, the priority colours) are Java Preferences of the user it runs as, as on the desktop.

### Before anyone else can reach it

- **Put HTTPS in front of it.** It speaks plain HTTP, so passwords would cross the network as typed. Run it behind
  a web server that does HTTPS, such as Caddy or nginx, which sends requests on to `http://localhost:8200/`. Start it
  with `--proxy` then, in place of `--network`: only that web server can connect, nobody can choose a first password, and
  the waits after wrong passwords go by the address that the web server adds to `X-Forwarded-For`. When the web server says the request came over
  HTTPS (`X-Forwarded-Proto: https`), the login cookie is marked `Secure`.
- **Give each person a password.** With `--network` or `--proxy`, nobody can choose a first password, so nobody can claim a
  sample user by getting there first. Log in with the password from the settings, then give the others theirs in **Admin ›
  Add User**. On your own computer a user still chooses one at their first login. To stop someone logging in, open them from **Admin › User
  List** and untick **Enabled**.
- **Real data stays out of the sample.** The sample database is made up. A real one is yours to keep and back up:
  it's one file, so copy it while the server is stopped.

### What it does to stay safe

- Each browser gets a random 256-bit token in a cookie that's `HttpOnly` and `SameSite=Strict`. A browser left 12
  hours is forgotten and logs in again; **Log out** forgets it at once. Logging in changes the token.
- Each request checks that the person may still log in, so someone turned off is out at once.
- These parts are shared with the other App Decks: `com.dframework.core.login` in `dframework-core`.
- Every change must carry the header `X-Tracker-Three`. A page on another site can't send it without asking first,
  and the server never says yes, so another site can't press Tracker Three's buttons with someone's cookie.
- Five wrong logins from one address make it wait 30 seconds, then longer each time, up to 15 minutes.
- Passwords are PBKDF2 hashes, as on the desktop, and are never sent back to the browser.
- A report is kept for the browser that made it, and no other: the last four.
- Pages and the database are changed one request at a time, as the desktop does one thing at a time.

## How it matches the desktop

| Desktop | Web |
|---|---|
| Splash with the Image 7 Synthetics logo, for at least 2 seconds | The same |
| The login, choosing a first password, changing it | The same page. It starts with the name this browser logged in with last, not the server's last user, who may be someone else |
| The bar: Logging, Reports, Admin, with only what the access level allows | The same, from the same App Deck file and the same filter (`TrackerDeck.forSession`) |
| A screen keeps its state when you go to another | The same: each screen's page is kept on the server, and its view in the browser |
| A choice or tick box tells the page at once; text when you leave the field | The same |
| A table: search, sort by a column, choose a row; double-click or Enter opens it | The same, and Up and Down choose |
| A wrong date or number is marked, with why | The same, and kept as typed |
| A button's question, such as "Delete this?" | Asked with the browser's own question box |
| **Help › About Tracker Three** | **About Tracker Three**, in the header |
| A report in its own window: Print, Save as web page | Over the screen: Print, Save as web page (one file, pictures inside) |
| **Tools › Meta Creator** | Desktop only. A Cartridge added to the App Deck that isn't a Tracker Three screen is left off the web bar, and the bar says how many |
| The window's title: who, and which database | The tab's title and the header |
| Closing the window | **Log out** |
