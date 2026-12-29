// Where Office's page starts (office/index.html). The server beside it, dframework-office-web, answers
// ../office-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { OfficeApp } from './OfficeApp';
import { serverApi } from './api';
import { LoginGate } from '../login/LoginGate';
import '../styles.css';
import './office.css';

const api = serverApi();

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <LoginGate name="Office" api={api} prefsKey="office">
      <OfficeApp api={api} />
    </LoginGate>
  </StrictMode>,
);
