import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import { SpikeScreen } from './dev/SpikeScreen'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <SpikeScreen />
  </StrictMode>,
)
