// Where the page starts: the toasts around the app, and the app inside the page's #root.
//
// First it asks for ./app-deck.json. A Condensed Web Zip (Export App Deck, in the desktop Meta Creator) has one
// beside index.html, and then the page opens straight into that App Deck. Without one (404), it's the usual
// DFramework Web. Nothing is drawn until the answer comes, so the usual app never flashes up first.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { DeckApp, DeckProblem } from './DeckApp';
import { loadDeck } from './core/deck';
import { ToastProvider } from './shell/Toasts';
import './styles.css';

const root = createRoot(document.getElementById('root')!);

loadDeck().then((deck) => {
  root.render(
    <StrictMode>
      <ToastProvider>
        {deck.kind === 'deck' && <DeckApp applet={deck.applet} settings={deck.settings} />}
        {deck.kind === 'problem' && <DeckProblem message={deck.message} />}
        {deck.kind === 'none' && <App />}
      </ToastProvider>
    </StrictMode>,
  );
});
