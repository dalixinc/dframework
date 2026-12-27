// Where DScribbler's page starts (dscribbler/index.html). The server beside it, dframework-dscribbler-web, answers
// ../dscribbler-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { DScribblerApp } from './DScribblerApp';
import { serverApi } from './api';
import '../styles.css';
import './dscribbler.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <DScribblerApp api={serverApi()} />
  </StrictMode>,
);
