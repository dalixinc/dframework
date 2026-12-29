// Where DScribbler's page starts (dscribbler/index.html). The server beside it, dframework-dscribbler-web, answers
// ../dscribbler-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { DScribblerApp } from './DScribblerApp';
import { serverApi } from './api';
import { LoginGate } from '../login/LoginGate';
import '../styles.css';
import './dscribbler.css';

const api = serverApi();

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <LoginGate name="DScribbler" api={api} prefsKey="dscribbler">
      <DScribblerApp api={api} />
    </LoginGate>
  </StrictMode>,
);
