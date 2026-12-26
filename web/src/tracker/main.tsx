// Where Tracker Three's page starts (tracker/index.html): the toasts around the app, and the app inside #root. The
// server beside it, dframework-tracker-web, answers ../tracker-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { ToastProvider } from '../shell/Toasts';
import { TrackerApp } from './TrackerApp';
import { serverApi } from './api';
import '../styles.css';
import './tracker.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ToastProvider>
      <TrackerApp api={serverApi()} />
    </ToastProvider>
  </StrictMode>,
);
