// Where DVisualiser's page starts (dvisualiser/index.html). The server beside it, dframework-dvisualiser-web, answers
// ../dvisualiser-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { DVisualiserApp } from './DVisualiserApp';
import { serverApi } from './api';
import { LoginGate } from '../login/LoginGate';
import '../styles.css';
import './dvisualiser.css';

const api = serverApi();

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <LoginGate name="DVisualiser" api={api} prefsKey="dvisualiser">
      <DVisualiserApp api={api} />
    </LoginGate>
  </StrictMode>,
);
