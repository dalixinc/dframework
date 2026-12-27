// Where DPaint's page starts (dpaint/index.html). The server beside it, dframework-dpaint-web, answers
// ../dpaint-api/.

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { DPaintApp } from './DPaintApp';
import { serverApi } from './api';
import '../styles.css';
import './dpaint.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <DPaintApp api={serverApi()} />
  </StrictMode>,
);
