// Welcome: what DFramework Web is, in the style of the desktop's About box.

import type { ScreenProps } from './screen';

export function Welcome({ icons }: ScreenProps) {
  return (
    <section className="screen welcome">
      <div className="about">
        <img src={icons.large('dframework')} width={96} height={96} alt="" />
        <div>
          <h1>DFramework Web</h1>
          <p><b>DFramework Web {__DFRAMEWORK_VERSION__}</b>, the browser version of DFramework.</p>
          <p>
            The dframework look in a browser: a web sibling of Master Studio, for Swing and JavaFX, with the same Outlook bar,
            breadcrumbs, command palette, themes, toasts and Erin's icons.
          </p>
          <p>First written 2001, revived 2026. This is the first web version: a starter built with React.</p>
          <p className="muted">Claudelet, with the Image 7 team. Icons by Erin.</p>
        </div>
      </div>

      <h2>Things to try</h2>
      <ul className="tries">
        <li>Choose a group on the bar, such as <b>App Decks</b>, then an item in it.</li>
        <li>Press <kbd>Ctrl</kbd>+<kbd>Shift</kbd>+<kbd>P</kbd>, <kbd>F1</kbd> or <kbd>Ctrl</kbd>+<kbd>K</kbd> and type <code>dark</code>,
          or <code>go icons</code>.</li>
        <li>Switch the theme and the icon set at the top right. The page remembers them.</li>
        <li><b>Toasts</b> shows the four kinds of notification. <b>Icons</b> shows all of Erin's icons.</li>
        <li>Right-click anywhere for Copy, Cut and Paste, the command palette and this page. Shift+right-click
          gives the browser's own menu.</li>
        <li><b>Disk Doctor</b> is an App Deck: an application made of Cartridges, built from the same file Master Studio runs.</li>
      </ul>

      <p className="muted">
        Everything here runs in the browser. Nothing is sent anywhere, and nothing on this computer is looked at:
        that comes with a later version, through a small service in Java.
      </p>
    </section>
  );
}
