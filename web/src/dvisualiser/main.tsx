// Where DVisualiser's page starts (dvisualiser/index.html). The server beside it, dframework-dvisualiser-web, answers
// ../dvisualiser-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { DVisualiserApp } from './DVisualiserApp';
import { serverApi } from './api';
import '../styles.css';
import './dvisualiser.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <DVisualiserApp api={serverApi()} />
  </StrictMode>,
);
