// Where DPaint's page starts (dpaint/index.html). The server beside it, dframework-dpaint-web, answers
// ../dpaint-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { DPaintApp } from './DPaintApp';
import { serverApi } from './api';
import { LoginGate } from '../login/LoginGate';
import '../styles.css';
import './dpaint.css';

const api = serverApi();

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <LoginGate name="DPaint" api={api} prefsKey="dpaint">
      <DPaintApp api={api} />
    </LoginGate>
  </StrictMode>,
);
